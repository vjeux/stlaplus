package stla.spec;

import java.util.*;
import java.util.function.BooleanSupplier;
import tlc2.TLCGlobals;
import tlc2.tool.INextStateFunctor;
import tlc2.tool.impl.Tool;
import tlc2.tool.queue.*;
import tlc2.util.IdThread;

/**
 * With several workers, one that has failed lets the others go on for a while before it reports that. In Java's TLC it takes some milliseconds until the first error is out, because Java has to load what it needs for the text, and the others go on meanwhile. One of them can come to another error or a violated invariant, and whoever is
 * first reports it and decides how the run ends. This program fails at once, so its users would see endings that nobody sees in Java, although TLC's rules allow them.
 *
 * No clock is used for that, because it doesn't matter how fast this program is. What counts are the expressions that the others work out, all of them together: that is a line, and each error has a place in it, see {@link Failed#place}. As long as nobody has got to the first of these places, the others take states from the queue. Then
 * they wait, and the one with the first place reports. The numbers were measured in Java's TLC, see `spec/WHY.md`, and `tests/spec/Races.java` writes models with two ends.
 *
 * After the report the others go on for as long as TLC needs for the trace, if that can be noticed, see {@link #reported}.
 *
 * Nobody waits if there is nothing to do, and in no case for more than a second or two. If there is a store, the others have stood still until then, see {@link Run#release}.
 */
public final class Turns {
  /** `-Dstla.turns=N`, for tests: the text of an error takes N times as long; 0: whoever fails reports that at once. */
  private static final double TIMES = Double.parseDouble(System.getProperty("stla.turns", "1"));
  /** Milliseconds that Java needs for the text of its first error; for the first value in one; and for the first place of an expression in one. From the report to the end of the trace it takes `ONE` more if that is only an initial state, else `TRACE`, and `STATES` times the root of how many states are in it, because Java gets faster while it prints them. If there was a trace before, it only takes `LATER`, and `NEXT` for each state, as long as that is less. */
  private static final double TEXT = .9, VALUE = 1.8, PLACE = 5.1, ONE = 4, TRACE = 12, STATES = 1.35, LATER = 3, NEXT = .05;
  /** Milliseconds that a worker needs to find the way to a violated temporal property: `FOUND`, and `READ` for each state in the graph, because it reads all of it. */
  private static final double FOUND = 1, READ = .008;
  /** What each state costs beside the expressions in it; and for each temporal formula that brings a graph of its own with it, and once more if that has a tableau, because then the workers look for a violation themselves. Java translates what makes the graphs, too: after `WARM` states they cost half as much. */
  private static final int BASE = 10, GRAPH = 90, TABLEAU = 50, WARM = 200;
  /** How many expressions Java's workers work out in a millisecond: `FAST` times a root of all that was worked out before, as long as Java still translates, up to `MOST`. All of them together are hardly faster than a few. */
  private static final double FAST = 250, ROOT = .3, MOST = 250000;
  /** Something that is violated is reported at once, unless its state had so many times as many next states as others: then the others get as far in TLC as that takes. */
  private static final int WIDE = 4;
  /** If there were fewer initial states than workers, and no more states than workers so far, others have yet to begin, and in Java that takes them as long as one that works already needs for so many expressions. So what is violated in the first states is mostly reported before they find anything. */
  private static final int WAKE = 1250;
  /** With so many states and a behavior graph, something that is violated is reported at once in any case: the others can only go on with TLC's own queue and graph, and it would take longer to make these than TLC takes for the trace. States that still wait count as well. */
  private static final int MANY = 1 << 14;

  /** A state that takes more expressions than this goes on without counting all of them: that is more than any error gets, and nobody should have to wait for it. */
  static final int LONG = 100000;

  private final IStateQueue queue; private final int workers = TLCGlobals.getNumWorkers(); private final Set<Tool> tools = Collections.newSetFromMap(new IdentityHashMap<>()); private final IdThread[] who = new IdThread[workers];
  /** For each worker: the number of its state, for those that were begun since one has failed; or one of these: it looks for one, it has had one since before, or it has failed. Each has a line of memory for itself, because these are written for every state. */
  private final int[] in = new int[workers << LINE]; private static final int LINE = 5, LOOKS = 0, BEFORE = -1, FAILED = -2;
  /** What the states with these numbers took, for those that are done; and what all up to one took, for the first `full` ones, which all are. */ private double[] took = new double[256], sum = new double[256]; private int full;
  /** See `GRAPH`. */ private int graphs; /** How many states can be done side by side at the moment, beside the one that has failed first. */ private int side = workers - 1; /** Whether what the others come to after the report is reported, too: with `-continue`, or if a worker can find a violated temporal property itself, see `LiveCheck.addNextState`. */ private boolean finds = TLCGlobals.continuation;
  /** With `-continue`, for each time that something violated is printed: where in the line its worker asked for the right to do that, and where it is through. Nobody else can print until then. */ private final List<double[]> prints = new ArrayList<>();
  /** The same while the others stood still: how many states were done then, and how many milliseconds it takes. In TLC the others go on meanwhile, so they are ahead of the first error by then. The last ones are enough: more than that no error gets. */ private final ArrayDeque<double[]> alone = new ArrayDeque<>(); private static final int ALONE = 64;
  /** How often that was. */ private long alones; /** Whether a trace was printed already. */ private boolean traced;
  /** How many wait until the error is reported. */ private int held;
  /** How many expressions each worker has worked out since one has failed: where it is by a clock of its own. The time that it had nothing to do counts as well, see `takes`. */ private final double[] clock = new double[workers]; private static final long HOLD = 20000000;
  private int begun, done; /** Next states of these. */ private long made; /** All that is done: these states, and those that somebody had before. */ private double line, old;
  /** States that were done when the first one failed, and whether some of the others had yet to begin. */ private long before; private boolean wakes;
  /** Whether one has failed. */ private volatile boolean counts;
  /** How far the others go on after the report, and until when they wait for it. */ private double after = -1; private long until;

  /** What TLC does with a next state beside the expressions in it, for example its fingerprint, as so many expressions. */ private static final int EACH = 50;
  /** With more than this nobody counts on: that takes the others longer than anybody waits for them. */ static final long ENOUGH = 2000000;
  /** One that has failed: the number of its state; what this took, in expressions, or, if it is below 0, for how many next states; the milliseconds for the text; and how many could be done side by side then: more of them later don't move its place. */
  private final class Failed {
    final int number, beside = side; final double work, time; Failed(int k, double w, double t) { number = k; work = w; time = t; }
    /** The others are in the middle of something when a state is taken from the queue, and go on while this worker comes to its error. So what its own state took counts for each of them. */
    double place() { double m = mean(), s = start(number, m) + beside * (work >= 0 ? work : Math.max(0, -work * each(m) - (wakes ? WAKE : 0))); return Math.max(lead(m), free(s + far(before * m + s, TIMES * time, beside))); }
  }
  private final List<Failed> failed = new ArrayList<>();
  private Turns(IStateQueue q) { queue = q; }

  /**
   * Something that is violated was reported at once, because nobody else can find anything that matters. But how many states there are at the end can be seen, and in TLC the others go on until the trace is out. So they do that here, too, when everything is printed: then nobody can get in front of the error, and the trace is as it is. They also get what they would have had while this
   * worker was still looking at its state, if they have stood still then. `-Dstla.turns.numbers=false`: they stop at once.
   */
  private static final class Later { final int me; final long next, states, starts; final Run run; final java.util.function.LongSupplier cost; Later(int m, long n, long s, long b, Run r, java.util.function.LongSupplier c) { me = m; next = n; states = s; starts = b; run = r; cost = c; } }
  /** One for each worker: two of them can come to an error at the same time, and only the one that reports asks for its own. */ private final Later[] later = new Later[workers]; private static final boolean NUMBERS = !"false".equals(System.getProperty("stla.turns.numbers")) && Run.ALONE < 0;
  private void goOn(Later l, int states) {
    boolean still = l.run != null && l.run.still(); long exact = still ? l.cost.getAsLong() : -1; double own;
    synchronized (this) {
      if (queue instanceof Store.Queue && ((Store.Queue) queue).wanted()) return; begins(l.me, l.next, l.states, l.starts); until = Long.MAX_VALUE;
      own = !still ? 0 : side * Math.max(0, (exact >= 0 ? exact + EACH * l.next : Math.max(1, l.next) * each(mean())) - (wakes ? WAKE : 0));
    }
    out = true; if (still) try { l.run.release(true); } catch (java.io.IOException e) { throw new java.io.UncheckedIOException(e); } reported1(true, states, own);
  }
  /** From now on the expressions count: the first one has failed. */
  private void begins(int me, long next, long states, long starts) { for (IdThread x : who) if (x != null) x.work = 0; through(me, next); in[me << LINE] = FAILED; side = 1; side(); before = states; wakes = states <= workers && starts < workers; for (Tool x : tools) { Few.end(x); x.tells(true); } counts = true; }
  private static Turns last;
  /** For the workers of one queue; null if there is only one of them. */
  public static synchronized Turns of(IStateQueue q, Tool t) { if (TLCGlobals.getNumWorkers() == 1 || TIMES == 0) return null; if (last == null || last.queue != q) last = new Turns(q); last.tools.add(t); return last; }
  /** For these temporal properties. */
  public void of(tlc2.tool.liveness.ILiveCheck l) { int b = 0; for (int i = 0; i < l.getNumChecker(); i++) { tlc2.tool.liveness.OrderOfSolution o = l.getChecker(i).getSolution(); b += GRAPH + (o.hasTableau() ? TABLEAU + 5 * o.getTableau().size() : 0); finds |= o.hasTableau() && o.hasEmptyPEM(); } graphs = b; }
  private double base() { return BASE + graphs / (1 + Math.sqrt((before + done) / (double) WARM)); }
  /** Whether somebody counts the expressions now. Then nobody uses code any more. */
  static boolean counting() { Turns t = last; return t != null && t.counts; }

  /** More of them have something to do as soon as there are more states. */
  private void side() { if (side == workers - 1) return; long l = queue.size(); for (int i = 0; i < workers; i++) { int k = in[i << LINE]; if (k > 0 || k == BEFORE) l++; } side = (int) Math.max(side, Math.min(workers - 1, l)); }
  private double mean() { return done > 0 ? line / done : 50 + base(); }
  /** What a next state costs. */
  private double each(double mean) { return made > 0 ? line / made : mean; }
  private double cost(int k, double mean) { return took[k] > 0 ? took[k] : mean; }
  /** Where the state with this number began. */
  private double start(int k, double mean) { int i = Math.min(full, Math.max(0, k - 1)); double s = sum[i]; for (i++; i < k; i++) s += cost(i, mean); return s; }
  /** How many expressions they work out in so many milliseconds, if there were `from` before that. As long as Java still gets faster, that is the solution of x' = c * x^ROOT. */
  private double far(double from, double time) { return far(from, time, side); }
  private double far(double from, double time, int side) {
    if (time <= 0) return 0; double c = FAST * side / (side + 2), top = c * Math.pow(MOST, ROOT), r = 1 - ROOT; from = Math.max(1, from); if (from >= MOST) return top * time;
    double to = Math.pow(Math.pow(from, r) + r * c * time, 1 / r); return to <= MOST ? to - from : MOST - from + (time - (Math.pow(MOST, r) - Math.pow(from, r)) / (r * c)) * top;
  }
  /** How far the others are: where the next state would begin, and at least all that they have worked out. */
  private double now() { double m = mean(), a = line, b = line + old, base = base(); for (int i = 0; i < workers; i++) { int k = in[i << LINE]; if (k > 0 || k == BEFORE) { double w = who[i].work + base; if (k > 0) a += Math.max(m, w); b += w; } } return Math.max(a, b); }
  private double end() { if (after >= 0) return after; double e = Double.MAX_VALUE; for (Failed f : failed) e = Math.min(e, f.place()); return e; }

  /** A worker is about to take a state from the queue. If the others have had theirs, it waits until the error is reported. It must not have taken it already: what comes out of a state that stands in front has to be seen before the error is reported. */
  public void begin(int me) {
    if (!counts) return;
    synchronized (this) { ahead(me); }
    synchronized (this) { try { while (System.nanoTime() < until && (now() >= end() && !guess() || begun >= workers && done == 0) && !finished()) { held++; try { wait(1); } finally { held--; } } } catch (InterruptedException e) { } }
  }
  /**
   * In TLC the others get on side by side, and whoever has done its state takes the next one. Here a state takes some microseconds, and a worker that wakes up or loses its processor in the middle of one stands still for a hundred times as long. The others would run through the queue without it, and come to a violated state
   * after fewer states than in TLC. So nobody takes a state while another one has done less since the error and still has one: it waits until that one has caught up, but not for long.
   */
  private void ahead(int me) {
    long end = Math.min(until, System.nanoTime() + HOLD); try { while (System.nanoTime() < end && behind(me) && !finished()) { held++; try { wait(1); } finally { held--; } } } catch (InterruptedException e) { }
  }
  private boolean behind(int me) { double base = base(); for (int i = 0; i < workers; i++) if (i != me && in[i << LINE] > 0 && in[(i << LINE) + 1] == 0 && clock[i] + who[i].work + base < clock[me]) return true; return false; }
  /** This worker has a state now. If it had nothing to do before, that state is new, so it is where the slowest one of the others is. */
  private void takes(int me) { double least = Double.MAX_VALUE; for (int i = 0; i < workers; i++) if (i != me && in[i << LINE] > 0) least = Math.min(least, clock[i] + who[i].work); if (least < Double.MAX_VALUE) clock[me] = Math.max(clock[me], least); }
  /** Whether the first place depends on what a next state costs, and nobody has done one yet. Then the first one waits for that, and so the others must not wait for its place, however early it seems to be. */
  private boolean guess() { return done == 0 && after < 0 && !failed.isEmpty() && failed.get(0).work < 0; }
  /** It has got one. */
  public void took(int me) {
    IdThread t = (IdThread) Thread.currentThread(); t.pretty = false; if (!counts) { in[me << LINE] = BEFORE; if (who[me] == null) who[me] = t; return; }
    synchronized (this) { side(); who[me] = t; t.work = 0; takes(me); in[me << LINE] = ++begun; if (begun == took.length) { took = Arrays.copyOf(took, 2 * begun); sum = Arrays.copyOf(sum, 2 * begun); } }
  }
  /**
   * With `-continue`, this worker prints something that is violated, with a trace of so many states, when so many were done, and goes on after that. In TLC that takes a while, too, and then the others go on, but an error can only be reported behind it. `prints`: before it has the right to print; until then it stands still. `goes`: it has it.
   */
  public synchronized void prints(int me, long done, int states) { if (counts) { double n = now(), from = prints.isEmpty() ? n : Math.max(n, prints.get(prints.size() - 1)[1]); prints.add(new double[] {n, from + far(before * mean() + from, trace(states))}); in[(me << LINE) + 1] = WAITS; notifyAll(); } else { alones++; alone.add(new double[] {done, trace(states)}); if (alone.size() > ALONE) alone.remove(); } traced = true; }
  /**
   * This worker has come to something that fails or is violated, and says so in a moment, see `others`. Until then it still counts as one that has something to do: else whoever waits for its turn thinks that nobody can get in front of it any more. `waits`: it is about to wait for the right to print; `goes`: it has it.
   */
  public void comes(int me) { in[(me << LINE) + 1] = COMES; }
  public void waits(int me) { in[(me << LINE) + 1] = WAITS; }
  private static final int WAITS = 1, COMES = 2;
  public void goes(int me) { in[(me << LINE) + 1] = 0; }
  /**
   * With `-continue`, a worker that ends the run says that once more at its end, and that decides the exit code. In TLC, those that wait for the right to print by then get it first.
   */
  public void last(int me) {
    if (!counts || !TLCGlobals.continuation) return; goes(me); long end = System.nanoTime() + 200000000L;
    synchronized (this) { try { while (System.nanoTime() < end && waiting(me)) wait(1); } catch (InterruptedException e) { } }
  }
  private boolean waiting(int me) { for (int i = 0; i < workers; i++) if (i != me && in[(i << LINE) + 1] != 0) return true; return false; }
  /** How far the others are ahead of the first error because somebody has printed something before. Nobody else can print until they are there. But each of them comes to something violated as well, after as many states as that has taken so far, and then it waits, too: all of them together are never further ahead than that. */
  private double lead(double mean) { double at = 0, most = alones == 0 ? 0 : side * mean * before / alones; for (double[] p : alone) { at = Math.max(at, p[0] * mean); at += far(at, p[1]); } return Math.max(0, Math.min(most, at - before * mean)); }
  /** Where somebody can print who asks for it here: behind all that have asked before. */
  private double free(double at) { for (int i = prints.size() - 1; i >= 0; i--) if (prints.get(i)[0] < at) return Math.max(at, prints.get(i)[1]); return at; }
  private double trace(int states) { if (states <= 1) return ONE; double t = TRACE + STATES * Math.sqrt(states); return traced ? Math.min(t, LATER + NEXT * states) : t; }
  /** It is through with it, and has found so many next states. */
  public void end(int me, long next) { if (!counts) { in[me << LINE] = LOOKS; return; } synchronized (this) { boolean none = done == 0; through(me, next); if (none || held > 0 || now() >= end()) notifyAll(); } }
  private void through(int me, long next) { int k = in[me << LINE]; in[me << LINE] = LOOKS; if (k > 0) { took[k] = who[me].work + base(); clock[me] += took[k]; line += took[k]; made += next; done++; while (full < begun && took[full + 1] > 0) { full++; sum[full] = sum[full - 1] + took[full]; } } else if (k == BEFORE) old += who[me].work + base(); }

  /**
   * A state of this worker has failed, after so many nanoseconds. `e`: the error, or null if something is violated or there is no next state. `graph`: whether that is a temporal property. `next`: how many next states it had so far. `share`: the same for each one that others have. `states`: how many were done before, and with them this one and the one that is violated. `starts`: how many initial states there were. `run`: what this worker has of the compiler, or null. `cost`: how many expressions its state took, if the others have stood still meanwhile and code did it; below 0 if nobody knows. `over`: whether somebody has reported something.
   */
  public void others(int me, Throwable e, boolean graph, long next, double share, long states, long starts, long took, Run run, java.util.function.LongSupplier cost, BooleanSupplier over) throws java.io.IOException {
    // With these two, TLC reports without evaluating anything again.
    if (e instanceof OutOfMemoryError || e instanceof INextStateFunctor.InvariantViolatedException) return;
    boolean first, still = run != null && run.still(); Failed f; long most = Math.min(1000000000L, 200000000L + 2 * took), end; double t = e != null ? time(e) : graph ? FOUND + READ * states : 0;
    // Whoever reports at once lets the others go on all the same if they can find something: see `reported`. If they have stood still, nobody else can fail now.
    if (!counts && e == null && (graphs > 0 && states + queue.size() > MANY || !graph && !finds && !(still && share >= WIDE))) { if (NUMBERS && !graph && states + queue.size() <= MANY) later[me] = new Later(me, next, states, starts, run, cost); return; }
    long exact = still && !counts ? cost.getAsLong() : -1;
    synchronized (this) {
      first = !counts;
      int k = Math.max(0, in[me << LINE]); double w = first ? exact >= 0 ? Math.max(0, exact + EACH * next - (states <= workers && starts < workers ? WAKE : 0)) : still ? -Math.max(1, next) : 0 : who[me].work + base(); if (first) for (IdThread x : who) if (x != null) x.work = 0; through(me, next); in[me << LINE] = FAILED;
      if (first) { side = 1; side(); } failed.add(f = new Failed(k, w, t)); if (first) { before = states; wakes = states <= workers && starts < workers; until = Long.MAX_VALUE; for (Tool x : tools) { Few.end(x); x.tells(true); } counts = true; } else notifyAll();
    }
    if (still) run.release(); // that can take long, and only then the others go on
    synchronized (this) {
      end = System.nanoTime() + (first ? most : 2000000000L); if (first) until = end + 2000000000L;
      try { while (!over.getAsBoolean() && System.nanoTime() < end && !mine(f)) wait(1); } catch (InterruptedException x) { }
    }
  }
  /** For `Worker`: what a state has cost up to its next state number `next`, or all of it if there are none; `unseen` of them were new. */
  public static long cost(Tool t, tlc2.tool.TLCState s, long next, long unseen) { return Exact.work(t, s, next, unseen, ENOUGH); }
  /** Whether it is the turn of this one: nobody has a place in front of it, and nobody can get one any more. */
  private boolean mine(Failed f) {
    double p = f.place(), m = mean(), base = base(); for (Failed g : failed) if (g != f) { double q = g.place(); if (q < p || q == p && failed.indexOf(g) < failed.indexOf(f)) return false; }
    // As long as nobody is through with a state, nobody knows what one takes.
    if (!busy()) return true; if (done == 0 && begun > 0 && f.time > 0 || guess() || now() < p) return false;
    for (int i = 0; i < workers; i++) { int k = in[i << LINE]; if ((k > 0 || k == BEFORE) && start(k, m) + side * (who[i].work + base) < p) return false; } return true;
  }
  /** A worker has come to an error, but somebody has reported one already, and it has to wait for that. */
  public void late(int me, long next) { if (!counts) return; boolean again; synchronized (this) { again = in[me << LINE] == FAILED; through(me, next); in[me << LINE] = FAILED; notifyAll(); } if (again) last(me); }
  /** How large the stack of a thread is. */
  private static final double MEGABYTES = stack() / 1048576.;
  private static long stack() {
    long b = 0; try { for (String s : java.lang.management.ManagementFactory.getRuntimeMXBean().getInputArguments()) if (s.startsWith("-Xss")) b = size(s.substring(4)); else if (s.startsWith("-XX:ThreadStackSize=")) b = 1024 * size(s.substring(20)); } catch (RuntimeException e) { } return Math.min(1 << 30, b <= 0 ? 1 << 20 : b);
  }
  private static long size(String s) { int n = s.length() - 1; int k = "kKmMgG".indexOf(s.charAt(n)); return Long.parseLong(k < 0 ? s : s.substring(0, n)) << (k < 0 ? 0 : 10 * (k / 2 + 1)); }
  private double time(Throwable e) {
    // Java has to come back out of all calls, one after the other: that takes longer with a larger stack.
    if (e instanceof StackOverflowError) return (TEXT + PLACE) * Math.max(1, MEGABYTES);
    boolean place = e instanceof util.Assert.TLCDetailedRuntimeException;
    return TEXT + (place && !Hush.placed ? PLACE : 0) + (((IdThread) Thread.currentThread()).pretty && !tlc2.value.Values.printed ? VALUE : 0);
  }
  /**
   * The error is out, with its trace of so many states. In TLC the others go on until then, and that can be noticed:
   * - If TLC evaluates the state once more for the positions (`again`), what the others have found by then decides whether that fails again, and with which exit code TLC ends.
   * - One of them can come to a violated temporal property that a worker finds itself. TLC prints that as well, behind the first error; and with `-continue` whatever they come to.
   * So they get what they would have had in Java. Whoever fails now waits for this one, outside of here.
   */
  public static void reported(boolean again, int states) { Turns t = last; if (t == null) return; if (t.counts) { t.reported1(again || t.finds, states, 0); return; } Thread h = Thread.currentThread(); int me = h instanceof IdThread ? ((IdThread) h).myGetId() : -1; if (me >= 0 && me < t.workers && t.later[me] != null) t.goOn(t.later[me], states); }
  /** `own`: so many expressions more, for the state of the one that has found it. */ private synchronized void reported1(boolean go, int states, double own) {
    if (go && until > 0) { long end = System.nanoTime() + 200000000L; after = now() + own; after += far(before * mean() + after, trace(states)); notifyAll(); try { while (System.nanoTime() < end && now() < after && busy()) wait(1); } catch (InterruptedException e) { } }
    until = 0; for (Tool x : tools) x.tells(false); notifyAll();
  }
  /** Whether one of the others has something to do and doesn't wait until it can print, or can take something. Who only looks for a state may have one already, and has not said so yet: only those that stand still in the queue have none for certain. */
  private boolean out; /* the error is out, and whoever has come to another one before that waits for the lock that TLC has until the trace is out */ private boolean busy() { StateQueue q = disk(); int free = 0; for (int i = 0; i < workers; i++) { int k = in[i << LINE]; int s = in[(i << LINE) + 1]; if ((k > 0 || k == BEFORE) && s != WAITS && !(out && s == COMES)) return true; if (k == LOOKS) free++; } return free > 0 && !(q != null && q.idle(free - held)); }
  private boolean finished() { StateQueue q = disk(); return q != null && q.finished(); }
  private StateQueue disk() { IStateQueue q = queue instanceof Store.Queue ? ((Store.Queue) queue).disk : queue; return q instanceof StateQueue ? (StateQueue) q : null; }
}
