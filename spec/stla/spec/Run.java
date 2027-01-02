package stla.spec;

import java.util.*;
import tlc2.TLCGlobals;
import tlc2.tool.*;
import tlc2.tool.impl.Tool;
import tlc2.value.impl.Value;

/**
 * The next states of a worker. Each action is done completely by its code, or by TLC's evaluator as if there were no code: the code hands
 * its states over only after it has come to its end. All that happens to a state afterwards is up to TLC's `Worker`.
 * Each worker has its own, so nothing here is shared. `-Dstla.compile=false` turns it off.
 */
public final class Run {
  /** Off if somebody says so, and where the system lets nobody write code: in a browser, for example. Then TLC works alone, as if there were no compiler. */
  private static final boolean ON = !"false".equalsIgnoreCase(System.getProperty("stla.compile")) && Machine.works();
  /** 1: machine code; 2: machine code and the interpreter beside it, which must agree; 0: the interpreter alone. */
  static final int MACHINE = Integer.getInteger("stla.compile.machine", 1);
  private boolean machine;
  /** `-Dstla.compile.strict=true`, for tests: whatever is not as it should be ends the run, also if TLC could go on without code. */
  static final boolean STRICT = MACHINE == 2 || Boolean.getBoolean("stla.compile.strict");
  /**
   * What goes wrong while code is made, or while a question is answered, belongs to TLC, which does that part itself. But an error like these that comes out of this package is a mistake here. The results
   * stay right, only slower, so nobody would see it: with `machine=2` it ends the run.
   */
  static void mine(Throwable e) {
    if (MACHINE != 2 || !(e instanceof NullPointerException || e instanceof ClassCastException || e instanceof IndexOutOfBoundsException || e instanceof ArithmeticException || e instanceof NegativeArraySizeException || e instanceof ArrayStoreException || e instanceof UnsupportedOperationException || e instanceof ConcurrentModificationException || e instanceof NoSuchElementException)) return;
    // Those of Java's own classes count for whoever has called them.
    for (StackTraceElement x : e.getStackTrace()) { String c = x.getClassName(); if (c.startsWith("java.") || c.startsWith("jdk.")) continue; if (c.startsWith("stla.spec.")) throw new IllegalStateException("a mistake in the compiler: " + e + " at " + x, e); return; }
  }
  /**
   * So many states come before there is code. The forms are known from the analysis, so more of them would teach nothing.
   *
   * The design follows blood-tla (https://github.com/BeLazy167/blood-tla), Copyright (c) 2026 BeLazy167, MIT license, see spec/LICENSE-blood-tla: all code is made before the search, from docs/engine.md, section 1.
   */
  private static final int FIRST = Integer.getInteger("stla.compile.after", 1);
  /** What several workers count in: there, the first one makes the code while the others go on. */
  private static final int OTHERS = Integer.getInteger("stla.compile.after", 200); private long began;
  /** Null for one of several workers that does not know yet whether it needs code, and as long as it `waits`: until it is time for code, see {@link Few}. `keyed`: whether the engine will need keys. */
  private boolean waits, keyed; private Worker worker;
  private Engine engine; private final Tool tool; private final Action[] actions;
  private long seen, next = FIRST;
  /** Parts of all states that came here, and those that were learnt from, together with the instructions made: learning takes many times as long for each as TLC's own work. So when it has
   *  taken more than its share, TLC goes on alone until it has not. Else a value that has another form in each state would cost more than everything else. */
  private long met, taught; private static final long SHARE = 50, ENOUGH = 200000;
  public long compiled, evaluated;
  private Run(Tool tool) { this.tool = tool; actions = tool.getActions(); waits = kind == ONE && Few.on(); if (kind != LATE && !waits) engine = new Engine(tool, kind == ONE ? Engine.heap() : Engine.share()); if (engine != null) Deopt.engine(engine); if (kind != ONE || !STORE) done = null; }
  /** Whether the store can have states with a view, or up to symmetry. */
  private boolean keyed() { return engine != null ? engine.keyed() : (keyed = Keys.can(tool)); }
  /** It is time for code. All that TLC has done until now is in `done`. */
  private void begin() { waits = false; Few.end(tool); if (COUNTS) count("code after " + (worker.ready() ? worker.generated() : 0) + " states and " + tool.work() + " expressions"); /* a worker that isn't the first one can be here before the ones behind it are made */ try { engine = new Engine(tool, Engine.heap()); if (keyed && !engine.keyed()) { stop(); return; } Deopt.engine(engine); } catch (OutOfMemoryError | RuntimeException x) { mine(x); stop(); } }
  /** While the workers are made, one after the other: one that may get a store; one that works with code of its own; and one that gets this code only when it turns out that there will be no store. */
  private static final int ONE = 0, OWN = 1, LATE = 2; private static int kind;
  /**
   * With several workers, the first one has the store, and the others wait meanwhile. That is an order in which TLC could do the states, too: if the others are too slow to get any. Until the code is ready, all of them work, and keep
   * the states that they have done for the store. With temporal properties the first one begins alone, because their graph has the states in the order of one worker. Without a store, all of them work with code of their own.
   */
  public static Run of(Tool tool, tlc2.util.IStateWriter all, Worker w, boolean plain, tlc2.tool.liveness.ILiveCheck live, tlc2.tool.queue.IStateQueue q) throws java.io.IOException {
    if (TLCGlobals.getNumWorkers() == 1) return of(tool, all, w, plain, live);
    boolean one = w.myGetId() == 0; Store.Queue l = q instanceof Store.Queue ? (Store.Queue) q : null; Run r;
    kind = l == null ? OWN : one ? ONE : l.hope ? LATE : OWN;
    try {
      r = of(tool, all, w, plain, one && l != null ? live : null);
      if (one && l != null) l.hope = r != null && r.host != null && r.done != null;
      if (one && live instanceof Live && (l == null || !l.hope || r.live == null)) ((Live) live).release();
      // Without a store all of them begin at once.
      if (one && r != null && r.waits) if (l != null && l.hope) Few.alone(tool); else r.begin();
      if (l == null || !l.hope) { if (r != null) r.full = true; if (one && l != null && ALONE >= 0) l.begin(w); return r; }
      if (r == null) { r = new Run(tool); r.off = true; } // it has nothing to do with code, but it has to keep its states
    } finally { kind = ONE; }
    r.line = l; r.first = one; if (!one) r.done = new ArrayList<>(); l.runs.add(r); l.workers.add(w);
    if (one) l.begin(w);
    return r;
  }
  /** What the workers have together, if there are several and the first one may get a store; else null. */
  private Store.Queue line; private boolean first;
  /** How many states one of the others has done in TLC's way, in the hope that there will be a store soon. */
  private long hoped; private static final long HOPE = 20L * OTHERS;
  /** What all workers have done; null if one of them has not kept it. The others wait. */
  private java.util.List<TLCState> together() {
    boolean all = true; for (Run r : line.runs) all &= r.done != null; java.util.List<TLCState> l = all ? new ArrayList<>() : null;
    for (Run r : line.runs) { if (all) l.addAll(r.done); r.done = all ? new ArrayList<>() : null; } return l;
  }
  /** `-Dstla.compile.alone=N`, for tests: the first worker does so many states alone as long as there is no store. If these are all, everything that TLC prints has to be the same as with one worker. */
  static final long ALONE = Long.getLong("stla.compile.alone", -1);
  /**
   * The others wait for the first store: for so many states, and so many nanoseconds. For most models it is there before they would have learnt anything, and they cost more than they do. After that time they begin, unless there are temporal
   * properties, where that would be the end of the store: then they wait longer.
   */
  private static final long PATIENCE = 10000000, MORE = 2000000000;
  private boolean patient() { return ALONE >= 0 ? seen < ALONE : (live == null || live.used()) && line.hope && seen < 5L * OTHERS && (seen == 0 || System.nanoTime() - began < (live == null ? PATIENCE : MORE)); }
  /** The first of several workers has no store now: whether the others shall go on. */
  private void others() throws java.io.IOException {
    if (stored()) return; if (full || off) { line.hope = false; line.over = true; }
    if (!line.closed() || patient()) return;
    if (live != null) { live.release(); full = line.over = true; line.hope = false; }
    Few.end(tool); line.open();
  }
  /** Null if TLC shall do everything: also where it counts what it evaluates, or looks at each step. */
  public static Run of(Tool tool, tlc2.util.IStateWriter all, Worker w, boolean plain, tlc2.tool.liveness.ILiveCheck live) {
    Run r = of(tool, all);
    // No symmetry and no view: then the fingerprint is that of the values of the variables, one after the other.
    if (r == null) return r; r.worker = w; Nests.states(() -> w.ready() ? w.generated() : 0);
    r.constrained = tool.getModelConstraints().length + tool.getActionConstraints().length > 0;
    // With temporal properties, the store can have the states. Outside of it all of them are up to TLC, which needs them for its graph.
    if (live instanceof Live && ((Live) live).possible && silent(all) && TLCState.Empty instanceof TLCStateMut && r.done != null && (!((Live) live).keyed || r.keyed())) { r.live = (Live) live; r.host = w; r.alone = r.constrained; return r; }
    // Where the code does not make the fingerprints, TLC would look at the constraints of states that the code has made, with sorted values.
    if (!plain || tool.getViewSpec() != null || Keys.symmetric(tool) || !(TLCState.Empty instanceof TLCStateMut)) {
      // The store can: there, states with the same view, or up to symmetry, have the same key.
      if (plain && TLCState.Empty instanceof TLCStateMut && r.done != null && r.keyed()) { r.host = w; r.alone = r.constrained; return r; }
      return r.constrained ? null : r;
    }
    r.plain = r.host = w; r.implied = tool.getImpliedActions().length > 0; r.checked = tool.getInvariants().length > 0; r.tested = r.constrained || r.implied || r.checked;
    return r;
  }
  /**
   * Whether the store has done the whole run, so that states were compared as a whole. Only the first ones, which TLC has found before there was any code, were compared by their fingerprints. Then the estimate that TLC prints at the end, of how
   * likely it has taken two states for one, says nothing, and TLC would need the fingerprints of all states for it. With `-tool`, for programs that read the output, it stays. `-Dstla.compile.estimate=true` keeps it, too: for tests that
   * compare all lines.
   */
  public static boolean exact(tlc2.tool.fp.FPSet s) { return s instanceof Store.Set && ((Store.Set) s).exact() && !TLCGlobals.tool && !Boolean.getBoolean("stla.compile.estimate"); }
  /**
   * `-Dstla.compile.sum=true`, for tests, with and without the compiler: at the end there is a line with two numbers made from the fingerprints of all states, in whatever order they came. So a state with a wrong value is noticed, also if there are
   * as many states as there should be.
   */
  private static final boolean SUM = Boolean.getBoolean("stla.compile.sum");
  public static void sum(tlc2.tool.ConcurrentTLCTrace t, tlc2.tool.IWorker[] l) throws java.io.IOException {
    if (!SUM) return; if (t instanceof Store.Trace) ((Store.Trace) t).complete(); long n = 0, a = 0, b = 0;
    for (tlc2.tool.IWorker x : l) { Worker w = (Worker) x; w.flush(); Worker.Enumerator e = w.elements(); while (e.hasMoreFP()) { long fp = e.nextFP(); n++; a += fp * Pack.MIX; b ^= (fp ^ fp >>> 29) * Pack.MIX; } e.close(); }
    tlc2.output.MP.printMessage(tlc2.output.EC.GENERAL, n + " states in all: " + Long.toHexString(a) + " " + Long.toHexString(b));
  }
  /** TLC's check of temporal properties, or one that keeps the graph itself, see {@link Live}. That is for one worker, if nobody wants to see TLC's own graph or how often something is evaluated. */
  public static tlc2.tool.liveness.ILiveCheck live(tlc2.tool.liveness.LiveCheck c, ITool tool, tlc2.util.IStateWriter all) {
    if (!ON || LIVE.equals("false") || tlc2.value.impl.Foreign.any || TLCGlobals.getNumWorkers() != 1 && !STORE || TLCGlobals.DFIDMax != -1 || c.getNumChecker() == 0 || TLCGlobals.Coverage.isEnabled() || !silent(all) || !(tool instanceof Tool) || ((Tool) tool).getMode() != Tool.Mode.MC || Large.is((Tool) tool) || Held.in((Tool) tool) || Unsorted.in((Tool) tool, false) || Keys.tells((Tool) tool)) return c;
    if (Boolean.getBoolean("tlc2.tool.liveness.statistics") || Boolean.getBoolean("tlc2.tool.liveness.LiveCheck.debug")) return c;
    Live l = new Live(c, (Tool) tool); if (!l.possible) count("no store: " + l.why); return l.used() && (l.possible || TLCGlobals.getNumWorkers() == 1) ? l : c;
  }
  /** `-Dstla.compile.live=false`: TLC keeps its own graph, and all states of models with temporal properties stay with it. */
  private static final String LIVE = System.getProperty("stla.compile.live", "");
  Live live; private Worker host;
  /** How often all code was written once more for the same forms. */ static int anew;
  /** With constraints and temporal properties, only the store may use the code: see `of`. */
  private boolean alone;
  /** `-Dstla.compile.peek=N`: for tests, with and without the compiler: temporal properties are checked after every N-th state, in turns if there are enough new states and in any case. `-N`: only once, after N states, in any case. */
  public static final int PEEK = Integer.getInteger("stla.compile.peek", 0);
  /** `-Dstla.compile.count=FILE`: what the store has done, one line for each time that it ends. For tests, which want to know whether it did anything. */
  private static final String COUNT = System.getProperty("stla.compile.count"); static final boolean COUNTS = COUNT != null;
  /** For the same report, at the end: states that the store has done by code alone, those where TLC had to do something, how often it was entered, and initial states made by code. */
  static long byCode, byTlc, entered, begun;
/** The same for the time: what the engine is doing now, and how long it has done each of these. Only one thread works at a time, but for the fingerprints at the end. */
static final int OTHER = 0, MAKING = 1, CODE = 2, ASKING = 3, SEARCH = 4, TLC = 5, MOVING = 6, PRINTS = 7, START = 8, LIVENESS = 9, AHEAD = 10, KEYS = 11; private static final String[] DOING = {"other", "making code", "code", "questions", "search", "TLC", "rows again", "fingerprints", "initial states", "temporal", "forms ahead", "keys"};
private static int doing; private static long since = System.nanoTime(); private static final long[] spent = new long[DOING.length], times = new long[DOING.length];
/** Goes on with something else. Answers what it was before. */
static int doing(int k) { if (COUNT == null) return 0; long t = System.nanoTime(); spent[doing] += t - since; since = t; int o = doing; doing = k; times[k]++; return o; }
static { if (COUNT != null) Runtime.getRuntime().addShutdownHook(new Thread(() -> { doing(OTHER); StringBuilder b = new StringBuilder("time:"); for (int i = 0; i < spent.length; i++) b.append(' ').append(DOING[i]).append(' ').append(spent[i] / 1000000).append(" ms (").append(times[i]).append(")").append(i < spent.length - 1 ? "," : ""); count(b.toString()); })); }
static { if (COUNT != null) Runtime.getRuntime().addShutdownHook(new Thread(() -> { count("total: " + byCode + " by code, " + byTlc + " with TLC, entered " + entered + " times, " + begun + " initial states by code"); count("all code written once more: " + anew + " times"); if (MACHINE == 2) count("asked again: " + Live.twice + " answers of temporal properties"); })); }
  /** The same for what TLC's evaluator had to work out: the model, microseconds, how often, why, and what. */
  static void report(Engine e) { if (COUNT != null) synchronized (reports) { reports.add(e); } }
  private static final java.util.List<Engine> reports = new ArrayList<>(); static { if (COUNT != null) Runtime.getRuntime().addShutdownHook(new Thread(() -> { java.util.List<Engine> l; synchronized (reports) { l = new ArrayList<>(reports); } for (Engine e : l) says(e); })); }
  private static void says(Engine e) { for (String s : e.terms.report()) count("question\t" + e.tool.getRootName() + "\t" + s); if (e.comp.q.joins > 0) count("unions put together: " + e.comp.q.joins + (e.comp.q.checks > 0 ? ", compared: " + e.comp.q.checks : "")); for (String s : e.comp.calls.report()) count("function\t" + e.tool.getRootName() + "\t" + s); for (String s : e.comp.q.report()) count("evaluator\t" + e.tool.getRootName() + "\t" + s); }
  /** Nobody needs this engine any more: its reports are written now, so that it does not stay in memory until the end. Not under the lock of the list: `count` takes the one of this class, and whoever makes an engine in `late` has that one and waits for the list. */
  private static void gone(Engine e) { if (COUNT != null) { boolean had; synchronized (reports) { had = reports.remove(e); } if (had) says(e); } Deopt.gone(e); }
  /** For tests: what was found out about a class with operators of the user's, see `Ours.look`. */
  public static void said(Class<?> c, String why) { count("class " + c.getName() + ": " + (why.isEmpty() ? "harmless" : why.startsWith("~") ? "harmless, but " + why.substring(1) : "not harmless, " + why)); if (why.startsWith("~")) return; if (!why.isEmpty() && Deopt.ON) Deopt.once("no code", "", "", "the class " + c.getName() + " of the user's: " + why); }
  static synchronized void count(String s) { if (COUNT != null) try (java.io.FileWriter w = new java.io.FileWriter(COUNT, true)) { w.write(s + "\n"); } catch (java.io.IOException e) { } }
  /** TLC's set of fingerprints and its queue. With the compiler, the store can take their place for a while. */
  /** With one worker, TLC's set of fingerprints, made when it gets the first one that the small table has no room for; null if TLC has to make it now. See {@link Handful}. */
  public static tlc2.tool.fp.FPSet set(tlc2.tool.fp.FPSetConfiguration c, String dir, String file) { if (!ON || !STORE) return null; Handful h = Handful.late(c, dir, file); try { return h == null ? null : new Store.Set(h); } catch (java.rmi.RemoteException e) { return null; } }
  public static tlc2.tool.fp.FPSet set(tlc2.tool.fp.FPSet s) throws java.rmi.RemoteException { return ON && STORE ? Store.Set.of(s) : s; }
  /** All workers are there, and none has begun. With several, only the first one may put fingerprints into the small table, see {@link Handful}. */
  public static void workers(tlc2.tool.fp.FPSet s, tlc2.tool.queue.IStateQueue q) throws java.io.IOException { if (TLCGlobals.getNumWorkers() == 1 || !(s instanceof Store.Set)) return; Handful h = ((Store.Set) s).tlc; if (q instanceof Store.Queue) ((Store.Queue) q).has(h); else h.all(); }
  public static tlc2.tool.queue.IStateQueue queue(tlc2.tool.queue.IStateQueue q) { return ON && STORE ? Store.Queue.of(q) : q; }
  /** `-Dstla.compile.store=false`: all states stay with TLC. */
  static final boolean STORE = !"false".equals(System.getProperty("stla.compile.store"));
  public static tlc2.tool.ConcurrentTLCTrace trace(String dir, String file, TraceApp t) throws java.io.IOException { return ON && STORE ? new Store.Trace(dir, file, t) : new tlc2.tool.ConcurrentTLCTrace(dir, file, t); }
  /** After leaving the store, TLC does so many states before the next try. */
  private static final int AGAIN = Integer.getInteger("stla.compile.again", 1000);
  private long enter; private int wait = AGAIN; private Store in;
  /** There is no memory for all states, so there is no other try. */
  boolean full;
  /** All states that TLC has done, for the store: as long as there are not many of them, they are not large, and it was TLC alone. */
  private java.util.List<TLCState> done = new ArrayList<>(); private static final long MOST = Math.min(100000, Engine.share() >> 14);
  /** Bytes that these states may still take. */
  private long left = Engine.share() / 32;
  private void keep(TLCState s) {
    // Several workers have one part of the memory together: all of them only do some states each before there is a store.
    if (line != null) left = line.left.get(); long had = left; try { keep1(s); } finally { if (line != null) line.left.addAndGet(left - had); }
  }
  private void keep1(TLCState s) {
    if (done.size() < MOST) { left -= 100; for (tla2sany.semantic.OpDeclNode v : s.getVars()) if (left > 0) weigh((tlc2.value.impl.Value) s.lookup(v.getName())); }
    if (done.size() >= MOST || left <= 0) done = null; else done.add(s);
  }
  /** Takes a value off `left`: more than its bytes are, also where values share parts. Those that have no number in a state can hold anything, so they take all. */
  private void weigh(tlc2.value.impl.Value v) {
    left -= 64;
    if (v instanceof tlc2.value.impl.TupleValue) weigh(((tlc2.value.impl.TupleValue) v).elems);
    else if (v instanceof tlc2.value.impl.RecordValue) weigh(((tlc2.value.impl.RecordValue) v).values);
    else if (v instanceof tlc2.value.impl.FcnRcdValue) { tlc2.value.impl.FcnRcdValue f = (tlc2.value.impl.FcnRcdValue) v; weigh(f.values); if (f.domain != null) weigh(f.domain); }
    else if (v instanceof tlc2.value.impl.SetEnumValue) { tlc2.value.impl.ValueVec l = ((tlc2.value.impl.SetEnumValue) v).elems; left -= 32L * l.size(); for (int i = 0; i < l.size() && left > 0; i++) weigh(l.elementAt(i)); }
    else if (v instanceof tlc2.value.impl.FcnLambdaValue && ((tlc2.value.impl.FcnLambdaValue) v).hasRcd()) weigh(((tlc2.value.impl.FcnLambdaValue) v).getRcd()); // TLC has worked out all of its values, see `Compiler.lists`
    else if (!Engine.listed(v)) left -= Terms.keeps(v) ? 64L * Compiler.bound(v) : left; // TLC has a list of it by now
  }
  private void weigh(tlc2.value.impl.Value[] l) { left -= 32L * l.length; for (int i = 0; i < l.length && left > 0; i++) weigh(l[i]); }
  /**
   * Between two states: goes on in the store if the code is ready. Afterwards the worker takes the next state from the queue as always: one
   * that TLC has to do itself, or none if all are done.
   */
  public void store(Worker w, tlc2.tool.fp.FPSet s, tlc2.tool.queue.IStateQueue q, tlc2.tool.ConcurrentTLCTrace t) throws java.io.IOException {
    if (line != null && !first) return;
    if (host == null || !(s instanceof Store.Set) || !(q instanceof Store.Queue) || !(t instanceof Store.Trace)) { if (line != null) { full = true; others(); } return; }
    try { store((Store.Set) s, (Store.Queue) q, (Store.Trace) t, w); } finally { if (line != null) others(); }
  }
  private void store(Store.Set s, Store.Queue q, Store.Trace f, Worker w) throws java.io.IOException {
    if (tlc2.value.impl.Foreign.any) { foreign(); return; }
    if (in != null && f.store == null) { // it was left in the middle of a state
      out();
    }
    if (in == null) {
      if (live != null && !live.used()) full = true;
      if (!machine || !engine.ready() || seen < enter || full) return;
      if (line != null) { if (!line.closed() && !line.close(w)) { if (line.deep()) { full = true; line.hope = false; } return; } done = together(); }
      if (tlc2.value.impl.Foreign.any) { foreign(); return; } // one of the others has made such a value while this one waited for them
      Store.why = "other reasons"; in = Store.enter(this, engine, w, s, q, f, done); if (in == null && Deopt.ON) Deopt.once("store", "", "", "it can't begin: " + Store.why);
      if (in == null) { if (line != null && !q.wanted()) line.hope = false; out(); return; }
      entered++;
    }
    doing(SEARCH); try { in.run(); } finally { doing(TLC); }
    if (f.store == null) out();
  }
  /** The user has a class of his own that extends one of TLC's values: from here on TLC does everything, see `Foreign`. That is only noticed between two states, and in `Store.seen`, before a value of that class can get into a row. What the code still says about the present state is about expressions that don't come to such a value. */
  private void foreign() throws java.io.IOException {
    if (off && in == null) return; if (stored()) in.leave(); in = null; stop(); if (live != null) live.release(); if (Deopt.ON) Deopt.once("no code", "", "", "a class of the user's own that extends a value"); count("a class of the user's own: TLC goes on alone");
  }
  /** For `Tool.getState`: the initial state with this fingerprint, if the store has found it for a trace; else null. */
  public static TLCState first(Tool t, long fp) {
    Store.Beginning b = Store.start; if (b == null || b.tool != t || b.print != fp) return null;
    if (MACHINE == 2) { Store.start = null; try { TLCStateInfo x = t.getState(fp); if (x == null || !x.state.equals(b.state) || !x.state.toString().equals(b.state.toString())) throw new IllegalStateException("the trace begins with another state than\n" + b.state); count("the first state of a trace is TLC's"); } finally { Store.start = b; } }
    return b.state.copy();
  }
  /** Whether a store could begin with all initial states. */
  public boolean first(tlc2.tool.fp.FPSet s, tlc2.tool.queue.IStateQueue q, tlc2.tool.ConcurrentTLCTrace t) { return host != null && !full && (live == null || live.used() && live.possible && !live.keyed && !live.loudNodes && !live.orderedNodes && live.done == 0) && in == null && !off && (engine == null ? !keyed : engine.keys == null) && actions.length > 0 && s instanceof Store.Set && q instanceof Store.Queue && t instanceof Store.Trace; }
  /** For `ModelChecker`: whether the store can have the behavior graph for temporal properties, too. */
  public boolean lives() { return live != null; }
  /** Takes all initial states into the store, with the numbers and forms that they have in `x`. False if that is not possible; then nothing has changed. */
  public boolean first(tlc2.tool.fp.FPSet s, tlc2.tool.queue.IStateQueue q, tlc2.tool.ConcurrentTLCTrace t, Start x) {
    if (!first(s, q, t)) return false; Engine e = x.engine(); e.comp.keys = null;
    try { in = Store.first(this, e, host, (Store.Set) s, (Store.Queue) q, (Store.Trace) t, x); } catch (OutOfMemoryError | Terms.Full y) { in = null; }
    if (in == null) return false; if (line != null) line.begin(host); if (engine != null) engine.leave(); waits = false; engine = e; Deopt.engine(e); done = null; machine = true; entered++; return true;
  }
  /**
   * The store had no more room, but TLC has all states now, and most of the memory was for states that are done and for values that only stood in those. So an engine begins anew, with no value, and learns from the next states; then there is another store with rows for the states that wait
   * and only fingerprints of the others, see `Store.old`. Then two states can count as the same one if they have the same fingerprint, but no more often than in TLC, which goes on in this way without the store.
   */
  private void again() {
    Engine e = engine; in = null; tests = null; from = null; e.leave(); gone(e); if (Deopt.ON) Deopt.once("store", "", "", "it begins again, with fingerprints for the states that are done"); count("once more: after " + byCode + " states by code");
    // With a view or symmetry the new one needs a way to the keys, too: without it, states that count as the same one would all be new.
    boolean keyed = e.keys != null; try { engine = null; engine = new Engine(tool, Engine.heap()); if (keyed && !engine.keyed()) { stop(); return; } Deopt.engine(engine); } catch (OutOfMemoryError | RuntimeException x) { mine(x); engine = e; stop(); return; }
    machine = false; seen = 0; next = FIRST; met = taught = 0; enter = 0; due = null; more = false;
    // Several workers: the others wait once more, as for the first store. Nobody has kept the states that are done.
    if (line != null) { for (Run r : line.runs) r.done = null; began = System.nanoTime(); }
  }
  // What TLC takes back costs as much as all states so far, so there must not be many tries.
  private void out() { if (in != null) { done = null; boolean more = in.full && in.anew() && live == null; full |= in.full && !more || live != null; if (more) { again(); return; } if (line != null) { line.hope = false; for (Run r : line.runs) r.done = null; } } in = null; enter = seen + wait; if (!Store.TEST && wait < 1 << 24) wait *= 4; }
  /** For `Worker`: whether the store has put the present state into its behavior graph. */
  public boolean lived() throws java.io.IOException { if (tlc2.value.impl.Foreign.any && stored()) in.leave(); return stored() && live != null && in.lived(); }
  /** For `Worker`: whether the store keeps the next states of the present state, so that TLC does not need its own set of them. */
  public boolean counts() { if (!stored()) return false; in.counts(); return true; }
  /** For `Worker`: whether the store is in use; whether it has a state; and that it writes down where a new state came from. */
  public boolean stored() { return in != null && in.used(); }
  public boolean seen(long fp, TLCState s) throws java.io.IOException { return in.seen(fp, s); }
  /** The same for a next state outside of the constraints, for which TLC never asks. */
  public void outside(TLCState s) { if (stored() && !tlc2.value.impl.Foreign.any) in.outside(s); }
  /** For `Worker`: whether the code knows that all invariants hold for the state that was just looked for, or, if `step`, all implied actions for the step to it. */
  public boolean holds(TLCState s, boolean step) { return stored() && in.holds(s, step); }
  public boolean wrote(TLCState s) throws java.io.IOException { if (!stored()) return false; in.wrote(s); return true; }
  // With a small `-maxSetSize`, TLC refuses sets that the code would make. A set of at most 63 members never gets there if the limit is 64 or more.
  private static Run of(Tool tool, tlc2.util.IStateWriter all) { return can(tool, all) ? new Run(tool) : null; }
  /** Whether the other workers stand still while this one works. */
  boolean still() { return line != null && first && line.closed(); }
  /**
   * A state has failed, see {@link Turns}. In the store one state is done after the other, and the other workers have stood still. So before an error is reported, they go on, and there is no store any more. No worker makes code now: the end comes soon, and until then all of them should be as fast as in TLC.
   */
  void release() throws java.io.IOException { release(false); }
  /** `out`: the error is printed already, with its trace, see `Live.forget`. */
  void release(boolean out) throws java.io.IOException {
    if (!still()) return;
    if (stored()) { if (in instanceof Store) ((Store) in).begins(); in.leave(); } full = line.over = true; line.hope = false; if (live != null) if (out) live.forget(); else live.release(); for (Run r : line.runs) r.off = true;
    count("an error: the others go on"); line.release();
  }
  /** TLC's error for a state that may come from here, see {@link Exact}; null if it has to stay as it is. `r`: null if there is no code for the steps; the initial states can come from code all the same. */
  public static Exact exact(Run r, Tool tool, tlc2.tool.liveness.ILiveCheck live, boolean dump, tlc2.tool.ConcurrentTLCTrace trace, tlc2.tool.queue.IStateQueue q, Exact.Records file, TLCState s, TLCState t, Throwable e, int what, int places) throws java.io.IOException {
    if (!EXACT || what != Exact.SHOWN && !(e instanceof RuntimeException) || (r == null || r.engine == null && !r.had) && !Start.gave) return null; if (trace instanceof Store.Trace) ((Store.Trace) trace).complete(); tlc2.tool.queue.IStateQueue d = q instanceof Store.Queue ? ((Store.Queue) q).disk : q;
    return Exact.of(tool, live, file, TLCGlobals.getNumWorkers() == 1 && d instanceof tlc2.tool.queue.DiskStateQueue ? ((tlc2.tool.queue.DiskStateQueue) d).written : null, dump, s, t, e, what, places);
  }
  /** `-Dstla.compile.exact=false`: an error is about the states that the code has made. */
  static final boolean EXACT = !"false".equals(System.getProperty("stla.compile.exact"));
  /** Whether nobody is told of the states. Only TLC's own class counts for that: one of the user's (`-dump class,NAME`) can say that it does nothing, and TLC calls it for each state all the same. */
  public static boolean silent(tlc2.util.IStateWriter w) { return w instanceof tlc2.util.NoopStateWriter; }
  /** Whether TLC itself writes the states down. With a class of the user's, TLC does everything: that can print, keep the states, and say something else each time it is asked. So nobody asks it more often than TLC does. */
  private static boolean own(tlc2.util.IStateWriter w) { return w.getClass() == tlc2.util.StateWriter.class || w.getClass() == tlc2.util.DotStateWriter.class; }
  /** Whether any code may be made. */
  static boolean can(Tool tool, tlc2.util.IStateWriter all) {
    String s = !ON ? "the compiler is off" : tlc2.value.impl.Foreign.any ? "a class of the user's own that extends a value" : (kind == ONE ? Engine.heap() : Engine.share()) < Engine.LEAST ? "too little memory" : tool.getActions().length > Engine.ACTIONS ? "too many actions" : TLCGlobals.setBound < Questions.LIMIT ? "a small -maxSetSize"
        : !silent(all) && !own(all) ? "a class of the user's writes the states" : all.isConstrained() ? "states outside of the constraints are written down" : TLCGlobals.Coverage.isEnabled() ? "coverage" : tool.getMode() != Tool.Mode.MC ? "no model checking" : Large.is(tool) ? "a large specification" : Held.in(tool) ? "a function or a filter with a body that somebody notices" : null;
    if (s == null) return !Unsorted.in(tool, !silent(all)); if (Deopt.ON) Deopt.once("no code", "", "", s); return false;
  }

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
    if (constrained && !clear(i)) { compiled--; evaluated++; if (Deopt.ON) Deopt.action(engine, i, "a constraint or another check that TLC has to look at"); tool.getNextStates(to, s, actions[i]); return; }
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
      if (f != null) try { fp = f.of(engine.out, p + 1, engine.kept); } catch (RuntimeException | StackOverflowError | OutOfMemoryError e) { mine(e); f = null; }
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
  void verify(int i, TLCState s, long[] in) { int o = Hush.mute(); try { verify1(i, s, in); } finally { Hush.back(o); } }
  private void verify1(int i, TLCState s, long[] in) {
    List<TLCState> a = engine.run(i, s, in), b = null;
    if (engine.done) {
      b = new ArrayList<>();
      for (int p = 2; p < engine.out[0]; p = engine.after(i, p)) {
        TLCState t = engine.state(i, s, p); b.add(t); Print f = engine.print(i, p);
        if (plain != null && tested) {
          Engine.Tests x = engine.tests(i, p, 1); Tool l = tool;
          if (x != null) { // there are no more than some thousand of them
          said("the constraints", x.model, in, i, p, t, () -> l.isInModel(t) && l.isInActions(s, t));
          said("the implied actions", x.implied, in, i, p, t, () -> { for (Action y : l.getImpliedActions()) if (!l.isValid(y, s, t)) return false; return true; });
          said("the invariants", x.valid, in, i, p, t, () -> { for (Action y : l.getInvariants()) if (!l.isValid(y, t)) return false; return true; });
          }
        }
        if (f != null && plain != null) { String x, y; try { x = "" + f.of(engine.out, p + 1, engine.kept); } catch (RuntimeException e) { x = "an error"; } try { y = "" + t.fingerPrint(); } catch (RuntimeException e) { y = "an error"; } if (!x.equals(y)) throw new IllegalStateException("fingerprint " + x + " and not " + y + " for\n" + t); }
      }
    }
    if (b == null && engine.gave) return; // more next states than the list may have: TLC takes them one after the other
    if (!same(a, b)) throw new IllegalStateException("machine code and interpreter differ in action " + actions[i].getLocation() + " from\n" + s); if (b != null) engine.judge.compare(i, s, b);
  }
  /** One of several workers begins with code of its own: it has waited for the store long enough. */
  private void late() { synchronized (Run.class) { if (Engine.share() < Engine.LEAST) off = true; else engine = new Engine(tool, Engine.share()); } }
  private interface Say { boolean what() throws Exception; }
  private void said(String name, Engine.Test x, long[] in, int i, int p, TLCState t, Say tlc) {
    int a = engine.look(x, i, p), b = engine.slow(x, in, i, p); String c = "" + a;
    if (a != 2) try { c = tlc.what() ? "1" : "0"; } catch (Exception e) { c = "an error: " + e; }
    if (a != b || !c.equals("" + a)) throw new IllegalStateException(name + ": machine code " + a + ", interpreter " + b + ", TLC " + c + " for\n" + t);
  }
  private static boolean same(List<TLCState> a, List<TLCState> b) { if (a == null || b == null) return a == b; if (a.size() != b.size()) return false; for (int i = 0; i < a.size(); i++) if (!a.get(i).toString().equals(b.get(i).toString())) return false; return true; }
  /** There was no memory for the code, or it would only ask. From now on TLC does everything. */
  private boolean off;
  /** Something is not as it should be while code is made. Nothing of it was used yet, so TLC goes on without code. */
  private void mistake(IllegalStateException e) { slip(e, "while code was made"); stop(); }
  /** A mistake that shows itself where nothing of its result was used yet: what it was about is left to TLC, and the run goes on. For tests, it ends the run. */
  static void slip(IllegalStateException e, String when) { if (STRICT) throw e; if (COUNTS) count("MISTAKE " + when + ": " + e.getMessage()); if (Deopt.ON) Deopt.once("mistake", "", "", when + ": " + e.getMessage()); }
  /** `-Dstla.compile.slip=N`, for tests: every N-th piece of code that is made, and every N-th answer, has such a mistake. Not with `strict`. */
  private static final int SLIP = Integer.getInteger("stla.compile.slip", 0); private static int slips;
  static void slips() { if (SLIP > 0 && ++slips % SLIP == 0) throw new IllegalStateException("a mistake for a test"); }
  /** `-Dstla.compile.fail=N`, for tests: when the store comes to such a place for the N-th time, something fails there, `-Dstla.compile.fail.with=memory`, `mistake` or anything else. */
  private static final int FAIL = Integer.getInteger("stla.compile.fail", 0); private static final java.util.concurrent.atomic.AtomicInteger FAILS = new java.util.concurrent.atomic.AtomicInteger();
  static void fails() {
    if (FAIL <= 0 || FAILS.incrementAndGet() != FAIL) return; String s = System.getProperty("stla.compile.fail.with", "");
    if (s.equals("memory")) throw new OutOfMemoryError("for a test"); if (s.equals("mistake")) throw new IllegalStateException("for a test"); throw new UnsupportedOperationException("for a test");
  }
  /** TLC goes on alone for good. So all that the engine has is free again: its values can take a quarter of the memory. The code of the invariants has them, too. */
  private void stop() { off = full = true; machine = false; if (line == null) done = null; tests = null; from = null; Engine e = engine; if (e == null) return; e.leave(); gone(e); engine = null; had = true; if (line == null) Kept.none(); }
  /** Whether there was one. */ private boolean had;
  /** The state after which code is to be made, and whether more of it is wanted. */
  private TLCState due; private boolean more;
  /**
   * For `Worker`, when TLC is through with a state: makes the code. Before that, the next states are in the queue already, but the state itself is not in the behavior graph. If another worker takes one of them meanwhile and fails there, the
   * graph evaluates the same once more, and TLC ends with another exit code. In TLC there is hardly any time for that.
   */
  public void finish() {
    TLCState s = due; due = null; boolean m = more; more = false; if (engine == null || off || tlc2.value.impl.Foreign.any) return;
    if (s != null) try { if (live != null && engine.codes == null) Tests.fair(live, engine); engine.look(s); if (engine.useful()) { taught += engine.wrote(); machine = MACHINE > 0 && engine.machine(); } else stop(); } catch (OutOfMemoryError | Terms.Full e) { stop(); } catch (IllegalStateException e) { mistake(e); }
    else if (m) try { engine.make(); } catch (OutOfMemoryError | Terms.Full e) { stop(); }
  }
  public void next(Tool tool, INextStateFunctor to, TLCState s) {
    if (in != null && in.next(tool, host, s)) return;
    if (stored()) throw new IllegalStateException("a state that is not from the store");
    if (tlc2.value.impl.Foreign.any) { if (!off) stop(); done = null; if (Deopt.ON) { Deopt.tlc++; Deopt.add("state", "", "", "a class of the user's own that extends a value"); } tool.getNextStates(to, s); return; }
    if (done != null) if (line != null ? line.over : host == null) done = null; else keep(s);
    if (waits) { if (Few.over(tool, worker.generated())) begin(); else { if (Deopt.ON) { Deopt.tlc++; Deopt.add("state", "", "", "few states so far"); } tool.getNextStates(to, s); return; } }
    if (engine == null && !off && !(line.hope && ++hoped < HOPE)) late();
    if (engine == null || off || Turns.counting()) { if (Deopt.ON) { Deopt.tlc++; if (engine == null) Deopt.add("state", "", "", "another worker makes the code"); } tool.getNextStates(to, s); return; }
    if (engine.terms.full || engine.terms.share.tight()) { if (Deopt.ON) { Deopt.tlc++; Deopt.once("no code", "", "", "no room for more values"); } stop(); tool.getNextStates(to, s); return; }
    int parts = engine.parts(s); met += parts;
    if (++seen == 1) began = System.nanoTime();
    if (seen <= next) {
      if (Deopt.ON) { Deopt.tlc++; Deopt.add("state", "", "", "before there is code"); }
      if (taught > ENOUGH + met / SHARE) { next++; tool.getNextStates(to, s); return; }
      engine.learn(s); taught += parts;
      tool.getNextStates(to, s); evaluated += actions.length;
      // Only after the next states are in the queue. While a worker holds a state, the others go on and may reach what lies behind it on
      // longer ways. Then TLCGet("level") is higher there, in TLC too: the longer a worker holds a state, the more often.
      // What the others would do meanwhile is not worth much: the store needs a small part of that time for it. And it needs to know all of these states.
      if (seen == next && first && line.hope && !line.closed()) line.close(host);
      if (seen == next) due = s;
      return;
    }
    if (alone) { if (Deopt.ON) { Deopt.tlc++; Deopt.add("state", "", "", "only the store may have code, because of constraints and temporal properties"); } tool.getNextStates(to, s); return; }
    if (machine && !engine.ready()) try { engine.compile(); machine = engine.machine(); } catch (OutOfMemoryError | Terms.Full e) { stop(); } catch (IllegalStateException e) { mistake(e); } if (off) { tool.getNextStates(to, s); return; } // the store has taken other forms
    engine.level = s.getLevel(); engine.terms.again(); long[] in = machine ? engine.read(s, engine.regs) : engine.read(s);
    if (in == null) { // a value of another form: learn from some more states, then compile again
      if (Deopt.ON) { Deopt.tlc++; Deopt.add("state", "", "", "a value of another form"); }
      engine.learn(s); taught += parts; next = seen + Math.min(seen, 1000);
      tool.getNextStates(to, s); evaluated += actions.length;
      return;
    }
    if (machine) { long asked = evaluated; for (int i = 0; i < actions.length; i++) if (engine.go(i)) { compiled++; if (MACHINE == 2) verify(i, s, in); add(i, to, s); } else { evaluated++; if (Deopt.ON) Deopt.action(engine, i, engine.codes[i], engine.regs[0]); if (MACHINE == 2) verify(i, s, in); tool.getNextStates(to, s, actions[i]); } if (evaluated == asked) Deopt.code++; else if (evaluated - asked == actions.length) Deopt.tlc++; else Deopt.partly++; more = true; return; }
    for (int i = 0; i < actions.length; i++) {
      List<TLCState> out = engine.run(i, s, in);
      if (out == null || constrained) { evaluated++; tool.getNextStates(to, s, actions[i]); continue; }
      compiled++;
      for (TLCState t : out) to.addElement(s, actions[i], t);
    }
  }
}
