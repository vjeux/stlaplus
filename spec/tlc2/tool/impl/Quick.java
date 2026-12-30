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
/** For the translator: this method stands in whoever calls it. */
@interface Here { }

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
  /** How large the stack of a thread is, see `Tool.megabytes`. */
  static double megabytes() { return DEEP / 2097152.; }
  /** What an expression takes at least of Java's stack while something in it is worked out. A name in front of an expression, and the names of a LET, take next to nothing. */
  private static int least(SemanticNode e) { return e instanceof OpApplNode ? 180 : 40; }
  private static long stack() {
    long b = 0; try { for (String s : java.lang.management.ManagementFactory.getRuntimeMXBean().getInputArguments()) if (s.startsWith("-Xss")) b = size(s.substring(4)); else if (s.startsWith("-XX:ThreadStackSize=")) b = 1024 * size(s.substring(20)); } catch (RuntimeException e) { } return b <= 0 ? 1 << 20 : b;
  }
  private static long size(String s) { int n = s.length() - 1; int k = "kKmMgG".indexOf(s.charAt(n)); return Long.parseLong(k < 0 ? s : s.substring(0, n)) << (k < 0 ? 0 : 10 * (k / 2 + 1)); }

  /** What a definition, or the name of a theorem or an assumption, stands for. */
  static SemanticNode text(SymbolNode d) { return d instanceof OpDefNode ? ((OpDefNode) d).getBody() : d instanceof ThmOrAssumpDefNode ? ((ThmOrAssumpDefNode) d).getBody() : null; }
  static FormalParamNode[] params(SymbolNode d) { return d instanceof OpDefNode ? ((OpDefNode) d).getParams() : d instanceof ThmOrAssumpDefNode ? ((ThmOrAssumpDefNode) d).getParams() : null; }

  /** A definition, or a theorem or an assumption with a name: for TLC that is one more definition. */
  static final class Def {
    /** What it stands for. */ final SemanticNode text; final int tool; /** See `Tool.made`. */ final int made; /** Nothing in it asks for a value in another state: see `Stirs`. */ final boolean still; private volatile Node body; int size; /** Its arguments; and behind them, inside of an instance, the constants and variables that the instance puts something in place of, if this definition needs them: `own` is how many arguments it has itself. */ final SymbolNode[] formals; final int own; /** See `Asks`: the arguments that whoever calls it works out at once, and all others. */ int[] first, rest;
    Def(SymbolNode d, int t, int made) { this(Quick.text(d), params(d), d.still, t, made, NO_NAMES); }
    private Def(SemanticNode e, SymbolNode[] p, boolean b, int t, int m, SymbolNode[] more) { text = e; tool = t; made = m; own = p.length; formals = Arrays.copyOf(p, own + more.length, SymbolNode[].class); System.arraycopy(more, 0, formals, own, more.length); still = b; }
    /** An expression that stands in no definition, or a definition without arguments that TLC works out by itself. */
    Def(SemanticNode e, boolean still, int t, int made) { this(e, NO_NAMES, still, t, made, NO_NAMES); }
    /** Whether its answers can be kept, see `Kept`: 0 if nobody has asked, 1 if so, 2 if not; and its number then. Two threads can ask at once. */ private volatile int keeps; int number;
    boolean keeps(Tool t) { if (keeps == 0) { synchronized (t) { if (keeps == 0) { boolean b = Kept.can(this, t); if (b) number = t.kept++; keeps = b ? 1 : 2; } } } return keeps == 1; }
    /** The same definition inside of instances, one for each list of names that are replaced. */ private volatile Def[] inside = {};
    /** For the definition as it is outside of an instance: the one that gets these names, too. */
    Def with(SymbolNode[] l) { if (l.length == 0) return this; Def d = find(l); return d != null ? d : add(l); }
    private Def find(SymbolNode[] l) { all: for (Def d : inside) { if (d.formals.length != own + l.length) continue; for (int i = 0; i < l.length; i++) if (d.formals[own + i] != l[i]) continue all; return d; } return null; }
    /** Whoever makes a definition holds its lock, and can come to another one here, whose maker comes to the first one. So this has a lock of its own. */ private static final Object ADD = new Object();
    private Def add(SymbolNode[] l) { synchronized (ADD) { Def d = find(l); if (d != null) return d; Def[] all = Arrays.copyOf(inside, inside.length + 1); all[inside.length] = d = new Def(text, Arrays.copyOf(formals, own), still, tool, made, l); inside = all; return d; } }
    /** The constants and variables that somebody can ask for while this definition is worked out; null if that isn't known. */ private volatile SymbolNode[] needs; private volatile boolean looked; SymbolNode[] needs(Tool t) { if (!looked) { needs = t.needs().of(text); looked = true; } return needs; }
    Node body(Tool t) { Node b = body; return b != null ? b : make(t); }
    private synchronized Node make(Tool t) { if (body == null) { Maker m = new Maker(t, still); Scope s = null; for (SymbolNode p : formals) s = m.add(s, p); Node b = m.node(text, s); size = m.size; int[] at = new int[formals.length]; for (int i = 0; i < at.length; i++) at[i] = i; first = still ? Asks.of(b, at) : NONE_FIRST; rest = Asks.others(first, at.length); body = b; } return body; }
    /** The same if the definition is there already, else null: it may be the one that is being made. */
    int[] known() { return body != null ? first : null; }
  }
  private static final SymbolNode[] NO_NAMES = {};
  /** Which constants and variables an expression can ask for, itself or in a definition that it comes to. Each definition is looked through once, and what it comes to is followed from there. */
  static final class Needs {
    private final Tool tool; private final Map<SemanticNode, Own> known = new IdentityHashMap<>(); /** See `Kept.loops`. */ final Map<Object, Integer> loops = new IdentityHashMap<>(); Needs(Tool t) { tool = t; }
    /** What stands in one definition itself: constants and variables, and the bodies of other definitions. `strange`: something of which nobody here knows what it asks for. */
    private static final class Own { final Set<SymbolNode> names = new LinkedHashSet<>(); final Set<SemanticNode> to = Collections.newSetFromMap(new IdentityHashMap<>()); boolean strange; }
    /** In an order that is always the same for the same expression. Null if it isn't known. */
    synchronized SymbolNode[] of(SemanticNode e) {
      Set<SymbolNode> all = new LinkedHashSet<>(); Set<SemanticNode> seen = Collections.newSetFromMap(new IdentityHashMap<>()); ArrayDeque<SemanticNode> next = new ArrayDeque<>(); seen.add(e); next.add(e);
      while (!next.isEmpty()) { Own o = own(next.poll()); if (o.strange) return null; all.addAll(o.names); for (SemanticNode b : o.to) if (seen.add(b)) next.add(b); } return all.toArray(NO_NAMES);
    }
    private Own own(SemanticNode e) { Own o = known.get(e); if (o == null) { known.put(e, o = new Own()); look(e, o); } return o; }
    private void name(SymbolNode n, Own o) {
      if (BuiltInOPs.getOpCode(n.getName()) != 0) return; if (n instanceof OpDeclNode) o.names.add(n); Object v = tool.lookup(n, Context.Empty, false);
      if (v instanceof OpDefNode) { OpDefNode d = (OpDefNode) v; if (BuiltInOPs.getOpCode(d.getName()) == 0) { if (d.getBody() == null) o.strange = true; else o.to.add(d.getBody()); } } else if (v instanceof ThmOrAssumpDefNode) o.to.add(text((SymbolNode) v)); else o.strange |= !(v instanceof OpDeclNode || v instanceof FormalParamNode || v instanceof Value && !(v instanceof LazyValue));
    }
    private void look(SemanticNode e, Own o) {
      if (e == null) return;
      switch (e.getKind()) {
        case ASTConstants.OpApplKind: { OpApplNode a = (OpApplNode) e; name(a.getOperator(), o); for (ExprOrOpArgNode x : a.getArgs()) look(x, o); if (a.getBdedQuantBounds() != null) for (ExprNode x : a.getBdedQuantBounds()) look(x, o); return; }
        case ASTConstants.OpArgKind: name(((OpArgNode) e).getOp(), o); return;
        case ASTConstants.LabelKind: look(((LabelNode) e).getBody(), o); return;
        case ASTConstants.LetInKind: for (OpDefNode d : ((LetInNode) e).getLets()) look(d.getBody(), o); look(((LetInNode) e).getBody(), o); return;
        case ASTConstants.SubstInKind: for (Subst x : ((SubstInNode) e).getSubsts()) look(x.getExpr(), o); look(((SubstInNode) e).getBody(), o); return;
        case ASTConstants.APSubstInKind: for (Subst x : ((APSubstInNode) e).getSubsts()) look(x.getExpr(), o); look(((APSubstInNode) e).getBody(), o); return;
        case ASTConstants.NumeralKind: case ASTConstants.DecimalKind: case ASTConstants.StringKind: case ASTConstants.AtNodeKind: return;
        default: o.strange = true;
      }
    }
  }
  /** The names at a place of a definition, the last one first. */
  static final class Scope { final SymbolNode name; final int at; final Scope next; /** For a name of a LET: what it stands for. */ final Node def; Scope(SymbolNode n, int i, Scope s, Node d) { this(n, i, s, d, null, null, null); }
    /** For the parameter F(_) of an operator whose body stands in its caller: which operator the caller has put in, the names at that place, and what TLC finds for it. */
    final SymbolNode op; final Scope in; final Object value; Scope(SymbolNode n, int i, Scope s, SymbolNode o, Scope c, Object v) { this(n, i, s, null, o, c, v); }
    /** For the condition of a filter: this name, and all behind it, are in the chain that TLC has there, see `Picks`. */ final boolean there;
    private Scope(SymbolNode n, int i, Scope s, Node d, SymbolNode o, Scope c, Object v) { name = n; at = i; next = s; def = d; op = o; in = c; value = v; there = false; }
    Scope(SymbolNode n, int i, Scope s) { name = n; at = i; next = s; def = null; op = null; in = null; value = null; there = true; }
  }

  /** What stays the same while TLC works out one definition: the states, and what else its evaluator gets. */
  static final class Env { final Tool tool; final TLCState s0, s1; final CostModel cm; final Stack stack; /** Whether other threads can sort a record while this one looks at it. */ final boolean several; /** Whether somebody counts the expressions, see `Few`. */ final boolean counts; /** What `num` has worked out if it is no number, and `test` if it is neither true nor false. */ Value other; Env(Tool t, TLCState a, TLCState b, CostModel c, Stack s) { tool = t; s0 = a; s1 = b; cm = c; stack = s; several = s.several; counts = t.counts; }
    /** One more expression that is worked out. */ void count() { Tool t = tool; if (++t.work > t.most) stop(t); }
    private static void stop(Tool t) { stla.spec.Few.stop(t); }
    /** What `other` had, for whoever goes on with it. */ Value take() { Value v = other; other = null; return v; }
  }
  /**
   * The frames of a thread. One that is done is used again by the next call. Nobody holds on to it: TLC only gets values and chains of names (`Frame.context`), an argument for later stands in a frame further up, and that is done before. If something fails, `call` takes the frames back.
   */
  static final class Stack {
    /** The deepest call since `Kept` has looked. */ int most; private Memory[] memories = new Memory[16];
    /** What this thread has kept for a definition. As soon as another constant has its value, all definitions are made anew, and have no answers yet; the numbers start again then. */
    Memory memory(Def d) { int i = d.number; if (i >= memories.length) memories = Arrays.copyOf(memories, Math.max(i + 1, 2 * memories.length)); Memory m = memories[i]; if (m != null && m.of == d) return m; if (m != null) parts -= m.all(); return memories[i] = new Memory(d); }
    /** So many parts all of these answers have together, with what they are found by. A part takes 11 to 41 bytes, so that is at most 4% of the heap, for the workers and the thread that begins together. If it is too much, all are gone, but not the counts of who has asked again. */ private int parts; private final int room = (int) (Math.min(1 << 20, Runtime.getRuntime().maxMemory() >> 10) / (Math.max(1, tlc2.TLCGlobals.getNumWorkers()) + 1));
    boolean fits(int n) { if (parts + n > room) { parts = 0; for (Memory m : memories) if (m != null) m.empty(); return false; } parts += n; return true; }
    void gone(int n) { parts -= n; }
    void forget(Memory m) { parts -= m.all(); m.empty(); }
    private Frame[] all = new Frame[64]; int top, high; final boolean several = tlc2.TLCGlobals.getNumWorkers() != 1;
    Frame next(int n, Env e, Context d, int deep, int control) {
      if (deep > DEEP) throw new StackOverflowError(); if (deep > most) most = deep; if (e.counts) e.count(); int k = top; if (k == all.length) all = Arrays.copyOf(all, 2 * k); Frame f = all[k]; if (f == null || f.val.length < n) all[k] = f = new Frame(Math.max(n, 6)); if (n > f.used) f.used = n; top = ++k; if (k > high) high = k; f.env = e; f.base = d; f.deep = deep; f.control = control; return f;
    }
    /** How much of Java's stack the calls take that are not done yet. */
    int deep() { return top == 0 ? 0 : all[top - 1].deep; }
    /** The frames from `n` on are done. When all are, they let go of their values: else a large one could stay in memory for a long time. */
    void back(int n) { top = n; if (n > 0) return; for (int i = 0; i < high; i++) all[i].clear(); high = 0; if (all.length > 1024) all = Arrays.copyOf(all, 1024); }
  }
  private static final ThreadLocal<Stack> STACK = ThreadLocal.withInitial(Stack::new);
  private static Stack stackOf() { Thread t = Thread.currentThread(); if (!(t instanceof IdThread)) return STACK.get(); IdThread i = (IdThread) t; if (i.quick == null) i.quick = new Stack(); return (Stack) i.quick; }

  /**
   * What one call has: the arguments, the names of its LETs, and those of its quantifiers. Most names have their value when somebody asks, so that is one look into `val`. Where nothing stands, `lat` has what works it out, or the name of a LET has not been asked for yet.
   */
  static final class Frame {
    final Value[] val; /** Null for a name that was given its value, and for one of a LET that nobody else has asked for. */ final Later[] lat; private final Later[] own; /** How many places calls have used since the frame was empty; and which of `own`, one bit for each, the last bit for all from 63 on. A frame has as many places as the largest definition that ever had it, and most need a few. */ private int used; private long mine; Env env; /** What TLC has where there are no names of this definition. */ Context base; private int deep; /** How the definition was called. */ private int control;
    Frame(int n) { val = new Value[n]; lat = new Later[n]; own = new Later[n]; }
    void clear() {
      Arrays.fill(val, 0, used, null); Arrays.fill(lat, 0, used, null); used = 0; env = null; base = null;
      for (long m = mine; m != 0; m &= m - 1) { int i = Long.numberOfTrailingZeros(m); if (i < 63) own[i].clear(); else for (; i < own.length; i++) if (own[i] != null) own[i].clear(); } mine = 0;
    }
    void set(int i, Value v) { val[i] = v; lat[i] = null; }
    void wait(int i, Later l) { val[i] = null; lat[i] = l; }
    /** Something for later, for the name at `i`. What this place had before is done. */
    Later later(int i, Node n, Frame f) { Later l = own[i]; if (l == null) own[i] = l = new Later(); mine |= 1L << Math.min(i, 63); l.node = n; l.frame = f; l.value = null; l.lazy = null; l.given = false; val[i] = null; lat[i] = l; return l; }
    /**
     * A value that is there already, for the argument `n` of a call in `f`. A definition that isn't `still` can have ENABLED in it, where TLC looks at the expression that stands at the call, and names its place if it isn't a condition. So the chain for TLC needs that one, and not only the value.
     */
    void known(int i, Node n, Frame f, Value v, boolean still) { if (still) { set(i, v); return; } Later l = later(i, n, f); l.value = v; l.how = f.control; l.given = true; val[i] = v; }
    /** What TLC has for an argument. */
    void take(int i, Object v) { if (v instanceof LazyValue) later(i, null, this).lazy = (LazyValue) v; else set(i, (Value) v); }
    /** TLC's chain with these names. From now on, TLC's own object has the value of each one that is not there yet, or that can be another one in the next state. */
    Context context(Scope s) {
      if (s == null || s.there) return base; if (s.name == null) return SHUT; Context c = context(s.next); if (s.op != null) return c.let(s.name, s.value); int i = s.at; Value v = val[i]; Later l = lat[i]; boolean outer = s.name instanceof OpDeclNode;
      if (l == null) { if (s.def == null) return outer ? c.cons(s.name, v) : c.let(s.name, v); l = later(i, s.def, this); l.value = v; l.how = control; }
      if (!l.given) val[i] = null; return outer ? c.cons(s.name, l.lazy()) : c.let(s.name, l.lazy());
    }
  }
  /** An argument, or the name of a LET, that is worked out when somebody asks for it. */
  static final class Later {
    private Node node; private Frame frame; private Value value; private int how; private LazyValue lazy; /** The value was there at the call, and is the same in each state: see `Frame.known`. */ private boolean given;
    @Apart Value value(int control) {
      if (value != null) return value; Env e = frame.env; if (lazy != null) return lazy.getValue(e.tool, e.s0, e.s1, control); Value v = Node.get(node, frame, control); keep(v, control); return v;
    }
    void clear() { node = null; frame = null; value = null; lazy = null; }
    void keep(Value v, int control) { if (lazy == null) { value = v; how = control; } else { Env e = frame.env; lazy.keep(v, e.tool, e.s0, e.s1, control); } }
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
    void later(Frame g, int i, Frame f, boolean still, boolean shared) { if (near) { Value v = now(f, still, shared); if (v != null) { g.known(i, this, f, v, still); return; } } g.later(i, this, f); }
    /**
     * Its value if all that it needs is there already and nothing can go wrong, else null. Then nobody can notice when it is worked out, nor whether anybody asks for it, and there is no need to put it off. A value that was worked out in this state is only good for somebody who asks in the same one: `still`.
     * And a name keeps its value only as long as nobody asks for it in another state. If the definition that the call stands in does that, TLC could work the name out once more before it needs this here, and that can print: so then a name counts as one that has no value yet, `shared`.
     */
    Value now(Frame f, boolean still, boolean shared) { return null; }
    /** The i-th argument as it stands in the specification, for errors and for what is kept as it was written. The node for it can be one of the body of a definition that stands here, see `Maker.within`, and that has its own expression. */
    final SemanticNode arg(int i) { return ((OpApplNode) expr).getArgs()[i]; }
    /** Whether that is worth a look: a name or a constant, or a field, an element or a number that is made of such. */ boolean near;
    /** The place of a name; -2 for a constant, whose value is `fixed`; -1 for everything else. */ int slot = -1; Value fixed;
    /** Its value. Names and constants are nearly half of all nodes that are worked out, so this is short enough to stand in whoever asks. */
    @Here static Value get(Node n, Frame f, int control) { return get(n, n.slot, f, control); }
    /** The same for whoever has kept `n.slot`: for a name whose value is there, nobody has to look at the node at all. Each one lies in another place of the memory. */
    @Here static Value get(Node n, int i, Frame f, int control) { if (i >= 0) { Value v = f.val[i]; if (v != null) return v; } else if (i == -2) return n.fixed; return n.of(f, control); }
    /** For a condition, a formula in a list, and so on: 1 if it is true, 0 if it is false. If it is no boolean, the answer is 2, and `Env.other` has it: whoever asks says so, in words of its own. */
    int test(Frame f, int control) { Value v = of(f, control); if (v instanceof BoolValue) return ((BoolValue) v).val ? 1 : 0; f.env.other = v; return 2; }
    /**
     * What `num` answers if the value is no number. Then `Env.other` has it, and nothing is worked out twice.
     */
    static final long NONE = Long.MIN_VALUE;
    /** Its value as a number, without an object for it. So what stands between two operators of arithmetic needs none. */
    long num(Frame f, int control) { return num(f, of(f, control)); }
    @Here static long num(Frame f, Value v) { if (v instanceof IntValue) return ((IntValue) v).val; f.env.other = v; return NONE; }
    @Here static long num(Node n, Frame f, int control) { return num(n, n.slot, f, control); }
    @Here static long num(Node n, int i, Frame f, int control) { if (i == -1) return n.num(f, control); Value v = i >= 0 ? f.val[i] : n.fixed; if (v == null) v = n.of(f, control); return num(f, v); }
    /** Whether it is always a number, or an error. */ boolean number;
    /** Whether it is one that stands there. */ final boolean numeral() { return fixed instanceof IntValue; }
    final Value tlc(Frame f, int control) { Env e = f.env; return e.tool.eval(expr, f.context(scope), e.s0, e.s1, control, e.cm); }
  }
  /** For the arguments of a call: where a name that both can share stands in the caller; -2 for a constant; -1 for everything else, and for all of them if the definition isn't `still`, see `Frame.known`. */
  private static int[] places(Node[] l, boolean shared, boolean still) { int[] r = new int[l.length]; for (int i = 0; i < r.length; i++) r[i] = l[i].slot >= 0 && !shared || !still ? -1 : l[i].slot; return r; }

  /**
   * The value of an argument that is only a name, a number or a string, if it has one already; else what TLC makes for later. TLC puts that off as well, but then it only finds the same object, so nobody can notice it. That holds for a definition that asks for nothing in another state (`still`): else a variable could
   * have another value by then, and for ENABLED TLC looks at the expression itself, and says so when it isn't a condition.
   */
  private static Object argument(ExprOrOpArgNode e, Def d, Tool t, Context c, TLCState s0, CostModel cm) {
    if (d.still) {
      if (e instanceof OpApplNode && ((OpApplNode) e).getArgs().length == 0) {
        SymbolNode n = ((OpApplNode) e).getOperator(); if (BuiltInOPs.getOpCode(n.getName()) == 0) { Object v = t.lookup(n, c, false); if (v == n && n.getKind() == ASTConstants.VariableDeclKind) v = s0.lookup(n.getName()); if (v instanceof Value && !(v instanceof LazyValue) && !(v instanceof OpValue)) return v; }
      } else if (e instanceof NumeralNode || e instanceof StringNode) { Object v = e.getToolObject(t.toolId); if (v != null) return v; }
    }
    return t.getVal(e, c, true, cm, t.toolId);
  }

  /** TLC calls the body of `d`. */
  static Value call(Def d, Tool t, ExprOrOpArgNode[] args, Context c, TLCState s0, TLCState s1, int control, CostModel cm) {
    Node b = d.body(t); Stack k = stackOf(); int top = k.top; Frame f = k.next(d.size, new Env(t, s0, s1, cm, k), c.shut(), k.deep(), control);
    try { for (int i = 0; i < args.length; i++) f.take(i, argument(args[i], d, t, c, s0, cm)); return Node.get(b, f, control); } finally { k.back(top); }
  }

  /**
   * The same inside of an instance: TLC's chain has something for constants and variables that the module of `d` declares, and TLC looks for them there first. Those that `d` can ask for go along like arguments. Null if TLC has to do it: if one of them is an operator, if a definition stands
   * in the chain with a value, if something in `d` asks for a value in another state, or if TLC works one of them out again for each use: a frame would keep it. That's what it does in an action and in the initial predicate, unless it is a variable or a constant, for which nothing is worked out.
   * And in ENABLED, also where TLC only says "primed": for UNCHANGED in there, it works the expression out in the next state, and doesn't look behind a branch of the chain.
   */
  static Value inside(Def d, Tool t, ExprOrOpArgNode[] args, Context c, TLCState s0, TLCState s1, int control, CostModel cm) {
    if (!d.still || c.isMixed() || EvalControl.isEnabled(control) || EvalControl.isPrimed(control)) return null; SymbolNode[] l = d.needs(t); if (l == null) return null; Object[] v = new Object[l.length]; int n = 0;
    for (SymbolNode x : l) { Object y = c.lookup(x); if (y == null) continue; if (x.getArity() > 0 || !(y instanceof Value) || y instanceof OpValue) return null; if (y instanceof LazyValue && ((LazyValue) y).again() && (y = known(t, (LazyValue) y, s0)) == null) return null; v[n++] = y; }
    if (n < l.length) { SymbolNode[] m = new SymbolNode[n]; int i = 0; for (SymbolNode x : l) if (c.lookup(x) != null) m[i++] = x; l = m; }
    d = d.with(l); Node b = d.body(t); Stack k = stackOf(); int top = k.top; Frame f = k.next(d.size, new Env(t, s0, s1, cm, k), c.shut(), k.deep(), control);
    try { for (int i = 0; i < args.length; i++) f.take(i, argument(args[i], d, t, c, s0, cm)); for (int i = 0; i < n; i++) f.take(args.length + i, v[i]); return Node.get(b, f, control); } finally { k.back(top); }
  }

  /** The value of a name that TLC works out again for each use, if that is only a look at a variable of the state or at a constant, else null. */
  private static Value known(Tool t, LazyValue v, TLCState s0) {
    SemanticNode e = v.expr; Context c = v.con; for (int i = 0; i < 10 && e instanceof OpApplNode && ((OpApplNode) e).getArgs().length == 0 && BuiltInOPs.getOpCode(((OpApplNode) e).getOperator().getName()) == 0; i++) {
      SymbolNode n = ((OpApplNode) e).getOperator(); Object y = c.lookup(n); if (y instanceof LazyValue && ((LazyValue) y).again()) { e = ((LazyValue) y).expr; c = ((LazyValue) y).con; continue; } if (y != null) return null;
      if (n.getKind() == ASTConstants.VariableDeclKind) return t.lookup(n, Context.Empty, false) == n ? (Value) s0.lookup(n.getName()) : null; Value k = t.steady(n); if (k != null) return k; y = t.lookup(n, Context.Empty, false); return y instanceof Value && !(y instanceof OpValue) && !(y instanceof LazyValue) ? (Value) y : null;
    }
    Object y = e instanceof NumeralNode || e instanceof StringNode ? e.getToolObject(t.toolId) : null; return y instanceof Value ? (Value) y : null;
  }

  /**
   * An expression that TLC works out with no name around it: a constant definition, or an assumption. That happens once for each of them, and what it uses is worked out here in any case. Null if there is nothing to work out in it, then TLC does it.
   */
  static Def whole(SemanticNode e, Tool t) { return applies(e) ? new Def(e, Stirs.still(t, e), t.toolId, 0) : null; }
  private static boolean applies(SemanticNode e) {
    if (e == null) return false; if (e instanceof OpApplNode) return true;
    SemanticNode[] l = e.getChildren(); if (l != null) for (SemanticNode x : l) if (applies(x)) return true; return false;
  }
  /** Whether a quantifier, a filter, a function or something else in it goes through a set. For any other operator SANY has an empty list of these sets. */
  private static boolean loop(SemanticNode e) {
    if (e == null) return false; if (e instanceof OpApplNode && ((OpApplNode) e).getBdedQuantBounds() != null && ((OpApplNode) e).getBdedQuantBounds().length > 0) return true;
    SemanticNode[] l = e.getChildren(); if (l != null) for (SemanticNode x : l) if (loop(x)) return true; return false;
  }

  /**
   * The condition of a filter that TLC keeps as it was written, `{f \in [S -> T] : p}`. TLC works p out for each member, with the chain of names from where the filter was made, and in the states of that time. Here the names that p can find in that chain have places in a frame, as for a definition. What is put off in the chain stays TLC's own
   * object (`Later.lazy`), so it is worked out when TLC does it, and forgotten when TLC forgets it. Whoever goes through the set has a frame of its own: others work between two members.
   */
  static final class Picks {
    final int tool, made; /** Whether there is a loop in p. */ final boolean loop; private final SemanticNode text; private final FormalParamNode[] vars; private final boolean still; /** What p can ask for in the chain; and the constants and variables that an instance can have put something in place of, null if that isn't known. */ private final SymbolNode[] names, needs; private final List<OpDefNode> locals = new ArrayList<>(); private volatile Form[] forms = {};
    /** For the names that were found in a chain. */ private static final class Form { final SymbolNode[] names; final Node body; final int size; Form(SymbolNode[] n, Node b, int s) { names = n; body = b; size = s; } }
    Picks(SemanticNode e, FormalParamNode[] v, Tool t, int m) { loop = loop(e); text = e; vars = v; tool = t.toolId; made = m; still = Stirs.still(t, e); needs = t.needs().of(e); Set<SymbolNode> own = Collections.newSetFromMap(new IdentityHashMap<>()), all = new LinkedHashSet<>(); own.addAll(Arrays.asList(v)); look(e, own, all); all.removeAll(own); names = all.toArray(NO_NAMES); }
    private void name(SymbolNode n, Set<SymbolNode> own, Set<SymbolNode> all) {
      if (n instanceof FormalParamNode) { if (n.getArity() == 0) all.add(n); return; } if (!(n instanceof OpDefNode) || BuiltInOPs.getOpCode(n.getName()) != 0) return;
      OpDefNode d = (OpDefNode) n; if (d.getArity() == 0) all.add(d); else if (d.closed == 0 && d.getBody() != null && own.add(d)) { own.addAll(Arrays.asList(d.getParams())); locals.add(d); look(d.getBody(), own, all); } // an operator of a LET, or a LAMBDA
    }
    /** What isn't known here is only slow: a name that has no place in the frame is one that TLC looks for in its chain. */
    private void look(SemanticNode e, Set<SymbolNode> own, Set<SymbolNode> all) {
      if (e == null) return;
      switch (e.getKind()) {
        case ASTConstants.OpApplKind: { OpApplNode a = (OpApplNode) e; name(a.getOperator(), own, all); if (a.getBdedQuantSymbolLists() != null) for (FormalParamNode[] l : a.getBdedQuantSymbolLists()) own.addAll(Arrays.asList(l)); if (a.getBdedQuantBounds() != null) for (ExprNode b : a.getBdedQuantBounds()) look(b, own, all); for (ExprOrOpArgNode y : a.getArgs()) look(y, own, all); return; }
        case ASTConstants.OpArgKind: name(((OpArgNode) e).getOp(), own, all); return;
        case ASTConstants.AtNodeKind: all.add(EXCEPT_AT); return;
        case ASTConstants.LabelKind: look(((LabelNode) e).getBody(), own, all); return;
        case ASTConstants.LetInKind: for (OpDefNode d : ((LetInNode) e).getLets()) { own.add(d); own.addAll(Arrays.asList(d.getParams())); look(d.getBody(), own, all); } look(((LetInNode) e).getBody(), own, all); return;
        case ASTConstants.SubstInKind: for (Subst y : ((SubstInNode) e).getSubsts()) look(y.getExpr(), own, all); look(((SubstInNode) e).getBody(), own, all); return;
        case ASTConstants.APSubstInKind: for (Subst y : ((APSubstInNode) e).getSubsts()) look(y.getExpr(), own, all); look(((APSubstInNode) e).getBody(), own, all); return;
        default:
      }
    }
    private Form form(Tool t, SymbolNode[] l, int n) {
      all: for (Form f : forms) { if (f.names.length != n) continue; for (int i = 0; i < n; i++) if (f.names[i] != l[i]) continue all; return f; } return make(t, Arrays.copyOf(l, n));
    }
    private synchronized Form make(Tool t, SymbolNode[] l) {
      for (Form f : forms) if (Arrays.equals(f.names, l)) return f; Maker m = new Maker(t, still); m.locals.addAll(locals); Scope s = null; for (SymbolNode n : l) s = m.there(s, n); for (FormalParamNode v : vars) s = m.add(s, v);
      Node b = m.node(text, s); Form f = new Form(l, b, m.size); Form[] all = Arrays.copyOf(forms, forms.length + 1); all[forms.length] = f; forms = all; return f;
    }
    /**
     * Null if TLC has to do it: in ENABLED, for an operator in the chain, if a definition stands there with a value, for something that TLC works out again for each use (see `inside`), and in an instance if p asks for a value in another state.
     */
    SetPredValue.Quick of(Tool t, SetPredValue v) {
      Context c = v.con; if (c.isMixed() || c.isOpen() && (!still || needs == null)) return null; int m = names.length + (c.isOpen() ? needs.length : 0); SymbolNode[] l = new SymbolNode[m]; Object[] o = new Object[m]; int n = 0;
      for (int i = 0; i < m; i++) {
        SymbolNode x = i < names.length ? names[i] : needs[i - names.length]; Object y = c.lookup(x); if (y == null) continue; if (x.getArity() > 0 || !(y instanceof Value) || y instanceof OpValue) return null;
        if (y instanceof LazyValue && ((LazyValue) y).again() && (y = known(t, (LazyValue) y, v.state)) == null) return null; l[n] = x; o[n++] = y;
      }
      Form g = form(t, l, n); Frame f = new Frame(g.size); f.used = g.size; f.env = new Env(t, v.state, v.pstate, v.cm(), stackOf()); f.base = c; f.control = v.control; for (int i = 0; i < n; i++) f.take(i, o[i]); return new Pick(f, g.body, n);
    }
  }
  /** Whoever goes through such a set. */
  private static final class Pick extends SetPredValue.Quick {
    private final Frame f; private final Node body; private final int at; Pick(Frame f, Node b, int i) { this.f = f; body = b; at = i; }
    @Override public int test(Value v) { f.set(at, v); return test(); }
    @Override public int test(Value[] l) { for (int i = 0; i < l.length; i++) f.set(at + i, l[i]); return test(); }
    @Override public int asked(Value v) { return test(v); }
    @Override public int asked(Value[] l) { return test(l); }
    private int test() { Env e = f.env; if (e.counts) e.count(); Stack k = e.stack; int top = k.top; f.deep = k.deep(); try { return body.test(f, f.control); } finally { k.back(top); } }
  }

  /** What a definition sees instead of the names of whoever uses it. */
  private static final Context SHUT = Context.Empty.let(EXCEPT_AT, IntValue.ValOne).shut();
  private static BoolValue bool(boolean b) { return b ? BoolValue.ValTrue : BoolValue.ValFalse; }

  static final class Other extends Node { Other(SemanticNode e, Scope s) { super(e, s); } Value of(Frame f, int control) { return tlc(f, control); } }
  /** An expression with a label: errors name the place with it. */
  static final class Same extends Node { final Node a; Same(SemanticNode e, Scope s, Node x) { super(e, s); a = x; } @Apart Value of(Frame f, int control) { return get(a, f, control); } @Apart int test(Frame f, int control) { return a.test(f, control); } }
  static final class Const extends Node { final Value v; Const(SemanticNode e, Scope s, Value v) { super(e, s); this.v = v; fixed = v; slot = -2; near = true; number = v instanceof IntValue; } Value now(Frame f, boolean still, boolean shared) { return v; } Value of(Frame f, int control) { return v; } void later(Frame g, int i, Frame f, boolean still, boolean shared) { g.known(i, this, f, v, still); } }
  /** Whether nobody can ever change something in it, so that all can have the same one. */
  private static boolean firm(Value v) {
    if (v instanceof IntValue || v instanceof BoolValue || v instanceof StringValue || v instanceof ModelValue) return true; if (!(v instanceof TupleValue)) return false; for (Value x : ((TupleValue) v).elems) if (!firm(x)) return false; return true;
  }
  static final class Name extends Node {
    final int at; /** For the name of a LET: what it stands for. */ final Node def; Name(SemanticNode e, Scope s, int i, Node d) { super(e, s); at = i; slot = i; near = true; def = d; }
    @Apart Value of(Frame f, int control) {
      Value v = f.val[at]; if (v != null) return v; Later l = f.lat[at];
      if (l == null) {
        if (control != f.control) l = f.later(at, def, f); // the value may only be good for whoever asks like this
        else { v = get(def, f, control); l = f.lat[at]; if (l == null) { f.val[at] = v; return v; } l.keep(v, control); if (l.lazy == null) f.val[at] = v; return v; }
      }
      v = l.value(control); if (l.lazy == null) f.val[at] = v; return v;
    }
    Value now(Frame f, boolean still, boolean shared) {
      Value v = f.val[at]; Later l = f.lat[at]; if (!shared) return l == null && def == null || l != null && l.given ? v : null; if (v != null) return v; if (l != null) return l.value;
      if (def.near) { v = def.now(f, true, true); if (v != null) f.val[at] = v; } return v;
    }
    /** Each name keeps a value of its own, as in TLC: ENABLED can ask one of them in another state, and then that one forgets what it had. If nobody does that, all of them have the same one. */
    void later(Frame g, int i, Frame f, boolean still, boolean shared) { Value v = now(f, still, shared); if (v != null) g.known(i, this, f, v, still); else if (!shared) g.later(i, this, f); else { Later l = f.lat[at]; g.wait(i, l != null ? l : f.later(at, def, f)); } }
  }
  static final class Var extends Node {
    final UniqueString name; Var(SemanticNode e, Scope s, UniqueString n) { super(e, s); name = n; near = true; }
    Value now(Frame f, boolean still, boolean shared) { return still ? (Value) f.env.s0.lookup(name) : null; }
    @Apart Value of(Frame f, int control) { Object v = f.env.s0.lookup(name); return v != null ? (Value) v : tlc(f, control); }
    /** As an argument it is one for later, as in TLC, if whoever gets it can ask for it in the next state. */
    void later(Frame g, int i, Frame f, boolean still, boolean shared) { Object v = still ? f.env.s0.lookup(name) : null; if (v != null) g.set(i, (Value) v); else g.later(i, this, f); }
  }
  private static final int[] NONE_FIRST = new int[0];
  /**
   * What a body asks for before anything else that somebody could notice. TLC puts each argument off until somebody asks for it. If the first thing that a definition does is to ask for x, then x can be worked out at the call: nothing has happened in between, so nobody can tell. The same for y, if it comes directly behind
   * x, and so on: they are worked out in the order in which the body asks for them. As soon as something comes that can fail, print, or be left out, everything behind it stays put off.
   */
  private static final class Asks {
    private final int[] at; private final List<Integer> first = new ArrayList<>(); /** Names that have been asked for: they have their value then. */ private final Set<Integer> had = new HashSet<>(); /** What the arguments of bodies that stand in this one are. */ private final Map<Integer, Node> given = new HashMap<>(); private boolean open = true;
    private Asks(int[] at) { this.at = at; }
    /** `at`: the places of the arguments. For each one that comes first: its number, times two, and one more if it is asked for as a function that only gets applied (`EvalControl.KeepLazy`). */
    static int[] of(Node body, int[] at) { if (at.length == 0) return NONE_FIRST; Asks a = new Asks(at); a.go(body, false); int[] r = new int[a.first.size()]; for (int i = 0; i < r.length; i++) r[i] = a.first.get(i); return r.length == 0 ? NONE_FIRST : r; }
    static int[] others(int[] first, int n) { int[] r = new int[n - first.length]; int k = 0; for (int i = 0; i < n; i++) { boolean b = false; for (int x : first) b |= x >> 1 == i; if (!b) r[k++] = i; } return r; }
    private void all(Node[] l, boolean keep) { for (Node n : l) go(n, keep); }
    private void name(int i, Node def, boolean keep) {
      if (!open || !had.add(i)) return; for (int k = 0; k < at.length; k++) if (at[k] == i) { first.add(2 * k + (keep ? 1 : 0)); return; }
      if (def == null) def = given.get(i); if (def == null) open = false; else go(def, keep);
    }
    /** What is worked out in any case if somebody asks for this, in its order. */
    private void go(Node n, boolean keep) {
      if (!open || n instanceof Const) return; if (n instanceof Name) { name(((Name) n).at, ((Name) n).def, keep); return; }
      if (n instanceof Kept) { go(((Kept) n).in, keep); return; } if (n instanceof Same) { go(((Same) n).a, keep); return; } if (n instanceof Let) { go(((Let) n).body, keep); return; } if (n instanceof Instance) { go(((Instance) n).in, keep); return; } if (n instanceof Rcd) { all(((Rcd) n).l, keep); return; } if (n instanceof Tup) { all(((Tup) n).l, keep); return; } if (n instanceof Product && ((Product) n).op != OPCODE_sor) { all(((Product) n).l, keep); return; } if (n instanceof Enum) { all(((Enum) n).l, keep); return; }
      if (n instanceof Within) { Within w = (Within) n; for (int i = 0; i < w.at.length; i++) given.put(w.at[i], w.args[i]); for (int x : w.first) name(w.at[x >> 1], w.args[x >> 1], keep || (x & 1) != 0); go(w.body, keep); return; }
      // From here on, something can fail as soon as the parts have their values, or decides what comes next.
      if (n instanceof Field) go(((Field) n).r, keep); else if (n instanceof If) go(((If) n).a, keep); else if (n instanceof Two) go(((Two) n).a, keep); else if (n instanceof All) { if (((All) n).l.length > 0) go(((All) n).l[0], keep); } else if (n instanceof Not) go(((Not) n).a, keep); else if (n instanceof Domain) go(((Domain) n).a, keep); else if (n instanceof Product) all(((Product) n).l, keep); else if (n instanceof Part) { go(((Part) n).a, keep); go(((Part) n).b, keep); }
      else if (n instanceof Case) { if (((Case) n).when[0] != null) go(((Case) n).when[0], keep); } else if (n instanceof Compare) { go(((Compare) n).a, keep); go(((Compare) n).b, keep); } else if (n instanceof Java) all(((Java) n).args, keep); else if (n instanceof Apply) go(((Apply) n).g, true); // and not the argument: before that, TLC looks whether it is a function
      else if (n instanceof Except) go(((Except) n).r, keep); else if (n instanceof Each) go(((Each) n).set, keep); else if (n instanceof Several) go(((Several) n).sets[0], keep); else if (n instanceof Tuples) go(((Tuples) n).set, keep); else if (n instanceof Choose) go(((Choose) n).set, keep); else if (n instanceof Fcn) go(((Fcn) n).set, keep); else if (n instanceof Asking) go(((Asking) n).a, keep); else if (n instanceof Sets) { go(((Sets) n).a, keep); if (((Sets) n).b != null) go(((Sets) n).b, keep); }
      else if (n instanceof Call) { Call c = (Call) n; int[] l = c.shared ? c.d.known() : null; if (l != null) for (int x : l) go(c.args[x >> 1], keep || (x & 1) != 0); }
      open = false;
    }
  }
  static final class Call extends Node {
    final Def d; final Node[] args; final int around; final boolean shared; private final int[] from; Call(SemanticNode e, Scope s, Def d, Node[] a, int i, boolean b) { super(e, s); this.d = d; args = a; around = i; shared = b && d.still; from = places(a, shared, d.still); }
    /** The frame for it, with all arguments. */
    @Here private Frame enter(Frame f, Stack k, int control) {
      Frame g = k.next(d.size, f.env, scope == null ? f.base : SHUT, f.deep + around, control); Node[] l = args; int[] p = from; Value[] val = g.val; Later[] lat = g.lat;
      if (!shared) { for (int i = 0; i < l.length; i++) { int s = p[i]; Value v = s >= 0 ? f.val[s] : s == -2 ? l[i].fixed : null; if (v != null) { val[i] = v; lat[i] = null; } else l[i].later(g, i, f, d.still, false); } return g; }
      for (int x : d.first) { int i = x >> 1; val[i] = get(l[i], p[i], f, (x & 1) != 0 ? EvalControl.setKeepLazy(control) : control); lat[i] = null; }
      for (int i : d.rest) { int s = p[i]; Value v = s >= 0 ? f.val[s] : s == -2 ? l[i].fixed : null; if (v != null) { val[i] = v; lat[i] = null; } else l[i].later(g, i, f, true, true); } return g;
    }
    @Apart Value of(Frame f, int control) { Env e = f.env; Node b = d.body(e.tool); Stack k = e.stack; Frame g = enter(f, k, control); Value v = get(b, g, control); k.top--; return v; }
    @Apart long num(Frame f, int control) { Env e = f.env; Node b = d.body(e.tool); Stack k = e.stack; Frame g = enter(f, k, control); long v = num(b, g, control); k.top--; return v; }
    @Apart int test(Frame f, int control) { Env e = f.env; Node b = d.body(e.tool); Stack k = e.stack; Frame g = enter(f, k, control); int v = b.test(g, control); k.top--; return v; }
  }
  /**
   * The call of a small definition, whose body stands here and has its names in the frame of whoever calls it. An argument that is a name of the caller, too, has no place of its own if both can have the same one.
   */
  static final class Within extends Node {
    final Node[] args; final int[] at; final Node body; private final int inner; final boolean still, shared; private final int[] from; Within(SemanticNode e, Scope s, boolean d, Node[] a, int[] i, Node b, boolean c) { super(e, s); inner = b.slot; still = d; args = a; at = i; body = b; shared = c; number = b.number; from = places(a, c, d); first = c ? Asks.of(b, i) : NONE_FIRST; rest = Asks.others(first, a.length); }
    /** See `Asks`. */ final int[] first, rest;
    @Here private void enter(Frame f, int control) {
      Env e = f.env; if (e.counts) e.count(); Node[] l = args; int[] p = from, at = this.at; Value[] val = f.val; Later[] lat = f.lat;
      for (int x : first) { int i = x >> 1; Value v = get(l[i], p[i], f, (x & 1) != 0 ? EvalControl.setKeepLazy(control) : control); int t = at[i]; val[t] = v; lat[t] = null; }
      for (int i : rest) { int s = p[i]; Value v = s >= 0 ? val[s] : s == -2 ? l[i].fixed : null; if (v != null) { int t = at[i]; val[t] = v; lat[t] = null; } else l[i].later(f, at[i], f, still, shared); }
    }
    @Apart Value of(Frame f, int control) { enter(f, control); return get(body, inner, f, control); }
    @Apart long num(Frame f, int control) { enter(f, control); return num(body, inner, f, control); }
    @Apart int test(Frame f, int control) { enter(f, control); return body.test(f, control); }
  }
  /** The body of an instance with WITH, where what stands in place of a constant or a variable is like an argument. Inside of ENABLED TLC's evaluator does all of it: a variable of the instance is one of its own there. */
  static final class Instance extends Node {
    final Node in; private final int inner; Instance(SemanticNode e, Scope s, Node n) { super(e, s); in = n; inner = n.slot; number = n.number; }
    @Apart Value of(Frame f, int control) { return EvalControl.isEnabled(control) ? tlc(f, control) : get(in, inner, f, control); }
    @Apart long num(Frame f, int control) { return EvalControl.isEnabled(control) ? super.num(f, control) : num(in, inner, f, control); }
    @Apart int test(Frame f, int control) { return EvalControl.isEnabled(control) ? super.test(f, control) : in.test(f, control); }
  }
  static final class Let extends Node {
    final int[] at; final Node body; private final int inner; Let(SemanticNode e, Scope s, int[] i, Node b) { super(e, s); at = i; body = b; inner = b.slot; }
    /** Nobody has asked for these names. */
    @Here private void enter(Frame f) { Value[] val = f.val; Later[] lat = f.lat; for (int i : at) { val[i] = null; lat[i] = null; } }
    @Apart Value of(Frame f, int control) { enter(f); return get(body, inner, f, control); }
    @Apart long num(Frame f, int control) { enter(f); return num(body, inner, f, control); }
    @Apart int test(Frame f, int control) { enter(f); return body.test(f, control); }
  }
 /**
   * The answers of one definition, for one thread: by the values of all that it can ask for. An old answer makes room for a new one with the same place.
   */
  static final class Memory {
    final Def of; Memory(Def d) { of = d; }
    static final int TRIAL = 512; private static final int FIRST = 256, LAST = 1 << 14, PARTS = 64, ANSWER = 1024;
    /** A value as it stands there: what it is made of, one after the other, each with its kind. So two that TLC would call equal and that were written in another way are different here. */
    private final int[] key = new int[4 * PARTS]; private int n, parts;
    private int size = FIRST, crowd; private int[][] keys; private Value[] answers; private int[] depths, sizes; int asked, found;
    /** So many calls come before the answers are kept once more, and how often it wasn't worth it: hardly anybody had asked again. */ int pause, tries;
    private boolean number(int x) { key[n++] = x; return true; }
    /** False if the value is too large, or if somebody could still change something in it. `fresh`: nobody else has this set, so it may be one that isn't sorted, and then its order counts, too. */
    boolean add(Value v, boolean fresh) {
      if (++parts > PARTS) return false;
      if (v instanceof IntValue) { number(1); return number(((IntValue) v).val); } if (v instanceof BoolValue) return number(((BoolValue) v).val ? 2 : 3);
      if (v instanceof StringValue) { number(4); return number(((StringValue) v).val.getTok()); } if (v instanceof ModelValue) { number(5); return number(((ModelValue) v).val.getTok()); }
      if (v instanceof IntervalValue) { number(6); number(((IntervalValue) v).low); return number(((IntervalValue) v).high); }
      if (v instanceof SetEnumValue) { SetEnumValue e = (SetEnumValue) v; boolean b = e.isNormalized(); ValueVec l = e.elems; int k = l.size(); if (!b && !fresh || k > PARTS) return false; number(b ? 7 : 8); number(k); for (int i = 0; i < k; i++) if (!add(l.elementAt(i), false)) return false; return true; }
      if (v instanceof TupleValue) { number(9); return all(((TupleValue) v).elems); }
      if (v instanceof RecordValue) { RecordValue r = (RecordValue) v; if (!r.isNormalized()) return false; number(10); if (!all(r.values)) return false; for (UniqueString u : r.names) { if (++parts > PARTS) return false; number(u.getTok()); } return true; }
      if (v instanceof FcnRcdValue) { FcnRcdValue f = (FcnRcdValue) v; if (!f.isNormalized()) return false; if (f.domain != null) { number(11); return all(f.domain) && all(f.values); } number(12); number(f.intv.low); number(f.intv.high); return all(f.values); }
      return false;
    }
    private boolean all(Value[] l) { if (l.length > PARTS) return false; number(l.length); for (Value w : l) if (!add(w, false)) return false; return true; }
    void begin() { n = parts = 0; }
    /** Whether it is a value that can be in a question. */
    boolean plain(Value v) { begin(); return add(v, false); }
    /** The place for what has been added. */
    int place() { return hash(key, n) & size - 1; }
    private static int hash(int[] k, int n) { int h = n; for (int i = 0; i < n; i++) h = (h ^ h >>> 15) * 0x9E3779B1 + k[i]; h ^= h >>> 15; h *= 0x85EBCA6B; return h ^ h >>> 13; }
    /** Whether there is an answer at this place, for just that. */
    boolean here(int p) {
      if (keys == null) return false; int[] k = keys[p]; if (k == null || k.length != n) return false; int[] l = key; for (int i = 0; i < n; i++) if (k[i] != l[i]) return false; found++; return true;
    }
    Value answer(int p) { return answers[p]; }
    int depth(int p) { return depths[p]; }
    /** What has been asked for is no longer in `key` when the answer is there: the body can have come to the same definition. */
    int[] question() { return Arrays.copyOf(key, n); }
    /** How many parts an answer has; more than `most` if it is too large. */
    private static int parts(Value v, int most) {
      if (most <= 0) return 1; int n = 1; Value[] l; if (v instanceof SetEnumValue) { ValueVec e = ((SetEnumValue) v).elems; int k = e.size(); if (k > most) return k; for (int i = 0; i < k && n <= most; i++) n += parts(e.elementAt(i), most - n); return n; }
      if (v instanceof FcnRcdValue) { l = ((FcnRcdValue) v).values; if (((FcnRcdValue) v).domain != null) n += l.length; } else if (v instanceof TupleValue) l = ((TupleValue) v).elems; else if (v instanceof RecordValue) l = ((RecordValue) v).values; else return n; if (l.length > most) return l.length; for (int i = 0; i < l.length && n <= most; i++) n += parts(l[i], most - n); return n;
    }
    void keep(int[] k, Value v, int depth, Stack s) {
      int n = parts(v, ANSWER); if (n > ANSWER || !s.fits(n += k.length / 4 + 4)) return; if (keys == null) { if (!s.fits(size / 2)) return; make(); } int p = hash(k, k.length) & size - 1;
      if (keys[p] != null && ++crowd > size / 2 && size < LAST) { if (!s.fits(size * 3 / 2)) return; larger(); p = hash(k, k.length) & size - 1; }
      if (keys[p] != null) s.gone(sizes[p]); keys[p] = k; answers[p] = v; depths[p] = depth; sizes[p] = n;
    }
    /** What all of it takes. */
    int all() { if (keys == null) return 0; int n = size / 2; for (int i = 0; i < size; i++) if (keys[i] != null) n += sizes[i]; return n; }
    void empty() { keys = null; answers = null; depths = sizes = null; size = FIRST; }
    private void make() { keys = new int[size][]; answers = new Value[size]; depths = new int[size]; sizes = new int[size]; crowd = 0; }
    private void larger() { int[][] k = keys; Value[] a = answers; int[] d = depths, z = sizes; size *= 4; make(); for (int i = 0; i < k.length; i++) if (k[i] != null) { int p = hash(k[i], k[i].length) & size - 1; keys[p] = k[i]; answers[p] = a[i]; depths[p] = d[i]; sizes[p] = z[i]; } }
    /** If hardly anybody comes again, it isn't worth the time. */
    boolean idle() { if (asked < TRIAL) return false; boolean b = found * 4 < asked; asked = found = 0; return b; }
  }
  /**
   * The use of a definition that keeps its answers. If it is asked for with the same values again, the answer is there already. TLC works it out each time, and nobody can notice the difference, because all of this holds:
   * - Nothing in the definition prints, stores, draws by chance, or asks for the time or the level, and all constants in it are listed and sorted (`Pure`), as for the members that `Again` keeps. It reads no variable, unless an instance puts something in its place, which counts like an argument. There was no warning.
   * - The arguments have their values already, and these are listed and sorted; or they are made from such values without a loop and without a call. Then the value is made once more for the question, and nobody else sees it. If that fails, or if an argument is put off, the definition is worked out as always. So nothing is asked for that TLC doesn't
   *   ask for, no error comes earlier, and nothing that somebody else has gets sorted or listed later than in TLC.
   * - The answer is listed and sorted, so nobody can change it, and it doesn't matter that all get the same one.
   * - A value counts as the same only if it was written in the same way, down to the order of a set that isn't sorted.
   * - The call would not have come to the end of the stack here, see `DEEP`: how deep it goes is kept with the answer. So it doesn't depend on what has been asked before whether a run ends with an error there.
   * Each thread has a memory of its own, and counts for itself. An answer that has got into a state is seen by others, but as nobody can change it, that doesn't matter.
   * It only pays off if there is a loop inside of a loop in the definition, together with those that it uses, or if it uses itself. And if hardly anybody asks again, no answers are kept for a while (`idle`, `pause`).
   *
   * The design follows blood-tla (https://github.com/BeLazy167/blood-tla), Copyright (c) 2026 BeLazy167, MIT license, see spec/LICENSE-blood-tla: the evaluator's answer is remembered by all that the expression reads (src/recall.blood).
   */
  static final class Kept extends Node {
    /** `-Dstla.kept=false`: each definition is worked out each time. */ private static final boolean ON = !"false".equals(System.getProperty("stla.kept"));
    final Node in; private final Def d; private final Node[] args; /** As in `Call`: what the expressions around it take of the stack. */ private final int around; Kept(Node n, Def d, Node[] a, int i) { super(n.expr, n.scope); in = n; this.d = d; args = a; around = i; number = n.number; }
    static boolean can(Def d, Tool t) {
      if (!ON || !d.still || d.formals.length == 0 || loops(d.text, t, t.needs().loops) < 2) return false; SymbolNode[] l = d.needs(t); if (l == null) return false; Set<SymbolNode> own = new HashSet<>(Arrays.asList(d.formals)); for (SymbolNode n : l) if (n.getKind() == ASTConstants.VariableDeclKind && !own.contains(n)) return false;
      try { return t.getSpecProcessor() != null ? stla.spec.Engine.still(t, d.text) : stla.spec.Engine.early(t, d.text); } catch (RuntimeException | StackOverflowError e) { return false; }
    }
    /** How many loops stand inside of each other, up to 2. A definition that uses itself counts as 2. */
    private static int loops(SemanticNode e, Tool t, Map<Object, Integer> seen) {
      if (e == null) return 0; int most = 0; SemanticNode[] l = e.getChildren(); if (l != null) for (SemanticNode x : l) most = Math.max(most, loops(x instanceof OpDefNode ? ((OpDefNode) x).getBody() : x, t, seen));
      if (e instanceof OpApplNode) {
        OpApplNode a = (OpApplNode) e; if (a.getBdedQuantBounds() != null && a.getBdedQuantBounds().length > 0) most++; SymbolNode n = a.getOperator();
        if (BuiltInOPs.getOpCode(n.getName()) == 0) { Object v = t.lookup(n, Context.Empty, false); SemanticNode b = v instanceof SymbolNode ? text((SymbolNode) v) : null; if (b != null) { Integer k = seen.get(v); if (k == null) { seen.put(v, 2); seen.put(v, k = loops(b, t, seen)); } most = Math.max(most, k); } }
      }
      return Math.min(most, 2);
    }
    /** An argument that can be made for a question: nobody notices it, it takes no longer than its parts are large, and it makes no new string. */
    static boolean simple(Node n) { return n instanceof Java && ((Java) n).kind == Java.RANGE ? simple(((Java) n).args) : made(n); }
    /** The same for something that a set or a sequence is made of. An interval can have so many members that it takes long. */
    private static boolean made(Node n) {
      if (n instanceof Name || n instanceof Const) return true; if (n instanceof Field) return made(((Field) n).r); if (n instanceof Apply) return made(((Apply) n).g) && made(((Apply) n).a); if (n instanceof Enum) return made(((Enum) n).l); if (n instanceof Tup) return made(((Tup) n).l);
      if (n instanceof Sets) return ((Sets) n).op != OPCODE_union && made(((Sets) n).a) && made(((Sets) n).b); if (n instanceof Java) { int k = ((Java) n).kind; return (k == 1 || k == 2 || k >= 7 && k <= 9 || k == Java.TIMES || k == Java.LEN) && made(((Java) n).args); } return false;
    }
    private static boolean made(Node[] l) { if (l.length > 8) return false; for (Node n : l) if (!made(n)) return false; return true; }
    private static boolean simple(Node[] l) { if (l.length > 8) return false; for (Node n : l) if (!simple(n)) return false; return true; }
    /** The value of a name if it is there; null if it is put off, and nobody has asked for it yet. */
    private static Value value(Name n, Frame f, int control) { Value v = f.val[n.at]; if (v != null) return v; Later l = f.lat[n.at]; if (l == null) return null; Env e = f.env; return l.lazy == null ? l.value : l.lazy.getCachedValue(e.tool, e.s0, e.s1, control); }
    /** Whether all names in it have their values, and nobody can change these any more. */
    private static boolean ready(Node n, Frame f, int control, Memory m) {
      if (n instanceof Name || n instanceof Const) { Value v = n instanceof Name ? value((Name) n, f, control) : ((Const) n).v; return v != null && m.plain(v) && !(v instanceof IntervalValue && (long) ((IntervalValue) v).high - ((IntervalValue) v).low >= Memory.PARTS); } if (n instanceof Field) return ready(((Field) n).r, f, control, m); if (n instanceof Apply) return ready(((Apply) n).g, f, control, m) && ready(((Apply) n).a, f, control, m);
      if (n instanceof Sets) return ready(((Sets) n).a, f, control, m) && ready(((Sets) n).b, f, control, m); for (Node x : n instanceof Enum ? ((Enum) n).l : n instanceof Tup ? ((Tup) n).l : ((Java) n).args) if (!ready(x, f, control, m)) return false; return true;
    }
    /** The place for this question; -1 if the definition has to be worked out as always. */
    private int ask(Frame f, int control, Memory m) {
      if (EvalControl.isKeepLazy(control) || EvalControl.isEnabled(control) || EvalControl.isPrimed(control)) return -1; if (m.idle()) { m.pause = Memory.TRIAL << Math.min(m.tries++, 12); f.env.stack.forget(m); return -1; } m.asked++; for (Node n : args) if (!(n instanceof Name || n instanceof Const) && !ready(n, f, control, m)) return -1; m.begin();
      for (Node n : args) {
        if (n instanceof Name) { Value v = value((Name) n, f, control); if (v == null || !m.add(v, false)) return -1; } else if (n instanceof Const) { if (!m.add(((Const) n).v, false)) return -1; }
        else { Value v; try { v = get(n, f, control); } catch (RuntimeException e) { return -1; } if (!m.add(v, true)) return -1; }
      }
      return m.place();
    }
    private Value kept(Frame f, Memory m, int p) { if (!m.here(p)) return null; Stack k = f.env.stack; int to = f.deep + around + m.depth(p); if (to > DEEP) return null; if (to > k.most) k.most = to; if (f.env.counts) f.env.count(); return m.answer(p); }
    private void keep(Frame f, Memory m, int[] key, Value v, long warned) { Stack k = f.env.stack; if (MP.warned == warned && stla.spec.Engine.listed(v)) m.keep(key, v, k.most - f.deep - around, k); }
    /** Behind an answer that was worked out, or an error: the deepest call is again the one of all. */
    private static void back(Stack k, int had) { if (had > k.most) k.most = had; }
    @Apart Value of(Frame f, int control) {
      Stack k = f.env.stack; Memory m = k.memory(d); if (m.pause > 0) { m.pause--; return in.of(f, control); } int p = ask(f, control, m); if (p < 0) return in.of(f, control); Value v = kept(f, m, p); if (v != null) return v;
      int[] key = m.question(); long w = MP.warned; int had = k.most; k.most = f.deep; try { v = in.of(f, control); keep(f, m, key, v, w); return v; } finally { back(k, had); }
    }
    @Apart long num(Frame f, int control) {
      Stack k = f.env.stack; Memory m = k.memory(d); if (m.pause > 0) { m.pause--; return in.num(f, control); } int p = ask(f, control, m); if (p < 0) return in.num(f, control); Value v = kept(f, m, p); if (v != null) return num(f, v);
      int[] key = m.question(); long w = MP.warned; int had = k.most; k.most = f.deep; try { long r = in.num(f, control); if (r != NONE) keep(f, m, key, IntValue.gen((int) r), w); return r; } finally { back(k, had); }
    }
    @Apart int test(Frame f, int control) {
      Stack k = f.env.stack; Memory m = k.memory(d); if (m.pause > 0) { m.pause--; return in.test(f, control); } int p = ask(f, control, m); if (p < 0) return in.test(f, control); Value v = kept(f, m, p); if (v instanceof BoolValue) return ((BoolValue) v).val ? 1 : 0; if (v != null) { f.env.other = v; return 2; }
      int[] key = m.question(); long w = MP.warned; int had = k.most; k.most = f.deep; try { int t = in.test(f, control); if (t < 2) keep(f, m, key, bool(t != 0), w); return t; } finally { back(k, had); }
    }
  }
  /** An operator in Java that gets a LAMBDA, and only asks it while it works. */
  static final class Asking extends Node {
    final MethodValue v; final Node a; final OpDefNode d; final int at; final Node body; Asking(SemanticNode e, Scope s, MethodValue v, Node a, OpDefNode d, int i, Node b) { super(e, s); this.v = v; this.a = a; this.d = d; at = i; body = b; }
    @Apart Value of(Frame f, int control) {
      Value x = get(a, f, control); Env e = f.env;
      return v.eval(new Value[] {x, new OpLambdaValue(d, e.tool, Context.Empty, e.s0, e.s1, control, e.cm).quick(new OpLambdaValue.Quick() { @Override public Value eval(Value[] l, int c) { if (f.env.counts) f.env.count(); f.set(at, l[0]); return get(body, f, c); } })}, control);
    }
  }
  /** An operator in Java. */
  static final class Java extends Node {
    final MethodValue v; final Node[] args; final Node a, b; final int kind; /** Whether the second one is a number that stands there: then nobody has to look at it. */ private final boolean known; private final int by, pa, pb;
    /** For (i - 1) \div 8 + 1: several operators in a row, each with a number that stands there. All of them are worked out here, from the inside out: the kind of each one and its number, and the node that goes on if something is no number or has no room in 32 bits. */ private final long[] steps; private final Java[] row; private final Node base; private final int pbase;
    Java(SemanticNode e, Scope s, MethodValue v, Node[] l, int k) { super(e, s); this.v = v; args = l; a = l[0]; b = l.length > 1 ? l[1] : null; pa = a.slot; pb = b != null ? b.slot : -1; kind = k; number = k == 1 || k == 2 || k >= 7 && k <= 10 || k == TIMES || k == LEN; near = a.near && (l.length == 2 ? b.near && (kind == 1 || kind == 2 || kind >= 7 && kind <= 9) : l.length == 1 && (kind == LEN || kind == HEAD)); known = b != null && b.numeral(); by = known ? ((IntValue) b.fixed).val : 0;
      Java in = step() && a instanceof Java && ((Java) a).step() ? (Java) a : null; int n = in == null ? 0 : in.steps != null ? in.steps.length : 1; steps = in == null ? null : new long[n + 1]; row = in == null ? null : new Java[n + 1]; base = in == null ? null : in.steps != null ? in.base : in.a; pbase = base == null ? -1 : base.slot;
      if (in != null) { if (in.steps != null) { System.arraycopy(in.steps, 0, steps, 0, n); System.arraycopy(in.row, 0, row, 0, n); } else { steps[0] = in.word(); row[0] = in; } steps[n] = word(); row[n] = this; }
    }
    private boolean step() { return known && (kind == 1 || kind == 2 || kind >= 7 && kind <= 9 || kind == TIMES); }
    private long word() { return (long) kind << 32 | by & 0xffffffffL; }
    Value now(Frame f, boolean still, boolean shared) {
      Value a = this.a.now(f, still, shared); if (a == null) return null; if (kind > 20) { if (!(a instanceof TupleValue)) return null; Value[] x = ((TupleValue) a).elems; return kind == LEN ? IntValue.gen(x.length) : x.length > 0 ? x[0] : null; }
      if (!(a instanceof IntValue)) return null; int x = ((IntValue) a).val, y = by; if (!known) { Value b = this.b.now(f, still, shared); if (!(b instanceof IntValue)) return null; y = ((IntValue) b).val; }
      switch (kind) {
        case 1: { long r = (long) x + y; return r == (int) r ? IntValue.gen((int) r) : null; }
        case 2: { long r = (long) x - y; return r == (int) r ? IntValue.gen((int) r) : null; }
        case 8: return y > 0 ? IntValue.gen(Math.floorMod(x, y)) : null;
        default: return x >= 0 && y > 0 ? IntValue.gen(x / y) : null;
      }
    }
    /** For +, -, \div and %, and for Len. */
    @Apart long num(Frame f, int control) {
      if (!number || kind == NEG) return num(f, of(f, control)); if (kind == LEN) { Value a = get(this.a, pa, f, control); return a instanceof TupleValue ? ((TupleValue) a).elems.length : num(f, v.eval(new Value[] {a}, control)); }
      if (steps != null) {
        long x = num(base, pbase, f, control); long[] l = steps;
        for (int i = 0; i < l.length; i++) { long r = x == NONE ? NONE : one((int) (l[i] >> 32), x, (int) l[i]); x = r != NONE ? r : row[i].on(f, control, x); }
        return x;
      }
      long x = num(a, pa, f, control); if (x == NONE) return rest(f, control, x, f.env.take()); long y = known ? by : num(b, pb, f, control), r = y == NONE ? NONE : one(kind, x, y); return r != NONE ? r : num(f, both(f, control, x, null, y));
    }
    /** What +, -, \div and % make of two numbers; `NONE` if it has no room in 32 bits, or if one of them fails. */
    @Here private static long one(int kind, long x, long y) {
      long r = NONE;
      switch (kind) {
        case 1: r = x + y; break;
        case 2: r = x - y; break;
        case TIMES: r = x * y; break;
        case 7: if (y > 0) r = Math.floorDiv((int) x, (int) y); break;
        case 8: if (y > 0) r = Math.floorMod((int) x, (int) y); break;
        default: if (y > 0) { int p = (int) x, d = (int) y, q = p / d; r = q < 0 && q * d != p ? q - 1 : q; } break; // -1 \div 2 is 0 in Naturals, and -1 in Integers
      }
      return r == (int) r ? r : NONE;
    }
    /** One in the middle of such a row that `one` has no answer for. `x`: what its first side is; `NONE` if that is no number, and `Env.other` has it. */
    private long on(Frame f, int control, long x) { return x == NONE ? rest(f, control, x, f.env.take()) : num(f, both(f, control, x, null, by)); }
    /** The first one is no number. */
    private long rest(Frame f, int control, long x, Value a) { return num(f, both(f, control, x, a, num(b, pb, f, control))); }
    /** What Java's operator says. */
    private Value both(Frame f, int control, long x, Value a, long y) { Value b = y == NONE ? f.env.take() : IntValue.gen((int) y); if (a == null) a = IntValue.gen((int) x); return v.eval(new Value[] {a, b}, control); }
    @Apart Value of(Frame f, int control) {
      if (number && kind != NEG) { long r = num(f, control); return r != NONE ? IntValue.gen((int) r) : f.env.take(); }
      if (args.length == 2) {
        if (kind >= 3 && kind <= 6) { int t = test(f, control); return t < 2 ? bool(t != 0) : f.env.take(); }
        Value a = get(this.a, pa, f, control), b = get(this.b, pb, f, control);
        if (kind > 20) { // the same as in `tlc2.module.Sequences`
          if (kind == APPEND && a instanceof TupleValue) { Value[] x = ((TupleValue) a).elems, y = new Value[x.length + 1]; System.arraycopy(x, 0, y, 0, x.length); y[x.length] = b; return new TupleValue(y); }
          if (kind == CONCAT && a instanceof TupleValue && b instanceof TupleValue) { Value[] x = ((TupleValue) a).elems, y = ((TupleValue) b).elems, z = new Value[x.length + y.length]; System.arraycopy(x, 0, z, 0, x.length); System.arraycopy(y, 0, z, x.length, y.length); return new TupleValue(z); }
        }
        return v.eval(new Value[] {a, b}, control);
      }
      if (args.length == 1) {
        Value a = get(this.a, pa, f, control);
        if (kind > 20 && a instanceof TupleValue) { Value[] x = ((TupleValue) a).elems; if (kind == HEAD && x.length > 0) return x[0]; if (kind == TAIL && x.length > 0) { Value[] y = new Value[x.length - 1]; System.arraycopy(x, 1, y, 0, y.length); return new TupleValue(y); } }
        else if (kind == NEG && a instanceof IntValue) { int x = ((IntValue) a).val; if (x != Integer.MIN_VALUE) return IntValue.gen(-x); }
        return v.eval(new Value[] {a}, control);
      }
      Value[] l = new Value[args.length];
      if (kind == SUB) {
        l[0] = get(this.a, pa, f, control); long m = num(this.b, pb, f, control); if (m == NONE) l[1] = f.env.take(); long n = num(args[2], f, control); if (n == NONE) l[2] = f.env.take();
        if (m > 0 && m <= n && l[0] instanceof TupleValue) { Value[] x = ((TupleValue) l[0]).elems; if (n <= x.length) { Value[] y = new Value[(int) (n - m) + 1]; System.arraycopy(x, (int) m - 1, y, 0, y.length); return new TupleValue(y); } }
        if (l[1] == null) l[1] = IntValue.gen((int) m); if (l[2] == null) l[2] = IntValue.gen((int) n); return v.eval(l, control);
      }
      for (int i = 0; i < l.length; i++) l[i] = get(args[i], f, control); return v.eval(l, control);
    }
    private static final int NEG = 10, RANGE = 11, LEN = 21, HEAD = 22, TAIL = 23, APPEND = 24, CONCAT = 25, SUB = 26, TIMES = 12;
    @Apart int test(Frame f, int control) {
      if (kind < 3 || kind > 6) return super.test(f, control);
      long x = num(a, pa, f, control); if (x == NONE) return rest1(f, control, x, f.env.take()); long y = known ? by : num(b, pb, f, control); if (y == NONE) return truth(f, both(f, control, x, null, y));
      return (kind == 3 ? x < y : kind == 4 ? x <= y : kind == 5 ? x > y : x >= y) ? 1 : 0;
    }
    private int rest1(Frame f, int control, long x, Value a) { return truth(f, both(f, control, x, a, num(b, pb, f, control))); }
    private static int truth(Frame f, Value v) { if (v instanceof BoolValue) return ((BoolValue) v).val ? 1 : 0; f.env.other = v; return 2; }
    /** Those with a short way. */
    static int kind(MethodValue v) {
      String m = QuietTool.method(v); if (!m.startsWith("tlc2.module.")) return 0; if (m.startsWith("tlc2.module.Sequences.")) switch (m.substring(22)) { case "Len": return LEN; case "Head": return HEAD; case "Tail": return TAIL; case "Append": return APPEND; case "Concat": return CONCAT; case "SubSeq": return SUB; default: return 0; }
      if (m.equals("tlc2.module.Integers.Neg")) return NEG; if (!m.startsWith("tlc2.module.Integers.") && !m.startsWith("tlc2.module.Naturals.")) return 0;
      switch (m.substring(m.lastIndexOf('.') + 1)) { case "Plus": return 1; case "Minus": return 2; case "LT": return 3; case "LE": return 4; case "GT": return 5; case "GEQ": return 6; case "Divide": return m.startsWith("tlc2.module.Naturals.") ? 9 : 7; case "Mod": return 8; case "DotDot": return RANGE; case "Times": return TIMES; default: return 0; }
    }
  }

  static final class If extends Node {
    final Node a, b, c; private final int pb, pc; If(SemanticNode e, Scope s, Node[] x) { super(e, s); a = x[0]; b = x[1]; c = x[2]; pb = b.slot; pc = c.slot; number = b.number && c.number; }
    private void no(Frame f) { Assert.fail("A non-boolean expression (" + f.env.take().getKindString() + ") was used as the condition of an IF.\n" + expr, expr, Context.Empty); }
    @Apart Value of(Frame f, int control) { int t = a.test(f, control); if (t > 1) no(f); return t != 0 ? get(b, pb, f, control) : get(c, pc, f, control); }
    @Apart long num(Frame f, int control) { int t = a.test(f, control); if (t > 1) no(f); return t != 0 ? num(b, pb, f, control) : num(c, pc, f, control); }
    @Apart int test(Frame f, int control) { int t = a.test(f, control); if (t > 1) no(f); return (t != 0 ? b : c).test(f, control); }
  }
  static final class Case extends Node {
    final Node[] when, then; /** For CASE t = "a" -> ... [] t = "b" -> ..., where t is always the same name or the same field of one: nobody has to look at it more than once. The words, as they stand there. */ private final Node one; private final UniqueString[] words;
    Case(SemanticNode e, Scope s, Node[] a, Node[] b) { super(e, s); when = a; then = b; Node t = a.length > 2 ? asked(a[0]) : null; UniqueString[] l = new UniqueString[a.length]; for (int i = 0; i < a.length && t != null; i++) if (a[i] == null) { if (i < a.length - 1) t = null; } else if (same(t, asked(a[i]))) l[i] = ((Compare) a[i]).word; else t = null; one = t; words = t == null ? null : l; }
    /** What is compared with a string here; null for any other condition. */
    private static Node asked(Node n) { return n instanceof Compare && ((Compare) n).kind == 7 && ((Compare) n).op == OPCODE_eq ? ((Compare) n).a : null; }
    private static boolean same(Node a, Node b) { return a instanceof Name && b instanceof Name ? ((Name) a).at == ((Name) b).at : a instanceof Field && b instanceof Field && ((Field) a).r instanceof Name && same(((Field) a).r, ((Field) b).r) && ((Field) a).word.equals(((Field) b).word); }
    private void no(Frame f, int i) { SemanticNode n = ((OpApplNode) arg(i)).getArgs()[0]; Assert.fail("A non-boolean expression (" + f.env.take().getKindString() + ") was used as a condition of a CASE. " + n, n, Context.Empty); }
    /** What stands behind the first condition that holds. */
    private Node one(Frame f, int control) {
      Node other = null;
      if (one != null) {
        Value x = get(one, f, control); if (x instanceof StringValue) { UniqueString u = ((StringValue) x).val; UniqueString[] l = words; for (int i = 0; i < l.length; i++) { UniqueString w = l[i]; if (w == null || w == u || w.equals(u)) return then[i]; } Assert.fail("Attempted to evaluate a CASE with no conditions true.\n" + expr, expr, Context.Empty); }
      }
      for (int i = 0; i < when.length; i++) {
        Node n = when[i]; if (n == null) { other = then[i]; continue; }
        int t = n.test(f, control); if (t > 1) no(f, i); if (t != 0) return then[i];
      }
      if (other == null) Assert.fail("Attempted to evaluate a CASE with no conditions true.\n" + expr, expr, Context.Empty); return other;
    }
    @Apart Value of(Frame f, int control) { return get(one(f, control), f, control); }
    @Apart int test(Frame f, int control) { return one(f, control).test(f, control); }
  }
  /** A list of conjuncts or disjuncts. */
  static final class All extends Node {
    final Node[] l; final boolean and; All(SemanticNode e, Scope s, Node[] x, boolean a) { super(e, s); l = x; and = a; }
    private void no(Frame f, Node x) { int i = 0; while (l[i] != x) i++; SemanticNode n = arg(i); Assert.fail("A non-boolean expression (" + f.env.take().getKindString() + ") was used as a formula in a " + (and ? "con" : "dis") + "junction.\n" + n, n, Context.Empty); }
    @Apart int test(Frame f, int control) { int go = and ? 1 : 0; for (Node n : l) { int t = n.test(f, control); if (t != go) { if (t > 1) no(f, n); return t; } } return go; }
    @Apart Value of(Frame f, int control) { return bool(test(f, control) != 0); }
  }
  /** P /\ Q, P \/ Q, P => Q. */
  static final class Two extends Node {
    final Node a, b; final int op; Two(SemanticNode e, Scope s, Node[] x, int o) { super(e, s); a = x[0]; b = x[1]; op = o; }
    private void no(Frame f, int part) { Assert.fail("Attempted to evaluate an expression of form P " + (op == OPCODE_land ? "/\\" : op == OPCODE_lor ? "\\/" : "=>") + " Q when " + (part == 0 ? "P" : "Q") + " was\n" + f.env.take().getKindString() + ".\n" + expr, expr, Context.Empty); }
    @Apart int test(Frame f, int control) { int t = a.test(f, control); if (t > 1) no(f, 0); if (op == OPCODE_lor ? t != 0 : t == 0) return op != OPCODE_land ? 1 : 0; t = b.test(f, control); if (t > 1) no(f, 1); return t; }
    @Apart Value of(Frame f, int control) { return bool(test(f, control) != 0); }
  }
  static final class Not extends Node {
    final Node a; Not(SemanticNode e, Scope s, Node x) { super(e, s); a = x; }
    private void no(Frame f) { Assert.fail("Attempted to apply the operator ~ to a non-boolean\n(" + f.env.take().getKindString() + ")\n" + expr, arg(0), Context.Empty); }
    @Apart int test(Frame f, int control) { int t = a.test(f, control); if (t > 1) no(f); return 1 - t; }
    @Apart Value of(Frame f, int control) { return bool(test(f, control) != 0); }
  }
  static final class Compare extends Node {
    final Node a, b; final int op; /** 1: one side is a number. 2: x \in a..b. 3: x = <<>>. 4: x = {}. 5: x \in {1, 2}. 6: x \in DOMAIN f. 7: x = "a". */ private final int kind; /** For r.a = "a": then nobody has to ask the field for its value, and a comparison in twenty stands without two calls more. */ private final Field field; private final boolean known; private final int by, pa, pb; private final UniqueString word; Compare(SemanticNode e, Scope s, Node[] x, int o) {
      super(e, s); a = x[0]; b = x[1]; pa = a.slot; pb = b.slot; op = o; known = b.numeral(); by = known ? ((IntValue) b.fixed).val : 0; word = b.fixed instanceof StringValue ? ((StringValue) b.fixed).val : null; field = a instanceof Field ? (Field) a : null;
      if (o == OPCODE_eq || o == OPCODE_noteq) kind = a.number || b.number ? 1 : word != null ? 7 : b.fixed instanceof TupleValue && ((TupleValue) b.fixed).elems.length == 0 ? 3 : b instanceof Enum && ((Enum) b).l.length == 0 ? 4 : 0; else kind = b instanceof Java && ((Java) b).kind == Java.RANGE ? 2 : b instanceof Enum && ((Enum) b).all != null ? 5 : b instanceof Domain ? 6 : 0;
    }
    @Apart Value of(Frame f, int control) { return bool(test(f, control) != 0); }
    @Apart int test(Frame f, int control) {
      if (kind == 1) { long p = num(a, pa, f, control); if (p == NONE) return rest(f, control, p, f.env.take()); long q = known ? by : num(b, pb, f, control); if (q == NONE) return both(f, IntValue.gen((int) p), f.env.take()); return (p == q) == (op == OPCODE_eq) ? 1 : 0; }
      Value x = kind == 2 ? null : field != null ? field.get(f, control) : get(a, pa, f, control); // for a..b, `some` asks for the number
      if (kind == 7) { if (x instanceof StringValue) { UniqueString u = ((StringValue) x).val; return (u == word || u.equals(word)) == (op == OPCODE_eq) ? 1 : 0; } return both(f, x, b.fixed); }
      return some(f, control, x);
    }
    private int rest(Frame f, int control, long p, Value x) { long q = num(b, pb, f, control); return both(f, x, q == NONE ? f.env.take() : IntValue.gen((int) q)); }
    private int some(Frame f, int control, Value x) {
      Value y;
      switch (kind) { // a set or a sequence that is only made for this comparison
        case 2: {
          Java g = (Java) b; Env e = f.env; long p = num(a, pa, f, control); x = p == NONE ? e.take() : null; long l = num(g.a, f, control); Value low = l == NONE ? e.take() : null; long h = num(g.b, f, control); Value high = h == NONE ? e.take() : null;
          if (x == null && low == null && high == null) return (p >= l && p <= h) == (op == OPCODE_in) ? 1 : 0;
          if (x == null) x = IntValue.gen((int) p); y = g.v.eval(new Value[] {low != null ? low : IntValue.gen((int) l), high != null ? high : IntValue.gen((int) h)}, control); break;
        }
        case 3: if (x instanceof TupleValue) return (((TupleValue) x).elems.length == 0) == (op == OPCODE_eq) ? 1 : 0; y = b.fixed; break;
        case 4: if (x instanceof SetEnumValue) { x.normalize(); return (((SetEnumValue) x).elems.size() == 0) == (op == OPCODE_eq) ? 1 : 0; } y = get(b, pb, f, control); break;
        case 5: if (Filled.mixed()) { y = get(b, pb, f, control); break; } for (Value v : ((Enum) b).all) if (Among.equal(v, x)) return op == OPCODE_in ? 1 : 0; return op == OPCODE_in ? 0 : 1;
        case 6: {
          Value g = get(((Domain) b).a, f, control);
          if (x instanceof StringValue && g instanceof RecordValue && (!f.env.several || g.isNormalized())) { UniqueString u = ((StringValue) x).val; for (UniqueString w : ((RecordValue) g).names) if (w.equals(u)) return op == OPCODE_in ? 1 : 0; return op == OPCODE_in ? 0 : 1; }
          if (x instanceof IntValue && g instanceof TupleValue) { int i = ((IntValue) x).val; return (i > 0 && i <= ((TupleValue) g).elems.length) == (op == OPCODE_in) ? 1 : 0; } if (g instanceof FcnRcdValue) return ((FcnRcdValue) g).has(x) == (op == OPCODE_in) ? 1 : 0; y = ((Domain) b).of(g); break;
        }
        default: y = get(b, pb, f, control);
      }
      return both(f, x, y);
    }
    private int both(Frame f, Value x, Value y) {
      if (op == OPCODE_eq || op == OPCODE_noteq) { boolean r = x instanceof StringValue && y instanceof StringValue ? ((StringValue) x).val.equals(((StringValue) y).val) : x instanceof IntValue && y instanceof IntValue ? ((IntValue) x).val == ((IntValue) y).val : x.equals(y); return r == (op == OPCODE_eq) ? 1 : 0; }
      return y.member(x) == (op == OPCODE_in) ? 1 : 0;
    }
  }
  static final class Apply extends Node {
    final Node g, a; private final boolean known; private final int by, pg, pa; Apply(SemanticNode e, Scope s, Node[] x) { super(e, s); g = x[0]; a = x[1]; pg = g.slot; pa = a.slot; near = g.near && a.near; known = a.numeral(); by = known ? ((IntValue) a.fixed).val : 0; }
    Value now(Frame f, boolean still, boolean shared) { Value v = g.now(f, still, shared); if (!(v instanceof TupleValue)) return null; int i = by; if (!known) { Value w = a.now(f, still, shared); if (!(w instanceof IntValue)) return null; i = ((IntValue) w).val; } Value[] l = ((TupleValue) v).elems; return i > 0 && i <= l.length ? l[i - 1] : null; }
    @Apart Value of(Frame f, int control) {
      Value v = get(g, pg, f, EvalControl.setKeepLazy(control));
      if (v instanceof TupleValue) { long i = known ? by : num(a, pa, f, control); Value[] l = ((TupleValue) v).elems; if (i > 0 && i <= l.length) return l[(int) i - 1]; return ((TupleValue) v).apply(i == NONE ? f.env.take() : IntValue.gen((int) i), control); }
      if (!(v instanceof FcnRcdValue || v instanceof FcnLambdaValue || v instanceof TupleValue || v instanceof RecordValue)) Assert.fail("A non-function (" + v.getKindString() + ") was applied as a function.\n" + expr, expr, Context.Empty);
      return ((FunctionValue) v).apply(get(a, pa, f, control), control);
    }
  }
  static final class Field extends Node {
    final Node r; final Value name; private final UniqueString word; /** Where it was the last time. */ private int last; private final int pr; Field(SemanticNode e, Scope s, Node x, Value n) { super(e, s); r = x; pr = x.slot; name = n; near = r.near; word = ((StringValue) n).val; }
    /** Where the field is, or -1. A state that was on disk has names of its own, with the same numbers. */
    private int find(UniqueString[] l, boolean several) { UniqueString u = word; for (int k = 0; k < l.length; k++) if (l[k].equals(u)) { if (!several) last = k; return k; } return -1; } // with several threads, all of them would write to the same place
    @Here private int place(UniqueString[] l, boolean several) { int k = last; return k < l.length && (l[k] == word || l[k].equals(word)) ? k : find(l, several); }
    Value now(Frame f, boolean still, boolean shared) {
      Value v = r.now(f, still, shared); if (!(v instanceof RecordValue)) return null; RecordValue q = (RecordValue) v; boolean several = f.env.several; if (several && !q.isNormalized()) return null; int k = place(q.names, several); return k < 0 ? null : q.values[k];
    }
    @Apart Value of(Frame f, int control) { return get(f, control); }
    /** The same for whoever knows that it is a field. */
    @Here Value get(Frame f, int control) {
      Value v = get(r, pr, f, control);
      if (v instanceof RecordValue) { RecordValue q = (RecordValue) v; boolean several = f.env.several; if (!several || q.isNormalized()) { int k = place(q.names, several); if (k >= 0) return q.values[k]; } }
      return rest(v, control);
    }
    private Value rest(Value v, int control) {
      if (v instanceof RecordValue) { Value w = ((RecordValue) v).select(name); if (w == null) Assert.fail("Attempted to select nonexistent field " + name + " from the record\n" + Values.ppr(v.toString()) + "\n" + expr, expr, Context.Empty); return w; } // another worker may be sorting it
      FcnRcdValue g = (FcnRcdValue) v.toFcnRcd(); if (g == null) Assert.fail("Attempted to select field " + name + " from a non-record value " + Values.ppr(v.toString()) + "\n" + expr, expr, Context.Empty); return g.apply(name, control);
    }
  }
  static final class Rcd extends Node {
    final UniqueString[] names; final Node[] l; /** Then nobody moves them, and all records can have the same list. The record counts as one that nobody has sorted yet, as in TLC: DOMAIN of it finds other errors. */ private final boolean sorted; private final int[] places; Rcd(SemanticNode e, Scope s, UniqueString[] n, Node[] x) { super(e, s); names = n; l = x; places = places(x, true, true); boolean b = true; for (int i = 1; i < n.length; i++) b &= n[i - 1].compareTo(n[i]) < 0; sorted = b; }
    @Apart Value of(Frame f, int control) { Value[] v = new Value[l.length]; for (int i = 0; i < v.length; i++) v[i] = get(l[i], places[i], f, control); return new RecordValue(sorted ? names : names.clone(), v, false, f.env.cm); }
  }
  static final class Tup extends Node { final Node[] l; private final int[] places; Tup(SemanticNode e, Scope s, Node[] x) { super(e, s); l = x; places = places(x, true, true); } @Apart Value of(Frame f, int control) { Value[] v = new Value[l.length]; for (int i = 0; i < v.length; i++) v[i] = get(l[i], places[i], f, control); return new TupleValue(v, f.env.cm); } }
  static final class Enum extends Node { final Node[] l; /** Its members if they are constants that nobody can change. */ final Value[] all; Enum(SemanticNode e, Scope s, Node[] x) { super(e, s); l = x; all = Maker.fixed(x); } @Apart Value of(Frame f, int control) { ValueVec v = new ValueVec(l.length); for (Node n : l) v.addElement(get(n, f, control)); return new SetEnumValue(v, false, f.env.cm); } }
  static final class Except extends Node {
    final Node r; final Node[][] path; final Node[] to; final int[] at; Except(SemanticNode e, Scope s, Node x, Node[][] p, Node[] t, int[] i) { super(e, s); r = x; path = p; to = t; at = i; }
    /**
     * TLC makes a new value for each part, with all fields of the one before, and nobody but the next part sees it. Here a record or a sequence is copied once, and the parts with one field or one index write into that copy. A record is only copied when the first new value is there: whatever
     * that compares can sort the record, and then the copy is sorted, too.
     */
    @Apart Value of(Frame f, int control) {
      Value v = get(r, f, control); Value[] mine = null; Env e = f.env;
      for (int i = 0; i < path.length; i++) {
        Node[] p = path[i];
        if (p.length == 1 && v instanceof RecordValue && p[0].fixed instanceof StringValue && (!e.several || v.isNormalized() || mine == ((RecordValue) v).values)) {
          RecordValue q = (RecordValue) v; UniqueString u = ((StringValue) p[0].fixed).val; int k = place(q.names, u);
          if (k >= 0) { f.set(at[i], q.values[k]); Value x = get(to[i], f, control); if (mine != q.values) { boolean b = q.isNormalized(); UniqueString[] n = q.names; k = place(n, u); mine = q.values.clone(); v = new RecordValue(b ? n : n.clone(), mine, b); } mine[k] = x; continue; }
        }
        Value[] l = new Value[p.length]; for (int j = 0; j < l.length; j++) l[j] = get(p[j], f, control);
        if (l.length == 1 && v instanceof TupleValue && l[0] instanceof IntValue) {
          TupleValue q = (TupleValue) v; int k = ((IntValue) l[0]).val - 1; if (k >= 0 && k < q.elems.length) { if (mine != q.elems) { mine = q.elems.clone(); v = new TupleValue(mine); } f.set(at[i], mine[k]); Value x = get(to[i], f, control); mine[k] = x; continue; }
        }
        Value old = v.select(l); if (old == null) { MP.printWarning(EC.TLC_EXCEPT_APPLIED_TO_UNKNOWN_FIELD, new String[] {arg(0).toString()}); continue; }
        f.set(at[i], old); v = v.takeExcept(new ValueExcept(l, get(to[i], f, control))); mine = null;
      }
      return v;
    }
    private static int place(UniqueString[] n, UniqueString u) { for (int k = 0; k < n.length; k++) if (n[k].equals(u)) return k; return -1; }
  }
  static final class Domain extends Node {
    final Node a; Domain(SemanticNode e, Scope s, Node x) { super(e, s); a = x; }
    @Apart Value of(Frame f, int control) { return of(get(a, f, control)); }
    Value of(Value v) { if (!(v instanceof FunctionValue)) Assert.fail("Attempted to apply the operator DOMAIN to a non-function\n(" + v.getKindString() + ")\n" + expr, expr, Context.Empty); return ((FunctionValue) v).getDomain(); }
  }
  /** S \cup T, S \cap T, S \ T and UNION S. */
  static final class Sets extends Node {
    final Node a, b; final int op; Sets(SemanticNode e, Scope s, Node[] x, int o) { super(e, s); a = x[0]; b = x.length > 1 ? x[1] : null; op = o; }
    @Apart Value of(Frame f, int control) {
      Value x = get(a, f, control); if (op == OPCODE_union) return UnionValue.union(x); Value y = get(b, f, control);
      if (x instanceof Reducible) return op == OPCODE_cup ? ((Reducible) x).cup(y) : op == OPCODE_cap ? ((Reducible) x).cap(y) : ((Reducible) x).diff(y); if (op == OPCODE_setdiff) return new SetDiffValue(x, y);
      if (y instanceof Reducible) return op == OPCODE_cup ? ((Reducible) y).cup(x) : ((Reducible) y).cap(x); return op == OPCODE_cup ? new SetCupValue(x, y, f.env.cm) : new SetCapValue(x, y);
    }
  }
  /** S \subseteq T. */
  static final class Part extends Node {
    final Node a, b; Part(SemanticNode e, Scope s, Node[] x) { super(e, s); a = x[0]; b = x[1]; }
    private Value answer(Frame f, int control) { Value x = get(a, f, control), y = get(b, f, control); if (!(x instanceof Enumerable)) Assert.fail("Attempted to evaluate an expression of form S \\subseteq T, but S was not enumerable.\n" + expr, expr, Context.Empty); return ((Enumerable) x).isSubsetEq(y); }
    @Apart Value of(Frame f, int control) { return answer(f, control); }
    @Apart int test(Frame f, int control) { return ((BoolValue) answer(f, control)).val ? 1 : 0; }
  }
  /** [S -> T], S \X T and [a : S, b : T]: TLC keeps them as they were written. The names of the fields are a list of their own for each value: whoever sorts it moves them. */
  static final class Product extends Node {
    final Node[] l; final int op; private final UniqueString[] names; private final int[] places; Product(SemanticNode e, Scope s, Node[] x, int o, UniqueString[] n) { super(e, s); l = x; op = o; names = n; places = places(x, true, true); }
    @Apart Value of(Frame f, int control) {
      if (op == OPCODE_sof) { Value a = get(l[0], places[0], f, control); return new SetOfFcnsValue(a, get(l[1], places[1], f, control), f.env.cm); }
      Value[] v = new Value[l.length]; for (int i = 0; i < v.length; i++) v[i] = get(l[i], places[i], f, control); return op == OPCODE_cp ? new SetOfTuplesValue(v, f.env.cm) : new SetOfRcdsValue(names.clone(), v, false, f.env.cm);
    }
  }
  /** x' for a variable. If it has no value yet, and inside of ENABLED, where a value can be one that somebody has only assumed, TLC does it. */
  static final class Primed extends Node {
    final UniqueString name; Primed(SemanticNode e, Scope s, UniqueString n) { super(e, s); name = n; }
    @Apart Value of(Frame f, int control) { Object v = EvalControl.isEnabled(control) ? null : f.env.s1.lookup(name); return v != null ? (Value) v : tlc(f, control); }
  }
  /** UNCHANGED for a variable or a tuple of them, also through the name of a definition. TLC makes both tuples first, so a variable without a value is an error before anything is compared. Then it compares them from the left to the right, up to the first one that is different. */
  static final class Unchanged extends Node {
    final UniqueString[] names; Unchanged(SemanticNode e, Scope s, List<UniqueString> l) { super(e, s); names = l.toArray(new UniqueString[0]); }
    /** -1 if TLC has to do it. */
    private int answer(Frame f, int control) {
      if (EvalControl.isEnabled(control)) return -1; TLCState s = f.env.s0, t = f.env.s1; for (UniqueString n : names) if (s.lookup(n) == null) return -1; for (UniqueString n : names) if (t.lookup(n) == null) return -1;
      for (UniqueString n : names) if (!s.lookup(n).equals(t.lookup(n))) return 0; return 1;
    }
    @Apart Value of(Frame f, int control) { int k = answer(f, control); return k < 0 ? tlc(f, control) : bool(k != 0); }
    @Apart int test(Frame f, int control) { int k = answer(f, control); return k < 0 ? super.test(f, control) : k; }
  }
  /** CHOOSE x \in S : p with one name. */
  static final class Choose extends Node {
    final Node set, body; final int at; Choose(SemanticNode e, Scope s, Node x, Node b, int i) { super(e, s); set = x; body = b; at = i; }
    private void no(Frame f) { f.env.take(); Assert.fail(EC.TLC_EXPECTED_VALUE, new String[] {"boolean", expr.toString()}, arg(0), Context.Empty); }
    @Apart Value of(Frame f, int control) {
      Value s = get(set, f, control); if (!(s instanceof Enumerable)) Assert.fail("Attempted to compute the value of an expression of\nform CHOOSE x \\in S: P, but S was not enumerable.\n" + expr, expr, Context.Empty);
      s.normalize(); ValueEnumeration n = ((Enumerable) s).elements(Enumerable.Ordering.NORMALIZED); Value x; Env e = f.env; while ((x = n.nextElement()) != null) { if (e.counts) e.count(); f.set(at, x); int t = body.test(f, control); if (t != 0) { if (t > 1) no(f); return x; } }
      Assert.fail("Attempted to compute the value of an expression of form\nCHOOSE x \\in S: P, but no element of S satisfied P.\n" + expr, expr, Context.Empty); return null;
    }
  }
  /** \E, \A, {e : x \in S} and {x \in S : p} with one name. */
  static final class Each extends Node {
    final Node set, body; final int at, op; final ExprNode bound; Each(SemanticNode e, Scope s, Node x, Node b, int i, int o, ExprNode d) { super(e, s); set = x; body = b; at = i; op = o; bound = d; }
    private void no(Frame f) { f.env.take(); Assert.fail(EC.TLC_EXPECTED_VALUE, new String[] {"boolean", expr.toString()}, arg(0), Context.Empty); }
    @Apart Value of(Frame f, int control) {
      if (op == OPCODE_be || op == OPCODE_bf) return bool(test(f, control) != 0); Value s = get(set, f, control); Env e = f.env;
      if (op == OPCODE_sso) {
        if (!(s instanceof Reducible)) return new SetPredValue(((OpApplNode) expr).getBdedQuantSymbolLists()[0][0], s, arg(0), e.tool, f.context(scope), e.s0, e.s1, control, e.cm);
        ValueVec l = new ValueVec(); ValueEnumeration n = ((Enumerable) s).elements(); Value x;
        while ((x = n.nextElement()) != null) {
          if (e.counts) e.count(); f.set(at, x); int t = body.test(f, control); if (t > 1) Assert.fail("Attempted to evaluate an expression of form {x \\in S : P(x)} when P was " + e.take().getKindString() + ".\n" + arg(0), arg(0), Context.Empty); if (t != 0) l.addElement(x);
        }
        return new SetEnumValue(l, s.isNormalized(), e.cm);
      }
      if (!(s instanceof Enumerable)) Assert.fail(s.getNonEnumerableErrorMsg(bound), bound, Context.Empty);
      ValueEnumeration n = ((Enumerable) s).elements(Enumerable.Ordering.NORMALIZED); Value next = n.nextElement(); ValueVec l = new ValueVec();
      while (next != null) { if (e.counts) e.count(); f.set(at, next); next = n.nextElement(); l.addElement(get(body, f, control)); } // TLC takes the next member before it looks at this one
      return new SetEnumValue(l, false, e.cm);
    }
    @Apart int test(Frame f, int control) {
      if (op != OPCODE_be && op != OPCODE_bf) return super.test(f, control); Value s = get(set, f, control); if (!(s instanceof Enumerable)) Assert.fail(s.getNonEnumerableErrorMsg(bound), bound, Context.Empty); int end = op == OPCODE_be ? 1 : 0; Env e = f.env;
      ValueEnumeration n = ((Enumerable) s).elements(Enumerable.Ordering.NORMALIZED); Value next = n.nextElement();
      while (next != null) { if (e.counts) e.count(); f.set(at, next); next = n.nextElement(); int t = body.test(f, control); if (t > 1) no(f); if (t == end) return end; }
      return 1 - end;
    }
  }

  /**
   * \E, \A and {e : ...} with several names, as in \A i, j \in S, <<k, l>> \in T : p, or with one tuple of names. TLC works out the first set and gets ready to go through it, once for each of its names, before it looks at the next set. Then it takes the first member for each name, up to
   * the first set that has none. The names get their values, where a member that is no tuple of this length is an error; the next members are taken, the first name fastest; and only then the body is worked out (`ContextEnumerator`).
   */
  static final class Several extends Node {
    final Node[] sets; final Node body; final int op; private final ExprNode[] bounds; /** For each time that somebody goes through a set: the places of its name or of the names of its tuple. */ private final int[][] at; /** The names of the tuples; null where it is one name. */ private final FormalParamNode[][] tuples;
    Several(SemanticNode e, Scope s, Node[] x, Node b, int o, ExprNode[] d, int[][] a, FormalParamNode[][] t) { super(e, s); sets = x; body = b; op = o; bounds = d; at = a; tuples = t; }
    private void no(Frame f) { f.env.take(); Assert.fail(EC.TLC_EXPECTED_VALUE, new String[] {"boolean", expr.toString()}, arg(0), Context.Empty); }
    /** Goes through all of them. */
    private final class Run {
      private final ValueEnumeration[] n = new ValueEnumeration[at.length]; private final Value[] now = new Value[at.length]; /** So many of them, from the first one on, have another member than before. */ private int moved = at.length; private boolean done;
      Run(Frame f, int control) {
        FormalParamNode[][] l = ((OpApplNode) expr).getBdedQuantSymbolLists(); int k = 0;
        for (int i = 0; i < sets.length; i++) { Value s = get(sets[i], f, control); if (!(s instanceof Enumerable)) Assert.fail(s.getNonEnumerableErrorMsg(bounds[i]), bounds[i], Context.Empty); for (int j = tuples[k] != null ? 1 : l[i].length; j > 0; j--) n[k++] = ((Enumerable) s).elements(Enumerable.Ordering.NORMALIZED); }
        for (int i = 0; i < n.length; i++) if ((now[i] = n[i].nextElement()) == null) { done = true; break; }
      }
      /** The names have their next values. False if there are none any more. */
      boolean next(Frame f) {
        if (done) return false;
        for (int i = 0; i < moved; i++) {
          Value v = now[i]; int[] p = at[i]; if (tuples[i] == null) { f.set(p[0], v); continue; }
          if (!(v instanceof TupleValue)) Assert.fail(EC.TLC_ARGUMENT_MISMATCH, tuples[i][0].toString()); Value[] l = ((TupleValue) v).elems; if (l.length != p.length) Assert.fail(EC.TLC_ARGUMENT_MISMATCH, tuples[i][0].toString()); for (int j = 0; j < p.length; j++) f.set(p[j], l[j]);
        }
        for (int i = 0; ; i++) { moved = i + 1; if ((now[i] = n[i].nextElement()) != null) return true; if (moved == n.length) { done = true; return true; } n[i].reset(); now[i] = n[i].nextElement(); }
      }
    }
    @Apart Value of(Frame f, int control) {
      if (op != OPCODE_soa) return bool(test(f, control) != 0); Run r = new Run(f, control); Env e = f.env; ValueVec l = new ValueVec(); while (r.next(f)) { if (e.counts) e.count(); l.addElement(get(body, f, control)); } return new SetEnumValue(l, false, e.cm);
    }
    @Apart int test(Frame f, int control) {
      if (op == OPCODE_soa) return super.test(f, control); int end = op == OPCODE_be ? 1 : 0; Run r = new Run(f, control); Env e = f.env; while (r.next(f)) { if (e.counts) e.count(); int t = body.test(f, control); if (t > 1) no(f); if (t == end) return end; } return 1 - end;
    }
  }
  /** {<<x, y>> \in S : p}. A member with another length is left out, and one that is no tuple is an error. */
  static final class Tuples extends Node {
    final Node set, body; private final int[] at; Tuples(SemanticNode e, Scope s, Node x, Node b, int[] i) { super(e, s); set = x; body = b; at = i; }
    @Apart Value of(Frame f, int control) {
      Value s = get(set, f, control); Env e = f.env; FormalParamNode[] names = ((OpApplNode) expr).getBdedQuantSymbolLists()[0]; if (!(s instanceof Reducible)) return new SetPredValue(names, s, arg(0), e.tool, f.context(scope), e.s0, e.s1, control, e.cm);
      ValueVec l = new ValueVec(); ValueEnumeration n = ((Enumerable) s).elements(); Value x;
      while ((x = n.nextElement()) != null) {
        TupleValue v = (TupleValue) x.toTuple(); if (v == null) Assert.fail("Attempted to check if the value:\n" + Values.ppr(x.toString()) + "\nis an element of a set of " + at.length + "-tuples.\n" + expr, expr, Context.Empty); if (v.size() != at.length) continue;
        if (e.counts) e.count(); for (int i = 0; i < at.length; i++) f.set(at[i], v.elems[i]); int t = body.test(f, control); if (t > 1) Assert.fail("Attempted to evaluate an expression of form {x \\in S : P(x)} when P was " + e.take().getKindString() + ".\n" + arg(0), arg(0), Context.Empty); if (t != 0) l.addElement(x);
      }
      return new SetEnumValue(l, s.isNormalized(), e.cm);
    }
  }

  /** [x \in S |-> e]. TLC makes a function without a list first, and gives it one at once if S has one. Here the values are worked out in the frame. Without a list, or if somebody wants it that way, it is TLC's own object. */
  static final class Fcn extends Node {
    final Node set, body; final int at; Fcn(SemanticNode e, Scope s, Node x, Node b, int i) { super(e, s); set = x; body = b; at = i; }
    @Apart Value of(Frame f, int control) {
      Value s = get(set, f, control); OpApplNode e = (OpApplNode) expr; Env v = f.env;
      if (!(s instanceof Reducible) || EvalControl.isKeepLazy(control)) return new FcnLambdaValue(new FcnParams(e.getBdedQuantSymbolLists(), e.isBdedQuantATuple(), new Value[] {s}), arg(0), v.tool, f.context(scope), v.s0, v.s1, control, v.cm);
      Value[] l = new Value[s.size()], d = s instanceof IntervalValue ? null : new Value[l.length]; int i = 0; ValueEnumeration n = ((Reducible) s).elements(); Value x;
      while ((x = n.nextElement()) != null) { if (v.counts) v.count(); if (d != null) d[i] = x; f.set(at, x); l[i++] = get(body, f, control); }
      FcnRcdValue r = d == null ? new FcnRcdValue((IntervalValue) s, l, v.cm) : new FcnRcdValue(d, l, false, v.cm); r.normalize(); return r;
    }
  }

  /** Looks through a definition and gives each name its place. */
  private static final class Maker {
    private final Tool tool; private boolean still; private int within; /** How much stands in this definition that belongs to others. */ private int grown; int size; Maker(Tool t, boolean b) { tool = t; still = b; }
    Scope add(Scope s, SymbolNode n) { return add(s, n, null); }
    private Scope add(Scope s, SymbolNode n, Node d) { return new Scope(n, size++, s, d); }
    /** A name that TLC's chain has already. */ Scope there(Scope s, SymbolNode n) { return new Scope(n, size++, s); }
    /** Operators of a LET that have arguments. They can only be used inside of it, so whoever uses one has all names that it can see. */
    private final List<OpDefNode> locals = new ArrayList<>();
    private Node[] nodes(ExprOrOpArgNode[] l, Scope s) { Node[] r = new Node[l.length]; for (int i = 0; i < r.length; i++) r[i] = node(l[i], s); return r; }
    /** Bytes of Java's stack for the expression that is looked at, and for all around it in its definition. */
    private int around;
    Node node(SemanticNode e, Scope s) { int l = least(e); around += l; Node n = node1(e, s); around -= l; return n; }
    private Node node1(SemanticNode e, Scope s) {
      switch (e.getKind()) {
        case ASTConstants.NumeralKind: case ASTConstants.DecimalKind: case ASTConstants.StringKind: { Object v = e.getToolObject(tool.toolId); return v instanceof Value ? new Const(e, s, (Value) v) : new Other(e, s); }
        case ASTConstants.AtNodeKind: { Node n = name(e, EXCEPT_AT, s); return n != null ? n : new Other(e, s); }
        case ASTConstants.LabelKind: return new Same(e, s, node(((LabelNode) e).getBody(), s));
        case ASTConstants.OpApplKind: return appl((OpApplNode) e, s);
        case ASTConstants.SubstInKind: return instance(e, s, ((SubstInNode) e).getSubsts(), ((SubstInNode) e).getBody());
        case ASTConstants.APSubstInKind: return instance(e, s, ((APSubstInNode) e).getSubsts(), ((APSubstInNode) e).getBody());
        case ASTConstants.LetInKind: {
          List<Integer> at = new ArrayList<>(); Scope in = s;
          for (OpDefNode d : ((LetInNode) e).getLets()) if (d.getArity() == 0) { in = add(in, d, node(d.getBody(), in)); at.add(in.at); } else locals.add(d);
          int[] a = new int[at.size()]; for (int i = 0; i < a.length; i++) a[i] = at.get(i); return new Let(e, s, a, node(((LetInNode) e).getBody(), in));
        }
        default: return new Other(e, s);
      }
    }
    /** An instance with WITH, for a definition or for a theorem: what stands in place of a constant or a variable is like an argument, for the body and for all that it comes to. */
    private Node instance(SemanticNode e, Scope s, Subst[] l, SemanticNode body) {
      if (!still || within >= 8) return new Other(e, s); for (Scope i = s; i != null; i = i.next) if (i.op != null) return new Other(e, s); // TLC would look for the names of such an operator in here
      SymbolNode[] all = tool.needs().of(body); if (all == null) return new Other(e, s); Set<SymbolNode> needs = new HashSet<>(Arrays.asList(all)); List<Node> own = new ArrayList<>(); List<Integer> to = new ArrayList<>(); Scope in = s;
      for (Subst x : l) if (needs.contains(x.getOp())) {
        if (x.getOp().getArity() > 0 || !(x.getExpr() instanceof ExprNode)) return new Other(e, s); Node n = node(x.getExpr(), s);
        if (n instanceof Name) in = new Scope(x.getOp(), ((Name) n).at, in, ((Name) n).def); else { in = add(in, x.getOp()); own.add(n); to.add(in.at); }
      }
      if (in == null && l.length > 0) in = new Scope(null, -1, null, null); // TLC's chain has names in here, also if nobody needs them, and TLCEval looks whether there are any
      int[] at = new int[to.size()]; for (int i = 0; i < at.length; i++) at[i] = to.get(i); within++; Node b = node(body, in); within--; b = within(e, s, true, own, at, b, true); return b instanceof Const ? b : new Instance(e, s, b);
    }
    /** What a definition sees of the names at a place where it is used: only the constants and variables that instances around it have replaced. Null where it doesn't matter. */
    private static Scope outer(Scope s) { return s == null ? null : outer(s, null); }
    private static Scope outer(Scope s, Set<SymbolNode> had) {
      for (; s != null; s = s.next) if (s.name instanceof OpDeclNode) { if (had == null) had = Collections.newSetFromMap(new IdentityHashMap<>()); if (had.add(s.name)) return new Scope(s.name, s.at, outer(s.next, had), s.def); } return new Scope(null, -1, null, null);
    }
    private static Scope replaced(SymbolNode n, Scope s) { for (Scope i = s; i != null; i = i.next) if (i.name == n) return i; return null; }
    /** A body with at most so many expressions stands in its callers. */
    private static final int SMALL = 20;
    private static int count(SemanticNode e, int n) { return count(e, n, SMALL); }
    private static int count(SemanticNode e, int n, int most) {
      if (e == null) return n; if (++n > most) return n;
      switch (e.getKind()) {
        case ASTConstants.LabelKind: return count(((LabelNode) e).getBody(), n, most);
        case ASTConstants.LetInKind: for (OpDefNode d : ((LetInNode) e).getLets()) n = count(d.getBody(), n, most); return count(((LetInNode) e).getBody(), n, most);
        case ASTConstants.SubstInKind: for (Subst x : ((SubstInNode) e).getSubsts()) if (x.getExpr() instanceof ExprNode) n = count(x.getExpr(), n, most); return count(((SubstInNode) e).getBody(), n, most);
        case ASTConstants.APSubstInKind: for (Subst x : ((APSubstInNode) e).getSubsts()) if (x.getExpr() instanceof ExprNode) n = count(x.getExpr(), n, most); return count(((APSubstInNode) e).getBody(), n, most);
        case ASTConstants.OpApplKind: { OpApplNode a = (OpApplNode) e; if (a.getBdedQuantBounds() != null) for (ExprNode b : a.getBdedQuantBounds()) n = count(b, n, most); for (ExprOrOpArgNode x : a.getArgs()) { n = count(x, n, most); if (n > most) return n; } return n; }
        default: return n;
      }
    }
    private Node name(SemanticNode e, SymbolNode n, Scope s) { for (Scope i = s; i != null; i = i.next) if (i.name == n) return i.op != null ? null : new Name(e, s, i.at, i.def); return null; }
    /** The entry with the operator that somebody has put in for F(_), if `n` is such a name. */
    private static Scope put(SymbolNode n, Scope s) { for (Scope i = s; i != null; i = i.next) if (i.name == n) return i.op != null ? i : null; return null; }
    private static boolean lambda(SymbolNode n) { return n instanceof OpDefNode && n.getName().toString().equals("LAMBDA") && ((OpDefNode) n).getBody() != null; }
    /**
     * Whether a LAMBDA has a @ that belongs to an EXCEPT around it. All names have a symbol of their own, but there is only one for @. TLC looks for it where the LAMBDA is used, and there could be another EXCEPT.
     */
    private static boolean around(SemanticNode e) {
      if (e == null) return false;
      switch (e.getKind()) {
        case ASTConstants.AtNodeKind: return true;
        case ASTConstants.LabelKind: return around(((LabelNode) e).getBody());
        case ASTConstants.LetInKind: for (OpDefNode d : ((LetInNode) e).getLets()) if (around(d.getBody())) return true; return around(((LetInNode) e).getBody());
        case ASTConstants.OpApplKind: { OpApplNode a = (OpApplNode) e; if (a.getBdedQuantBounds() != null) for (ExprNode b : a.getBdedQuantBounds()) if (around(b)) return true; for (ExprOrOpArgNode x : a.getArgs()) if (around(x)) return true; return false; }
        case ASTConstants.OpArgKind: { SymbolNode n = ((OpArgNode) e).getOp(); return lambda(n) && around(((OpDefNode) n).getBody()); }
        case ASTConstants.NumeralKind: case ASTConstants.DecimalKind: case ASTConstants.StringKind: return false;
        default: return true;
      }
    }
    /** How much may stand in a caller of an operator that gets others, and of a LAMBDA. */
    private static final int HIGH = 60;
    /** A body in place of its call. `in`: the names that it can see besides its own. */
    private Node put(OpApplNode e, Scope s, FormalParamNode[] formals, SemanticNode body, Node[] l, Scope in, boolean calm) {
      List<Node> own = new ArrayList<>(); List<Integer> at = new ArrayList<>();
      for (int i = 0; i < l.length; i++) if (l[i] != null) { if (still && calm && l[i] instanceof Name) in = new Scope(formals[i], ((Name) l[i]).at, in, ((Name) l[i]).def); else { in = add(in, formals[i]); own.add(l[i]); at.add(in.at); } }
      int[] x = new int[at.size()]; for (int i = 0; i < x.length; i++) x[i] = at.get(i); within++; Node b = node(body, in); within--; return within(e, s, calm, own, x, b, still && calm);
    }
    /** If all arguments are names that both can share, nothing has to be done for the call, and the body stands in its place. */
    private static Node within(SemanticNode e, Scope s, boolean still, List<Node> own, int[] at, Node b, boolean shared) { return own.isEmpty() ? b : new Within(e, s, still, own.toArray(new Node[0]), at, b, shared); }
    /** The call of an operator that gets others, such as ConcatMap(seq, LAMBDA x : ...). It stands in its caller, and so does each LAMBDA wherever it is used. Null if that is not possible. */
    private Node high(OpApplNode e, Scope s, OpDefNode d, ExprOrOpArgNode[] a) {
      FormalParamNode[] p = d.getParams(); if (!still || !d.still || d.getInRecursive() || d.getBody() == null || p.length != a.length || within >= 6 || size > 120 || grown > 1000) return null; int n = count(d.getBody(), 0, HIGH); if (n > HIGH || around(d.getBody()) && !(d.getBody() instanceof OpApplNode)) return null;
      Scope in = s; boolean some = false; Node[] l = new Node[a.length];
      for (int i = 0; i < a.length; i++) {
        if (p[i].getArity() == 0) { if (!(a[i] instanceof ExprNode)) return null; continue; } if (!(a[i] instanceof OpArgNode)) return null; some = true;
        SymbolNode o = ((OpArgNode) a[i]).getOp(); Scope q = put(o, s), c = s; if (q != null) { o = q.op; c = q.in; } if (lambda(o)) { if (around(((OpDefNode) o).getBody())) return null; } else if (!(o instanceof OpDefNode)) return null;
        in = new Scope(p[i], -1, in, o, c, q != null ? q.value : tool.lookup(o, Context.Empty, false));
      }
      if (!some) return null; grown += n; for (int i = 0; i < a.length; i++) if (p[i].getArity() == 0) l[i] = node(a[i], s); return put(e, s, p, d.getBody(), l, in, true);
    }
    /** The values of these if they are constants that nobody can change, else null. */
    private static Value[] fixed(Node[] l) { Value[] v = new Value[l.length]; for (int i = 0; i < v.length; i++) if (l[i].slot != -2 || !firm(v[i] = l[i].fixed)) return null; return v; }
    /** The use of an operator of a LET. */
    private Node local(OpApplNode e, Scope s, OpDefNode d, ExprOrOpArgNode[] a) {
      FormalParamNode[] p = d.getParams(); if (a.length == 0 || p.length != a.length || d.getInRecursive() || within >= 6 || size > 120 || grown > 1000 || around(d.getBody())) return null; boolean mine = false; for (OpDefNode x : locals) mine |= x == d; if (!mine) return null;
      for (int i = 0; i < a.length; i++) if (p[i].getArity() > 0 || !(a[i] instanceof ExprNode)) return null; int n = count(d.getBody(), 0, HIGH); if (n > HIGH) return null; grown += n; return put(e, s, p, d.getBody(), nodes(a, s), s, still);
    }
    /** The call of a definition. Inside of an instance, it also gets what stands in place of the constants and variables that it needs. */
    private Node call(OpApplNode e, Scope s, Def q, Node[] l) {
      List<SymbolNode> more = null; for (Scope i = s; i != null; i = i.next) if (i.name instanceof OpDeclNode) { more = new ArrayList<>(); break; } if (more == null) return new Call(e, s, q, l, around, still);
      SymbolNode[] needs = still && q.still ? q.needs(tool) : null; if (needs == null) return new Other(e, s); for (SymbolNode n : needs) if (replaced(n, s) != null) more.add(n); Node[] all = Arrays.copyOf(l, l.length + more.size()); for (int i = l.length; i < all.length; i++) { Scope x = replaced(more.get(i - l.length), s); all[i] = new Name(e, s, x.at, x.def); }
      return new Call(e, s, q.with(more.toArray(NO_NAMES)), all, around, still);
    }
    /** Several names, or a tuple of them. Each set only sees the names from outside. */
    private Node several(OpApplNode e, Scope s, ExprOrOpArgNode a, int op) {
      FormalParamNode[][] l = e.getBdedQuantSymbolLists(); boolean[] tuple = e.isBdedQuantATuple(); ExprNode[] b = e.getBdedQuantBounds(); Node[] sets = nodes(b, s); Scope in = s; List<int[]> at = new ArrayList<>(); List<FormalParamNode[]> t = new ArrayList<>();
      for (int i = 0; i < l.length; i++) { int[] p = new int[l[i].length]; for (int j = 0; j < p.length; j++) { in = add(in, l[i][j]); p[j] = in.at; } if (tuple[i]) { at.add(p); t.add(l[i]); } else for (int k : p) { at.add(new int[] {k}); t.add(null); } }
      Node body = node(a, in); return op == OPCODE_sso ? l.length == 1 && tuple[0] ? new Tuples(e, s, sets[0], body, at.get(0)) : new Other(e, s) : new Several(e, s, sets, body, op, b, at.toArray(new int[0][]), t.toArray(new FormalParamNode[0][]));
    }
    /** Whether this is a variable, or made of tuples of variables: they come into `l` in their order. A name that somebody around it has given a value is none. */
    private boolean variables(SemanticNode e, Scope s, List<UniqueString> l, int deep) {
      if (!(e instanceof OpApplNode) || deep > 9) return false; OpApplNode a = (OpApplNode) e; SymbolNode n = a.getOperator(); int op = BuiltInOPs.getOpCode(n.getName()); if (op == OPCODE_tup) { for (ExprOrOpArgNode x : a.getArgs()) if (!variables(x, s, l, deep + 1)) return false; return true; }
      if (op != 0 || a.getArgs().length > 0) return false; for (Scope i = s; i != null; i = i.next) if (i.name == n) return false; Object v = tool.lookup(n, Context.Empty, false);
      if (n.getKind() == ASTConstants.VariableDeclKind) { if (v != n) return false; l.add(n.getName()); return true; }
      return v instanceof OpDefNode && BuiltInOPs.getOpCode(((OpDefNode) v).getName()) == 0 && ((OpDefNode) v).getParams().length == 0 && variables(((OpDefNode) v).getBody(), null, l, deep + 1);
    }
    /** The same with the answers that it has kept, if that is possible. */
    private Node kept(Node n, Scope s, Def q, Node[] l) {
      if (!still || !q.still || n instanceof Const || !Kept.simple(l)) return n; SymbolNode[] needs = q.needs(tool); if (needs == null) return n; List<SymbolNode> more = new ArrayList<>(); List<Node> all = new ArrayList<>(Arrays.asList(l));
      for (SymbolNode x : needs) { Scope i = replaced(x, s); if (i != null) { if (i.op != null) return n; more.add(x); all.add(new Name(n.expr, s, i.at, i.def)); } } Def d = q.with(more.toArray(NO_NAMES)); return all.size() > 0 && all.size() <= 12 && d.keeps(tool) ? new Kept(n, d, all.toArray(new Node[0]), around) : n;
    }
    /** The use of a definition whose arguments are all expressions. A small one stands in its place. */
    private Node use(OpApplNode e, Scope s, Def q, ExprOrOpArgNode[] a) { Node[] l = nodes(a, s); return kept(use(e, s, q, l), s, q, l); }
    private Node use(OpApplNode e, Scope s, Def q, Node[] l) {
      int n1 = count(q.text, 0); if (within >= 4 || size > 60 || n1 > SMALL || grown + n1 > 400) return call(e, s, q, l); grown += n1;
      boolean shared = still && q.still, before = still; Scope in = outer(s); List<Node> own = new ArrayList<>(); List<Integer> at = new ArrayList<>();
      for (int i = 0; i < l.length; i++) if (shared && l[i] instanceof Name) in = new Scope(q.formals[i], ((Name) l[i]).at, in, ((Name) l[i]).def); else { in = add(in, q.formals[i]); own.add(l[i]); at.add(in.at); }
      int[] x = new int[at.size()]; for (int i = 0; i < x.length; i++) x[i] = at.get(i); within++; still = q.still; Node b = node(q.text, in); still = before; within--; return within(e, s, q.still, own, x, b, shared);
    }
    private Node appl(OpApplNode e, Scope s) {
      SymbolNode n = e.getOperator(); ExprOrOpArgNode[] a = e.getArgs(); int op = BuiltInOPs.getOpCode(n.getName()); if (e.getToolObject(Once.ID) != null) return new Other(e, s);
      if (op == 0) {
        if (a.length == 0) { Node x = name(e, n, s); if (x != null) return x; }
        Scope put = put(n, s); if (put == null) { for (Scope i = s; i != null; i = i.next) if (i.name == n) return new Other(e, s); } else {
          n = put.op; for (ExprOrOpArgNode x : a) if (!(x instanceof ExprNode)) return new Other(e, s);
          if (lambda(n)) { OpDefNode d = (OpDefNode) n; int k = count(d.getBody(), 0, HIGH); if (k > HIGH || within >= 8 || size > 120 || grown > 1000 || d.getParams().length != a.length) return new Other(e, s); for (FormalParamNode p : d.getParams()) if (p.getArity() > 0) return new Other(e, s); grown += k; return put(e, s, d.getParams(), d.getBody(), nodes(a, s), put.in, true); }
        }
        if (n.getKind() == ASTConstants.VariableDeclKind) return a.length == 0 && tool.lookup(n, Context.Empty, false) == n ? new Var(e, s, n.getName()) : new Other(e, s);
        Object v = tool.lookup(n, Context.Empty, false);
        if (v instanceof OpDefNode) {
          OpDefNode d = (OpDefNode) v; if (a.length == 0) { Value k = tool.steady(n); if (k != null) return new Const(e, s, k); }
          op = BuiltInOPs.getOpCode(d.getName()); if (op == 0) { for (ExprOrOpArgNode x : a) if (x instanceof OpArgNode) { Node h = high(e, s, d, a); return h != null ? h : new Other(e, s); } Def q = tool.quick(d); if (q == null) { Node h = local(e, s, d, a); return h != null ? h : new Other(e, s); } if (q.own != a.length) return new Other(e, s); for (ExprOrOpArgNode x : a) if (!(x instanceof ExprNode)) return new Other(e, s); 
            return use(e, s, q, a);
          }
        } else if (v instanceof ThmOrAssumpDefNode) {
          for (ExprOrOpArgNode x : a) if (!(x instanceof ExprNode)) return new Other(e, s); Def q = tool.quick((SymbolNode) v); return q == null || q.own != a.length ? new Other(e, s) : use(e, s, q, a);
        } else if (v instanceof MethodValue) {
          if (still && a.length == 2 && a[0] instanceof ExprNode && a[1] instanceof OpArgNode && QuietTool.method(v).equals("tlc2.module.Sequences.SelectSeq")) {
            SymbolNode o = ((OpArgNode) a[1]).getOp(); Scope q = put(o, s), in = s; if (q != null) { o = q.op; in = q.in; } if (!(o instanceof OpDefNode) || BuiltInOPs.getOpCode(o.getName()) != 0 || tool.lookup(o, Context.Empty, false) != o) return new Other(e, s); OpDefNode d = (OpDefNode) o; // LAMBDA x : 1 is the number 1 for TLC, and SelectSeq says so
            if (!lambda(o)) { Def m = tool.quick(d); if (m == null || !m.still || within >= 6 || tool.rings().itself(d)) return new Other(e, s); in = s == null ? new Scope(null, -1, null, null) : outer(s); }
            if (d.getParams().length != 1 || d.getParams()[0].getArity() > 0 || around(d.getBody()) || count(d.getBody(), 0, HIGH) > HIGH) return new Other(e, s); Node x = node(a[0], s); grown += count(d.getBody(), 0, HIGH); in = add(in, d.getParams()[0]); within++; Node b = node(d.getBody(), in); within--; return new Asking(e, s, (MethodValue) v, x, d, in.at, b);
          }
          for (ExprOrOpArgNode x : a) if (!(x instanceof ExprNode)) return new Other(e, s); return a.length == 0 ? new Other(e, s) : new Java(e, s, (MethodValue) v, nodes(a, s), Java.kind((MethodValue) v)); }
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
        case OPCODE_tup: { Node[] l = nodes(a, s); Value[] v = fixed(l); return v != null ? new Const(e, s, new TupleValue(v)) : new Tup(e, s, l); }
        case OPCODE_se: return new Enum(e, s, nodes(a, s));
        case OPCODE_domain: return new Domain(e, s, node(a[0], s));
        case OPCODE_cup: case OPCODE_cap: case OPCODE_setdiff: case OPCODE_union: return new Sets(e, s, nodes(a, s), op);
        case OPCODE_subseteq: return new Part(e, s, nodes(a, s));
        case OPCODE_sof: case OPCODE_cp: return new Product(e, s, nodes(a, s), op, null);
        case OPCODE_sor: {
          UniqueString[] l = new UniqueString[a.length]; Node[] x = new Node[a.length];
          for (int i = 0; i < a.length; i++) { ExprOrOpArgNode[] p = ((OpApplNode) a[i]).getArgs(); Object v = p[0].getToolObject(tool.toolId); if (!(v instanceof StringValue)) return new Other(e, s); l[i] = ((StringValue) v).getVal(); x[i] = node(p[1], s); } return new Product(e, s, x, op, l);
        }
        case OPCODE_prime: { List<UniqueString> l = new ArrayList<>(); return variables(a[0], s, l, 0) && l.size() == 1 && !(a[0] instanceof OpApplNode && BuiltInOPs.getOpCode(((OpApplNode) a[0]).getOperator().getName()) != 0) && ((OpApplNode) a[0]).getOperator().getKind() == ASTConstants.VariableDeclKind ? new Primed(e, s, l.get(0)) : new Other(e, s); }
        case OPCODE_unchanged: { List<UniqueString> l = new ArrayList<>(); return variables(a[0], s, l, 0) ? new Unchanged(e, s, l) : new Other(e, s); }
        case OPCODE_bc: {
          FormalParamNode[][] l = e.getBdedQuantSymbolLists(); if (l.length != 1 || l[0].length != 1 || e.isBdedQuantATuple()[0]) return new Other(e, s);
          Node set = node(e.getBdedQuantBounds()[0], s); Scope in = add(s, l[0][0]); return new Choose(e, s, set, node(a[0], in), in.at);
        }
        case OPCODE_exc: {
          int n1 = a.length - 1; Node[][] p = new Node[n1][]; Node[] t = new Node[n1]; int[] at = new int[n1];
          for (int i = 0; i < n1; i++) { ExprOrOpArgNode[] x = ((OpApplNode) a[i + 1]).getArgs(); p[i] = nodes(((OpApplNode) x[0]).getArgs(), s); Scope in = add(s, EXCEPT_AT); at[i] = in.at; t[i] = node(x[1], in); } return new Except(e, s, node(a[0], s), p, t, at);
        }
        case OPCODE_fc: case OPCODE_nrfs: {
          FormalParamNode[][] l = e.getBdedQuantSymbolLists(); if (l.length != 1 || l[0].length != 1 || e.isBdedQuantATuple()[0]) return new Other(e, s);
          Node set = node(e.getBdedQuantBounds()[0], s); Scope in = add(s, l[0][0]); return new Fcn(e, s, set, node(a[0], in), in.at);
        }
        case OPCODE_be: case OPCODE_bf: case OPCODE_soa: case OPCODE_sso: {
          FormalParamNode[][] l = e.getBdedQuantSymbolLists(); if (l.length != 1 || l[0].length != 1 || e.isBdedQuantATuple()[0]) return several(e, s, a[0], op);
          Node set = node(e.getBdedQuantBounds()[0], s); Scope in = add(s, l[0][0]); return new Each(e, s, set, node(a[0], in), in.at, op, e.getBdedQuantBounds()[0]);
        }
        default: return new Other(e, s);
      }
    }
  }
}
