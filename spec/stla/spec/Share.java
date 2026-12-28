package stla.spec;

/**
 * The memory that the states of the store and the values of `Terms` have together, in bytes. Each of them can take what the other one does not need: most specifications have many states and few values, or the other way round.
 *
 * While the store works, TLC's own set of fingerprints is nearly empty, and it may have a quarter of the heap. When the store hands over, that set gets all states, so what is counted here and this quarter have to fit into the heap together.
 */
final class Share {
  private long most, used;
  /**
   * What is alive beside all that is counted here: TLC's values, its queue and its set, the tree of the specification. TLC keeps each string for ever, and there are specifications that make a new one for nearly every state, so this can grow until the heap is full. The collector knows how much
   * it has found the last time, and how much of that was counted here: that only changes in this class, and whoever changes it looks first whether there was a collection.
   */
  private long beside; private int rounds; private static boolean knows = true;
  private void look() { if (knows) try { int r = Machine.rounds(); if (r != rounds) { rounds = r; beside = Math.max(0, Machine.alive() - used - spare); } } catch (LinkageError e) { knows = false; } }
  private static final long HEAP = Runtime.getRuntime().maxMemory();
  /** What TLC's set of fingerprints will still take when it gets all states of the store. */
  private long later; synchronized void later(long n) { later = n; }
  /** What everything here may have beside the rest. An eighth of the heap stays free. When TLC's table of strings gets full, it needs another one that is twice as large, beside the old one: with short strings that is an eighth of what they take. */
  private long limit() { return limit(later); }
  private long limit(long later) { look(); if (LESS > 0) { if (++asks % LESS == 0 && less < 8) less++; return most - most / 8 * less; } return Math.max(0, HEAP / 8 * 7 - later - beside - beside / 8); }
  private long top() { return Math.min(most, limit()); }
  /** For tests: `-Dstla.compile.beside=N`: whenever somebody has asked N times, there is an eighth less, until nothing is left. */
  private static final int LESS = Integer.getInteger("stla.compile.beside", 0); private int asks, less;
  /** Whether the rest has grown so much that there is more here than there may be. */
  synchronized boolean tight() { return !room(0); }
  /** What a new store may take. */
  synchronized long free() { return limit() - used; }
  Share(long most) { this.most = most; }
  /** For tests: `-Dstla.compile.memory=N`, so many bytes. */
  private static final long BYTES = Long.getLong("stla.compile.memory", 0);
  /** What the store and the values may have. With little memory all the rest needs a larger part of it. */
  static long all() { long h = Runtime.getRuntime().maxMemory(); return BYTES > 0 ? BYTES : Math.max(h / 2, h / 8 * 5 - (64L << 20)); }
  /** What each of them has alone, as long as there is no store, or if there is a behavior graph beside it. */
  static long quarter(long heap) { return BYTES > 0 ? Math.min(BYTES, heap / 4) : heap / 4; }
  /** What can be made again. It only stays as long as nobody needs its place, and then all of it goes. */
  private long spare; private Runnable forget = () -> { };
  void spare(Runnable r) { forget = r; }
  /** Whether something that can be made again may stay. */
  synchronized boolean keep(long n) { if (used + spare + n > top()) return false; spare += n; return true; }
  synchronized void loose(long n) { look(); spare = Math.max(0, spare - n); }
  /** Who can give something back when there is no more room for the states or the values, see `Store.slim`; null if nobody can. */
  private Runnable last; private boolean asked; synchronized void last(Runnable r) { last = r; }
  private boolean room(long n) { long t = top(); if (used + n > t && last != null && !asked) { asked = true; try { last.run(); } finally { asked = false; } } if (used + n > t) return false; if (used + spare + n > t) { spare = 0; forget.run(); } return true; }
  synchronized boolean has(long n) { return room(n); }
  /** Whether an array of `old` bytes can move into a new one of `next` bytes. What stays in use has to fit in as always. While the old one is copied both are there, and for that moment they may have the rest of the heap but for an eighth of it. TLC's set gets its states much later, so it does not count here. */
  synchronized boolean swap(long old, long next) { if (!room(next - old)) return false; long all = BYTES > 0 ? BYTES * 2 : limit(0); if (used + spare + next > all) { spare = 0; forget.run(); } return used + next <= all; }
  synchronized boolean take(long n) { if (!room(n)) return false; used += n; return true; }
  synchronized void back(long n) { look(); used -= n; lent -= n; }
  /** The same for the store: what it has goes back all at once when it ends. */
  private long lent; synchronized boolean lend(long n) { if (!room(n)) return false; used += n; lent += n; return true; } synchronized void returned(long n) { back(n); } synchronized long lent() { return lent; }
  synchronized void most(long n) { look(); most = n; if (spare > 0 && used + spare > most) { spare = 0; forget.run(); } }
  synchronized long used() { return used; } synchronized long most() { return top(); }
  synchronized long left() { return Math.max(0, top() - used); }
  /** Whether more is in use than there may be. */
  synchronized boolean over() { return used > top(); }
}
