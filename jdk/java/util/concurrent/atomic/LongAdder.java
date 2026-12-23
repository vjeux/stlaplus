package java.util.concurrent.atomic;

import java.util.Arrays;

/** A sum that many threads add to. Each thread has a cell that only it writes, so threads do not wait for each other. */
public class LongAdder extends Number {
  /** The cells by the numbers of the threads. It never changes: a new cell makes a new one of these. */
  private static final class Cells {
    static final Cells NONE = new Cells(new long[0][], new int[0]);
    final long[][] pages;
    final int[] at;
    Cells(long[][] pages, int[] at) { this.pages = pages; this.at = at; }
  }
  // A thread takes its cells from pages of its own, with a margin at both ends. So no cache line has cells of two threads, or a cell and
  // something that other threads read.
  private static final int PAGE = 256, MARGIN = 16, THREADS = 1000;
  private static final long[][] PAGES = new long[THREADS][];
  private static final int[] NEXT = new int[THREADS];

  private volatile Cells cells = Cells.NONE;

  /** The number of the running thread. */
  @Fx("th") private static native int slot();
  /** A cell is a version and the value. The version is odd while the value changes. */
  @Fx("vm") private static native void bump(long[] page, int at, long d);
  @Fx("vm spin") private static native long read(long[] page, int at);

  public LongAdder() {}
  public void add(long d) {
    Cells c = cells;
    int s = slot();
    if (s >= c.pages.length || c.pages[s] == null) c = cell(s);
    bump(c.pages[s], c.at[s], d);
  }
  private synchronized Cells cell(int s) {
    if (PAGES[s] == null || NEXT[s] + 2 > PAGE - MARGIN) { PAGES[s] = new long[PAGE]; NEXT[s] = MARGIN; }
    int n = Math.max(cells.pages.length, Integer.highestOneBit(s) * 2);
    Cells c = new Cells(Arrays.copyOf(cells.pages, n), Arrays.copyOf(cells.at, n));
    c.pages[s] = PAGES[s];
    c.at[s] = NEXT[s];
    NEXT[s] += 2;
    return cells = c;
  }
  public void increment() { add(1); }
  public void decrement() { add(-1); }
  public long sum() { Cells c = cells; long r = 0; for (int i = 0; i < c.at.length; i++) if (c.pages[i] != null) r += read(c.pages[i], c.at[i]); return r; }
  public synchronized void reset() { cells = Cells.NONE; }
  public long sumThenReset() { long r = sum(); reset(); return r; }
  public int intValue() { return (int) sum(); }
  public long longValue() { return sum(); }
  public float floatValue() { return sum(); }
  public double doubleValue() { return sum(); }
  public String toString() { return Long.toString(sum()); }
}
