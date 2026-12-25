package stla;

import com.sun.tools.javac.code.*;
import com.sun.tools.javac.tree.*;
import com.sun.tools.javac.tree.JCTree.*;
import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import java.util.regex.*;
import java.util.stream.*;
import stla.Model.*;

/** Writes the Blood files: one per Java file, and the tables that cover the whole program. */
final class Out {
  final Build b;
  final Model w;
  final Path dir;
  final Set<String> called = new HashSet<>(); // names of all functions that generated code calls
  final Set<Path> written = new HashSet<>();

  final String reflection;
  final List<String> calls;

  Out(Build b, Path dir, String reflection, List<String> calls) { this.b = b; this.w = b.w; this.dir = dir; this.reflection = reflection; this.calls = calls; }

  void write() throws IOException {
    for (Cls c : w.classes.values()) if (c.id == 0) { c.id = c.last = b.classCount++; b.size(c); }
    Pattern call = Pattern.compile("\\.([A-Za-z_][A-Za-z0-9_]*)\\(");
    for (Cls c : w.classes.values()) {
      List<Meth> ms = new ArrayList<>(c.meths.values());
      if (c.clinit != null) ms.add(c.clinit);
      for (Meth m : ms) if (m.body != null) { Matcher x = call.matcher(m.body); while (x.find()) { called.add(x.group(1)); if (x.group(1).endsWith("_init")) called.add(x.group(1).replaceAll("init$", "set")); } }
    }
    for (Matcher x = call.matcher(reflection); x.find(); ) called.add(x.group(1));
    for (String s : calls) for (Matcher x = call.matcher(s); x.find(); ) called.add(x.group(1));
    try (Stream<Path> s = Files.walk(dir.resolve("runtime"))) {
      for (Path p : s.filter(x -> x.toString().endsWith(".blood")).collect(Collectors.toList())) { Matcher x = call.matcher(Files.readString(p)); while (x.find()) called.add(x.group(1)); }
    }
    for (Front f : b.fronts) for (Front.Unit u : f.units) file((u.library ? "lib/" : "src/") + u.rel + ".blood", unit(u));
    file("gen/absent.blood", absent());
    file("gen/classes.blood", classes());
    file("gen/dispatch.blood", dispatch());
    file("gen/reflect.blood", reflection + selectors());
    for (int i = 0; i < calls.size(); i++) file("gen/members" + (i + 1) + ".blood", calls.get(i));
    file("gen/strings.blood", strings());
    file("gen/nulls.blood", nulls());
    file("gen/resources.blood", files("resource", false));
    file("gen/tables.blood", files("table", true));
    natives();
    for (String top : new String[] {"lib", "src", "gen"}) {
      if (!Files.exists(dir.resolve(top))) continue;
      try (Stream<Path> s = Files.walk(dir.resolve(top))) {
        for (Path p : s.filter(Files::isRegularFile).collect(Collectors.toList())) if (!written.contains(p)) Files.delete(p);
      }
    }
  }

  void file(String name, String text) throws IOException {
    Path p = dir.resolve(name);
    written.add(p);
    Files.createDirectories(p.getParent());
    if (!Files.exists(p) || !Files.readString(p).equals(text)) Files.writeString(p, text);
  }

  // ---------------------------------------------------------------- one Java file

  int start(JCTree t) { return TreeInfo.getStartPos(t); }

  String unit(Front.Unit u) {
    StringBuilder s = new StringBuilder("namespace stla\n\n// Translated from ").append(u.rel).append(".java\n");
    int at = 0;
    Set<Integer> starts = new HashSet<>();
    for (JCClassDecl d : u.classes) starts.add(start(d));
    Set<Front.Unit.Comment> done = Collections.newSetFromMap(new IdentityHashMap<>());
    for (JCClassDecl d : u.classes) {
      Cls c = w.classes.get(d.sym.flatname.toString());
      s.append('\n');
      boolean first = d == u.classes.get(0);
      for (Front.Unit.Comment k : u.comments) if (!done.contains(k) && (first ? k.end <= start(d) : k.next == start(d))) { done.add(k); lines(s, k, false); }
      classText(s, u, c, starts, done);
      for (Cls l : w.classes.values()) if (l.lambda != null && l.lambda.owner == c) lambda(s, l);
    }
    return s.toString();
  }

  static void lines(StringBuilder s, Front.Unit.Comment k, boolean doc) { for (String l : k.lines) s.append(doc && l.startsWith("//") ? "/" : "").append(l).append('\n'); }

  static String header(Cls c) {
    StringBuilder s = new StringBuilder("// ");
    if (c.abs && !c.iface) s.append("abstract ");
    s.append(c.iface ? "interface " : c.isEnum ? "enum " : "class ").append(c.flat);
    if (c.sup != null && !c.sup.flat.equals("java.lang.Object")) s.append(" extends ").append(c.sup.flat);
    if (!c.ifs.isEmpty()) s.append(c.iface ? " extends " : " implements ").append(c.ifs.stream().map(i -> i.flat).collect(Collectors.joining(", ")));
    return s.append('\n').toString();
  }

  void classText(StringBuilder s, Front.Unit u, Cls c, Set<Integer> classStarts, Set<Front.Unit.Comment> done) {
    JCClassDecl d = c.decl;
    int end = u.ends == null ? -1 : u.ends.getEndPos(d);
    s.append(header(c));
    object(s, c);
    int at = start(d);
    List<int[]> holes = new ArrayList<>();
    for (JCClassDecl o : u.classes) if (o != d && start(o) > start(d)) holes.add(new int[] {start(o), u.ends.getEndPos(o)});
    List<JCTree> defs = new ArrayList<>(d.defs);
    for (JCTree t : defs) {
      Meth m = null;
      if (t instanceof JCMethodDecl) for (Meth x : c.meths.values()) if (x.decl == t) m = x;
      if (t instanceof JCVariableDecl || t instanceof JCBlock) continue;
      if (m == null) continue;
      s.append('\n');
      int from = start(t);
      if (from != com.sun.tools.javac.util.Position.NOPOS && from > start(d) && (m.flags & Flags.SYNTHETIC) == 0) {
        for (int i = 0; i < u.comments.size(); i++) {
          Front.Unit.Comment k = u.comments.get(i);
          if (k.start < start(d) || k.end > from || done.contains(k) || classStarts.contains(k.next) && k.next != from) continue;
          boolean hole = false;
          for (int[] h : holes) hole |= k.start >= h[0] && k.start < h[1];
          if (hole) continue;
          done.add(k);
          if (inBody(d, k)) continue;
          lines(s, k, k.doc && k.next == from && m.body != null);
        }
      }
      if (m.isAbstract() || m.nat) s.append(m.nat ? "// native " : "// abstract ").append(m.jname).append(m.desc).append('\n');
      else if (m.body == null) s.append("// NOT TRANSLATED ").append(m).append('\n');
      else s.append(m.ctor && m.body.contains("_init(") && leaks(m) ? m.body.replace("_init(", "_set(") : m.body);
      if (m.ctor && !c.abs) constructor(s, m);
    }
    if (c.clinit != null) {
      s.append("\n// Static initializers\n").append(c.clinit.body);
      starter(s, c);
    }
  }

  /** Whether a comment belongs to a member's body, which prints it itself. */
  boolean inBody(JCClassDecl d, Front.Unit.Comment k) {
    for (JCTree t : d.defs) if (t instanceof JCMethodDecl && ((JCMethodDecl) t).body != null && ((JCMethodDecl) t).sym != null
        && k.start > ((JCMethodDecl) t).body.pos && k.start < ((JCMethodDecl) t).body.endpos) return true;
    return false;
  }

  // ---------------------------------------------------------------- objects

  static String acc(String ty) { return Model.isRef(ty) ? "L" : ty; }

  String bty(Cls c, String ty) { return new Body(b, w.classes.get("java.lang.Object"), dummy).bty(ty); }
  final Meth dummy = new Meth();

  void object(StringBuilder s, Cls c) {
    String n = c.name;
    s.append("@derive(Copy, Eq) pub struct ").append(n).append(" { pub r: u32 }\n");
    s.append("pub const ").append(n).append(".null: ").append(n).append(" = ").append(n).append(" { r: 0 }\n");
    s.append("@inline(always) pub fn ").append(n).append(".nn(this: ").append(n).append(", site: u64) -> ").append(n).append(" fails { Ex } { if this.r == 0 { fail nullAt(site) }; this }\n");
    s.append("@inline(always) pub fn ").append(n).append(".keep(this: ").append(n).append(", sf: u32, k: u64, vm: VM) -> ").append(n).append(" { ").append(MEM).append("m[sf.to_u64() + k].store(this.r, std.sync.Ordering.Relaxed); this }\n");
    s.append("@inline(always) pub fn ").append(n).append(".is(o: u32, vm: VM) -> bool { ").append(test(c)).append(" }\n");
    if (!n.equals("Object")) s.append("@inline(always) pub fn ").append(n).append(".cast(o: u32, vm: VM) -> ").append(n).append(" fails { Ex } { if o != 0 && !").append(n).append(".is(o, vm) { fail badCast(o, C_").append(n).append(", vm) }; ").append(n).append(" { r: o } }\n");
    for (Fld v : c.fields) {
      if (Build.isAssertFlag(v)) continue;
      String t = bty(c, v.ty);
      if (v.constant != null && v.isStatic) {
        s.append("pub const ").append(n).append('.').append(v.name).append(": ").append(t).append(" = ").append(v.constant instanceof String ? b.litName((String) v.constant) : Emit.constText(Build.coerceConst(v.constant, v.ty), v.ty)).append('\n');
        continue;
      }
      String self = v.isStatic ? "" : "this: " + n + ", ", base = v.isStatic ? String.valueOf(v.off) : "this.r", off = v.isStatic ? "0" : String.valueOf(v.off);
      s.append("@inline(always)").append(wrap(v)).append(" pub fn ").append(n).append('.').append(v.name).append('(').append(self).append("vm: VM) -> ").append(t).append(" { ");
      s.append(getter(v, t, base, off)).append(" }\n");
      if (v.vol && called.contains(v.name + "init")) s.append("/// For an object that no other thread can see yet.\n@inline(always)").append(wrap(v)).append(" pub fn ").append(n).append('.').append(v.name).append("init(this: ").append(n).append(", v: ").append(t).append(", vm: VM) { ").append(setter(v, base, off, Model.wide(v.ty) ? "Relaxed" : "Release")).append(" }\n");
      if (b.replaced(v) && called.contains(v.name + "put")) s.append("/// Somebody can still use what was there, so it stays.\npub fn ").append(n).append('.').append(v.name).append("put(this: ").append(n).append(", v: ").append(t).append(", vm: VM, mut th: Th) needs { Os } fails { Ex } { replace(this.r + ").append(v.off).append(", v.r, vm, mut th)? }\n");
      if (called.contains(v.name + "set")) s.append("@inline(always)").append(wrap(v)).append(" pub fn ").append(n).append('.').append(v.name).append("set(").append(self).append("v: ").append(t).append(", vm: VM) { ").append(setter(v, base, off, v.vol ? "SeqCst" : "Relaxed")).append(" }\n");
    }
  }

  // Accessors of fields read and write memory themselves: Blood copies calls inside of calls into other files only up to a
  // limit, which a program of this size reaches.
  private static String wrap(Fld v) { return Model.isRef(v.ty) || v.ty.equals("Z") || v.ty.equals("F") ? "" : " @overflow(wrap)"; }
  private static final String MEM = "let m: [std.sync.Atomic<u32>] = vm.mem.view_of(); assert m.len() == WHOLE || WHOLE == 0; ";
  private static String place(Fld v, String base, String off, int more) { int k = Integer.parseInt(off) + more; return "m[" + (v.isStatic ? base + (more == 0 ? "" : " + " + more) : base + ".to_u64()" + (k == 0 ? "" : " + " + k)) + "]"; }
  private static final String CLASS = "vm.cls(o)";
  String getter(Fld v, String t, String base, String off) {
    if (Model.wide(v.ty) && v.vol) return "vm.get" + v.ty + "v(" + base + ", " + off + ")";
    String l = ".load(std.sync.Ordering." + (v.vol ? "SeqCst" : "Relaxed") + ")", x = place(v, base, off, 0) + l;
    if (Model.isRef(v.ty)) return MEM + t + " { r: " + x + " }";
    switch (v.ty) {
      case "I": return MEM + x + ".to_i32()";
      case "Z": return MEM + x + " != 0";
      case "B": return MEM + x + ".to_i8()";
      case "S": return MEM + x + ".to_i16()";
      case "C": return MEM + x + ".to_u16()";
      case "F": return MEM + "std.f32.from_bits(" + x + ")";
      default: { String w = x + ".to_u64() | (" + place(v, base, off, 1) + l + ".to_u64() << 32)"; return MEM + (v.ty.equals("D") ? "std.f64.from_bits(" + w + ")" : "(" + w + ").to_i64()"); }
    }
  }
  String setter(Fld v, String base, String off, String order) {
    if (Model.wide(v.ty) && v.vol && order.equals("SeqCst")) return "vm.put" + v.ty + "v(" + base + ", " + off + ", v)";
    String a = place(v, base, off, 0) + ".store(", o = ", std.sync.Ordering." + order + ")";
    if (Model.isRef(v.ty)) return MEM + a + "v.r" + o;
    switch (v.ty) {
      case "I": case "C": return MEM + a + "v.to_u32()" + o;
      case "Z": return MEM + a + "if v { 1 } else { 0 }" + o;
      case "B": case "S": return MEM + a + "v.to_i32().to_u32()" + o;
      case "F": return MEM + a + "v.to_bits()" + o;
      default: return MEM + "let w = v.to_" + (v.ty.equals("D") ? "bits" : "u64") + "(); " + a + "w.to_u32()" + o + "; " + place(v, base, off, 1) + ".store((w >> 32).to_u32()" + o;
    }
  }

  String test(Cls c) {
    if (c.flat.equals("java.lang.Object")) return "o != 0";
    String user = Build.reached(c) ? "(k >= CLASS_COUNT && vm.isUser(k, C_" + c.name + "))" : null;
    if (!c.iface) return c.id == c.last ? user == null ? CLASS + " == C_" + c.name : "let k = " + CLASS + "; k == C_" + c.name + " || " + user : "let k = " + CLASS + "; " + (user == null ? "" : "(") + "k >= C_" + c.name + " && k <= " + c.last + (user == null ? "" : ") || " + user);
    Set<Cls> subs = new LinkedHashSet<>();
    w.allSubs(c, subs);
    TreeSet<Integer> ids = new TreeSet<>();
    for (Cls s : subs) if (!s.iface && !s.abs) ids.add(s.id);
    if (c.flat.equals("java.lang.Cloneable") || c.flat.equals("java.io.Serializable")) for (int i = 1; i <= 9; i++) ids.add(i);
    if (ids.isEmpty()) return user == null ? "false" : "let k = " + CLASS + "; " + user;
    // Numbers in ranges.
    StringBuilder s = new StringBuilder("let k = " + CLASS + "; ");
    String sep = "";
    for (Integer i = ids.first(); i != null; ) {
      int j = i;
      while (ids.contains(j + 1)) j++;
      s.append(sep).append(i == j ? "k == " + i : "(k >= " + i + " && k <= " + j + ")");
      sep = " || ";
      i = ids.higher(j);
    }
    if (user != null) s.append(sep).append(user);
    return s.toString();
  }

  private static final Pattern OWN = Pattern.compile("(?:\\b(\\w+) \\{ r: this\\.r \\}|\\bthis)\\.(\\w+)\\("), THIS = Pattern.compile("\\bthis\\b");
  private final Map<Meth, Boolean> leaks = new HashMap<>();
  /** Whether other code can get hold of the object while this constructor runs. */
  boolean leaks(Meth m) {
    if (m.body == null) return true;
    Boolean known = leaks.get(m);
    if (known != null) return known;
    leaks.put(m, true);
    String t = m.body.substring(m.body.indexOf("{\n")).replaceAll("//.*", "");
    boolean r = false;
    // Another constructor of the same object.
    for (Meth k : m.callees) {
      if (!k.ctor || !m.cls.isSubOf(k.cls)) continue;
      Matcher x = Pattern.compile("\\b" + k.cls.name + "\\." + k.name + "\\((?:\\w+ \\{ r: this\\.r \\}|this)(?=[,)])").matcher(t);
      if (!x.find()) continue;
      r |= leaks(k);
      t = x.replaceAll("(");
    }
    // Its own fields.
    StringBuilder rest = new StringBuilder();
    Matcher x = OWN.matcher(t);
    while (x.find()) {
      boolean field = false;
      for (Cls k = m.cls; k != null; k = k.sup) if (x.group(1) == null ? k == m.cls : k.name.equals(x.group(1)))
        for (Fld v : k.fields) field |= !v.isStatic && (x.group(2).equals(v.name) || x.group(2).equals(v.name + "set") || x.group(2).equals(v.name + "init"));
      x.appendReplacement(rest, field ? "(" : "this(");
    }
    x.appendTail(rest);
    r |= THIS.matcher(rest).find();
    leaks.put(m, r);
    return r;
  }

  /** `new`: makes the object, then runs the constructor on it. */
  void constructor(StringBuilder s, Meth m) {
    Cls c = m.cls;
    int fx = m.fx | Model.VM | Model.TH | Model.THR | Model.GC;
    StringBuilder ps = new StringBuilder(), as = new StringBuilder();
    for (int i = 0; i < m.params.size(); i++) {
      String n = "a" + i;
      ps.append(n).append(": ").append(bty(c, m.params.get(i))).append(", ");
      as.append(n).append(", ");
    }
    String args = as + ((m.fx & Model.VM) != 0 ? "vm, " : "") + ((m.fx & Model.TH) != 0 ? "mut th, " : "");
    if (args.endsWith(", ")) args = args.substring(0, args.length() - 2);
    String init = "this." + m.name + "(" + args + ")" + ((m.fx & Model.THR) != 0 ? "?" : "");
    s.append("pub fn ").append(c.name).append('.').append(m.name.replaceFirst("^init", "new")).append('(').append(ps).append("vm: VM, mut th: Th) -> ").append(c.name).append(Body.effects(fx)).append(" {\n");
    if (b.lasts(c)) {
      s.append("    let sf = th.enter(1, 1, vm)?\n");
      s.append("    let this = ").append(c.name).append(" { r: alloc(C_").append(c.name).append(", ").append(c.words).append(", vm, mut th)? }.keep(sf, 0, vm)\n");
      s.append("    Lasting.add(Object { r: this.r }, vm, mut th)?\n    th.sp = sf\n");
      s.append("    ").append(init).append("\n    published()\n    return this\n}\n");
    } else if ((m.fx & Model.GC) != 0) {
      s.append("    let sf = th.enter(1, 1, vm)?\n");
      s.append("    let this = ").append(c.name).append(" { r: alloc(C_").append(c.name).append(", ").append(c.words).append(", vm, mut th)? }.keep(sf, 0, vm)\n");
      s.append("    ").append(init).append("\n    published()\n    return leave(this, sf, mut th)\n}\n");
    } else {
      s.append("    let this = ").append(c.name).append(" { r: alloc(C_").append(c.name).append(", ").append(c.words).append(", vm, mut th)? }\n");
      s.append("    ").append(init).append("\n    published()\n    return this\n}\n");
    }
  }

  void starter(StringBuilder s, Cls c) {
    int fx = c.clinit.fx | Model.VM | Model.TH | Model.THR | Model.GC | Model.IO;
    s.append("@inline(always) pub fn ").append(c.name).append(".on(vm: VM, mut th: Th) -> view VM from { vm }").append(Body.effects(fx)).append(" { if vm.started(").append(c.initFlag).append(") { return vm }; ").append(c.name).append(".start(vm, mut th)?; vm }\n");
    s.append("@cold pub fn ").append(c.name).append(".start(vm: VM, mut th: Th)").append(Body.effects(fx)).append(" {\n");
    s.append("    if !initBegin(").append(c.initFlag).append(", C_").append(c.name).append(", vm, mut th)? { return () }\n");
    StringBuilder t = new StringBuilder();
    if (c.sup != null && c.sup.starter != null) t.append("        let _ = ").append(c.sup.starter.name).append(".on(vm, mut th)?\n");
    if (!c.iface) for (Cls i : Build.defaults(c)) t.append("        let _ = ").append(i.name).append(".on(vm, mut th)?\n");
    String args = ((c.clinit.fx & Model.VM) != 0 ? "vm" : "") + ((c.clinit.fx & Model.TH) != 0 ? ", mut th" : "");
    t.append("        ").append(c.name).append('.').append(c.clinit.name).append('(').append(args).append(')').append((c.clinit.fx & Model.THR) != 0 ? "?" : "").append('\n');
    if (t.indexOf(")?") < 0) s.append(t.toString().replace("        ", "    "));
    else s.append("    try {\n").append(t).append("    } catch { e => { fail initFailed(").append(c.initFlag).append(", C_").append(c.name).append(", e, vm, mut th) } }\n");
    s.append("    initEnd(").append(c.initFlag).append(", vm)\n}\n");
  }

  void lambda(StringBuilder s, Cls c) {
    Meth m = c.meths.values().iterator().next();
    s.append("\n// ").append(c.ifs.get(0).flat).append(" for ").append(c.lambda.impl == null ? "?" : c.lambda.impl.toString()).append('\n');
    object(s, c);
    StringBuilder ps = new StringBuilder();
    for (Fld v : c.fields) ps.append(v.jname).append(": ").append(bty(c, v.ty)).append(", ");
    s.append("pub fn ").append(c.name).append(".new(").append(ps).append("vm: VM, mut th: Th) -> ").append(c.name).append(" needs { Os } fails { Ex } {\n");
    s.append("    let this = ").append(c.name).append(" { r: alloc(C_").append(c.name).append(", ").append(c.words).append(", vm, mut th)? }\n");
    for (Fld v : c.fields) s.append("    vm.put").append(acc(v.ty)).append("(this.r, ").append(v.off).append(", ").append(v.jname).append(Model.isRef(v.ty) ? ".r" : "").append(")\n");
    s.append("    published()\n    return this\n}\n").append(m.body);
  }

  /** Classes and members that the program names but nobody has provided. */
  String absent() {
    StringBuilder s = new StringBuilder("namespace stla\n\n// Parts of the Java library that the program names and that do not exist here. Using one fails like a missing class.\n");
    List<Cls> l = new ArrayList<>(w.classes.values());
    l.sort(Comparator.comparing(c -> c.flat));
    for (Cls c : l) {
      if (c.missing) { s.append('\n').append(header(c)); object(s, c); }
      for (Meth m : c.meths.values()) {
        if (!m.absent) continue;
        String n = m.jname.equals("<init>") ? m.name.replaceFirst("^init", "new") : m.name;
        for (int k = 0; k < (m.jname.equals("<init>") ? 2 : 1); k++) {
          s.append("pub fn ").append(c.name).append('.').append(k == 0 ? n : m.name).append('(');
          for (int i = 0; i < m.params.size(); i++) s.append('a').append(i).append(": ").append(bty(c, m.params.get(i))).append(", ");
          s.append("vm: VM, mut th: Th)");
          String t = m.jname.equals("<init>") && k == 0 ? c.name : m.ret.equals("V") ? "" : bty(c, m.ret);
          s.append(t.isEmpty() ? "" : " -> " + t).append(" needs { Os } fails { Ex } { fail absent(").append(quote(c.flat.replace('.', '/'))).append(", vm, mut th) }\n");
        }
      }
    }
    return s.toString();
  }

  // ---------------------------------------------------------------- tables

  String classes() {
    StringBuilder s = new StringBuilder("namespace stla\n\n// Numbers of all classes. A class and its subclasses are a range.\n");
    List<Cls> l = new ArrayList<>(w.classes.values());
    l.sort(Comparator.comparingInt(c -> c.id));
    for (Cls c : l) s.append("pub const C_").append(c.name).append(": u32 = ").append(c.id).append('\n');
    Cls cls = w.classes.get("java.lang.Class");
    int words = cls == null ? 4 : cls.words;
    s.append("\npub const CLASS_COUNT: u32 = ").append(b.classCount).append('\n');
    s.append("pub const STATICS_END: u32 = ").append(b.staticEnd).append('\n');
    s.append("pub const CLASS_WORDS: u32 = ").append(words).append('\n');
    s.append("\n/// Whether objects of a class stay in memory, see Build.LASTING in the translator.\npub fn lasting(c: u32, vm: VM) -> bool { ").append(b.lasting().isEmpty() ? "false" : b.lasting().stream().map(k -> "vm.isSub(c, C_" + k.name + ")").collect(Collectors.joining(" || "))).append(" }\n");
    s.append("\n// For each class: number, superclass, last class below it, words, words with references, all interfaces, flags, name.\n// Flags: 1 interface, 2 abstract, 4 enum, 8 lambda, then how many of the interfaces it names itself, and from bit 16 on Java's.\n");
    s.append("pub const CLASS_TABLE: str = \"");
    for (Cls c : l) {
      List<Integer> refs = new ArrayList<>();
      for (Cls k = c; k != null; k = k.sup) for (Fld v : k.fields) if (!v.isStatic && Model.isRef(v.ty)) refs.add(v.off);
      Collections.sort(refs);
      Set<Cls> up = new LinkedHashSet<>(c.ifs);
      for (Cls k = c; k != null; k = k.sup) for (Cls i : k.ifs) { up.add(i); interfaces(i, up); }
      s.append(c.id).append(' ').append(c.sup == null ? 0 : c.sup.id).append(' ').append(c.last).append(' ').append(c.words).append(' ')
          .append(refs.isEmpty() ? "-" : refs.stream().map(String::valueOf).collect(Collectors.joining(","))).append(' ')
          .append(up.isEmpty() ? "-" : up.stream().map(i -> String.valueOf(i.id)).collect(Collectors.joining(","))).append(' ')
          .append((c.iface ? 1 : 0) | (c.abs ? 2 : 0) | (c.isEnum ? 4 : 0) | (c.lambda != null ? 8 : 0) | c.ifs.size() << 4 | (int) (c.flags & 0x761f) << 16).append(' ')
          .append(c.flat.replace("$", "$$")).append("\\n");
    }
    s.append("\"\n\n// Static fields with references.\npub const STATIC_REFS: str = \"");
    int n = 0;
    for (Cls c : l) for (Fld v : c.fields) if (v.isStatic && v.off != 0 && Model.isRef(v.ty)) s.append(n++ == 0 ? "" : ",").append(v.off);
    s.append(n == 0 ? "-" : "").append("\"\n\n// Static fields that start with a value.\npub fn staticImage(vm: VM) {\n");
    for (Cls c : l) for (Fld v : c.fields) {
      if (!v.isStatic || v.off == 0 || v.image == null || v.image instanceof Integer && Model.isRef(v.ty)) continue;
      String t = Emit.constText(v.image, v.ty);
      if (t.equals("0") || t.equals("false") || t.equals("0i64")) continue;
      s.append("    vm.put").append(v.ty).append('(').append(v.off).append(", 0, ").append(t).append(") // ").append(c.name).append('.').append(v.jname).append('\n');
    }
    return s.append("}\n").toString();
  }

  static void interfaces(Cls c, Set<Cls> out) { for (Cls k = c; k != null; k = k.sup) for (Cls i : k.ifs) if (out.add(i)) interfaces(i, out); }

  String dispatch() {
    StringBuilder s = new StringBuilder("namespace stla\n\n// Virtual calls: each function picks the method by the class of the object.\n");
    List<Cls> l = new ArrayList<>(w.classes.values());
    l.sort(Comparator.comparing(c -> c.flat));
    for (Cls c : l) for (Meth m : c.meths.values()) {
      Dispatch d = m.dispatch;
      if (d == null || !called.contains(d.name)) continue;
      int fx = d.fx | Model.VM | Model.THR;
      String user = null;
      if (d.open) { user = c.name + "." + m.name + "_u(this"; for (int i = 0; i < m.params.size(); i++) user += ", a" + i; user += ", vm, mut th)?"; user(s, c, m); }
      s.append(d.targets.size() < 4 ? "\n@inline(always) pub fn " : "\npub fn ").append(c.name).append('.').append(d.name).append("(this: ").append(c.name);
      for (int i = 0; i < m.params.size(); i++) s.append(", a").append(i).append(": ").append(bty(c, m.params.get(i)));
      s.append(", vm: VM").append((fx & Model.TH) != 0 ? ", mut th: Th" : "").append(')').append(m.ret.equals("V") ? "" : " -> " + bty(c, m.ret)).append(Body.effects(fx)).append(" {\n");
      Meth dflt = null;
      if (c.flat.equals("java.lang.Object") && d.targets.containsKey(m)) dflt = m;
      else for (Map.Entry<Meth, List<Cls>> e : d.targets.entrySet()) if (dflt == null || e.getValue().size() > d.targets.get(dflt).size()) dflt = e.getKey();
      if (d.targets.size() < 2) {
        if (user != null) s.append("    if vm.cls(this.r) >= CLASS_COUNT { return ").append(user).append(" }\n");
        if (dflt == null) s.append("    fail noMethod(this.r, vm)\n}\n");
        else s.append("    if this.r == 0 { fail npe() }\n    ").append(arm(dflt, m, d.targets.get(dflt))).append("\n}\n");
        continue;
      }
      s.append(d.outside ? "    let c = vm.cls(this.r)\n    let k = if c >= CLASS_COUNT { vm.above(c) } else { c }\n    match k {\n" : user != null ? "    let k = vm.cls(this.r)\n    match k {\n" : "    match vm.cls(this.r) {\n").append("        0 => fail npe(),\n");
      for (Map.Entry<Meth, List<Cls>> e : d.targets.entrySet()) {
        if (e.getKey() == dflt) continue;
        s.append("        ").append(e.getValue().stream().map(x -> "C_" + x.name).collect(Collectors.joining(" | "))).append(" => ").append(arm(e.getKey(), m, e.getValue())).append(",\n");
      }
      String last = arm(dflt, m, d.targets.get(dflt));
      s.append("        _ => ").append(user == null ? last : "if k >= CLASS_COUNT { " + user + " } else { " + last + " }").append(",\n    }\n}\n");
    }
    return s.toString();
  }

  final Map<String, Integer> selectors = new LinkedHashMap<>();
  /** Name and types of the methods that classes of the user can override, by number. */
  String selectors() {
    StringBuilder s = new StringBuilder("\n// Methods that classes of the user can override, by number.\npub const SELECTORS: str = \"");
    for (String k : selectors.keySet()) s.append(k.replace("$", "$$")).append("\\n");
    return s.append("\"\npub fn Interpreter.selectors(vm: VM, mut th: Th) -> Str needs { Os } fails { Ex } { newString(SELECTORS, vm, mut th)? }\n").toString();
  }
  int selector(Meth m) { return selectors.computeIfAbsent(m.jname + m.desc, x -> selectors.size()); }

  /** The way of a virtual call to a method of a class that the user brings: see `user` in the runtime. */
  void user(StringBuilder s, Cls c, Meth m) {
    StringBuilder as = new StringBuilder();
    int refs = 1, at = 1;
    for (int i = 0; i < m.params.size(); i++) {
      String t = m.params.get(i);
      if (Model.isRef(t)) refs |= 1 << at;
      as.append(", ").append(raw("a" + i, t));
      at++;
      if (Model.wide(t)) { as.append(", 0"); at++; }
    }
    if (Model.isRef(m.ret)) refs |= 1 << 31;
    if (at > 30) throw new IllegalStateException("too many parameters: " + m);
    s.append("\n@cold @overflow(wrap) fn ").append(c.name).append('.').append(m.name).append("_u(this: ").append(c.name);
    for (int i = 0; i < m.params.size(); i++) s.append(", a").append(i).append(": ").append(bty(c, m.params.get(i)));
    s.append(", vm: VM, mut th: Th)").append(m.ret.equals("V") ? "" : " -> " + bty(c, m.ret)).append(" needs { Os } fails { Ex } { ");
    String call = "user(" + selector(m) + ", [this.r.to_u64()" + as + "], " + Integer.toUnsignedString(refs) + ", vm, mut th)?";
    s.append(m.ret.equals("V") ? "let _ = " + call : unraw(call, m.ret, bty(c, m.ret))).append(" }\n");
  }
  /** A value as 64 bits, the way the interpreter keeps it. */
  static String raw(String x, String t) {
    switch (t.charAt(0)) {
      case 'I': return x + ".to_u32().to_u64()";
      case 'J': return x + ".to_u64()";
      case 'Z': return "(if " + x + " { 1u64 } else { 0u64 })";
      case 'B': case 'S': return x + ".to_i32().to_u32().to_u64()";
      case 'C': return x + ".to_u64()";
      case 'F': return x + ".to_bits().to_u64()";
      case 'D': return x + ".to_bits()";
      default: return x + ".r.to_u64()";
    }
  }
  static String unraw(String x, String t, String bty) {
    switch (t.charAt(0)) {
      case 'I': return x + ".to_u32().to_i32()";
      case 'J': return x + ".to_i64()";
      case 'Z': return x + ".to_u32() != 0";
      case 'B': return x + ".to_u32().to_i8()";
      case 'S': return x + ".to_u32().to_i16()";
      case 'C': return x + ".to_u32().to_u16()";
      case 'F': return "std.f32.from_bits(" + x + ".to_u32())";
      case 'D': return "std.f64.from_bits(" + x + ")";
      default: return bty + " { r: " + x + ".to_u32() }";
    }
  }

  String arm(Meth t, Meth decl, List<Cls> from) {
    StringBuilder s = new StringBuilder(t.cls.name).append('.').append(t.name).append('(').append(t.cls.name).append(" { r: this.r }");
    for (int i = 0; i < t.params.size(); i++) s.append(", a").append(i);
    if ((t.fx & Model.VM) != 0) s.append(", vm");
    if ((t.fx & Model.TH) != 0) s.append(", mut th");
    return s.append(')').append((t.fx & Model.THR) != 0 ? "?" : "").toString();
  }

  /** String constants live at fixed addresses behind the class objects, each followed by its characters. */
  String strings() {
    Cls str = w.classes.get("java.lang.String"), cls = w.classes.get("java.lang.Class");
    int sw = str.words, at = b.staticEnd + b.classCount * (cls == null ? 4 : cls.words);
    StringBuilder s = new StringBuilder("namespace stla\n\n// String constants. The runtime puts them into the heap in this order when it starts.\n");
    s.append("pub const LITERALS_START: u32 = ").append(at).append('\n');
    StringBuilder t = new StringBuilder();
    for (String k : b.literals.keySet()) {
      String q = quote(k);
      s.append("pub const ").append(b.litName(k)).append(": Str = Str { r: ").append(at).append(" } // ").append(q).append('\n');
      at += sw + 2 + (k.length() + 1) / 2;
      t.append(q, 1, q.length() - 1).append("\\n");
    }
    s.append("pub const LITERALS_END: u32 = ").append(at).append("\n\npub const LITERAL_TEXTS: str = \"").append(t).append("\"\n");
    return s.toString();
  }

  /** Java's texts for null, those that the program can need. */
  String nulls() throws IOException {
    Set<Integer> used = new TreeSet<>();
    Pattern number = Pattern.compile("\\b0x([0-9a-f]{7})\\b");
    StringBuilder all = new StringBuilder(), s = new StringBuilder("namespace stla\n\n// What Java says when something is null, by the number that the check in the program has.\npub const NULL_TEXTS: str = \"");
    for (Cls c : w.classes.values()) {
      List<Meth> ms = new ArrayList<>(c.meths.values());
      if (c.clinit != null) ms.add(c.clinit);
      for (Meth m : ms) {
        if (m.body != null) for (Matcher x = number.matcher(m.body); x.find(); ) used.add(Integer.parseInt(x.group(1), 16));
        for (String t : new TreeSet<>(m.nulls)) all.append(m.body != null && m.body.contains(b.site(m, t)) ? "used\t" : "-\t").append(c.flat).append('\t').append(m == c.clinit ? "<clinit>()V" : m.jname + m.desc).append('\t').append(t).append('\n');
      }
    }
    for (int k : used) if (b.nulls.containsKey(k)) { String q = quote(b.nulls.get(k)); s.append(String.format("%07x ", k)).append(q, 1, q.length() - 1).append("\\n"); }
    if (nulls != null) Files.writeString(nulls, all.toString());
    return s.append("\"\n").toString();
  }
  /** Where to list all texts by method, to compare them with class files. */
  static Path nulls;

  static Path resources;

  /** Files as strings: those that lie in the jar, or the big tables of the library. The version for browsers has no tables. */
  String files(String function, boolean tables) throws IOException {
    StringBuilder s = new StringBuilder("namespace stla\n\n// Files that are part of the program.\n\npub fn " + function + "(name: str) -> str {\n    match name {\n"), t = new StringBuilder();
    if (resources != null) try (Stream<Path> l = Files.walk(resources)) {
      int n = 0;
      for (Path p : l.filter(Files::isRegularFile).sorted().collect(Collectors.toList())) {
        String k = resources.relativize(p).toString();
        if (k.startsWith("tables/") != tables) continue;
        if (tables) k = k.substring(7);
        s.append("        \"").append(k).append("\" => ").append(tables ? "T_" : "R_").append(n).append(",\n");
        t.append("\n// ").append(k).append("\npub const ").append(tables ? "T_" : "R_").append(n++).append(": str = \"").append(Files.readString(p).replace("\\", "\\\\").replace("\"", "\\\"").replace("$", "$$").replace("\n", "\\n").replace("\r", "\\r").replace("\t", "\\t")).append("\"\n");
      }
    }
    return s.append("        _ => \"\",\n    }\n}\n").append(t).toString();
  }

  /** A Blood string. Other characters than printable ASCII are spelled as a tilde and four hex digits. */
  static String quote(String k) {
    StringBuilder r = new StringBuilder("\"");
    for (char ch : k.toCharArray()) {
      if (ch == '"' || ch == '\\') r.append('\\').append(ch);
      else if (ch == '$') r.append("$$");
      else if (ch < 32 || ch > 126) r.append(String.format("~%04x", (int) ch));
      else if (ch == '~') r.append("~007e");
      else r.append(ch);
    }
    return r.append('"').toString();
  }

  /** Lists the functions that the runtime has to provide. */
  void natives() throws IOException {
    StringBuilder s = new StringBuilder();
    for (Cls c : w.classes.values()) for (Meth m : c.meths.values()) {
      if (!m.nat || m.decl == null) continue;
      Body e = new Body(b, c, m);
      for (JCVariableDecl p : m.decl.params) e.names.put(p.sym, Build.local(p.name.toString()));
      s.append(e.signature(m.name, m.ret)).append('\n');
    }
    Files.createDirectories(dir.resolve("out"));
    Files.writeString(dir.resolve("out/natives.txt"), s.toString());
  }
}
