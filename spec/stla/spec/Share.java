package stla.spec;

/**
 * The memory that the states of the store and the values of `Terms` have together, in bytes. Each of them can take what the other one does not need: most specifications have many states and few values, or the other way round.
 *
 * While the store works, TLC's own set of fingerprints is nearly empty, and it may have a quarter of the heap. When the store hands over, that set gets all states, so what is counted here and this quarter have to fit into the heap together.
 *
 * What the store has stands outside of the heap, see {@link Blocks}. As far as `-Xmx` allows more than the heap can have, it takes nothing from the heap. The rest does, so that both together never have more than `-Xmx` says.
 */
final class Share {
  private long most, used;
  /**
   * What is alive beside all that is counted here: TLC's values, its queue and its set, the tree of the specification. TLC keeps each string for ever, and there are specifications that make a new one for nearly every state, so this can grow until the heap is full. The collector knows how much
   * it has found the last time, and how much of that was counted here: that only changes in this class, and whoever changes it looks first whether there was a collection.
   */
  private long beside; private int rounds; private static boolean knows = true;
  private void look() { if (knows) try { int r = Machine.rounds(); if (r != rounds) { rounds = r; vague = Machine.partly(); beside = Math.max(0, Machine.alive() - (used - lent) - spare - stand); } } catch (LinkageError e) { knows = false; } }
  /**
   * Of that, TLC's objects that have to stay, see `Terms.stands`. Between two collections nobody else knows how many there are by now, and where hardly anything else is made, the next collection only comes when the heap is full.
   */
  private long stand; synchronized void stands(long n) { look(); stand += n; }
  /** Most collections leave out what is old, and count all of it as alive, also what nobody needs any more. Then `beside` is too large, and nobody knows by how much. */
  private boolean vague;
  /**
   * Before anybody hears that there is no room, a collection goes through everything, if the last one has not. Else the store would end too early, and TLC's evaluator would have to do the rest. Answers whether it is worth to ask again.
   *
   * Only for questions that come before something is made: while an array moves into a larger one, both are alive, and only one of them is counted here. So whoever says afterwards that it is there now ({@link #take}) only looks.
   */
  private boolean sure() { look(); if (!vague) return false; System.gc(); look(); return true; }
  /** What TLC's set of fingerprints will still take when it gets all states of the store. */
  private long later; synchronized void later(long n) { later = n; }
  /** What everything here may have beside the rest. An eighth of the heap stays free. When TLC's table of strings gets full, it needs another one that is twice as large, beside the old one: with short strings that is an eighth of what they take. */
  private long limit() { return limit(later); }
  private long limit(long later) { if (LESS > 0) { if (++asks % LESS == 0 && less < 8) less++; return most - most / 8 * less; } return Blocks.BEYOND + objects(later); }
  /** The same for what stands in the heap, and for what the heap gives to the store. */
  private long objects(long later) { look(); long b = beside + stand; return Math.max(0, Blocks.HEAP / 8 * 7 - later - b - b / 8); }
  /** Whether `n` bytes more fit in. The store can have what lies beyond the heap, the values can't. */
  private boolean fits(long n, boolean store) { return fit(n, store) || sure() && fit(n, store); }
  private boolean fit(long n, boolean store) { return used + n <= Math.min(most, limit()) && (store || LESS > 0 || Blocks.BEYOND == 0 || used - lent + n <= objects(later)); }
  private long top() { return Math.min(most, limited(most)); }
  /** The same as `limit`, for somebody who wants to know whether it is less than so much. */
  private long limited(long than) { long l = limit(); return l < than && sure() ? limit() : l; }
  /** For tests: `-Dstla.compile.beside=N`: whenever somebody has asked N times, there is an eighth less, until nothing is left. */
  private static final int LESS = Integer.getInteger("stla.compile.beside", 0); private int asks, less;
  /** Whether the rest has grown so much that there is more here than there may be. */
  synchronized boolean tight() { return !room(0, false); }
  /** What a new store may take; and what objects may still take, if it takes so many bytes. */
  synchronized long free() { sure(); return limit() - used; }
  synchronized long free(long store) { sure(); return objects(later) - (used - lent) - Math.max(0, lent + store - Blocks.BEYOND); }
  Share(long most) { this.most = most; }
  /** For tests: `-Dstla.compile.memory=N`, so many bytes. */
  private static final long BYTES = Long.getLong("stla.compile.memory", 0);
  /** What the store and the values may have. With little memory all the rest needs a larger part of it. */
  static long all() { long h = Blocks.HEAP; return BYTES > 0 ? BYTES : Blocks.BEYOND + Math.max(h / 2, h / 8 * 5 - (64L << 20)); }
  /** What each of them has alone, as long as there is no store, or if there is a behavior graph beside it. */
  static long quarter(long heap) { return BYTES > 0 ? Math.min(BYTES, heap / 4) : heap / 4; }
  /** What can be made again. It only stays as long as nobody needs its place, and then all of it goes. */
  private long spare; private Runnable forget = () -> { };
  void spare(Runnable r) { forget = r; }
  /** Whether something that can be made again may stay. */
  synchronized boolean keep(long n) { if (!fits(spare + n, false)) return false; spare += n; return true; }
  synchronized void loose(long n) { look(); spare = Math.max(0, spare - n); }
  /** Who can give something back when there is no more room for the states or the values, see `Store.slim`; null if nobody can. */
  private Runnable last; private boolean asked; synchronized void last(Runnable r) { last = r; }
  private boolean room(long n, boolean store) { boolean ok = fits(n, store); if (!ok && last != null && !asked) { asked = true; try { last.run(); } finally { asked = false; } ok = fits(n, store); } if (!ok) return false; if (!fits(spare + n, store)) { spare = 0; forget.run(); } return true; }
  synchronized boolean has(long n) { return room(n, false); }
  /** The same for the store. */ synchronized boolean hasRows(long n) { return room(n, true); }
  /** Whether an array of `old` bytes can move into a new one of `next` bytes. What stays in use has to fit in as always. While the old one is copied both are there, and for that moment they may have the rest of the heap but for an eighth of it. TLC's set gets its states much later, so it does not count here. */
  synchronized boolean swap(long old, long next) { if (!room(next - old, false)) return false; long all = both(); if (used + spare + next > all && sure()) all = both(); if (used + spare + next > all) { spare = 0; forget.run(); } return used + next <= all; }
  private long both() { return BYTES > 0 ? BYTES * 2 : LESS > 0 ? limit(0) : objects(0) + lent - Math.max(0, lent - Blocks.BEYOND); }
  /** It is there now. Whoever makes it has asked before, with `has` or `swap`. */
  synchronized void take(long n) { look(); used += n; }
  synchronized void back(long n) { look(); used -= n; lent -= n; }
  /** The same for the store: what it has goes back all at once when it ends. */
  private long lent; synchronized boolean lend(long n) { if (!room(n, true)) return false; used += n; lent += n; return true; } synchronized void returned(long n) { back(n); } synchronized long lent() { return lent; }
  synchronized void most(long n) { look(); most = n; if (spare > 0 && used + spare > most) { spare = 0; forget.run(); } }
  synchronized long used() { return used; } synchronized long most() { return top(); }
  /** What everything may have when there is another store: until then the values have the limit that they have alone. */
  synchronized long next() { return Math.min(all(), limited(all())); }
  synchronized long left() { return Math.max(0, top() - used); }
  /** Whether more is in use than there may be. */
  synchronized boolean over() { return used > top(); }
}
