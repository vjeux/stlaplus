package stla.spec;

import java.util.Arrays;

/**
 * Whether the behavior graph of one order of solution has a component that is a counterexample. This is the question of TLC's `LiveWorker.checkSccs` and `checkComponent`, without what they do
 * when the answer is yes. For each possible error model, TLC looks for the components of the graph without the edges that contradict a <>[]. Here, the components are found once, with all edges.
 * Those without some edges lie inside of them, so only a component that can still satisfy a model is divided again.
 *
 * A node is a state with a node of the tableau; without a tableau, only a state. There is an edge to each next state, also to the state itself, and there to each node of the tableau that can
 * come next and that the state is consistent with. States that are not done yet are not in the graph: TLC leaves them out, too.
 */
final class Cycle {
  private final Live live; private final Live.Side s; private final int done, nodes; private final Ints succ, first;
  /** 0 for a node that nobody has seen; its number, from 1 on, while it is on the stack; -1 - its place in `all` when its component is complete. */
  private int[] num;
  /** The nodes of all complete components, one component behind the other. */
  private int[] all = new int[256]; private int end;
  /** The same as `num` for the search inside of a component, by the place in `all`: numbers on the stack, and below 0 a number for each complete part. */
  private int[] part = new int[0]; private int parts;
  private final Search outer, inner;

  /** States that are not done, but have a node. */
  private final java.util.BitSet beyond = new java.util.BitSet();
  int beyond() { return beyond.cardinality(); }

  Cycle(Live l, Live.Side s, int done) { live = l; this.s = s; this.done = done; nodes = Math.max(1, s.nodes); succ = l.succ; first = l.first; outer = new Search(); inner = new Search(); }

  /** Whether there is one in the graph of the first `done` states. */
  boolean bad() {
    if ((long) done * nodes > Integer.MAX_VALUE - 16) throw new OutOfMemoryError();
    num = new int[done * nodes];
    if (s.nodes > 0) for (int r : live.inits) if (r >= done && (live.consistent(s, r) & s.start) != 0) beyond.set(r);
    for (int r : live.inits) if (r < done) for (long m = s.nodes == 0 ? 1 : live.consistent(s, r) & s.start; m != 0; m &= m - 1) { int k = r * nodes + Long.numberOfTrailingZeros(m); if (num[k] == 0 && outer.from(k, 0, 0, null)) return true; }
    return false;
  }
  /** The nodes of the tableau that can come after the one of `k`, as bits. */
  private long after(int k) { return s.nodes == 0 ? 1 : s.next[k % nodes]; }
  private long ways(int to, long after) { return s.nodes == 0 ? 1 : live.consistent(s, to) & after; }

  /** Tarjan's search: in the whole graph, or with a group of models among the nodes from `lo` to `hi` of `all`, which are one component, and only along edges that satisfy the <>[] of the group. */
  private final class Search {
    /** The nodes that have no component yet, and those in work: the next edge, the ways of the tableau that are left for it, and the lowest number that can be reached. */
    private int[] open = new int[256], key = new int[64], edge = new int[64], low = new int[64]; private long[] left = new long[64]; private int opened, deep, count;
    private final long[] state = new long[s.stateWords], step = new long[s.stepWords];
    void begin() { count = 0; }

    /** Goes on from one node. Answers whether it has found a counterexample. */
    boolean from(int root, int lo, int hi, Live.Group g) {
      int[] n = g == null ? num : part; opened = deep = 0; push(root, n, g == null ? root : -1 - num[root] - lo);
      while (deep > 0) {
        int d = deep - 1, k = key[d], e = edge[d], stop = first.get(k / nodes + 1), l = low[d], next = -1, at = 0; long m = left[d], after = after(k);
        while (true) {
          if (m == 0) { if (++e >= stop) break; int to = succ.get(e); if (to >= done) { if (g == null && ways(to, after) != 0) beyond.set(to); } else if (g == null || g.allows(live, s, e)) m = ways(to, after); continue; }
          int t = succ.get(e) * nodes + Long.numberOfTrailingZeros(m), i = t; m &= m - 1;
          if (g != null) { i = -1 - num[t] - lo; if (num[t] >= 0 || i < 0 || i >= hi - lo) continue; }
          int x = n[i]; if (x == 0) { next = t; at = i; break; }
          if (x > 0 && x < l) l = x;
        }
        if (next >= 0) { edge[d] = e; left[d] = m; low[d] = l; push(next, n, at); continue; }
        deep = d; if (l == n[g == null ? k : -1 - num[k] - lo] && component(k, lo, hi, g)) return true;
        if (d > 0 && l < low[d - 1]) low[d - 1] = l;
      }
      return false;
    }
    private void push(int k, int[] n, int at) {
      if (deep == key.length) { key = Arrays.copyOf(key, deep * 2); edge = Arrays.copyOf(edge, deep * 2); low = Arrays.copyOf(low, deep * 2); left = Arrays.copyOf(left, deep * 2); }
      if (opened == open.length) open = Arrays.copyOf(open, opened * 2);
      n[at] = ++count; open[opened++] = k; key[deep] = k; edge[deep] = first.get(k / nodes) - 1; low[deep] = count; left[deep++] = 0;
    }
    /** The nodes on the stack from `k` on are a component. */
    private boolean component(int k, int lo, int hi, Live.Group g) {
      int a = opened - 1; while (open[a] != k) a--;
      int z = opened; opened = a;
      if (g != null) { int mark = --parts; for (int i = a; i < z; i++) part[-1 - num[open[i]] - lo] = mark; return gather(open, a, z, lo, hi, mark, g) && g.may(state, step); }
      int from = end; if (end + z - a > all.length) all = Arrays.copyOf(all, (int) Math.min(Integer.MAX_VALUE - 16, Math.max(all.length * 2L, end + z - a)));
      for (int i = a; i < z; i++) { num[open[i]] = -1 - end; all[end++] = open[i]; }
      if (!gather(all, from, end, from, end, 0, null)) return false;
      for (Live.Group x : s.groups) if (x.may(state, step) && (x.free || divided(from, end, x))) return true;
      return false;
    }
    /** Collects what a component has: tests that hold for a state or on an edge in it. False if it has no edge at all, or if it does not keep all promises. */
    private boolean gather(int[] list, int a, int z, int lo, int hi, int mark, Live.Group g) {
      if (s.promised != 0) { long p = 0; for (int i = a; i < z && p != s.promised; i++) p |= s.keeps[list[i] % nodes]; if (p != s.promised) return false; }
      Arrays.fill(state, 0); Arrays.fill(step, 0); boolean loop = z - a > 1;
      for (int i = a; i < z; i++) {
        int row = list[i] / nodes; long after = after(list[i]); for (int w = 0; w < state.length; w++) state[w] |= live.state(s, row, w);
        for (int e = first.get(row), stop = first.get(row + 1); e < stop; e++) {
          int to = succ.get(e); if (to >= done || g != null && !g.allows(live, s, e)) continue;
          for (long m = ways(to, after); m != 0; m &= m - 1) {
            int x = -1 - num[to * nodes + Long.numberOfTrailingZeros(m)]; if (x < lo || x >= hi || g != null && part[x - lo] != mark) continue;
            loop = true; for (int w = 0; w < step.length; w++) step[w] |= live.step(s, e, w); break;
          }
        }
      }
      return loop;
    }
  }
  /** Whether a component has a part without the edges that the group does not allow, and that part is a counterexample. */
  private boolean divided(int lo, int hi, Live.Group g) {
    if (part.length < hi - lo) part = new int[(int) Math.min(Integer.MAX_VALUE - 16, Math.max(64, (hi - lo) * 3L / 2))]; else Arrays.fill(part, 0, hi - lo, 0);
    inner.begin(); parts = 0;
    for (int i = lo; i < hi; i++) if (part[i - lo] == 0 && inner.from(all[i], lo, hi, g)) return true;
    return false;
  }
}
