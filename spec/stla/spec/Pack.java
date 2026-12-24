package stla.spec;

import java.util.*;

/**
 * How the words of a state lie in a few words of 64 bits: each of them has a place of its own, and no place goes from one word into the next.
 * Equal states always have equal bits. A value that has no place needs a wider layout, and then all rows are written again.
 */
final class Pack {
  /** For each word of a state: where it lies, how many bits it has there, and the number that the bits 0 stand for. */
  final int[] word, shift, bits; final long[] low;
  /** Words of a row. */
  final int width;
  private Pack(int[] bits, long[] low) {
    this.bits = bits; this.low = low; word = new int[bits.length]; shift = new int[bits.length];
    int w = 0, s = 0;
    for (int i = 0; i < bits.length; i++) { if (s + bits[i] > 64) { w++; s = 0; } word[i] = w; shift[i] = s; s += bits[i]; }
    width = w + 1;
  }

  /** What is known about the words before the first layout: the smallest and the largest number seen. */
  static final class Seen {
    final long[] min, max; long states;
    Seen(int words) { min = new long[words]; max = new long[words]; }
    void add(long[] w, int from) { for (int i = 0; i < min.length; i++) { long x = w[from + i]; if (states == 0 || x < min[i]) min[i] = x; if (states == 0 || x > max[i]) max[i] = x; } states++; }
  }
  /** Bits that a word needs whatever happens, or 0 for numbers, where nobody knows. */
  private static void fixed(Shape s, int[] at, int[] bits) {
    if (s == null) return;
    switch (s.kind) {
      case Shape.BOOL: bits[at[0]++] = 1; return;
      case Shape.SET: bits[at[0]++] = Math.max(1, s.list.length); return;
      case Shape.SEQ: bits[at[0]++] = need(s.parts.length); for (Shape p : s.parts) fixed(p, at, bits); return;
      case Shape.FCN: for (Shape p : s.parts) fixed(p, at, bits); return;
      default: at[0] += s.words();
    }
  }
  private static int need(long n) { return Math.max(1, 64 - Long.numberOfLeadingZeros(n)); }

  /** A layout for these forms with room for what was seen, and for more where that costs no word. */
  static Pack of(Shape[] shapes, Seen seen) {
    int n = seen.min.length; int[] bits = new int[n]; long[] low = new long[n], room = new long[n]; int[] at = {0};
    for (Shape s : shapes) fixed(s, at, bits);
    if (at[0] != n) throw new IllegalStateException("words of a state");
    int[] all = bits.clone();
    for (int i = 0; i < n; i++) if (bits[i] == 0) { low[i] = Math.min(0, seen.min[i]); room[i] = seen.max[i] - low[i]; all[i] = Math.min(need(room[i]) + 1, 33); }
    Pack p = new Pack(all, low);
    // One bit more for each number, as long as the rows do not become longer.
    for (int more = 1; more < 32; more++) {
      int[] b = all.clone(); boolean any = false;
      for (int i = 0; i < n; i++) if (bits[i] == 0 && b[i] < 33) { b[i]++; any = true; }
      if (!any) break;
      Pack q = new Pack(b, low); if (q.width > p.width) break;
      p = q; all = b;
    }
    return p;
  }
  /** For tests: some numbers get fewer bits. */
  Pack squeeze(Random r) { int[] b = bits.clone(); for (int i = 0; i < b.length; i++) if (b[i] > 4 && r.nextInt(3) == 0) b[i] = 1 + r.nextInt(3); return new Pack(b, low.clone()); }
  /** A layout in which this state has a place, too. */
  Pack with(long[] w, int from) {
    int[] b = bits.clone(); long[] l = low.clone();
    for (int i = 0; i < b.length; i++) {
      long x = w[from + i], top = l[i] + (b[i] == 64 ? -1L : (1L << b[i]) - 1);
      if (b[i] == 64 || x >= l[i] && x <= top) continue;
      l[i] = Math.min(l[i], x); b[i] = Math.min(64, need(Math.max(top, x) - l[i]) + 2);
    }
    return new Pack(b, l);
  }

  /** Whether all words have a place. */
  boolean fits(long[] w, int from) { for (int i = 0; i < bits.length; i++) if (bits[i] < 64 && w[from + i] - low[i] >>> bits[i] != 0) return false; return true; }
  /** Writes a row; false if a word has no place. */
  boolean pack(long[] w, int from, long[] row, int to) {
    for (int i = 0; i < width; i++) row[to + i] = 0;
    for (int i = 0; i < bits.length; i++) { long x = w[from + i] - low[i]; if (bits[i] < 64 && x >>> bits[i] != 0) return false; row[to + word[i]] |= x << shift[i]; }
    return true;
  }
  void unpack(long[] row, int from, long[] w, int to) { for (int i = 0; i < bits.length; i++) { long x = row[from + word[i]] >>> shift[i]; if (bits[i] < 64) x &= (1L << bits[i]) - 1; w[to + i] = x + low[i]; } }

  /** The hash of a row. The code has the same steps, see {@link Whole}. */
  static final long MIX = 0x9e3779b97f4a7c15L;
  long hash(long[] row, int at) { long h = row[at]; for (int i = 1; i < width; i++) { h *= MIX; h ^= h >>> 32 ^ row[at + i]; } h ^= h >>> 32; return h * MIX; }
}
