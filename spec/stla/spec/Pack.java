package stla.spec;

import java.util.*;

/**
 * How the words of a state lie in a few words of 64 bits: each of them has a place of its own, and no place goes from one word into the next.
 * Equal states always have equal bits. A value that has no place needs a wider layout, and then all rows are written again.
 *
 * A word of {@link Terms} is two numbers: the class of the value, which is all that counts for equality, and its form, which says how TLC prints it. The forms stand behind the words that are
 * compared. So a state that is equal to one that is there already is found, and the first one stays, with its forms, as in TLC. Nearly always all values are written like the first one that is equal to them, and then the class is the number of the
 * form, too. So a form only has a place from the first state on for which that is not enough.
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
  /** For each word of a state that is one of {@link Terms}: where its form lies; -1 for the others, and where no form has a place because each one was the first of its class so far. */
  final int[] form;
  /** Which of these words have a place for their form. */
  private final boolean[] own;
  /** Words that are alike, as the entries of a function are, have the same number. */
  private final int[] group;
  /** Which words are those of {@link Terms}. */
  private final boolean[] any;
  /** Whether a row begins with a word for the key: the class of what TLC takes the fingerprint of, if that is not the state itself. Then only this word is compared. */
  final boolean keyed;
  /** The words that are compared if these are not all; else null. Where the smallest ones begin, how many of them there are, and how far behind them the words stand that they were made from. */
  final Front front; final int key, moving;
  private Pack(int[] bits, long[] low, int[] group, boolean[] any, boolean keyed, Front front, boolean[] own) {
    this.front = front; this.own = own;
    this.keyed = keyed; this.any = any; this.bits = bits; this.low = low; this.group = group; word = new int[bits.length]; shift = new int[bits.length];
    int w = keyed || front != null && front.upto == 0 ? 1 : 0, s = 0, k = -1, m = 0; // if the view has no words, all states are the same, and one word with 0 says so
    for (int j = 0; j < bits.length; j++) {
      int i = front == null ? j : front.order[j]; if (s + bits[i] > 64 || front != null && (j == front.still || j == front.upto) && s > 0) { w++; s = 0; }
      if (front != null && j == front.still) { k = w; for (int x = j, y = 64; x < front.upto; x++) { int b = bits[front.order[x]]; if (y + b > 64) { m++; y = 0; } y += b; } w += m; }
      word[i] = w; shift[i] = s; s += bits[i];
    }
    body = w + 1; key = k < 0 ? body : k; moving = m; width = keyed ? 1 : front == null ? body : key + moving; form = new int[bits.length]; Arrays.fill(form, -1);
    int f = 0; for (int i = 0; i < bits.length; i++) if (own[i]) form[i] = f++;
    total = body + (f + 1) / 2;
  }

  /** Whether a word of `Terms` is the first form of its class. */
  static boolean first(long x) { return x >>> 32 == (x & 0xffffffffL); }
  /** What is known about the words before the first layout: the smallest and the largest number seen, and whether a word of `Terms` was not the first form of its class. */
  static final class Seen {
    final long[] min, max; final boolean[] odd; long states;
    Seen(int words) { min = new long[words]; max = new long[words]; odd = new boolean[words]; }
    Seen copy() { Seen s = new Seen(min.length); System.arraycopy(min, 0, s.min, 0, min.length); System.arraycopy(max, 0, s.max, 0, max.length); System.arraycopy(odd, 0, s.odd, 0, odd.length); s.states = states; return s; }
    void add(long[] w, int from) { for (int i = 0; i < min.length; i++) { long x = w[from + i]; if (states == 0 || x < min[i]) min[i] = x; if (states == 0 || x > max[i]) max[i] = x; odd[i] |= !first(x); } states++; }
  }
  /** Bits that a word needs whatever happens, or 0 where its form says nothing: names, model values and the ends of intervals. */
  private static void fixed(Shape s, int[] at, int[] bits, long[] low) {
    if (s == null) return;
    switch (s.kind) {
      case Shape.INT: bits[at[0]] = need(s.hi - s.lo); low[at[0]++] = s.lo; return;
      case Shape.BOOL: bits[at[0]++] = 1; return;
      case Shape.SET: for (int i = 0; i < s.words(); i++) bits[at[0]++] = Math.max(1, V.bits(s.list.length, i)); return;
      case Shape.SETS: bits[at[0]++] = need(s.most); for (int i = 0; i < s.most; i++) bits[at[0]++] = Math.max(1, s.list.length); return;
      case Shape.SEQ: bits[at[0]++] = need(s.parts.length); for (Shape p : s.parts) fixed(p, at, bits, low); return;
      case Shape.FCN: for (Shape p : s.parts) fixed(p, at, bits, low); return;
      case Shape.ANY: bits[at[0]++] = 32; return;
      case Shape.ONE: bits[at[0]++] = need(s.list.length - 1); return;
      default: at[0] += s.words();
    }
  }
  /** For tests: whether each word lies at the same place in both. */ boolean same(Pack p) { return Arrays.equals(word, p.word) && Arrays.equals(shift, p.shift) && Arrays.equals(bits, p.bits) && Arrays.equals(low, p.low) && Arrays.equals(form, p.form) && total == p.total && width == p.width; }
  /** The words for which it depends on the rows how much room they need: those whose form says nothing, and those of {@link Terms}, whose own form may need a place. */
  static boolean[] asks(Shape[] shapes, int n) { int[] bits = new int[n], at = {0}; boolean[] r = new boolean[n]; for (Shape s : shapes) fixed(s, at, bits, new long[n]); at[0] = 0; for (Shape s : shapes) any(s, at, r); for (int i = 0; i < n; i++) r[i] |= bits[i] == 0; return r; }
  /** Whether each value that this word has had is the first form of its class: it has no place for another one. */
  boolean plain(int i) { return any[i] && !own[i]; }
  private static void any(Shape s, int[] at, boolean[] any) { if (s == null) return; if (s.kind == Shape.ANY) any[at[0]] = true; if (s.kind == Shape.SEQ) at[0]++; if (s.kind == Shape.SEQ || s.kind == Shape.FCN) { for (Shape p : s.parts) any(p, at, any); return; } at[0] += s.words(); }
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

  /**
   * A layout for these forms with room for what was seen. Where a form says nothing about a word, it gets 8 bits, or 32 if there was a larger number already; all words that are alike get the same.
   *
   * The design follows blood-tla (https://github.com/BeLazy167/blood-tla), Copyright (c) 2026 BeLazy167, MIT license, see spec/LICENSE-blood-tla: the bits for a number of which nobody knows the range, from docs/engine.md, section 2.
   */
  static Pack of(Shape[] shapes, Seen seen, boolean keyed) { return of(shapes, seen, keyed, null); }
  static Pack of(Shape[] shapes, Seen seen, boolean keyed, Front front) {
    int n = seen.min.length; int[] bits = new int[n]; long[] low = new long[n]; int[] at = {0};
    for (Shape s : shapes) fixed(s, at, bits, low);
    if (at[0] != n) throw new IllegalStateException("words of a state");
    int[] group = new int[n]; at[0] = 0; int k = 0; Kind top = new Kind(); for (int i = 0; i < shapes.length; i++) k = alike(shapes[i], top.part(i), at, group, k);
    boolean[] more = new boolean[k], below = new boolean[k]; for (int i = 0; i < n; i++) if (bits[i] == 0) below[group[i]] |= seen.min[i] < 0; for (int i = 0; i < n; i++) if (bits[i] == 0) more[group[i]] |= seen.min[i] < -128 || seen.max[i] > (below[group[i]] ? 127 : 255);
    for (int i = 0; i < n; i++) if (bits[i] == 0) { int g = group[i]; bits[i] = more[g] ? 32 : 8; low[i] = more[g] ? Integer.MIN_VALUE : below[g] ? -128 : 0; }
    boolean[] any = new boolean[n]; at[0] = 0; for (Shape s : shapes) any(s, at, any); even(bits, low, front); return new Pack(bits, low, group, any, keyed, front, owns(new boolean[n], any, group, i -> seen.odd[i]));
  }
  /** Words that a permutation can put into the place of each other get the same room there. */
  private static void even(int[] bits, long[] low, Front f) {
    if (f == null) return; int n = bits.length; long[] lo = new long[n]; int[] b = new int[n]; for (int i = 0; i < n; i++) { int r = f.room[i]; bits[i] = Math.max(bits[i], f.least[i]); if (b[r] == 0) { lo[r] = low[i]; b[r] = bits[i]; } else lo[r] = Math.min(lo[r], low[i]); }
    for (int i = 0; i < n; i++) { int r = f.room[i]; b[r] = Math.max(b[r], bits[i] == 64 ? 64 : Math.min(64, need((1L << bits[i]) - 1 + low[i] - lo[r]))); }
    for (int i = 0; i < n; i++) { bits[i] = b[f.room[i]]; low[i] = lo[f.room[i]]; }
  }
  /** For tests: some numbers get fewer bits. */
  Pack squeeze(Random r) { int[] b = bits.clone(); long[] l = low.clone(); for (int i = 0; i < b.length; i++) if (b[i] > 4 && !any[i] && r.nextInt(3) == 0) b[i] = 1 + r.nextInt(3); even(b, l, front); return new Pack(b, l, group, any, keyed, front, own); }
  /** The same with a place for every form; this one if there is none without. */
  Pack placed() { return Arrays.equals(own, any) ? this : new Pack(bits, low, group, any, keyed, front, any); }
  /** Which words have a place for their form when those that `odd` names need one: all that are alike. When that has happened for three kinds of words, each word gets one: another layout means other code, and all rows are written again. */
  private static boolean[] owns(boolean[] own, boolean[] any, int[] group, java.util.function.IntPredicate odd) {
    int n = any.length; boolean[] g = new boolean[n + 1]; boolean more = false; Set<Integer> have = new HashSet<>(); for (int i = 0; i < n; i++) { if (own[i]) have.add(group[i]); if (any[i] && !own[i] && odd.test(i)) more = g[group[i]] = true; }
    if (!more) return own; if (have.size() > 2) return any; boolean[] r = new boolean[n]; for (int i = 0; i < n; i++) r[i] = own[i] || any[i] && g[group[i]]; return r;
  }
  /**
   * A layout in which this state has a place, too: words of which one was too small get 32 bits, all that are alike. Only `squeeze` takes bits away from a set, and these can need more than that. The same
   * for a form that has none.
   */
  Pack with(long[] w, int from) {
    int[] b = bits.clone(); long[] l = low.clone(); boolean[] more = new boolean[b.length + 1]; for (int i = 0; i < b.length; i++) if (b[i] < 64 && !any[i] && w[from + i] - l[i] >>> b[i] != 0) more[group[i]] = true;
    for (int i = 0; i < b.length; i++) if (more[group[i]]) { if (b[i] < 32) { b[i] = 32; l[i] = Integer.MIN_VALUE; } if (b[i] < 64 && w[from + i] - l[i] >>> b[i] != 0) { b[i] = 64; l[i] = 0; } } even(b, l, front); return new Pack(b, l, group, any, keyed, front, owns(own, any, group, i -> !first(w[from + i])));
  }

  /** Whether `p` is this layout with places for more forms: then all other words of a row stay where they are, and with them all that is compared, and its hash. A row can have as many words as before, but its forms have other places. */
  boolean longer(Pack p) { if (p.front != front || p.keyed != keyed || p.any != any || !Arrays.equals(p.bits, bits) || !Arrays.equals(p.low, low)) return false; for (int i = 0; i < own.length; i++) if (own[i] && !p.own[i] || p.own[i] && (bits[i] != 32 || low[i] != 0)) return false; return true; }
  /**
   * How the words that are not compared come from one layout into such a longer one. Everything that is needed for that is there before the first row moves, so nothing can go wrong in the middle.
   */
  static final class Longer {
    private final int key, had, now, plain, n; private final int[] from, at; private final boolean[] in;
    Longer(Pack a, Pack b) {
      key = a.width; had = a.total - key; now = b.total - key; plain = a.body - key; n = 2 * (b.total - b.body); from = new int[n]; at = new int[n]; in = new boolean[n]; Arrays.fill(from, -1);
      // A form that had no place was the first one of its class, and that number stands with the other words.
      for (int i = 0; i < b.form.length; i++) if (b.form[i] >= 0) { int f = b.form[i], g = a.form[i]; in[f] = g >= 0 || a.word[i] >= key; from[f] = g >= 0 ? plain + g / 2 : in[f] ? a.word[i] - key : a.word[i]; at[f] = g >= 0 ? 32 * (g & 1) : a.shift[i]; }
    }
    /** For some rows, one behind the other: `keys` has what is compared, `rest` the other words that there are now, and `to` gets the new ones. */
    void write(long[] keys, long[] rest, int rows, long[] to) {
      for (int k = 0, r = 0, s = 0, q = 0; k < rows; k++, r += had, s += now, q += key) {
        for (int j = 0; j < plain; j++) to[s + j] = rest[r + j];
        for (int f = 0; f < n; f += 2) to[s + plain + f / 2] = form(keys, q, rest, r, f) | form(keys, q, rest, r, f + 1) << 32;
      }
    }
    private long form(long[] keys, int q, long[] rest, int r, int f) { return from[f] < 0 ? 0 : (in[f] ? rest[r + from[f]] : keys[q + from[f]]) >>> at[f] & 0xffffffffL; }
  }

  /** Whether all words have a place. */
  boolean fits(long[] w, int from) { for (int i = 0; i < bits.length; i++) if (any[i] ? !own[i] && !first(w[from + i]) : bits[i] < 64 && w[from + i] - low[i] >>> bits[i] != 0) return false; return true; }
  /** The same state, but each value the way it was written first, if the layout has no place for another way. Rows are compared by the values alone, so this is enough to look one up. */
  void plain(long[] w, int from) { for (int i = 0; i < bits.length; i++) if (any[i] && !own[i]) w[from + i] = w[from + i] << 32 | w[from + i] & 0xffffffffL; }
  /** Writes a row; false if a word has no place, or if TLC might fail to compare something. */
  boolean pack(long[] w, int from, long[] row, int to) {
    for (int i = 0; i < total; i++) row[to + i] = 0;
    for (int i = 0; i < bits.length; i++) {
      long x = w[from + i]; if (any[i]) { if (own[i]) row[to + body + form[i] / 2] |= x >>> 32 << 32 * (form[i] & 1); else if (!first(x)) return false; x &= 0xffffffffL; }
      x -= low[i]; if (bits[i] < 64 && x >>> bits[i] != 0) return false; row[to + word[i]] |= x << shift[i];
    }
    if (keyed) row[to] = w[from + bits.length];
    return !fills() || images().key(row, to);
  }
  /** Whether two rows have the same state, but for the forms. */
  boolean same(long[] r, int a, long[] s, int b) { for (int j = keyed ? 1 : 0; j < body; j++) if ((j < key || j >= key + moving) && r[a + j] != s[b + j]) return false; return true; }
  /** The rows of this layout with their smallest words, see {@link Images}. */
  private Images.Rows images; Images.Rows images() { if (images == null && front instanceof Images) images = ((Images) front).rows(this); return images; } /** Gives back what was made for that. */ void drop() { if (images != null) images.free(); }
  /** Whether somebody has to look at each row before it is compared, see {@link Keys#fill}: to make the smallest words, or only to see whether TLC can compare what the permutations make of the variables outside of the view. */
  boolean fills() { return front instanceof Images && ((Images) front).steps() > 0; }
  void unpack(long[] row, int from, long[] w, int to) { for (int i = 0; i < bits.length; i++) { long x = row[from + word[i]] >>> shift[i]; if (bits[i] < 64) x &= (1L << bits[i]) - 1; x += low[i]; if (any[i]) x |= !own[i] ? x << 32 : row[from + body + form[i] / 2] >>> 32 * (form[i] & 1) << 32; w[to + i] = x; } if (keyed) w[to + bits.length] = row[from]; }
  /**
   * The words of a state as far as those say them that are compared, from a row that has no others, see `Store.slim`. Those of variables outside of the view stay as they are in `w`. Up to symmetry this can be another state, which counts as the same one. A value has the first form of its class.
   */
  void known(long[] row, int from, long[] w, int to) { for (int j = 0, n = front == null ? bits.length : front.upto; j < n; j++) { int i = front == null ? j : front.order[j]; long x = row[from + word[i] - (front == null || j < front.still ? 0 : moving)] >>> shift[i]; if (bits[i] < 64) x &= (1L << bits[i]) - 1; x += low[i]; if (any[i]) x |= x << 32; w[to + i] = x; } }
  boolean any(int i) { return any[i]; }
  /**
   * The values in so many rows as TLC has them after they were on its disk, see `Terms.unwritten`: they stay equal. `rest` has the words of these rows that are not compared, one row behind the other, and all forms stand among them. Mostly the next row has the same one, so it takes much
   * less time to give many rows at once. Answers whether something has changed.
   */
  boolean forms(long[] rest, int rows, Terms t) {
    boolean r = false; int each = total - width;
    for (int i = 0; i < form.length; i++) if (form[i] >= 0) {
      int q = body - width + form[i] / 2, s = 32 * (form[i] & 1), f = 0, g = 0; long keep = ~(0xffffffffL << s);
      for (int k = 0; k < rows; k++, q += each) { long x = rest[q]; int y = (int) (x >>> s); if (y != f) { f = y; g = t.unwritten(f); } if (f != g) { rest[q] = x & keep | (g & 0xffffffffL) << s; r = true; } }
    }
    return r;
  }
  /** Whether a row is one word whose highest bit is always 0. */
  boolean small() { if (total != 1 || keyed || front != null) return false; int n = 0; for (int b : bits) n += b; return n < 64; }

  /** The hash of a row. The code has the same steps, see {@link Whole}. */
  static final long MIX = 0x9e3779b97f4a7c15L;
  /** The same for a row of one word. */
  static long hash(long x) { return (x ^ x >>> 32) * MIX; }
  long hash(long[] row, int at) { long h = row[at]; for (int i = 1; i < width; i++) { h *= MIX; h ^= h >>> 32 ^ row[at + i]; } h ^= h >>> 32; return h * MIX; }
}
