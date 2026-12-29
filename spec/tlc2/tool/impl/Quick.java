package tlc2.tool.impl;

import java.util.*;
import tla2sany.semantic.*;
import tlc2.output.*;
import tlc2.tool.*;
import tlc2.tool.coverage.CostModel;
import tlc2.util.Context;
import tlc2.util.IdThread;
import tlc2.value.Values;
import tlc2.value.impl.*;
import util.Assert;
import util.UniqueString;

/** For the translator: this method stays a function of its own, with a frame. A virtual call then only jumps to it, and what a large one needs of registers and of the stack is not taken for the small ones, too. */
@interface Apart { }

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
    final OpDefNode of; final int tool; /** Nothing in it asks for a value in another state: see `Stirs`. */ final boolean still; private volatile Node body; int size; final FormalParamNode[] formals;
    Def(OpDefNode d, int t) { of = d; tool = t; formals = d.getParams(); still = d.still; }
    Node body(Tool t) { Node b = body; return b != null ? b : make(t); }
    private synchronized Node make(Tool t) { if (body == null) { Maker m = new Maker(t, still); Scope s = null; for (FormalParamNode p : formals) s = m.add(s, p); Node b = m.node(of.getBody(), s); size = m.size; body = b; } return body; }
  }
  /** The names at a place of a definition, the last one first. */
  static final class Scope { final SymbolNode name; final int at; final Scope next; Scope(SymbolNode n, int i, Scope s) { name = n; at = i; next = s; } }

  /** What stays the same while TLC works out one definition: the states, and what else its evaluator gets. */
  static final class Env { final Tool tool; final TLCState s0, s1; final CostModel cm; final Stack stack; /** Whether other threads can sort a record while this one looks at it. */ final boolean several; Env(Tool t, TLCState a, TLCState b, CostModel c, Stack s) { tool = t; s0 = a; s1 = b; cm = c; stack = s; several = s.several; }
    /** One more expression that is worked out: see `Few`. */ void count() { Tool t = tool; if (t.counts && ++t.work > t.most) stla.spec.Few.stop(t); }
  }
  /**
   * The frames of a thread. One that is done is used again by the next call. Nobody holds on to it: TLC only gets values and chains of names (`Frame.context`), an argument for later stands in a frame further up, and that is done before. If something fails, `call` takes the frames back.
   */
  static final class Stack {
    private Frame[] all = new Frame[64]; int top, high; final boolean several = tlc2.TLCGlobals.getNumWorkers() != 1;
    Frame next(int n, Env e, Context d, int deep) {
      if (deep > DEEP) throw new StackOverflowError(); e.count(); if (top == all.length) all = Arrays.copyOf(all, 2 * top); Frame f = all[top]; if (f == null || f.at.length < n) all[top] = f = new Frame(Math.max(n, 6)); if (++top > high) high = top; f.env = e; f.base = d; f.deep = deep; return f;
    }
    /** How much of Java's stack the calls take that are not done yet. */
    int deep() { return top == 0 ? 0 : all[top - 1].deep; }
    /** The frames from `n` on are done. When all are, they let go of their values: else a large one could stay in memory for a long time. */
    void back(int n) { top = n; if (n > 0) return; for (int i = 0; i < high; i++) all[i].clear(); high = 0; if (all.length > 1024) all = Arrays.copyOf(all, 1024); }
  }
  private static final ThreadLocal<Stack> STACK = ThreadLocal.withInitial(Stack::new);
  private static Stack stackOf() { Thread t = Thread.currentThread(); if (!(t instanceof IdThread)) return STACK.get(); IdThread i = (IdThread) t; if (i.quick == null) i.quick = new Stack(); return (Stack) i.quick; }

  /** What one call has: the arguments, the names of its LETs, and those of its quantifiers. Each is a value, a `Later`, or a `LazyValue` of TLC. */
  static final class Frame {
    final Object[] at; private final Later[] own; Env env; /** What TLC has where there are no names of this definition. */ Context base; private int deep;
    Frame(int n) { at = new Object[n]; own = new Later[n]; }
    void clear() { Arrays.fill(at, null); for (Later l : own) if (l != null) { l.frame = null; l.value = null; l.lazy = null; } env = null; base = null; }
    /** Something for later, for the name at `i`. What this place had before is done. */
    void later(int i, Node n, Frame f) { Later l = own[i]; if (l == null) own[i] = l = new Later(); l.node = n; l.frame = f; l.value = null; l.lazy = null; at[i] = l; }
    /** TLC's chain with these names. */
    Context context(Scope s) { if (s == null) return base; if (s.name == null) return SHUT; Object v = at[s.at]; Context c = context(s.next); return c.let(s.name, v instanceof Later ? ((Later) v).lazy() : v); }
    /** The value of the name at `i`. Mostly it is there already. */
    Value name(int i, int control) { Object v = at[i]; if (v instanceof Later) { Value w = ((Later) v).value; if (w != null) return w; } else if (!(v instanceof LazyValue)) return (Value) v; return value(i, control); }
    @Apart Value value(int i, int control) { Object v = at[i]; return v instanceof Later ? ((Later) v).value(control) : v instanceof LazyValue ? ((LazyValue) v).getValue(env.tool, env.s0, env.s1, control) : (Value) v; }
  }
  /** An argument that is worked out when somebody asks for it. */
  static final class Later {
    private Node node; private Frame frame; private Value value; private int how; private LazyValue lazy;
    @Apart Value value(int control) {
      if (value != null) return value; Env e = frame.env; if (lazy != null) return lazy.getValue(e.tool, e.s0, e.s1, control); Value v = node.of(frame, control); if (lazy == null) { value = v; how = control; } else lazy.keep(v, e.tool, e.s0, e.s1, control); return v;
    }
    /** The same for TLC. A value that is there stays the one. Without one, it takes the names as they are now: those of quantifiers have other values later. */
    LazyValue lazy() { if (lazy == null) { Env e = frame.env; LazyValue l = new LazyValue(node.expr, frame.context(node.scope), true, e.cm); if (value != null) l.keep(value, e.tool, e.s0, e.s1, how); lazy = l; value = null; } return lazy; }
  }

  abstract static class Node {
    final SemanticNode expr; final Scope scope; Node(SemanticNode e, Scope s) { expr = e; scope = s; }
    abstract Value of(Frame f, int control);
    /**
     * Puts it into the place of an argument: a value that is there already, or something for later. `still`: whoever gets it only asks for it in the same states. `shared`: that also holds for the definition that the call stands in. Then both can have the same one: nobody makes it forget
     * its value.
     */
    void later(Frame g, int i, Frame f, boolean still, boolean shared) { if (near) { Value v = now(f, still, shared); if (v != null) { g.at[i] = v; return; } } g.later(i, this, f); }
    /**
     * Its value if all that it needs is there already and nothing can go wrong, else null. Then nobody can notice when it is worked out, nor whether anybody asks for it, and there is no need to put it off. A value that was worked out in this state is only good for somebody who asks in the same one: `still`.
     * And a name keeps its value only as long as nobody asks for it in another state. If the definition that the call stands in does that, TLC could work the name out once more before it needs this here, and that can print: so then a name counts as one that has no value yet, `shared`.
     */
    Value now(Frame f, boolean still, boolean shared) { return null; }
    /** Whether that is worth a look: a name or a constant, or a field, an element or a number that is made of such. */ boolean near;
    /** The place of a name; -2 for a constant, whose value is `fixed`; -1 for everything else. */ int slot = -1; Value fixed;
    /** Whether it is always true or false, or an error. */ boolean truth;
    /** Its value. Names and constants are nearly half of all nodes that are worked out, so this is short enough to stand in whoever asks. */
    static Value get(Node n, Frame f, int control) { int i = n.slot; return i >= 0 ? f.name(i, control) : i == -1 ? n.of(f, control) : n.fixed; }
    /** For a condition, a formula in a list, and so on: 1 if it is true, 0 if it is false. If it is no boolean, `no` says so, in the words of whoever asks. */
    int test(Frame f, int control, Node asks, int part) { Value v = of(f, control); return v == BoolValue.ValTrue ? 1 : v == BoolValue.ValFalse ? 0 : v instanceof BoolValue ? ((BoolValue) v).val ? 1 : 0 : asks.no(v, part, this); }
    int no(Value v, int part, Node n) { throw new IllegalStateException(); }
    final Value tlc(Frame f, int control) { Env e = f.env; return e.tool.eval(expr, f.context(scope), e.s0, e.s1, control, e.cm); }
  }

  /** TLC calls the body of `d`. */
  static Value call(Def d, Tool t, ExprOrOpArgNode[] args, Context c, TLCState s0, TLCState s1, int control, CostModel cm) {
    Node b = d.body(t); Stack k = stackOf(); int top = k.top; Frame f = k.next(d.size, new Env(t, s0, s1, cm, k), c.shut(), k.deep());
    try { for (int i = 0; i < args.length; i++) f.at[i] = t.getVal(args[i], c, true, cm, t.toolId); return b.of(f, control); } finally { k.back(top); }
  }

  /** What a definition sees instead of the names of whoever uses it. */
  private static final Context SHUT = Context.Empty.let(EXCEPT_AT, IntValue.ValOne).shut();
  private static BoolValue bool(boolean b) { return b ? BoolValue.ValTrue : BoolValue.ValFalse; }

  static final class Other extends Node { Other(SemanticNode e, Scope s) { super(e, s); } Value of(Frame f, int control) { return tlc(f, control); } }
  /** An expression with a label: errors name the place with it. */
  static final class Same extends Node { final Node a; Same(SemanticNode e, Scope s, Node x) { super(e, s); a = x; } @Apart Value of(Frame f, int control) { return get(a, f, control); } @Apart int test(Frame f, int control, Node asks, int part) { if (a.truth) return a.test(f, control, asks, part); Value v = get(a, f, control); return v instanceof BoolValue ? ((BoolValue) v).val ? 1 : 0 : asks.no(v, part, this); } }
  static final class Const extends Node { final Value v; Const(SemanticNode e, Scope s, Value v) { super(e, s); this.v = v; fixed = v; slot = -2; near = true; } Value now(Frame f, boolean still, boolean shared) { return v; } Value of(Frame f, int control) { return v; } void later(Frame g, int i, Frame f, boolean still, boolean shared) { g.at[i] = v; } }
  static final class Name extends Node { final int at; Name(SemanticNode e, Scope s, int i) { super(e, s); at = i; slot = i; near = true; } Value of(Frame f, int control) { return f.value(at, control); }
    Value now(Frame f, boolean still, boolean shared) { Object v = f.at[at]; return v instanceof Later ? shared ? ((Later) v).value : null : v instanceof LazyValue ? null : (Value) v; }
    /** Each name keeps a value of its own, as in TLC: ENABLED can ask one of them in another state, and then that one forgets what it had. If nobody does that, all of them have the same one. */
    void later(Frame g, int i, Frame f, boolean still, boolean shared) { Object v = f.at[at]; if (shared || v instanceof Value && !(v instanceof LazyValue)) g.at[i] = v; else g.later(i, this, f); }
  }
  static final class Var extends Node {
    final UniqueString name; Var(SemanticNode e, Scope s, UniqueString n) { super(e, s); name = n; near = true; }
    Value now(Frame f, boolean still, boolean shared) { return still ? (Value) f.env.s0.lookup(name) : null; }
    @Apart Value of(Frame f, int control) { Object v = f.env.s0.lookup(name); return v != null ? (Value) v : tlc(f, control); }
    /** As an argument it is one for later, as in TLC, if whoever gets it can ask for it in the next state. */
    void later(Frame g, int i, Frame f, boolean still, boolean shared) { Object v = still ? f.env.s0.lookup(name) : null; if (v != null) g.at[i] = v; else g.later(i, this, f); }
  }
  static final class Call extends Node {
    final Def d; final Node[] args; final int around; final boolean shared; Call(SemanticNode e, Scope s, Def d, Node[] a, int i, boolean b) { super(e, s); this.d = d; args = a; around = i; shared = b && d.still; }
    @Apart Value of(Frame f, int control) {
      Env e = f.env; Node b = d.body(e.tool); Stack k = e.stack; Frame g = k.next(d.size, e, scope == null ? f.base : SHUT, f.deep + around);
      for (int i = 0; i < args.length; i++) args[i].later(g, i, f, d.still, shared); Value v = b.of(g, control); k.top--; return v;
    }
  }
  /**
   * The call of a small definition, whose body stands here and has its names in the frame of whoever calls it. An argument that is a name of the caller, too, has no place of its own if both can have the same one.
   */
  static final class Within extends Node {
    final Def d; final Node[] args; final int[] at; final Node body; final boolean shared; Within(SemanticNode e, Scope s, Def d, Node[] a, int[] i, Node b, boolean c) { super(e, s); this.d = d; args = a; at = i; body = b; shared = c; truth = b.truth; }
    private void enter(Frame f) { f.env.count(); for (int i = 0; i < at.length; i++) args[i].later(f, at[i], f, d.still, shared); }
    @Apart Value of(Frame f, int control) { enter(f); return get(body, f, control); }
    @Apart int test(Frame f, int control, Node asks, int part) { if (!truth) return super.test(f, control, asks, part); enter(f); return body.test(f, control, asks, part); }
  }
  static final class Let extends Node {
    final int[] at; final Node[] defs; final Node body; /** Whether the definition that it stands in asks in one state only. */ final boolean still; Let(SemanticNode e, Scope s, int[] i, Node[] d, Node b, boolean t) { super(e, s); at = i; defs = d; body = b; still = t; }
    private void enter(Frame f) { for (int i = 0; i < at.length; i++) { Node d = defs[i]; Value v = still && d.near ? d.now(f, true, true) : null; if (v != null) f.at[at[i]] = v; else f.later(at[i], d, f); } }
    @Apart Value of(Frame f, int control) { enter(f); return get(body, f, control); }
    @Apart int test(Frame f, int control, Node asks, int part) { if (!body.truth) return super.test(f, control, asks, part); enter(f); return body.test(f, control, asks, part); }
  }
  /** An operator in Java. */
  static final class Java extends Node {
    final MethodValue v; final Node[] args; final Node a, b; final int kind; Java(SemanticNode e, Scope s, MethodValue v, Node[] l, int k) { super(e, s); this.v = v; args = l; a = l[0]; b = l.length > 1 ? l[1] : null; kind = k; near = a.near && (l.length == 2 ? b.near && (kind == 1 || kind == 2 || kind >= 7 && kind <= 9) : l.length == 1 && (kind == LEN || kind == HEAD)); }
    Value now(Frame f, boolean still, boolean shared) {
      Value a = this.a.now(f, still, shared); if (a == null) return null; if (kind > 20) { if (!(a instanceof TupleValue)) return null; Value[] x = ((TupleValue) a).elems; return kind == LEN ? IntValue.gen(x.length) : x.length > 0 ? x[0] : null; }
      Value b = this.b.now(f, still, shared); if (!(a instanceof IntValue && b instanceof IntValue)) return null; int x = ((IntValue) a).val, y = ((IntValue) b).val;
      switch (kind) {
        case 1: { long r = (long) x + y; return r == (int) r ? IntValue.gen((int) r) : null; }
        case 2: { long r = (long) x - y; return r == (int) r ? IntValue.gen((int) r) : null; }
        case 8: return y > 0 ? IntValue.gen(Math.floorMod(x, y)) : null;
        default: return x >= 0 && y > 0 ? IntValue.gen(x / y) : null;
      }
    }
    @Apart Value of(Frame f, int control) {
      if (args.length == 2) {
        Value a = get(this.a, f, control), b = get(this.b, f, control);
        if (kind > 20) { // the same as in `tlc2.module.Sequences`
          if (kind == APPEND && a instanceof TupleValue) { Value[] x = ((TupleValue) a).elems, y = new Value[x.length + 1]; System.arraycopy(x, 0, y, 0, x.length); y[x.length] = b; return new TupleValue(y); }
          if (kind == CONCAT && a instanceof TupleValue && b instanceof TupleValue) { Value[] x = ((TupleValue) a).elems, y = ((TupleValue) b).elems, z = new Value[x.length + y.length]; System.arraycopy(x, 0, z, 0, x.length); System.arraycopy(y, 0, z, x.length, y.length); return new TupleValue(z); }
        } else if (kind != 0 && a instanceof IntValue && b instanceof IntValue) {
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
      if (args.length == 1) {
        Value a = get(this.a, f, control);
        if (kind > 20 && a instanceof TupleValue) { Value[] x = ((TupleValue) a).elems; if (kind == LEN) return IntValue.gen(x.length); if (kind == HEAD && x.length > 0) return x[0]; if (kind == TAIL && x.length > 0) { Value[] y = new Value[x.length - 1]; System.arraycopy(x, 1, y, 0, y.length); return new TupleValue(y); } }
        else if (kind == NEG && a instanceof IntValue) { int x = ((IntValue) a).val; if (x != Integer.MIN_VALUE) return IntValue.gen(-x); }
        return v.eval(new Value[] {a}, control);
      }
      Value[] l = new Value[args.length]; for (int i = 0; i < l.length; i++) l[i] = get(args[i], f, control); return v.eval(l, control);
    }
    private static final int NEG = 10, LEN = 21, HEAD = 22, TAIL = 23, APPEND = 24, CONCAT = 25;
    @Apart int test(Frame f, int control, Node asks, int part) {
      if (kind >= 3 && kind <= 6) { Value a = get(this.a, f, control), b = get(this.b, f, control); if (a instanceof IntValue && b instanceof IntValue) { int x = ((IntValue) a).val, y = ((IntValue) b).val; return (kind == 3 ? x < y : kind == 4 ? x <= y : kind == 5 ? x > y : x >= y) ? 1 : 0; } Value r = v.eval(new Value[] {a, b}, control); return r instanceof BoolValue ? ((BoolValue) r).val ? 1 : 0 : asks.no(r, part, this); }
      return super.test(f, control, asks, part);
    }
    /** Those with a short way. */
    static int kind(MethodValue v) {
      String m = QuietTool.method(v); if (!m.startsWith("tlc2.module.")) return 0; if (m.startsWith("tlc2.module.Sequences.")) switch (m.substring(22)) { case "Len": return LEN; case "Head": return HEAD; case "Tail": return TAIL; case "Append": return APPEND; case "Concat": return CONCAT; default: return 0; }
      if (m.equals("tlc2.module.Integers.Neg")) return NEG; if (!m.startsWith("tlc2.module.Integers.") && !m.startsWith("tlc2.module.Naturals.")) return 0;
      switch (m.substring(m.lastIndexOf('.') + 1)) { case "Plus": return 1; case "Minus": return 2; case "LT": return 3; case "LE": return 4; case "GT": return 5; case "GEQ": return 6; case "Divide": return m.startsWith("tlc2.module.Naturals.") ? 9 : 7; case "Mod": return 8; default: return 0; }
    }
  }

  static final class If extends Node {
    final Node a, b, c; If(SemanticNode e, Scope s, Node[] x) { super(e, s); a = x[0]; b = x[1]; c = x[2]; }
    int no(Value v, int part, Node n) { Assert.fail("A non-boolean expression (" + v.getKindString() + ") was used as the condition of an IF.\n" + expr, expr, Context.Empty); return 0; }
    @Apart Value of(Frame f, int control) { return a.test(f, control, this, 0) != 0 ? get(b, f, control) : get(c, f, control); }
    @Apart int test(Frame f, int control, Node asks, int part) { Value v; if (asks instanceof Two || asks instanceof If) return a.test(f, control, this, 0) != 0 ? b.test(f, control, asks, part) : c.test(f, control, asks, part); v = of(f, control); return v instanceof BoolValue ? ((BoolValue) v).val ? 1 : 0 : asks.no(v, part, this); } // the others name the expression that they have asked, and that is this one
  }
  static final class Case extends Node {
    final Node[] when, then; Case(SemanticNode e, Scope s, Node[] a, Node[] b) { super(e, s); when = a; then = b; }
    int no(Value v, int part, Node n) { Assert.fail("A non-boolean expression (" + v.getKindString() + ") was used as a condition of a CASE. " + n.expr, n.expr, Context.Empty); return 0; }
    @Apart Value of(Frame f, int control) {
      Node other = null;
      for (int i = 0; i < when.length; i++) {
        if (when[i] == null) { other = then[i]; continue; }
        if (when[i].test(f, control, this, 0) != 0) return get(then[i], f, control);
      }
      if (other == null) Assert.fail("Attempted to evaluate a CASE with no conditions true.\n" + expr, expr, Context.Empty); return get(other, f, control);
    }
  }
  /** A list of conjuncts or disjuncts. */
  static final class All extends Node {
    final Node[] l; final boolean and; All(SemanticNode e, Scope s, Node[] x, boolean a) { super(e, s); truth = true; l = x; and = a; }
    int no(Value v, int part, Node n) { Assert.fail("A non-boolean expression (" + v.getKindString() + ") was used as a formula in a " + (and ? "con" : "dis") + "junction.\n" + n.expr, n.expr, Context.Empty); return 0; }
    @Apart int test(Frame f, int control, Node asks, int part) { for (Node n : l) if (n.test(f, control, this, 0) != 0 != and) return and ? 0 : 1; return and ? 1 : 0; }
    @Apart Value of(Frame f, int control) { return bool(test(f, control, this, 0) != 0); }
  }
  /** P /\ Q, P \/ Q, P => Q. */
  static final class Two extends Node {
    final Node a, b; final int op; Two(SemanticNode e, Scope s, Node[] x, int o) { super(e, s); truth = true; a = x[0]; b = x[1]; op = o; }
    int no(Value v, int part, Node n) { Assert.fail("Attempted to evaluate an expression of form P " + (op == OPCODE_land ? "/\\" : op == OPCODE_lor ? "\\/" : "=>") + " Q when " + (part == 0 ? "P" : "Q") + " was\n" + v.getKindString() + ".\n" + expr, expr, Context.Empty); return 0; }
    @Apart int test(Frame f, int control, Node asks, int part) { boolean p = a.test(f, control, this, 0) != 0; if (op == OPCODE_lor ? p : !p) return op != OPCODE_land ? 1 : 0; return b.test(f, control, this, 1); }
    @Apart Value of(Frame f, int control) { return bool(test(f, control, this, 0) != 0); }
  }
  static final class Not extends Node {
    final Node a; Not(SemanticNode e, Scope s, Node x) { super(e, s); truth = true; a = x; }
    int no(Value v, int part, Node n) { Assert.fail("Attempted to apply the operator ~ to a non-boolean\n(" + v.getKindString() + ")\n" + expr, a.expr, Context.Empty); return 0; }
    @Apart int test(Frame f, int control, Node asks, int part) { return 1 - a.test(f, control, this, 0); }
    @Apart Value of(Frame f, int control) { return bool(a.test(f, control, this, 0) == 0); }
  }
  static final class Compare extends Node {
    final Node a, b; final int op; Compare(SemanticNode e, Scope s, Node[] x, int o) { super(e, s); truth = true; a = x[0]; b = x[1]; op = o; }
    @Apart Value of(Frame f, int control) { return bool(test(f, control, this, 0) != 0); }
    @Apart int test(Frame f, int control, Node asks, int part) {
      Value x = get(a, f, control), y = get(b, f, control);
      if (op == OPCODE_eq || op == OPCODE_noteq) { boolean r = x instanceof StringValue && y instanceof StringValue ? ((StringValue) x).val.equals(((StringValue) y).val) : x instanceof IntValue && y instanceof IntValue ? ((IntValue) x).val == ((IntValue) y).val : x.equals(y); return r == (op == OPCODE_eq) ? 1 : 0; }
      return y.member(x) == (op == OPCODE_in) ? 1 : 0;
    }
  }
  static final class Apply extends Node {
    final Node g, a; Apply(SemanticNode e, Scope s, Node[] x) { super(e, s); g = x[0]; a = x[1]; near = g.near && a.near; }
    Value now(Frame f, boolean still, boolean shared) { Value v = g.now(f, still, shared); if (!(v instanceof TupleValue)) return null; Value w = a.now(f, still, shared); if (!(w instanceof IntValue)) return null; Value[] l = ((TupleValue) v).elems; int i = ((IntValue) w).val; return i > 0 && i <= l.length ? l[i - 1] : null; }
    @Apart Value of(Frame f, int control) {
      Value v = get(g, f, EvalControl.setKeepLazy(control));
      if (v instanceof TupleValue) { Value w = get(a, f, control); Value[] l = ((TupleValue) v).elems; if (w instanceof IntValue) { int i = ((IntValue) w).val; if (i > 0 && i <= l.length) return l[i - 1]; } return ((TupleValue) v).apply(w, control); }
      if (!(v instanceof FcnRcdValue || v instanceof FcnLambdaValue || v instanceof TupleValue || v instanceof RecordValue)) Assert.fail("A non-function (" + v.getKindString() + ") was applied as a function.\n" + expr, expr, Context.Empty);
      return ((FunctionValue) v).apply(get(a, f, control), control);
    }
  }
  static final class Field extends Node {
    final Node r; final Value name; /** Where it was the last time. */ private int last; Field(SemanticNode e, Scope s, Node x, Value n) { super(e, s); r = x; name = n; near = r.near; }
    Value now(Frame f, boolean still, boolean shared) {
      Value v = r.now(f, still, shared); if (!(v instanceof RecordValue)) return null; RecordValue q = (RecordValue) v; if (f.env.several && !q.isNormalized()) return null;
      UniqueString[] l = q.names; UniqueString u = ((StringValue) name).val; int k = last; if (k >= l.length || !l[k].equals(u)) { k = 0; while (k < l.length && !l[k].equals(u)) k++; if (k == l.length) return null; if (!f.env.several) last = k; } return q.values[k];
    }
    @Apart Value of(Frame f, int control) {
      Value v = get(r, f, control);
      if (v instanceof RecordValue) { 
        RecordValue q = (RecordValue) v; Value w;
        if (!f.env.several || q.isNormalized()) {
          UniqueString[] l = q.names; UniqueString u = ((StringValue) name).val; int k = last; if (k >= l.length || !l[k].equals(u)) { k = 0; while (k < l.length && !l[k].equals(u)) k++; // a state that was on disk has names of its own, with the same numbers
            if (!f.env.several) last = k; } // with several threads, all of them would write to the same place
          w = k < l.length ? q.values[k] : null;
        } else w = q.select(name); // another worker may be sorting it
        if (w == null) Assert.fail("Attempted to select nonexistent field " + name + " from the record\n" + Values.ppr(v.toString()) + "\n" + expr, expr, Context.Empty); return w; }
      FcnRcdValue g = (FcnRcdValue) v.toFcnRcd(); if (g == null) Assert.fail("Attempted to select field " + name + " from a non-record value " + Values.ppr(v.toString()) + "\n" + expr, expr, Context.Empty); return g.apply(name, control);
    }
  }
  static final class Rcd extends Node {
    final UniqueString[] names; final Node[] l; /** Then nobody moves them, and all records can have the same list. The record counts as one that nobody has sorted yet, as in TLC: DOMAIN of it finds other errors. */ private final boolean sorted; Rcd(SemanticNode e, Scope s, UniqueString[] n, Node[] x) { super(e, s); names = n; l = x; boolean b = true; for (int i = 1; i < n.length; i++) b &= n[i - 1].compareTo(n[i]) < 0; sorted = b; }
    @Apart Value of(Frame f, int control) { Value[] v = new Value[l.length]; for (int i = 0; i < v.length; i++) v[i] = get(l[i], f, control); return new RecordValue(sorted ? names : names.clone(), v, false, f.env.cm); }
  }
  static final class Tup extends Node { final Node[] l; Tup(SemanticNode e, Scope s, Node[] x) { super(e, s); l = x; } @Apart Value of(Frame f, int control) { Value[] v = new Value[l.length]; for (int i = 0; i < v.length; i++) v[i] = get(l[i], f, control); return new TupleValue(v, f.env.cm); } }
  static final class Enum extends Node { final Node[] l; Enum(SemanticNode e, Scope s, Node[] x) { super(e, s); l = x; } @Apart Value of(Frame f, int control) { ValueVec v = new ValueVec(l.length); for (Node n : l) v.addElement(get(n, f, control)); return new SetEnumValue(v, false, f.env.cm); } }
  static final class Except extends Node {
    final Node r; final Node[][] path; final Node[] to; final int[] at; Except(SemanticNode e, Scope s, Node x, Node[][] p, Node[] t, int[] i) { super(e, s); r = x; path = p; to = t; at = i; }
    @Apart Value of(Frame f, int control) {
      Value v = get(r, f, control);
      for (int i = 0; i < path.length; i++) {
        Value[] l = new Value[path[i].length]; for (int j = 0; j < l.length; j++) l[j] = get(path[i][j], f, control); Value old = v.select(l);
        if (old == null) { MP.printWarning(EC.TLC_EXCEPT_APPLIED_TO_UNKNOWN_FIELD, new String[] {r.expr.toString()}); continue; }
        f.at[at[i]] = old; v = v.takeExcept(new ValueExcept(l, get(to[i], f, control)));
      }
      return v;
    }
  }
  static final class Domain extends Node {
    final Node a; Domain(SemanticNode e, Scope s, Node x) { super(e, s); a = x; }
    @Apart Value of(Frame f, int control) { Value v = get(a, f, control); if (!(v instanceof FunctionValue)) Assert.fail("Attempted to apply the operator DOMAIN to a non-function\n(" + v.getKindString() + ")\n" + expr, expr, Context.Empty); return ((FunctionValue) v).getDomain(); }
  }
  /** \E, \A, {e : x \in S} and {x \in S : p} with one name. */
  static final class Each extends Node {
    final Node set, body; final int at, op; final ExprNode bound; int no(Value v, int part, Node n) { Assert.fail(EC.TLC_EXPECTED_VALUE, new String[] {"boolean", expr.toString()}, body.expr, Context.Empty); return 0; } Each(SemanticNode e, Scope s, Node x, Node b, int i, int o, ExprNode d) { super(e, s); set = x; body = b; at = i; op = o; bound = d; }
    @Apart Value of(Frame f, int control) {
      Value s = get(set, f, control);
      if (op == OPCODE_sso) {
        if (!(s instanceof Reducible)) return new SetPredValue(((OpApplNode) expr).getBdedQuantSymbolLists()[0][0], s, body.expr, f.env.tool, f.context(scope), f.env.s0, f.env.s1, control, f.env.cm);
        ValueVec l = new ValueVec(); ValueEnumeration n = ((Enumerable) s).elements(); Value x;
        while ((x = n.nextElement()) != null) {
          f.env.count(); f.at[at] = x; Value v = get(body, f, control); if (!(v instanceof BoolValue)) Assert.fail("Attempted to evaluate an expression of form {x \\in S : P(x)} when P was " + v.getKindString() + ".\n" + body.expr, body.expr, Context.Empty); if (((BoolValue) v).val) l.addElement(x);
        }
        return new SetEnumValue(l, s.isNormalized(), f.env.cm);
      }
      if (!(s instanceof Enumerable)) Assert.fail(s.getNonEnumerableErrorMsg(bound), bound, Context.Empty);
      ValueEnumeration n = ((Enumerable) s).elements(Enumerable.Ordering.NORMALIZED); Value next = n.nextElement(); ValueVec l = op == OPCODE_soa ? new ValueVec() : null;
      while (next != null) {
        f.env.count(); f.at[at] = next; next = n.nextElement(); if (l != null) { l.addElement(get(body, f, control)); continue; } // TLC takes the next member before it looks at this one
        if (body.test(f, control, this, 0) != 0 == (op == OPCODE_be)) return bool(op == OPCODE_be);
      }
      return l != null ? new SetEnumValue(l, false, f.env.cm) : bool(op != OPCODE_be);
    }
  }

  /** Looks through a definition and gives each name its place. */
  private static final class Maker {
    private final Tool tool; private boolean still; private int within; /** How much stands in this definition that belongs to others. */ private int grown; int size; Maker(Tool t, boolean b) { tool = t; still = b; }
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
          int[] a = new int[at.size()]; for (int i = 0; i < a.length; i++) a[i] = at.get(i); return new Let(e, s, a, l.toArray(new Node[0]), node(((LetInNode) e).getBody(), in), still);
        }
        default: return new Other(e, s);
      }
    }
    /** A body with at most so many expressions stands in its callers. */
    private static final int SMALL = 16;
    private static int count(SemanticNode e, int n) {
      if (e == null) return n; if (++n > SMALL) return n;
      switch (e.getKind()) {
        case ASTConstants.LabelKind: return count(((LabelNode) e).getBody(), n);
        case ASTConstants.LetInKind: for (OpDefNode d : ((LetInNode) e).getLets()) n = count(d.getBody(), n); return count(((LetInNode) e).getBody(), n);
        case ASTConstants.OpApplKind: { OpApplNode a = (OpApplNode) e; if (a.getBdedQuantBounds() != null) for (ExprNode b : a.getBdedQuantBounds()) n = count(b, n); for (ExprOrOpArgNode x : a.getArgs()) { n = count(x, n); if (n > SMALL) return n; } return n; }
        default: return n;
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
          op = BuiltInOPs.getOpCode(d.getName()); if (op == 0) { Def q = tool.quick(d); if (q == null || q.formals.length != a.length) return new Other(e, s); for (ExprOrOpArgNode x : a) if (!(x instanceof ExprNode)) return new Other(e, s); 
            Node[] l = nodes(a, s); int n1 = count(d.getBody(), 0); if (within >= 4 || size > 60 || n1 > SMALL || grown + n1 > 400) return new Call(e, s, q, l, around, still); grown += n1;
            boolean shared = still && q.still, before = still; Scope in = s == null ? null : new Scope(null, -1, null); List<Node> own = new ArrayList<>(); List<Integer> at = new ArrayList<>();
            for (int i = 0; i < l.length; i++) if (shared && l[i] instanceof Name) in = new Scope(q.formals[i], ((Name) l[i]).at, in); else { in = add(in, q.formals[i]); own.add(l[i]); at.add(in.at); }
            int[] x = new int[at.size()]; for (int i = 0; i < x.length; i++) x[i] = at.get(i); within++; still = q.still; Node b = node(d.getBody(), in); still = before; within--; return new Within(e, s, q, own.toArray(new Node[0]), x, b, shared);
          }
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
