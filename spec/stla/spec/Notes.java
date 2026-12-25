package stla.spec;

import java.util.BitSet;

/**
 * What came out when the expressions of an action were written out in full, from the last time that its code was made in this way, and from this time. An expression that has always got too long is not tried
 * again: when a form has grown, all code is made again, and what was thrown away then took a large part of the time.
 */
final class Notes {
  /** An expression stands in the code, or is a question; a loop is written out, is a loop, is written out though it is long, or is a loop though TLC works out much in it. */
  static final int INLINE = 0, QUESTION = 1, CASES = 2, LOOP = 3, LARGE = 4, LATE = 5;
  private BitSet[] was, is = none(); private boolean done;
  private static BitSet[] none() { BitSet[] r = new BitSet[6]; for (int i = 0; i < r.length; i++) r[i] = new BitSet(); return r; }
  void begin() { if (done) was = is; is = none(); done = false; }
  void end() { done = true; }
  void add(int what, int e) { is[what].set(e); }
  /** Whether that was the only thing that came out for an expression, among those from `from` to `to`. */
  boolean only(int what, int e, int from, int to) { if (was == null || !was[what].get(e)) return false; for (int i = from; i <= to; i++) if (i != what && was[i].get(e)) return false; return true; }
}
