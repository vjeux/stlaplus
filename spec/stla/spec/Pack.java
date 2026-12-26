package stla.spec;

import java.util.*;

/**
 * How the words of a state lie in a few words of 64 bits: each of them has a place of its own, and no place goes from one word into the next.
 * Equal states always have equal bits. A value that has no place needs a wider layout, and then all rows are written again.
 *
 * A word of {@link Terms} is two numbers: the class of the value, which is all that counts for equality, and its form, which says how TLC prints it. The forms stand behind the words that are
 * compared. So a state that is equal to one that is there already is found, and the first one stays, with its forms, as in TLC.
 *
 * With VIEW or SYMMETRY, only the words in front are compared: a word for the key, or those that {@link Front} names. Up to symmetry, the words that a permutation can change are there twice: the smallest ones that the
 * permutations make of them, which are compared, and behind these the ones of the state itself.
 *
 * The design follows blood-tla (https://github.com/BeLazy167/blood-tla), Copyright (c) 2026 BeLazy167, MIT license, see spec/LICENSE-blood-tla: equal states have equal bits, and no place goes from one word into the next; words that a permutation puts into the place of each other have the same room.
 */
final class Pack {
  /** For each word of a state: where it lies, how many bits it has there, and the number that the bits 0 stand for. */
  final int[] word, shift, bits; final long[] low;
  /** Words of a row that are compared, and all of them. */
  final int width, total; /** Words up to the forms. */ final int body;
  /** For each word of a state that is one of {@link Terms}: where its form lies; -1 for the others. */
  final int[] form;
  /** Words that are alike, as the entries of a function are, have the same number. `more` says for each number whether one of them has already needed more bits. */
  private final int[] group; private final boolean[] more;
  /** Which words are those of {@link Terms}. */
  private final boolean[] any;
  /** Whether a row begins with a word for the key: the class of what TLC takes the fingerprint of, if that is not the state itself. Then only this word is compared. */
  final boolean keyed;
  /** The words that are compared if these are not all; else null. Where the smallest ones begin, how many of them there are, and how far behind them the words stand that they were made from. */
  final Front front; final int key, moving;
  private Pack(int[] bits, long[] low, int[] group, boolean[] more, boolean[] any, boolean keyed, Front front) {
    this.front = front;
    this.keyed = keyed; this.any = any; this.bits = bits; this.low = low; this.group = group; this.more = more; word = new int[bits.length]; shift = new int[bits.length];
    int w = keyed ? 1 : 0, s = 0, k = -1, m = 0;
    for (int j = 0; j < bits.length; j++) {
      int i = front == null ? j : front.order[j]; if (s + bits[i] > 64 || front != null && j == front.still && s > 0) { w++; s = 0; }
      if (front != null && j == front.still) { k = w; if (front instanceof Images) for (int x = j, y = 64; x < bits.length; x++) { int b = bits[front.order[x]]; if (y + b > 64) { m++; y = 0; } y += b; } w += m; }
      word[i] = w; shift[i] = s; s += bits[i];
    }
    body = w + 1; key = k < 0 ? body : k; moving = m; width = keyed ? 1 : front == null ? body : key + moving; form = new int[bits.length]; Arrays.fill(form, -1);
    int f = 0; for (int i = 0; i < bits.length; i++) if (this.any[i]) form[i] = f++;
    total = body + (f + 1) / 2;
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
      case Shape.SET: for (int i = 0; i < s.words(); i++) bits[at[0]++] = Math.max(1, V.bits(s.list.length, i)); return;
      case Shape.SEQ: bits[at[0]++] = need(s.parts.length); for (Shape p : s.parts) fixed(p, at, bits); return;
      case Shape.FCN: for (Shape p : s.parts) fixed(p, at, bits); return;
      case Shape.ANY: bits[at[0]++] = 32; return;
      default: at[0] += s.words();
    }
  }
  private static void any(Shape s, int[] at, boolean[] any) { if (s == null) return; if (s.kind == Shape.ANY) any[at[0]] = true; if (s.kind == Shape.SEQ) at[0]++; if (s.kind == Shape.SEQ || s.kind == Shape.FCN) { for (Shape p : s.parts) any(p, at, any); return; } at[0] += s.words(); }
  private static void names(Shape s, int[] at, boolean[] name) { if (s == null) return; if (s.kind == Shape.STR) name[at[0]] = true; if (s.kind == Shape.SEQ) at[0]++; if (s.kind == Shape.SEQ || s.kind == Shape.FCN) { for (Shape p : s.parts) names(p, at, name); return; } at[0] += s.words(); }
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
  static Pack of(Shape[] shapes, Seen seen, boolean keyed) { return of(shapes, seen, keyed, null); }
  static Pack of(Shape[] shapes, Seen seen, boolean keyed, Front front) {
    int n = seen.min.length; int[] bits = new int[n]; long[] low = new long[n], room = new long[n]; int[] at = {0};
    for (Shape s : shapes) fixed(s, at, bits);
    if (at[0] != n) throw new IllegalStateException("words of a state");
    int[] all = bits.clone(), group = new int[n]; at[0] = 0; int k = 0; Kind top = new Kind(); for (int i = 0; i < shapes.length; i++) k = alike(shapes[i], top.part(i), at, group, k);
    // The names in one place of a state are often neighbors, see `Kept`: the bits 0 stand for the first of them.
    boolean[] name = new boolean[n]; at[0] = 0; for (Shape s : shapes) names(s, at, name); long[] least = new long[k]; Arrays.fill(least, Long.MAX_VALUE); for (int i = 0; i < n; i++) if (name[i]) least[group[i]] = Math.min(least[group[i]], seen.min[i]);
    for (int i = 0; i < n; i++) if (bits[i] == 0) { low[i] = name[i] ? least[group[i]] : Math.min(0, seen.min[i]); room[i] = seen.max[i] - low[i]; all[i] = Math.min(need(room[i]), 33); }
    boolean[] any = new boolean[n]; at[0] = 0; for (Shape s : shapes) any(s, at, any);
    even(all, low, front); Pack p = new Pack(all, low, group, new boolean[k], any, keyed, front);
    // One bit more for each number, as long as the rows do not become longer.
    for (int more = 1; more < 32; more++) {
      int[] b = all.clone(); boolean one = false;
      for (int i = 0; i < n; i++) if (bits[i] == 0 && b[i] < 33) { b[i]++; one = true; }
      if (!one) break;
      even(b, low, front); Pack q = new Pack(b, low, group, p.more, any, keyed, front); if (q.body > p.body || p.small() && !q.small()) break;
      p = q; all = b;
    }
    // What is left goes to one after the other. Short rows are worth more than room for numbers that may never come: those cost a wider layout.
    for (boolean one = n <= 400; one; ) { one = false; for (int i = 0; i < n; i++) if (bits[i] == 0 && all[i] < 33) { int[] b = all.clone(); b[i]++; even(b, low, front); Pack q = new Pack(b, low, group, p.more, any, keyed, front); if (q.body == p.body && (q.small() || !p.small())) { p = q; all = b; one = true; } } }
    return p;
  }
  /** Words that a permutation can put into the place of each other get the same room there. */
  private static void even(int[] bits, long[] low, Front f) {
    if (f == null) return; int n = bits.length; long[] lo = new long[n]; int[] b = new int[n]; for (int i = 0; i < n; i++) { int r = f.room[i]; bits[i] = Math.max(bits[i], f.least[i]); if (b[r] == 0) { lo[r] = low[i]; b[r] = bits[i]; } else lo[r] = Math.min(lo[r], low[i]); }
    for (int i = 0; i < n; i++) { int r = f.room[i]; b[r] = Math.max(b[r], bits[i] == 64 ? 64 : Math.min(64, need((1L << bits[i]) - 1 + low[i] - lo[r]))); }
    for (int i = 0; i < n; i++) { bits[i] = b[f.room[i]]; low[i] = lo[f.room[i]]; }
  }
  /** For tests: some numbers get fewer bits. */
  Pack squeeze(Random r) { int[] b = bits.clone(); long[] l = low.clone(); for (int i = 0; i < b.length; i++) if (b[i] > 4 && !any[i] && r.nextInt(3) == 0) b[i] = 1 + r.nextInt(3); even(b, l, front); return new Pack(b, l, group, more, any, keyed, front); }
  /** A layout in which this state has a place, too. When a second one of some words that are alike needs more bits, all of them get them: else each could come on its own, and all rows
   *  would be written again each time. */
  Pack with(long[] w, int from) {
    int[] b = bits.clone(); long[] l = low.clone(); boolean[] m = more.clone(), all = new boolean[m.length]; boolean one = false;
    for (int i = 0; i < b.length; i++) {
      long x = w[from + i], top = l[i] + (b[i] == 64 ? -1L : (1L << b[i]) - 1);
      if (b[i] == 64 || any[i] || x >= l[i] && x <= top) continue;
      l[i] = Math.min(l[i], x); b[i] = Math.min(64, need(Math.max(top, x) - l[i]) + 2);
      if (m[group[i]]) all[group[i]] = one = true; m[group[i]] = true;
    }
    if (one) {
      long[] lo = new long[m.length], hi = new long[m.length]; boolean[] some = new boolean[m.length];
      for (int i = 0; i < b.length; i++) { int g = group[i]; if (b[i] > 62) all[g] = false; if (!all[g]) continue; long top = l[i] + (1L << b[i]) - 1; lo[g] = some[g] ? Math.min(lo[g], l[i]) : l[i]; hi[g] = some[g] ? Math.max(hi[g], top) : top; some[g] = true; }
      for (int i = 0; i < b.length; i++) if (all[group[i]]) { l[i] = lo[group[i]]; b[i] = need(hi[group[i]] - l[i]); }
    }
    even(b, l, front); return new Pack(b, l, group, m, any, keyed, front);
  }

  /** Whether all words have a place. */
  boolean fits(long[] w, int from) { for (int i = 0; i < bits.length; i++) if (bits[i] < 64 && !any[i] && w[from + i] - low[i] >>> bits[i] != 0) return false; return true; }
  /** Writes a row; false if a word has no place, or if TLC might fail to compare something. */
  boolean pack(long[] w, int from, long[] row, int to) {
    for (int i = 0; i < total; i++) row[to + i] = 0;
    for (int i = 0; i < bits.length; i++) {
      long x = w[from + i]; if (any[i]) { row[to + body + form[i] / 2] |= x >>> 32 << 32 * (form[i] & 1); x &= 0xffffffffL; }
      x -= low[i]; if (bits[i] < 64 && x >>> bits[i] != 0) return false; row[to + word[i]] |= x << shift[i];
    }
    if (keyed) row[to] = w[from + bits.length];
    return moving == 0 || images().key(row, to);
  }
  /** Whether two rows have the same state, but for the forms. */
  boolean same(long[] r, int a, long[] s, int b) { for (int j = keyed ? 1 : 0; j < body; j++) if ((j < key || j >= key + moving) && r[a + j] != s[b + j]) return false; return true; }
  /** The rows of this layout with their smallest words, see {@link Images}. */
  private Images.Rows images; Images.Rows images() { if (images == null && front instanceof Images) images = ((Images) front).rows(this); return images; }
  /** Whether the words that are compared have to be made from the others, see {@link Keys#fill}. */
  boolean fills() { return moving > 0; }
  void unpack(long[] row, int from, long[] w, int to) { for (int i = 0; i < bits.length; i++) { long x = row[from + word[i]] >>> shift[i]; if (bits[i] < 64) x &= (1L << bits[i]) - 1; x += low[i]; if (any[i]) x |= row[from + body + form[i] / 2] >>> 32 * (form[i] & 1) << 32; w[to + i] = x; } if (keyed) w[to + bits.length] = row[from]; }
  boolean any(int i) { return any[i]; }
  /** Whether a row is one word whose highest bit is always 0. */
  boolean small() { if (total != 1 || keyed || front != null) return false; int n = 0; for (int b : bits) n += b; return n < 64; }

  /** The hash of a row. The code has the same steps, see {@link Whole}. */
  static final long MIX = 0x9e3779b97f4a7c15L;
  /** The same for a row of one word. */
  static long hash(long x) { return (x ^ x >>> 32) * MIX; }
  long hash(long[] row, int at) { long h = row[at]; for (int i = 1; i < width; i++) { h *= MIX; h ^= h >>> 32 ^ row[at + i]; } h ^= h >>> 32; return h * MIX; }
}
