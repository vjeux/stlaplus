package tlc2.value.impl;

import tlc2.TLCGlobals;

/**
 * Goes through a set in the order that a quantifier, a CHOOSE or {e : x \in S} wants, without a list of all members. TLC makes that list first and sorts it, for each time that somebody goes through the set: for `CHOOSE f \in [Nodes -> SUBSET Nodes] : P(f)` with four nodes these are 65,536 functions, and maybe the first one is it.
 *
 * Functions, records and tuples come out of [S -> T], [a : S] and S \X T in order anyway, if the members of these parts do: the last place changes fastest, and TLC compares two of them from the first place on. So do the sets of a UNION of functions, one after the other, if each has more arguments than the one before,
 * as in UNION {[1..n -> S] : n \in 0..3}: TLC compares the numbers of arguments first.
 *
 * Nobody can notice that there is no list, because all of this holds:
 * - All parts are listed and sorted with everything in them (`Itself`), intervals, or sets of that kind themselves. So nothing prints, warns or fails while the members are made, and it doesn't matter when that is.
 * - The order of the parts is looked at, and not only what they say about it: some operators in Java say of a list that it is sorted when nobody has done that. If TLC can compare two neighbors, it can compare all of them, but for the values in `Filled.apart`; so with these, or with model values that have a type, TLC does it.
 * - A list with more than `TLCGlobals.setBound` members is an error in TLC. So then TLC does it as well.
 * - With `-coverage`, TLC counts how long its lists are.
 * - The members have nothing in them that somebody could change, so it doesn't matter that they are other objects when somebody goes through the set once more. From the third time on they come from a list, see `Pass`.
 */
final class Ordered {
  private Ordered() { }
  /** `-Dstla.ordered=false`: TLC makes its list each time. */
  private static final boolean ON = !"false".equals(System.getProperty("stla.ordered"));
  /** So many sets can be parts of each other. */
  private static final int DEEP = 4;

  /** The members in order; null if TLC has to do it, or has its list already. */
  static ValueEnumeration of(final EnumerableValue s) {
    if (!ON || Foreign.any || Value.coverage || Filled.itself(s) || Filled.apart || Filled.types() != 1) return null;
    if (s instanceof UnionValue) return union((UnionValue) s) ? new Pass(s.elements()) : null;
    final long n = members(s, DEEP); return n < 0 || n > TLCGlobals.setBound ? null : new Pass(s.elements());
  }
  /** How many members there are if they come in order, each once, and nobody notices that; -1 if that isn't known. */
  private static long members(final Value s, final int d) {
    if (d == 0) return -1;
    if (s instanceof SetEnumValue) return listed((SetEnumValue) s);
    if (s instanceof IntervalValue) return Itself.clear(s) ? Math.max(0, (long) ((IntervalValue) s).high - ((IntervalValue) s).low + 1) : -1;
    if (s instanceof SubsetValue) {
      if (s instanceof KSubsetValue) return -1; final SubsetValue p = (SubsetValue) s; if (p.pset != null) return listed(p.pset);
      if (!(p.set instanceof SetEnumValue || p.set instanceof IntervalValue)) return -1; final long n = members(p.set, d - 1); return n < 0 || n > 30 ? -1 : 1L << n;
    }
    if (s instanceof SetOfFcnsValue) {
      final SetOfFcnsValue f = (SetOfFcnsValue) s; if (f.fcnSet != null) return listed(f.fcnSet); if (!(f.domain instanceof SetEnumValue || f.domain instanceof IntervalValue)) return -1;
      final long n = members(f.domain, d - 1), r = members(f.range, d - 1); if (n < 0 || r < 0) return -1; if (n == 0) return 1; if (r < 2) return r;
      long c = 1; for (long i = 0; i < n; i++) if ((c *= r) > Integer.MAX_VALUE) return -1; return c;
    }
    if (s instanceof SetOfRcdsValue) { final SetOfRcdsValue r = (SetOfRcdsValue) s; return r.rcdSet != null ? listed(r.rcdSet) : members(r.values, d); }
    if (s instanceof SetOfTuplesValue) { final SetOfTuplesValue t = (SetOfTuplesValue) s; return t.tupleSet != null ? listed(t.tupleSet) : members(t.sets, d); }
    return -1;
  }
  private static long members(final Value[] l, final int d) { long c = 1; for (final Value v : l) { final long n = members(v, d - 1); if (n < 0 || (c *= n) > Integer.MAX_VALUE) return -1; } return c; }
  /** A list that is in order in truth. That is looked at once, see `Among`. */
  private static long listed(final SetEnumValue s) {
    if (!s.isNormalized() || !Itself.clear(s)) return -1; final ValueVec l = s.elems; final int n = l.size(); if (n < 2) return n;
    byte k = s.sure; if (k < Among.SURE) s.sure = k = Among.sure(l.toArray(), n) ? Among.SURE : Among.NOT; return k == Among.SURE ? n : -1;
  }
  /**
   * Whether a UNION goes through sets of functions of which each has more arguments than the one before. To begin with it, TLC sorts these sets, and so does this: they can be compared, because their functions differ in the number of arguments at the latest, and nobody notices it. If the order isn't that of the numbers of
   * arguments, as in UNION {[1..1 -> 0..9], [1..2 -> 0..1]}, whose second set has fewer members, TLC has to do it.
   */
  private static boolean union(final UnionValue u) {
    if (!(u.set instanceof SetEnumValue)) return false; final SetEnumValue s = (SetEnumValue) u.set; ValueVec l = s.elems; final int n = l.size(); if (n == 0 || n > MOST) return false;
    final long[] args = new long[n]; long all = 0;
    for (int i = 0; i < n; i++) {
      if (!(l.elementAt(i) instanceof SetOfFcnsValue)) return false; final SetOfFcnsValue f = (SetOfFcnsValue) l.elementAt(i); final long m = members(f, DEEP), a = args[i] = members(f.domain, DEEP); if (m < 0 || a < 0 || (all += m) > TLCGlobals.setBound) return false;
      for (int j = 0; j < i; j++) if (args[j] == a) return false;
    }
    if (!s.isNormalized()) s.normalize(); l = s.elems; long last = -1; for (int i = 0; i < n; i++) { final long a = members(((SetOfFcnsValue) l.elementAt(i)).domain, DEEP); if (a <= last) return false; last = a; }
    return true;
  }
  private static final int MOST = 64;

  /** With several names, a quantifier goes through the members of the first one again for each member of the others. TLC has a list for that. Here the members are made once more the second time, and then they are kept. */
  static final class Pass implements ValueEnumeration {
    private final ValueEnumeration e; private Value[] l; private int n, i; private boolean all; Pass(final ValueEnumeration e) { this.e = e; }
    @Override public void reset() { if (all) { i = 0; return; } e.reset(); l = new Value[16]; n = 0; }
    @Override public Value nextElement() {
      if (all) return i < n ? l[i++] : null; final Value v = e.nextElement(); if (l == null) return v; if (v == null) { all = true; i = n; return null; }
      if (n == l.length) l = java.util.Arrays.copyOf(l, 2 * n); l[n++] = v; return v;
    }
  }
}
