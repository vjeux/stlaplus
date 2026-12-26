package stla.spec;

import java.util.*;
import tlc2.value.impl.*;

/**
 * Up to symmetry, two states are the same if a permutation makes one of the other. TLC takes the smallest one of all that the permutations make of a state. Any other way to choose one of these does as well, because the
 * permutations are a group: two states either have all these images in common, or none. So here the smallest one is that whose words in the row are the smallest numbers, and the row says which words these are.
 *
 * What no permutation can change stands in front, and is compared as it is. The other words of a state fall into parts: one part has all words that a permutation can move to each other. One step after the other makes a few
 * parts as small as they can be, by those permutations that have made the steps before it as small as they can be. The words of a step are few, and come again and again, so a table knows the answer for nearly all of them:
 * the smallest words, and the permutations that make them. The more permutations there are, the smaller are the steps.
 *
 * TLC compares the values themselves, and fails where that is not possible. Values that have the same form in the row can always be compared. For those that are only numbers of values there is a {@link Mould}.
 *
 * Ported from blood-tla (https://github.com/BeLazy167/blood-tla), Copyright (c) 2026 BeLazy167, MIT license, see spec/LICENSE-blood-tla: that the lowest words do as well as TLC's own choice, where a permutation puts each word (`walk`), that what never changes is there only once, and that later words only count for the permutations that are left, from src/keys.blood and docs/engine.md, section 15. The table with the answers for a few words at a time is not from there.
 */
final class Images extends Front {
  private static final int SAME = 0, MODEL = 1, ANY = 2, SET = 3, REST = 4, FROM = 5, UPTO = 6, NAME = 7;
  private final Keys keys; private final Terms terms; private final Shape[] shapes; private final int words;
  /** For each word what a permutation does with what is in it, and whether that can change it; for a SET the list, for a model value in a sequence the word with its length and the place in it, or -1. */
  private final int[] what, guard, place; private final Value[][] list; private final boolean[] moves;
  // `room`: for each word the first one of those that a permutation can put into its place.
  /** Before which of the words in `order` a step begins. */
  private final boolean[] begins;

  Images(Keys k, Shape[] s) {
    super(words(s)); keys = k; terms = k.terms; shapes = s; int n = words = order.length;
    moulds = new Mould[n]; what = new int[n]; guard = new int[n]; place = new int[n]; list = new Value[n][]; Arrays.fill(guard, -1); int at = 0; for (Shape x : s) { kinds(x, at, -1, 0); at += x.words(); }
    int[] own = new int[n], part = new int[n]; moves = new boolean[n]; for (int i = 0; i < n; i++) own[i] = part[i] = i;
    for (int p : k.few) { int[] d = to(p); for (int i = 0; i < n; i++) if (d[i] != i) { moves[i] = true; join(own, i, d[i]); join(part, i, d[i]); } }
    for (int i = 0; i < n; i++) {
      if (what[i] == MODEL || what[i] == ANY) moves[i] = true;
      if (what[i] == SET && !moves[i]) for (int p : k.few) { int[] m = members(list[i], list[i], p); for (int j = 0; j < m.length; j++) moves[i] |= m[j] != j; }
      // The words of a set go together, and so do a model value and the length of the sequence that it is in.
      if (what[i] == REST) { join(part, i, i - 1); moves[i] |= moves[i - 1]; } if (what[i] == MODEL && guard[i] >= 0) join(part, i, guard[i]);
    }
    for (int i = 0; i < n; i++) { room[i] = find(own, i); if (what[i] == MODEL) least[i] = models(); }
    boolean[] any = new boolean[n]; int[] size = new int[n]; for (int i = 0; i < n; i++) { int r = find(part, i); any[r] |= moves[i]; size[r] += bits(i); }
    List<Integer> l = new ArrayList<>(); for (int i = 0; i < n; i++) if (find(part, i) == i && any[i]) l.add(i); l.sort((x, y) -> size[x] != size[y] ? Integer.compare(size[x], size[y]) : Integer.compare(x, y));
    begins = new boolean[n]; int m = 0, full = 0, most = k.count() <= 8 ? 64 : k.count() <= 32 ? 32 : 16; for (int i = 0; i < n; i++) if (!any[find(part, i)]) order[m++] = i; still = m;
    for (int r : l) { if (m == still || full + size[r] > most) { begins[m] = true; full = 0; } full += size[r]; for (int i = 0; i < n; i++) if (find(part, i) == r) { moves[i] = true; order[m++] = i; } }
  }
  /** About how many bits a word needs. */
  private int bits(int i) { return what[i] == ANY ? 32 : what[i] == SET || what[i] == REST ? V.bits(list[i].length, i - head(i)) : what[i] == MODEL ? models() : 4; }
  /** How many bits any model value needs. */
  private static int models() { return 32 - Integer.numberOfLeadingZeros(Math.max(1, ModelValue.mvs.length - 1)); }
  private int head(int i) { while (what[i] == REST) i--; return i; }
  private static int find(int[] l, int i) { while (l[i] != i) i = l[i] = l[l[i]]; return i; }
  private static void join(int[] l, int i, int j) { i = find(l, i); j = find(l, j); if (i < j) l[j] = i; else l[i] = j; }
  private void kinds(Shape s, int at, int g, int k) {
    switch (s.kind) {
      case Shape.MOD: what[at] = MODEL; guard[at] = g; place[at] = k; return;
      case Shape.ANY: what[at] = ANY; return;
      case Shape.STR: what[at] = NAME; return;
      case Shape.RANGE: what[at] = FROM; what[at + 1] = UPTO; return;
      case Shape.SET: for (int i = 0; i < s.words(); i++) { what[at + i] = i == 0 ? SET : REST; list[at + i] = s.list; } return;
      case Shape.FCN: for (Shape p : s.parts) { kinds(p, at, g, k); at += p.words(); } return;
      case Shape.SEQ: { int len = at++; for (int i = 0; i < s.parts.length; i++) if (s.parts[i] != null) { kinds(s.parts[i], at, len, i); at += s.parts[i].words(); } return; }
      default:
    }
  }

  // ---------------------------------------------------------------- what a permutation does

  private int[][] moved; private long left = Engine.heap() / 64;
  /** Where a permutation puts each word. */
  private int[] to(int p) {
    if (moved == null) moved = new int[keys.count()][]; int[] d = moved[p + 1]; if (d != null) return d;
    d = new int[words]; int at = 0; for (Shape s : shapes) { walk(s, at, s, at, p, d); at += s.words(); }
    if (left > 0) { moved[p + 1] = d; left -= 16 + 4L * words; } return d;
  }
  private void walk(Shape s, int a, Shape t, int b, int p, int[] d) {
    if (s.words() != t.words()) throw new IllegalStateException("forms that a permutation changes");
    if (s.kind == Shape.SEQ) { d[a++] = b++; for (int i = 0; i < s.parts.length; i++) if (s.parts[i] != null) { walk(s.parts[i], a, t.parts[i], b, p, d); a += s.parts[i].words(); b += t.parts[i].words(); } return; }
    if (s.kind != Shape.FCN) { for (int i = 0; i < s.words(); i++) d[a + i] = b + i; return; }
    int[] m = s.form == V.FUNCTION ? members(s.list, t.list, p) : null, from = new int[t.parts.length]; for (int i = 0, k = b; i < from.length; i++) { from[i] = k; k += t.parts[i].words(); }
    for (int i = 0; i < s.parts.length; i++) { int j = m == null ? i : m[i]; walk(s.parts[i], a, t.parts[j], from[j], p, d); a += s.parts[i].words(); }
  }
  private final Map<List<Integer>, int[]> lists = new HashMap<>();
  /** For each value of a list the place that has what a permutation makes of it, in the list that stands where the permutation puts the first one. */
  private int[] members(Value[] l, Value[] r, int p) {
    Lists.One x = terms.lists.of(l), y = terms.lists.of(r); List<Integer> k = List.of(x.id, y.id, p); int[] m = lists.get(k); if (m != null) return m;
    m = new int[l.length]; for (int i = 0; i < l.length; i++) if ((m[i] = y.alike(keys.image((int) x.words[i], p))) < 0) throw new IllegalStateException("a list that a permutation changes");
    if (left > 0) { lists.put(k, m); left -= 120 + 4L * l.length; } return m;
  }
  /** The same for each word of a set and each permutation. */
  private int[][][] direct;
  private int[] members(int t, int o, int p) {
    if (direct == null) direct = new int[words][][]; int[][] a = direct[t]; if (a == null) { if (left < 8L * keys.count()) return members(list[t], list[o], p); left -= 8L * keys.count(); a = direct[t] = new int[keys.count()][]; }
    int[] m = a[p + 1]; return m != null ? m : (a[p + 1] = members(list[t], list[o], p));
  }

  // ---------------------------------------------------------------- TLC's smallest state

  private long[] first, next;
  /** Whether there are values that are only numbers: then `smallest` can make new ones. */
  boolean numbered() { for (int k : what) if (k == ANY) return true; return false; }
  /**
   * Of all that the permutations make of a state, the one that is the smallest for TLC: `w` has the words of the state from 1 on, and gets those of the other one. TLC compares one variable after the other. Their forms have
   * room for all of these, with lists in TLC's order, so the words say which one is smaller, but for values that are only numbers.
   */
  void smallest(long[] w) {
    if (first == null) { first = new long[words]; next = new long[words]; one = new Known[shapes.length]; long[] room = room(); int at = 0; for (int i = 0; i < one.length; i++) { boolean any = false; int n = shapes[i].words(); for (int t = at; t < at + n; t++) any |= moves[t]; if (any) one[i] = new Known(n, null, room); at += n; } }
    if (era != keys.era()) { era = keys.era(); for (Known k : one) if (k != null) k.forget(); } int group = 0, at = 0;
    for (int i = 0; i < one.length; i++) {
      int from = at, n = shapes[i].words(), end = at += n, m = 0; Known k = one[i]; if (k == null) continue; int next1 = k.find(w, 1 + from, group); if (next1 >= 0) { System.arraycopy(k.t, k.at + n + 1, w, 1 + from, n); group = next1; continue; }
      int[] g = keys.group(group), l = new int[g.length];
      for (int p : g) {
        image(w, from, end, p, next); int c = m == 0 ? -1 : compare(next, first, from, end); if (c > 0) continue; if (c < 0) { long[] x = first; first = next; next = x; m = 0; } l[m++] = p;
      }
      next1 = m == g.length ? group : keys.group(Arrays.copyOf(l, m)); k.add(w, 1 + from, group, next1, first, from); System.arraycopy(first, from, w, 1 + from, n); group = next1;
    }
  }
  private Known[] one; private int era;
  /** What a permutation makes of the words of a variable. */
  private void image(long[] w, int from, int end, int p, long[] to) {
    if (p < 0) { System.arraycopy(w, 1 + from, to, from, end - from); return; } int[] d = to(p); for (int t = from; t < end; t++) to[t] = 0;
    for (int t = from; t < end; t++) {
      long v = w[1 + t]; int o = d[t];
      switch (what[t]) {
        case MODEL: to[o] = guard[t] < 0 || place[t] < w[1 + guard[t]] ? keys.model((int) v, p) : v; break;
        case ANY: to[o] = v == 0 ? 0 : terms.word(keys.image((int) v, p)); break;
        case SET: case REST: { int i = head(t), f = (t - i) * V.EACH; o -= t - i; int[] a = members(t, o, p); for (long b = v; b != 0; b &= b - 1) { int j = a[f + Long.numberOfTrailingZeros(b)]; to[o + j / V.EACH] |= 1L << j % V.EACH; } break; }
        default: to[o] = v;
      }
    }
  }
  /** As TLC compares two values of a variable. */
  private int compare(long[] x, long[] y, int from, int end) {
    for (int t = from; t < end; t++) {
      long u = x[t], v = y[t]; if (u == v) continue;
      switch (what[t]) {
        case MODEL: return Integer.compare(terms.token((int) u), terms.token((int) v));
        case ANY: if ((int) u == (int) v) continue; return terms.compare((int) u, (int) v);
        // Behind the end of a sequence, both are 0.
        case NAME: return Integer.compare(terms.order(u), terms.order(v));
        // The one with fewer members, or else the one that has the first member that is not in both.
        case SET: case REST: { int n = 0; for (int j = head(t); j < end && (j <= t || what[j] == REST); j++) n += Long.bitCount(x[j]) - Long.bitCount(y[j]); if (n != 0) return n; long b = u ^ v; return (u & b & -b) != 0 ? -1 : 1; }
        case FROM: case UPTO: { int i = what[t] == FROM ? t : t - 1, c = Long.compare(Math.max(0, x[i + 1] - x[i] + 1), Math.max(0, y[i + 1] - y[i] + 1)); return c != 0 ? c : Long.compare(x[i], y[i]); }
        default: return Long.compare(u, v);
      }
    }
    return 0;
  }

  // ---------------------------------------------------------------- the smallest words

  /**
   * What came out for some words and a group: the smallest words, and the group of those that make them. An entry has the words, the numbers of the two groups, that of the second one and one more, and the smallest words. Each
   * has only one place, so a later one can drive out an earlier one. When that happens often, the table grows.
   */
  private static final class Known {
    private final int n, each; private final long[] mask, room; long[] t; int at; private int shift = 56, missed; private long hash;
    /** For `n` words, of which only the bits in `mask` count; null for all. `room`: how many words several tables may still have together. */
    Known(int n, long[] mask, long[] room) { this.n = n; this.room = room; each = 2 * n + 1; t = new long[each << 8]; if (mask == null) Arrays.fill(mask = new long[n], -1L); this.mask = mask; }
    /** The number of the second group, or -1. The smallest words stand in `t` from `at` + n + 1 on. */
    int find(long[] w, int a, int group) {
      long h = group; for (int i = 0; i < n; i++) { h = (h ^ w[a + i] & mask[i]) * Pack.MIX; h ^= h >>> 32; } hash = h *= Pack.MIX; int q = at = (int) (h >>> shift) * each; long g = t[q + n];
      if (g == 0 || (int) (g >>> 32) != group) return -1; for (int i = 0; i < n; i++) if (t[q + i] != (w[a + i] & mask[i])) return -1; return (int) g - 1;
    }
    /** Puts the answer there after `find` has not found it. */
    void add(long[] w, int a, int group, int next, long[] least, int b) {
      if (++missed > 2 << 64 - shift && shift > 40 && t.length <= room[0]) try { room[0] -= t.length; t = new long[t.length * 2]; shift--; at = (int) (hash >>> shift) * each; missed = 0; } catch (OutOfMemoryError e) { room[0] = 0; }
      for (int i = 0; i < n; i++) { t[at + i] = w[a + i] & mask[i]; t[at + n + 1 + i] = least[b + i]; } t[at + n] = (long) group << 32 | next + 1;
    }
    void forget() { Arrays.fill(t, 0); }
  }
  /** So many words the tables of a layout may have together, and those for the fingerprints: a 64th of the heap. */
  private static long[] room() { return new long[] {Engine.heap() / 512}; }
  /** One step: its words, and the words of the row that they stand in. */
  private static final class Step { int[] in; int from, n; Known known; }
  Rows rows(Pack p) { return new Rows(p); }
  /** For the rows of one layout. */
  final class Rows {
    private final Pack pack; private final Step[] steps; private int era = keys.era(); private long[] best, now; private final long[] value;
    private Rows(Pack p) {
      pack = p; List<Step> l = new ArrayList<>(); int most = 1; long[] room = room();
      for (int i = still; i < words; ) {
        Step s = new Step(); int j = i + 1; while (j < words && !begins[j]) j++; s.in = Arrays.copyOfRange(order, i, j); s.from = p.word[order[i]]; s.n = p.word[order[j - 1]] + 1 - s.from; most = Math.max(most, s.n); i = j;
        long[] mask = new long[s.n]; for (int t : s.in) mask[p.word[t] - s.from] |= (p.bits[t] == 64 ? -1L : (1L << p.bits[t]) - 1) << p.shift[t]; s.known = new Known(s.n, mask, room); l.add(s);
      }
      steps = l.toArray(new Step[0]); best = new long[most]; now = new long[most]; value = new long[words];
    }

    /** Writes the smallest words into the front of a row that has all others. False if TLC might fail to compare something. */
    boolean key(long[] row, int at) {
      if (era != keys.era()) { era = keys.era(); for (Step s : steps) s.known.forget(); } int group = 0, up = at - pack.moving; for (int i = at + pack.key, z = i + pack.moving; i < z; i++) row[i] = 0;
      for (Step s : steps) {
        int n = s.n, a = at + s.from, z = up + s.from; Known k = s.known; int next = k.find(row, a, group); if (next >= 0) { long[] t = k.t; for (int i = 0, q = k.at + n + 1; i < n; i++) row[z + i] |= t[q + i]; group = next; continue; }
        if (!check(s, row, at)) return false; next = least(s, row, at, group); k.add(row, a, group, next, best, 0); for (int i = 0; i < n; i++) row[z + i] |= best[i]; group = next;
      }
      return true;
    }
    private long read(long[] row, int at, int t) { long x = row[at + pack.word[t]] >>> pack.shift[t]; if (pack.bits[t] < 64) x &= (1L << pack.bits[t]) - 1; return x + pack.low[t]; }
    /** The smallest words that a group makes of a step, into `best`. Answers with the group of those that make them. */
    private int least(Step s, long[] row, int at, int group) {
      int[] g = keys.group(group), l = new int[g.length]; int m = 0, n = s.n; for (int t : s.in) value[t] = read(row, at, t);
      for (int p : g) {
        int[] d = to(p); for (int i = 0; i < n; i++) now[i] = 0;
        for (int t : s.in) {
          long v = value[t]; int o = d[t];
          switch (what[t]) {
            case MODEL: if (guard[t] < 0 || place[t] < value[guard[t]]) v = keys.model((int) v, p); break;
            case ANY: if (v != 0) v = keys.image((int) v, p); break;
            case SET: case REST: {
              int i = head(t), f = (t - i) * V.EACH; o -= t - i; int[] a = members(t, o, p);
              for (long b = v; b != 0; b &= b - 1) { int j = a[f + Long.numberOfTrailingZeros(b)], w = o + j / V.EACH; now[pack.word[w] - s.from] |= 1L << j % V.EACH + pack.shift[w]; } continue;
            }
            default:
          }
          v -= pack.low[o]; if (pack.bits[o] < 64 && v >>> pack.bits[o] != 0) throw new IllegalStateException("an image without a place"); now[pack.word[o] - s.from] |= v << pack.shift[o];
        }
        int c = m == 0 ? -1 : 0; for (int i = 0; c == 0 && i < n; i++) c = Long.compareUnsigned(now[i], best[i]);
        if (c > 0) continue; if (c < 0) { long[] x = best; best = now; now = x; m = 0; } l[m++] = p;
      }
      return m == g.length ? group : keys.group(Arrays.copyOf(l, m));
    }

    /** Whether TLC can compare all that the permutations make of the values in a step. */
    private boolean check(Step s, long[] row, int at) {
      if (fit.size() > MOST) { fit = new Mould.Known(); Arrays.fill(moulds, null); }
      boolean good = true; for (int t : s.in) if (what[t] == ANY) { int f = (int) read(row, at, t); good &= f == 0 || fits(room[t], f); } if (good) return true;
      // Those of other states do not matter: TLC compares only what comes from one state.
      Map<Integer, Mould> own = new HashMap<>(); Mould.Known w = new Mould.Known(); for (int t : s.in) if (what[t] == ANY) { int f = (int) read(row, at, t); if (f != 0 && !fits(own.computeIfAbsent(room[t], k -> new Mould(terms, w)), f)) return false; } return true;
    }
  }
  /** For each orbit of words: what the values of all states are made of. All words of an orbit are in one step, so this can begin again between two steps: when it needs too much room, it does. */
  private final Mould[] moulds; private Mould.Known fit = new Mould.Known();
  /** Bytes for that. */
  private static final long MOST = Math.max(1 << 14, Engine.heap() / 256);
  private boolean fits(int o, int f) {
    Mould m = moulds[o]; if (m == null) m = moulds[o] = new Mould(terms, fit); if (m.apart) return m.has(f); if (fits(m, f)) return true; m.apart = true; return false;
  }
  private boolean fits(Mould m, int f) { try { return m.takes(f, (x, p) -> keys.image(x, p - 1), keys.count()); } catch (Code.Ask e) { return false; } }
}
