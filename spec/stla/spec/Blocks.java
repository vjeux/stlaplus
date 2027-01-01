package stla.spec;

/**
 * Memory outside of the heap for the rows of {@link Store}, for where each of them came from, and for its table. A collector only has work with these: they are most of the memory of a long run, nothing in them refers to an object, and nobody but the store and its code looks at them. And the
 * heap can't have more than 16 GB, because its places are numbers of 32 bits.
 *
 * A kind of data has one block of addresses, as many as it can ever need, and a page gets memory when somebody writes there first. So nothing is copied when there are more rows, and the code finds a row without a look at a list of pieces.
 *
 * What `-Xmx` says holds for both together. A process with 4 GB of heap needs no more than that, whoever has them: so for each piece that is used here the heap gets along with that much less, and its free blocks give their memory back ({@link Machine#lend}). What `-Xmx` gives beyond the 16 GB is only for the
 * blocks here.
 */
public final class Blocks {
  /** Memory comes from the heap in pieces of this size, and a part of a block can only be given back in units of 65536 bytes. */
  static final long PIECE = 1 << 20, UNIT = 1 << 16;
  /** Bytes that are in use here or that nobody uses at the moment; and how many of them the heap has given. */
  private static long used, lent;
  /** The most that objects can have, and what `-Xmx` allows beyond that. */
  static final long HEAP = Math.min(Runtime.getRuntime().maxMemory(), heap()), BEYOND = Runtime.getRuntime().maxMemory() - HEAP;
  private static long heap() { try { return Machine.heap(); } catch (LinkageError e) { return Long.MAX_VALUE; } }
  /** For `TLCRuntime`, which asks in a thread of its own while others load the classes of the compiler. So this class must not need any that needs this one. */
  public static long objects() { return HEAP; }
  static long units(long bytes) { return bytes + UNIT - 1 & -UNIT; }

  /** Whether so many bytes more may be used here. They count from now on. False if the heap has not so much that is free, also after a collection. */
  static synchronized boolean take(long bytes) {
    long most = used + bytes, need = most - BEYOND - lent;
    if (need > 0) {
      // Some more at once: whoever takes a piece stops all threads.
      long n = need + PIECE - 1 & -PIECE, more = Math.min(64, Math.max(1, lent / PIECE / 16)) * PIECE;
      if (n < more && lend(more)) lent += more; else if (lend(n)) lent += n; else { System.gc(); if (!lend(n)) return false; lent += n; }
    }
    used = most; return true;
  }
  private static boolean lend(long bytes) { try { return Machine.lend(bytes); } catch (LinkageError e) { return true; } }
  /** So many bytes are not used any more, and their memory is the system's again. The heap gets what it has given. */
  static synchronized void back(long bytes) {
    used -= bytes; long n = Math.min(lent, lent - Math.max(0, used - BEYOND) & -PIECE); if (n <= 0) return; lent -= n; try { Machine.unlend(n); } catch (LinkageError e) { }
  }
  static synchronized long used() { return used; }

  /** A block for up to `most` bytes; `end` of them are in use. 0 for `at` if there is none. */
  final long at, most; private long end; private boolean gone;
  private Blocks(long at, long most) { this.at = at; this.most = most; }
  /** Null if there are no addresses for it. */
  static Blocks of(long most) { long n = units(most), a = Machine.room(n); return a == 0 ? null : new Blocks(a, n); }
  /**
   * All of it is used from now on, in any order. Null if there is no memory for it. It asks the system for pages of 2 MB: it clears one in half the time of the small ones in its place, and the processor finds an address there faster, see `stla_commit` in memory.c. Most systems only give such pages to those who ask.
   *
   * Blocks with rows don't ask, although they get long, too. All workers write at their end. The first ones that come to a new page each clear one of 2 MB, and the system throws all but one away: with 16 workers that took more time than it saved. With one worker nothing was gained beside the table.
   */
  static Blocks all(long n) { Blocks b = of(n); if (b == null) return null; if (b.most >= 1 << 21) Machine.large(b.at, b.most); if (b.upto(n)) return b; b.leave(); return null; }
  /** Whether the first `n` bytes can be used now: all of them are 0 when somebody uses them first. */
  boolean upto(long n) { n = units(n); if (n <= end) return true; if (n > most || !take(n - end)) return false; end = n; return true; }
  /** The bytes that are in use. */
  long end() { return end; }
  /** The same without those that have gone back. */ long counted() { return end - dropped; }
  /** The first `n` bytes of a new block are in use, but for `less` of them that nobody will use. Whoever says that has counted them before, see {@link #take}. */
  void counted(long n, long less) { end = n; dropped = less; }
  /** The memory of a part goes back, or that of all of it with its addresses. It counts for whoever has taken over what stood there. */
  void lose(long from, long to) { Machine.drop(at + from, to - from); } void lose() { gone = true; Machine.leave(at, most); }
  /** The memory of a part goes back, but for what is not a whole unit; its addresses stay. Nobody reads it any more, and nobody gives it back again. Answers how many bytes that were. */
  long drop(long from, long to) { from = units(from); to = Math.min(to, end) & -UNIT; if (to <= from) return 0; Machine.drop(at + from, to - from); back(to - from); dropped += to - from; if (dropped > end) throw new IllegalStateException("memory that was given back twice"); return to - from; }
  private long dropped;
  /** All of it goes back. Once is enough. */
  void leave() { if (gone) return; gone = true; Machine.leave(at, most); back(end - dropped); }
}
