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
    fresh();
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
    file("gen/classes.blood", classes() + isTables());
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
      if (v.vol && called.contains(v.name + "init")) s.append("/// For an object that no other thread can see yet.\n@inline(always)").append(wrap(v)).append(" pub fn ").append(n).append('.').append(v.name).append("init(this: ").append(n).append(", v: ").append(t).append(", vm: VM) { ").append(setter(v, base, off, Model.wide(v.ty) ? "Relaxed" : "Release", asks(c, v))).append(" }\n");
      if (called.contains(v.name + "new") && asks(c, v)) s.append("/// For an object that was just made: nothing was collected since then.\n@inline(always) pub fn ").append(n).append('.').append(v.name).append("new(this: ").append(n).append(", v: ").append(t).append(", vm: VM) { ").append(setter(v, base, off, v.vol ? "Release" : "Relaxed", false)).append(" }\n");
      if (b.replaced(v) && called.contains(v.name + "put")) s.append("/// Somebody can still use what was there, so it stays.\npub fn ").append(n).append('.').append(v.name).append("put(this: ").append(n).append(", v: ").append(t).append(", vm: VM, mut th: Th) needs { Os } fails { Ex } { replace(this.r + ").append(v.off).append(", v.r, vm, mut th)?; vm.wrote(this.r) }\n");
      if (b.replaced(v) && called.contains(v.name + "own")) s.append("/// The same for an object that no other thread has yet, in its constructor: mostly nothing was there.\n@inline(always) pub fn ").append(n).append('.').append(v.name).append("own(this: ").append(n).append(", v: ").append(t).append(", vm: VM, mut th: Th) needs { Os } fails { Ex } { fill(this.r + ").append(v.off).append(", v.r, vm, mut th)?; vm.wrote(this.r) }\n");
      if (called.contains(v.name + "set")) s.append("@inline(always)").append(wrap(v)).append(" pub fn ").append(n).append('.').append(v.name).append("set(").append(self).append("v: ").append(t).append(", vm: VM) { ").append(setter(v, base, off, v.vol ? "SeqCst" : "Relaxed", asks(c, v))).append(" }\n");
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
  String setter(Fld v, String base, String off, String order, boolean asks) {
    if (Model.wide(v.ty) && v.vol && order.equals("SeqCst")) return "vm.put" + v.ty + "v(" + base + ", " + off + ", v)";
    String a = place(v, base, off, 0) + ".store(", o = ", std.sync.Ordering." + order + ")";
    // The collector has to look at an old object again that somebody has written a reference into. But objects of some classes are in a list from the start, so it finds them there: see `java.lang.Lasting`.
    if (Model.isRef(v.ty)) return MEM + a + "v.r" + o + (asks ? "; vm.wrote(this.r)" : "");
    switch (v.ty) {
      case "I": case "C": return MEM + a + "v.to_u32()" + o;
      case "Z": return MEM + a + "if v { 1 } else { 0 }" + o;
      case "B": case "S": return MEM + a + "v.to_i32().to_u32()" + o;
      case "F": return MEM + a + "v.to_bits()" + o;
      default: return MEM + "let w = v.to_" + (v.ty.equals("D") ? "bits" : "u64") + "(); " + a + "w.to_u32()" + o + "; " + place(v, base, off, 1) + ".store((w >> 32).to_u32()" + o;
    }
  }

  /** The class with `main` for a program that stands for a script of the original, else empty. */
  static String starts = "";
  /** Interfaces whose classes are in many ranges of numbers, with these numbers. */
  private final Map<String, TreeSet<Integer>> tables = new TreeMap<>();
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
    // Numbers in ranges, or for many ranges a table with a bit for each class.
    int ranges = 0; for (int i : ids) if (!ids.contains(i - 1)) ranges++;
    if (ranges > 8) { tables.put(c.name, ids); String t = "k < CLASS_COUNT && { let v: [u32] = IS_" + c.name + "; v[(k >> 5).to_u64()] >> (k & 31) & 1 != 0 }"; return "let k = " + CLASS + "; " + (user == null ? t : "(" + t + ") || " + user); }
    List<String> l = new ArrayList<>();
    for (Integer i = ids.first(); i != null; ) {
      int j = i;
      while (ids.contains(j + 1)) j++;
      l.add(i == j ? "k == " + i : "(k >= " + i + " && k <= " + j + ")");
      i = ids.higher(j);
    }
    if (user != null) l.add(user);
    return "let k = " + CLASS + "; " + any(l);
  }
  /** One of these. Blood reads a long row as one inside of the other, and there is a limit for that: so it gets parts of 64. */
  private static String any(List<String> l) {
    if (l.size() <= 64) return String.join(" || ", l);
    List<String> r = new ArrayList<>();
    for (int i = 0; i < l.size(); i += 64) r.add("(" + String.join(" || ", l.subList(i, Math.min(l.size(), i + 64))) + ")");
    return any(r);
  }

  private static final Pattern OWN = Pattern.compile("(?:\\b(\\w+) \\{ r: this\\.r \\}|\\bthis)\\.(\\w+)\\("), THIS = Pattern.compile("\\bthis\\b");
  private final Map<Meth, Boolean> leaks = new HashMap<>();
  /** Whether other code can get hold of the object while this constructor runs. */
  boolean leaks(Meth m) {
    if (m.body == null) return true;
    Boolean known = leaks.get(m);
    if (known != null) return known;
    leaks.put(m, true);
    boolean r = shows(m, m.body.substring(m.body.indexOf("{\n")));
    leaks.put(m, r);
    return r;
  }
  /** Whether other code can get hold of the object of this constructor in a part of its text. */
  private boolean shows(Meth m, String t) {
    t = t.replaceAll("//.*", "");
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
        for (Fld v : k.fields) field |= !v.isStatic && (x.group(2).equals(v.name) || x.group(2).equals(v.name + "set") || x.group(2).equals(v.name + "init") || b.replaced(v) && x.group(2).equals(v.name + "put"));
      x.appendReplacement(rest, field ? "(" : "this(");
    }
    x.appendTail(rest);
    return r | THIS.matcher(rest).find();
  }
  /** How many lines of a constructor run before other code can get hold of its object: up to the statement of its body in which that happens, if it does. */
  private int alone(final Meth m, final List<String> l) {
    int from = 0;
    for (int i = 0; i < l.size(); i++) if (!note(l.get(i))) { if (BEGINS.matcher(l.get(i)).find()) from = i; if (shows(m, l.get(i))) return from; }
    return l.size();
  }
  /** A line with which a statement of the body begins, and not a part of one. */
  private static final Pattern BEGINS = Pattern.compile("^ {4}[^ })\\]]");

  private static final Pattern THREAD = Pattern.compile("\\bth\\b"), LOOP = Pattern.compile("^( *)(?:while|loop|for)\\b.*\\{$");
  /** How many lines of a method run before anything can be collected. For that a function needs the thread. In a loop where one does, no line counts: it can come again after that. */
  private static int quiet(List<String> l) {
    for (int i = 0; i < l.size(); i++) {
      if (note(l.get(i))) continue;
      if (THREAD.matcher(l.get(i)).find()) return i;
      Matcher x = LOOP.matcher(l.get(i));
      if (x.find()) for (int j = i + 1; !l.get(j).startsWith(x.group(1) + "}"); j++) if (!note(l.get(j)) && THREAD.matcher(l.get(j)).find()) return i;
    }
    return l.size();
  }
  private static boolean note(String t) { return t.stripLeading().startsWith("//"); }
  /**
   * An object that was just made is not old, as long as nothing was collected since then. So what a constructor writes into it before anything can be needs no question (`VM.wrote`). For that, no object is old when one of its constructors begins: `new` has just made it, and
   * who runs one later, because its arguments had to be made first or the object was there already, says so right before (`VM.again`). tests/Roots.java checks both in the finished code.
   */
  private void fresh() {
    for (Cls c : w.classes.values()) for (Meth m : c.meths.values()) if (m.ctor && m.body != null) {
      int at = m.body.indexOf("{\n") + 2;
      List<String> l = new ArrayList<>(m.body.substring(at).lines().toList());
      int n = quiet(l); boolean seen = leaks(m);
      if (b.lasts(c)) {
        final int k = alone(m, l);
        for (int i = 0; i < k; i++) if (!note(l.get(i))) l.set(i, owned(m, l.get(i)));
        // Who gets the object before its constructor is through finds these arrays finished, on ARM too. For all others the fence behind the constructor does that.
        if (k > 0 && k < l.size()) { l.add(k, "    published()"); if (n >= k) n++; }
      }
      for (int i = 0; i < l.size(); i++) if (!note(l.get(i))) {
        if (i < n) { l.set(i, silent(m, l.get(i), seen)); continue; }
        for (Meth k : m.callees) if (k.ctor && c.isSubOf(k.cls)) l.set(i, later(l.get(i), k, i > n));
      }
      m.body = m.body.substring(0, at) + String.join("\n", l) + "\n";
    }
  }
  /** Where a line runs the constructor `k` for the object of its own constructor: if something can have been collected by then, before the line (`old`) or in it, it says so when the arguments are there. */
  private static String later(String t, Meth k, boolean old) {
    Matcher x = Pattern.compile("\\b" + Pattern.quote(k.cls.name + "." + k.name) + "\\((?=(?:this|\\w+ \\{ r: this\\.r \\})[,)])").matcher(t);
    if (!x.find()) return t;
    int i = close(t, x.end()), end = t.startsWith(", mut th", i - 8) ? i - 8 : i;
    if (i == t.length()) throw new IllegalStateException("a constructor over several lines: " + t);
    if (!t.startsWith(", vm", end - 4) || !old && !THREAD.matcher(t.substring(0, end)).find()) return t;
    return t.substring(0, end) + ".again(this.r)" + t.substring(end);
  }
  /** Where the bracket ends that begins before `i`; the end of the line if it isn't there. */
  private static int close(String t, int i) { for (int d = 1; i < t.length(); i++) { char c = t.charAt(i); if (c == '(') d++; else if (c == ')' && --d == 0) break; } return i; }
  /** The line without questions for the object of the constructor. If the call goes on in the next line, something can be collected before it writes. */
  private String silent(Meth m, String t, boolean seen) {
    StringBuilder s = new StringBuilder(); Matcher x = OWN.matcher(t); int at = 0;
    while (x.find()) {
      Fld f = null;
      for (Cls k = m.cls; k != null; k = k.sup) if (x.group(1) == null ? k == m.cls : k.name.equals(x.group(1))) for (Fld v : k.fields) if (asks(k, v) && x.group(2).equals(v.name + (v.vol ? "init" : "set")) && !(v.vol && seen)) f = v;
      if (f == null || close(t, x.end()) == t.length()) continue;
      s.append(t, at, x.start(2)).append(f.name).append("new"); at = x.end(2);
    }
    return s.append(t.substring(at)).toString();
  }
  /**
   * The line with plain stores for arrays that could be replaced (`FIELD_put`), as long as only this thread has the object. Mostly there is nothing yet, or the same array: then nothing has to stay, and no other thread can write at the same moment. If there is another one, it's done as always.
   */
  private String owned(final Meth m, final String t) {
    final StringBuilder s = new StringBuilder(); final Matcher x = OWN.matcher(t); int at = 0;
    while (x.find()) for (Cls k = m.cls; k != null; k = k.sup) if (x.group(1) == null ? k == m.cls : k.name.equals(x.group(1))) for (final Fld v : k.fields) if (b.replaced(v) && x.group(2).equals(v.name + "put") && close(t, x.end()) < t.length()) { s.append(t, at, x.start(2)).append(v.name).append("own"); at = x.end(2); }
    return s.append(t.substring(at)).toString();
  }
  /** Whether who writes this field has to ask if the object is old: not for a reference to one that stays in any case, and not for an object that the collector always looks at. */
  private boolean asks(Cls c, Fld v) { return Model.isRef(v.ty) && !v.isStatic && !b.lasts(v.ty) && !b.busy(c); }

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
    String alloc = c.flat.equals("java.util.concurrent.atomic.AtomicLong") ? "allocWide" : "alloc";
    if (b.lasts(c)) {
      // Something can be collected before the constructor begins.
      if ((m.fx & Model.VM) != 0) init = "this." + m.name + "(" + as + "vm.again(this.r)" + ((m.fx & Model.TH) != 0 ? ", mut th" : "") + ")" + ((m.fx & Model.THR) != 0 ? "?" : "");
      s.append("    let sf = th.enter(1, 1, vm)?\n");
      s.append("    let this = ").append(c.name).append(" { r: ").append(alloc).append("(C_").append(c.name).append(", ").append(c.words).append(", vm, mut th)? }.keep(sf, 0, vm)\n");
      s.append("    Lasting.add(Object { r: this.r }, vm, mut th)?\n    th.sp = sf\n");
      s.append("    ").append(init).append("\n    published()\n    return this\n}\n");
    } else if ((m.fx & Model.GC) != 0) {
      s.append("    let sf = th.enter(1, 1, vm)?\n");
      s.append("    let this = ").append(c.name).append(" { r: ").append(alloc).append("(C_").append(c.name).append(", ").append(c.words).append(", vm, mut th)? }.keep(sf, 0, vm)\n");
      s.append("    ").append(init).append("\n    published()\n    return leave(this, sf, mut th)\n}\n");
    } else {
      s.append("    let this = ").append(c.name).append(" { r: ").append(alloc).append("(C_").append(c.name).append(", ").append(c.words).append(", vm, mut th)? }\n");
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
    s.append("/// The class with `main` if the program stands for a script, see runtime/native/launcher.blood.\npub const STARTS: str = \"").append(starts).append("\"\n");
    s.append("\n/// Whether objects of a class stay in memory, see Build.LASTING in the translator.\npub fn lasting(c: u32, vm: VM) -> bool { ").append(b.lasting().isEmpty() ? "false" : b.lasting().stream().map(k -> "vm.isSub(c, C_" + k.name + ")").collect(Collectors.joining(" || "))).append(" }\n");
    s.append("\n/// Whether the collector looks at objects of a class each time, see Build.BUSY in the translator; and the same for a class of the user.\n@inline(always) pub fn busy(c: u32) -> bool { ").append(b.busy().isEmpty() ? "false" : b.busy().stream().map(k -> k.id == k.last ? "c == C_" + k.name : "c >= C_" + k.name + " && c <= " + k.last).collect(Collectors.joining(" || "))).append(" }\n");
    s.append("pub fn busyUser(c: u32, vm: VM) -> bool { ").append(b.busy().isEmpty() ? "false" : b.busy().stream().map(k -> "vm.isUser(c, C_" + k.name + ")").collect(Collectors.joining(" || "))).append(" }\n");
    s.append("\n/// Initializes the classes that begin with the program, see Build.EAGER in the translator.\npub fn beginning(vm: VM, mut th: Th) needs { Os } fails { Ex } {\n");
    for (Cls c : b.eager()) s.append("    let _ = ").append(c.name).append(".on(vm, mut th)?\n");
    s.append("    return ()\n}\n");
    // Numbers, so that nobody has to read a text when the program starts.
    s.append("\n// For each class eight numbers: superclass, last class below it, words, flags, and where its words with references, its interfaces (all of them) and its name begin in the lists behind this one, and the next class whose name has the same hash, or 0.\n// Flags: 1 interface, 2 abstract, 4 enum, 8 lambda, then how many of the interfaces it names itself, and from bit 16 on Java's.\n");
    int[][] of = new int[b.classCount + 1][8];
    for (int i = 0; i < b.classCount; i++) { of[i][1] = i; of[i][2] = 1; }
    List<Integer> refs = new ArrayList<>(), ifs = new ArrayList<>();
    StringBuilder names = new StringBuilder();
    Integer[] heads = new Integer[4096];
    Arrays.fill(heads, 0);
    int at = 0, length = 0;
    for (Cls c : l) {
      for (; at <= c.id; at++) { of[at][4] = refs.size(); of[at][5] = ifs.size(); of[at][6] = length; }
      List<Integer> r = new ArrayList<>();
      for (Cls k = c; k != null; k = k.sup) for (Fld v : k.fields) if (!v.isStatic && Model.isRef(v.ty)) r.add(v.off);
      Collections.sort(r);
      refs.addAll(r);
      Set<Cls> up = new LinkedHashSet<>(c.ifs);
      for (Cls k = c; k != null; k = k.sup) for (Cls i : k.ifs) { up.add(i); interfaces(i, up); }
      for (Cls i : up) ifs.add(i.id);
      int[] n = of[c.id];
      n[0] = c.sup == null ? 0 : c.sup.id;
      n[1] = c.last;
      n[2] = c.words;
      n[3] = (c.iface ? 1 : 0) | (c.abs ? 2 : 0) | (c.isEnum ? 4 : 0) | (c.lambda != null ? 8 : 0) | c.ifs.size() << 4 | (int) (c.flags & 0x761f) << 16;
      int h = 0;
      for (byte x : c.flat.getBytes(java.nio.charset.StandardCharsets.UTF_8)) h = h * 31 + x;
      h = (h ^ h >>> 16) & 4095;
      n[7] = heads[h];
      heads[h] = c.id;
      names.append(c.flat.replace("$", "$$"));
      length += c.flat.length();
    }
    for (; at <= b.classCount; at++) { of[at][4] = refs.size(); of[at][5] = ifs.size(); of[at][6] = length; }
    s.append("pub const CLASS_FACTS: [u32; ").append(of.length * 8).append("] = [");
    for (int i = 0; i < of.length; i++) { s.append(i == 0 ? "\n" : ",\n"); for (int k = 0; k < 8; k++) s.append(k == 0 ? "" : ", ").append(of[i][k]); }
    s.append("]\n");
    s.append("\n// The first class for each hash, see `Class.find` in runtime/natives.blood.\n");
    numbers(s, "CLASS_HASHES", Arrays.asList(heads));
    numbers(s, "CLASS_REFS", refs);
    numbers(s, "CLASS_IFS", ifs);
    s.append("pub const CLASS_NAMES: str = \"").append(names).append("\"\n\n// Static fields with references.\n");
    List<Integer> fields = new ArrayList<>();
    for (Cls c : l) for (Fld v : c.fields) if (v.isStatic && v.off != 0 && Model.isRef(v.ty)) fields.add(v.off);
    numbers(s, "STATIC_REFS", fields);
    s.append("\n// Static fields that start with a value.\npub fn staticImage(vm: VM) {\n");
    for (Cls c : l) for (Fld v : c.fields) {
      if (!v.isStatic || v.off == 0 || v.image == null || v.image instanceof Integer && Model.isRef(v.ty)) continue;
      String t = Emit.constText(v.image, v.ty);
      if (t.equals("0") || t.equals("false") || t.equals("0i64")) continue;
      s.append("    vm.put").append(v.ty).append('(').append(v.off).append(", 0, ").append(t).append(") // ").append(c.name).append('.').append(v.jname).append('\n');
    }
    return s.append("}\n").toString();
  }

  /** A list of numbers. A zero stands behind it, because it can't be empty. */
  private String isTables() {
    StringBuilder s = new StringBuilder(); if (!tables.isEmpty()) s.append("\n// Interfaces with their classes: bit k % 32 of number k / 32 for class k.\n");
    tables.forEach((n, ids) -> { int[] w = new int[(b.classCount + 31) / 32]; for (int i : ids) w[i >> 5] |= 1 << (i & 31); s.append("pub const IS_").append(n).append(": [u32; ").append(w.length).append("] = ["); for (int i = 0; i < w.length; i++) s.append(i == 0 ? "" : i % 20 == 0 ? ",\n" : ", ").append(Integer.toUnsignedString(w[i])); s.append("]\n"); });
    return s.toString();
  }
  private static void numbers(StringBuilder s, String name, List<Integer> l) {
    s.append("pub const ").append(name).append(": [u32; ").append(l.size() + 1).append("] = [");
    for (int i = 0; i < l.size(); i++) s.append(l.get(i)).append(i % 20 == 19 ? ",\n" : ", ");
    s.append("0]\n");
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
      if (d.targets.size() > SPLIT) { split(s, c, m, d, dflt, user, fx); continue; }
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

  /** Blood's checker takes a time that grows with the square of the arms of a `match`: a minute for 4,000. So a call with more targets than this first looks in which range the class's number is. */
  static final int SPLIT = 256, PART = 64;
  private void split(StringBuilder s, Cls c, Meth m, Model.Dispatch d, Meth dflt, String user, int fx) {
    Map<Integer, Meth> by = new TreeMap<>();
    d.targets.forEach((t, l) -> { if (t != dflt) for (Cls x : l) by.put(x.id, t); });
    Map<Integer, String> names = new HashMap<>(); d.targets.values().forEach(l -> l.forEach(x -> names.put(x.id, "C_" + x.name)));
    List<Integer> ids = new ArrayList<>(by.keySet()); List<List<Integer>> parts = new ArrayList<>();
    for (int i = 0; i < ids.size(); i += PART) parts.add(ids.subList(i, Math.min(i + PART, ids.size())));
    String last = arm(dflt, m, d.targets.get(dflt)), rest = user == null ? last : "if k >= CLASS_COUNT { " + user + " } else { " + last + " }", args = "this", ps = "this: " + c.name;
    for (int i = 0; i < m.params.size(); i++) { args += ", a" + i; ps += ", a" + i + ": " + bty(c, m.params.get(i)); }
    args += ", k, vm" + ((fx & Model.TH) != 0 ? ", mut th" : ""); ps += ", k: u32, vm: VM" + ((fx & Model.TH) != 0 ? ", mut th: Th" : "");
    s.append(d.outside ? "    let c = vm.cls(this.r)\n    let k = if c >= CLASS_COUNT { vm.above(c) } else { c }\n" : "    let k = vm.cls(this.r)\n").append("    if k == 0 { fail npe() }\n");
    ranges(s, c.name + "." + d.name, args, parts, names, 0, parts.size(), 1); s.append("}\n");
    for (int n = 0; n < parts.size(); n++) {
      s.append("\nfn ").append(c.name).append('.').append(d.name).append("_p").append(n).append('(').append(ps).append(')').append(m.ret.equals("V") ? "" : " -> " + bty(c, m.ret)).append(Body.effects(fx)).append(" {\n    match k {\n");
      Map<Meth, List<Integer>> arms = new LinkedHashMap<>(); for (int x : parts.get(n)) arms.computeIfAbsent(by.get(x), t -> new ArrayList<>()).add(x);
      arms.forEach((t, l) -> s.append("        ").append(l.stream().map(names::get).collect(Collectors.joining(" | "))).append(" => ").append(arm(t, m, d.targets.get(t))).append(",\n"));
      s.append("        _ => ").append(rest).append(",\n    }\n}\n");
    }
  }
  private static void ranges(StringBuilder s, String f, String args, List<List<Integer>> parts, Map<Integer, String> names, int from, int to, int in) {
    String t = "    ".repeat(in);
    if (to - from == 1) { s.append(t).append(f).append("_p").append(from).append('(').append(args).append(")?\n"); return; }
    int m = (from + to) / 2; s.append(t).append("if k < ").append(names.get(parts.get(m).get(0))).append(" {\n"); ranges(s, f, args, parts, names, from, m, in + 1); s.append(t).append("} else {\n"); ranges(s, f, args, parts, names, m, to, in + 1); s.append(t).append("}\n");
  }

  final Map<String, Integer> selectors = new LinkedHashMap<>();
  /** Name and types of the methods that classes of the user can override, by number. */
  String selectors() {
    StringBuilder s = new StringBuilder("\n// Methods that classes of the user can override, by number: where each text begins, and where the last one ends.\n"), t = new StringBuilder();
    List<Integer> at = new ArrayList<>();
    int n = 0;
    for (String k : selectors.keySet()) { at.add(n); n += k.getBytes(java.nio.charset.StandardCharsets.UTF_8).length; t.append(k.replace("$", "$$")); }
    at.add(n);
    numbers(s, "SELECTORS_AT", at);
    return s.append("pub const SELECTORS: str = \"").append(t).append("\"\n").toString();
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

  /** String constants live at fixed addresses behind the class objects, each followed by its characters: the words as they are in the heap, so that they only have to be copied. */
  String strings() {
    Cls str = w.classes.get("java.lang.String"), cls = w.classes.get("java.lang.Class");
    int from = b.staticEnd + b.classCount * (cls == null ? 4 : cls.words), at = from, value = 0, hash = 0;
    for (Fld v : str.fields) if (!v.isStatic) { if (v.jname.equals("value")) value = v.off; else if (v.jname.equals("hash")) hash = v.off; else throw new IllegalStateException("a field of String that its constants do not have: " + v.jname); }
    StringBuilder s = new StringBuilder("namespace stla\n\n// String constants. The runtime puts them into the heap in this order when it starts.\n");
    s.append("pub const LITERALS_START: u32 = ").append(at).append('\n');
    List<Integer> t = new ArrayList<>();
    int size = 1024;
    while (size < 2 * b.literals.size()) size *= 2;
    Integer[] places = new Integer[size];
    Arrays.fill(places, 0);
    for (String k : b.literals.keySet()) {
      int h = k.hashCode();
      for (h = (h ^ h >>> 16) & size - 1; places[h] != 0; h = h + 1 & size - 1) { }
      places[h] = at;
      s.append("pub const ").append(b.litName(k)).append(": Str = Str { r: ").append(at).append(" } // ").append(quote(k)).append('\n');
      int[] n = new int[str.words + 2 + (k.length() + 1) / 2];
      n[0] = str.id;
      n[value] = at + str.words;
      n[hash] = k.hashCode();
      n[str.words] = CHARS;
      n[str.words + 1] = k.length();
      // Two chars go into a word.
      for (int i = 0; i < k.length(); i++) n[str.words + 2 + i / 2] |= k.charAt(i) << 16 * (i % 2);
      for (int i : n) t.add(i);
      at += n.length;
    }
    s.append("pub const LITERALS_END: u32 = ").append(at).append("\n\npub const LITERAL_WORDS: [u32; ").append(at - from).append("] = [");
    for (int i = 0; i < t.size(); i++) s.append(i == 0 ? "" : i % 20 == 0 ? ",\n" : ", ").append(Integer.toUnsignedString(t.get(i)));
    s.append("]\n\n// Where the constants are, by their hash codes, see `Native.literal` in runtime/natives.blood. How many places there are is a power of two.\n");
    numbers(s, "LITERAL_PLACES", Arrays.asList(places));
    return s.toString();
  }
  /** The class of an array of chars: `A_CHAR` in runtime/heap.blood. */
  private static final int CHARS = 4;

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
