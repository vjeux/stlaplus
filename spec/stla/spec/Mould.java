package stla.spec;

import java.util.*;
import java.util.function.IntBinaryOperator;

/**
 * What some values are made of, all of them together. TLC can compare any two of them if those parts that it would compare are of one kind. So it is enough that each new value fits in with all before it. Model values can be
 * compared with everything.
 *
 * Ported from blood-tla (https://github.com/BeLazy167/blood-tla), Copyright (c) 2026 BeLazy167, MIT license, see spec/LICENSE-blood-tla: what the values are made of, all of them together, the test whether a new one fits in, and that nothing new gets in after one that does not, from src/keys.blood and docs/engine.md, section 15.
 */
final class Mould {
  private final Terms terms; private final Known known; private final long own; private int kind; /** Of the members of sets or the arguments of functions. */ private Mould part; /** Of the values of functions, for each domain. */ private Map<Integer, Mould[]> values;
  /** Whether a value did not fit in. What came before it can still be compared with each other, but nothing new gets in any more. */
  boolean apart;
  Mould(Terms t, Known k) { this(t, k, true); }
  /**
   * `exact`: of functions with the same domain TLC only compares the values of the same argument, so there is a mould for each argument. To find it for all that the permutations make of a function, all of these have to be made, and there can be thousands. If this is false, the values of all functions
   * have to fit in with each other, whatever they belong to: they nearly always do, and then nobody needs those functions. A function that does not fit in like this can still do so in an exact mould.
   */
  Mould(Terms t, Known k, boolean exact) { terms = t; known = k; own = (long) ++k.moulds << 32; this.exact = exact; }
  private final boolean exact; /** All values of functions, if this is not exact. Functions whose domain says the order of their values have `values` in any case: there are either these or that one. */ private Mould one;

  /** Which forms fit into which of some moulds. */
  static final class Known {
    private long[] t = new long[256]; private int n, shift = 56, moulds;
    private boolean has(long k) { int m = t.length - 1; for (int i = (int) (k * Pack.MIX >>> shift); t[i] != 0; i = i + 1 & m) if (t[i] == k) return true; return false; }
    private void add(long k) {
      if (++n * 2 > t.length) { long[] o = t; t = new long[o.length * 2]; shift--; for (long x : o) if (x != 0) put(x); } put(k);
    }
    private void put(long k) { int m = t.length - 1, i = (int) (k * Pack.MIX >>> shift); while (t[i] != 0) i = i + 1 & m; t[i] = k; }
    /** Bytes for all of it, about. */
    long size() { return t.length * 8L + moulds * 200L; }
  }
  /** Whether a form fits in. */
  boolean takes(int f) { long k = own | (long) f << 1; terms.looked++; if (known.has(k)) return true; if (!all(f)) return false; terms.looked += 4; known.add(k); return true; }
  /** Whether it has been found before that all fits in that the permutations make of this form. */
  boolean has(int f) { return known.has(own | (long) f << 1 | 1); }
  /**
   * The same for a value and all that the permutations make of it. They move the members of a set and the values of a tuple or record one by one, so it is enough to look at each of these: a new set of old members needs no
   * image. `image` has what a permutation makes of a class, for `n` permutations.
   */
  boolean takes(int f, IntBinaryOperator image, int n) {
    if (has(f)) return true; if (!every(f, image, n)) return false; known.add(own | (long) f << 1 | 1); return true;
  }
  private boolean every(int f, IntBinaryOperator image, int n) {
    int k = terms.kind(f); boolean set = k == Terms.SET, fixed = k == Terms.TUPLE || k == Terms.INTERVAL || k == Terms.RECORD;
    if (!set && !fixed && (exact || k != Terms.FUNCTION)) { for (int p = 0; p < n; p++) if (!takes(image.applyAsInt(f, p))) return false; return true; }
    int of = set ? Terms.SET : Terms.FUNCTION; if (kind != 0 && kind != of) return false; kind = of; if (part == null) part = new Mould(terms, known, exact); int m = terms.count(f);
    if (set) { for (int i = 0; i < m; i++) if (!part.takes(terms.member(f, i), image, n)) return false; return true; }
    if (!fixed) {
      if (m == 0) return true; if (values != null) return false; if (one == null) one = new Mould(terms, known, false);
      for (int i = 0; i < m; i++) if (!part.takes(terms.argument(f, i), image, n) || !one.takes(terms.entry(f, i), image, n)) return false; return true;
    }
    for (int i = 0; i < m; i++) if (!part.takes(terms.argument(f, i))) return false; if (m == 0) return true; if (!numbers(k)) return false; Mould[] l = values(f, m); if (l == null) return false;
    for (int i = 0; i < m; i++) { if (l[i] == null) l[i] = new Mould(terms, known, exact); if (!l[i].takes(terms.entry(f, i), image, n)) return false; } return true;
  }
  /** Null if the values of some functions are in `one` already. */
  private Mould[] values(int f, int n) { if (one != null) return null; if (values == null) values = new HashMap<>(); return values.computeIfAbsent((int) terms.word(terms.domain(f)), x -> new Mould[n]); }
  /** Whether there was a model value without a type; a tuple or a function over an interval: TLC takes only numbers for the arguments of the others then. */ private boolean model, interval;
  private boolean numbers(int k) { interval |= k == Terms.TUPLE || k == Terms.INTERVAL; return !interval || !part.model; }
  private boolean all(int f) {
    terms.looked++; int k = terms.kind(f); if (k == Terms.MOD) { int t = terms.model(f); if (t == 0) { model = true; return true; } if (kind != 0 && kind != 256 + t) return false; kind = 256 + t; return true; } boolean set = terms.set(f), map = terms.function(f); if (!set && !map && k > Terms.STR) return false;
    int of = set ? Terms.SET : map ? Terms.FUNCTION : k; if (kind != 0 && kind != of) return false; kind = of; if (!set && !map) return true;
    if (part == null) part = new Mould(terms, known, exact); int n = terms.count(f); terms.looked += 2L * n;
    if (k == Terms.RANGE) return n == 0 || part.takes(terms.member(f, 0));
    if (set) { for (int i = 0; i < n; i++) if (!part.takes(terms.member(f, i))) return false; return true; }
    for (int i = 0; i < n; i++) if (!part.takes(terms.argument(f, i))) return false; if (n == 0) return true; if (!numbers(k)) return false;
    // The values of two functions are only compared if they have the same domain.
    Mould[] l = values(f, n); if (l == null) return false;
    for (int i = 0; i < n; i++) { if (l[i] == null) l[i] = new Mould(terms, known, exact); if (!l[i].takes(terms.entry(f, i))) return false; } return true;
  }
}
