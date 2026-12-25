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
  private final Live live; private final Live.Side s; private final Ints succ, start;
  /** How many states there are, or nodes of a graph that has them one by one; of these, only those with steps count. And how many nodes of the tableau belong to each: only one in the second case. */
  private final int done, nodes; private final Alike alike; private final boolean tableau;
  /** 0 for a node that nobody has seen; its number, from 1 on, while it is on the stack; -1 - its place in `all` when its component is complete. */
  private int[] num;
  /** The nodes of all complete components, one component behind the other. */
  private int[] all = new int[256]; private int end;
  /** The same as `num` for the search inside of a component, by the place in `all`: numbers on the stack, and below 0 a number for each complete part. */
  private int[] part = new int[0]; private int parts;
  private final Search outer, inner;

  Cycle(Live l, Live.Side s, Alike a) { live = l; this.s = s; alike = a; done = a == null ? l.done : a.nodes(); tableau = a == null && s.nodes > 0; nodes = tableau ? s.nodes : 1; succ = a == null ? l.succ : a.succ; start = a == null ? l.start : a.start; outer = new Search(); inner = new Search(); }

  /** Whether there is one in the graph of the states that are done. */
  boolean bad() {
    if (s.tableau && s.nodes == 0) return false;
    if ((long) done * nodes > Integer.MAX_VALUE - 16) throw new OutOfMemoryError();
    num = new int[done * nodes];
    if (alike != null) { for (int x = 1; x < alike.inits; x++) if (has(x) && num[x] == 0 && outer.from(x, 0, 0, null)) return true; return false; }
    for (int r = 0; r < done && r < live.inits; r++) for (long m = tableau ? live.begins(s, r) : 1; m != 0; m &= m - 1) { int k = r * nodes + Long.numberOfTrailingZeros(m); if (num[k] == 0 && outer.from(k, 0, 0, null)) return true; }
    return false;
  }
  /** Where the steps of a state end. They begin behind `start`. */
  private int last(int row) { int a = start.get(row); return a + succ.get(a); }
  /** The nodes of the tableau that can come after the one of `k`, as bits. */
  private long after(int k) { return tableau ? s.next[k % nodes] : 1; }
  private long ways(int to, long after) { return tableau ? live.consistent(s, to) & after : 1; }
  /** Whether a state or node is in the graph, with its steps. */
  private boolean has(int to) { return alike == null ? to < done : start.get(to) != 0; }
  long step(int e, int w) { return alike == null ? live.step(e, w) : live.about(alike.said.get(e), w); }
  private long state(int row, int w) { return alike == null ? live.state(row, w) : alike.rows.get(row, w * 64, Math.min(64, live.stateTests.size() - w * 64)); }

  /** Tarjan's search: in the whole graph, or with a group of models among the nodes from `lo` to `hi` of `all`, which are one component, and only along edges that satisfy the <>[] of the group. */
  private final class Search {
    /** The nodes that have no component yet, and those in work: the next edge, the ways of the tableau that are left for it, and the lowest number that can be reached. */
    private int[] open = new int[256], key = new int[64], edge = new int[64], low = new int[64]; private long[] left = new long[64]; private int opened, deep, count;
    private final long[] state = new long[live.stateWords], step = new long[live.stepWords];
    void begin() { count = 0; }

    /** Goes on from one node. Answers whether it has found a counterexample. */
    boolean from(int root, int lo, int hi, Live.Group g) {
      int[] n = g == null ? num : part; opened = deep = 0; push(root, n, g == null ? root : -1 - num[root] - lo);
      while (deep > 0) {
        int d = deep - 1, k = key[d], e = edge[d], stop = last(k / nodes), l = low[d], next = -1, at = 0; long m = left[d], after = after(k);
        while (true) {
          if (m == 0) { if (++e > stop) break; int to = succ.get(e); if (has(to) && (g == null || g.allows(Cycle.this, e))) m = ways(to, after); continue; }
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
      n[at] = ++count; open[opened++] = k; key[deep] = k; edge[deep] = start.get(k / nodes); low[deep] = count; left[deep++] = 0;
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
      if (s.promised != 0) { long p = 0; for (int i = a; i < z && p != s.promised; i++) p |= s.keeps[alike == null ? list[i] % nodes : alike.node(list[i])]; if (p != s.promised) return false; }
      Arrays.fill(state, 0); Arrays.fill(step, 0); boolean loop = z - a > 1;
      for (int i = a; i < z; i++) {
        int row = list[i] / nodes; long after = after(list[i]); for (int w = 0; w < state.length; w++) state[w] |= state(row, w);
        for (int e = start.get(row) + 1, stop = last(row); e <= stop; e++) {
          int to = succ.get(e); if (!has(to) || g != null && !g.allows(Cycle.this, e)) continue;
          for (long m = ways(to, after); m != 0; m &= m - 1) {
            int x = -1 - num[to * nodes + Long.numberOfTrailingZeros(m)]; if (x < lo || x >= hi || g != null && part[x - lo] != mark) continue;
            loop = true; for (int w = 0; w < step.length; w++) step[w] |= step(e, w); break;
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
