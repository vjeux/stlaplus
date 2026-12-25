package stla.spec;

import java.util.Arrays;

/** Numbers for fingerprints, in the order in which they come. */
final class Numbers {
  private static final int BITS = 14, PART = 1 << BITS;
  private long[][] parts = new long[16][]; private int used, size; private int[] table = new int[1 << 10];
  int size() { return size; }
  long get(int k) { return parts[k >> BITS][k & PART - 1]; }
  long[] all() { long[] r = new long[size]; for (int i = 0; i < size; i += PART) System.arraycopy(parts[i >> BITS], 0, r, i, Math.min(PART, size - i)); return r; }
  /** Words of 64 bits that one more number can need. */
  long needs() { return (size == used << BITS ? PART + 2 : 0) + (size * 2L >= table.length ? table.length : 0); }
  /** The number of a fingerprint, or -1. */
  int find(long fp) { int m = table.length - 1, q = (int) (fp * 0x9e3779b97f4a7c15L >>> 33) & m, x; while ((x = table[q]) != 0) { if (get(x - 1) == fp) return x - 1; q = q + 1 & m; } return -1; }
  int add(long fp) {
    if (size == used << BITS) { if (used == parts.length) parts = Arrays.copyOf(parts, used * 2); long[] p = new long[PART]; parts[used++] = p; }
    if (size * 2L >= table.length) { int[] t = new int[table.length * 2]; for (int x : table) if (x != 0) put(t, get(x - 1), x); table = t; }
    parts[size >> BITS][size & PART - 1] = fp; put(table, fp, ++size); return size - 1;
  }
  private static void put(int[] t, long fp, int x) { int m = t.length - 1, q = (int) (fp * 0x9e3779b97f4a7c15L >>> 33) & m; while (t[q] != 0) q = q + 1 & m; t[q] = x; }
}
