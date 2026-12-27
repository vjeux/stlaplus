package stla.spec;

/**
 * The memory that the states of the store and the values of `Terms` have together, in bytes. Each of them can take what the other one does not need: most specifications have many states and few values, or the other way round.
 *
 * While the store works, TLC's own set of fingerprints is nearly empty, and it may have a quarter of the heap. When the store hands over, that set gets all states, so what is counted here and this quarter have to fit into the heap together.
 */
final class Share {
  private long most, used;
  Share(long most) { this.most = most; }
  /** For tests: `-Dstla.compile.memory=N`, so many bytes. */
  private static final long BYTES = Long.getLong("stla.compile.memory", 0);
  /** What the store and the values may have. With little memory all the rest needs a larger part of it. */
  static long all() { long h = Runtime.getRuntime().maxMemory(); return BYTES > 0 ? BYTES : Math.max(h / 2, h / 8 * 5 - (64L << 20)); }
  /** What each of them has alone, as long as there is no store, or if there is a behavior graph beside it. */
  static long quarter(long heap) { return BYTES > 0 ? Math.min(BYTES, heap / 4) : heap / 4; }
  synchronized boolean has(long n) { return used + n <= most; }
  synchronized boolean take(long n) { if (used + n > most) return false; used += n; return true; }
  synchronized void back(long n) { used -= n; lent -= n; }
  /** The same for the store: what it has goes back all at once when it ends. */
  private long lent; synchronized boolean lend(long n) { if (used + n > most) return false; used += n; lent += n; return true; } synchronized void returned(long n) { back(n); } synchronized long lent() { return lent; }
  synchronized void most(long n) { most = n; }
  synchronized long left() { return Math.max(0, most - used); }
  /** Whether more is in use than there may be. */
  synchronized boolean over() { return used > most; }
}
