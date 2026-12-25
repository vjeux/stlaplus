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
  /** Words that are alike, as the entries of a function are, have the same number. `more` says for each number whether one of them has already needed more bits. */
  private final int[] group; private final boolean[] more;
  private Pack(int[] bits, long[] low, int[] group, boolean[] more) {
    this.bits = bits; this.low = low; this.group = group; this.more = more; word = new int[bits.length]; shift = new int[bits.length];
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
  /** The place of a word in a form, whatever the entry of a function or sequence is that it belongs to. */
  private static final class Kind { int number = -1; private Kind each; private final Map<Integer, Kind> parts = new HashMap<>(); Kind each() { return each == null ? each = new Kind() : each; } Kind part(int i) { return parts.computeIfAbsent(i, x -> new Kind()); } }
  private static int alike(Shape s, Kind k, int[] at, int[] group, int n) {
    if (s == null) return n;
    if (s.kind == Shape.SEQ) group[at[0]++] = n++;
    if (s.kind == Shape.SEQ || s.kind == Shape.FCN) { boolean own = s.kind == Shape.FCN && (s.form == V.RECORD || s.form == V.TUPLE && s.parts.length <= 8); for (int i = 0; i < s.parts.length; i++) n = alike(s.parts[i], own ? k.part(i) : k.each(), at, group, n); return n; }
    for (int i = 0; i < s.words(); i++) { Kind x = s.words() == 1 ? k : k.part(-1 - i); if (x.number < 0) x.number = n++; group[at[0]++] = x.number; }
    return n;
  }
  private static int need(long n) { return Math.max(1, 64 - Long.numberOfLeadingZeros(n)); }

  /** A layout for these forms with room for what was seen, and for more where that costs no word. */
  static Pack of(Shape[] shapes, Seen seen) {
    int n = seen.min.length; int[] bits = new int[n]; long[] low = new long[n], room = new long[n]; int[] at = {0};
    for (Shape s : shapes) fixed(s, at, bits);
    if (at[0] != n) throw new IllegalStateException("words of a state");
    int[] all = bits.clone();
    for (int i = 0; i < n; i++) if (bits[i] == 0) { low[i] = Math.min(0, seen.min[i]); room[i] = seen.max[i] - low[i]; all[i] = Math.min(need(room[i]) + 1, 33); }
    int[] group = new int[n]; at[0] = 0; int k = 0; Kind top = new Kind(); for (int i = 0; i < shapes.length; i++) k = alike(shapes[i], top.part(i), at, group, k);
    Pack p = new Pack(all, low, group, new boolean[k]);
    // One bit more for each number, as long as the rows do not become longer.
    for (int more = 1; more < 32; more++) {
      int[] b = all.clone(); boolean any = false;
      for (int i = 0; i < n; i++) if (bits[i] == 0 && b[i] < 33) { b[i]++; any = true; }
      if (!any) break;
      Pack q = new Pack(b, low, group, p.more); if (q.width > p.width) break;
      p = q; all = b;
    }
    return p;
  }
  /** For tests: some numbers get fewer bits. */
  Pack squeeze(Random r) { int[] b = bits.clone(); for (int i = 0; i < b.length; i++) if (b[i] > 4 && r.nextInt(3) == 0) b[i] = 1 + r.nextInt(3); return new Pack(b, low.clone(), group, more); }
  /** A layout in which this state has a place, too. When a second one of some words that are alike needs more bits, all of them get them: else each could come on its own, and all rows
   *  would be written again each time. */
  Pack with(long[] w, int from) {
    int[] b = bits.clone(); long[] l = low.clone(); boolean[] m = more.clone(), all = new boolean[m.length]; boolean any = false;
    for (int i = 0; i < b.length; i++) {
      long x = w[from + i], top = l[i] + (b[i] == 64 ? -1L : (1L << b[i]) - 1);
      if (b[i] == 64 || x >= l[i] && x <= top) continue;
      l[i] = Math.min(l[i], x); b[i] = Math.min(64, need(Math.max(top, x) - l[i]) + 2);
      if (m[group[i]]) all[group[i]] = any = true; m[group[i]] = true;
    }
    if (any) {
      long[] lo = new long[m.length], hi = new long[m.length]; boolean[] some = new boolean[m.length];
      for (int i = 0; i < b.length; i++) { int g = group[i]; if (b[i] > 62) all[g] = false; if (!all[g]) continue; long top = l[i] + (1L << b[i]) - 1; lo[g] = some[g] ? Math.min(lo[g], l[i]) : l[i]; hi[g] = some[g] ? Math.max(hi[g], top) : top; some[g] = true; }
      for (int i = 0; i < b.length; i++) if (all[group[i]]) { l[i] = lo[group[i]]; b[i] = need(hi[group[i]] - l[i]); }
    }
    return new Pack(b, l, group, m);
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
