package stla.spec;

import java.util.*;
import tlc2.value.impl.*;

/**
 * Lists of values in TLC's order, each value once: the places of sets as bits, and domains of functions. While code is made the same lists meet again and again, and to compare them value by value would take
 * a large part of that time. So each list is here once, with the words of its values ({@link Terms}), and what comes out of two of them is kept.
 */
final class Lists {
  private final Terms terms; Lists(Terms t) { terms = t; }
  static final class One {
    final Value[] list; final int id; final long[] words; private final long hash; /** For more than a few: places, each plus 1, by the number that equal values have in common. */ private final int[] at; private final Map<One, Value[]> met = new IdentityHashMap<>(), joined = new IdentityHashMap<>(); private final Map<One, int[]> places = new IdentityHashMap<>(); private final Map<One, Boolean> near = new IdentityHashMap<>(); private final Map<Long, Given> given = new HashMap<>(); /** The functions in it, taken apart, each with its domain; null where there is none. */ private V.Fcn[] opened; private One[] domains; private byte good; /** Values that are not here, but can be compared with all that are. */ private final Set<Long> others = new HashSet<>();
    private One(Value[] l, int n, long[] w, long h) {
      list = l; id = n; words = w; hash = h; at = w.length > 8 ? new int[Integer.highestOneBit(w.length) * 4] : null; if (at == null) return; int m = at.length - 1;
      for (int i = w.length - 1; i >= 0; i--) { int q = first((int) w[i]); while (at[q] != 0 && (int) w[at[q] - 1] != (int) w[i]) q = q + 1 & m; if (at[q] == 0) at[q] = i + 1; }
    }
    private int first(int c) { return (int) (c * Pack.MIX >>> 33) & at.length - 1; }
    private boolean is(long[] w, int n, long h) { if (h != hash || n != words.length) return false; for (int i = 0; i < n; i++) if (w[i] != words[i]) return false; return true; }
    /** The place of the value with this word, -1 if there is none, -2 if it is written in another way there: 0..0 is not at the place of {0}. */
    int place(long w) { int k = alike(w); return k < 0 || words[k] == w ? k : -2; }
    /** The place of a value that is equal to this one, or -1. */
    int alike(long w) {
      int c = (int) w; if (at == null) { for (int i = words.length - 1; i >= 0; i--) if ((int) words[i] == c) return i; return -1; }
      for (int q = first(c), i; (i = at[q]) != 0; q = q + 1 & at.length - 1) if ((int) words[i - 1] == c) return i - 1; return -1;
    }
    private boolean has(One o) { for (long w : o.words) if (place(w) < 0) return false; return true; }
    /** Whether TLC can compare all of them with each other. */
    private boolean good() { if (good == 0) good = (byte) (Shape.all(list) ? 1 : 2); return good == 1; }
  }
  private final Map<Value[], One> known = new IdentityHashMap<>();
  /** All lists, by their words. These have a hash of their own: both halves of a word are the same number for most values, so `Long.hashCode` gives 0 for them, and most lists would have the same one. */
  private One[] all = new One[256]; private int many; private long[] row = new long[64];
  One of(Value[] l) {
    One o = known.get(l); if (o != null) return o; int n = l.length; if (n > row.length) row = new long[2 * n]; long[] w = row; for (int i = 0; i < n; i++) w[i] = terms.of(l[i]); return of(l, w);
  }
  /** The list that is here for these values, if somebody has asked for the same array; else null. */
  One had(Value[] l) { return known.get(l); }
  /** The same for values whose words somebody knows. */
  One of(Value[] l, long[] w) {
    int n = l.length; long h = n; for (int i = 0; i < n; i++) { h = (h ^ w[i]) * Pack.MIX; h ^= h >>> 32; }
    One o; int m = all.length - 1, q = (int) h & m; while ((o = all[q]) != null && !o.is(w, n, h)) q = q + 1 & m; if (o == null) { all[q] = o = new One(l, ++many, Arrays.copyOf(w, n), h); if (many * 2 > all.length) more(); }
    if (known.size() > 1 << 16) known.clear(); known.put(l, o); return o;
  }
  private void more() { One[] t = new One[2 * all.length]; int m = t.length - 1; for (One o : all) if (o != null) { int q = (int) o.hash & m; while (t[q] != null) q = q + 1 & m; t[q] = o; } all = t; }
  /** The same list, but the one that is here; null if TLC can't compare all of its values. */
  Value[] good(Value[] l) { One o = of(l); return o.good() ? o.list : null; }
  long word(Value v) { return terms.of(v); }
  /** See `Shape.join`. */
  Value[] join(Value[] a, Value[] b) {
    if (a == b) return a; if (Math.max(a.length, b.length) > V.MOST) return null; One x = of(a), y = of(b); if (x == y) return x.list; Value[] r = x.joined.get(y); if (r != null || x.joined.containsKey(y)) return r;
    if (x.has(y) && x.good()) r = x.list; else if (y.has(x) && y.good()) r = y.list; else { r = Shape.join(x.list, y.list); if (r != null) r = of(r).list; } x.joined.put(y, r); return r;
  }
  /**
   * One list with the values of both, see `Shape.few`; null if there is none. The same two lists meet again and again while code is written, and each time TLC would have to compare all of the values. Whether it can compare two values does not change, nor how they are written.
   */
  Value[] both(Value[] a, Value[] b) {
    One x = of(a), y = of(b); Value[] r = x.met.get(y); if (r != null || x.met.containsKey(y)) return r; r = Shape.few(Shape.both(a, b)); if (r != null) r = of(r).list; x.met.put(y, r); return r;
  }
  /** The list of these values in any order; null under the same conditions as for `join`. */
  Value[] from(List<Value> l) {
    Map<Integer, Long> w = new HashMap<>(); List<Value> r = new ArrayList<>(); for (Value v : l) { long x = terms.of(v); Long o = w.putIfAbsent((int) x, x); if (o == null) r.add(v); else if (o != x) return null; }
    Value[] v = r.toArray(new Value[0]); if (v.length > V.MOST || !Shape.all(v)) return null; Arrays.sort(v, Value::compareTo); return of(v).list;
  }
  /**
   * Whether TLC can compare each value of both lists with each other one, see `Questions.near`. While code is made, the same two meet again and again: whatever a name stands for is compared with the same list each time.
   *
   * Ported from blood-tla (https://github.com/BeLazy167/blood-tla), Copyright (c) 2026 BeLazy167, MIT license, see spec/LICENSE-blood-tla: what was found out about two lists is kept (`mates` with `MET`), from src/code.blood.
   */
  boolean near(Value[] a, Value[] b) {
    One x = of(a), y = of(b); if (x.id > y.id) { One z = x; x = y; y = z; } Boolean r = x.near.get(y); if (r == null) x.near.put(y, r = Questions.near(Shape.both(x.list, y.list).toArray(new Value[0]))); return r;
  }
  /** What each function of a list gives for one argument, and which of them have it in their domain. */
  static final class Given { final Column vals; final long[] ok; private Given(Column v, long[] k) { vals = v; ok = k; } }
  /** Values, one for each of some others: the different ones of them in TLC's order, and the place of each; or no list, and the word of each. */
  static final class Column { final Value[] list; final long[] words; private Column(Value[] l, long[] w) { list = l; words = w; } }
  Column column(Value[] v) {
    Value[] l = Shape.few(Arrays.asList(v)); long[] w = new long[v.length]; if (l == null) { for (int i = 0; i < w.length; i++) w[i] = terms.of(v[i]); return new Column(null, w); }
    if (l.length == 1) return new Column(l, w); One o = of(l); for (int i = 0; i < w.length; i++) w[i] = o.place(terms.of(v[i])); return new Column(o.list, w);
  }
  /** Another one if there is none, because null is an answer that is kept, too. */ private static final Given NONE = new Given(null, null);
  /**
   * What the functions of a list give for an argument that is known: where one doesn't have it in its domain, or where TLC can't compare the two, there is the value of another one, and `ok` is 0. Null if none has it. A name that stands for a value of
   * a list is applied at many places, and code for them is written several times.
   */
  Given given(Value[] l, Value a, java.util.function.Function<Value, V.Fcn> open) {
    One o = of(l); long w = terms.of(a); Given g = o.given.get(w); if (g != null) return g == NONE ? null : g; int n = o.list.length;
    if (o.opened == null) { V.Fcn[] f = new V.Fcn[n]; o.domains = new One[n]; for (int i = 0; i < n; i++) if ((f[i] = open.apply(o.list[i])) != null) o.domains[i] = of(f[i].dom); o.opened = f; }
    Value[] r = new Value[n], arg = {a}; long[] ok = new long[n]; Value one = null;
    for (int i = 0; i < n; i++) { One d = o.domains[i]; if (d == null || d.list.length == 0 || !near(d.list, arg)) continue; int k = d.alike(w); if (k < 0) continue; r[i] = ((V.Known) o.opened[i].vals[k]).v; ok[i] = 1; one = r[i]; }
    if (one != null) for (int i = 0; i < n; i++) if (r[i] == null) r[i] = one; o.given.put(w, g = one == null ? NONE : new Given(column(r), ok)); return one == null ? null : g;
  }
  /** Where the values of one list are in another one, -1 for those that are not there. */
  int[] places(Value[] from, Value[] to) { One x = of(from), y = of(to); int[] r = x.places.get(y); if (r == null) { r = new int[x.words.length]; for (int i = 0; i < r.length; i++) r[i] = Math.max(-1, y.place(x.words[i])); x.places.put(y, r); } return r; }
  boolean same(Value[] a, Value[] b) { return a == b || a.length == b.length && of(a) == of(b); }
  /** The place of a value, -1 if there is none. Asks if TLC can't compare it with all of them. */
  int place(Value[] l, Value v) {
    One o = of(l); long w = terms.of(v); int k = o.place(w); if (k >= 0 || k == -1 && o.others.contains(w)) return k; if (k == -1) { boolean fits = true; for (Value x : l) fits &= Shape.fits(x, v); if (fits) { o.others.add(w); return -1; } } throw Compiler.ask("a member that can't be compared");
  }
}
