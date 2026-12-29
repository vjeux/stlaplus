package stla.spec;

import java.util.Arrays;

/**
 * The components of the graph of the states, found once for all orders of solution. A counterexample stays in one component of TLC's graph, where each node is a state with a node of the tableau. The states of such a component can all
 * reach each other, so they lie in one component of the graph of the states alone. So if that one does not have what a case needs, with all its states and steps, then no part of it does. This is the answer for most cases. If a component
 * could be enough, it counts with which nodes of the tableau a behavior can get to its states. If it still could, {@link Cycle} looks at the case itself, with all pairs of a state and a node.
 *
 * The design follows blood-tla (https://github.com/BeLazy167/blood-tla), Copyright (c) 2026 BeLazy167, MIT license, see spec/LICENSE-blood-tla: the components of the graph of the states are found once for all cases, without pairs of a
 * state and a node of the tableau.
 */
final class Loops {
  private final Live live; private final Records graph; private final int done, each;
  /** For each state 0 as long as nobody has seen it, and a number from 1 on while it is on the stack; then -1 less its kind (see `alone`) if it is a component of its own, else the number of its component from SEVERAL on. */
  private final int[] num; private static final int SEVERAL = Integer.MIN_VALUE;
  /** The states of all components with more than one state, one component behind the other, and where each of them begins. */
  private int[] states = new int[256], first = new int[16]; private int many, size;

  /** All of this for the states that are done. Those that are not have no steps, so they are in no component. */
  Loops(Live l) {
    live = l; graph = l.graph; each = graph.each; done = l.upto(); if (done >= 1 << 30) throw new OutOfMemoryError(); words = graph.nodes + graph.states + graph.steps; alone = new long[64 * (words + 1)]; any = new long[graph.steps]; Arrays.fill(any, -1); num = new int[done]; for (int r = 0; r < done && r < l.inits; r++) if (num[r] == 0) from(r); first[many] = size; kinds();
  }
  /** Tarjan's search. For each state in work: the piece with its record, the next step, the end of its steps, and the lowest number that it can reach. */
  private int[] open = new int[256], key = new int[64], edge = new int[64], stop = new int[64], low = new int[64]; private long[][] in = new long[64][]; private int opened, count;
  private void from(int root) {
    int deep = 0; int[] n = num; push(root, deep++);
    while (deep > 0) {
      int d = deep - 1, k = key[d], e = edge[d], z = stop[d], l = low[d], next = -1; long[] r = in[d];
      while (e < z) { int to = (int) r[e]; e += each; if (to >= done) continue; int x = n[to]; if (x == 0) { next = to; break; } if (x > 0 && x < l) l = x; }
      if (next >= 0) { edge[d] = e; low[d] = l; push(next, deep++); continue; }
      deep = d; if (l == n[k]) component(k); else if (l < low[d - 1]) low[d - 1] = l;
    }
  }
  private void push(int k, int d) {
    if (d == key.length) { key = Arrays.copyOf(key, d * 2); edge = Arrays.copyOf(edge, d * 2); stop = Arrays.copyOf(stop, d * 2); low = Arrays.copyOf(low, d * 2); in = Arrays.copyOf(in, d * 2); } if (opened == open.length) open = Arrays.copyOf(open, opened * 2);
    num[k] = low[d] = ++count; open[opened++] = k; key[d] = k; long p = graph.at(k); long[] r = in[d] = graph.part(p); int a = (int) p + 1; edge[d] = a; stop[d] = a + (int) r[a - 1];
  }
  private void component(int k) {
    if (open[opened - 1] == k) { opened--; num[k] = -1; return; }
    if (many + 1 >= first.length) first = Arrays.copyOf(first, first.length * 2); first[many] = size; int mark = SEVERAL + many++;
    for (int x; ; ) { x = open[--opened]; num[x] = mark; if (size == states.length) states = Arrays.copyOf(states, size * 2); states[size++] = x; if (x == k) return; }
  }

  /** What a state alone says: which nodes it goes with, its own tests, and those of the step to itself, the only one that stays there. Most of them say the same as others, so each of these kinds stands here once, with `words` words. */
  private long[] alone; private final int words; private int kinds; private int[] table = new int[256];
  /** For all states that are alone, in the order in which they stand in memory. */
  private void kinds() {
    for (int k = 0; k < done; k++) if (num[k] == -1) { long p = graph.at(k); long[] r = graph.part(p); int z = (int) p + 1; live.settle(k, r, z + (int) r[z - 1]); } live.settled();
    int last = 0, other = 0; for (int k = 0; k < done; k++) {
      if (num[k] != -1) continue; int a = kinds * words, i = a; if (a + words > alone.length) alone = Arrays.copyOf(alone, (int) Math.min(Integer.MAX_VALUE - 16, Math.max(a + words, alone.length * 2L)));
      long p = graph.at(k); long[] l = alone, r = graph.part(p); int z = (int) p + 1; z += (int) r[z - 1];
      for (int w = 0; w < graph.nodes; w++) l[i++] = graph.node(k, w); for (int w = 0; w < graph.states; w++) l[i++] = r[z + each + w]; for (int w = 0; w < graph.steps; w++) l[i++] = graph.step(r, z, w);
      if (kinds > 0) { if (!same(last, a)) { int x = last; last = other; other = x; if (!same(last, a)) last = kind(a); } } else kind(a);
      num[k] = -1 - last;
    }
  }
  private boolean same(int x, int a) { for (int j = 0, b = x * words; j < words; j++) if (alone[b + j] != alone[a + j]) return false; return true; }
  /** The number of the kind that stands at `a`, behind all others. */
  private int kind(int a) {
    int q = place(a); for (int x; (x = table[q]) != 0; q = q + 1 & table.length - 1) if (same(x - 1, a)) return x - 1;
    table[q] = ++kinds; if (kinds * 2 > table.length) { table = new int[table.length * 2]; for (int x = 0; x < kinds; x++) { q = place(x * words); while (table[q] != 0) q = q + 1 & table.length - 1; table[q] = x + 1; } } return kinds - 1;
  }
  private int place(int a) { long h = 0; for (int j = a; j < a + words; j++) h = (h ^ alone[j]) * 0x9e3779b97f4a7c15L; return (int) (h >>> 32) & table.length - 1; }

  /** For each order of solution whether some component could be enough for one of its cases. */
  boolean[] may() {
    Live.Side[] sides = live.sides; boolean[] r = new boolean[sides.length], maybe = new boolean[sides.length]; for (Live.Side s : sides) maybe[s.number] = s.nodes > 0 || !s.tableau; look(maybe);
    for (Live.Side s : sides) if (s.nodes == 0 || s.wide != null) r[s.number] = maybe[s.number];
    // Once more with the nodes that a behavior can have in each state, for all orders of solution at once whose nodes stand in the same word.
    for (int w = 0; w < graph.nodes; w++) {
      boolean[] some = new boolean[sides.length]; long all = 0; for (Live.Side s : sides) if (maybe[s.number] && s.nodes > 0 && s.wide == null && s.word == w) { some[s.number] = true; all |= s.all << s.shift; }
      if (all == 0) continue; reach(w, all); look(some); has = null; for (int k = 0; k < r.length; k++) r[k] |= some[k];
    }
    for (boolean b : r) if (b) { steps(); break; }
    return r;
  }
  /** For each state the nodes that a behavior can have there, for the orders of solution in work. They stand where they stand in the word about the state. Null as long as nobody knows. */
  private long[] has;
  /** The nodes that go with a state, but only those in which a behavior can stay. For a large tableau see `Wide.mark`. */
  private long nodes(Live.Side s, int k) { return s.wide != null ? s.wide.mark(graph, k) : (has == null ? graph.node(k, s.word) : has[k]) >>> s.shift & s.loops; }
  /** From the initial states on, each state hands on what can come after its nodes, as far as the next states are consistent with it. Only for the nodes in `all`. */
  long[] reach(int w, long all) {
    after = new long[64]; for (Live.Side s : live.sides) if (s.word == w && s.nodes > 0 && s.wide == null) for (int i = 0; i < s.nodes; i++) after[s.shift + i] = s.next[i] << s.shift;
    has = new long[done]; given = new long[done]; todo = 0; for (int k = 0; k < done && k < live.inits; k++) has[k] = live.begins(k, w) & all;
    // The states have their numbers in the order in which they were found, and stand in memory like that. So it is fastest to go through all of them, forwards and backwards, and most of it is done then. The rest one by one.
    boolean more = true; for (int turn = 0; more && turn < TURNS; turn++) { more = false; if ((turn & 1) == 0) for (int k = 0; k < done; k++) more |= give(k, w, k); else for (int k = done; k-- > 0; ) more |= give(k, w, -1 - k); }
    if (more) for (int k = 0; k < done; k++) if (has[k] != given[k]) wait(k); while (todo > 0) give(line[--todo], w, NOBODY);
    given = null; line = null; return has;
  }
  private static final int TURNS = Integer.getInteger("stla.compile.turns", 4), NOBODY = Integer.MIN_VALUE;
  /** What can come after each node; for each state what it has handed on already; and the states that have to do it again. */
  private long[] after, given; private int[] line; private int todo;
  private void wait(int k) { if (line == null) line = new int[1024]; if (todo == line.length) line = Arrays.copyOf(line, todo * 2); line[todo++] = k; }
  /** A state hands on what it has got since the last time. Answers whether one that has had its turn got something new: `turn` is `k` if all up to `k` have had it, -1 - `k` if all from `k` on have, and for NOBODY such a state has to wait in line. */
  private boolean give(int k, int w, int turn) {
    long m = has[k] & ~given[k]; if (m == 0) return false; given[k] |= m; long next = 0; for (; m != 0; m &= m - 1) next |= after[Long.numberOfTrailingZeros(m)]; if (next == 0) return false;
    boolean r = false; long p = graph.at(k); long[] l = graph.part(p); int e = (int) p + 1;
    for (int z = e + (int) l[e - 1]; e <= z; e += each) {
      int to = (int) l[e]; if (to >= done) continue; long had = has[to], add = next & ~had & graph.node(to, w); if (add == 0) continue;
      if (turn == NOBODY) { if (had == given[to]) wait(to); } else r |= turn >= 0 ? to <= k : to >= k; has[to] = had | add;
    }
    return r;
  }
  /** `-Dstla.compile.seen=N`, for tests: another power of 2, so that different ones meet often. */
  static final int SEEN = Integer.getInteger("stla.compile.seen", 1024);
  /** Of these orders of solution, only those stay for which a component could be enough. */
  private void look(boolean[] r) {
    int left = 0; Live.Side[] open = new Live.Side[r.length]; for (Live.Side s : live.sides) if (r[s.number]) { open[left++] = s; r[s.number] = false; }
    long[] state = new long[graph.states], step = new long[graph.steps];
    // First the states alone, each kind once; with the nodes that a behavior can have there, each of these with each kind. The last ones that were looked at are written down, that is enough for most.
    long[] seen = new long[SEEN]; int[] with = new int[SEEN];
    for (int k = 0, n = has == null ? kinds : done; k < n && left > 0; k++) {
      int x = k; if (has != null) { x = -1 - num[k]; if (x < 0 || x >= kinds) continue; long m = has[k]; int q = (int) ((m + x) * 0x9e3779b97f4a7c15L >>> 32) & SEEN - 1; if (seen[q] == m && with[q] == x + 1) continue; seen[q] = m; with[q] = x + 1; }
      int a = x * words + graph.nodes; System.arraycopy(alone, a, state, 0, state.length); System.arraycopy(alone, a + state.length, step, 0, step.length);
      for (int i = 0; i < left; i++) { Live.Side s = open[i]; if (s.nodes > 0) { long c = s.wide != null ? s.wide.mark(alone, x * words + s.wide.word) : (has == null ? alone[x * words + s.word] : has[k]) >>> s.shift & s.loops; if (c == 0 || !s.keeps(c)) continue; } if (enough(s, state, step)) { r[s.number] = true; open[i--] = open[--left]; } }
    }
    for (int c = 0; c < many && left > 0; c++) for (int i = 0; i < left; i++) if (may(open[i], c, state, step)) { r[open[i].number] = true; open[i--] = open[--left]; }
  }
  /** What the tests say about the steps inside of a component is known from here on. {@link Cycle} only looks at those of a component that was looked at here, and at the steps from a state to itself. */
  private final java.util.BitSet known = new java.util.BitSet();
  private void steps(int c) {
    if (known.get(c)) return; known.set(c); int mark = SEVERAL + c;
    for (int i = first[c]; i < first[c + 1]; i++) { int k = states[i]; long p = graph.at(k); long[] r = graph.part(p); int e = (int) p + 1; for (int z = e + (int) r[e - 1]; e <= z; e += each) { int to = (int) r[e]; if (to < done && num[to] == mark) live.settle(k, r, e); } } live.settled();
  }
  /** All of them, before {@link Cycle} looks. */ private void steps() { for (int c = 0; c < many; c++) steps(c); }
  private static boolean enough(Live.Side s, long[] state, long[] step) { return s.may(state, step); }
  /** As if all tests of steps would hold somewhere. */ private final long[] any;
  /**
   * What all states of a component have together, and all steps between them; only those states count that go with a node of the tableau in which a behavior can stay. What the states say is there already, and what the steps say has to be worked out, see `settle`. So the states come first: if no step
   * could help them, nobody looks at the steps. In one model with 25 million states and <>P that was so for all of them, and 169 million steps were tested for nothing.
   *
   * The design follows blood-tla (https://github.com/BeLazy167/blood-tla), Copyright (c) 2026 BeLazy167, MIT license, see spec/LICENSE-blood-tla: whether a step is one of an action is worked out only where the check needs it (docs/engine.md, "Errors come at TLC's time").
   */
  private boolean may(Live.Side s, int c, long[] state, long[] step) {
    Arrays.fill(state, 0); Arrays.fill(step, 0); long kept = 0; int mark = SEVERAL + c;
    for (int i = first[c]; i < first[c + 1]; i++) {
      int k = states[i]; if (s.nodes > 0) { long m = nodes(s, k); if (m == 0) continue; kept |= m; } if (state.length == 0) continue; long p = graph.at(k); long[] r = graph.part(p); int z = (int) p + 1 + (int) r[(int) p];
      for (int w = 0; w < state.length; w++) state[w] |= r[z + each + w];
    }
    boolean no = s.nodes > 0 && (kept == 0 || !s.keeps(kept)) || !enough(s, state, any); if (no && Run.MACHINE != 2) return false; steps(c);
    for (int i = first[c]; i < first[c + 1]; i++) {
      int k = states[i]; if (s.nodes > 0 && nodes(s, k) == 0) continue; long p = graph.at(k); long[] r = graph.part(p); int e = (int) p + 1, z = e + (int) r[e - 1];
      for (; e <= z; e += each) { int to = (int) r[e]; if (to >= done || num[to] != mark || s.nodes > 0 && nodes(s, to) == 0) continue; for (int w = 0; w < step.length; w++) step[w] |= graph.step(r, e, w); }
    }
    boolean yes = (s.nodes == 0 || kept != 0 && s.keeps(kept)) && enough(s, state, step); if (no && yes) throw new IllegalStateException("a component is enough, although its states are not"); return yes;
  }
}
