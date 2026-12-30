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
  /** Milliseconds that Java needs for the text of its first error; for the first value in one; and for the first place of an expression in one. From the report to the end of the trace it takes `ONE` more if that is only an initial state, else `TRACE`, and `STATE` for each state in it. */
  private static final double TEXT = .9, VALUE = 1.8, PLACE = 5.1, ONE = 4, TRACE = 12, STATE = .15;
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
  /** See `GRAPH`. */ private int graphs; /** How many states can be done side by side, beside the one that has failed first. */ private int side = workers - 1; /** Whether a worker can find a violated temporal property itself: see `LiveCheck.addNextState`. */ private boolean finds;
  /** How many wait until the error is reported. */ private int held;
  private int begun, done; /** Next states of these. */ private long made; /** All that is done: these states, and those that somebody had before. */ private double line, old;
  /** States that were done when the first one failed, and whether some of the others had yet to begin. */ private long before; private boolean wakes;
  /** Whether one has failed. */ private volatile boolean counts;
  /** How far the others go on after the report, and until when they wait for it. */ private double after = -1; private long until;

  /** One that has failed: the number of its state; what this took, in expressions, or, if it is below 0, for how many next states; and the milliseconds for the text. */
  private final class Failed {
    final int number; final double work, time; Failed(int k, double w, double t) { number = k; work = w; time = t; }
    /** The others are in the middle of something when a state is taken from the queue, and go on while this worker comes to its error. So what its own state took counts for each of them. */
    double place() { double m = mean(), s = start(number, m) + side * (work >= 0 ? work : Math.max(0, -work * each(m) - (wakes ? WAKE : 0))); return s + far(before * m + s, TIMES * time); }
  }
  private final List<Failed> failed = new ArrayList<>();
  private Turns(IStateQueue q) { queue = q; }

  private static Turns last;
  /** For the workers of one queue; null if there is only one of them, or if TLC goes on after an error. */
  public static synchronized Turns of(IStateQueue q, Tool t) { if (TLCGlobals.getNumWorkers() == 1 || TLCGlobals.continuation || TIMES == 0) return null; if (last == null || last.queue != q) last = new Turns(q); last.tools.add(t); return last; }
  /** For these temporal properties. */
  public void of(tlc2.tool.liveness.ILiveCheck l) { int b = 0; for (int i = 0; i < l.getNumChecker(); i++) { tlc2.tool.liveness.OrderOfSolution o = l.getChecker(i).getSolution(); b += GRAPH + (o.hasTableau() ? TABLEAU + 5 * o.getTableau().size() : 0); finds |= o.hasTableau() && o.hasEmptyPEM(); } graphs = b; }
  private double base() { return BASE + graphs / (1 + Math.sqrt((before + done) / (double) WARM)); }
  /** Whether somebody counts the expressions now. Then nobody uses code any more. */
  static boolean counting() { Turns t = last; return t != null && t.counts; }

  private double mean() { return done > 0 ? line / done : 50 + base(); }
  /** What a next state costs. */
  private double each(double mean) { return made > 0 ? line / made : mean; }
  private double cost(int k, double mean) { return took[k] > 0 ? took[k] : mean; }
  /** Where the state with this number began. */
  private double start(int k, double mean) { int i = Math.min(full, Math.max(0, k - 1)); double s = sum[i]; for (i++; i < k; i++) s += cost(i, mean); return s; }
  /** How many expressions they work out in so many milliseconds, if there were `from` before that. As long as Java still gets faster, that is the solution of x' = c * x^ROOT. */
  private double far(double from, double time) {
    if (time <= 0) return 0; double c = FAST * side / (side + 2), top = c * Math.pow(MOST, ROOT), r = 1 - ROOT; from = Math.max(1, from); if (from >= MOST) return top * time;
    double to = Math.pow(Math.pow(from, r) + r * c * time, 1 / r); return to <= MOST ? to - from : MOST - from + (time - (Math.pow(MOST, r) - Math.pow(from, r)) / (r * c)) * top;
  }
  /** How far the others are: where the next state would begin, and at least all that they have worked out. */
  private double now() { double m = mean(), a = line, b = line + old, base = base(); for (int i = 0; i < workers; i++) { int k = in[i << LINE]; if (k > 0 || k == BEFORE) { double w = who[i].work + base; if (k > 0) a += Math.max(m, w); b += w; } } return Math.max(a, b); }
  private double end() { if (after >= 0) return after; double e = Double.MAX_VALUE; for (Failed f : failed) e = Math.min(e, f.place()); return e; }

  /** A worker is about to take a state from the queue. If the others have had theirs, it waits until the error is reported. It must not have taken it already: what comes out of a state that stands in front has to be seen before the error is reported. */
  public void begin(int me) {
    if (!counts) return;
    synchronized (this) { try { while (System.nanoTime() < until && (now() >= end() && !guess() || begun >= workers && done == 0) && !finished()) { held++; try { wait(1); } finally { held--; } } } catch (InterruptedException e) { } }
  }
  /** Whether the first place depends on what a next state costs, and nobody has done one yet. Then the first one waits for that, and so the others must not wait for its place, however early it seems to be. */
  private boolean guess() { return done == 0 && after < 0 && !failed.isEmpty() && failed.get(0).work < 0; }
  /** It has got one. */
  public void took(int me) {
    IdThread t = (IdThread) Thread.currentThread(); t.pretty = false; if (!counts) { in[me << LINE] = BEFORE; if (who[me] == null) who[me] = t; return; }
    synchronized (this) { who[me] = t; t.work = 0; in[me << LINE] = ++begun; if (begun == took.length) { took = Arrays.copyOf(took, 2 * begun); sum = Arrays.copyOf(sum, 2 * begun); } }
  }
  /** It is through with it, and has found so many next states. */
  public void end(int me, long next) { if (!counts) { in[me << LINE] = LOOKS; return; } synchronized (this) { boolean none = done == 0; through(me, next); if (none || now() >= end()) notifyAll(); } }
  private void through(int me, long next) { int k = in[me << LINE]; in[me << LINE] = LOOKS; if (k > 0) { took[k] = who[me].work + base(); line += took[k]; made += next; done++; while (full < begun && took[full + 1] > 0) { full++; sum[full] = sum[full - 1] + took[full]; } } else if (k == BEFORE) old += who[me].work + base(); }

  /**
   * A state of this worker has failed, after so many nanoseconds. `e`: the error, or null if something is violated or there is no next state. `graph`: whether that is a temporal property. `next`: how many next states it had so far. `share`: the same for each one that others have. `states`: how many were done before, and with them this one and the one that is violated. `starts`: how many initial states there were. `run`: what this worker has of the compiler, or null. `over`: whether somebody has reported something.
   */
  public void others(int me, Throwable e, boolean graph, long next, double share, long states, long starts, long took, Run run, BooleanSupplier over) throws java.io.IOException {
    // With these two, TLC reports without evaluating anything again.
    if (e instanceof OutOfMemoryError || e instanceof INextStateFunctor.InvariantViolatedException) return;
    boolean first, still = run != null && run.still(); Failed f; long most = Math.min(1000000000L, 200000000L + 2 * took), end; double t = e != null ? time(e) : graph ? FOUND + READ * states : 0;
    synchronized (this) {
      // Whoever reports at once lets the others go on all the same if they can find something: see `reported`.
      first = !counts; if (first && e == null && (graphs > 0 && states + queue.size() > MANY || !graph && !finds && !(still && share >= WIDE))) return;
      int k = Math.max(0, in[me << LINE]); double w = first ? still ? -Math.max(1, next) : 0 : who[me].work + base(); if (first) for (IdThread x : who) if (x != null) x.work = 0; through(me, next); in[me << LINE] = FAILED;
      failed.add(f = new Failed(k, w, t)); if (first) { before = states; wakes = states <= workers && starts < workers; long l = queue.size(); for (int i = 0; i < workers; i++) if (in[i << LINE] == BEFORE) l++; side = (int) Math.max(1, Math.min(side, l)); until = Long.MAX_VALUE; for (Tool x : tools) x.tells(true); counts = true; } else notifyAll();
    }
    if (still) run.release(); // that can take long, and only then the others go on
    synchronized (this) {
      end = System.nanoTime() + (first ? most : 2000000000L); if (first) until = end + 2000000000L;
      try { while (!over.getAsBoolean() && System.nanoTime() < end && !mine(f)) wait(1); } catch (InterruptedException x) { }
    }
  }
  /** Whether it is the turn of this one: nobody has a place in front of it, and nobody can get one any more. */
  private boolean mine(Failed f) {
    double p = f.place(), m = mean(), base = base(); for (Failed g : failed) if (g != f) { double q = g.place(); if (q < p || q == p && failed.indexOf(g) < failed.indexOf(f)) return false; }
    // As long as nobody is through with a state, nobody knows what one takes.
    if (!busy()) return true; if (done == 0 && begun > 0 && f.time > 0 || guess() || now() < p) return false;
    for (int i = 0; i < workers; i++) { int k = in[i << LINE]; if ((k > 0 || k == BEFORE) && start(k, m) + side * (who[i].work + base) < p) return false; } return true;
  }
  /** A worker has come to an error, but somebody has reported one already, and it has to wait for that. */
  public void late(int me, long next) { if (counts) synchronized (this) { through(me, next); in[me << LINE] = FAILED; notifyAll(); } }
  private double time(Throwable e) {
    // Java has to come back out of all calls, one after the other: that takes longer with a larger stack.
    if (e instanceof StackOverflowError) return (TEXT + PLACE) * Math.max(1, Tool.megabytes());
    boolean place = e instanceof util.Assert.TLCDetailedRuntimeException;
    return TEXT + (place && !Hush.placed ? PLACE : 0) + (((IdThread) Thread.currentThread()).pretty && !tlc2.value.Values.printed ? VALUE : 0);
  }
  /**
   * The error is out, with its trace of so many states. In TLC the others go on until then, and that can be noticed:
   * - If TLC evaluates the state once more for the positions (`again`), what the others have found by then decides whether that fails again, and with which exit code TLC ends.
   * - One of them can come to a violated temporal property that a worker finds itself. TLC prints that as well, behind the first error.
   * So they get what they would have had in Java. Whoever fails now waits for this one, outside of here.
   */
  public static void reported(boolean again, int states) { Turns t = last; if (t != null && t.counts) t.reported1(again || t.finds, states); }
  private synchronized void reported1(boolean go, int states) {
    if (go) { long end = System.nanoTime() + 200000000L; after = now(); after += far(before * mean() + after, states <= 1 ? ONE : TRACE + STATE * states); notifyAll(); try { while (System.nanoTime() < end && now() < after && busy()) wait(1); } catch (InterruptedException e) { } }
    until = 0; for (Tool x : tools) x.tells(false); notifyAll();
  }
  /** Whether one of the others has something to do, or can take something. Who only looks for a state may have one already, and has not said so yet: only those that stand still in the queue have none for certain. */
  private boolean busy() { StateQueue q = disk(); int free = 0; for (int i = 0; i < workers; i++) { int k = in[i << LINE]; if (k > 0 || k == BEFORE) return true; if (k == LOOKS) free++; } return free > 0 && !(q != null && q.idle(free - held)); }
  private boolean finished() { StateQueue q = disk(); return q != null && q.finished(); }
  private StateQueue disk() { IStateQueue q = queue instanceof Store.Queue ? ((Store.Queue) queue).disk : queue; return q instanceof StateQueue ? (StateQueue) q : null; }
}
