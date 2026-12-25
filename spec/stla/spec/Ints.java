package stla.spec;

import java.util.Arrays;

/** A long list of numbers, in pieces, so nothing is copied when it grows. */
final class Ints {
  private static final int BITS = 14, PART = 1 << BITS;
  private int[][] parts = new int[16][]; private int used; int size;
  /** Words of 64 bits that are needed for `n` more numbers. */
  long needs(int n) { long k = (long) size + n - ((long) used << BITS); return k <= 0 ? 0 : (k + PART - 1 >> BITS) * (PART / 2 + 2); }
  /** Makes room for them. */
  void room(int n) {
    while ((long) used << BITS < (long) size + n) { if (used == parts.length) parts = Arrays.copyOf(parts, used * 2); int[] p = new int[PART]; parts[used++] = p; }
  }
  /** Adds a number for which there is room. */
  void add(int x) { parts[size >> BITS][size & PART - 1] = x; size++; }
  int get(int i) { return parts[i >> BITS][i & PART - 1]; }
}
