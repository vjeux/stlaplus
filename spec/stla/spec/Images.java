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
 * With a VIEW of some variables, only their smallest words are compared. TLC looks for the smallest state first, and then takes the view of that one. If no permutation changes a variable outside of the view, that is the smallest one of all views,
 * and as good as any other way to choose. Else such a variable has a say in which permutations make the smallest state, and how often that is so depends on its value. Then this has to be done as TLC does it: one variable after the other, each word in its
 * place, and with TLC's order of values. The steps are pieces of variables then, and those outside of the view only say which permutations are left.
 *
 * TLC compares the values themselves, and fails where that is not possible. Values that have the same form in the row can always be compared. For those that are only numbers of values there is a {@link Mould}.
 *
 * Ported from blood-tla (https://github.com/BeLazy167/blood-tla), Copyright (c) 2026 BeLazy167, MIT license, see spec/LICENSE-blood-tla: that the lowest words do as well as TLC's own choice, where a permutation puts each word (`walk`), that what never changes is there only once, and that later words only count for the permutations that are left, from src/keys.blood and docs/engine.md, section 15. The table with the answers for a few words at a time is not from there.
 */
final class Images extends Front {
  private static final int SAME = 0, MODEL = 1, ANY = 2, SET = 3, REST = 4, FROM = 5, UPTO = 6, NAME = 7, ONE = 8;
  private final Keys keys; private final Terms terms; private final Shape[] shapes; private final int words;
  /** For each word what a permutation does with what is in it, and whether that can change it; for a SET and for ONE the list, for a model value or ONE in a sequence the word with its length and the place in it, or -1. */
  private final int[] what, guard, place; private final Value[][] list; private final boolean[] moves;
  // `room`: for each word the first one of those that a permutation can put into its place.
  /** For each step its words, in the order that they have in the row, and whether they are in the view. */
  private final List<int[]> steps; private final List<Boolean> shown;
  /** Whether a variable outside of the view changes: then the steps are in TLC's order, and so is what is the smallest. */
  final boolean exact;

  /** Null, or the one that all workers have, if this is the one of a worker. */ private final Images of;
  /**
   * What one of several workers has, see `Keys`: where a permutation puts each word is the same for all, and comes from `of`. That needs TLC's values, so whoever asks first waits for the monitor there. `n`: so many workers have the memory together.
   */
  private Images(Images of, Keys k, int n) {
    super(of); this.of = of; keys = k; terms = k.terms; shapes = of.shapes; words = of.words; what = of.what; guard = of.guard; place = of.place; list = of.list; moves = of.moves; steps = of.steps; shown = of.shown; exact = of.exact; moulds = new Mould[words]; exactly = of.exactly.clone(); left = Engine.heap() / 64 / n; much = MOST / n;
  }
  Images(Keys k, Shape[] s) {
    super(words(s)); of = null; steps = new ArrayList<>(); shown = new ArrayList<>(); keys = k; terms = k.terms; shapes = s; int n = words = order.length; boolean[] seen = new boolean[n];
    moulds = new Mould[n]; exactly = new boolean[n]; what = new int[n]; guard = new int[n]; place = new int[n]; list = new Value[n][]; Arrays.fill(guard, -1); int at = 0; for (int i = 0; i < s.length; i++) { kinds(s[i], at, -1, 0); Arrays.fill(seen, at, at + s[i].words(), k.sees(i)); at += s[i].words(); }
    int[] own = new int[n], part = new int[n]; moves = new boolean[n]; for (int i = 0; i < n; i++) own[i] = part[i] = i;
    for (int p : k.few) { int[] d = to(p); for (int i = 0; i < n; i++) if (d[i] != i) { moves[i] = true; join(own, i, d[i]); join(part, i, d[i]); } }
    for (int i = 0; i < n; i++) {
      if (what[i] == MODEL || what[i] == ANY) moves[i] = true;
      if ((what[i] == SET || what[i] == ONE) && !moves[i]) for (int p : k.few) { int[] m = members(list[i], list[i], p); for (int j = 0; j < m.length; j++) moves[i] |= m[j] != j; }
      // The words of a set go together, and so do a model value and the length of the sequence that it is in.
      if (what[i] == REST) { join(part, i, i - 1); moves[i] |= moves[i - 1]; } if ((what[i] == MODEL || what[i] == ONE) && guard[i] >= 0) join(part, i, guard[i]);
    }
    for (int i = 0; i < n; i++) { room[i] = find(own, i); if (what[i] == MODEL) least[i] = models(); if (what[i] == ONE) least[i] = places(i); }
    boolean[] any = new boolean[n]; int[] size = new int[n]; for (int i = 0; i < n; i++) { int r = find(part, i); any[r] |= moves[i]; size[r] += bits(i); }
    boolean out = false; for (int i = 0; i < n; i++) if (any[find(part, i)]) { moves[i] = true; out |= !seen[i]; } exact = out;
    int m = 0, full = 0, most = k.count() <= 8 ? 64 : k.count() <= 32 ? 32 : 16; List<Integer> now = new ArrayList<>(); for (int i = 0; i < n; i++) if (!moves[i] && seen[i]) order[m++] = i; still = m;
    if (!exact) {
      List<Integer> l = new ArrayList<>(); for (int i = 0; i < n; i++) if (find(part, i) == i && any[i]) l.add(i); l.sort((x, y) -> size[x] != size[y] ? Integer.compare(size[x], size[y]) : Integer.compare(x, y));
      for (int r : l) { if (full + size[r] > most) { step(now, true); full = 0; } full += size[r]; for (int i = 0; i < n; i++) if (find(part, i) == r) now.add(i); } step(now, true);
    } else {
      // A piece of a variable ends where no permutation puts a word from in front of that place behind it, or the other way round.
      int[] end = new int[n]; for (int i = 0; i < n; i++) end[find(part, i)] = i; at = 0;
      for (Shape x : s) {
        int z = at + x.words(), far = -1, bits = 0; List<Integer> piece = new ArrayList<>(); full = 0; boolean in = z > at && seen[at];
        for (int i = at; i <= z; i++) {
          if (i < z && !moves[i]) continue; if (i > far && !piece.isEmpty()) { if (full + bits > most) { step(now, in); full = 0; } full += bits; now.addAll(piece); piece.clear(); bits = 0; }
          if (i < z) { piece.add(i); bits += bits(i); far = Math.max(far, end[find(part, i)]); }
        }
        step(now, in); at = z;
      }
    }
    for (int j = 0; j < steps.size(); j++) if (shown.get(j)) for (int i : steps.get(j)) order[m++] = i; upto = m; for (int j = 0; j < steps.size(); j++) if (!shown.get(j)) for (int i : steps.get(j)) order[m++] = i; for (int i = 0; i < n; i++) if (!moves[i] && !seen[i]) order[m++] = i;
  }
  int steps() { return steps.size(); }
  private void step(List<Integer> l, boolean in) { if (l.isEmpty()) return; int[] w = new int[l.size()]; for (int i = 0; i < w.length; i++) w[i] = l.get(i); steps.add(w); shown.add(in); l.clear(); }
  /** About how many bits a word needs. */
  private int bits(int i) { return what[i] == ANY ? 32 : what[i] == SET || what[i] == REST ? V.bits(list[i].length, i - head(i)) : what[i] == MODEL ? models() : what[i] == ONE ? places(i) : 4; }
  /** How many bits any place in its list needs. */
  private int places(int i) { return 32 - Integer.numberOfLeadingZeros(Math.max(1, list[i].length - 1)); }
  /** How many bits any model value needs. */
  private static int models() { return 32 - Integer.numberOfLeadingZeros(Math.max(1, ModelValue.mvs.length - 1)); }
  private int head(int i) { while (what[i] == REST) i--; return i; }
  private static int find(int[] l, int i) { while (l[i] != i) i = l[i] = l[l[i]]; return i; }
  private static void join(int[] l, int i, int j) { i = find(l, i); j = find(l, j); if (i < j) l[j] = i; else l[i] = j; }
  private void kinds(Shape s, int at, int g, int k) {
    switch (s.kind) {
      case Shape.MOD: what[at] = MODEL; guard[at] = g; place[at] = k; return;
      case Shape.ANY: what[at] = ANY; return;
      case Shape.ONE: what[at] = ONE; list[at] = s.list; guard[at] = g; place[at] = k; return;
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
    if (of != null) d = terms.under(() -> of.to(p)); else { d = new int[words]; int at = 0; for (Shape s : shapes) { walk(s, at, s, at, p, d); at += s.words(); } }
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
  private int[] meets(int t, int o, int p) { return of != null ? terms.under(() -> of.members(t, o, p)) : members(list[t], list[o], p); }
  private int[] members(int t, int o, int p) {
    if (direct == null) direct = new int[words][][]; int[][] a = direct[t]; if (a == null) { if (left < 8L * keys.count()) return meets(t, o, p); left -= 8L * keys.count(); a = direct[t] = new int[keys.count()][]; }
    int[] m = a[p + 1]; return m != null ? m : (a[p + 1] = meets(t, o, p));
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
    if (first == null) {
      first = new long[words]; next = new long[words]; long[][] all = new long[shapes.length][]; int at = 0;
      for (int i = 0; i < all.length; i++) { boolean any = false; int n = shapes[i].words(); for (int t = at; t < at + n; t++) any |= moves[t]; all[i] = new long[any ? n : 0]; Arrays.fill(all[i], -1L); at += n; }
      one = new Known(all, 1);
    }
    if (era != keys.era()) { era = keys.era(); one.forget(); } int group = 0, at = 0;
    for (int i = 0; i < shapes.length; i++) {
      int from = at, n = shapes[i].words(), end = at += n, m = 0; if (one.mask[i].length == 0) continue; int then = one.find(i, w, 1 + from, group); if (then >= 0) { System.arraycopy(one.t, one.at + n + 1, w, 1 + from, n); group = then; continue; }
      int[] g = keys.group(group), l = new int[g.length];
      for (int p : g) {
        image(w, from, end, p, next); int c = m == 0 ? -1 : compare(next, first, from, end); if (c > 0) continue; if (c < 0) { long[] x = first; first = next; next = x; m = 0; } l[m++] = p;
      }
      then = m == g.length ? group : keys.group(Arrays.copyOf(l, m)); one.add(i, w, 1 + from, group, then, first, from); System.arraycopy(first, from, w, 1 + from, n); group = then;
    }
  }
  private Known one; private int era;
  /** What a permutation makes of the words of a variable. */
  private void image(long[] w, int from, int end, int p, long[] to) {
    if (p < 0) { System.arraycopy(w, 1 + from, to, from, end - from); return; } int[] d = to(p); for (int t = from; t < end; t++) to[t] = 0;
    for (int t = from; t < end; t++) {
      long v = w[1 + t]; int o = d[t];
      switch (what[t]) {
        case MODEL: to[o] = guard[t] < 0 || place[t] < w[1 + guard[t]] ? keys.model((int) v, p) : v; break;
        // Behind the end of a sequence stands 0, too, but nobody moves that.
        case ONE: to[o] = guard[t] < 0 || place[t] < w[1 + guard[t]] ? members(t, o, p)[(int) v] : v; break;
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
   * What came out for some words and a group: the smallest words, and the group of those that make them. There is a table for each step. An entry has the words, the numbers of the two groups, that of the second one and one more, and
   * the smallest words. It stands at its place or right behind that. If both are taken, it drives out the first one. Where many answers are missing, the table grows. All tables stand in one array, one behind the other: there the code
   * of {@link Lowest} finds them.
   */
  private static final class Known {
    /** For each table the bits of its words that count, where it begins, how many places it has, less one, and how often an answer was not there since then. Behind the last place there is room for one more entry. */
    final long[][] mask; final int[] from, last, missed; long[] t; /** Where the last one that was looked for stands, or should stand. */ int at;
    /** So many words may still come: all tables together get a 64th of the heap. */
    private long room;
    /** `workers`: so many have that together. */
    Known(long[][] mask, int workers) {
      this.mask = mask; room = Math.min(1 << 28, Engine.heap() / 512) / workers; int k = mask.length, n = 0; from = new int[k]; last = new int[k]; missed = new int[k]; for (int i = 0; i < k; i++) { from[i] = n; if (mask[i].length == 0) continue; last[i] = 255; n += 257 * each(i); } t = new long[n];
    }
    private int each(int i) { return 2 * mask[i].length + 1; }
    /** The number of the second group, or -1. The smallest words stand in `t` from `at` + n + 1 on, if there are n words. */
    int find(int i, long[] w, int a, int group) {
      long[] m = mask[i]; int n = m.length; long h = group; for (int j = 0; j < n; j++) { h = (h ^ w[a + j] & m[j]) * Pack.MIX; h ^= h >>> 32; } int q = at = from[i] + ((int) (h * Pack.MIX >>> 40) & last[i]) * (2 * n + 1);
      next: for (int k = 0; k < 2; k++, q += 2 * n + 1) {
        long g = t[q + n]; if (g == 0) { at = q; return -1; } if ((int) (g >>> 32) != group) continue; for (int j = 0; j < n; j++) if (t[q + j] != (w[a + j] & m[j])) continue next; at = q; return (int) g - 1;
      }
      return -1;
    }
    /** Puts the answer there after `find` has not found it. */
    void add(int i, long[] w, int a, int group, int next, long[] least, int b) {
      if (++missed[i] > last[i] / 2 && (last[i] + 1) * (long) each(i) <= room && last[i] < (1 << 24) - 1) { grow(i); find(i, w, a, group); }
      long[] m = mask[i]; int n = m.length; for (int j = 0; j < n; j++) { t[at + j] = w[a + j] & m[j]; t[at + n + 1 + j] = least[b + j]; } t[at + n] = (long) group << 32 | next + 1;
    }
    private void grow(int i) {
      int each = each(i), n = mask[i].length, size = (last[i] + 1) * each, a = from[i], z = a + size + each; long[] o = t; missed[i] = 0;
      try { t = new long[o.length + size]; } catch (OutOfMemoryError e) { room = 0; return; } room -= size;
      System.arraycopy(o, 0, t, 0, a); System.arraycopy(o, z, t, z + size, o.length - z); for (int k = i + 1; k < from.length; k++) from[k] += size; last[i] = 2 * last[i] + 1;
      for (int e = a; e < z; e += each) if (o[e + n] != 0) { find(i, o, e, (int) (o[e + n] >>> 32)); System.arraycopy(o, e, t, at, each); }
    }
    void forget() { java.util.Arrays.fill(t, 0); }
  }
  /** One step: its words, and the words of the row that they stand in. */
  private static final class Step { int[] in; int from, n; boolean shown; /** Whether there is a value in it that is only a number. */ boolean any; }
  Rows rows(Pack p) { return new Rows(p); }
  /** For the rows of one layout. */
  final class Rows {
    private final Pack pack; private final Step[] steps; private final Known table; private int era = keys.era(); private long[] best, now; private final long[] value; private final long[][] state;
    private Rows(Pack p) {
      pack = p; List<Step> l = new ArrayList<>(); List<long[]> masks = new ArrayList<>(); int most = 1;
      for (int i = 0; i < Images.this.steps.size(); i++) {
        Step s = new Step(); s.in = Images.this.steps.get(i); s.shown = Images.this.shown.get(i); for (int t : s.in) s.any |= what[t] == ANY; s.from = p.word[s.in[0]]; s.n = p.word[s.in[s.in.length - 1]] + 1 - s.from; most = Math.max(most, s.n);
        long[] mask = new long[s.n]; for (int t : s.in) mask[p.word[t] - s.from] |= (p.bits[t] == 64 ? -1L : (1L << p.bits[t]) - 1) << p.shift[t]; masks.add(mask); l.add(s);
      }
      steps = l.toArray(new Step[0]); table = new Known(masks.toArray(new long[0][]), 1); from = null; best = new long[most]; now = new long[most]; value = new long[words]; state = exact ? new long[3][words + 1] : null;
    }
    /** Those that all have, if these are the ones of a worker; else null. */ private final Rows from;
    private Rows(Rows r, int n) { from = r; pack = r.pack; steps = r.steps; table = new Known(r.table.mask, n); best = new long[r.best.length]; now = new long[best.length]; value = new long[words]; state = exact ? new long[3][words + 1] : null; }
    /** What one of several workers has: `t` is what it sees of the values, and `n` how many there can be. */
    Rows view(Terms t, int n) { return new Images(Images.this, new Keys(keys, t, n), n).new Rows(this, n); }
    boolean of(Rows r) { return from == r; } long hash(long[] row) { return pack.hash(row, 0); }
    /** Before a phase begins: the code is that of all. */
    void look() { code = from.code; if (code != 0) args = from.args.clone(); }
    /** Groups can have other numbers from now on, see `Keys.era`. */
    private void begin() { if (era != keys.era()) { era = keys.era(); table.forget(); } }

    /** The code for all answers that are known, see {@link Lowest}. */
    private long code; private int codeSize; private long[] args;
    void make() {
      if (code != 0) return; int[] from = new int[steps.length]; boolean[] in = new boolean[from.length]; for (int i = 0; i < from.length; i++) { from[i] = steps[i].from; in[i] = steps[i].shown; } args = new long[Lowest.words(table.mask)]; int at = Lowest.TABLES + 2 * from.length; for (long[] m : table.mask) for (long x : m) args[at++] = x;
      byte[] b = new Lowest(pack, from, table.mask, in).code(); codeSize = b.length; code = Machine.code(b); if (Run.COUNTS && code != 0) Run.count("piece keys " + Long.toHexString(code) + " " + codeSize);
    }
    void free() { if (code != 0) Machine.free(code, codeSize); code = 0; }
    /** Does the next states from `at` on in a list, up to the first one where an answer is not known: that is the result, or the end of the list. Without the code, it only finds the next one. */
    int known(long[] out, int at, int end) {
      if (code == 0) { while (at < end && out[at] < 0) at += 2; return at; }
      begin(); long[] w = args; w[Lowest.AT] = at; w[Lowest.END] = end; for (int i = 0; i < steps.length; i++) { w[Lowest.TABLES + 2 * i] = table.from[i] * 8L; w[Lowest.TABLES + 2 * i + 1] = table.last[i]; }
      Machine.run(code, w, out, table.t); return (int) w[Lowest.AT];
    }

    /** The next state that `fill` has got to. */ int at;
    /**
     * Writes the words that are compared, and the hash, into the next states from `at` to `end` in the list that the code has made. Answers with `end`, or with the place of the first one that is not done, because TLC might fail to compare something there.
     */
    int fill(long[] out, int at, int end) {
      int n = pack.total; try { while ((this.at = at = known(out, at, end)) < end) { if (!key(out, at + 1)) return at; out[at + 1 + n] = pack.hash(out, at + 1); at += n + 2; } return end; } catch (Code.Ask e) { return at; }
    }

    /** Writes the smallest words into the front of a row that has all others. False if TLC might fail to compare something. */
    boolean key(long[] row, int at) {
      begin(); int group = 0, up = at - pack.moving; for (int i = at + pack.key, z = i + pack.moving; i < z; i++) row[i] = 0;
      for (int i = 0; i < steps.length; i++) {
        Step s = steps[i]; int n = s.n, a = at + s.from, z = up + s.from, next = table.find(i, row, a, group); if (next >= 0) { long[] t = table.t; if (s.shown) for (int j = 0, q = table.at + n + 1; j < n; j++) row[z + j] |= t[q + j]; group = next; continue; }
        if (!check(s, row, at)) return false; next = exact ? lowest(s, row, at, group) : least(s, row, at, group); table.add(i, row, a, group, next, best, 0); if (s.shown) for (int j = 0; j < n; j++) row[z + j] |= best[j]; group = next;
      }
      return true;
    }
    private long read(long[] row, int at, int t) { long x = row[at + pack.word[t]] >>> pack.shift[t]; if (pack.bits[t] < 64) x &= (1L << pack.bits[t]) - 1; return x + pack.low[t]; }
    /** The smallest words that a group makes of a step, into `best`. Answers with the group of those that make them. */
    private int least(Step s, long[] row, int at, int group) {
      int[] g = keys.group(group); int m = 0, n = s.n, all = g.length; for (int t : s.in) value[t] = read(row, at, t); if (s.any && all > 1) g = marked(s, g); int[] l = new int[g.length];
      for (int p : g) {
        int[] d = to(p); for (int i = 0; i < n; i++) now[i] = 0;
        for (int t : s.in) {
          long v = value[t]; int o = d[t];
          switch (what[t]) {
            case MODEL: if (guard[t] < 0 || place[t] < value[guard[t]]) v = keys.model((int) v, p); break;
            case ONE: if (guard[t] < 0 || place[t] < value[guard[t]]) v = members(t, o, p)[(int) v]; break;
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
      return m == all ? group : keys.group(Arrays.copyOf(l, m));
    }
    /**
     * Those of these permutations that make the smallest mark of the values that are only numbers, see `Keys.mark`. An image has no number before it is made, and to make one takes long. Which one of all images is taken makes no difference, as long as that depends on nothing but these images. So the smallest one is that with the
     * smallest mark, and of several with the same mark the one with the smallest words.
     */
    private int[] marked(Step s, int[] g) {
      int[] l = new int[g.length]; int m = 0; long low = 0;
      for (int p : g) { int[] d = to(p); long h = 0; for (int t : s.in) if (what[t] == ANY) h += Keys.mix(d[t], value[t] == 0 ? 0 : keys.mark((int) value[t], p)); if (m > 0 && h > low) continue; if (h < low) m = 0; low = h; l[m++] = p; }
      return m == g.length ? g : Arrays.copyOf(l, m);
    }

    /** The same in TLC's order, for a piece of a variable: see `smallest`. */
    private int lowest(Step s, long[] row, int at, int group) {
      int[] g = keys.group(group), l = new int[g.length]; int m = 0, from = s.in[0], end = s.in[s.in.length - 1] + 1; long[] w = state[0]; Arrays.fill(w, 1 + from, 1 + end, 0); for (int t : s.in) w[1 + t] = read(row, at, t);
      for (int p : g) {
        image(w, from, end, p, state[1]); int c = m == 0 ? -1 : compare(state[1], state[2], from, end); if (c > 0) continue; if (c < 0) { long[] x = state[2]; state[2] = state[1]; state[1] = x; m = 0; } l[m++] = p;
      }
      Arrays.fill(best, 0, s.n, 0); for (int t : s.in) { long v = state[2][t]; if (what[t] == ANY) v &= 0xffffffffL; v -= pack.low[t]; if (pack.bits[t] < 64 && v >>> pack.bits[t] != 0) throw new IllegalStateException("an image without a place"); best[pack.word[t] - s.from] |= v << pack.shift[t]; }
      return m == g.length ? group : keys.group(Arrays.copyOf(l, m));
    }

    /** Whether TLC can compare all that the permutations make of the values in a step. */
    private boolean check(Step s, long[] row, int at) {
      if (fit.size() > much) { fit = new Mould.Known(); Arrays.fill(moulds, null); }
      boolean good; do { again = false; good = true; for (int t : s.in) if (what[t] == ANY) { int f = (int) read(row, at, t); good &= f == 0 || fits(room[t], f); } } while (again); if (good) return true;
      // Those of other states do not matter: TLC compares only what comes from one state.
      return alone(s, row, at, false) || alone(s, row, at, true);
    }
    private boolean alone(Step s, long[] row, int at, boolean exact) {
      Map<Integer, Mould> own = new HashMap<>(); Mould.Known w = new Mould.Known(); for (int t : s.in) if (what[t] == ANY) { int f = (int) read(row, at, t); if (f != 0 && !fits(own.computeIfAbsent(room[t], k -> new Mould(terms, w, exact)), f)) return false; } return true;
    }
  }
  /** For each orbit whether its mould has to be exact, see there. That is so from the first value on that doesn't fit in without it; then the values of the step are looked at once more, because those in front of that one were in another mould. */ private final boolean[] exactly; private boolean again;
  /** For each orbit of words: what the values of all states are made of. All words of an orbit are in one step, so this can begin again between two steps: when it needs too much room, it does. */
  private final Mould[] moulds; private Mould.Known fit = new Mould.Known();
  /** Bytes for that. */
  private static final long MOST = Math.max(1 << 14, Engine.heap() / 256); private long much = MOST;
  private boolean fits(int o, int f) {
    Mould m = moulds[o]; if (m == null) m = moulds[o] = new Mould(terms, fit, exactly[o]); if (m.apart) return m.has(f); if (fits(m, f)) return true; if (!exactly[o]) { exactly[o] = again = true; moulds[o] = null; return false; } m.apart = true; return false;
  }
  private boolean fits(Mould m, int f) { try { return m.takes(f, (x, p) -> keys.image(x, p - 1), keys.count()); } catch (Code.Ask e) { return false; } }
}
