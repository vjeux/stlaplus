package stla.spec;

import java.util.function.BooleanSupplier;
import tlc2.TLCGlobals;
import tlc2.tool.INextStateFunctor;
import tlc2.tool.queue.*;

/**
 * With several workers, one that has failed lets the others do some states before it reports that. While one worker of Java's TLC fails, writes the text and prints the trace, the others go on. One of them can find a violated invariant first, and what they find decides whether TLC fails again when it evaluates once
 * more for the positions.
 *
 * In Java it takes some milliseconds to fail for the first time, because Java has to load what it needs for that. This program fails at once. Its users would see endings that nobody has ever seen in Java, although TLC's rules allow them. So the worker that has failed waits until the others have done {@link #MEANWHILE}
 * states, and then they wait until it has reported the error: how fast the others are does not matter. Another one that fails meanwhile waits behind it. If something is violated, TLC reports that at once.
 *
 * It is different if the state has many next states: in TLC the others take the first ones while this worker still looks for more. If one of them fails, too, TLC always reports that from some 100 to 300 next states on. So with many new states the others get the time for as many, also if something is violated, and whoever
 * fails among them goes first.
 *
 * Nobody waits if there is nothing to do or somebody has reported something, and if the states take long, only as long as the others would have had in TLC, at most a second. If there is a store, the others have stood still until then, see {@link Run#release}.
 */
public final class Turns {
  /** How many states the others do meanwhile in Java's TLC depends on the model: some 10 to 20 in a level with many states, and 50 to 150 where several ways go on side by side. This number came closest over both kinds together, see `tests/spec/Apart.java`. `-Dstla.turns=N`, for tests. */
  static final int MEANWHILE = Integer.getInteger("stla.turns", 30);
  /** From so many new next states on the others go first. */
  static final int OVERTAKEN = 64;
  private final IStateQueue queue;
  /** How many states the others have begun since one has failed, and how many they get; and how many workers have failed. */
  private int begun, enough = Integer.MAX_VALUE, failed; private boolean yields;
  /** For each worker: the number that it has got for the state that it takes from the queue and does; or `BEFORE` if it has got one before one failed, and 0 if it has none. Each has a line of memory for itself, because these are written for every state. */
  private final int[] in = new int[TLCGlobals.getNumWorkers() << LINE]; private static final int LINE = 5, BEFORE = -1;
  /** Whether one has failed. */ private volatile boolean counts; /** Whether somebody has reported something; and until when the others wait for that. */ private BooleanSupplier over; private long until;
  private Turns(IStateQueue q) { queue = q; }

  private static Turns last;
  /** For the workers of one queue; null if there is only one of them, or if TLC goes on after an error. */
  public static synchronized Turns of(IStateQueue q) { if (TLCGlobals.getNumWorkers() == 1 || TLCGlobals.continuation) return null; if (last == null || last.queue != q) last = new Turns(q); return last; }
  /** A worker is about to take a state from the queue. If the others have had theirs, it waits until the one that has failed has reported it. It must not have taken it already: what comes out of a state that stands in front has to be seen before the error is reported. */
  public void begin(int me) {
    if (!counts) { in[me << LINE] = BEFORE; return; }
    synchronized (this) {
      try { while (begun >= enough && System.nanoTime() < until && !over.getAsBoolean()) wait(1); } catch (InterruptedException e) { }
      in[me << LINE] = ++begun;
    }
  }
  /** It is through with it. */
  public void end(int me) { in[me << LINE] = 0; if (counts) synchronized (this) { if (begun >= enough) notifyAll(); } }
  /** A state of this worker has failed, with `fresh` new next states so far, after so many nanoseconds. `e`: the error, or null if something is violated. `run`: what this worker has of the compiler, or null. `over`: whether somebody has reported something. */
  public void others(int me, Throwable e, int fresh, long took, Run run, BooleanSupplier over) throws java.io.IOException {
    // With these two, TLC reports without evaluating anything again.
    if (e instanceof OutOfMemoryError || e instanceof INextStateFunctor.InvariantViolatedException) return;
    boolean late = fresh >= OVERTAKEN, front; if (e == null && !late) return; long most = Math.min(1000000000L, 10000000L + 2 * took), end;
    synchronized (this) {
      in[me << LINE] = 0; front = failed++ == 0;
      if (front) { enough = e == null ? fresh : fresh + MEANWHILE; yields = late; this.over = over; until = Long.MAX_VALUE; counts = true; } else { notifyAll(); if (yields) return; }
    }
    if (run != null) run.release(); // that can take long, and only then the others go on
    synchronized (this) {
      end = System.nanoTime() + (front ? most : 2000000000L); if (front) until = end + 2000000000L;
      try { while (!over.getAsBoolean() && System.nanoTime() < end && !(front && (through() || !late && failed >= TLCGlobals.getNumWorkers() || idle()))) wait(1); } catch (InterruptedException x) { }
    }
  }
  /** Whether the others have done all states that they get, and those that they had before: nobody has a number any more, but for those that stand still in the queue. */
  private boolean through() {
    if (begun < enough) return false; int have = 0; for (int i = 0; i < in.length; i += 1 << LINE) { int k = in[i]; if (k == BEFORE || k > 0 && k <= enough) have++; }
    StateQueue q = disk(); return have == 0 || q != null && have <= q.waiting();
  }
  /** Whether none of them has anything to do. */
  private boolean idle() { StateQueue q = disk(); return q != null && q.idle(failed); }
  private StateQueue disk() { IStateQueue q = queue instanceof Store.Queue ? ((Store.Queue) queue).disk : queue; return q instanceof StateQueue ? (StateQueue) q : null; }
}
