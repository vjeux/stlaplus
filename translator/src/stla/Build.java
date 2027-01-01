package stla;

import com.sun.tools.javac.code.*;
import com.sun.tools.javac.code.Symbol.*;
import com.sun.tools.javac.tree.*;
import com.sun.tools.javac.tree.JCTree.*;
import java.util.*;
import stla.Model.*;

/** Fills the model from javac's trees: hierarchy, members, names, class numbers and object layouts. */
final class Build {
  final Model w = new Model();
  final List<Front> fronts;
  final LinkedHashMap<String, Integer> literals = new LinkedHashMap<>();
  /** Bump when the runtime's fixed addresses change: words 0..15 stay zero. */
  static final int STATICS = 16;
  int staticEnd;
  int classCount;

  Build(List<Front> fronts) { this.fronts = fronts; }

  Model run() {
    for (Front f : fronts) for (Front.Unit u : f.units) for (JCClassDecl d : u.classes) declare(u, d);
    for (Front f : fronts) for (Front.Unit u : f.units) for (JCClassDecl d : u.classes) hierarchy(u, w.classes.get(d.sym.flatname.toString()));
    for (Cls c : List.copyOf(w.classes.values())) if (c.decl != null) members(c);
    for (Cls c : List.copyOf(w.classes.values())) if (c.decl != null) scan(c);
    images();
    // Classes that the user brings can write these.
    int seen = Flags.PUBLIC | Flags.PROTECTED;
    for (Cls c : w.classes.values()) for (Fld v : c.fields) if (v.decl != null && !v.fin && (v.decl.sym.flags() & seen) != 0 && (c.flags & seen) != 0) v.neverReassigned = false;
    for (Cls c : List.copyOf(w.classes.values())) for (Cls s : supers(c)) s.subs.add(c);
    starters();
    names();
    number();
    layout();
    nameLiterals();
    lambdaTargets();
    return w;
  }

  static List<Cls> supers(Cls c) { List<Cls> r = new ArrayList<>(c.ifs); if (c.sup != null) r.add(0, c.sup); return r; }

  void declare(Front.Unit u, JCClassDecl d) {
    Cls c = new Cls();
    c.flat = d.sym.flatname.toString();
    c.decl = d;
    c.unit = u;
    c.library = u.library;
    c.declared = true;
    c.flags = d.sym.flags();
    c.iface = (c.flags & Flags.INTERFACE) != 0;
    c.abs = (c.flags & Flags.ABSTRACT) != 0;
    c.isEnum = (c.flags & Flags.ENUM) != 0;
    if (w.classes.put(c.flat, c) != null) throw new IllegalStateException("two classes " + c.flat);
  }

  void hierarchy(Front.Unit u, Cls c) {
    Front f = u.front;
    Type s = c.decl.sym.getSuperclass();
    if (s.hasTag(TypeTag.CLASS)) c.sup = w.cls(f, (ClassSymbol) s.tsym);
    else if (!c.flat.equals("java.lang.Object")) c.sup = w.cls(f, (ClassSymbol) f.syms.objectType.tsym);
    for (Type i : c.decl.sym.getInterfaces()) c.ifs.add(w.cls(f, (ClassSymbol) i.tsym));
  }

  void members(Cls c) {
    Front f = c.unit.front;
    boolean needsClinit = false;
    for (JCTree t : c.decl.defs) {
      if (t instanceof JCMethodDecl) {
        JCMethodDecl d = (JCMethodDecl) t;
        Meth m = new Meth();
        m.cls = c;
        m.decl = d;
        m.jname = d.name.toString();
        m.flags = d.sym.flags();
        m.isStatic = d.sym.isStatic();
        m.ctor = m.jname.equals("<init>");
        m.nat = (m.flags & Flags.NATIVE) != 0;
        m.params = new ArrayList<>();
        for (JCVariableDecl p : d.params) m.params.add(Model.desc(f, p.sym.type));
        m.ret = Model.desc(f, d.sym.externalType(f.types).getReturnType());
        m.desc = "(" + String.join("", m.params) + ")" + m.ret;
        if (m.nat) m.fx = nativeEffects(m);
        if (c.meths.put(m.jname + m.desc, m) != null) throw new IllegalStateException("two methods " + m);
      } else if (t instanceof JCVariableDecl) {
        JCVariableDecl d = (JCVariableDecl) t;
        Fld v = new Fld();
        v.cls = c;
        v.decl = d;
        v.jname = d.name.toString();
        v.ty = Model.desc(f, d.sym.type);
        v.isStatic = d.sym.isStatic();
        v.fin = (d.sym.flags() & Flags.FINAL) != 0;
        v.vol = (d.sym.flags() & Flags.VOLATILE) != 0;
        v.constant = d.sym.getConstValue();
        c.fields.add(v);
        c.fieldByName.put(v.jname, v);
        if (v.isStatic && d.init != null && !isAssertFlag(v) && v.constant == null) {
          // A constant initializer goes to the static image; anything else has to run.
          Object k = d.init.type == null ? null : d.init.type.constValue();
          if (d.init instanceof JCLiteral && ((JCLiteral) d.init).typetag == TypeTag.BOT && !needsClinit) v.image = 0;
          else if (k != null && !Model.isRef(v.ty) && !needsClinit) v.image = coerceConst(k, v.ty);
          else needsClinit = true;
        }
      } else if (t instanceof JCBlock) {
        if ((((JCBlock) t).flags & Flags.STATIC) != 0 && !((JCBlock) t).stats.isEmpty()) needsClinit = true;
      }
    }
    if (needsClinit) c.clinit = clinit(c);
  }

/** The initializer of a superclass runs before that of the class and can look at its fields: they have no values yet. */
void images() {
  for (Cls c : w.classes.values()) {
    boolean before = !c.iface && !defaults(c).isEmpty();
    for (Cls k = c.sup; k != null; k = k.sup) before |= k.clinit != null;
    if (!before) continue;
    for (Fld v : c.fields) if (v.image != null) { v.image = null; if (c.clinit == null) c.clinit = clinit(c); }
  }
}

/** Java initializes the superclass first, and those superinterfaces that have default methods. */
  void starters() {
    for (Cls c : List.copyOf(w.classes.values())) starter(c, new HashSet<>());
    for (Cls c : eager()) c.eager = true;
  }

  /**
   * Classes that are initialized when the program starts, in this order. Else each method that uses one of their fields has to ask whether that has happened, and to do it if not. Then the collector could run there, so the method needs a frame, and so does each one that calls it: every constructor of a value
   * of TLC asks for `CostModel.DO_NOT_RECORD`. Nobody may be able to notice when the initializer of such a class runs: it only makes objects, doesn't read anything that can change, and can't fail.
   */
  private static final String[] EAGER = System.getProperty("eager", "tlc2.tool.coverage.CostModel").split(",");
  /** Those of them that this program has. */
  List<Cls> eager() { List<Cls> l = new ArrayList<>(); for (String s : EAGER) { Cls c = w.classes.get(s); if (c != null && c.starter == c) l.add(c); } return l; }

  final Set<Cls> started = new HashSet<>();

  Cls starter(Cls c, Set<Cls> seen) {
    if (c.clinit != null || c.iface) { started.add(c); return c.starter = c.clinit != null ? c : null; }
    if (!started.add(c)) return c.starter;
    Set<Cls> up = new LinkedHashSet<>();
    if (c.sup != null) up.add(starter(c.sup, seen));
    up.addAll(defaults(c));
    up.remove(null);
    if (up.size() > 1) c.clinit = clinit(c);
    return c.starter = up.size() == 1 ? up.iterator().next() : c.clinit != null ? c : null;
  }

  /** Superinterfaces of a class with an initializer and default methods. */
  static Set<Cls> defaults(Cls c) {
    Set<Cls> r = new LinkedHashSet<>();
    for (Cls i : c.ifs) {
      r.addAll(defaults(i));
      boolean dflt = false;
      for (Meth m : i.meths.values()) dflt |= !m.isStatic && !m.isAbstract();
      if (dflt && i.clinit != null) r.add(i);
    }
    return r;
  }

  static Meth clinit(Cls c) {
    Meth m = new Meth();
    m.cls = c;
    m.jname = "<clinit>";
    m.params = List.of();
    m.ret = "V";
    m.desc = "()V";
    m.isStatic = true;
    m.flags = Flags.STATIC | Flags.PRIVATE;
    return m;
  }

  static boolean isAssertFlag(Fld v) { return v.jname.equals("$assertionsDisabled"); }

  /** A constant converted the way Java converts it. javac keeps chars and booleans as Integer in types. */
  static Object coerceConst(Object k, String to) {
    if (k instanceof Boolean) return k;
    Number n = k instanceof Character ? Integer.valueOf((Character) k) : (Number) k;
    switch (to) {
      case "D": return n.doubleValue();
      case "F": return n.floatValue();
      case "J": return n.longValue();
      case "I": return n.intValue();
      case "S": return (int) (short) n.intValue();
      case "B": return (int) (byte) n.intValue();
      case "C": return (int) (char) n.intValue();
      case "Z": return n;
      default: throw new IllegalStateException("constant " + k + " to " + to);
    }
  }

  /** `@Fx("vm th io thr gc spin")` on a native method says what its Blood code uses. */
  int nativeEffects(Meth m) {
    for (JCAnnotation a : m.decl.mods.annotations) {
      if (!a.annotationType.type.tsym.getSimpleName().contentEquals("Fx")) continue;
      JCExpression e = a.args.head;
      if (e instanceof JCAssign) e = ((JCAssign) e).rhs;
      int fx = 0;
      for (String s : e.type.constValue() == null ? ((String) ((JCLiteral) e).getValue()).split(" ") : ((String) e.type.constValue()).split(" ")) {
        switch (s) {
          case "": break;
          case "vm": fx |= Model.VM; break;
          case "th": fx |= Model.TH; break;
          case "io": fx |= Model.IO; break;
          case "thr": fx |= Model.THR; break;
          case "spin": fx |= Model.SPIN; break;
          case "gc": fx |= Model.GC | Model.VM | Model.TH | Model.THR; break;
          default: throw new IllegalStateException("effect " + s + " in " + m);
        }
      }
      return fx;
    }
    return Model.VM | Model.TH | Model.IO | Model.THR | Model.GC;
  }

  /** Finds string literals, lambdas and fields that change after construction. */
  void scan(Cls c) {
    Front f = c.unit.front;
    new TreeScanner() {
      JCMethodDecl in;
      int lambdaCount;
      @Override public void visitMethodDef(JCMethodDecl t) { JCMethodDecl old = in; in = t; super.visitMethodDef(t); in = old; }
      @Override public void visitLiteral(JCLiteral t) { if (t.value instanceof String) lit((String) t.value); }
      @Override public void scan(JCTree t) {
        if (t instanceof JCExpression && ((JCExpression) t).type != null && ((JCExpression) t).type.constValue() instanceof String) lit((String) ((JCExpression) t).type.constValue());
        super.scan(t);
      }
      void assigned(JCExpression lhs) {
        lhs = TreeInfo.skipParens(lhs);
        Symbol s = TreeInfo.symbol(lhs);
        if (!(s instanceof VarSymbol) || !(s.owner instanceof ClassSymbol) || lhs instanceof JCArrayAccess) return;
        Cls o = w.classes.get(s.owner.flatName().toString());
        Fld v = o == null ? null : o.fieldByName.get(s.name.toString());
        if (v == null) return;
        boolean ownObject = lhs instanceof JCIdent || (lhs instanceof JCFieldAccess && ((JCFieldAccess) lhs).selected.toString().equals("this"));
        boolean init = o == c && (v.isStatic ? in == null : ownObject && (in == null || in.name.contentEquals("<init>")));
        if (!init) v.neverReassigned = false;
      }
      @Override public void visitAssign(JCAssign t) { assigned(t.lhs); super.visitAssign(t); }
      @Override public void visitAssignop(JCAssignOp t) { assigned(t.lhs); super.visitAssignop(t); }
      @Override public void visitUnary(JCUnary t) { if (t.getTag().isIncOrDecUnaryOp()) assigned(t.arg); super.visitUnary(t); }
      @Override public void visitApply(JCMethodInvocation t) {
        super.visitApply(t);
        if (TreeInfo.symbol(t.meth) instanceof DynamicMethodSymbol) lambda(c, f, t, ++lambdaCount);
        else if (byHandle(TreeInfo.symbol(t.meth))) lit(handleCall(f, TreeInfo.symbol(t.meth)));
        else if (logs(c, TreeInfo.symbol(t.meth))) { lit(c.flat); lit(in == null ? "<clinit>" : in.name.toString()); }
      }
    }.scan(c.decl);
    for (Fld v : c.fields) if (v.constant instanceof String) lit((String) v.constant);
  }

  /** Java's texts for null. The number of a text depends on nothing else, so a change in one file leaves the others alone: only where two
   *  texts would get the same number, the later one in the alphabet gets another. */
  final Map<Integer, String> nulls = new HashMap<>();
  private final Set<String> nullTexts = java.util.concurrent.ConcurrentHashMap.newKeySet();
  private final Map<String, Integer> moved = new HashMap<>();
  private static int number(String text) { return Math.max(text.hashCode() * 0x9e3779b1 >>> 4, 1); }
  /** After each round: gives every text a number of its own. True if one has changed; then the methods have to be written again. */
  boolean numbers() {
    Map<String, Integer> old = new HashMap<>(moved);
    nulls.clear(); moved.clear();
    for (String t : new TreeSet<>(nullTexts)) {
      int h = number(t);
      while (nulls.containsKey(h)) h = h == 0xfffffff ? 1 : h + 1;
      nulls.put(h, t);
      if (h != number(t)) moved.put(t, h);
    }
    return !old.equals(moved);
  }
  String site(Meth m, String text) {
    if (text == null) return "0";
    m.nulls.add(text);
    nullTexts.add(text);
    return String.format("0x%07x", moved.getOrDefault(text, number(text)));
  }

  /** A call that writes to a log says who calls, see `java.util.logging.Logger` in `jdk`. */
  static boolean logs(Cls c, Symbol s) { return s instanceof MethodSymbol && !s.isStatic() && !s.isConstructor() && s.owner.flatName().contentEquals("java.util.logging.Logger") && !c.flat.equals("java.util.logging.Logger"); }

  /** `MethodHandle.invoke` and `invokeExact` take and return whatever the call says. What that is goes along as a text: `x` for the exact one or `i`, the types of the arguments, and the result. */
  static boolean byHandle(Symbol s) { return s instanceof MethodSymbol && s.owner.flatName().contentEquals("java.lang.invoke.MethodHandle") && (s.name.contentEquals("invoke") || s.name.contentEquals("invokeExact")); }
  static String handleCall(Front f, Symbol s) { return (s.name.contentEquals("invokeExact") ? "x " : "i ") + String.join(" ", Model.descs(f, s.type.getParameterTypes())) + " " + Model.desc(f, s.type.getReturnType()); }

  int lit(String s) { return literals.computeIfAbsent(s, k -> literals.size()); }

  final Map<String, String> litNames = new HashMap<>();
  String litName(String s) {
    String n = litNames.get(s);
    if (n == null) throw new IllegalStateException("string not collected: " + s);
    return n;
  }

  /**
   * Names of string constants show the start of the text. Where that is not enough, a hash of the text follows, except
   * when the text is just that one word. So a name depends on
   * the text and not on other strings, and a change in one file leaves the others alone.
   */
  void nameLiterals() {
    lit("null");
    Map<String, List<String>> same = new TreeMap<>();
    for (String text : literals.keySet()) {
      StringBuilder b = new StringBuilder("S");
      boolean gap = true;
      for (char c : text.toCharArray()) {
        boolean word = c < 128 && Character.isLetterOrDigit(c);
        if (word) { if (gap) b.append('_'); b.append(c); }
        gap = !word;
        if (b.length() >= 40) break;
      }
      same.computeIfAbsent(b.toString(), k -> new ArrayList<>()).add(text);
    }
    Set<String> taken = new HashSet<>(same.keySet());
    for (Map.Entry<String, List<String>> e : same.entrySet()) for (String text : e.getValue()) {
      String n = e.getKey(), h = String.format("%08x", text.hashCode() * 0x9e3779b1);
      if (n.length() == 1 || e.getValue().size() > 1 && !n.equals("S_" + text)) for (int k = 4; !taken.add(n); k++) n = e.getKey() + "__" + (k <= 8 ? h.substring(0, k) : h + k);
      litNames.put(text, n);
    }
  }

  void lambda(Cls owner, Front f, JCMethodInvocation t, int n) {
    DynamicMethodSymbol d = (DynamicMethodSymbol) TreeInfo.symbol(t.meth);
    Cls c = new Cls();
    c.flat = owner.flat + "$$Lambda$" + n;
    c.unit = owner.unit;
    c.library = owner.library;
    c.declared = true;
    c.flags = Flags.FINAL | Flags.SYNTHETIC;
    c.sup = w.cls(f, (ClassSymbol) f.syms.objectType.tsym);
    Type it = f.types.erasure(d.type.getReturnType());
    c.ifs.add(w.cls(f, (ClassSymbol) it.tsym));
    Lambda l = new Lambda();
    l.site = t;
    l.owner = owner;
    l.captured = Model.descs(f, d.type.getParameterTypes());
    Type sam = (Type) d.staticArgs[0], inst = (Type) d.staticArgs[2];
    l.samParams = Model.descs(f, sam.getParameterTypes());
    l.samRet = Model.desc(f, sam.getReturnType());
    l.instParams = Model.descs(f, inst.getParameterTypes());
    l.instRet = Model.desc(f, inst.getReturnType());
    MethodHandleSymbol h = (MethodHandleSymbol) d.staticArgs[1];
    l.refKind = h.referenceKind();
    c.lambda = l;
    for (int i = 0; i < l.captured.size(); i++) {
      Fld v = new Fld();
      v.cls = c; v.jname = "c" + i; v.ty = l.captured.get(i); v.fin = true;
      c.fields.add(v);
      c.fieldByName.put(v.jname, v);
    }
    Meth m = new Meth();
    m.cls = c; m.jname = d.name.toString(); m.params = l.samParams; m.ret = l.samRet;
    m.desc = "(" + String.join("", m.params) + ")" + m.ret;
    c.meths.put(m.jname + m.desc, m);
    synchronized (w.classes) { w.classes.put(c.flat, c); }
    w.lambdas.put(t, c);
  }

  /** Connects every lambda to the method it runs. Needs all members. */
  void lambdaTargets() {
    for (Map.Entry<JCMethodInvocation, Cls> e : w.lambdas.entrySet()) {
      Lambda l = e.getValue().lambda;
      Front f = l.owner.unit.front;
      DynamicMethodSymbol d = (DynamicMethodSymbol) TreeInfo.symbol(l.site.meth);
      MethodSymbol s = (MethodSymbol) ((MethodHandleSymbol) d.staticArgs[1]).baseSymbol();
      Type x = s.externalType(f.types);
      Cls o = w.cls(f, (ClassSymbol) s.owner);
      l.implOwner = o;
      l.impl = w.find(o, Model.key(s.name.toString(), Model.descs(f, x.getParameterTypes()), Model.desc(f, x.getReturnType())));
      if (l.impl == null) w.miss(o.flat + "." + s.name + x, l.owner.flat);
    }
  }

  // ---------------------------------------------------------------- names

  static final Set<String> KEYWORDS = Set.of(("namespace priv fn struct enum const test requires ensures view mut move let if else match loop for recur continue while "
      + "return break region self true false assert fail try provide scope fork all race quote race_ok with_timeout dyn buf simd is as in where from needs fails catch "
      + "extern service layer bundle default trait impl type linear defer copy clone errdefer shareable pub prop main vm th sf jmp Self").split(" "));

  static String ident(String s) {
    s = s.replace('$', '_');
    // Blood takes names of up to 128 characters, and some get a few more at their ends.
    if (s.length() > 110) s = s.substring(0, 60) + "_" + Integer.toHexString(s.hashCode()) + "_" + s.substring(s.length() - 40);
    if (s.isEmpty() || s.equals("_")) return "u_" + s;
    if (Character.isDigit(s.charAt(0))) return "n" + s;
    return KEYWORDS.contains(s) ? s + "_" : s;
  }

  /** Functions of the runtime that generated code calls by a bare name. */
  static final Set<String> RUNTIME = Set.of("published nullAt leave thrown caught npe idiv irem ldiv lrem drem frem band bor classOf classOfArray newMulti cat1 cat2 cat3 cat4 cat5 cat6 cat7 cat8 badCast badIndex noMethod noted initBegin initEnd initFailed invoke".split(" "));

  /** Names of Blood's library that go without a path. */
  static final Set<String> BLOOD = Set.of("Option Some None Vec Result Ok Err Eq Copy Ordering".split(" "));

  static String local(String s) {
    s = ident(s);
    if (RUNTIME.contains(s)) return s + "_";
    return Character.isUpperCase(s.charAt(0)) || s.charAt(0) == '_' ? "v_" + s : s;
  }

  static String simple(String flat) { return flat.substring(flat.lastIndexOf('.') + 1); }

  void names() {
    Map<String, List<Cls>> by = new LinkedHashMap<>();
    for (Cls c : w.classes.values()) {
      if (c.lambda != null) continue;
      by.computeIfAbsent(simple(c.flat).replace('$', '_'), k -> new ArrayList<>()).add(c);
    }
    Set<String> taken = new HashSet<>();
    for (Map.Entry<String, List<Cls>> e : by.entrySet()) {
      for (Cls c : e.getValue()) {
        String n = c.flat.equals("java.lang.String") ? "Str" : e.getKey(); // Blood reserves the name String
        boolean clash = e.getValue().size() > 1 && !c.flat.startsWith("java.lang."); // the runtime knows java.lang by its plain names
        if (clash) {
          String pkg = c.flat.substring(0, c.flat.lastIndexOf('.'));
          n += c.library ? "_java" : "_" + pkg.substring(pkg.lastIndexOf('.') + 1);
        }
        // A class of the program would hide the name of Blood's library that the runtime uses.
        if (!c.library && BLOOD.contains(n)) n += "_" + c.flat.substring(0, c.flat.lastIndexOf('.')).replaceAll(".*\\.", "");
        while (!taken.add(n)) n += "_";
        c.name = n;
      }
    }
    for (Cls c : w.classes.values()) {
      if (c.lambda == null) continue;
      c.name = c.lambda.owner.name + "_L" + c.flat.substring(c.flat.lastIndexOf('$') + 1);
    }
    for (Cls c : w.classes.values()) memberNames(c);
  }

  static String tyName(Model w, String ty) {
    switch (ty.charAt(0)) {
      case 'I': return "int"; case 'J': return "long"; case 'Z': return "boolean"; case 'C': return "char"; case 'B': return "byte";
      case 'S': return "short"; case 'F': return "float"; case 'D': return "double"; case 'V': return "void";
      case '[': return tyName(w, ty.substring(1)) + "s";
      default: { Cls c = w.byDesc(ty); return c == null ? simple(ty.substring(1, ty.length() - 1)).replace('$', '_') : c.name; }
    }
  }

  void memberNames(Cls c) {
    for (String r : new String[] {"null", "nn", "keep", "is", "cast", "on", "start", "enter", "exit", "new"}) c.used.add(r);
    Map<String, Integer> count = new HashMap<>();
    for (Meth m : c.meths.values()) count.merge(m.jname, 1, Integer::sum);
    for (Meth m : c.meths.values()) {
      String base = m.ctor ? "init" : ident(m.jname);
      if (count.get(m.jname) > 1 && !m.params.isEmpty()) {
        StringBuilder b = new StringBuilder(base);
        for (String p : m.params) b.append('_').append(tyName(w, p));
        // Blood allows 128 letters.
        if (b.length() > 100) { b.setLength(base.length()); b.append('_').append(m.params.size()).append('_').append(tyName(w, m.params.get(0))); }
        base = b.toString();
      }
      // Inside of a type its own functions hide those of the runtime.
      m.name = unique(c, RUNTIME.contains(base) ? base + "_" : base);
    }
    if (c.clinit != null) c.clinit.name = unique(c, "clinit");
    for (Fld v : c.fields) {
      if (v.constant != null && v.isStatic) v.name = unique(c, ident(v.jname));
      else { v.name = unique(c, ident(v.jname) + "_"); c.used.add(v.name + "set"); c.used.add(v.name + "new"); }
    }
  }

  static String unique(Cls c, String n) { while (!c.used.add(n)) n += "_"; return n; }

  // ---------------------------------------------------------------- numbers and layouts

  /** Classes are numbered in preorder, so a class and its subclasses are a range. 1..9 are arrays, 16..24 primitive types. */
  void number() {
    int[] next = {32};
    Cls object = w.classes.get("java.lang.Object");
    if (object == null) throw new IllegalStateException("no java.lang.Object");
    number(object, next);
    for (Cls c : w.classes.values()) if (c.id == 0) { c.id = c.last = next[0]++; }
    classCount = next[0];
  }

  void number(Cls c, int[] next) {
    if (c.iface) return;
    c.id = next[0]++;
    List<Cls> subs = new ArrayList<>(c.subs);
    subs.sort(Comparator.comparing(s -> s.flat));
    for (Cls s : subs) if (s.sup == c) number(s, next);
    c.last = next[0] - 1;
  }

  void layout() {
    int at = STATICS;
    for (Cls c : w.classes.values()) {
      if (c.clinit != null) c.initFlag = at++;
      for (Fld v : c.fields) {
        if (!v.isStatic || v.constant != null || isAssertFlag(v)) continue;
        if (v.vol && Model.wide(v.ty)) at += at & 1; // one access reads it there: see `VM.getJv`
        v.off = at;
        at += Model.wide(v.ty) ? 2 : 1;
      }
    }
    staticEnd = at;
    for (Cls c : w.classes.values()) size(c);
  }

  // ---------------------------------------------------------------- virtual calls

  /**
   * Classes with few objects that are written all the time: the parser that JavaCC has made puts every token that it looks at into its fields. It has 75 objects for each module. The collector looks at those that are alive each time, as if somebody had just written into them.
   * So nobody has to ask whether one of them is old, see `VM.wrote` in runtime/heap.blood.
   */
  private static final String[] BUSY = System.getProperty("busy", "tla2sany.parser.TLAplusParser,tla2sany.parser.TLAplusParser$JJCalls").split(",");
  List<Cls> busy() { List<Cls> l = new ArrayList<>(); for (String s : BUSY) { Cls c = w.classes.get(s); if (c != null) { if (c.words >= 1000) throw new IllegalStateException(c + " is too large for that"); l.add(c); } } return l; }
  boolean busy(Cls c) { for (String s : BUSY) for (Cls k = c; k != null; k = k.sup) if (k.flat.equals(s)) return true; return false; }
  /**
   * Classes whose objects stay: nodes of the syntax tree, what the evaluator knows about them, their names, and counters for them. Nobody needs to tell the collector where the code still uses one, so references to them need no
   * place. Each object registers itself when it is made, see `java.lang.Lasting`.
   */
  private static final String[] LASTING = {"tla2sany.semantic.SemanticNode", "util.UniqueString", "tlc2.tool.coverage.CostModel", "tlc2.tool.impl.Known"};
  private final Map<Cls, Boolean> lasting = new java.util.concurrent.ConcurrentHashMap<>();
  List<Cls> lasting() { List<Cls> l = new ArrayList<>(); for (String s : LASTING) if (w.classes.get(s) != null) l.add(w.classes.get(s)); return l; }
  boolean lasts(Cls c) { return lasting.computeIfAbsent(c, k -> lasting().stream().anyMatch(k::isSubOf)); }
  boolean lasts(String ty) { if (ty.charAt(0) != 'L') return false; Cls c = w.byDesc(ty); return c != null && lasts(c); }
  /** An array that such an object has. Another one can take its place, but then the old one is registered, and stays too. */
  boolean lasts(Fld v) { return !v.isStatic && !v.vol && v.ty.charAt(0) == '[' && lasts(v.cls); }
  /** Whether such an array gets there by a function that registers what was there: `FIELD_put`. */
  boolean replaced(Fld v) { return lasts(v) && !v.fin && !v.neverReassigned; }
  /** Whether a class from outside of the program can have a class as its superclass. */
  static boolean open(Cls c) {
    if (c.missing || c.lambda != null || c.decl == null || c.decl.sym.name.isEmpty() || (c.flags & (Flags.PRIVATE | Flags.FINAL | Flags.ENUM)) != 0) return false;
    // Nobody can add classes to the packages of the Java library.
    boolean lib = c.flat.startsWith("java.");
    if (lib && (c.flags & (Flags.PUBLIC | Flags.PROTECTED)) == 0) return false;
    if (c.iface) return true;
    for (Meth m : c.meths.values()) if (m.ctor && (lib ? (m.flags & (Flags.PUBLIC | Flags.PROTECTED)) != 0 : (m.flags & Flags.PRIVATE) == 0)) return true;
    return false;
  }
  /** Whether such a class can be anywhere below it. */
  static boolean reached(Cls c) {
    if (c.reached == null) { boolean r = open(c); for (Cls s : c.subs) r |= reached(s); c.reached = r; }
    return c.reached;
  }
  static boolean open(Meth m) { return !m.isStatic && !m.ctor && (m.cls.flat.startsWith("java.") ? (m.flags & (Flags.PUBLIC | Flags.PROTECTED)) != 0 : (m.flags & Flags.PRIVATE) == 0) && (m.flags & Flags.FINAL) == 0 && reached(m.cls); }

  /** The bodies a call of this method can reach, or null if it can only be this one. */
  Dispatch dispatch(Meth k) {
    if (k.dispatchDone) return k.dispatch;
    synchronized (w) {
      if (k.dispatchDone) return k.dispatch;
      if (!k.isStatic && !k.ctor && (k.flags & (Flags.PRIVATE | Flags.FINAL)) == 0 && (k.cls.flags & Flags.FINAL) == 0 && !k.cls.missing) {
        Dispatch d = new Dispatch();
        d.decl = k;
        d.name = k.name + "_v";
        String key = k.jname + k.desc;
        Set<Cls> subs = new LinkedHashSet<>();
        w.allSubs(k.cls, subs);
        List<Cls> l = new ArrayList<>(subs);
        l.sort(Comparator.comparingInt(c -> c.id));
        d.open = open(k);
        for (Cls s : l) {
          // Where a class from outside has no say, its objects count as those of the class above it, which can be abstract.
          boolean above = !d.open && !s.iface && open(s);
          d.outside |= above;
          if (s.abs && !above || s.iface || s.missing) continue;
          Meth t = w.resolve(s, key);
          if (t != null) d.targets.computeIfAbsent(t, x -> new ArrayList<>()).add(s);
        }
        if (d.open) d.fx = Model.VM | Model.TH | Model.IO | Model.THR | Model.GC;
        if (d.open || d.targets.size() != 1 || !d.targets.containsKey(k)) k.dispatch = d;
      }
      k.dispatchDone = true;
      return k.dispatch;
    }
  }

  // ---------------------------------------------------------------- methods that never come back

  /** The method that a call runs, if it can only be one. */
  Meth only(Front f, JCMethodInvocation e) {
    Symbol sym = TreeInfo.symbol(e.meth);
    if (!(sym instanceof MethodSymbol) || sym instanceof DynamicMethodSymbol || sym.isConstructor() || byHandle(sym) || sym.owner == f.syms.arrayClass) return null;
    Cls o = w.classes.get(sym.owner.flatName().toString());
    if (o == null || o.missing) return null;
    Type x = sym.externalType(f.types);
    Meth k = w.find(o, Model.key(sym.name.toString(), Model.descs(f, x.getParameterTypes()), Model.desc(f, x.getReturnType())));
    if (k == null || k.absent || k.nat || k.decl == null || k.decl.body == null) return null;
    if (k.isStatic) return k;
    Dispatch d = dispatch(k);
    if (d == null) return k;
    return d.open || d.outside || d.targets.size() != 1 ? null : d.targets.keySet().iterator().next();
  }
  /** Finds the methods that always end with an exception, such as `Assert.fail`. */
  void endings() {
    for (boolean more = true; more; ) {
      more = false;
      for (Cls c : w.classes.values()) for (Meth m : c.meths.values()) if (!m.never && !m.ctor && c.lambda == null && m.decl != null && m.decl.body != null && end(c.unit.front, m.decl.body.stats, 0) > 0) more = m.never = true;
    }
  }
  /** Whether a statement always ends with an exception. */
  boolean dead(Front f, JCStatement s) {
    if (s instanceof JCThrow) return true;
    if (s instanceof JCExpressionStatement) {
      JCExpression e = TreeInfo.skipParens(((JCExpressionStatement) s).expr);
      Meth k = e instanceof JCMethodInvocation ? only(f, (JCMethodInvocation) e) : null;
      return k != null && k.never;
    }
    if (s instanceof JCBlock) return end(f, ((JCBlock) s).stats, 0) > 0;
    return s instanceof JCIf && ((JCIf) s).elsepart != null && dead(f, ((JCIf) s).thenpart) && dead(f, ((JCIf) s).elsepart);
  }
  /** If the statements from `i` on always end with an exception, the number of the one behind the last that can run. Otherwise `i`. */
  int end(Front f, List<? extends JCStatement> l, int i) {
    for (int k = i; k < l.size(); k++) { if (dead(f, l.get(k))) return k + 1; if (leaves(l.get(k))) return i; }
    return i;
  }
  /** Whether the code can get out of a statement by `return`, or by a jump to something around it. */
  private static boolean leaves(JCStatement s) {
    boolean[] r = {false};
    Set<JCTree> in = Collections.newSetFromMap(new IdentityHashMap<>());
    new TreeScanner() {
      @Override public void scan(JCTree t) { if (t != null) in.add(t); super.scan(t); }
      @Override public void visitReturn(JCReturn t) { r[0] = true; }
      @Override public void visitBreak(JCBreak t) { r[0] |= !in.contains(t.target); }
      @Override public void visitContinue(JCContinue t) { r[0] |= !in.contains(t.target); }
    }.scan(s);
    return r[0];
  }

  // ---------------------------------------------------------------- frames

  /** Methods by the names that the code calls them by. */
  private Map<String, Meth> byName;
  synchronized Map<String, Meth> byName() {
    if (byName == null) {
      byName = new HashMap<>();
      for (Cls c : w.classes.values()) {
        for (Meth m : c.meths.values()) { byName.put(c.name + "." + m.name, m); if (m.ctor) byName.put(c.name + "." + m.name.replaceFirst("^init", "new"), m); }
        if (c.clinit != null) byName.put(c.name + ".on", c.clinit);
      }
    }
    return byName;
  }
  /** Adds the methods that a line of code calls. */
  void called(String line, Set<Meth> to) {
    for (java.util.regex.Matcher x = CALL.matcher(line); x.find(); ) {
      Meth m = byName().get(x.group(1));
      if (m != null) to.add(m);
      else if (x.group(1).endsWith("_v") && (m = byName().get(x.group(1).substring(0, x.group(1).length() - 2))) != null && m.dispatch != null) to.addAll(m.dispatch.targets.keySet());
    }
  }
  private static final java.util.regex.Pattern CALL = java.util.regex.Pattern.compile("\\b(\\w+\\.\\w+)\\(");

  /**
   * A frame is where a thread looks whether its stacks end. So every cycle of calls gets one, and endless recursion ends in StackOverflowError. Of each group of methods that can
   * call each other without a frame between, the one with the most such calls gets a frame around all that it does, until there is no such group.
   */
  boolean frames(List<Meth> all) {
    boolean changed = false;
    for (Meth m : all) if (!m.framed && m.apart()) frame(m, changed = true);
    while (true) {
      List<List<Meth>> groups = new ArrayList<>();
      cycles(all, m -> !m.framed, groups);
      if (groups.isEmpty()) return changed;
      for (List<Meth> g : groups) {
        Set<Meth> in = new HashSet<>(g);
        Map<Meth, Integer> n = new HashMap<>();
        for (Meth m : g) for (Meth k : m.bare) if (in.contains(k)) { n.merge(m, 1, Integer::sum); n.merge(k, 1, Integer::sum); }
        Meth most = Collections.max(g, Comparator.comparing((Meth m) -> n.get(m)).thenComparing(Meth::toString));
        frame(most, changed = true);
      }
    }
  }
  private static void frame(Meth m, boolean b) { m.framed = b; m.fx |= Model.GC | Model.VM | Model.TH | Model.THR; m.bare.clear(); }

  /** Finds groups of methods that can call each other by way of the ones in `in`, while none of them has a frame. */
  private void cycles(List<Meth> all, java.util.function.Predicate<Meth> in, List<List<Meth>> groups) {
    Map<Meth, int[]> state = new HashMap<>(); // index, low link, on stack
    Deque<Meth> stack = new ArrayDeque<>();
    int[] next = {1};
    for (Meth root : all) {
      if (state.containsKey(root) || !in.test(root)) continue;
      Deque<Object[]> work = new ArrayDeque<>(); // method, iterator over callees
      push(root, state, stack, work, next);
      while (!work.isEmpty()) {
        Object[] top = work.peek();
        Meth m = (Meth) top[0];
        int[] me = state.get(m);
        @SuppressWarnings("unchecked") Iterator<Meth> it = (Iterator<Meth>) top[1];
        if (it.hasNext()) {
          Meth k = it.next();
          if (!in.test(k)) continue;
          int[] o = state.get(k);
          if (o == null) push(k, state, stack, work, next);
          else if (o[2] == 1) me[1] = Math.min(me[1], o[0]);
          continue;
        }
        work.pop();
        if (!work.isEmpty()) { int[] up = state.get((Meth) work.peek()[0]); up[1] = Math.min(up[1], me[1]); }
        if (me[1] != me[0]) continue;
        List<Meth> g = new ArrayList<>();
        Meth k;
        do {
          k = stack.pop();
          state.get(k)[2] = 0;
          g.add(k);
        } while (k != m);
        if (g.size() > 1 || m.bare.contains(m)) groups.add(g);
      }
    }
  }

  private static void push(Meth m, Map<Meth, int[]> state, Deque<Meth> stack, Deque<Object[]> work, int[] next) {
    state.put(m, new int[] {next[0], next[0]++, 1});
    stack.push(m);
    work.push(new Object[] {m, List.copyOf(m.bare).iterator()});
  }

  /** A virtual call uses whatever one of its targets uses. */
  boolean dispatchEffects() {
    boolean changed = false;
    for (Cls c : w.classes.values()) for (Meth m : c.meths.values()) {
      if (m.dispatch == null) continue;
      int fx = m.dispatch.fx | Model.VM | Model.THR;
      for (Meth t : m.dispatch.targets.keySet()) fx |= t.fx;
      if (fx != m.dispatch.fx) { m.dispatch.fx = fx; changed = true; }
    }
    return changed;
  }

  int size(Cls c) {
    if (c.words != 0) return c.words;
    int n = c.sup == null ? 1 : size(c.sup);
    for (Fld v : c.fields) {
      if (v.isStatic) continue;
      v.off = n;
      n += Model.wide(v.ty) ? 2 : 1;
    }
    return c.words = n;
  }
}
