package stla.spec;

import java.util.Arrays;

/** Fingerprints in one array. A place is chosen by the upper bits, so the array is nearly sorted. 0 stands for an empty place. */
final class Table {
  private long[] t = new long[1 << 12]; private int shift = 64 - 12, n; private boolean zero;
  private final long most;
  /** `most`: how many places it may have. */
  Table(long most) { this.most = most; }
  long size() { return n + (zero ? 1 : 0); }
  boolean contains(long fp) { if (fp == 0) return zero; int m = t.length - 1, q = (int) (fp >>> shift); long x; while ((x = t[q]) != 0) { if (x == fp) return true; q = q + 1 & m; } return false; }
  /** Whether it is new. There has to be room for it. */
  boolean add(long fp) {
    if (fp == 0) { if (zero) return false; return zero = true; }
    int m = t.length - 1, q = (int) (fp >>> shift); long x;
    while ((x = t[q]) != 0) { if (x == fp) return false; q = q + 1 & m; }
    t[q] = fp; n++; return true;
  }
  /** Makes room for `k` more, so that at least half of the places stay empty; false if that is not possible. */
  boolean room(int k) {
    while ((long) n + k > t.length / 2) {
      if (t.length * 2L > most || t.length > 1 << 29) return false;
      long[] old = t, x; try { x = new long[old.length * 2]; } catch (OutOfMemoryError e) { return false; }
      int m = x.length - 1; shift--;
      for (long fp : old) if (fp != 0) { int q = (int) (fp >>> shift); while (x[q] != 0) q = q + 1 & m; x[q] = fp; }
      t = x;
    }
    return true;
  }
  long[] all() { long[] r = new long[n + (zero ? 1 : 0)]; int k = zero ? 1 : 0; for (long fp : t) if (fp != 0) r[k++] = fp; return r; }
  /**
   * What `checkFPs` of TLC's sets says: they are told apart by the first `bits` bits, and each has the numbers without the first bit, in order.
   * The answer is the smallest distance of two neighbors in one of them.
   */
  long distance(int bits) {
    long[] a = all(); for (int i = 0; i < a.length; i++) a[i] ^= Long.MIN_VALUE; Arrays.sort(a);
    long d = Long.MAX_VALUE;
    for (int i = 1; i < a.length; i++) { long x = a[i - 1] ^ Long.MIN_VALUE, y = a[i] ^ Long.MIN_VALUE; if (x >>> 64 - bits == y >>> 64 - bits) d = Math.min(d, (y & Long.MAX_VALUE) - (x & Long.MAX_VALUE)); }
    return d;
  }
}
