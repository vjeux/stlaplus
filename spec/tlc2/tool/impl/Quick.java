package tlc2.tool.impl;

import java.util.*;
import tla2sany.semantic.*;
import tlc2.output.*;
import tlc2.tool.*;
import tlc2.tool.coverage.CostModel;
import tlc2.util.Context;
import tlc2.value.Values;
import tlc2.value.impl.*;
import util.Assert;
import util.UniqueString;

/**
 * TLC's evaluator once more, for the bodies of definitions of modules. TLC looks for each name in a chain of all names, whenever it comes to one, and makes a new link for each argument. Here each name has its place in a frame, which is known
 * after a definition has been looked through once. Everything else is as in `Tool.evalApplImpl`, in the same order and with the same errors: an argument is worked out when somebody asks for it for the first time, and then kept; a function that
 * is applied stays without a list; the members of a set come in the same order.
 *
 * What is not here goes to TLC's evaluator, with a chain that has the names of the frame (`Frame.context`). From then on the arguments in it are TLC's own `LazyValue`s, and the frame asks these. So it is one object for both, and no value is worked out
 * twice.
 */
final class Quick implements ToolGlobals {
  static final boolean ON = !"false".equals(System.getProperty("stla.quick")) && !LazyValue.LAZYEVAL_OFF;

  /**
   * An operator that calls itself without an end only stops when the stack is full. Here each call takes much less of it than in Java's TLC, and the work for each can grow with the depth, for a set that gets larger, say. So the end would come much later than in TLC. That is why the
   * calls are counted: each one with what it and the expressions around it take at least in Java, in bytes (`least`), as measured with TLC's jar and the parallel collector. When these are twice as many as the stack has, it is full.
   */
  private static final int DEEP = (int) Math.min(1 << 30, 2 * stack());
  /** What an expression takes at least of Java's stack while something in it is worked out. A name in front of an expression, and the names of a LET, take next to nothing. */
  private static int least(SemanticNode e) { return e instanceof OpApplNode ? 180 : 40; }
  private static long stack() {
    long b = 0; try { for (String s : java.lang.management.ManagementFactory.getRuntimeMXBean().getInputArguments()) if (s.startsWith("-Xss")) b = size(s.substring(4)); else if (s.startsWith("-XX:ThreadStackSize=")) b = 1024 * size(s.substring(20)); } catch (RuntimeException e) { } return b <= 0 ? 1 << 20 : b;
  }
  private static long size(String s) { int n = s.length() - 1; int k = "kKmMgG".indexOf(s.charAt(n)); return Long.parseLong(k < 0 ? s : s.substring(0, n)) << (k < 0 ? 0 : 10 * (k / 2 + 1)); }

  /** A definition. */
  static final class Def {
    final OpDefNode of; final int tool; private volatile Node body; int size; final FormalParamNode[] formals;
    Def(OpDefNode d, int t) { of = d; tool = t; formals = d.getParams(); }
    Node body(Tool t) { Node b = body; return b != null ? b : make(t); }
    private synchronized Node make(Tool t) { if (body == null) { Maker m = new Maker(t); Scope s = null; for (FormalParamNode p : formals) s = m.add(s, p); Node b = m.node(of.getBody(), s); size = m.size; body = b; } return body; }
  }
  /** The names at a place of a definition, the last one first. */
  static final class Scope { final SymbolNode name; final int at; final Scope next; Scope(SymbolNode n, int i, Scope s) { name = n; at = i; next = s; } }

  /** What one call has: the arguments, the names of its LETs, and those of its quantifiers. Each is a value, a `Later`, or a `LazyValue` of TLC. */
  static final class Frame {
    final Object[] at; final Tool tool; final TLCState s0, s1; final CostModel cm; /** What TLC has where there are no names of this definition. */ final Context base; private final int deep;
    Frame(int n, Tool t, TLCState a, TLCState b, CostModel c, Context d, int e) { at = new Object[n]; tool = t; s0 = a; s1 = b; cm = c; base = d; deep = e; if (e > DEEP) throw new StackOverflowError(); }
    /** For a call from here. `around`: what it and the expressions around it take. Those that wait for an argument that is worked out later are not counted. */
    Frame(int n, Frame f, Context d, int around) { this(n, f.tool, f.s0, f.s1, f.cm, d, f.deep + around); }
    /** TLC's chain with these names. */
    Context context(Scope s) { if (s == null) return base; Object v = at[s.at]; Context c = context(s.next); return c.let(s.name, v instanceof Later ? ((Later) v).lazy() : v); }
    Value value(int i, int control) { Object v = at[i]; return v instanceof Value ? v instanceof LazyValue ? ((LazyValue) v).getValue(tool, s0, s1, control) : (Value) v : ((Later) v).value(control); }
  }
  /** An argument that is worked out when somebody asks for it. */
  static final class Later {
    private final Node node; private final Frame frame; private Value value; private int how; private LazyValue lazy;
    Later(Node n, Frame f) { node = n; frame = f; }
    Value value(int control) { if (value != null) return value; if (lazy != null) return lazy.getValue(frame.tool, frame.s0, frame.s1, control); Value v = node.of(frame, control); if (lazy == null) { value = v; how = control; } else lazy.keep(v, frame.tool, frame.s0, frame.s1, control); return v; }
    /** The same for TLC. A value that is there stays the one. Without one, it takes the names as they are now: those of quantifiers have other values later. */
    LazyValue lazy() { if (lazy == null) { LazyValue l = new LazyValue(node.expr, frame.context(node.scope), true, frame.cm); if (value != null) l.keep(value, frame.tool, frame.s0, frame.s1, how); lazy = l; value = null; } return lazy; }
  }

  abstract static class Node {
    final SemanticNode expr; final Scope scope; Node(SemanticNode e, Scope s) { expr = e; scope = s; }
    abstract Value of(Frame f, int control);
    /** What stands in the place of an argument: a value that is there already, or something for later. */
    Object later(Frame f) { return new Later(this, f); }
    final Value tlc(Frame f, int control) { return f.tool.eval(expr, f.context(scope), f.s0, f.s1, control, f.cm); }
  }

  /** TLC calls the body of `d`. */
  static Value call(Def d, Tool t, ExprOrOpArgNode[] args, Context c, TLCState s0, TLCState s1, int control, CostModel cm) {
    Node b = d.body(t); Frame f = new Frame(d.size, t, s0, s1, cm, c.shut(), 0); for (int i = 0; i < args.length; i++) f.at[i] = t.getVal(args[i], c, true, cm, t.toolId); return b.of(f, control);
  }

  /** What a definition sees instead of the names of whoever uses it. */
  private static final Context SHUT = Context.Empty.let(EXCEPT_AT, IntValue.ValOne).shut();
  private static BoolValue bool(boolean b) { return b ? BoolValue.ValTrue : BoolValue.ValFalse; }

  static final class Other extends Node { Other(SemanticNode e, Scope s) { super(e, s); } Value of(Frame f, int control) { return tlc(f, control); } }
  /** An expression with a label: errors name the place with it. */
  static final class Same extends Node { final Node a; Same(SemanticNode e, Scope s, Node x) { super(e, s); a = x; } Value of(Frame f, int control) { return a.of(f, control); } }
  static final class Const extends Node { final Value v; Const(SemanticNode e, Scope s, Value v) { super(e, s); this.v = v; } Value of(Frame f, int control) { return v; } Object later(Frame f) { return v; } }
  static final class Name extends Node { final int at; Name(SemanticNode e, Scope s, int i) { super(e, s); at = i; } Value of(Frame f, int control) { return f.value(at, control); }
    /** Each name keeps a value of its own, as in TLC: ENABLED can ask one of them in another state, and then that one forgets what it had. */
    Object later(Frame f) { Object v = f.at[at]; return v instanceof Value && !(v instanceof LazyValue) ? v : new Later(this, f); }
  }
  static final class Var extends Node {
    final UniqueString name; Var(SemanticNode e, Scope s, UniqueString n) { super(e, s); name = n; }
    Value of(Frame f, int control) { Object v = f.s0.lookup(name); return v != null ? (Value) v : tlc(f, control); } // as an argument it is one for later, as in TLC: whoever gets it can ask for it in the next state
  }
  static final class Call extends Node {
    final Def d; final Node[] args; final int around; Call(SemanticNode e, Scope s, Def d, Node[] a, int i) { super(e, s); this.d = d; args = a; around = i; }
    Value of(Frame f, int control) {
      Node b = d.body(f.tool); Frame g = new Frame(d.size, f, scope == null ? f.base : SHUT, around);
      for (int i = 0; i < args.length; i++) g.at[i] = args[i].later(f); return b.of(g, control);
    }
  }
  static final class Let extends Node {
    final int[] at; final Node[] defs; final Node body; Let(SemanticNode e, Scope s, int[] i, Node[] d, Node b) { super(e, s); at = i; defs = d; body = b; }
    Value of(Frame f, int control) { for (int i = 0; i < at.length; i++) f.at[at[i]] = new Later(defs[i], f); return body.of(f, control); }
  }
  /** An operator in Java. */
  static final class Java extends Node {
    final MethodValue v; final Node[] args; final int kind; Java(SemanticNode e, Scope s, MethodValue v, Node[] a, int k) { super(e, s); this.v = v; args = a; kind = k; }
    Value of(Frame f, int control) {
      if (args.length == 2) {
        Value a = args[0].of(f, control), b = args[1].of(f, control);
        if (kind != 0 && a instanceof IntValue && b instanceof IntValue) {
          int x = ((IntValue) a).val, y = ((IntValue) b).val; long r;
          switch (kind) {
            case 1: r = (long) x + y; if (r == (int) r) return IntValue.gen((int) r); break;
            case 2: r = (long) x - y; if (r == (int) r) return IntValue.gen((int) r); break;
            case 3: return bool(x < y);
            case 4: return bool(x <= y);
            case 5: return bool(x > y);
            case 6: return bool(x >= y);
            case 7: if (y > 0) return IntValue.gen(Math.floorDiv(x, y)); break;
            case 9: if (y > 0) { int q = x / y; return IntValue.gen(q < 0 && q * y != x ? q - 1 : q); } break; // -1 \div 2 is 0 in Naturals, and -1 in Integers
            case 8: if (y > 0) return IntValue.gen(Math.floorMod(x, y)); break;
          }
        }
        return v.eval(new Value[] {a, b}, control);
      }
      Value[] l = new Value[args.length]; for (int i = 0; i < l.length; i++) l[i] = args[i].of(f, control); return v.eval(l, control);
    }
    /** Those with a short way. */
    static int kind(MethodValue v) {
      String m = QuietTool.method(v); if (!m.startsWith("tlc2.module.Integers.") && !m.startsWith("tlc2.module.Naturals.")) return 0;
      switch (m.substring(m.lastIndexOf('.') + 1)) { case "Plus": return 1; case "Minus": return 2; case "LT": return 3; case "LE": return 4; case "GT": return 5; case "GEQ": return 6; case "Divide": return m.startsWith("tlc2.module.Naturals.") ? 9 : 7; case "Mod": return 8; default: return 0; }
    }
  }

  static final class If extends Node {
    final Node a, b, c; If(SemanticNode e, Scope s, Node[] x) { super(e, s); a = x[0]; b = x[1]; c = x[2]; }
    Value of(Frame f, int control) {
      Value v = a.of(f, control); if (!(v instanceof BoolValue)) Assert.fail("A non-boolean expression (" + v.getKindString() + ") was used as the condition of an IF.\n" + expr, expr, Context.Empty);
      return ((BoolValue) v).val ? b.of(f, control) : c.of(f, control);
    }
  }
  static final class Case extends Node {
    final Node[] when, then; Case(SemanticNode e, Scope s, Node[] a, Node[] b) { super(e, s); when = a; then = b; }
    Value of(Frame f, int control) {
      Node other = null;
      for (int i = 0; i < when.length; i++) {
        if (when[i] == null) { other = then[i]; continue; }
        Value v = when[i].of(f, control); if (!(v instanceof BoolValue)) Assert.fail("A non-boolean expression (" + v.getKindString() + ") was used as a condition of a CASE. " + when[i].expr, when[i].expr, Context.Empty);
        if (((BoolValue) v).val) return then[i].of(f, control);
      }
      if (other == null) Assert.fail("Attempted to evaluate a CASE with no conditions true.\n" + expr, expr, Context.Empty); return other.of(f, control);
    }
  }
  /** A list of conjuncts or disjuncts. */
  static final class All extends Node {
    final Node[] l; final boolean and; All(SemanticNode e, Scope s, Node[] x, boolean a) { super(e, s); l = x; and = a; }
    Value of(Frame f, int control) {
      for (Node n : l) {
        Value v = n.of(f, control); if (!(v instanceof BoolValue)) Assert.fail("A non-boolean expression (" + v.getKindString() + ") was used as a formula in a " + (and ? "con" : "dis") + "junction.\n" + n.expr, n.expr, Context.Empty);
        if (((BoolValue) v).val != and) return bool(!and);
      }
      return bool(and);
    }
  }
  /** P /\ Q, P \/ Q, P => Q. */
  static final class Two extends Node {
    final Node a, b; final int op; Two(SemanticNode e, Scope s, Node[] x, int o) { super(e, s); a = x[0]; b = x[1]; op = o; }
    private void no(String which, Value v) { Assert.fail("Attempted to evaluate an expression of form P " + (op == OPCODE_land ? "/\\" : op == OPCODE_lor ? "\\/" : "=>") + " Q when " + which + " was\n" + v.getKindString() + ".\n" + expr, expr, Context.Empty); }
    Value of(Frame f, int control) {
      Value x = a.of(f, control); if (!(x instanceof BoolValue)) no("P", x); boolean p = ((BoolValue) x).val;
      if (op == OPCODE_lor ? p : !p) return bool(op != OPCODE_land); Value y = b.of(f, control); if (!(y instanceof BoolValue)) no("Q", y); return y;
    }
  }
  static final class Not extends Node {
    final Node a; Not(SemanticNode e, Scope s, Node x) { super(e, s); a = x; }
    Value of(Frame f, int control) { Value v = a.of(f, control); if (!(v instanceof BoolValue)) Assert.fail("Attempted to apply the operator ~ to a non-boolean\n(" + v.getKindString() + ")\n" + expr, a.expr, Context.Empty); return bool(!((BoolValue) v).val); }
  }
  static final class Compare extends Node {
    final Node a, b; final int op; Compare(SemanticNode e, Scope s, Node[] x, int o) { super(e, s); a = x[0]; b = x[1]; op = o; }
    Value of(Frame f, int control) {
      Value x = a.of(f, control), y = b.of(f, control);
      switch (op) { case OPCODE_eq: return bool(x.equals(y)); case OPCODE_noteq: return bool(!x.equals(y)); case OPCODE_in: return bool(y.member(x)); default: return bool(!y.member(x)); }
    }
  }
  static final class Apply extends Node {
    final Node g, a; Apply(SemanticNode e, Scope s, Node[] x) { super(e, s); g = x[0]; a = x[1]; }
    Value of(Frame f, int control) {
      Value v = g.of(f, EvalControl.setKeepLazy(control));
      if (!(v instanceof FcnRcdValue || v instanceof FcnLambdaValue || v instanceof TupleValue || v instanceof RecordValue)) Assert.fail("A non-function (" + v.getKindString() + ") was applied as a function.\n" + expr, expr, Context.Empty);
      return ((FunctionValue) v).apply(a.of(f, control), control);
    }
  }
  static final class Field extends Node {
    final Node r; final Value name; Field(SemanticNode e, Scope s, Node x, Value n) { super(e, s); r = x; name = n; }
    Value of(Frame f, int control) {
      Value v = r.of(f, control);
      if (v instanceof RecordValue) { Value w = ((RecordValue) v).select(name); if (w == null) Assert.fail("Attempted to select nonexistent field " + name + " from the record\n" + Values.ppr(v.toString()) + "\n" + expr, expr, Context.Empty); return w; }
      FcnRcdValue g = (FcnRcdValue) v.toFcnRcd(); if (g == null) Assert.fail("Attempted to select field " + name + " from a non-record value " + Values.ppr(v.toString()) + "\n" + expr, expr, Context.Empty); return g.apply(name, control);
    }
  }
  static final class Rcd extends Node {
    final UniqueString[] names; final Node[] l; Rcd(SemanticNode e, Scope s, UniqueString[] n, Node[] x) { super(e, s); names = n; l = x; }
    Value of(Frame f, int control) { Value[] v = new Value[l.length]; for (int i = 0; i < v.length; i++) v[i] = l[i].of(f, control); return new RecordValue(names.clone(), v, false, f.cm); }
  }
  static final class Tup extends Node { final Node[] l; Tup(SemanticNode e, Scope s, Node[] x) { super(e, s); l = x; } Value of(Frame f, int control) { Value[] v = new Value[l.length]; for (int i = 0; i < v.length; i++) v[i] = l[i].of(f, control); return new TupleValue(v, f.cm); } }
  static final class Enum extends Node { final Node[] l; Enum(SemanticNode e, Scope s, Node[] x) { super(e, s); l = x; } Value of(Frame f, int control) { ValueVec v = new ValueVec(l.length); for (Node n : l) v.addElement(n.of(f, control)); return new SetEnumValue(v, false, f.cm); } }
  static final class Except extends Node {
    final Node r; final Node[][] path; final Node[] to; final int[] at; Except(SemanticNode e, Scope s, Node x, Node[][] p, Node[] t, int[] i) { super(e, s); r = x; path = p; to = t; at = i; }
    Value of(Frame f, int control) {
      Value v = r.of(f, control);
      for (int i = 0; i < path.length; i++) {
        Value[] l = new Value[path[i].length]; for (int j = 0; j < l.length; j++) l[j] = path[i][j].of(f, control); Value old = v.select(l);
        if (old == null) { MP.printWarning(EC.TLC_EXCEPT_APPLIED_TO_UNKNOWN_FIELD, new String[] {r.expr.toString()}); continue; }
        f.at[at[i]] = old; v = v.takeExcept(new ValueExcept(l, to[i].of(f, control)));
      }
      return v;
    }
  }
  static final class Domain extends Node {
    final Node a; Domain(SemanticNode e, Scope s, Node x) { super(e, s); a = x; }
    Value of(Frame f, int control) { Value v = a.of(f, control); if (!(v instanceof FunctionValue)) Assert.fail("Attempted to apply the operator DOMAIN to a non-function\n(" + v.getKindString() + ")\n" + expr, expr, Context.Empty); return ((FunctionValue) v).getDomain(); }
  }
  /** \E, \A, {e : x \in S} and {x \in S : p} with one name. */
  static final class Each extends Node {
    final Node set, body; final int at, op; final ExprNode bound; Each(SemanticNode e, Scope s, Node x, Node b, int i, int o, ExprNode d) { super(e, s); set = x; body = b; at = i; op = o; bound = d; }
    Value of(Frame f, int control) {
      Value s = set.of(f, control);
      if (op == OPCODE_sso) {
        if (!(s instanceof Reducible)) return new SetPredValue(((OpApplNode) expr).getBdedQuantSymbolLists()[0][0], s, body.expr, f.tool, f.context(scope), f.s0, f.s1, control, f.cm);
        ValueVec l = new ValueVec(); ValueEnumeration n = ((Enumerable) s).elements(); Value x;
        while ((x = n.nextElement()) != null) {
          f.at[at] = x; Value v = body.of(f, control); if (!(v instanceof BoolValue)) Assert.fail("Attempted to evaluate an expression of form {x \\in S : P(x)} when P was " + v.getKindString() + ".\n" + body.expr, body.expr, Context.Empty); if (((BoolValue) v).val) l.addElement(x);
        }
        return new SetEnumValue(l, s.isNormalized(), f.cm);
      }
      if (!(s instanceof Enumerable)) Assert.fail(s.getNonEnumerableErrorMsg(bound), bound, Context.Empty);
      ValueEnumeration n = ((Enumerable) s).elements(Enumerable.Ordering.NORMALIZED); Value next = n.nextElement(); ValueVec l = op == OPCODE_soa ? new ValueVec() : null;
      while (next != null) {
        f.at[at] = next; next = n.nextElement(); Value v = body.of(f, control); if (l != null) { l.addElement(v); continue; } // TLC takes the next member before it looks at this one
        if (!(v instanceof BoolValue)) Assert.fail(EC.TLC_EXPECTED_VALUE, new String[] {"boolean", expr.toString()}, body.expr, Context.Empty); if (((BoolValue) v).val == (op == OPCODE_be)) return bool(op == OPCODE_be);
      }
      return l != null ? new SetEnumValue(l, false, f.cm) : bool(op != OPCODE_be);
    }
  }

  /** Looks through a definition and gives each name its place. */
  private static final class Maker {
    private final Tool tool; int size; Maker(Tool t) { tool = t; }
    Scope add(Scope s, SymbolNode n) { return new Scope(n, size++, s); }
    private Node[] nodes(ExprOrOpArgNode[] l, Scope s) { Node[] r = new Node[l.length]; for (int i = 0; i < r.length; i++) r[i] = node(l[i], s); return r; }
    /** Bytes of Java's stack for the expression that is looked at, and for all around it in its definition. */
    private int around;
    Node node(SemanticNode e, Scope s) { int l = least(e); around += l; Node n = node1(e, s); around -= l; return n; }
    private Node node1(SemanticNode e, Scope s) {
      switch (e.getKind()) {
        case ASTConstants.NumeralKind: case ASTConstants.DecimalKind: case ASTConstants.StringKind: { Object v = e.getToolObject(tool.toolId); return v instanceof Value ? new Const(e, s, (Value) v) : new Other(e, s); }
        case ASTConstants.AtNodeKind: return name(e, EXCEPT_AT, s);
        case ASTConstants.LabelKind: return new Same(e, s, node(((LabelNode) e).getBody(), s));
        case ASTConstants.OpApplKind: return appl((OpApplNode) e, s);
        case ASTConstants.LetInKind: {
          List<Integer> at = new ArrayList<>(); List<Node> l = new ArrayList<>(); Scope in = s;
          for (OpDefNode d : ((LetInNode) e).getLets()) if (d.getArity() == 0) { l.add(node(d.getBody(), in)); in = add(in, d); at.add(in.at); }
          int[] a = new int[at.size()]; for (int i = 0; i < a.length; i++) a[i] = at.get(i); return new Let(e, s, a, l.toArray(new Node[0]), node(((LetInNode) e).getBody(), in));
        }
        default: return new Other(e, s);
      }
    }
    private Node name(SemanticNode e, SymbolNode n, Scope s) { for (Scope i = s; i != null; i = i.next) if (i.name == n) return new Name(e, s, i.at); return null; }
    private Node appl(OpApplNode e, Scope s) {
      SymbolNode n = e.getOperator(); ExprOrOpArgNode[] a = e.getArgs(); int op = BuiltInOPs.getOpCode(n.getName()); if (e.getToolObject(Once.ID) != null) return new Other(e, s);
      if (op == 0) {
        if (a.length == 0) { Node x = name(e, n, s); if (x != null) return x; }
        for (Scope i = s; i != null; i = i.next) if (i.name == n) return new Other(e, s);
        if (n.getKind() == ASTConstants.VariableDeclKind) return a.length == 0 && tool.lookup(n, Context.Empty, false) == n ? new Var(e, s, n.getName()) : new Other(e, s);
        Object v = tool.lookup(n, Context.Empty, false);
        if (v instanceof OpDefNode) {
          OpDefNode d = (OpDefNode) v; if (a.length == 0) { Value k = tool.steady(n); if (k != null) return new Const(e, s, k); }
          op = BuiltInOPs.getOpCode(d.getName()); if (op == 0) { Def q = tool.quick(d); if (q == null || q.formals.length != a.length) return new Other(e, s); for (ExprOrOpArgNode x : a) if (!(x instanceof ExprNode)) return new Other(e, s); return new Call(e, s, q, nodes(a, s), around); }
        } else if (v instanceof MethodValue) { for (ExprOrOpArgNode x : a) if (!(x instanceof ExprNode)) return new Other(e, s); return a.length == 0 ? new Other(e, s) : new Java(e, s, (MethodValue) v, nodes(a, s), Java.kind((MethodValue) v)); }
        else if (v instanceof Value && !(v instanceof OpValue) && !(v instanceof LazyValue) && a.length == 0) return new Const(e, s, (Value) v);
        else return new Other(e, s);
      }
      switch (op) {
        case OPCODE_ite: return new If(e, s, nodes(a, s));
        case OPCODE_case: {
          Node[] x = new Node[a.length], y = new Node[a.length]; for (int i = 0; i < a.length; i++) { ExprOrOpArgNode[] p = ((OpApplNode) a[i]).getArgs(); x[i] = p[0] == null ? null : node(p[0], s); y[i] = node(p[1], s); } return new Case(e, s, x, y);
        }
        case OPCODE_cl: return new All(e, s, nodes(a, s), true);
        case OPCODE_dl: return new All(e, s, nodes(a, s), false);
        case OPCODE_land: case OPCODE_lor: case OPCODE_implies: return new Two(e, s, nodes(a, s), op);
        case OPCODE_lnot: return new Not(e, s, node(a[0], s));
        case OPCODE_nop: return new Same(e, s, node(a[0], s));
        case OPCODE_eq: case OPCODE_noteq: case OPCODE_in: case OPCODE_notin: return new Compare(e, s, nodes(a, s), op);
        case OPCODE_fa: return a.length == 2 ? new Apply(e, s, nodes(a, s)) : new Other(e, s);
        case OPCODE_rs: { Object v = a[1].getToolObject(tool.toolId); return v instanceof Value ? new Field(e, s, node(a[0], s), (Value) v) : new Other(e, s); }
        case OPCODE_rc: {
          UniqueString[] l = new UniqueString[a.length]; Node[] x = new Node[a.length];
          for (int i = 0; i < a.length; i++) { ExprOrOpArgNode[] p = ((OpApplNode) a[i]).getArgs(); Object v = p[0].getToolObject(tool.toolId); if (!(v instanceof StringValue)) return new Other(e, s); l[i] = ((StringValue) v).getVal(); x[i] = node(p[1], s); } return new Rcd(e, s, l, x);
        }
        case OPCODE_tup: return new Tup(e, s, nodes(a, s));
        case OPCODE_se: return new Enum(e, s, nodes(a, s));
        case OPCODE_domain: return new Domain(e, s, node(a[0], s));
        case OPCODE_exc: {
          int n1 = a.length - 1; Node[][] p = new Node[n1][]; Node[] t = new Node[n1]; int[] at = new int[n1];
          for (int i = 0; i < n1; i++) { ExprOrOpArgNode[] x = ((OpApplNode) a[i + 1]).getArgs(); p[i] = nodes(((OpApplNode) x[0]).getArgs(), s); Scope in = add(s, EXCEPT_AT); at[i] = in.at; t[i] = node(x[1], in); } return new Except(e, s, node(a[0], s), p, t, at);
        }
        case OPCODE_be: case OPCODE_bf: case OPCODE_soa: case OPCODE_sso: {
          FormalParamNode[][] l = e.getBdedQuantSymbolLists(); if (l.length != 1 || l[0].length != 1 || e.isBdedQuantATuple()[0]) return new Other(e, s);
          Node set = node(e.getBdedQuantBounds()[0], s); Scope in = add(s, l[0][0]); return new Each(e, s, set, node(a[0], in), in.at, op, e.getBdedQuantBounds()[0]);
        }
        default: return new Other(e, s);
      }
    }
  }
}
