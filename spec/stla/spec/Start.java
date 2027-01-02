package stla.spec;

import java.util.*;
import tla2sany.semantic.*;
import tlc2.tool.*;
import tlc2.tool.impl.Tool;
import tlc2.util.Vect;
import util.UniqueString;

/**
 * The initial states, by code, before TLC makes any. The initial predicate is written like an action ({@link Compiler#first}): its code writes rows with their hashes into an array, in TLC's order and each as often as TLC makes it, and stops whenever
 * that is full. Then the code of the search ({@link Loop}) looks for them, tests the new ones, and gives them their places. The states are handed over when the last one is there. If anything on the way is not certain, nothing has happened, and TLC
 * makes all of them.
 *
 * The design follows blood-tla (https://github.com/BeLazy167/blood-tla), Copyright (c) 2026 BeLazy167, MIT license, see spec/LICENSE-blood-tla: the initial predicate is compiled with the forms of the analysis before there is any state, it becomes loops
 * that drain into the look-up, and the evaluator does all of it if the code asks, from src/code.blood and src/drive.blood.
 */
public final class Start {
  /** `-Dstla.compile.start=0`: TLC makes them. The same for tests in which TLC is to begin (`-Dstla.compile.after=N`), unless they say something else. */
  private static final boolean ON = Integer.getInteger("stla.compile.start", System.getProperty("stla.compile.after") == null ? 1 : 0) > 0;
  /** The code can't do it. */
  static final class Late extends RuntimeException { Late(String why) { super(why, null, false, false); } }
  /** What TLC does with initial states. */
  public interface To {
    /** A state that is inside of the constraints and new to the code. The invariants and the implied initial predicates hold. */
    void put(TLCState s, long fp);
    /** So many were generated. */
    void count(long n);
    /** Gives all states to the store, if there can be one. False if TLC has to get them, one by one. */
    boolean store(Start s);
    /** Whether TLC has to make them itself if there is no store. With temporal properties it may fail at one of them, and nobody knows that before. */
    boolean only();
  }

  private final Tool tool; private Engine engine; private Compiler comp; private int vars;
  /** Whether TLC's evaluator may make some of them first, and all of them again if there is no code: it has to come to the same ones then. */ private final boolean few;
  private Start(Tool t, boolean f) { tool = t; few = f; }
  /** Null if TLC has to do it. */
  public static Start of(ITool t, tlc2.util.IStateWriter w) {
    if (t instanceof Tool) Few.begin((Tool) t);
    if (!ON || !(t instanceof Tool) || !Run.can((Tool) t, w) || ((Tool) t).getViewSpec() != null || Keys.symmetric((Tool) t) || !(TLCState.Empty instanceof TLCStateMut)) return null;
    Tool tool = (Tool) t; Pure p = new Pure(tool); Vect<Action> init = tool.getInitStateSpec(); if (init.size() == 0) return null;
    boolean ok = true; for (int i = 0; i < init.size(); i++) ok &= pure(p, init.elementAt(i));
    p.level = true; // in the initial predicate it would be 0, and there the code can't do it
    for (ExprNode x : tool.getModelConstraints()) ok &= p.of(x); for (Action x : tool.getInvariants()) ok &= pure(p, x); for (Action x : tool.getImpliedInits()) ok &= pure(p, x);
    if (!ok) { why("somebody could notice how often it is evaluated"); if (Deopt.ON) Deopt.once("initial states", "", "", "somebody could notice how often it is evaluated"); return null; }
    // As soon as TLC lists a constant, it can go through it in another order.
    boolean few = Few.on(); if (few) { Pure q = new Pure(tool); q.still = true; for (int i = 0; i < init.size(); i++) few &= pure(q, init.elementAt(i)); }
    return new Start(tool, few);
  }
  private static boolean pure(Pure p, Action a) { return p.of(a.pred) && p.all(a.con); }
  private static void why(String s) { if (Boolean.getBoolean("stla.compile.why")) System.err.println("initial states: " + s); }

  /** For tests: what the code says, while TLC does all of it itself. */
  private static final boolean CHECK = Run.MACHINE == 2 && !Boolean.getBoolean("stla.compile.start.give");
  private long[] expect; private int at; private long generated;
  /** States that TLC's evaluator has generated before there was code, and how many of them were new. */ private long had; private int known; private long[] first = new long[0]; int known() { return known; }
  /** For the evaluator, if it has to make all of them after all: it gets on with those that it has not made yet. */
  public IStateFunctor rest(IStateFunctor to) { return Few.behind(tool, had, to); }
  /** A new state that TLC has made; and for tests, whether it is the one of the code. */
  public void learn(TLCState s, long fp) { if (expect == null) { if (known == first.length) first = Arrays.copyOf(first, 2 * known + 16); first[known++] = fp; return; } if (at < expect.length && expect[at] == fp) at++; else throw new IllegalStateException("initial state " + (at + 1) + " of the code is another one than\n" + s); }
  /** For tests: TLC has come to its end. */
  public void end(long n) { if (expect != null && (at != expect.length || n != generated)) throw new IllegalStateException("the code has " + generated + " initial states, " + expect.length + " of them new; TLC " + n + " and " + at); }

  /** Whether code has made the initial states. */ static boolean gave;
  /** Makes all of them. If the answer is false, TLC has to do it, but for those that it has made already, see `rest`. */
  public <T extends To & IStateFunctor> boolean all(T to) { if (few) { long n = Few.inits(tool, to); if (n < 0) return true; had = n; if (Run.COUNTS) Run.count("code after " + n + " initial states and " + tool.work() + " expressions"); } boolean r = all1(to); gave |= r; return r; }
  private boolean all1(To to) {
    int h = Hush.stop(), o = Run.doing(Run.START);
    try { graph = to.only(); engine = new Engine(tool); comp = engine.comp; make(); why(made + " by code, " + size + " of them new"); return give(to); }
    catch (RuntimeException | StackOverflowError | OutOfMemoryError e) { if (e instanceof IllegalStateException && Run.MACHINE == 2) throw e; Run.mine(e); why(e.toString()); if (Deopt.ON) Deopt.once("initial states", "", "", String.valueOf(e.getMessage())); return false; }
    finally { Run.doing(o); Hush.back(h); crowd.over(); for (long[] x : free) Machine.free(x[0], x[1]); free.clear(); if (!given) { if (rows != null) rows.leave(); rows = null; if (expect == null && engine != null) engine.leave(); } }
  }
  private boolean give(To to) {
    if (known > 0 || had > 0) {
      // They come in TLC's order, so these have to be the same ones.
      if (known > size || had > made) throw new IllegalStateException("TLC has more initial states"); Print p = engine.print(); long[] u = new long[engine.words + 1]; for (int k = 0; k < known; k++) { row(k, u); if (p.of(u, 1, engine.kept) != first[k]) throw new IllegalStateException("TLC has another initial state"); }
    }
    if (!CHECK && to.store(this)) { to.count(made - had); Run.begun = size - known; return given = true; }
    if (!CHECK && to.only()) throw new Late("only the store may have them");
    Print p = engine.print(); int n = engine.words; long[] u = new long[n + 1], fp = new long[size]; V[] old = engine.old; for (int k = 0; k < size; k++) { row(k, u); fp[k] = p.of(u, 1, engine.kept); }
    if (CHECK) { expect = fp; generated = made; at = known; return false; }
    Vect<Action> init = tool.getInitStateSpec(); Action a = init.elementAt(init.size() - 1); UniqueString[] names = new UniqueString[vars]; for (int i = 0; i < vars; i++) names[i] = TLCState.Empty.getVars()[i].getName();
    for (int k = known; k < size; k++) { row(k, u); TLCState t = TLCState.Empty.createEmpty(); int[] q = {1}; for (int i = 0; i < vars; i++) t.bind(names[i], engine.pool.read(old[i], u, q, engine.kept)); to.put(t.setAction(a), fp[k]); }
    to.count(made - had); Run.begun = size - known; return true;
  }
  /** The store has the rows. */
  private boolean given;
  Engine engine() { return engine; } Pack pack() { return pack; } /** They come from no other state. */ Rows rows() { return rows; } int size() { return size; }
  private void row(int k, long[] u) { long[] r = new long[pack.total]; rows.get(k, r, 0); pack.unpack(r, 0, u, 1); }

  // ---------------------------------------------------------------- the code

  /** Words that the array has for states: when it is full, they are looked for. As in blood-tla. */
  private static final int ROOM = Integer.getInteger("stla.compile.start.room", 1 << 17);
  /** So many states come first. If a test asks for each state, that shows after these, and hardly anything is lost. */
  private static final int SOME = 1024;
  private final List<long[]> free = new ArrayList<>(); /** The code before there is a layout for the states. */ private Code whole; private final Code[] tests = new Code[4]; /** Whether these are written. The first try can end before that. */ private boolean tested; private Pack pack; private long made; private Code[] test = new Code[4]; private long[] tregs;
  private long code(Mach m) { return code(m.code(), m.n); }
  private long code(byte[] b, int n) { long at = Machine.code(b); if (at == 0) throw new Late("no machine code"); free.add(new long[] {at, n}); return at; }

  /** No form of a value has a place in the row at first, see `Pack`. If one needs it, all of them get one, and the states begin again. The code is the same, but for the layout. */
  private void make() {
    if (make(false)) return; for (long[] x : free) Machine.free(x[0], x[1]); free.clear(); check = 0; crowd.over(); crowd = new Crowd(); made = 0; size = 0; if (rows != null) rows.leave(); rows = null; test = new Code[4];
    if (!make(true)) throw new Late("no place for a value");
  }
  private boolean make(boolean forms) {
    if (!forms) { vars = TLCState.Empty.getVars().length; engine.take(engine.first(vars)); whole = engine.first(); } Code c = whole; if (c == null) throw new Late("a long predicate"); if (Code.always(c.all)) throw new Late("" + c.reasons);
    pack = Pack.of(engine.shapes, new Pack.Seen(engine.words), false); if (forms) pack = pack.placed(); List<Integer> emits = new ArrayList<>(); Code all = Whole.first(c, engine.shapes, pack, engine.kept, emits); if (Code.always(all.all)) { if (!forms) return false; throw new Late("" + all.reasons); } Mach m = new Mach(all, false, true, false, true);
    // What TLC looks at only for new states is looked at in the same way here. All conditions count: there is no state in front of them.
    ExprNode[] l = tool.getModelConstraints(); Action[] v = tool.getInvariants(), im = tool.getImpliedInits(), both = Arrays.copyOf(v, v.length + im.length); System.arraycopy(im, 0, both, v.length, im.length); int in = engine.words + 1; V[] old = engine.old;
    comp.roots = true; try {
    // TLC also looks at the invariants of an initial state outside of the constraints, and neither `Loop` nor `Check` does: so where one of them does not hold, the test of the constraints asks.
    if (l.length > 0 && !tested) tests[STATE] = engine.check(old, in, () -> { int k = comp.all(comp.code.constant(1), l, old, null); if (both.length > 0) comp.code.when(comp.code.not(k), () -> comp.code.need(comp.all(comp.code.constant(1), both, old, null), "an invariant outside of the constraints")); comp.result(k); }); if (both.length > 0 && !tested) tests[VALID] = engine.check(old, in, () -> comp.result(comp.all(comp.code.constant(1), both, old, null)));
    } finally { comp.roots = false; }
    tested = true; int[] holds = {-1, -1, -1, -1}; int most = pack.total + 2; words = new long[Loop.LENGTH + emits.size()]; Arrays.fill(words, Loop.LENGTH, words.length, -1);
    for (int i = 0; i < 4; i++) if (tests[i] != null) { if (Code.always(tests[i].all)) throw new Late("a test that always asks: " + tests[i].reasons); test[i] = Whole.test(tests[i], pack, 1, 0); Mach t = new Mach(test[i], false); words[Loop.TEST + i] = code(t); holds[i] = test[i].hold; most = Math.max(most, test[i].slots); }
    rows = Rows.of(pack.total, pack.width, 1 << 13, Store.MOST); if (rows == null) throw new Late("no memory for the states");
    tregs = new long[most]; boolean helps = many() && (test[STATE] != null || test[VALID] != null); inside = !graph && pack.small(); Loop s = new Loop(pack.total, pack.width, inside, 1, 0, holds, false, false, false, true, false, null, new boolean[5], helps); search = code(s.code(), s.n); if (helps) { Check c1 = new Check(pack.total, pack.width, holds); check = code(c1.code(), c1.n); } why(m.n + " bytes, " + emits.size() + " places");
    out = new long[ROOM + m.most]; regs = new long[Math.max(m.slots, all.inputs)]; out[1] = Math.min(ROOM, SOME * (pack.total + 2)); Terms t = engine.terms; int d = t.dropped; regs[all.hold] = 0; words[Loop.CODE] = code(m); Call c0 = new Call(); long at = code(c0.code(), c0.n);
    while (true) {
      out[0] = 2; rows.tell(words); int k; while ((k = Machine.search(at, words, out, regs, tregs, t.table, t.cells)) == 3) { t.missed(regs, all.ask); if (t.dropped != d) throw t.much(); }
      if (k == 0 && regs[0] == Whole.NARROW && !forms) return false; if (k == 0) throw new Late(all.reasons.get((int) regs[0])); int end = (int) out[0]; made += (end - 2) / (pack.total + 2); if (check != 0) crowd.tests(end); enter(end); if (k == 1) return true; out[1] = ROOM;
    }
  }
  private static final int STATE = 0, VALID = 3;
  /** Calls the code for the states and tells it where the table is. So the processor hears about each place there as soon as the state is made. As in blood-tla. */
  private static final class Call extends Asm { Call() { enter(RBX); move(RBX, RDI); load(RDI, RBX, Loop.REGS * 8); load(RSI, RBX, Loop.OUT * 8); load(RDX, RBX, Loop.TERMS * 8); load(RCX, RBX, Loop.SHIFT * 8); load(R8, RBX, Loop.TABLE * 8); call(RBX, Loop.CODE * 8); leave(RBX); } }

  // ---------------------------------------------------------------- the states

  private static boolean many() { return Crew.workers() > 1 && Runtime.getRuntime().availableProcessors() > 1; }
  /**
   * With several workers, some threads look at the constraints and the invariants for all states in the array before these are looked for: each one takes a piece after the other. A state for which all of that holds has the bit {@link Loop#SURE} from then on. Whatever else comes out, or isn't certain, is left to the search ({@link #enter}), which looks at the
   * state then in the usual way. So nothing is decided here, and the states get their places in the order of one worker, from one thread: for that it needs much less time than for the tests.
   *
   * If more than each fourth state of a piece needs an answer of TLC's evaluator, there is no more of this: only one thread at a time can get one, and all the others would wait for it.
   */
  private final class Crowd {
    private final List<Look> looks = new ArrayList<>(); private int next, all, most, busy, round; private boolean over, slow; private Throwable bad;
    void tests(int end) {
      int n = pack.total + 2, all = (end - 2) / n, k = Math.min(Crew.workers(), all / (4 * PIECE)); if (k < 2 || slow) return;
      synchronized (this) { this.all = all; next = 0; most = k; round++; if (looks.isEmpty()) looks.add(new Look(0)); notifyAll(); } for (int i = looks.size(); i < k; i++) { Look l = new Look(i); if (!l.begins()) break; looks.add(l); }
      try { work(looks.get(0)); } catch (Throwable e) { synchronized (this) { if (bad == null) bad = e; } } finally { synchronized (this) { next = all; while (busy > 0) try { wait(); } catch (InterruptedException e) { } } }
      for (Look l : looks) l.gives(); if (bad != null) throw new IllegalStateException("initial states that can't be looked at", bad);
    }
    /** All pieces that are left, as long as there are any. */
    private void work(Look l) { for (int i; (i = piece(l)) >= 0; ) try { l.of(i, Math.min(all, i + PIECE)); } finally { synchronized (this) { if (l.answers > PIECE / 4) slow = true; if (--busy == 0 && (next >= all || slow)) notifyAll(); } } }
    private int piece(Look l) { synchronized (this) { if (next >= all || over || slow || bad != null) return -1; int i = next; next += PIECE; busy++; return i; } }
    private void help(Look l) { for (int had = 0; ; ) { synchronized (this) { while (!over && (round == had || l.me >= most)) try { wait(); } catch (InterruptedException e) { } if (over) return; had = round; } try { work(l); } catch (Throwable e) { synchronized (this) { if (bad == null) bad = e; notifyAll(); } } } }
    synchronized void over() { over = true; notifyAll(); }
  }
  private Crowd crowd = new Crowd(); /** The code of {@link Check}, 0 if there is none. */ private long check;
  /** So many states make a piece. `-Dstla.compile.start.each=N`, for tests. */ private static final int PIECE = Integer.getInteger("stla.compile.start.each", 1 << 10);
  /** What one thread needs for that: words and registers of its own, and what it sees of the values, see {@link Terms}. */
  private final class Look {
    final int me; private final long[] w = words.clone(), r = new long[tregs.length + 32], none = new long[1]; private Terms view; private boolean in; /** States of the last piece that needed an answer. */ int answers; Look(int me) { this.me = me; }
    boolean begins() { Thread t = new Thread(() -> crowd.help(this), "initial states " + me); t.setDaemon(true); try { t.start(); return true; } catch (OutOfMemoryError e) { return false; } }
    /** Before the first piece, and after the last one, when nobody else is at work. */ private void look() { if (in) return; if (view == null) view = new Terms(engine.terms); view.look(); in = true; } void gives() { if (in) view.gives(); in = false; }
    void of(int from, int to) {
      int n = pack.total + 2, h = Hush.stop(); try { look(); w[Loop.PLACE] = 2 + (long) from * n; w[Loop.END] = 2 + (long) to * n; answers = 0;
        while (Machine.search(check, w, out, none, r, view.table, engine.terms.cells) == Loop.HERE) { int p = (int) w[Loop.PLACE]; answers++; if (says(STATE, p) && says(VALID, p)) out[p] |= 1L << Loop.SURE; w[Loop.PLACE] = p + n; } } finally { Hush.back(h); }
    }
    /** What a test says after it got all answers. */
    private boolean says(int i, int p) { Code c = test[i]; if (c == null) return true; System.arraycopy(out, p + 1, r, 1, pack.total); if (i == VALID) r[1 + pack.total] = w[Loop.LENGTH + (int) out[p]]; if (c.hold > 0) r[c.hold] = 0; int k; while ((k = Machine.exec(w[Loop.TEST + i], r, none, view.table, engine.terms.cells)) == 3) if (!view.asked(r, c.ask)) return false; return k == 1 && r[0] == 1; }
  }
  /** Looks at the constraints and the invariants of the states in the array from PLACE to END, and gives the bit {@link Loop#SURE} to those for which all of that holds. The result is HERE if a test needs an answer for the state at PLACE, and else DONE. It has the same argument as {@link Loop}. */
  private static final class Check extends Nexts {
    Check(int row, int key, int[] holds) {
      super(row, key, holds, false, new boolean[5]); int each = label(), next = label(), asks = label(), end = label(), out = label(), saved[] = {RBX, RBP, R12, R13, R14, R15}; words(row); enter(saved);
      move(RBX, RDI); load(R12, RBX, Loop.OUT * 8); load(RBP, RBX, Loop.PLACE * 8);
      here(each); op(CMP, RBP, RBX, Loop.END * 8); jump(GE, end);
      for (int i : new int[] {STATE, VALID}) if (holds[i] >= 0) { test(i, asks); test(RAX); jump(E, next); }
      load(RAX, R12, RBP, 8, 0); number(RDX, 1L << Loop.SURE); op(OR, RAX, RDX); store(RAX, R12, RBP, 8, 0);
      here(next); number(ADD, RBP, step); jump(each);
      here(asks); store(RBP, RBX, Loop.PLACE * 8); number(RAX, Loop.HERE); jump(out);
      here(end); number(RAX, Loop.DONE); here(out); leave(saved);
    }
  }
  private static final int PART = Store.PART; private long[] out, regs, words; private long search; private Rows rows; private int size;
  /** Looks for all states in the array, and gives the new ones their places. */
  private void enter(int end) {
    long[] w = words; w[Loop.HEAD] = w[Loop.AHEAD] = -1; w[Loop.LIMIT] = 0; w[Loop.LISTS] = 1; w[Loop.AT] = 2; w[Loop.AT + 1] = end; w[Loop.PHASE] = 0; Terms t = engine.terms;
    while (true) {
      rows.tell(w); w[Loop.SIZE] = size; w[Loop.ROOM] = Math.min(rows.rooms(), rows.places() / 2);
      int k = Machine.search(search, w, out, regs2, tregs, t.table, t.cells); size = (int) w[Loop.SIZE]; if (k == Loop.DONE) return;
      if (k == Loop.FULL) room(); else if (k == Loop.HERE) { int p = (int) w[Loop.PLACE]; if ((test[STATE] == null || says(STATE, p) == 1) && test[VALID] != null && says(VALID, p) == 0) throw new Late("an invariant"); } else throw new IllegalStateException("result " + k);
      w[Loop.PHASE] = 4;
    }
  }
  /** Whether the table has the states themselves, see `Store.inside`. The code is the same as in the search, so a state that is one word needs no look at its row here either. With temporal properties the store needs the number of a state, which such a table doesn't have. */ private boolean inside; boolean inside() { return inside; } /** Whether there are temporal properties. */ private boolean graph;
  private final long[] regs2 = new long[1];
  /** What a test says about the state at this place. If an answer was missing, it is there now, and the code goes on with this state. */
  private long says(int i, int p) { for (int j = 1; j <= pack.total; j++) tregs[j] = out[p + j]; if (Machine.go(words[Loop.TEST + i], tregs, regs2, engine.terms, test[i]) != 1) throw new Late("a test that asks: " + test[i].reasons.get((int) tregs[0])); return tregs[0]; }
  /** Room for more rows. The table grows four times, and half of it stays empty. As in blood-tla. */
  private void room() {
    if (size >= 1 << 28) throw new Late("many states");
    if (size == rows.rooms() && !rows.room(size + Math.max(PART, size / 8))) throw new Late("no memory for the states");
    long n = rows.places() * 4; if (size >= n / 8 && !rows.larger(n, (from, places, to, shift) -> { if (!Grow.move(from, places, to, n, shift, inside)) for (long q = 0; q < places; q++) { long x = Machine.get(from + 8 * q); if (x != 0) Rows.enter(to, n, shift, inside ? Pack.hash(x & Long.MAX_VALUE) : x, x); } })) throw new Late("no memory for the states");
  }
}
