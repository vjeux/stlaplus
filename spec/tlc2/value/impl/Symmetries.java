package tlc2.value.impl;

import tlc2.util.Vect;
import tlc2.value.IMVPerm;

/**
 * When the permutations of a SYMMETRY are complete. TLC multiplies those that it has with the first ones, round by round, until a whole round gives nothing new. That last round is the longest: 72 million products for sets of 6 and 5 model values, and each of them is there already.
 *
 * A product takes each model value to one of the same orbit, that is, to one that the first permutations lead to from there. So there are at most n! ways for an orbit of n values, all of these numbers multiplied, and one of the ways changes nothing: TLC doesn't keep that one. As soon as all others are in the list, each further
 * product is one of them or changes nothing, so TLC adds nothing more, and the list and its order stay as they are.
 */
final class Symmetries {
  private Symmetries() { }
  /** So many there can be at most, without the one that changes nothing. If one of the first is no permutation, or if it is a very large number, it is one that is never reached. */
  static long most(final Vect<IMVPerm> first) {
    final int[] orbit = new int[ModelValue.mvs.length], size = new int[orbit.length]; for (int i = 0; i < orbit.length; i++) orbit[i] = i;
    for (int k = 0; k < first.size(); k++) {
      final MVPerm p = (MVPerm) first.elementAt(k); final boolean[] from = new boolean[orbit.length], to = new boolean[orbit.length];
      for (int i = 0; i < orbit.length; i++) { final ModelValue v = (ModelValue) p.get(ModelValue.mvs[i]); if (v == null) continue; from[i] = to[v.index] = true; orbit[root(orbit, i)] = root(orbit, v.index); }
      if (!java.util.Arrays.equals(from, to)) return Long.MAX_VALUE;
    }
    long all = 1; for (int i = 0; i < orbit.length; i++) { all *= ++size[root(orbit, i)]; if (all > Integer.MAX_VALUE) return Long.MAX_VALUE; } return all - 1;
  }
  private static int root(final int[] o, int i) { while (o[i] != i) i = o[i]; return i; }
  /**
   * Whether no further product can fail in TLC either. It looks for each of them in its table, and compares those with the same hash. For a model value with a type that can fail: with a NullPointerException where only one of the two permutations changes it. Two names can have the same hash (`found/SymmetryOfNamesWithOneHash`).
   */
  static boolean calm(final Vect<IMVPerm> all) {
    boolean typed = false; for (final ModelValue v : ModelValue.mvs) typed |= v.type != 0; if (!typed) return true;
    final int[] h = new int[all.size()]; for (int i = 0; i < h.length; i++) h[i] = all.elementAt(i).hashCode(); java.util.Arrays.sort(h); for (int i = 1; i < h.length; i++) if (h[i] == h[i - 1]) return false; return true;
  }
}
