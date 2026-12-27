package stla.spec;

import java.util.*;
import tlc2.tool.*;
import tlc2.tool.liveness.*;

/**
 * A tableau with more nodes than a word has bits. A state has a bit for each predicate in it then, and not for each node: whether it goes with a node follows from these bits.
 *
 * Ported from blood-tla (https://github.com/BeLazy167/blood-tla), Copyright (c) 2026 BeLazy167, MIT license, see spec/LICENSE-blood-tla: `make_tests`, `test_of`, `ask_bits` and `passes`, from src/live.blood.
 */
final class Wide {
  /** The different predicates, without the negation in front of them; and for each node what has to hold, in TLC's order. */
  final List<Parts> tests = new ArrayList<>(); private final Parts[][] nodes;
  /** They take so many words of what is said about a state, from number `word` on. */
  final int words; int word;
  /** For each node which of the bits count for it, and what they have to be. */
  private final long[][] look, value;
  /** For each node those that can come next, in TLC's order; the promises that it keeps; and whether everything is allowed from there on: it has no predicates then, so every state goes with it. */
  final int[][] next; private final long[] keeps; final boolean[] ends; private final long promised;
  /** With how many nodes a behavior can begin: they have the first numbers. For each initial state those with which one begins there. */
  final int first; final Bits starts;
  /** The first word in which stands which nodes a behavior can reach, if somebody wants to know that. */
  int reached;

  Wide(Live.Side s, int first) {
    nodes = s.nodeTests; keeps = s.keeps; promised = s.promised; this.first = first; starts = new Bits(Math.max(1, first)); int n = s.nodes; next = new int[n][]; ends = new boolean[n]; int[][] bit = new int[n][]; boolean[][] not = new boolean[n][];
    for (int i = 0; i < n; i++) {
      next[i] = s.ways(i); ends[i] = s.o.getTableau().getNode(i).isAccepting(); bit[i] = new int[nodes[i].length]; not[i] = new boolean[bit[i].length];
      for (int j = 0; j < bit[i].length; j++) { Parts x = nodes[i][j]; for (; x.kind == Parts.NOT; x = x.of[0]) not[i][j] ^= true; bit[i][j] = Parts.find(tests, x); }
    }
    // No node wants the same predicate to hold and not to hold: TLC leaves such nodes out (`TBPar.isLocallyConsistent`).
    words = Math.max(1, tests.size() + 63 >> 6); look = new long[n][words]; value = new long[n][words]; key = new long[MARKS * words]; one = new long[words];
    for (int i = 0; i < n; i++) for (int j = 0; j < bit[i].length; j++) { int w = bit[i][j] >> 6; long b = 1L << bit[i][j]; look[i][w] |= b; if (!not[i][j]) value[i][w] |= b; }
  }

  /** Whether a state goes with a node. */
  boolean goes(Records g, int k, int node) { long[] l = look[node], v = value[node]; for (int i = 0; i < words; i++) if ((g.node(k, word + i) & l[i]) != v[i]) return false; return true; }
  /** The same for what is said about a state, which stands in `w` from `at` on. */
  boolean goes(long[] w, int at, int node) { long[] l = look[node], v = value[node]; for (int i = 0; i < words; i++) if ((w[at + i] & l[i]) != v[i]) return false; return true; }
  /** Of the nodes that can come after `node`, the first one from place `i` on that the state goes with: its place plus 1, or 0. */
  int way(Records g, int k, int node, int i) { for (int[] l = next[node]; i < l.length; i++) if (goes(g, k, l[i])) return i + 1; return 0; }

  /**
   * 0 if a state goes with no node. Else bit 63, and one for each promise that some of its nodes keep. What is said about the state stands in `w` from `at` on. It makes no difference whether a behavior can stay in such a node: if not, there is
   * another one with a part of its formulas, which has a step to itself and keeps the same promises. The formulas after [] stay as they are from one step to the next, and what stands after <> is either there already or still to come.
   */
  long mark(long[] w, int at) {
    long h = 0; for (int i = 0; i < words; i++) { h = (h ^ w[at + i]) * Pack.MIX; h ^= h >>> 32; } int q = (int) h & MARKS - 1; boolean same = marked[q]; for (int i = 0; i < words && same; i++) same = key[q * words + i] == w[at + i]; if (same) return mark[q];
    long r = 0; for (int i = 0; i < next.length; i++) if (goes(w, at, i)) r |= Long.MIN_VALUE | keeps[i]; marked[q] = true; System.arraycopy(w, at, key, q * words, words); return mark[q] = r;
  }
  long mark(Records g, int k) { for (int i = 0; i < words; i++) one[i] = g.node(k, word + i); return mark(one, 0); }
  /** Whether all promises are kept by nodes that have such a mark together. */
  boolean keeps(long m) { return (m & promised) == promised; }
  /** The marks that were found last, by what is said about the state. */
  private static final int MARKS = Loops.SEEN; private final long[] key, one, mark = new long[MARKS]; private final boolean[] marked = new boolean[MARKS];

  /** Lets TLC evaluate what it evaluates for a state, in its order: a predicate behind one that does not hold may fail. */
  void say(ITool t, TLCState s, byte[] said) { for (Parts[] l : nodes) for (Parts x : l) if (!Live.say(x, t, s, null, said, null)) break; }
  /** What TLC has said then: `n` bits, from predicate `from` on. One that TLC has not evaluated is needed by no node, so it would make no difference if it counted as true. */
  long said(int from, int n, byte[] said) { long r = 0; for (int i = 0; i < n && from + i < tests.size(); i++) if (said(tests.get(from + i), said) == 2) r |= 1L << i; return r; }
  /** Whether a predicate holds by what TLC has said to its parts. One that TLC has not evaluated does not. */
  static boolean holds(Parts x, byte[] said) { return said(x, said) == 2; }
  private static int said(Parts x, byte[] said) {
    switch (x.kind) {
      case Parts.BOOL: return x.value ? 2 : 1; case Parts.NOT: { int r = said(x.of[0], said); return r == 0 ? 0 : 3 - r; } default: return said[x.number];
      case Parts.AND: case Parts.OR: { int end = x.kind == Parts.AND ? 1 : 2; for (Parts y : x.of) { int r = said(y, said); if (r == 0 || r == end) return r; } return 3 - end; }
    }
  }
}
