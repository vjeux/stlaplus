package stla.spec;

import java.util.*;
import tla2sany.semantic.*;
import tlc2.tool.*;
import tlc2.tool.impl.Tool;
import tlc2.util.Vect;
import tlc2.value.impl.*;
import util.UniqueString;

/**
 * The initial states, by code. TLC begins with them itself. After the first ones this class looks whether code can make all of them, in TLC's order; the ones that TLC has made come first again. The states are handed
 * over when the last one is there. If anything on the way is not certain, nothing has happened, and TLC goes on where it was.
 *
 * The code has the parts of the predicate, in TLC's order: `x \in S` and `x = e` for a variable without a value are loops of this class, and everything between them is a test in machine code on the words of the
 * variables that have a value. Sets are worked out by TLC, once more than it does. So this is only for predicates where nobody notices that ({@link Pure}).
 */
public final class Start {
  /** So many initial states come from TLC. */
  private static final int SOME = Integer.getInteger("stla.compile.start", 5 * Integer.getInteger("stla.compile.after", 200));
  /** Ends TLC's own way through the predicate: all states are there. */
  public static final class Done extends RuntimeException { Done() { super("done", null, false, false); } }
  /** The code can't do it. */
  private static final class Late extends RuntimeException { Late(String why) { super(why, null, false, false); } }
  /** What TLC does with initial states. */
  public interface To {
    /** A state that is inside of the constraints and new to the code. The invariants and the implied initial predicates hold. */
    void put(TLCState s, long fp);
    /** Whether there can be a store that takes all states. */
    boolean direct();
    /** So many more were generated. */
    void count(long n);
    /** Gives all states to the store, if there can be one. False if TLC has to get them, one by one. */
    boolean store(Start s);
    /** Whether TLC has to make them itself if there is no store. With temporal properties it may fail at one of them, and nobody knows that before. */
    boolean only();
  }

  private final Tool tool; private final Engine engine; private final Compiler comp; private int vars; private Shape[] shapes; private V[] old; private int[] from; private Action action; private boolean off;
  private Start(Tool t) { tool = t; engine = new Engine(t); comp = engine.comp; }
  /** Null if TLC has to do it. */
  public static Start of(ITool t, tlc2.util.IStateWriter w) {
    if (SOME <= 0 || !(t instanceof Tool) || !Run.can((Tool) t, w) || ((Tool) t).getViewSpec() != null || ((Tool) t).hasSymmetry() || !(TLCState.Empty instanceof TLCStateMut)) return null;
    Tool tool = (Tool) t; Pure p = new Pure(tool); Vect<Action> init = tool.getInitStateSpec(); if (init.size() == 0) return null;
    boolean ok = true; for (int i = 0; i < init.size(); i++) ok &= pure(p, init.elementAt(i));
    for (ExprNode x : tool.getModelConstraints()) ok &= p.of(x); for (Action x : tool.getInvariants()) ok &= pure(p, x); for (Action x : tool.getImpliedInits()) ok &= pure(p, x);
    if (!ok) { why("somebody could notice how often it is evaluated"); return null; }
    return new Start(tool);
  }
  private static boolean pure(Pure p, Action a) { return p.of(a.pred) && p.all(a.con); }

  /** A new state that TLC has made; its fingerprint is there, so its values are sorted. */
  public void learn(TLCState s, long fp) {
    if (expect != null) { if (at < expect.length && expect[at] == fp && s.getAction() == action) at++; else throw new IllegalStateException("initial state " + (at + 1) + " of the code is another one than\n" + s); return; }
    if (off) return;
    if (action != null && s.getAction() != action) off = true;
    if (one == null) one = s; action = s.getAction(); print[prints++] = fp; if (prints == print.length) print = Arrays.copyOf(print, prints * 2);
    try { engine.learn(s); } catch (Terms.Full | Code.Ask e) { off = true; }
  }
  private long[] print = new long[64]; private int prints;
  /** The first one. */
  private TLCState one;
  /** For tests: what the code says, while TLC does all of it itself. */
  private static final boolean CHECK = Run.MACHINE == 2 && !Boolean.getBoolean("stla.compile.start.give");
  private long[] expect; private int at; private long generated;
  /** TLC has generated `n` states. If the code can make all others, `to` gets them, and TLC's own way has to end. */
  public void after(long n, To to) {
    if (n != SOME || off) return;
    off = true; int o = Hush.stop(); try { if (!make(n, to)) return; } finally { Hush.back(o); }
    if (!CHECK) throw new Done();
  }
  /** For tests: TLC has come to its end. */
  public void end(long n) { if (expect != null && (at != expect.length || n != generated)) throw new IllegalStateException("the code has " + generated + " initial states, " + expect.length + " of them new; TLC " + n + " and " + at); }

  private boolean make(long n, To to) {
    int o = Run.doing(Run.START); try {
      if (engine.shapes == null) return false;
      Vect<Action> init = tool.getInitStateSpec(); vars = engine.shapes.length; shapes = engine.shapes.clone();
      looking = true; plan(init); looking = false; behind = new IdentityHashMap<>(); engine.take(shapes); engine.look(one); old = engine.old; shapes = engine.shapes; from = new int[vars + 1]; from[0] = 1; for (int i = 0; i < vars; i++) from[i + 1] = from[i] + shapes[i].words();
      for (Shape s : shapes) if (s.holds()) throw new Late("a value without a number");
      try { states(plan(init)); } catch (Late e) {
        if (wide < 0 || shapes[wide].kind == Shape.ANY) throw e; why(e.getMessage() + ", once more with numbers for the values of " + TLCState.Empty.getVars()[wide].getName());
        Shape[] l = shapes.clone(); l[wide] = new Shape(Shape.ANY); reset(); engine.take(l); old = engine.old; shapes = engine.shapes; for (int i = 0; i < vars; i++) from[i + 1] = from[i] + shapes[i].words();
        states(plan(init));
      }
      return give(n, to);
    } catch (RuntimeException | StackOverflowError | OutOfMemoryError e) { if (e instanceof IllegalStateException && Run.MACHINE == 2) throw e; Run.mine(e); why(e.toString()); return false; }
    finally { Run.doing(o); for (long[] x : free) Machine.free(x[0], x[1]); free.clear(); if (!given) { rows = null; table = null; if (expect == null) engine.drop(); } }
  }
  /** The variable for which the code had a value without a place. */
  private int wide = -1;
  private void reset() { wide = -1; behind = new IdentityHashMap<>(); plans = 0; made = 0; size = 0; pack = null; first = new ArrayList<>(); rows = new long[16][]; table = new long[1 << 16]; shift = 64 - 16; for (long[] x : free) Machine.free(x[0], x[1]); free.clear(); }
  private static void why(String s) { if (Boolean.getBoolean("stla.compile.why")) System.err.println("initial states: " + s); }
  private boolean give(long n, To to) {
    why(made + " by code, " + size + " of them new");
    Print p = engine.print(); long[] u = new long[from[vars]], fp = new long[size]; int sure = CHECK || !to.direct() ? size : Math.min(size, prints); UniqueString[] names = new UniqueString[vars]; for (int i = 0; i < vars; i++) names[i] = TLCState.Empty.getVars()[i].getName();
    for (int k = 0; k < sure; k++) { row(k, u); fp[k] = p.of(u, 1, engine.kept); if (k < prints && fp[k] != print[k]) { if (Run.MACHINE == 2) throw new IllegalStateException("initial state " + (k + 1) + " is another one"); throw new Late("another state than TLC's"); } }
    if (size < prints || made < n) { if (Run.MACHINE == 2) throw new IllegalStateException("fewer initial states than TLC has"); return false; }
    if (CHECK) { expect = fp; at = prints; generated = made; return true; }
    if (to.store(this)) { to.count(made - n); Run.begun = size; return given = true; }
    if (to.only()) throw new Late("only the store may have them");
    for (int k = sure; k < size; k++) { row(k, u); fp[k] = p.of(u, 1, engine.kept); }
    for (int k = prints; k < size; k++) {
      row(k, u); TLCState t = TLCState.Empty.createEmpty(); int[] at = {1}; for (int i = 0; i < vars; i++) t.bind(names[i], engine.pool.read(old[i], u, at, engine.kept));
      to.put(t.copy().setAction(action), fp[k]);
    }
    to.count(made - n); Run.begun = size; return true;
  }
  /** The store has the rows. */
  private boolean given;
  Engine engine() { return engine; } Pack pack() { return pack; } long[][] rows() { return rows; } long[] table() { return table; } int shift() { return shift; } int size() { return size; }
  /** So many of the first ones are in TLC's queue, its set of fingerprints and its file. */
  int known() { return prints; }
  private void row(int k, long[] u) { pack.unpack(rows[k >> BITS], (k & PART - 1) * pack.total, u, 1); }

  // ---------------------------------------------------------------- the plan

  /** A step: a loop over the members of a set for a variable, one value for it, or a test. `next`: what comes behind it. */
  private static abstract class Step { Step next; abstract void run(Start s); }
  private final List<long[]> free = new ArrayList<>(); private long[] regs = new long[0], now, out = new long[64]; private final long[] none = new long[2]; private long made;
  /** The first time through the predicate: only the forms of the sets count. */
  private boolean looking;
  private Step plan(Vect<Action> init) {
    nth = 0;
    Compiler.Rest r = null; for (int i = init.size() - 1; i > 0; i--) { Action a = init.elementAt(i); r = new Compiler.Rest(a.pred, comp.scope(a.con), r, 0); }
    return plan(init.elementAt(0).pred, r, comp.scope(init.elementAt(0).con), new V[vars], 0);
  }

  /** Several ways: TLC goes through all of them, one after the other. */
  private static final class Ways extends Step { final List<Step> l; Ways(List<Step> l) { this.l = l; } @Override void run(Start s) { for (Step x : l) x.run(s); } }
  /** TLC goes one of two ways. */
  private static final class If extends Step { final long at; final Code c; final Step yes, no; If(long at, Code c, Step yes, Step no) { this.at = at; this.c = c; this.yes = yes; this.no = no; }
    @Override void run(Start s) { System.arraycopy(s.now, 0, s.regs, 0, s.now.length); int k = Machine.go(at, s.regs, s.none, s.engine.terms, c); if (k != 1) throw new Late("a test that asks"); (s.regs[0] != 0 ? yes : no).run(s); } }
  private static final class Test extends Step { final long at; final Code c; Test(long at, Code c) { this.at = at; this.c = c; }
    @Override void run(Start s) { System.arraycopy(s.now, 0, s.regs, 0, s.now.length); int k = Machine.go(at, s.regs, s.none, s.engine.terms, c); if (k != 1) throw new Late("a test that asks"); if (s.regs[0] != 0) next.run(s); } }
  /** `x = e` or `x \in S` for a variable without a value. The values as words, in TLC's order; if they do not depend on the state, they are made once. */
  private static final class Each extends Step { final int x; final long[][] all; Each(int x, long[][] all) { this.x = x; this.all = all; }
    @Override void run(Start s) { int f = s.from[x]; for (long[] w : all) { System.arraycopy(w, 0, s.now, f, w.length); next.run(s); } } }
  /** A function or record whose parts are chosen one by one; the last one goes fastest. */
  private static final class Parts extends Step { final int[] at; final long[][][] of; Parts(int[] at, long[][][] of) { this.at = at; this.of = of; }
    @Override void run(Start s) { part(s, 0); }
    private void part(Start s, int i) { if (i == at.length) { next.run(s); return; } long[] n = s.now; int f = at[i]; for (long[] w : of[i]) { System.arraycopy(w, 0, n, f, w.length); part(s, i + 1); } } }
  /** One value, by code. */
  private static final class One extends Step { final int x; final long at; final Code c; One(int x, long at, Code c) { this.x = x; this.at = at; this.c = c; }
    @Override void run(Start s) { System.arraycopy(s.now, 0, s.regs, 0, s.now.length); s.out[0] = 2; s.out[1] = s.out.length; int k = Machine.go(at, s.regs, s.out, s.engine.terms, c); if (k != 1) { s.wide = x; throw new Late("a value that asks"); } System.arraycopy(s.out, 3, s.now, s.from[x], s.from[x + 1] - s.from[x]); next.run(s); } }
  private final class End extends Step { @Override void run(Start s) { state(); } }

  private Step end = new End();

  /** The steps for what is left of the conjunction. `have` has the variables that have a value. */
  private Step plan(SemanticNode pred, Compiler.Rest rest, Compiler.Scope c, V[] have, int deep) {
    if (deep > 300) throw new Late("too deep");
    switch (pred.getKind()) {
      case ASTConstants.LetInKind: return plan(((LetInNode) pred).getBody(), rest, comp.lets((LetInNode) pred, c), have, deep + 1);
      case ASTConstants.SubstInKind: return plan(((SubstInNode) pred).getBody(), rest, comp.subst(((SubstInNode) pred).getSubsts(), c), have, deep + 1);
      case ASTConstants.LabelKind: return plan(((LabelNode) pred).getBody(), rest, c, have, deep + 1);
      case ASTConstants.OpApplKind: break;
      default: throw new Late("a predicate of kind " + pred.getKind());
    }
    OpApplNode e = (OpApplNode) pred; ExprOrOpArgNode[] args = e.getArgs(); int op = BuiltInOPs.getOpCode(e.getOperator().getName());
    if (op == 0) {
      Object v; try { v = comp.lookup(e.getOperator(), c); } catch (Code.Ask x) { throw new Late(x.getMessage()); }
      if (v instanceof OpDefNode) { OpDefNode d = (OpDefNode) v; op = BuiltInOPs.getOpCode(d.getName()); if (op == 0) { if (d.getInRecursive()) throw new Late("a recursive predicate"); return plan(d.getBody(), rest, comp.call(d, args, c), have, deep + 1); } }
      else if (v instanceof Compiler.Lazy) { comp.use((Compiler.Lazy) v, true); return plan(((Compiler.Lazy) v).expr, rest, ((Compiler.Lazy) v).scope, have, deep + 1); }
      else return test(e, rest, c, have, deep);
    }
    switch (op) {
      case ToolGlobals.OPCODE_cl: case ToolGlobals.OPCODE_land: { Compiler.Rest r = rest; for (int i = args.length - 1; i > 0; i--) r = new Compiler.Rest(args[i], c, r, 0); return plan(args[0], r, c, have, deep + 1); }
      case ToolGlobals.OPCODE_dl: case ToolGlobals.OPCODE_lor: { List<Step> l = new ArrayList<>(); for (ExprOrOpArgNode a : args) l.add(plan(a, rest, c, have, deep + 1)); return new Ways(l); }
      case ToolGlobals.OPCODE_nop: return plan(args[0], rest, c, have, deep + 1);
      case ToolGlobals.OPCODE_eq: case ToolGlobals.OPCODE_in: {
        int x = comp.variable(args[0], c); if (x < 0 || have[x] != null) return test(e, rest, c, have, deep);
        V[] then = have.clone(); then[x] = looking ? new V.Int(0) : old[x]; if (op == ToolGlobals.OPCODE_in) return each(x, args[1], c, have, then, rest, deep);
        Step s = looking ? new Ways(null) : one(x, args[1], c, have); s.next = go(rest, then, deep); return s;
      }
      // For these, TLC looks into the parts with what is left behind them: also if they give no variable a value, a state can come from several parts, and then it comes several times.
      case ToolGlobals.OPCODE_implies: return either(args[0], c, have, () -> plan(args[1], rest, c, have, deep + 1), () -> go(rest, have, deep + 1));
      case ToolGlobals.OPCODE_ite: return either(args[0], c, have, () -> plan(args[1], rest, c, have, deep + 1), () -> plan(args[2], rest, c, have, deep + 1));
      case ToolGlobals.OPCODE_case: return cases(args, 0, null, rest, c, have, deep);
      case ToolGlobals.OPCODE_be: { List<Step> l = new ArrayList<>(); for (Compiler.Scope k : scopes(e, c)) l.add(plan(args[0], rest, k, have, deep + 1)); return new Ways(l); }
      case ToolGlobals.OPCODE_bf: { List<Compiler.Scope> l = scopes(e, c); if (l.isEmpty()) return go(rest, have, deep + 1); Compiler.Rest r = rest; for (int i = 1; i < l.size(); i++) r = new Compiler.Rest(args[0], l.get(i), r, 0); return plan(args[0], r, l.get(0), have, deep + 1); }
      case ToolGlobals.OPCODE_fa: case ToolGlobals.OPCODE_subseteq: throw new Late("operator " + op + " as an initial predicate");
      default: return test(e, rest, c, have, deep);
    }
  }
  private interface Way { Step get(); }
  private Step either(SemanticNode e, Compiler.Scope c, V[] have, Way yes, Way no) {
    if (looking) { yes.get(); return no.get(); }
    Code k = engine.check(old, from[vars], () -> comp.result(comp.truth(e, c, have, null))); if (Code.always(k.all)) throw new Late("a test that always asks: " + k.reasons);
    return new If(load(k), k, yes.get(), no.get());
  }
  private Step cases(ExprOrOpArgNode[] args, int i, ExprOrOpArgNode other, Compiler.Rest rest, Compiler.Scope c, V[] have, int deep) {
    if (i == args.length) { if (other == null) throw new Late("CASE without a true condition"); return plan(other, rest, c, have, deep + 1); }
    ExprOrOpArgNode[] p = ((OpApplNode) args[i]).getArgs(); if (p[0] == null) return cases(args, i + 1, p[1], rest, c, have, deep + 1);
    return either(p[0], c, have, () -> plan(p[1], rest, c, have, deep + 1), () -> cases(args, i + 1, other, rest, c, have, deep + 1));
  }
  /** The names of a quantifier with their values, where these do not depend on the state. */
  private List<Compiler.Scope> scopes(OpApplNode e, Compiler.Scope c) {
    List<Compiler.Scope> l = new ArrayList<>(); V[] none = new V[vars]; Code k = engine.code(none, 1, () -> { l.clear(); l.addAll(comp.bindings(e, c, none)); });
    if (Code.always(k.all)) throw new Late("a quantifier over a set that depends on the state: " + k.reasons); if (l.size() > 1000) throw new Late("many bindings");
    // Only a value may go from here into the code of the steps: a register has something else there.
    for (Compiler.Scope s : l) for (Compiler.Scope t = s; t != c; t = t.next) if (t.value instanceof V && !(t.value instanceof V.Known || t.value instanceof V.Other)) throw new Late("a quantifier over a set that only code works out"); return l;
  }
  private int plans; private Map<Compiler.Rest, Map<Long, Step>> behind = new IdentityHashMap<>();
  private Map<Long, Step> made(Compiler.Rest r) { return behind.computeIfAbsent(r, x -> new HashMap<>()); }
  private static boolean full(V[] have) { for (V v : have) if (v == null) return false; return true; }
  private Step go(Compiler.Rest rest, V[] have, int deep) {
    if (rest == null) { if (!full(have)) throw new Late("a variable without a value"); return end; }
    // As soon as all variables have a value, TLC takes the rest for its truth: one test.
    if (full(have)) return truth(rest, have);
    // Where two ways meet again, what comes behind is there already.
    long mask = 0; for (int i = 0; i < vars; i++) if (have[i] != null) mask |= 1L << i; if (vars > 63) return plan(rest.pred, rest.next, rest.scope, have, deep + 1);
    Map<Long, Step> m = made(rest); Step s = m.get(mask); if (s == null) { if (++plans > 3000) throw new Late("a long predicate"); m.put(mask, s = plan(rest.pred, rest.next, rest.scope, have, deep + 1)); } return s;
  }
  /** A predicate that gives no variable a value. */
  private Step test(SemanticNode e, Compiler.Rest rest, Compiler.Scope c, V[] have, int deep) { Step s = code(() -> comp.truth(e, c, have, null)); s.next = go(rest, have, deep); return s; }
  private Step truth(Compiler.Rest rest, V[] have) {
    Map<Long, Step> m = made(rest); Step t = m.get(-1L); if (t != null) return t; if (++plans > 3000) throw new Late("a long predicate");
    Step s = code(() -> { int k = comp.code.constant(1); for (Compiler.Rest r = rest; r != null; r = r.next) { Compiler.Rest q = r; k = comp.lazily(k, () -> comp.truth(q.pred, q.scope, have, null), 0); } return k; }); s.next = end; m.put(-1L, s); return s;
  }
  private Step code(Compiler.Reg r) { if (looking) return new Ways(null); Code c = engine.check(old, from[vars], () -> comp.result(r.get())); if (Code.always(c.all)) throw new Late("a test that always asks: " + c.reasons); return new Test(load(c), c); }
  private long load(Code c) { Clean.drop(c); Mach m = new Mach(c, false); long at = Machine.code(m.code()); if (at == 0) throw new Late("no machine code"); free.add(new long[] {at, m.n}); int n = Math.max(m.slots, from[vars]) + 1; if (regs.length < n) regs = new long[n]; if (out.length < m.most + 4) out = new long[m.most + 4]; return at; }

  private Step one(int x, SemanticNode e, Compiler.Scope c, V[] have) {
    Code k = engine.code(old, from[vars], () -> {
      V v = comp.eval(e, c, have, null); if (!(old[x] instanceof V.Any) && v instanceof V.Any) v = engine.forms.open(comp.code, ((V.Any) v).r, shapes[x]); else if (old[x] instanceof V.Any && !(v instanceof V.Any)) v = new V.Any(engine.forms.close(comp.code, v));
      Fit f = Fit.of(new V[] {v}, new Shape[] {shapes[x]}, engine.kept); if (f == null) throw new Code.Ask("a value of another form");
      List<Integer> r = V2.registers(v, new ArrayList<>()); V[] l = new V[shapes[x].words()]; Code q = comp.code;
      for (Fit.Step s : f.steps()) switch (s.kind) {
        case Fit.CONST: l[s.to] = new V.Int(q.constant(s.k)); break;
        case Fit.COPY: l[s.to] = new V.Int(r.get(s.from)); break;
        case Fit.LIMIT: q.need(q.not(q.or(q.op(Code.LT, r.get(s.from), q.constant(s.least)), q.op(Code.LT, q.constant(s.limit), r.get(s.from)))), "a number out of its range"); break;
        case Fit.MAP: { int b = q.constant(0); for (int i = 0; i < s.map.length; i++) { int one = q.op(Code.AND, q.op(Code.SHR, r.get(s.from), q.constant(i)), q.constant(1)); if (s.map[i] < 0) q.need(q.not(one), "a member that has no place"); else b = q.op(Code.OR, b, q.op(Code.SHL, one, q.constant(s.map[i]))); } l[s.to] = new V.Int(b); break; }
        default: throw new Code.Ask("a value of another form");
      }
      Code.Ins i = new Code.Ins(Code.EMIT, 0, 0, 0, 0, 0); i.state = l; q.add(i);
    });
    if (Code.always(k.all)) { wide = x; throw new Late("a value that always asks: " + k.reasons); } return new One(x, load(k), k);
  }

  /** `x \in S` */
  private Step each(int x, SemanticNode e, Compiler.Scope c, V[] have, V[] then, Compiler.Rest rest, int deep) {
    // Through names to the set itself. For {y \in T : p}, x goes through T, and p is a test: it is the same as long as p can be worked out for all of T.
    while (true) {
      if (e instanceof LabelNode) { e = ((LabelNode) e).getBody(); continue; }
      if (e instanceof LetInNode) { c = comp.lets((LetInNode) e, c); e = ((LetInNode) e).getBody(); continue; }
      if (e instanceof SubstInNode) { c = comp.subst(((SubstInNode) e).getSubsts(), c); e = ((SubstInNode) e).getBody(); continue; }
      if (!(e instanceof OpApplNode) || BuiltInOPs.getOpCode(((OpApplNode) e).getOperator().getName()) != 0) break;
      Object v = comp.lookup(((OpApplNode) e).getOperator(), c);
      if (v instanceof Compiler.Lazy) { c = ((Compiler.Lazy) v).scope; e = ((Compiler.Lazy) v).expr; continue; }
      if (v instanceof OpDefNode && BuiltInOPs.getOpCode(((OpDefNode) v).getName()) == 0 && !((OpDefNode) v).getInRecursive()) { c = comp.call((OpDefNode) v, ((OpApplNode) e).getArgs(), c); e = ((OpDefNode) v).getBody(); continue; }
      break;
    }
    if (e instanceof OpApplNode && BuiltInOPs.getOpCode(((OpApplNode) e).getOperator().getName()) == ToolGlobals.OPCODE_sso && !((OpApplNode) e).isBdedQuantATuple()[0]) {
      OpApplNode f = (OpApplNode) e; List<Value> l = sieve(f, c);
      if (l != null) { Step s; if (!looking) s = new Each(x, words(l, shapes[x])); else { if (!l.isEmpty()) shapes[x] = shapes[x] == null ? form(l) : Shape.join(shapes[x], form(l)); s = new Ways(null); } s.next = go(rest, then, deep); return s; }
      Step s = set(x, f.getBdedQuantBounds()[0], c); Compiler.Scope k = c; V y = looking ? null : old[x];
      Step t = code(() -> comp.truth(f.getArgs()[0], k.cons(f.getBdedQuantSymbolLists()[0][0], y), have, null)); s.next = t; t.next = go(rest, then, deep); return s;
    }
    Step s = set(x, e, c); s.next = go(rest, then, deep); return s;
  }
  /** The same for a filter over a large set, if it depends on nothing but constants; else null. Over functions, records and tuples the code goes itself, and makes no values. */
  private List<Value> sieve(OpApplNode e, Compiler.Scope c) {
    if (nth < sets.size()) return sets.get(nth)[0] != e ? null : members((Value) sets.get(nth++)[1]);
    Value v; try { v = constant1(e, c); } catch (Late x) { return null; } if (!(v instanceof SetPredValue)) return null; Value in = ((SetPredValue) v).inVal; if (in instanceof SetOfFcnsValue || in instanceof SetOfRcdsValue || in instanceof SetOfTuplesValue) return null; List<Value> l = new Sieve(engine).of((SetPredValue) v); if (l == null) return null; sieved.put(v, l); sets.add(new Object[] {e, v}); nth++; return members(v);
  }
  /** All members of a set that does not depend on the state. TLC goes through a set in another order if it has listed it before; so only sets count here whose members come sorted, and then it is the same order. */
  private Step set(int x, SemanticNode e, Compiler.Scope c) {
    Value v = constant(e, c); Shape s = shapes[x]; Value[] parts = null; Shape like = null;
    if (v instanceof SetOfFcnsValue) {
      Value d = ((SetOfFcnsValue) v).domain.toSetEnum(); if (!(d instanceof SetEnumValue) || !d.isNormalized() && !Shape.atoms(((SetEnumValue) d).elems.toArray())) throw new Late("a domain that is not known");
      parts = new Value[((SetEnumValue) d).elems.size()]; Arrays.fill(parts, ((SetOfFcnsValue) v).range);
    } else if (v instanceof SetOfRcdsValue) parts = ((SetOfRcdsValue) v).values; else if (v instanceof SetOfTuplesValue) parts = ((SetOfTuplesValue) v).sets;
    if (parts != null && parts.length > 0) {
      ValueEnumeration n = ((Enumerable) v).elements(); Value one = n.nextElement(); if (one == null) return looking ? new Ways(null) : new Ways(new ArrayList<>()); one.deepNormalize(); like = Shape.of(one);
      if (like.kind == Shape.FCN && like.parts.length == parts.length) {
        List<List<Value>> m = new ArrayList<>(); for (int i = 0; i < parts.length; i++) m.add(i > 0 && parts[i] == parts[i - 1] ? m.get(i - 1) : members(parts[i]));
        if (looking) { Shape j = new Shape(Shape.FCN); j.form = like.form; j.list = like.list; j.parts = like.parts.clone(); for (int i = 0; i < parts.length; i++) j.parts[i] = i > 0 && m.get(i) == m.get(i - 1) ? j.parts[i - 1] : form(m.get(i)); shapes[x] = s == null ? j : Shape.join(s, j); return new Ways(null); }
        if (s.kind == Shape.FCN && s.form == like.form && s.parts.length == parts.length && V2.same(s.list, like.list)) {
          int[] at = new int[parts.length]; long[][][] of = new long[at.length][][]; int q = from[x]; for (int i = 0; i < at.length; i++) { at[i] = q; q += s.parts[i].words(); of[i] = i > 0 && m.get(i) == m.get(i - 1) && s.parts[i] == s.parts[i - 1] ? of[i - 1] : words(m.get(i), s.parts[i]); } return new Parts(at, of);
        }
      }
    }
    List<Value> l = members(v); if (looking) { if (!l.isEmpty()) shapes[x] = s == null ? form(l) : Shape.join(s, form(l)); return new Ways(null); }
    return new Each(x, words(l, s));
  }
  /** Filters that were gone through without TLC. */
  private final Map<Value, List<Value>> sieved = new IdentityHashMap<>();
  private List<Value> members(Value v) {
    if (!(v instanceof Enumerable) || v instanceof IntervalValue && Compiler.many((IntervalValue) v, 1 << 20)) throw new Late("a set that can't be listed");
    List<Value> l = sieved.get(v), m = l; if (l == null && v instanceof SetPredValue) { m = new Sieve(engine).of((SetPredValue) v); if (m != null) sieved.put(v, m); } l = new ArrayList<>(); Iterator<Value> i = m == null ? null : m.iterator(); ValueEnumeration n = m != null ? null : ((Enumerable) v).elements(); Value x, y = null;
    while ((x = i == null ? n.nextElement() : i.hasNext() ? i.next() : null) != null) { if (l.size() > 1 << 20) throw new Late("a large set"); x.deepNormalize(); if (!Compiler.plain(x) || y != null && (!Questions.alike(y, x) || y.compareTo(x) >= 0)) throw new Late("a set in another order"); l.add(x); y = x; }
    return l;
  }
  private static Shape form(List<Value> l) { Shape s = null; for (Value v : l) { Shape t = Shape.of(v); s = s == null ? t : Shape.join(s, t); } return s; }
  private long[][] words(List<Value> l, Shape s) { long[][] r = new long[l.size()][]; for (int i = 0; i < r.length; i++) { long[] w = new long[s.words()]; if (!s.write(l.get(i), w, new int[1], engine.kept)) throw new Late("a value of another form"); r[i] = w; } return r; }
  /** The sets that TLC has worked out for the code, in the order in which the predicate has them: each time through it is the same. TLC has to do that itself, too, so it may take long. */
  private final List<Object[]> sets = new ArrayList<>(); private int nth;
  private Value constant(SemanticNode e, Compiler.Scope c) {
    if (nth < sets.size()) { Object[] k = sets.get(nth++); if (k[0] != e) throw new Late("another set than before"); return (Value) k[1]; }
    Value v = constant1(e, c); sets.add(new Object[] {e, v}); nth++; return v;
  }
  private Value constant1(SemanticNode e, Compiler.Scope c) {
    Value[] v = new Value[1]; V[] none = new V[vars]; Code k = engine.code(none, 1, () -> { v[0] = comp.value(e, c, none); if (v[0] == null) throw new Code.Ask("a set that depends on the state"); }); if (v[0] == null) throw new Late("the set of " + e + ": " + k.reasons); return v[0];
  }

  // ---------------------------------------------------------------- the states

  private long inside, valid; private Code in, right; private Pack pack; private long[][] rows = new long[16][]; private int size; private static final int BITS = 14, PART = 1 << BITS;
  private long[] table = new long[1 << 16]; private int shift = 64 - 16; private long[] row; private long left = Runtime.getRuntime().maxMemory() / 32; private List<long[]> first = new ArrayList<>(); private Pack.Seen seen;

  private void states(Step s) {
    now = new long[from[vars]]; seen = new Pack.Seen(from[vars] - 1); if (regs.length < now.length + 1) regs = Arrays.copyOf(regs, now.length + 1);
    ExprNode[] m = tool.getModelConstraints(); Action[] v = tool.getInvariants(), im = tool.getImpliedInits(), both = Arrays.copyOf(v, v.length + im.length); System.arraycopy(im, 0, both, v.length, im.length);
    inside = m.length == 0 ? 0 : load(in = engine.check(old, from[vars], () -> comp.result(comp.all(comp.code.constant(1), m, old, null))));
    valid = both.length == 0 ? 0 : load(right = engine.check(old, from[vars], () -> comp.result(comp.all(comp.code.constant(1), both, old, null))));
    s.run(this); if (pack == null) layout();
  }
  /** One state has all its values. */
  private void state() {
    made++;
    if (inside != 0) { int k = test(inside); if (k == 0) { if (valid != 0 && test(valid) != 1) throw new Late("an invariant"); return; } }
    if (pack == null) { first.add(now.clone()); seen.add(now, 1); if (first.size() == 1000) layout(); return; }
    add(now);
  }
  private int test(long at) { System.arraycopy(now, 0, regs, 0, now.length); if (Machine.go(at, regs, none, engine.terms, at == inside ? in : right) != 1) throw new Late("a test of a state that asks"); return (int) regs[0]; }
  private void layout() { pack = Pack.of(shapes, seen, false); row = new long[pack.total]; for (long[] w : first) { System.arraycopy(w, 0, now, 0, w.length); add(now); } first = null; }
  private void add(long[] w) {
    if (!pack.pack(w, 1, row, 0)) { widen(w); pack.pack(w, 1, row, 0); }
    int n = pack.width, t = pack.total; long h = pack.hash(row, 0); int m = table.length - 1, q = (int) (h >>> shift);
    look: for (long x; (x = table[q]) != 0; q = q + 1 & m) if ((x ^ h) >>> 32 == 0) { int k = (int) x - 1; long[] r = rows[k >> BITS]; int j = (k & PART - 1) * t; for (int i = 0; i < n; i++) if (r[j + i] != row[i]) continue look; return; }
    // A new one: TLC looks at the invariants now.
    if (valid != 0 && test(valid) != 1) throw new Late("an invariant that does not hold");
    if (size >> BITS == rows.length) rows = Arrays.copyOf(rows, rows.length * 2); if (rows[size >> BITS] == null) { if ((left -= (long) PART * t) < 0) throw new Late("no room"); rows[size >> BITS] = new long[PART * t]; }
    System.arraycopy(row, 0, rows[size >> BITS], (size & PART - 1) * t, t); table[q] = h & 0xffffffff00000000L | ++size; if (size == 1 << 28) throw new Late("many states");
    if (size * 2L > table.length) { if ((left -= table.length * 2L) < 0) throw new Late("no room"); long[] a = new long[table.length * 2]; shift--; for (long x : table) if (x != 0) { int i = (int) (x >>> shift); while (a[i] != 0) i = i + 1 & a.length - 1; a[i] = x; } table = a; }
  }
  private void widen(long[] w) {
    Pack p = pack.with(w, 1); long[] u = new long[w.length], r = new long[p.total]; long[][] a = new long[rows.length][]; table = new long[table.length]; int m = table.length - 1;
    if ((left -= (long) (size + PART) * p.total) < 0) throw new Late("no room");
    for (int k = 0; k < size; k++) { pack.unpack(rows[k >> BITS], (k & PART - 1) * pack.total, u, 1); if (!p.pack(u, 1, r, 0)) throw new IllegalStateException("a row without a place"); if (a[k >> BITS] == null) a[k >> BITS] = new long[PART * p.total]; System.arraycopy(r, 0, a[k >> BITS], (k & PART - 1) * p.total, p.total); long h = p.hash(r, 0); int q = (int) (h >>> shift); while (table[q] != 0) q = q + 1 & m; table[q] = h & 0xffffffff00000000L | k + 1; }
    rows = a; pack = p; row = new long[p.total];
  }
}
