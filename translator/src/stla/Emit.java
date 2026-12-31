package stla;

import com.sun.tools.javac.code.*;
import com.sun.tools.javac.code.Symbol.*;
import com.sun.tools.javac.tree.*;
import com.sun.tools.javac.tree.JCTree.*;
import java.util.*;
import java.util.function.*;
import stla.Model.*;

/** Expressions of one method: Java's evaluation order, conversions, checks and collector roots. */
abstract class Emit {
  final Model w;
  final Build b;
  final Cls c;
  final Meth m;
  final Front f;
  final boolean frame; // the method can reach the collector, so references go to the shadow stack
  int fx;
  int slots, temps;
  final Set<Meth> callees = new HashSet<>();
  final Map<Symbol, String> names = new HashMap<>();
  final Map<Symbol, Integer> slotOf = new HashMap<>();
  Set<Symbol> assigned = new HashSet<>();
  final Set<Symbol> params = new HashSet<>();
  /** What a part of a method gets from the rest and keeps itself. */
  final Set<Symbol> taken = new HashSet<>();
  /** Counts places where the collector can run and places that can throw, in evaluation order. */
  int gcSeq, thrSeq, spinSeq;
  /** The object that is there already when reflection runs a constructor on it. */
  String again;
  /** Counts calls that let the collector run only before they end with an exception. */
  int lastSeq;
  boolean arith;
  Nulls nulls;

  // ---------------------------------------------------------------- what is known where the code is just now

  /** Locals with references that exist here. */
  final Set<Symbol> alive = new LinkedHashSet<>();
  /** Those of them whose value can be from before a collection, on one of the ways that lead here. What `loose` gives for a local stands for: its
   *  value need not stay as long as the arguments of the method, on one of these ways. */
  Set<Object> old = new HashSet<>();
  /** All that ever became loose, and all that got another value. */
  final List<Object> losses = new ArrayList<>();
  final List<Symbol> changes = new ArrayList<>();
  Object loose(Symbol s) { return m.loosened.computeIfAbsent(s, k -> new Object[] {k}); }
  void aged() { old.addAll(alive); }
  /** A local gets a value. */
  void given(Symbol s, X v) {
    alive.add(s);
    old.remove(s);
    if (v.fixed) old.remove(loose(s)); else { old.add(loose(s)); losses.add(loose(s)); }
  }
  /** What the code between knew of locals that changed there does not count any more. */
  void restore(Facts before, int changed) { facts = before; forget(changes.subList(changed, changes.size())); }
  void forget(Collection<Symbol> l) {
    if (l.stream().noneMatch(s -> facts.some.contains(s))) return;
    Map<Symbol, Set<Cls>> of = new HashMap<>(facts.of);
    Set<Symbol> some = new HashSet<>(facts.some);
    of.keySet().removeAll(l); some.removeAll(l);
    facts = new Facts(of, some);
  }
  /** Locals that some code gives another value. */
  Set<Symbol> changedIn(JCTree... in) {
    Set<Symbol> r = new HashSet<>();
    TreeScanner s = new TreeScanner() {
      void set(JCExpression e) { Symbol x = TreeInfo.symbol(TreeInfo.skipParens(e)); if (x != null && !(TreeInfo.skipParens(e) instanceof JCArrayAccess) && x.owner.kind == Kinds.Kind.MTH) r.add(x); }
      @Override public void visitAssign(JCAssign t) { set(t.lhs); super.visitAssign(t); }
      @Override public void visitAssignop(JCAssignOp t) { set(t.lhs); super.visitAssignop(t); }
      @Override public void visitUnary(JCUnary t) { if (t.getTag().isIncOrDecUnaryOp()) set(t.arg); super.visitUnary(t); }
    };
    for (JCTree t : in) if (t != null) s.scan(t);
    return r;
  }
  /** Classes that a local is known to be of, because a condition on the way here says so, and those that are not null. */
  static final class Facts { final Map<Symbol, Set<Cls>> of; final Set<Symbol> some; Facts(Map<Symbol, Set<Cls>> of, Set<Symbol> some) { this.of = of; this.some = some; } }
  Facts facts = new Facts(Map.of(), Set.of());
  private Symbol variable(JCExpression e) { e = TreeInfo.skipParens(e); return e instanceof JCIdent && names.containsKey(((JCIdent) e).sym) ? ((JCIdent) e).sym : null; }
  private static boolean isNull(JCExpression e) { e = TreeInfo.skipParens(e); return e instanceof JCLiteral && ((JCLiteral) e).typetag == TypeTag.BOT; }
  /** What follows from the value of a condition, once it was evaluated. */
  void learn(JCExpression e, boolean value) { follow(e, value); Set<Symbol> s = changedIn(e); if (!s.isEmpty()) forget(s); }
  private void follow(JCExpression e, boolean value) {
    e = TreeInfo.skipParens(e);
    if (e instanceof JCUnary && e.hasTag(JCTree.Tag.NOT)) follow(((JCUnary) e).arg, !value);
    else if (e instanceof JCBinary && e.hasTag(value ? JCTree.Tag.AND : JCTree.Tag.OR)) { follow(((JCBinary) e).lhs, value); follow(((JCBinary) e).rhs, value); }
    else if (e instanceof JCBinary && e.hasTag(value ? JCTree.Tag.NE : JCTree.Tag.EQ)) {
      JCBinary b = (JCBinary) e;
      Symbol s = isNull(b.rhs) ? variable(b.lhs) : isNull(b.lhs) ? variable(b.rhs) : null;
      if (s != null) facts = new Facts(facts.of, plus(facts.some, s));
    } else if (e instanceof JCInstanceOf && value) {
      JCInstanceOf i = (JCInstanceOf) e;
      Symbol s = variable(i.expr);
      if (s == null) return;
      String t = Model.desc(f, i.pattern.type);
      Map<Symbol, Set<Cls>> of = facts.of;
      if (t.charAt(0) == 'L') { of = new HashMap<>(of); of.put(s, plus(of.getOrDefault(s, Set.of()), clsOf(t))); }
      facts = new Facts(of, plus(facts.some, s));
    }
  }
  private static <T> Set<T> plus(Set<T> s, T x) { Set<T> r = new HashSet<>(s); r.add(x); return r; }
  /** Whether a cast has nothing to look at. */
  private boolean is(JCExpression e, String t) {
    Symbol s = variable(e);
    if (s == null || t.charAt(0) != 'L') return false;
    for (Cls k : facts.of.getOrDefault(s, Set.of())) if (k.isSubOf(clsOf(t))) return true;
    return false;
  }

  Emit(Build b, Cls c, Meth m) {
    this.b = b; this.w = b.w; this.c = c; this.m = m; this.f = c.unit.front;
    frame = (m.fx & Model.GC) != 0;
    nulls = new Nulls(f, c, m);
  }

  /** Code of an expression and what is known about its value. */
  static final class X {
    String s; final String ty;
    boolean atom = true;  // needs no parentheses
    boolean gc;           // the collector can run while it is evaluated
    boolean root;         // the value stays reachable without our help
    boolean fixed;        // it does so as long as the arguments of the method are reachable
    boolean nn;           // never null
    boolean pure;         // no side effects, cannot fail
    boolean mem;          // the value comes from a field, so it can be another one later
    Set<Symbol> reads = Set.of(), writes = Set.of();
    Object k;             // the value, if it is a literal
    boolean named;        // written as the name of a constant
    boolean isThis;
    X(String s, String ty) { this.s = s; this.ty = ty; }
    X with(X... from) {
      pure = true;
      for (X x : from) {
        gc |= x.gc; pure &= x.pure; mem |= x.mem;
        reads = union(reads, x.reads); writes = union(writes, x.writes);
      }
      return this;
    }
    /** What evaluating the operands does, also of those that now stand before the expression. */
    X with(Seq q) { return with(q.all.toArray(new X[0])); }
    X impure() { pure = false; return this; }
    X loose() { atom = false; return this; }
    /** Whether it does not matter when it is evaluated. */
    boolean always() { return pure && !mem && reads.isEmpty(); }
    X rooted(boolean r) { root = r; return this; }
    X fixed() { root = fixed = true; return this; }
    X nonNull(boolean n) { nn = n; return this; }
    X collects(boolean g) { gc |= g; return this; }
    String p() { return atom ? s : "(" + s + ")"; }
    static Set<Symbol> union(Set<Symbol> a, Set<Symbol> b) {
      if (b.isEmpty()) return a;
      if (a.isEmpty()) return b;
      Set<Symbol> r = new HashSet<>(a); r.addAll(b); return r;
    }
  }

  IllegalStateException bug(JCTree t, String why) {
    return new IllegalStateException(c.flat + "." + m.jname + ": " + why + ": " + (t == null ? "" : t.getClass().getSimpleName() + " " + t.toString().lines().findFirst().orElse("")));
  }

  // ---------------------------------------------------------------- types

  String ty(JCExpression e) { return Model.desc(f, e.type); }

  String bty(String ty) {
    switch (ty.charAt(0)) {
      case 'I': return "i32"; case 'J': return "i64"; case 'Z': return "bool"; case 'C': return "u16"; case 'B': return "i8";
      case 'S': return "i16"; case 'F': return "f32"; case 'D': return "f64"; case 'V': return "()";
      case 'N': return "Object";
      case '[':
        switch (ty.charAt(1)) {
          case 'I': return "IntArr"; case 'J': return "LongArr"; case 'Z': return "BoolArr"; case 'C': return "CharArr"; case 'B': return "ByteArr";
          case 'S': return "ShortArr"; case 'F': return "FloatArr"; case 'D': return "DoubleArr"; default: return "Arr";
        }
      default: return clsOf(ty).name;
    }
  }

  Cls clsOf(String ty) {
    Cls k = w.byDesc(ty);
    return k != null ? k : w.absent(ty.substring(1, ty.length() - 1), 0);
  }

  String zero(String ty) {
    switch (ty.charAt(0)) {
      case 'Z': return "false"; case 'F': case 'D': return "0.0"; case 'V': return "()";
      case 'I': case 'J': case 'C': case 'B': case 'S': return "0";
      default: return bty(ty) + ".null";
    }
  }

  /** The number that names an array's element type at run time. */
  String elemCode(String ty) {
    int dims = 0;
    while (ty.charAt(0) == '[' && Model.isRef(ty.substring(1))) { dims++; ty = ty.substring(1); }
    if (ty.length() == 1) return String.valueOf(PRIMITIVES + "IJBCSZDFV".indexOf(ty.charAt(0)));
    String base = ty.charAt(0) == '[' ? String.valueOf("IJBCSZDF".indexOf(ty.charAt(1)) + 1) : "C_" + clsOf(ty).name;
    return dims == 0 ? base : base + " + " + (dims << 16);
  }

  /** The same reference seen as another type. */
  X as(X x, String to) {
    if (x.ty.equals(to) || !Model.isRef(to)) return x;
    String from = bty(x.ty), t = bty(to);
    X r = new X(from.equals(t) && !x.ty.equals("N") ? x.s : x.s.endsWith(".null") && x.ty.equals("N") ? t + ".null" : t + " { r: " + x.p() + ".r }", to);
    r.atom = from.equals(t) ? x.atom : true;
    r.gc = x.gc; r.root = x.root; r.fixed = x.fixed; r.nn = x.nn; r.pure = x.pure; r.mem = x.mem; r.reads = x.reads; r.writes = x.writes; r.isThis = x.isThis;
    return r;
  }

  X conv(X x, String to) {
    String a = x.ty;
    if (Model.isRef(to)) return as(x, to);
    if (a.equals(to) || to.equals("V")) return x;
    if (x.k != null && !x.named) return constant(Build.coerceConst(x.k, to), to);
    String s = x.p();
    switch (to) {
      case "I": s = a.equals("J") || a.equals("D") || a.equals("F") || a.equals("C") || a.equals("B") || a.equals("S") ? s + ".to_i32()" : null; break;
      case "J": s = s + ".to_i64()"; break;
      case "D": s = s + ".to_f64()"; break;
      case "F": s = s + ".to_f32()"; break;
      case "B": s = (a.equals("D") || a.equals("F") ? s + ".to_i32()" : s) + ".to_i8()"; break;
      case "S": s = (a.equals("D") || a.equals("F") ? s + ".to_i32()" : s) + ".to_i16()"; break;
      case "C": s = (a.equals("D") || a.equals("F") ? s + ".to_i32()" : s) + ".to_u16()"; break;
      default: s = null;
    }
    if (s == null) throw new IllegalStateException("conversion " + a + " to " + to + " in " + m);
    X r = new X(s, to).with(x);
    r.pure = x.pure;
    return r;
  }

  // ---------------------------------------------------------------- slots and temporaries

  int slot() { return slots++; }
  String at(int slot) { return slot == 0 ? "sf" : "sf + " + slot; }
  static String keep(String x, int slot) { return x + ".keep(sf, " + slot + ", vm)"; }
  String temp() { return "t" + (++temps); }

  X keep(X x) {
    if (!frame || !Model.isRef(x.ty) || x.root || b.lasts(x.ty)) return x;
    fx |= Model.VM;
    X r = new X(keep(x.p(), slot()), x.ty).with(x);
    r.root = true; r.nn = x.nn; r.pure = x.pure;
    return r;
  }

  /** Something that can collect was put before this expression after it was emitted, so the locals in it need slots. */
  void behindGc(X x) { for (Symbol s : x.reads) if (Model.isRef(Model.desc(f, s.type)) && !b.lasts(Model.desc(f, s.type))) m.slotted.add(s); }

  /** Operands evaluated left to right. A value that must outlive a later one, or the call itself, is kept. */
  static final class Seq { String pre = ""; List<X> xs; List<X> all; }

  Seq seq(List<X> in, boolean calleeGc) {
    Seq q = new Seq();
    q.xs = new ArrayList<>(in);
    q.all = in;
    // A later operand that changes a local an earlier one reads: evaluate the earlier ones into temporaries.
    boolean clash = false;
    Set<Symbol> writes = new HashSet<>();
    for (int i = in.size() - 1; i >= 0; i--) {
      X x = in.get(i);
      boolean overwritten = false;
      for (Symbol s : x.reads) overwritten |= writes.contains(s);
      if (overwritten) { clash = true; x.root = x.fixed; }
      writes.addAll(x.writes);
    }
    boolean later = calleeGc;
    for (int i = in.size() - 1; i >= 0; i--) {
      if (later) q.xs.set(i, keep(q.xs.get(i)));
      later |= in.get(i).gc;
    }
    if (clash) hoist(q);
    return q;
  }

  void hoist(Seq q) {
    StringBuilder p = new StringBuilder();
    for (int i = 0; i < q.xs.size(); i++) {
      X x = q.xs.get(i);
      if (x.always()) continue;
      String t = temp();
      p.append("let ").append(t).append(": ").append(bty(x.ty)).append(" = ").append(x.s).append("; ");
      X y = new X(t, x.ty); y.root = x.root; y.fixed = x.fixed; y.nn = x.nn; y.pure = true;
      q.xs.set(i, y);
    }
    q.pre += p;
  }

  X block(String pre, X x) {
    if (pre.isEmpty()) return x;
    x.s = "{ " + pre + x.s + " }";
    x.atom = false;
    return x;
  }

  static String list(List<X> xs) { StringBuilder r = new StringBuilder(); for (X x : xs) { if (r.length() > 0) r.append(", "); r.append(x.s); } return r.toString(); }

  // ---------------------------------------------------------------- literals

  static String str(String s) {
    StringBuilder r = new StringBuilder("\"");
    for (char ch : s.toCharArray()) {
      if (ch == '"' || ch == '\\') r.append('\\').append(ch);
      else if (ch == '\n') r.append("\\n"); else if (ch == '\r') r.append("\\r"); else if (ch == '\t') r.append("\\t");
      else if (ch < 32) r.append(' ');
      else r.append(ch);
    }
    return r.append('"').toString();
  }

  X constant(Object k, String ty) {
    X r;
    if (k instanceof String) { r = new X(b.litName((String) k), "Ljava.lang.String;").fixed(); r.nn = r.pure = true; r.k = k; return r; }
    r = new X(constText(k, ty), ty);
    r.pure = true;
    r.k = k;
    r.atom = !r.s.startsWith("-");
    return r;
  }

  static String constText(Object k, String ty) {
    switch (ty.charAt(0)) {
      case 'Z': return k instanceof Boolean ? k.toString() : ((Number) k).intValue() != 0 ? "true" : "false";
      case 'D': case 'F': {
        double d = k instanceof Character ? (Character) k : ((Number) k).doubleValue();
        boolean fl = ty.equals("F");
        if (Double.isNaN(d)) return fl ? "F32_NAN" : "F64_NAN";
        if (Double.isInfinite(d)) return (d < 0 ? "-" : "") + (fl ? "F32_INF" : "F64_INF");
        String s = fl ? Float.toString((float) d) : Double.toString(d);
        return s.toLowerCase(Locale.ROOT) + (fl ? "f32" : "f64");
      }
      case 'J': { long v = k instanceof Character ? (Character) k : ((Number) k).longValue(); return v == Long.MIN_VALUE ? "I64_MIN" : v + "i64"; }
      default: {
        long v = k instanceof Character ? (Character) k : k instanceof Boolean ? ((Boolean) k ? 1 : 0) : ((Number) k).longValue();
        if (ty.equals("C")) { v &= 0xffff; return v >= 32 && v < 127 ? "'" + (v == '\'' || v == '\\' ? "\\" : "") + (char) v + "'" : v == '\n' ? "'\\n'" : v == '\t' ? "'\\t'" : v == '\r' ? "'\\r'" : v + "u16"; }
        if (ty.equals("I") && v == Integer.MIN_VALUE) return "I32_MIN";
        return Long.toString(v);
      }
    }
  }

  // ---------------------------------------------------------------- expressions

  X ex(JCExpression e, String to) {
    X x = ex(e);
    return Model.isRef(to) ? as(x, to) : conv(x, to);
  }

  /** The code of every expression here that does something. All of it has to be in the function at the end, see `Body.arrived`. */
  final Map<String, List<JCTree>> made = new LinkedHashMap<>();
  /** All parts of the method that were translated. */
  final Set<JCTree> visited = Collections.newSetFromMap(new IdentityHashMap<>());
  X made(JCTree e, X x) {
    visited.add(e);
    if (b.lasts(x.ty)) x.fixed();
    // A cast that changes nothing, and a plus sign, have the code of what is behind them.
    if (!x.pure && !x.s.equals("()")) { List<JCTree> l = made.computeIfAbsent(x.s, k -> new ArrayList<>()); if (l.isEmpty() || !within(e, l.get(l.size() - 1))) l.add(e); }
    return x;
  }
  static boolean within(JCTree e, JCTree in) {
    while (true) {
      if (e instanceof JCTypeCast) e = ((JCTypeCast) e).expr; else if (e instanceof JCParens) e = ((JCParens) e).expr; else if (e.hasTag(JCTree.Tag.POS)) e = ((JCUnary) e).arg; else return false;
      if (e == in) return true;
    }
  }
  /** Code that Java never gets to: says so, and why. */
  void unreachable(JCTree t, String why) {
    w.unreachable.add(m + "\t" + why + "\t" + t.toString().replace('\n', ' '));
    new TreeScanner() { @Override public void scan(JCTree x) { if (x != null) { visited.add(x); super.scan(x); } } }.scan(t);
  }

  X ex(JCExpression e) { return e instanceof JCParens ? ex(((JCParens) e).expr) : made(e, code(e)); }

  private X code(JCExpression e) {
    Object k = e.type == null ? null : e.type.constValue();
    if (k != null && !(e instanceof JCIdent) && !(e instanceof JCFieldAccess) && !(e instanceof JCLiteral)) return constant(k, ty(e));
    if (e instanceof JCLiteral) {
      JCLiteral l = (JCLiteral) e;
      if (l.typetag == TypeTag.BOT) { X r = new X("Object.null", "N").fixed(); r.pure = true; return r; }
      X r = constant(l.getValue(), ty(e));
      VarSymbol n = c.unit.constants.get(e.pos);
      if (n != null && Model.desc(f, n.type).equals(r.ty) && sameConst(n.getConstValue(), r.k)) {
        Fld v = fld(n);
        if (v.constant != null && v.isStatic) { r.s = v.cls.name + "." + v.name; r.named = r.atom = true; }
      }
      return r;
    }
    if (e instanceof JCIdent) return ident((JCIdent) e);
    if (e instanceof JCFieldAccess) return select((JCFieldAccess) e);
    if (e instanceof JCMethodInvocation) return apply((JCMethodInvocation) e);
    if (e instanceof JCNewClass) return newClass((JCNewClass) e);
    if (e instanceof JCNewArray) return newArray((JCNewArray) e);
    if (e instanceof JCArrayAccess) return index((JCArrayAccess) e);
    if (e instanceof JCAssign) return assign((JCAssign) e, true);
    if (e instanceof JCAssignOp) return assignOp((JCAssignOp) e, true);
    if (e instanceof JCUnary) return unary((JCUnary) e, true);
    if (e instanceof JCBinary) return binary((JCBinary) e);
    if (e instanceof JCConditional) return conditional((JCConditional) e);
    if (e instanceof JCTypeCast) return cast((JCTypeCast) e);
    if (e instanceof JCInstanceOf) return instanceOf((JCInstanceOf) e);
    if (e instanceof LetExpr) return let((LetExpr) e);
    throw bug(e, "expression");
  }

  static boolean sameConst(Object a, Object b) {
    if (a instanceof String || b instanceof String) return a.equals(b);
    return Build.coerceConst(a, "D") instanceof Boolean ? a.equals(b) : Build.coerceConst(a, "D").equals(b instanceof Boolean ? ((Boolean) b ? 1.0 : 0.0) : Build.coerceConst(b, "D"));
  }

  X thisX() { X r = new X("this", "L" + c.flat + ";").fixed(); r.nn = r.pure = r.isThis = true; return r; }

  X local(Symbol s) { return local(s, true); }
  X local(Symbol s, boolean read) {
    String n = names.get(s);
    if (n == null) throw bug(null, "local " + s);
    X r = new X(n, Model.desc(f, s.type));
    boolean ref = Model.isRef(r.ty);
    r.fixed = params.contains(s) && !assigned.contains(s) || taken.contains(s) || ref && !old.contains(loose(s));
    r.root = slotOf.containsKey(s) || r.fixed;
    if (read && ref && !r.fixed && old.contains(s)) m.slotted.add(s);
    r.nn = facts.some.contains(s);
    r.pure = true;
    r.reads = Set.of(s);
    return r;
  }

  static boolean isField(Symbol s) { return s.kind == Kinds.Kind.VAR && s.owner.kind == Kinds.Kind.TYP; }

  X ident(JCIdent e) {
    if (e.name == f.names._this) return thisX();
    if (e.name == f.names._super) return as(thisX(), "L" + c.sup.flat + ";");
    if (!(e.sym instanceof VarSymbol)) throw bug(e, "identifier");
    if (!isField(e.sym)) return local(e.sym);
    if (e.sym.isStatic()) return staticGet(e.sym);
    Object k = ((VarSymbol) e.sym).getConstValue();
    return k != null ? constant(k, Model.desc(f, e.sym.type)) : fieldGet(thisX(), e.sym, nulls.read(e.sym, null));
  }

  X select(JCFieldAccess e) {
    if (e.name == f.names._class) return classLiteral(Model.desc(f, e.selected.type));
    if (e.sym == f.syms.lengthVar) {
      X a = ex(e.selected);
      fx |= Model.VM;
      thrPoint();
      return new X(a.p() + ".len(" + b.site(m, nulls.length(e.selected)) + ", vm)?", "I").with(a).impure();
    }
    if (e.name == f.names._this || e.name == f.names._super) return as(thisX(), Model.desc(f, e.type));
    if (!(e.sym instanceof VarSymbol)) throw bug(e, "selection");
    if (e.sym.isStatic()) return block(base(e.selected), staticGet(e.sym));
    X o = ex(e.selected);
    Object k = ((VarSymbol) e.sym).getConstValue();
    if (k == null) return fieldGet(o, e.sym, nulls.read(e.sym, e.selected));
    // Java compiles the value in, and still looks whether the object is null.
    X v = constant(k, Model.desc(f, e.sym.type)), n = checked(o, null);
    return n.pure ? v : block("let _ = " + n.s + "; ", v.with(n).impure());
  }

  /** Numbers of the classes of the primitive types and void. */
  static final int PRIMITIVES = 16;

  X classLiteral(String ty) {
    boolean arr = ty.charAt(0) == '[';
    X r = new X(arr ? "classOfArray(" + elemCode(ty.substring(1)) + ", vm, mut th)?" : "classOf(" + (ty.length() == 1 ? String.valueOf(PRIMITIVES + "IJBCSZDFV".indexOf(ty.charAt(0))) : "C_" + clsOf(ty).name) + ")", "Ljava.lang.Class;");
    if (arr) { gcPoint(); r.gc = true; } else r.fixed().pure = true;
    r.nn = true;
    return r;
  }

  Fld fld(Symbol s) {
    Cls o = w.cls(f, (ClassSymbol) s.owner);
    Fld v = o.fieldByName.get(s.name.toString());
    if (v == null) {
      w.miss(o.flat + "." + s.name, c.flat);
      synchronized (o) {
        v = o.fieldByName.get(s.name.toString());
        if (v == null) {
          v = new Fld(); v.cls = o; v.jname = s.name.toString(); v.ty = Model.desc(f, s.type); v.isStatic = s.isStatic();
          v.constant = ((VarSymbol) s).getConstValue(); v.name = Build.ident(v.jname) + (v.constant != null ? "" : "_");
          o.fieldByName.put(v.jname, v);
        }
      }
    }
    return v;
  }

  /** `vm`, after running the class's static initializer if that can still be due. */
  String init(Cls o, X r) {
    fx |= Model.VM;
    if (!due(o)) return "vm";
    o = o.starter;
    o.initUsed = true;
    callees.add(o.clinit);
    fx |= o.clinit.fx | Model.IO;
    gcPoint();
    r.gc = true; r.pure = false;
    return o.name + ".on(vm, mut th)?";
  }

  /** Whether the class may still have to be initialized when this method runs. */
  boolean due(Cls o) { Cls s = o.starter; return s != null && !s.eager && !(c.isSubOf(s) && !s.iface) && s != c; }

  /** Here the collector can run, and an exception can come out. */
  void gcPoint() { gcSeq++; aged(); thrPoint(); fx |= Model.VM | Model.TH | Model.THR | Model.GC; }
  void lastPoint() { lastSeq++; thrPoint(); fx |= Model.VM | Model.TH | Model.THR | Model.LAST; }
  void spin() { spinSeq++; fx |= Model.SPIN; }
  void thrPoint() { thrSeq++; fx |= Model.THR; }

  /** Code that has to run before a static member is used through an expression that is not a type name. */
  String base(JCExpression sel) {
    Symbol s = TreeInfo.symbol(sel);
    if (s != null && (s.kind == Kinds.Kind.TYP || s.kind == Kinds.Kind.PCK)) return "";
    X x = ex(sel);
    return x.pure ? "" : "let _ = " + x.s + "; ";
  }

  X staticGet(Symbol s) {
    Fld v = fld(s);
    if (Build.isAssertFlag(v)) { fx |= Model.VM; X r = new X("vm.noAssert", "Z"); r.pure = true; return r; }
    if (v.constant != null) {
      X r = new X(v.cls.name + "." + v.name, v.ty);
      r.fixed().pure = true; r.nn = v.constant instanceof String;
      r.k = v.constant; r.named = true;
      return r;
    }
    X r = new X("", v.ty);
    r.pure = true;
    if (v.vol) spin();
    r.root = r.fixed = v.fin || v.neverReassigned;
    r.mem = true;
    r.s = v.cls.name + "." + v.name + "(" + init(v.cls, r) + ")";
    return r;
  }

  /** `text`: what Java says if it is null. */
  X checked(X r, String text) {
    String site = b.site(m, text);
    if (r.nn) return r;
    thrPoint();
    X y = new X(r.p() + ".nn(" + site + ")?", r.ty).with(r).impure();
    y.root = r.root; y.fixed = r.fixed; y.nn = true;
    return y;
  }

  X fieldGet(X obj, Symbol s, String text) {
    Fld v = fld(s);
    if (v.vol) spin();
    X o = checked(as(obj, "L" + v.cls.flat + ";"), text);
    fx |= Model.VM;
    X r = new X(o.p() + "." + v.name + "(vm)", v.ty).with(o);
    r.pure = o.pure;
    r.root = o.root && (v.fin || v.neverReassigned ? !m.ctor : b.lasts(v));
    r.fixed = o.fixed && r.root;
    r.mem = true;
    r.nn = v.jname.startsWith("this$");
    return r;
  }

  X elem(X a, String i, X idx, JCExpression array) {
    fx |= Model.VM;
    thrPoint();
    String t = a.ty.substring(1);
    String at = a.p() + ".at(" + i + ", " + b.site(m, nulls.load(t, array)) + ", vm)?";
    X r = new X(Model.isRef(t) ? bty(t) + " { r: " + at + " }" : at, t).with(a, idx).impure();
    return r;
  }

  X index(JCArrayAccess e) {
    Seq q = seq(List.of(ex(e.indexed), ex(e.index, "I")), false);
    return block(q.pre, elem(q.xs.get(0), q.xs.get(1).s, q.xs.get(1), e.indexed).with(q).impure());
  }

  X conditional(JCConditional e) {
    String t = ty(e);
    X c0 = ex(e.cond, "Z");
    Facts before = facts;
    int changed = changes.size();
    Set<Object> o = new HashSet<>(old);
    learn(e.cond, true);
    X a = ex(e.truepart, t);
    Set<Object> o1 = old;
    old = o; facts = before;
    learn(e.cond, false);
    X z = ex(e.falsepart, t);
    old.addAll(o1); restore(before, changed);
    if (a.k != null && z.k != null) a.s = typed(a);
    X r = new X("if " + (c0.s.indexOf('{') >= 0 ? "(" + c0.s + ")" : c0.s) + " { " + a.s + " } else { " + z.s + " }", t).with(c0, a, z).loose();
    r.root = a.root && z.root;
    r.fixed = a.fixed && z.fixed;
    r.nn = a.nn && z.nn;
    return r;
  }

  X cast(JCTypeCast e) {
    String t = ty(e);
    X x = ex(e.expr);
    if (!Model.isRef(t)) return conv(x, t);
    if (x.ty.equals("N") || x.ty.equals(t)) return as(x, t);
    if (x.ty.charAt(0) == 'L' && t.charAt(0) == 'L' && clsOf(x.ty).isSubOf(clsOf(t))) return as(x, t);
    if (x.ty.charAt(0) == '[' && t.equals("Ljava.lang.Object;")) return as(x, t);
    if (is(e.expr, t)) { X r = as(x, t); r.nn = true; return r; }
    fx |= Model.VM;
    thrPoint();
    String code = t.charAt(0) == '[' ? bty(t) + ".cast(" + x.p() + ".r, " + (bty(t).equals("Arr") ? elemCode(t.substring(1)) + ", " : "") + "vm)?" : bty(t) + ".cast(" + x.p() + ".r, vm)?";
    X r = new X(code, t).with(x).impure();
    r.root = x.root; r.fixed = x.fixed; r.nn = x.nn;
    return r;
  }

  X instanceOf(JCInstanceOf e) {
    String t = Model.desc(f, e.pattern.type);
    X x = ex(e.expr);
    fx |= Model.VM;
    X r = new X(bty(t) + ".is(" + x.p() + ".r, " + (bty(t).equals("Arr") ? elemCode(t.substring(1)) + ", " : "") + "vm)", "Z").with(x);
    r.pure = x.pure;
    return r;
  }

  // ---------------------------------------------------------------- operators

  static String numeric(String a, String z) {
    if (a.equals("D") || z.equals("D")) return "D";
    if (a.equals("F") || z.equals("F")) return "F";
    if (a.equals("J") || z.equals("J")) return "J";
    return "I";
  }

  static final Map<JCTree.Tag, String> OPS = Map.ofEntries(Map.entry(JCTree.Tag.PLUS, "+"), Map.entry(JCTree.Tag.MINUS, "-"), Map.entry(JCTree.Tag.MUL, "*"),
      Map.entry(JCTree.Tag.DIV, "/"), Map.entry(JCTree.Tag.MOD, "%"), Map.entry(JCTree.Tag.BITAND, "&"), Map.entry(JCTree.Tag.BITOR, "|"), Map.entry(JCTree.Tag.BITXOR, "^"),
      Map.entry(JCTree.Tag.SL, "<<"), Map.entry(JCTree.Tag.SR, ">>"), Map.entry(JCTree.Tag.USR, ">>>"), Map.entry(JCTree.Tag.EQ, "=="), Map.entry(JCTree.Tag.NE, "!="),
      Map.entry(JCTree.Tag.LT, "<"), Map.entry(JCTree.Tag.GT, ">"), Map.entry(JCTree.Tag.LE, "<="), Map.entry(JCTree.Tag.GE, ">="), Map.entry(JCTree.Tag.AND, "&&"), Map.entry(JCTree.Tag.OR, "||"));

  X binary(JCBinary e) {
    String op = OPS.get(e.getTag());
    if (ty(e).equals("Ljava.lang.String;")) return concat(e);
    if (op.equals("&&") || op.equals("||")) {
      X a = ex(e.lhs, "Z");
      Facts before = facts;
      int changed = changes.size();
      Set<Object> o = new HashSet<>(old);
      learn(e.lhs, op.equals("&&"));
      X z = ex(e.rhs, "Z");
      old.addAll(o); restore(before, changed);
      return new X(a.p() + " " + op + " " + z.p(), "Z").with(a, z).loose();
    }
    return operate(op, ex(e.lhs), ex(e.rhs), ty(e), e.rhs.type.constValue());
  }

  X operate(String op, X a, X z, String result, Object rhsConst) {
    if (Model.isRef(a.ty) && Model.isRef(z.ty)) {
      Seq q = seq(List.of(a, z), false);
      a = q.xs.get(0); z = q.xs.get(1);
      boolean n = z.s.equals("Object.null"), l = a.s.equals("Object.null");
      if (n && l) return block(q.pre, constant(op.equals("=="), "Z"));
      return block(q.pre, new X((l ? "0" : a.p() + ".r") + " " + op + " " + (n ? "0" : z.p() + ".r"), "Z").with(q).loose());
    }
    boolean shift = op.equals("<<") || op.equals(">>") || op.equals(">>>"), bool = a.ty.equals("Z");
    String t = bool ? "Z" : shift ? numeric(a.ty, "I") : numeric(a.ty, z.ty);
    boolean cmp = op.equals("==") || op.equals("!=") || op.equals("<") || op.equals(">") || op.equals("<=") || op.equals(">=");
    if (cmp && !bool) t = narrow(a, z, t);
    if (!cmp && !bool) arith = true;
    a = conv(a, t);
    z = bool ? z : shift ? conv(conv(z, numeric(z.ty, "I")), t) : conv(z, t);
    // Two numbers do not say which type is meant.
    if (!bool && a.k != null && z.k != null) { X y = new X(typed(a), a.ty).with(a); y.pure = a.pure; y.atom = true; a = y; }
    Seq q = seq(List.of(a, z), false);
    a = q.xs.get(0); z = q.xs.get(1);
    String s;
    boolean atom = false, fails = false;
    if (bool && (op.equals("&") || op.equals("|") || op.equals("^"))) {
      if (op.equals("^")) s = a.p() + " != " + z.p();
      else { s = (op.equals("&") ? "band(" : "bor(") + a.s + ", " + z.s + ")"; atom = true; }
    } else if (op.equals(">>>")) {
      String u = t.equals("J") ? "u64" : "u32", i = t.equals("J") ? "i64" : "i32";
      s = "(" + suffixed(a, i) + ".to_" + u + "() >> " + suffixed(z, i) + ".to_" + u + "()).to_" + i + "()";
      atom = true;
    } else if ((op.equals("/") || op.equals("%")) && (t.equals("I") || t.equals("J"))) {
      long k = rhsConst instanceof Number ? ((Number) rhsConst).longValue() : rhsConst instanceof Character ? (Character) rhsConst : 0;
      if (k != 0 && k != -1) s = a.p() + " " + op + " " + z.p();
      else { s = (t.equals("J") ? "l" : "i") + (op.equals("/") ? "div(" : "rem(") + a.s + ", " + z.s + ")?"; atom = fails = true; thrPoint(); }
    } else if (op.equals("%")) { s = (t.equals("D") ? "drem(" : "frem(") + a.s + ", " + z.s + ")"; atom = true; }
    else {
      s = a.p() + " " + op + " " + z.p();
    }
    X r = new X(s, cmp || bool ? "Z" : t).with(q);
    r.atom = atom;
    if (fails) r.pure = false;
    return block(q.pre, r);
  }

  /** Comparing two chars, or a char with a constant that fits, needs no conversion to int. */
  static String narrow(X a, X z, String t) {
    if (a.ty.equals(z.ty)) return a.ty;
    for (int i = 0; i < 2; i++) {
      X v = i == 0 ? a : z, k = i == 0 ? z : a;
      if (k.k == null || "BSC".indexOf(v.ty.charAt(0)) < 0 || "IBSC".indexOf(k.ty.charAt(0)) < 0) continue;
      long l = ((Number) Build.coerceConst(k.k, "J")).longValue();
      if (v.ty.equals("B") ? l == (byte) l : v.ty.equals("S") ? l == (short) l : l == (char) l) return v.ty;
    }
    return t;
  }

/** A number that says its type itself, for places where Blood does not know which one is meant. */
String typed(X x) {
  if (x.k == null || x.named || x.ty.length() != 1 || "IBSC".indexOf(x.ty.charAt(0)) < 0) return x.s;
  String n = String.valueOf(((Number) Build.coerceConst(x.k, x.ty)).longValue());
  return x.s.startsWith("I32") ? x.s : n + bty(x.ty);
}

static String suffixed(X x, String suffix) { return x.s.matches("-?[0-9]+") ? x.s.startsWith("-") ? "(" + x.s + suffix + ")" : x.s + suffix : x.p(); }

  /** String concatenation. Every operand becomes a string before the next one is evaluated. */
  X concat(JCBinary e) {
    List<JCExpression> parts = new ArrayList<>();
    flatten(e, parts);
    List<X> xs = new ArrayList<>();
    for (JCExpression p : parts) xs.add(toStr(ex(p)));
    return cat(xs);
  }

  void flatten(JCExpression e, List<JCExpression> out) {
    e = TreeInfo.skipParens(e);
    if (e instanceof JCBinary && e.getTag() == JCTree.Tag.PLUS && e.type.constValue() == null && ty(e).equals("Ljava.lang.String;")) {
      visited.add(e);
      flatten(((JCBinary) e).lhs, out);
      JCExpression r = ((JCBinary) e).rhs;
      if (ty(r).equals("Ljava.lang.String;")) flatten(r, out); else out.add(r);
    } else out.add(e);
  }

  X cat(List<X> xs) {
    while (xs.size() > 8) {
      List<X> head = new ArrayList<>(xs.subList(0, 8)), tail = xs.subList(8, xs.size());
      List<X> n = new ArrayList<>();
      n.add(cat(head));
      n.addAll(tail);
      xs = n;
    }
    Seq q = seq(xs, true);
    gcPoint();
    X r = new X("cat" + xs.size() + "(" + list(q.xs) + ", vm, mut th)?", "Ljava.lang.String;").with(q).impure();
    r.gc = r.nn = true;
    return block(q.pre, r);
  }

  X toStr(X x) {
    String t = x.ty;
    if (t.equals("Ljava.lang.String;")) return x;
    if (t.equals("N")) { return constant("null", t); }
    String fn, arg;
    switch (t.charAt(0)) {
      case 'I': case 'B': case 'S': fn = "valueOf_int"; arg = "I"; break;
      case 'J': fn = "valueOf_long"; arg = "J"; break;
      case 'C': fn = "valueOf_char"; arg = "C"; break;
      case 'Z': fn = "valueOf_boolean"; arg = "Z"; break;
      case 'F': fn = "valueOf_float"; arg = "F"; break;
      case 'D': fn = "valueOf_double"; arg = "D"; break;
      default: fn = "valueOf_Object"; arg = "Ljava.lang.Object;";
    }
    Cls s = w.classes.get("java.lang.String");
    Meth v = s.meths.get(Model.key("valueOf", List.of(arg), "Ljava.lang.String;"));
    if (v == null) { w.miss("java.lang.String." + fn, c.flat); v = s.meths.values().iterator().next(); }
    X r = call(v, null, List.of(conv(x, arg)), null);
    r.nn = !arg.startsWith("L"); // toString can return null
    return r;
  }

  X unary(JCUnary e, boolean value) {
    JCTree.Tag t = e.getTag();
    if (t == JCTree.Tag.NULLCHK) return checked(ex(e.arg), null);
    if (t.isIncOrDecUnaryOp()) return incDec(e, value);
    X a = t == JCTree.Tag.NOT ? ex(e.arg, "Z") : ex(e.arg, ty(e));
    String op = t == JCTree.Tag.NOT ? "!" : t == JCTree.Tag.NEG ? "-" : t == JCTree.Tag.COMPL ? "~" : "";
    if (op.equals("-")) arith = true;
    // `-(true ? 0 : i)`: javac leaves a number whose type nothing tells.
    String in = a.k == null || a.named ? a.p() : typed(a);
    X r = new X(op + (in.startsWith("-") ? "(" + in + ")" : in), a.ty).with(a);
    r.pure = a.pure;
    r.atom = op.equals("!") || op.isEmpty() && a.atom;
    return r;
  }

  // ---------------------------------------------------------------- assignment

  /** A place that can be read and written; `pre` has the temporaries its parts are held in. */
  final class Place {
    String pre = "";
    X load;
    Symbol local;
    Function<X, String> store;
    String ty;
    Set<Symbol> writes = Set.of();
    boolean gc, storeFails;
    boolean starts; // storing runs a class initializer first
    boolean replaces; // storing registers what was there, and that can collect
    Set<Symbol> reads = Set.of();
  }

  String holdIn(Place p, X x) {
    String t = temp();
    p.pre += "let " + t + ": " + bty(x.ty) + " = " + x.s + "; ";
    return t;
  }

  /** Whether a part of a place has to be evaluated on its own because the value comes next, in a temporary. */
  static boolean first(X part, X value) { return !part.pure || part.mem && !value.pure; }

  /** `twice`: it is read and written. `held`: `value` goes into a temporary before it is stored. */
  Place place(JCExpression e, boolean twice, X value, boolean held) {
    e = TreeInfo.skipParens(e);
    Place p = new Place();
    boolean valueGc = value != null && value.gc, valuePure = value == null || value.pure;
    if (e instanceof JCArrayAccess) {
      JCArrayAccess a = (JCArrayAccess) e;
      X arr = ex(a.indexed), idx = ex(a.index, "I");
      p.gc = arr.gc || idx.gc;
      p.reads = X.union(arr.reads, idx.reads);
      p.writes = X.union(arr.writes, idx.writes);
      if (value != null && !Collections.disjoint(arr.reads, value.writes) || !Collections.disjoint(arr.reads, idx.writes)) arr.root = arr.fixed;
      if (idx.gc || valueGc) arr = keep(arr);
      boolean clash = false;
      for (Symbol s : idx.writes) clash |= arr.reads.contains(s);
      if (value != null) for (Symbol s : value.writes) clash |= p.reads.contains(s);
      if (held && !value.always() && (first(arr, value) || first(idx, value))) clash = true;
      if (clash || twice && !(arr.s.matches("\\w+"))) { X y = new X(holdIn(p, arr), arr.ty); y.root = arr.root; y.fixed = arr.fixed; y.pure = true; arr = y; }
      if (clash || twice && !(idx.s.matches("\\w+"))) { X y = new X(holdIn(p, idx), "I"); y.pure = true; idx = y; }
      X fa = arr, fi = idx;
      p.ty = arr.ty.substring(1);
      p.load = elem(arr, idx.s, idx, a.indexed);
      String text = nulls.store(p.ty, a.indexed);
      p.storeFails = true;
      // Parts of words are written by C code.
      if ("BCS".contains(p.ty)) fx |= Model.IO;
      p.store = v -> fa.p() + ".set(" + fi.s + ", " + (Model.isRef(p.ty) ? v.p() + ".r, " + elemCode(p.ty) : v.s) + ", " + b.site(m, text) + ", vm)?";
      return p;
    }
    Symbol s = TreeInfo.symbol(e);
    if (!isField(s)) {
      p.load = local(s, twice);
      p.local = s;
      p.ty = p.load.ty;
      p.writes = Set.of(s);
      Integer k = slotOf.get(s);
      String n = names.get(s);
      p.store = v -> n + " = " + (k == null || v.fixed ? v.s : keep(v.p(), k));
      if (k != null) fx |= Model.VM;
      return p;
    }
    Fld v = fld(s);
    p.ty = v.ty;
    if (v.isStatic) {
      if (e instanceof JCFieldAccess) p.pre += base(((JCFieldAccess) e).selected);
      X r = new X("", v.ty);
      String on = init(v.cls, r);
      p.gc = r.gc;
      if (!on.equals("vm")) {
        if (twice) { p.pre += "let _ = " + on + "; "; on = "vm"; }
        else p.starts = true;
      }
      String vmArg = on;
      p.load = staticGet(s);
      p.store = x -> v.cls.name + "." + v.name + "set(" + x.s + ", " + vmArg + ")";
      return p;
    }
    X o = e instanceof JCFieldAccess ? ex(((JCFieldAccess) e).selected) : thisX();
    p.gc = o.gc;
    p.reads = o.reads;
    p.writes = o.writes;
    o = as(o, "L" + v.cls.flat + ";");
    if (value != null && !Collections.disjoint(o.reads, value.writes)) o.root = o.fixed;
    if (valueGc) o = keep(o);
    boolean clash = false;
    if (value != null) for (Symbol x : value.writes) clash |= o.reads.contains(x);
    if (held && !value.always() && first(o, value)) clash = true;
    if (clash || !o.nn && !valuePure || twice && !o.s.matches("\\w+")) { X y = new X(holdIn(p, o), o.ty); y.root = o.root; y.fixed = o.fixed; y.nn = o.nn; y.pure = true; o = y; }
    X fo = o;
    JCExpression of = e instanceof JCFieldAccess ? ((JCFieldAccess) e).selected : null;
    p.load = fieldGet(fo, s, nulls.read(s, of));
    String text = nulls.assign(s, of);
    fx |= Model.VM;
    if (!fo.nn) p.storeFails = true;
    boolean making = v.vol && m.ctor && fo.isThis;
    if (b.replaced(v)) {
      p.replaces = p.storeFails = true;
      p.store = x -> (twice ? fo : checked(fo, text)).p() + "." + v.name + "put(" + x.s + ", vm, mut th)?";
      return p;
    }
    // `o.f += v` finds out that `o` is null when it reads `f`.
    p.store = x -> (twice ? fo : checked(fo, text)).p() + "." + v.name + (making ? "init" : "set") + "(" + x.s + ", vm)";
    return p;
  }

  X assign(JCAssign e, boolean value) {
    String t = ty(e.lhs);
    before(e.lhs);
    Set<Object> o = new HashSet<>(old);
    X v = ex(e.rhs, t);
    if (!v.writes.isEmpty()) old.addAll(o);
    Place p = place(e.lhs, false, v, value);
    if (p.starts) v = keep(v); else if (p.gc) behindGc(v);
    given(p, v);
    X r = new X("", t);
    r.gc = p.gc || v.gc;
    r.reads = X.union(p.reads, v.reads);
    r.writes = X.union(p.writes, v.writes);
    // From then on the object keeps what it got.
    if (p.replaces) { v = keep(v).fixed(); gcPoint(); r.gc = true; }
    if (!value) {
      // `obj.f = v`: the null check comes after v.
      if (!p.pre.isEmpty() && p.storeFails && !v.pure) { String tmp = holdIn(p, v); X y = new X(tmp, t); r.s = p.pre + p.store.apply(y); }
      else r.s = p.pre + p.store.apply(v);
      return r;
    }
    boolean local = !isField(symbolOr(e.lhs)) && !(TreeInfo.skipParens(e.lhs) instanceof JCArrayAccess);
    if (local) {
      r.s = "{ " + p.pre + p.store.apply(v) + "; " + p.load.s + " }";
      r.reads = X.union(r.reads, p.writes);
      r.root = slotOf.containsKey(p.local) || v.root; r.fixed = v.fixed;
    } else {
      boolean again = v.always();
      String tmp = again ? v.s : holdIn(p, v);
      r.s = "{ " + p.pre + p.store.apply(new X(tmp, t)) + "; " + (again ? typed(v) : tmp) + " }";
      r.root = v.root; r.fixed = v.fixed;
    }
    r.nn = v.nn;
    r.atom = false;
    return r;
  }

  Symbol symbolOr(JCExpression e) {
    e = TreeInfo.skipParens(e);
    Symbol s = e instanceof JCArrayAccess ? null : TreeInfo.symbol(e);
    return s == null ? f.syms.lengthVar : s;
  }

  X assignOp(JCAssignOp e, boolean value) {
    String op = OPS.get(e.getTag().noAssignOp());
    String t = ty(e.lhs);
    before(e.lhs);
    Set<Object> o = new HashSet<>(old);
    X rhs = ex(e.rhs);
    boolean str = t.equals("Ljava.lang.String;");
    if (str) rhs = toStr(rhs);
    if (!rhs.writes.isEmpty()) old.addAll(o);
    Place p = place(e.lhs, true, rhs, false);
    if (p.gc) behindGc(rhs);
    X now;
    if (str) now = cat(new ArrayList<>(List.of(p.load, rhs)));
    else {
      X l = p.load;
      // The old value is read before the right side runs.
      if (!rhs.pure && !(l.pure && l.reads.isEmpty())) {
        boolean changes = l.reads.isEmpty();
        for (Symbol s : rhs.writes) changes |= l.reads.contains(s);
        if (changes) { X y = new X(holdIn(p, l), l.ty); y.pure = true; l = y; }
      }
      now = conv(operate(op, l, rhs, t, e.rhs.type.constValue()), t);
    }
    return finish(p, now, null, t, rhs, value);
  }

  X incDec(JCUnary e, boolean value) {
    JCTree.Tag tag = e.getTag();
    String t = ty(e.arg);
    Place p = place(e.arg, true, null, false);
    boolean post = tag == JCTree.Tag.POSTINC || tag == JCTree.Tag.POSTDEC;
    String op = tag == JCTree.Tag.POSTINC || tag == JCTree.Tag.PREINC ? "+" : "-";
    X l = p.load;
    String old = null;
    if (value && post) { old = holdIn(p, l); X y = new X(old, t); y.pure = true; l = y; }
    X one = new X(t.equals("J") ? "1i64" : t.equals("D") || t.equals("F") ? "1.0" : "1", numeric(t, "I"));
    one.pure = true;
    X now = conv(operate(op, l, one, t, 1), t);
    return finish(p, now, old, t, one, value);
  }

  /** A local gets another value. */
  void given(Place p, X v) {
    if (p.local == null || !Model.isRef(p.ty)) return;
    given(p.local, v);
    changes.add(p.local);
    forget(Set.of(p.local));
  }
  /** The code of the right side is made first, but the left side runs first: locals that it changes can have any value. */
  private void before(JCExpression lhs) {
    if (TreeInfo.skipParens(lhs) instanceof JCIdent) return;
    Set<Symbol> s = changedIn(lhs);
    if (s.isEmpty()) return;
    changes.addAll(s); forget(s);
    for (Symbol x : s) if (Model.isRef(Model.desc(f, x.type))) { old.add(x); old.add(loose(x)); losses.add(loose(x)); }
  }

  X finish(Place p, X now, String old, String t, X rhs, boolean value) {
    given(p, now);
    X r = new X("", t);
    r.gc = p.gc || rhs.gc || now.gc;
    r.reads = X.union(p.reads, X.union(rhs.reads, p.load.reads));
    r.writes = X.union(p.writes, rhs.writes);
    if (!value) { r.s = p.pre + p.store.apply(now); return r; }
    r.atom = false;
    if (old != null) { r.s = "{ " + p.pre + p.store.apply(now) + "; " + old + " }"; return r; }
    String tmp = holdIn(p, now);
    r.s = "{ " + p.pre + p.store.apply(new X(tmp, t)) + "; " + tmp + " }";
    return r;
  }

  X let(LetExpr e) {
    StringBuilder pre = new StringBuilder();
    X all = new X("", ty((JCExpression) e.expr));
    for (JCStatement s : e.defs) {
      if (s instanceof JCVariableDecl) {
        JCVariableDecl d = (JCVariableDecl) s;
        X i = ex(d.init, Model.desc(f, d.sym.type));
        declareLocal(d.sym);
        pre.append(letLine(d.sym, i)).append("; ");
        all.with(i);
      } else if (s instanceof JCExpressionStatement) { X i = discard(((JCExpressionStatement) s).expr); pre.append(i.s).append("; "); all.with(i); }
      else throw bug(s, "let");
    }
    X v = ex((JCExpression) e.expr);
    X r = new X("{ " + pre + v.s + " }", v.ty).with(v, all).impure().loose();
    r.root = v.root; r.fixed = v.fixed;
    return r;
  }

  abstract X adapt(X x, String t);
  abstract void declareLocal(Symbol s);
  abstract String letLine(Symbol s, X init);

  /** A condition: Blood wants parentheses around one that has braces in it. */
  String cond(JCExpression e) {
    X x = ex(e, "Z");
    return x.s.indexOf('{') >= 0 ? "(" + x.s + ")" : x.s;
  }

  /** An expression whose value nobody wants, as a statement. */
  X discard(JCExpression e) {
    e = TreeInfo.skipParens(e);
    if (e instanceof JCAssign) return made(e, assign((JCAssign) e, false));
    if (e instanceof JCAssignOp) return made(e, assignOp((JCAssignOp) e, false));
    if (e instanceof JCUnary && e.getTag().isIncOrDecUnaryOp()) return made(e, incDec((JCUnary) e, false));
    X x = ex(e);
    if (!x.ty.equals("V")) { X r = new X("let _ = " + x.s, "V").with(x); return r; }
    return x;
  }

  // ---------------------------------------------------------------- calls

  X apply(JCMethodInvocation e) {
    Symbol sym = TreeInfo.symbol(e.meth);
    if (sym instanceof DynamicMethodSymbol) return lambda(e);
    MethodSymbol s = (MethodSymbol) sym;
    JCExpression meth = TreeInfo.skipParens(e.meth);
    Type x = s.externalType(f.types);
    List<String> ps = Model.descs(f, x.getParameterTypes());
    String ret = Model.desc(f, x.getReturnType());
    X recv = null;
    boolean direct = false;
    if (!s.isStatic()) {
      if (meth instanceof JCFieldAccess) {
        JCExpression sel = ((JCFieldAccess) meth).selected;
        recv = ex(sel);
        direct = TreeInfo.name(sel) == f.names._super;
      } else recv = thisX();
    }
    List<X> args = new ArrayList<>();
    int i = 0;
    for (JCExpression a : e.args) args.add(ex(a, i < ps.size() ? ps.get(i++) : ty(a)));
    if (s.owner == f.syms.arrayClass || recv != null && recv.ty.charAt(0) == '[' && s.name.contentEquals("clone")) {
      X k = keep(checked(recv, nulls.invoke(e.meth)));
      gcPoint();
      X r = new X(k.p() + ".clone_(vm, mut th)?", recv.ty).with(k).impure();
      r.gc = r.nn = true;
      return as(r, ret);
    }
    if (Build.byHandle(s)) {
      List<X> packed = new ArrayList<>();
      for (X a : args) packed.add(adapt(a, "Ljava.lang.Object;"));
      Cls h = w.cls(f, (ClassSymbol) s.owner);
      X text = constant(Build.handleCall(f, s), "Ljava.lang.String;");
      if (packed.size() == 1) return adapt(call(lookup(h, "call", List.of("Ljava.lang.String;", "Ljava.lang.Object;"), "Ljava.lang.Object;", e), recv, List.of(text, packed.get(0)), nulls.invoke(e.meth)), ret);
      Seq q = seq(packed, true);
      gcPoint();
      StringBuilder l = new StringBuilder();
      for (X a : q.xs) l.append(l.length() == 0 ? "" : ", ").append(a.p()).append(".r");
      X arr = new X("Arr." + (args.isEmpty() ? "new(0" : "from([" + l + "]") + ", C_Object, vm, mut th)?", "[Ljava.lang.Object;").with(q).impure();
      arr.gc = arr.nn = true;
      return adapt(call(lookup(h, "call", List.of("Ljava.lang.String;", "[Ljava.lang.Object;"), "Ljava.lang.Object;", e), recv, List.of(text, block(q.pre, arr)), nulls.invoke(e.meth)), ret);
    }
    if (s.isConstructor()) {
      Cls o = w.cls(f, (ClassSymbol) s.owner);
      if (o.flat.equals("java.lang.Object")) return new X("()", "V");
      Meth k = lookup(o, s.name.toString(), ps, ret, e);
      return call(k, as(thisX(), "L" + o.flat + ";"), args, null);
    }
    Cls o = w.cls(f, (ClassSymbol) s.owner);
    Meth k = lookup(o, s.name.toString(), ps, ret, e);
    String text = recv == null ? null : nulls.invoke(e.meth);
    if (recv != null && Build.logs(c, s)) {
      // Java looks at the stack to find out who logs. Here the call says it.
      List<String> more = new ArrayList<>(List.of("Ljava.lang.String;", "Ljava.lang.String;"));
      more.addAll(ps);
      Meth from = w.find(o, Model.key(k.jname, more, ret));
      if (from != null) { k = from; args.add(0, constant(c.flat, "Ljava.lang.String;")); args.add(1, constant(m.jname, "Ljava.lang.String;")); }
    }
    if (recv != null && !direct) return invoke(k, recv, args, text);
    if (s.isStatic() && meth instanceof JCFieldAccess) {
      String first = base(((JCFieldAccess) meth).selected);
      if (!first.isEmpty()) for (X a : args) behindGc(a);
      return block(first, call(k, recv, args, text));
    }
    return call(k, recv, args, text);
  }

  Meth lookup(Cls o, String name, List<String> ps, String ret, JCTree at) {
    String key = Model.key(name, ps, ret);
    Meth k = w.find(o, key);
    if (k != null) return k;
    w.miss(o.flat + "." + key, c.flat);
    synchronized (o) {
      k = o.meths.get(key);
      if (k == null) {
        k = new Meth();
        k.cls = o; k.jname = name; k.params = ps; k.ret = ret; k.desc = key.substring(name.length());
        k.nat = k.absent = true; k.isStatic = true; k.fx = Model.VM | Model.TH | Model.THR | Model.IO | Model.GC;
        k.name = Build.unique(o, Build.ident(name.equals("<init>") ? "init" : name));
        o.meths.put(key, k);
      }
    }
    return k;
  }

  /** A virtual call. One possible body: call it; several: go through the function that chooses. */
  X invoke(Meth k, X recv, List<X> args, String text) {
    if (k.isStatic || k.ctor) return call(k, recv, args, text);
    Dispatch d = b.dispatch(k);
    if (d == null) return call(k, recv, args, text);
    if (d.targets.size() == 1 && !d.open) return call(d.targets.keySet().iterator().next(), recv, args, text);
    X r = callAs(k.cls.name + "." + d.name, k, d.fx | Model.VM | Model.THR, as(recv, "L" + k.cls.flat + ";"), args, text, d.targets.keySet());
    if (d.open || d.outside) r.root = r.fixed = false;
    return r;
  }

  X call(Meth k, X recv, List<X> args, String text) {
    if (k.ctor) return callAs(k.cls.name + "." + k.name, k, k.fx, recv, args, null, List.of(k));
    if (k.isStatic) return callAs(k.cls.name + "." + k.name, k, k.fx, null, args, null, List.of(k));
    return callAs(k.cls.name + "." + k.name, k, k.fx, as(recv, "L" + k.cls.flat + ";"), args, text, List.of(k));
  }

  /** `text`: what Java says if the receiver is null. */
  X callAs(String fn, Meth k, int kfx, X recv, List<X> args, String text, Collection<Meth> to) {
    callees.addAll(to);
    fx |= kfx;
    List<X> all = new ArrayList<>();
    if (recv != null) all.add(recv);
    all.addAll(args);
    // A static method starts its class after its arguments were evaluated.
    boolean start = k.isStatic && !k.ctor && k.decl != null && due(k.cls);
    Seq q = seq(all, (kfx & Model.GC) != 0 || start);
    String on = "vm";
    if (start) {
      on = init(k.cls, new X("", "V"));
      if ((kfx & Model.VM) == 0) {
        boolean pure = true;
        for (X a : args) pure &= a.pure && !a.mem;
        if (!pure && q.pre.isEmpty()) hoist(q);
        // Now the locals among the arguments are read after that.
        if (q.pre.isEmpty()) for (X x : args) behindGc(x);
        q.pre += "let _ = " + on + "; ";
      }
    }
    // It can be old, and no constructor asks for that at its start, see Out.fresh.
    if (again != null && k.ctor && recv != null) on = "vm.again(" + again + ".r)";
    if (recv != null && !k.ctor && !recv.nn) {
      boolean plain = true;
      for (X a : args) plain &= a.pure;
      // Java evaluates the arguments before it looks at the receiver.
      if (!plain && q.pre.isEmpty()) hoist(q);
      q.xs.set(0, checked(q.xs.get(0), text));
    }
    StringBuilder s = new StringBuilder(fn).append('(').append(list(q.xs));
    String sep = q.xs.isEmpty() ? "" : ", ";
    if ((kfx & Model.VM) != 0) { s.append(sep).append(on); sep = ", "; }
    if ((kfx & Model.TH) != 0) s.append(sep).append("mut th");
    s.append(')');
    if ((kfx & Model.THR) != 0) s.append('?');
    X r = new X(s.toString(), k.ret).with(q).impure();
    r.gc |= (kfx & Model.GC) != 0 || start;
    if (Model.isRef(k.ret)) {
      // What comes back can be reached from the arguments, if that is so for every method that this one can be.
      boolean tight = true, fix = true, root = true;
      for (Meth t : to) tight &= !t.loose && !t.nat && !t.absent && (t.decl != null && t.decl.body != null);
      for (X x : all) fix &= x.fixed || !Model.isRef(x.ty);
      for (X x : q.xs) root &= x.root || !Model.isRef(x.ty);
      // While an object is being made, its fields can still get other values.
      r.fixed = tight && fix && !m.ctor; r.root = tight && root && !m.ctor;
    }
    if ((kfx & Model.GC) != 0) gcPoint(); else if ((kfx & Model.LAST) != 0) lastPoint();
    if ((kfx & Model.THR) != 0) thrPoint();
    if ((kfx & Model.SPIN) != 0) spinSeq++;
    return block(q.pre, r);
  }

  X newClass(JCNewClass e) {
    MethodSymbol s = (MethodSymbol) e.constructor;
    Cls o = w.cls(f, (ClassSymbol) s.owner);
    List<String> ps = Model.descs(f, s.externalType(f.types).getParameterTypes());
    List<X> args = new ArrayList<>();
    int i = 0;
    for (JCExpression a : e.args) args.add(ex(a, i < ps.size() ? ps.get(i++) : ty(a)));
    Meth k = lookup(o, "<init>", ps, "V", e);
    return construct(o, k, args);
  }

  X construct(Cls o, Meth k, List<X> args) {
    X on = new X("", "V");
    String init = init(o, on);
    int kfx = k.fx | Model.VM | Model.TH | Model.THR | Model.GC;
    X r = callAs(o.name + "." + k.name.replaceFirst("^init", "new"), k, kfx, null, args, null, List.of(k));
    X y = new X(r.s, "L" + o.flat + ";").with(r).impure();
    y.atom = r.atom;
    y.gc = y.nn = true;
    if (init.equals("vm")) return y;
    for (X a : args) behindGc(a);
    return block("let _ = " + init + "; ", y);
  }

  X lambda(JCMethodInvocation e) {
    Cls k = w.lambdas.get(e);
    List<X> args = new ArrayList<>();
    int i = 0;
    for (JCExpression a : e.args) args.add(ex(a, k.lambda.captured.get(i++)));
    Seq q = seq(args, true);
    gcPoint();
    X r = new X(k.name + ".new(" + list(q.xs) + (q.xs.isEmpty() ? "" : ", ") + "vm, mut th)?", "L" + k.flat + ";").with(q).impure();
    r.gc = r.nn = true;
    return as(block(q.pre, r), ty(e));
  }

  // ---------------------------------------------------------------- arrays

  X newArray(JCNewArray e) {
    String t = ty(e), el = t.substring(1);
    boolean ref = Model.isRef(el);
    X r;
    if (e.elems != null) {
      List<X> xs = new ArrayList<>();
      for (JCExpression a : e.elems) xs.add(ex(a, el));
      Seq q = seq(xs, true);
      StringBuilder s = new StringBuilder(bty(t)).append(xs.isEmpty() ? ".new(0" : ".from([");
      if (!xs.isEmpty()) { for (int i = 0; i < q.xs.size(); i++) { X x = q.xs.get(i); s.append(i == 0 ? "" : ", ").append(ref ? x.p() + ".r" : x.s); } s.append(']'); }
      s.append(ref ? ", " + elemCode(el) : "").append(", vm, mut th)?");
      r = block(q.pre, new X(s.toString(), t).with(q).impure());
    } else if (e.dims.size() == 1) {
      X n = ex(e.dims.head, "I");
      r = new X(bty(t) + ".new(" + n.s + (ref ? ", " + elemCode(el) : "") + ", vm, mut th)?", t).with(n).impure();
    } else {
      List<X> ns = new ArrayList<>();
      for (JCExpression d : e.dims) ns.add(ex(d, "I"));
      Seq q = seq(ns, false);
      StringBuilder s = new StringBuilder("newMulti([");
      for (int i = 0; i < ns.size(); i++) s.append(i == 0 ? "" : ", ").append(q.xs.get(i).s);
      String leaf = t;
      for (int i = 0; i < ns.size(); i++) leaf = leaf.substring(1);
      s.append("], ").append(elemCode(el)).append(", ").append(leafKind(leaf)).append(", vm, mut th)?");
      r = block(q.pre, new X(s.toString(), t).with(q).impure());
    }
    gcPoint();
    r.gc = r.nn = true;
    return r;
  }

  /** Class number of the innermost arrays of a multi-dimensional one: 1..8 for primitives, 9 for references. */
  static int leafKind(String ty) { int i = "IJBCSZDF".indexOf(ty.charAt(0)); return i < 0 ? 9 : i + 1; }
}
