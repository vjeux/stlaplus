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
    final Value[] list; final int id; final long[] words; private final Map<Integer, Integer> at = new HashMap<>(); private final Map<One, Value[]> joined = new IdentityHashMap<>(); private final Map<One, int[]> places = new IdentityHashMap<>(); private byte good; /** Values that are not here, but can be compared with all that are. */ private final Set<Long> others = new HashSet<>();
    private One(Value[] l, int n, List<Long> w) { list = l; id = n; words = new long[l.length]; for (int i = 0; i < l.length; i++) at.put((int) (words[i] = w.get(i)), i); }
    /** The place of the value with this word, -1 if there is none, -2 if it is written in another way there: 0..0 is not at the place of {0}. */
    int place(long w) { Integer k = at.get((int) w); return k == null ? -1 : words[k] == w ? k : -2; }
    /** The place of a value that is equal to this one, or -1. */
    int alike(long w) { Integer k = at.get((int) w); return k == null ? -1 : k; }
    private boolean has(One o) { for (long w : o.words) if (place(w) < 0) return false; return true; }
    /** Whether TLC can compare all of them with each other. */
    private boolean good() { if (good == 0) good = (byte) (Shape.all(list) ? 1 : 2); return good == 1; }
  }
  private final Map<Value[], One> known = new IdentityHashMap<>(); private final Map<List<Long>, One> all = new HashMap<>();
  One of(Value[] l) {
    One o = known.get(l); if (o != null) return o; List<Long> w = new ArrayList<>(l.length); for (Value v : l) w.add(terms.of(v));
    o = all.get(w); if (o == null) all.put(w, o = new One(l, all.size() + 1, w)); if (known.size() > 1 << 16) known.clear(); known.put(l, o); return o;
  }
  /** The same list, but the one that is here; null if TLC can't compare all of its values. */
  Value[] good(Value[] l) { One o = of(l); return o.good() ? o.list : null; }
  long word(Value v) { return terms.of(v); }
  /** See `Shape.join`. */
  Value[] join(Value[] a, Value[] b) {
    if (a == b) return a; if (Math.max(a.length, b.length) > V.MOST) return null; One x = of(a), y = of(b); if (x == y) return x.list; Value[] r = x.joined.get(y); if (r != null || x.joined.containsKey(y)) return r;
    if (x.has(y) && x.good()) r = x.list; else if (y.has(x) && y.good()) r = y.list; else { r = Shape.join(x.list, y.list); if (r != null) r = of(r).list; } x.joined.put(y, r); return r;
  }
  /** The list of these values in any order; null under the same conditions as for `join`. */
  Value[] from(List<Value> l) {
    Map<Integer, Long> w = new HashMap<>(); List<Value> r = new ArrayList<>(); for (Value v : l) { long x = terms.of(v); Long o = w.putIfAbsent((int) x, x); if (o == null) r.add(v); else if (o != x) return null; }
    Value[] v = r.toArray(new Value[0]); if (v.length > V.MOST || !Shape.all(v)) return null; Arrays.sort(v, Value::compareTo); return of(v).list;
  }
  /** Where the values of one list are in another one, -1 for those that are not there. */
  int[] places(Value[] from, Value[] to) { One x = of(from), y = of(to); int[] r = x.places.get(y); if (r == null) { r = new int[x.words.length]; for (int i = 0; i < r.length; i++) r[i] = Math.max(-1, y.place(x.words[i])); x.places.put(y, r); } return r; }
  boolean same(Value[] a, Value[] b) { return a == b || a.length == b.length && of(a) == of(b); }
  /** The place of a value, -1 if there is none. Asks if TLC can't compare it with all of them. */
  int place(Value[] l, Value v) {
    One o = of(l); long w = terms.of(v); int k = o.place(w); if (k >= 0 || k == -1 && o.others.contains(w)) return k; if (k == -1) { boolean fits = true; for (Value x : l) fits &= Shape.fits(x, v); if (fits) { o.others.add(w); return -1; } } throw Compiler.ask("a member that can't be compared");
  }
}
