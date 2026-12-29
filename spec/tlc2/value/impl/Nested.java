package tlc2.value.impl;

import java.util.Arrays;
import tlc2.tool.FingerprintException;

/**
 * The members of `S \cup T`, `S \cap T` or `S \ T` where S or T is such a set again, and so on. TLC has an object for each level, and each member goes through as many calls as there are levels: to go once through `X \cup {{c}}` that was done n times takes n * n calls, and at the end of a part TLC asks it again for
 * each member of the others. Each level also needs room on the stack.
 *
 * Here one loop goes through the parts. It asks them for the same members in the same order as TLC, and a part that has come to its end is not asked again. If something fails, each level adds to the error what it adds in TLC. With `-coverage`, where each level counts its calls, TLC does it in its own way.
 */
final class Nested implements ValueEnumeration {
  /** From so many levels on, for whoever goes through the members and for whoever asks for one. With fewer, as in `Nat \cup {a} \cup {b}`, TLC's calls are faster. `-Dstla.nested=N`, for tests. */
  static final int LEAST = Integer.getInteger("stla.nested", 8), ASKED = Integer.getInteger("stla.nested", 64);
  /** How many levels there are in a set that is made of these two. */
  static int levels(final Value a, final Value b) { return 1 + Math.max(levels(a), levels(b)); }
  private static int levels(final Value v) { return v instanceof SetCupValue ? ((SetCupValue) v).levels : v instanceof SetCapValue ? ((SetCapValue) v).levels : v instanceof SetDiffValue ? ((SetDiffValue) v).levels : 0; }
  private static boolean two(final Value v) { return v instanceof SetCupValue || v instanceof SetCapValue || v instanceof SetDiffValue; }
  private static Value one(final Value v) { return v instanceof SetCupValue ? ((SetCupValue) v).set1 : v instanceof SetCapValue ? ((SetCapValue) v).set1 : ((SetDiffValue) v).set1; }
  private static Value other(final Value v) { return v instanceof SetCupValue ? ((SetCupValue) v).set2 : v instanceof SetCapValue ? ((SetCapValue) v).set2 : ((SetDiffValue) v).set2; }
  /** The list that TLC has made of it already; null if there is none. */
  private static SetEnumValue list(final Value v) { return v instanceof SetCupValue ? ((SetCupValue) v).cupSet : v instanceof SetCapValue ? ((SetCapValue) v).capSet : ((SetDiffValue) v).diffSet; }
  /** The levels that are open, from the outermost one on, and for each of them whether its second set is being looked at. */
  private static final class Levels {
    Value[] open = new Value[16]; boolean[] second = new boolean[16]; int n;
    void add(final Value v) { if (n == open.length) { open = Arrays.copyOf(open, 2 * n); second = Arrays.copyOf(second, 2 * n); } open[n] = v; second[n++] = false; }
    /** What the levels add to an error from below. The outermost one adds its own part itself. */
    FingerprintException heads(final Throwable e) { FingerprintException f = null; for (int i = n - 1; i > 0; i--) if (open[i].hasSource()) f = FingerprintException.getNewHead(open[i], f == null ? e : f); return f; }
  }

  /** Whether `x` is in it. TLC looks into the first set, and then into the second one if that doesn't decide. */
  static boolean member(final Value s, final Value x) {
    final Levels l = new Levels(); Value v = s;
    try {
      while (true) {
        while (two(v)) { l.add(v); v = one(v); }
        boolean r = v.member(x);
        while (true) {
          if (l.n == 0) return r; final Value o = l.open[l.n - 1];
          if (l.second[l.n - 1]) { if (o instanceof SetDiffValue) r = !r; l.n--; }
          else if (r == o instanceof SetCupValue) l.n--;
          else { l.second[l.n - 1] = true; v = other(o); break; }
        }
      }
    } catch (RuntimeException | OutOfMemoryError e) { final FingerprintException f = l.heads(e); if (f != null) throw f; throw e; }
  }

  /** What the members of a part have to be in, or must not be in, from the innermost level on. */
  private static final class Test { final Value of; final boolean in; final Test outer; Test(final Value v, final boolean in, final Test o) { of = v; this.in = in; outer = o; } }
  private ValueEnumeration[] parts = new ValueEnumeration[8]; private Test[] tests; private int size, at;
  private Nested() { }
  private void add(final ValueEnumeration e, final Test t) {
    if (size == parts.length) { parts = Arrays.copyOf(parts, 2 * size); if (tests != null) tests = Arrays.copyOf(tests, 2 * size); }
    if (t != null && tests == null) tests = new Test[parts.length]; if (t != null) tests[size] = t; parts[size++] = e;
  }
  /** The members of `s`, which has no list. */
  static ValueEnumeration of(final Value s) {
    final Nested r = new Nested(); final Levels l = new Levels(); Test[] outer = new Test[16]; Value v = s; Test t = null;
    try {
      while (true) {
        while (two(v)) {
          final SetEnumValue have = l.n == 0 ? null : list(v); if (have != null) { v = have; break; }
          l.add(v); if (outer.length < l.n) outer = Arrays.copyOf(outer, l.open.length); outer[l.n - 1] = t; final Value a = one(v), b = other(v);
          // Where a set can't be gone through, TLC's own object says so.
          if (v instanceof SetCupValue) { if (!(a instanceof Enumerable && b instanceof Enumerable)) ((SetCupValue) v).new Enumerator(); v = a; }
          else if (v instanceof SetDiffValue) { if (!(a instanceof Enumerable)) ((SetDiffValue) v).new Enumerator(); t = new Test(b, false, t); v = a; }
          else { if (!(a instanceof Enumerable || b instanceof Enumerable)) ((SetCapValue) v).new Enumerator(); final boolean first = a instanceof Enumerable; t = new Test(first ? b : a, true, t); v = first ? a : b; }
        }
        r.add(((Enumerable) v).elements(), t); while (l.n > 0 && (l.second[l.n - 1] || !(l.open[l.n - 1] instanceof SetCupValue))) l.n--;
        if (l.n == 0) return r; l.second[l.n - 1] = true; t = outer[l.n - 1]; v = other(l.open[l.n - 1]);
      }
    } catch (RuntimeException | OutOfMemoryError e) { final FingerprintException f = l.heads(e); if (f != null) throw f; throw e; }
  }
  @Override public void reset() { for (int i = 0; i < size; i++) parts[i].reset(); at = 0; }
  @Override public Value nextElement() {
    while (at < size) {
      final Value e = parts[at].nextElement(); if (e == null) { at++; continue; } if (tests == null) return e;
      Test t = tests[at]; while (t != null && t.of.member(e) == t.in) t = t.outer; if (t == null) return e;
    }
    return null;
  }
}
