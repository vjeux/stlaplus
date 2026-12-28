package stla.spec;

import java.util.Arrays;

/** Fingerprints in one array. A place is chosen by the upper bits, so the array is nearly sorted. 0 stands for an empty place. */
final class Table {
  private final long[] t; private int n; private boolean zero;
  /** Bytes for so many fingerprints: a fifth of the places stays empty, so that few have to be looked at. */
  static long bytes(long n) { return 8 * places(n); }
  private static long places(long n) { return n + n / 4 + 16; }
  /** For so many fingerprints at most. */
  Table(long n) { t = new long[(int) places(n)]; }
  long size() { return n + (zero ? 1 : 0); }
  private int place(long fp) { return (int) ((fp >>> 32) * t.length >>> 32); }
  boolean contains(long fp) { if (fp == 0) return zero; int q = place(fp); long x; while ((x = t[q]) != 0) { if (x == fp) return true; if (++q == t.length) q = 0; } return false; }
  /** Whether it is new. */
  boolean add(long fp) {
    if (fp == 0) { if (zero) return false; return zero = true; }
    int q = place(fp); long x; while ((x = t[q]) != 0) { if (x == fp) return false; if (++q == t.length) q = 0; }
    t[q] = fp; n++; return true;
  }
  long[] all() { long[] r = new long[n + (zero ? 1 : 0)]; int k = zero ? 1 : 0; for (long fp : t) if (fp != 0) r[k++] = fp; return r; }
  /**
   * What `checkFPs` of TLC's sets says: they are told apart by the first `bits` bits, and each has the numbers without the first bit, in order.
   * The answer is the smallest distance of two neighbors in one of them.
   */
  static long distance(long[] a, int bits) {
    sort(a); long d = Long.MAX_VALUE;
    for (int i = 1; i < a.length; i++) { long x = a[i - 1], y = a[i]; if (x >>> 64 - bits == y >>> 64 - bits) d = Math.min(d, (y & Long.MAX_VALUE) - (x & Long.MAX_VALUE)); }
    return d;
  }
  /** Sorts numbers without a sign that are spread evenly: first by the upper bits, so that few of them share a place, and then the neighbors. */
  static void sort(long[] a) {
    int n = a.length, b = 64 - Math.max(1, 31 - Integer.numberOfLeadingZeros(n | 2)); int[] c = new int[(1 << 64 - b) + 1]; long[] r = new long[n];
    for (long x : a) c[(int) (x >>> b) + 1]++; for (int i = 1; i < c.length; i++) c[i] += c[i - 1]; for (long x : a) r[c[(int) (x >>> b)]++] = x;
    for (int i = 1; i < n; i++) { long x = r[i]; int j = i; while (j > 0 && Long.compareUnsigned(r[j - 1], x) > 0) { r[j] = r[j - 1]; j--; } r[j] = x; }
    System.arraycopy(r, 0, a, 0, n);
  }
}
