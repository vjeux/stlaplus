package stla.spec;

import java.util.Arrays;

/** Fingerprints in one block outside of the heap, see {@link Blocks}. A place is chosen by the upper bits, so they are nearly sorted. 0 stands for an empty place. */
final class Table {
  private final Blocks b; private final long t, places; private long n; private boolean zero;
  /** Bytes for so many fingerprints: a fifth of the places stays empty, so that few have to be looked at. */
  static long bytes(long n) { return 8 * places(n); }
  private static long places(long n) { return n + n / 4 + 16; }
  private Table(Blocks b, long places) { this.b = b; t = b.at; this.places = places; }
  /** For so many fingerprints at most; null if there is no memory for them. */
  static Table of(long n) { long p = places(n); Blocks b = Blocks.of(8 * p); if (b == null) return null; if (!b.upto(8 * p)) { b.leave(); return null; } return new Table(b, p); }
  void leave() { b.leave(); }
  private long at(long q) { return Machine.get(t + 8 * q); }
  long size() { return n + (zero ? 1 : 0); }
  private long place(long fp) { return Math.unsignedMultiplyHigh(fp, places); }
  boolean contains(long fp) { if (fp == 0) return zero; long q = place(fp), x; while ((x = at(q)) != 0) { if (x == fp) return true; if (++q == places) q = 0; } return false; }
  /** Whether it is new. */
  boolean add(long fp) {
    if (fp == 0) { if (zero) return false; return zero = true; }
    long q = place(fp), x; while ((x = at(q)) != 0) { if (x == fp) return false; if (++q == places) q = 0; }
    Machine.put(t + 8 * q, fp); n++; return true;
  }
  /** Those whose first `more` bits are `at` go into `to`, from `k` on; if that is null, they are only counted. They stand where they belong or behind it, with no empty place in between. */
  private int some(int more, long at, long[] to, int k) {
    if (more == 0) { for (long q = 0; q < places; q++) { long x = at(q); if (x != 0) { if (to != null) to[k] = x; k++; } } }
    else for (long q = place(at << 64 - more), n = place(at << 64 - more | -1L >>> more) - q; ; n--, q = q + 1 == places ? 0 : q + 1) { long x = at(q); if (x == 0 && n <= 0) break; if (x == 0 || x >>> 64 - more != at) continue; if (to != null) to[k] = x; k++; }
    if (zero && at == 0) { if (to != null) to[k] = 0; k++; } return k;
  }
  /** Fingerprints in lists by their first bits: when many states are there, no array may be as long as all of them. */
  static final class Lists {
    /** So many shall be in a list. `-Dstla.compile.list=N`, for tests. */ private static final long EACH = Long.getLong("stla.compile.list", Math.max(1 << 12, Math.min(1 << 20, Blocks.HEAP >> 10)));
    private static final int BITS = 10, PART = 1 << BITS; private final int more; private final long[][][] l; private final int[] n;
    Lists(long all) { int m = 0; while (all >> m > EACH && m < 16) m++; more = m; l = new long[1 << m][1][]; n = new int[1 << m]; }
    void add(long x) { int b = more == 0 ? 0 : (int) (x >>> 64 - more), k = n[b]++, p = k >> BITS; if (p == l[b].length) l[b] = Arrays.copyOf(l[b], 2 * p); if (l[b][p] == null) l[b][p] = new long[PART]; l[b][p][k & PART - 1] = x; }
    /** One of the lists, with those of `old`, in order and without the first bits: those are the same. The list is empty then. */
    private long[] take(int b, Table old) {
      int m = n[b]; long[] a = new long[old == null ? m : old.some(more, b, null, m)]; for (int k = 0; k < m; k += PART) { System.arraycopy(l[b][k >> BITS], 0, a, k, Math.min(PART, m - k)); l[b][k >> BITS] = null; }
      if (old != null) old.some(more, b, a, m); if (more > 0) for (int i = 0; i < a.length; i++) a[i] <<= more; sort(a); return a;
    }
  }
  /**
   * What `checkFPs` of TLC's sets says about the fingerprints in both: they are told apart by the first `bits` bits, and each has the numbers without the first bit, in order.
   * The answer is the smallest distance of two neighbors in one of them.
   */
  static long distance(Table old, Lists l, int bits) {
    long d = Long.MAX_VALUE, x = 0; boolean any = false;
    for (int b = 0; b < l.n.length; b++) for (long z : l.take(b, old)) { long y = l.more == 0 ? z : (long) b << 64 - l.more | z >>> l.more; if (any && x >>> 64 - bits == y >>> 64 - bits) d = Math.min(d, (y & Long.MAX_VALUE) - (x & Long.MAX_VALUE)); x = y; any = true; }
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
