package stla.spec;

import java.util.*;
import tlc2.TLCGlobals;
import tlc2.tool.*;
import tlc2.tool.impl.Tool;
import tlc2.value.impl.Value;

/**
 * The next states of a worker. Each action is done completely by its code, or by TLC's evaluator as if there were no code: the code hands
 * its states over only after it has come to its end. All that happens to a state afterwards is up to TLC's `Worker`.
 * Each worker has its own, so nothing here is shared. `-Dstla.compile=true` turns it on.
 */
public final class Run {
  private static final boolean ON = Boolean.getBoolean("stla.compile");
  /** 1: machine code; 2: machine code and the interpreter beside it, which must agree; 0: the interpreter alone. */
  static final int MACHINE = Integer.getInteger("stla.compile.machine", 1);
  private boolean machine;
  /**
   * What goes wrong while code is made, or while a question is answered, belongs to TLC, which does that part itself. But an error like these that comes out of this package is a mistake here. The results
   * stay right, only slower, so nobody would see it: with `machine=2` it ends the run.
   */
  static void mine(Throwable e) {
    if (MACHINE != 2 || !(e instanceof NullPointerException || e instanceof ClassCastException || e instanceof IndexOutOfBoundsException || e instanceof ArithmeticException || e instanceof NegativeArraySizeException || e instanceof ArrayStoreException || e instanceof UnsupportedOperationException || e instanceof ConcurrentModificationException || e instanceof NoSuchElementException)) return;
    // Those of Java's own classes count for whoever has called them.
    for (StackTraceElement x : e.getStackTrace()) { String c = x.getClassName(); if (c.startsWith("java.") || c.startsWith("jdk.")) continue; if (c.startsWith("stla.spec.")) throw new IllegalStateException("a mistake in the compiler: " + e + " at " + x, e); return; }
  }
  private static final int FIRST = Integer.getInteger("stla.compile.after", 200);
  private Engine engine; private final Action[] actions;
  private long seen, next = FIRST;
  /** If the code would only ask, TLC does so many states before the next try with more forms. There are three tries. */
  private long idle; private int useless;
  /** Parts of all states that came here, and those that were learnt from, together with the instructions made: learning takes many times as long for each as TLC's own work. So when it has
   *  taken more than its share, TLC goes on alone until it has not. Else a value that has another form in each state would cost more than everything else. */
  private long met, taught; private static final long SHARE = 50, ENOUGH = 200000;
  public long compiled, evaluated;
  private Run(Tool tool) { engine = new Engine(tool); actions = tool.getActions(); if (!STORE || TLCGlobals.getNumWorkers() != 1) done = null; }
  /** Null if TLC shall do everything: also where it counts what it evaluates, or looks at each step. */
  public static Run of(Tool tool, tlc2.util.IStateWriter all, Worker w, boolean plain, tlc2.tool.liveness.ILiveCheck live) {
    Run r = of(tool, all);
    // No symmetry and no view: then the fingerprint is that of the values of the variables, one after the other.
    if (r == null) return r;
    r.constrained = tool.getModelConstraints().length + tool.getActionConstraints().length > 0;
    // With temporal properties, the store can have the states. Outside of it all of them are up to TLC, which needs them for its graph.
    if (live instanceof Live && ((Live) live).possible && all.isNoop() && TLCState.Empty instanceof TLCStateMut && r.done != null && (!((Live) live).keyed || (r.engine.comp.keys = r.engine.keys = Keys.of(r.engine)) != null)) { r.live = (Live) live; r.host = w; r.alone = r.constrained; return r; }
    // Where the code does not make the fingerprints, TLC would look at the constraints of states that the code has made, with sorted values.
    if (!plain || tool.getViewSpec() != null || tool.hasSymmetry() || !(TLCState.Empty instanceof TLCStateMut)) {
      // The store can: there, states with the same view, or up to symmetry, have the same key.
      if (plain && TLCState.Empty instanceof TLCStateMut && r.done != null && (r.engine.comp.keys = r.engine.keys = Keys.of(r.engine)) != null) { r.host = w; r.alone = r.constrained; return r; }
      return r.constrained ? null : r;
    }
    r.plain = r.host = w; r.implied = tool.getImpliedActions().length > 0; r.checked = tool.getInvariants().length > 0; r.tested = r.constrained || r.implied || r.checked;
    return r;
  }
  /** TLC's check of temporal properties, or one that keeps the graph itself, see {@link Live}. That is for one worker, if nobody wants to see TLC's own graph or how often something is evaluated. */
  public static tlc2.tool.liveness.ILiveCheck live(tlc2.tool.liveness.LiveCheck c, ITool tool, tlc2.util.IStateWriter all) {
    if (!ON || LIVE.equals("false") || TLCGlobals.getNumWorkers() != 1 || TLCGlobals.DFIDMax != -1 || c.getNumChecker() == 0 || TLCGlobals.Coverage.isEnabled() || !all.isNoop() || !(tool instanceof Tool) || ((Tool) tool).getMode() != Tool.Mode.MC) return c;
    if (Boolean.getBoolean("tlc2.tool.liveness.statistics") || Boolean.getBoolean("tlc2.tool.liveness.LiveCheck.debug")) return c;
    Live l = new Live(c, (Tool) tool); if (!l.possible) count("no store: " + l.why); return l.used() ? l : c;
  }
  /** `-Dstla.compile.live=false`: TLC keeps its own graph, and all states of models with temporal properties stay with it. */
  private static final String LIVE = System.getProperty("stla.compile.live", "");
  Live live; private Worker host;
  /** With constraints and temporal properties, only the store may use the code: see `of`. */
  private boolean alone;
  /** `-Dstla.compile.peek=N`: for tests, with and without the compiler: temporal properties are checked after every N-th state, in turns if there are enough new states and in any case. */
  public static final int PEEK = Integer.getInteger("stla.compile.peek", 0);
  /** `-Dstla.compile.count=FILE`: what the store has done, one line for each time that it ends. For tests, which want to know whether it did anything. */
  private static final String COUNT = System.getProperty("stla.compile.count");
  /** For the same report, at the end: states that the store has done by code alone, those where TLC had to do something, how often it was entered, and initial states made by code. */
  static long byCode, byTlc, entered, begun;
/** The same for the time: what the engine is doing now, and how long it has done each of these. Only one thread works at a time, but for the fingerprints at the end. */
static final int OTHER = 0, MAKING = 1, CODE = 2, ASKING = 3, SEARCH = 4, TLC = 5, MOVING = 6, PRINTS = 7, START = 8, LIVENESS = 9, AHEAD = 10; private static final String[] DOING = {"other", "making code", "code", "questions", "search", "TLC", "rows again", "fingerprints", "initial states", "temporal", "forms ahead"};
private static int doing; private static long since = System.nanoTime(); private static final long[] spent = new long[DOING.length], times = new long[DOING.length];
/** Goes on with something else. Answers what it was before. */
static int doing(int k) { if (COUNT == null) return 0; long t = System.nanoTime(); spent[doing] += t - since; since = t; int o = doing; doing = k; times[k]++; return o; }
static { if (COUNT != null) Runtime.getRuntime().addShutdownHook(new Thread(() -> { doing(OTHER); StringBuilder b = new StringBuilder("time:"); for (int i = 0; i < spent.length; i++) b.append(' ').append(DOING[i]).append(' ').append(spent[i] / 1000000).append(" ms (").append(times[i]).append(")").append(i < spent.length - 1 ? "," : ""); count(b.toString()); })); }
static { if (COUNT != null) Runtime.getRuntime().addShutdownHook(new Thread(() -> count("total: " + byCode + " by code, " + byTlc + " with TLC, entered " + entered + " times, " + begun + " initial states by code"))); }
  /** The same for what TLC's evaluator had to work out: the model, microseconds, how often, why, and what. */
  static void report(Engine e) { if (COUNT != null) Runtime.getRuntime().addShutdownHook(new Thread(() -> { for (String s : e.comp.q.report()) count("evaluator\t" + e.tool.getRootName() + "\t" + s); })); }
  static synchronized void count(String s) { if (COUNT != null) try (java.io.FileWriter w = new java.io.FileWriter(COUNT, true)) { w.write(s + "\n"); } catch (java.io.IOException e) { } }
  /** TLC's set of fingerprints and its queue. With the compiler, the store can take their place for a while. */
  public static tlc2.tool.fp.FPSet set(tlc2.tool.fp.FPSet s) throws java.rmi.RemoteException { return ON && STORE && TLCGlobals.getNumWorkers() == 1 ? Store.Set.of(s) : s; }
  public static tlc2.tool.queue.IStateQueue queue(tlc2.tool.queue.IStateQueue q) { return ON && STORE && TLCGlobals.getNumWorkers() == 1 ? Store.Queue.of(q) : q; }
  /** `-Dstla.compile.store=false`: all states stay with TLC. */
  private static final boolean STORE = !"false".equals(System.getProperty("stla.compile.store"));
  public static tlc2.tool.ConcurrentTLCTrace trace(String dir, String file, TraceApp t) throws java.io.IOException { return ON && STORE && TLCGlobals.getNumWorkers() == 1 ? new Store.Trace(dir, file, t) : new tlc2.tool.ConcurrentTLCTrace(dir, file, t); }
  /** After leaving the store, TLC does so many states before the next try. */
  private static final int AGAIN = Integer.getInteger("stla.compile.again", 1000);
  private long enter; private int wait = AGAIN; private Store in;
  /** There is no memory for all states, so there is no other try. */
  boolean full;
  /** All states that TLC has done, for the store: as long as there are not many of them, they are not large, and it was TLC alone. */
  private java.util.List<TLCState> done = new ArrayList<>(); private static final long MOST = Math.min(100000, Runtime.getRuntime().maxMemory() >> 14);
  /** Bytes that these states may still take. */
  private long left = Runtime.getRuntime().maxMemory() / 32;
  private void keep(TLCState s) {
    if (done.size() < MOST) { left -= 100; for (util.UniqueString n : engine.names(s)) if (left > 0) weigh((tlc2.value.impl.Value) s.lookup(n)); }
    if (done.size() >= MOST || left <= 0) done = null; else done.add(s);
  }
  /** Takes a value off `left`: more than its bytes are, also where values share parts. Those that are not listed can hold anything, so they take all. */
  private void weigh(tlc2.value.impl.Value v) {
    left -= 64;
    if (v instanceof tlc2.value.impl.TupleValue) weigh(((tlc2.value.impl.TupleValue) v).elems);
    else if (v instanceof tlc2.value.impl.RecordValue) weigh(((tlc2.value.impl.RecordValue) v).values);
    else if (v instanceof tlc2.value.impl.FcnRcdValue) { tlc2.value.impl.FcnRcdValue f = (tlc2.value.impl.FcnRcdValue) v; weigh(f.values); if (f.domain != null) weigh(f.domain); }
    else if (v instanceof tlc2.value.impl.SetEnumValue) { tlc2.value.impl.ValueVec l = ((tlc2.value.impl.SetEnumValue) v).elems; left -= 32L * l.size(); for (int i = 0; i < l.size() && left > 0; i++) weigh(l.elementAt(i)); }
    else if (!Engine.listed(v)) left = 0;
  }
  private void weigh(tlc2.value.impl.Value[] l) { left -= 32L * l.length; for (int i = 0; i < l.length && left > 0; i++) weigh(l[i]); }
  /**
   * Between two states: goes on in the store if the code is ready. Afterwards the worker takes the next state from the queue as always: one
   * that TLC has to do itself, or none if all are done.
   */
  public void store(Worker w, tlc2.tool.fp.FPSet s, tlc2.tool.queue.IStateQueue q, tlc2.tool.ConcurrentTLCTrace t) throws java.io.IOException {
    if (host == null || !(s instanceof Store.Set) || !(q instanceof Store.Queue) || !(t instanceof Store.Trace)) return;
    Store.Trace f = (Store.Trace) t;
    if (in != null && f.store == null) { // it was left in the middle of a state
      out();
    }
    if (in == null) {
      if (live != null && !live.used()) full = true;
      if (!machine || !engine.ready() || seen < enter || full) return;
      in = Store.enter(this, engine, w, (Store.Set) s, (Store.Queue) q, f, done);
      if (in == null) { out(); return; }
      entered++;
    }
    doing(SEARCH); try { in.run(); } finally { doing(TLC); }
    if (f.store == null) out();
  }
  /** Whether a store could begin with all initial states. */
  public boolean first(tlc2.tool.fp.FPSet s, tlc2.tool.queue.IStateQueue q, tlc2.tool.ConcurrentTLCTrace t) { return host != null && (live == null || live.used() && live.possible && !live.keyed && live.done == 0) && in == null && !off && engine.keys == null && actions.length > 0 && s instanceof Store.Set && q instanceof Store.Queue && t instanceof Store.Trace; }
  /** For `ModelChecker`: whether the store can have the behavior graph for temporal properties, too. */
  public boolean lives() { return live != null; }
  /** Takes all initial states into the store, with the numbers and forms that they have in `x`. False if that is not possible; then nothing has changed. */
  public boolean first(tlc2.tool.fp.FPSet s, tlc2.tool.queue.IStateQueue q, tlc2.tool.ConcurrentTLCTrace t, Start x) {
    if (!first(s, q, t)) return false; Engine e = x.engine(); e.comp.keys = null;
    try { in = Store.first(this, e, host, (Store.Set) s, (Store.Queue) q, (Store.Trace) t, x); } catch (OutOfMemoryError | Terms.Full y) { in = null; }
    if (in == null) return false; engine.drop(); engine = e; done = null; machine = true; entered++; return true;
  }
  // What TLC takes back costs as much as all states so far, so there must not be many tries.
  private void out() { if (in != null) { done = null; full |= in.full || live != null; } in = null; enter = seen + wait; if (!Store.TEST && wait < 1 << 24) wait *= 4; }
  /** For `Worker`: whether the store has put the present state into its behavior graph. */
  public boolean lived() throws java.io.IOException { return stored() && live != null && in.lived(); }
  /** For `Worker`: whether the store keeps the next states of the present state, so that TLC does not need its own set of them. */
  public boolean counts() { if (!stored()) return false; in.counts(); return true; }
  /** For `Worker`: whether the store is in use; whether it has a state; and that it writes down where a new state came from. */
  public boolean stored() { return in != null && in.used(); }
  public boolean seen(long fp, TLCState s) throws java.io.IOException { return in.seen(fp, s); }
  public boolean wrote(TLCState s) throws java.io.IOException { if (!stored()) return false; in.wrote(s); return true; }
  /** Which of them TLC compares, and so whether it fails, depends on whether a set of them is sorted already. */
  private static boolean typed() { if (tlc2.value.impl.ModelValue.mvs != null) for (tlc2.value.impl.ModelValue m : tlc2.value.impl.ModelValue.mvs) if (m.type != 0) return true; return false; }
  // With a small `-maxSetSize`, TLC refuses sets that the code would make. A set of at most 63 members never gets there if the limit is 64 or more.
  private static Run of(Tool tool, tlc2.util.IStateWriter all) { return can(tool, all) ? new Run(tool) : null; }
  /** Whether any code may be made. */
  static boolean can(Tool tool, tlc2.util.IStateWriter all) { return !(!ON || Engine.heap() < Engine.LEAST || tool.getActions().length > Engine.ACTIONS || typed() || TLCGlobals.setBound < 64 || all.isConstrained() || TLCGlobals.Coverage.isEnabled() || tool.getMode() != Tool.Mode.MC); }

  /** The search, if it takes fingerprints instead of states. */
  private Worker plain;
  private TLCState from; private int action, place;
  /** Whether the code knows for all next states of an action whether they are inside of the constraints, and for those outside that all invariants and implied
   *  actions hold. If not, TLC has to do the action from the start: see `Store.tell`. */
  private boolean clear(int i) {
    for (int p = 2; p < engine.out[0]; p = engine.after(i, p)) {
      Engine.Tests t = engine.tests(i, p, AFTER); if (t == null) return false;
      int in = engine.look(t.model, i, p);
      if (in == 2 || in == 0 && (implied && engine.look(t.implied, i, p) != 1 || checked && engine.look(t.valid, i, p) != 1)) return false;
    }
    return true;
  }
  /** Hands the next states of an action over, one by one. */
  private void add(int i, INextStateFunctor to, TLCState s) {
    from = s; action = i;
    if (constrained && !clear(i)) { compiled--; evaluated++; tool().getNextStates(to, s, actions[i]); return; }
    for (int p = 2; p < engine.out[0]; p = engine.after(i, p)) {
      place = p;
      if (plain == null) { to.addElement(s, actions[i], state()); continue; }
      tests = tested ? engine.tests(i, p, AFTER) : null;
      // Whether the constraints hold. An implied action that is not certain to hold is something for TLC, from the start.
      int inside = !constrained ? 1 : tests == null ? 2 : engine.look(tests.model, i, p);
      if (inside != 2 && implied && (tests == null || engine.look(tests.implied, i, p) != 1)) inside = 2;
      if (inside == 0 && valid()) { plain.addOutside(); continue; }
      Print f = inside == 1 ? engine.print(i, p) : null; long fp = 0;
      // What goes wrong here goes wrong in TLC's own way with the state itself.
      if (f != null) try { fp = f.of(engine.out, p + 1, engine.kept); } catch (RuntimeException | StackOverflowError | OutOfMemoryError e) { f = null; }
      if (f != null) plain.addFingerprint(s, fp); else to.addElement(s, actions[i], state());
    }
  }
  /** For `Worker`: whether the code says that all invariants hold in the state whose fingerprint it has got. */
  public boolean valid() { return !checked || tests != null && engine.look(tests.valid, action, place) == 1; }
  private boolean tested, constrained, implied, checked; private Engine.Tests tests;
  private static final int AFTER = MACHINE == 2 ? 1 : 50;
  /** For `Worker`: the state whose fingerprint it has got. */
  public TLCState state() { return engine.state(action, from, place); }
  /** Compares the machine code with the interpreter, and the fingerprints with TLC's. */
  void verify(int i, TLCState s, long[] in) {
    List<TLCState> a = engine.run(i, s, in), b = null;
    if (engine.done) {
      b = new ArrayList<>();
      for (int p = 2; p < engine.out[0]; p = engine.after(i, p)) {
        TLCState t = engine.state(i, s, p); b.add(t); Print f = engine.print(i, p);
        if (plain != null && tested) {
          Engine.Tests x = engine.tests(i, p, 1); Tool l = tool();
          said("the constraints", x.model, in, i, p, t, () -> l.isInModel(t) && l.isInActions(s, t));
          said("the implied actions", x.implied, in, i, p, t, () -> { for (Action y : l.getImpliedActions()) if (!l.isValid(y, s, t)) return false; return true; });
          said("the invariants", x.valid, in, i, p, t, () -> { for (Action y : l.getInvariants()) if (!l.isValid(y, t)) return false; return true; });
        }
        if (f != null && plain != null) { String x, y; try { x = "" + f.of(engine.out, p + 1, engine.kept); } catch (RuntimeException e) { x = "an error"; } try { y = "" + t.fingerPrint(); } catch (RuntimeException e) { y = "an error"; } if (!x.equals(y)) throw new IllegalStateException("fingerprint " + x + " and not " + y + " for\n" + t); }
      }
    }
    if (!same(a, b)) throw new IllegalStateException("machine code and interpreter differ in action " + actions[i].getLocation() + " from\n" + s); if (b != null) engine.ahead.compare(i, s, b);
  }
  private Tool tool() { return engine.tool; }
  private interface Say { boolean what() throws Exception; }
  private void said(String name, Engine.Test x, long[] in, int i, int p, TLCState t, Say tlc) {
    int a = engine.look(x, i, p), b = engine.slow(x, in, i, p); String c = "" + a;
    if (a != 2) try { c = tlc.what() ? "1" : "0"; } catch (Exception e) { c = "an error: " + e; }
    if (a != b || !c.equals("" + a)) throw new IllegalStateException(name + ": machine code " + a + ", interpreter " + b + ", TLC " + c + " for\n" + t);
  }
  private static boolean same(List<TLCState> a, List<TLCState> b) { if (a == null || b == null) return a == b; if (a.size() != b.size()) return false; for (int i = 0; i < a.size(); i++) if (!a.get(i).toString().equals(b.get(i).toString())) return false; return true; }
  /** There was no memory for the code. From now on TLC does everything. */
  private boolean off;
  private void stop() { off = full = true; machine = false; done = null; engine.drop(); }
  public void next(Tool tool, INextStateFunctor to, TLCState s) {
    if (in != null && in.next(tool, host, s)) return;
    if (stored()) throw new IllegalStateException("a state that is not from the store");
    if (done != null) if (host == null) done = null; else keep(s);
    if (!off && engine.terms.full) stop();
    if (off) { tool.getNextStates(to, s); return; }
    int parts = engine.parts(s); met += parts;
    if (++seen <= next) {
      if (idle > 0) { idle--; tool.getNextStates(to, s); return; }
      if (taught > ENOUGH + met / SHARE) { next++; tool.getNextStates(to, s); return; }
      engine.learn(s); taught += parts;
      tool.getNextStates(to, s); evaluated += actions.length;
      // Only after the next states are in the queue. While a worker holds a state, the others go on and may reach what lies behind it on
      // longer ways. Then TLCGet("level") is higher there, in TLC too: the longer a worker holds a state, the more often.
      if (seen == next) try { engine.look(s); engine.compile(); taught += engine.wrote(); if (engine.helps()) { machine = MACHINE > 0 && engine.machine(); idle = 0; } else if (++useless > 2) { next = idle = Long.MAX_VALUE; done = null; } else { idle = 9 * seen; next = seen + idle + Math.min(seen, 1000); } } catch (OutOfMemoryError | Terms.Full e) { stop(); }
      return;
    }
    if (alone) { tool.getNextStates(to, s); return; }
    if (machine && !engine.ready()) try { engine.compile(); machine = engine.machine(); } catch (OutOfMemoryError | Terms.Full e) { stop(); tool.getNextStates(to, s); return; } // the store has taken other forms
    engine.terms.again(); long[] in = machine ? engine.read(s, engine.regs) : engine.read(s);
    if (in == null) { // a value of another form: learn from some more states, then compile again
      engine.learn(s); taught += parts; next = seen + Math.min(seen, 1000);
      tool.getNextStates(to, s); evaluated += actions.length;
      return;
    }
    if (machine) { for (int i = 0; i < actions.length; i++) if (engine.go(i)) { compiled++; if (MACHINE == 2) verify(i, s, in); add(i, to, s); } else { evaluated++; if (MACHINE == 2) verify(i, s, in); tool.getNextStates(to, s, actions[i]); } try { engine.make(); } catch (OutOfMemoryError | Terms.Full e) { stop(); } return; }
    for (int i = 0; i < actions.length; i++) {
      List<TLCState> out = engine.run(i, s, in);
      if (out == null || constrained) { evaluated++; tool.getNextStates(to, s, actions[i]); continue; }
      compiled++;
      for (TLCState t : out) to.addElement(s, actions[i], t);
    }
  }
}
