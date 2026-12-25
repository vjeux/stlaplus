package stla.spec;

import java.util.Arrays;

/** Records of bits, all of the same length, one behind the other. */
final class Bits {
  private static final int BITS = 13, PART = 1 << BITS;
  private long[][] parts = new long[16][]; private int used; final int each;
  Bits(int each) { this.each = each; }
  /** Words that are needed so that there are `n` records. */
  long needs(long n) { long k = (n * each + 63 >> 6) + 1 - ((long) used << BITS); return k <= 0 ? 0 : (k + PART - 1 >> BITS) * (PART + 2); }
  void room(long n) {
    long k = (n * each + 63 >> 6) + 1;
    while ((long) used << BITS < k) { if (used == parts.length) parts = Arrays.copyOf(parts, used * 2); long[] p = new long[PART]; parts[used++] = p; }
  }
  /** `n` bits, at most 64, from place `at` of a record on. */
  long get(int record, int at, int n) {
    if (n == 0) return 0;
    long b = (long) record * each + at, w = b >> 6; int s = (int) b & 63; long x = parts[(int) (w >> BITS)][(int) w & PART - 1] >>> s;
    if (s + n > 64) { w++; x |= parts[(int) (w >> BITS)][(int) w & PART - 1] << 64 - s; }
    return n == 64 ? x : x & (1L << n) - 1;
  }
  /** All bits of a record are 0 again. */
  void clear(int record) { for (int at = 0; at < each; at += 64) { int n = Math.min(64, each - at); long b = (long) record * each + at, w = b >> 6, m = n == 64 ? -1L : (1L << n) - 1; int s = (int) b & 63; parts[(int) (w >> BITS)][(int) w & PART - 1] &= ~(m << s); if (s + n > 64) { w++; parts[(int) (w >> BITS)][(int) w & PART - 1] &= ~(m >>> 64 - s); } } }
  /** Sets the bits that are 1 in `x`. */
  void set(int record, int at, int n, long x) {
    if (x == 0) return;
    long b = (long) record * each + at, w = b >> 6; int s = (int) b & 63; parts[(int) (w >> BITS)][(int) w & PART - 1] |= x << s;
    if (s + n > 64) { w++; parts[(int) (w >> BITS)][(int) w & PART - 1] |= x >>> 64 - s; }
  }
}
