package stla.spec;

import java.io.IOException;
import tlc2.tool.liveness.*;
import tlc2.util.BitVector;

/**
 * The behavior graph of one order of solution if there is a view or symmetry. TLC takes states that are alike for the same one then: the first one that it finds stands for all of them. But when it evaluates the predicates, it often has another
 * one at hand, and what they say can differ. So what is said about a step belongs to the node from which it goes, as in TLC's own graph. Nodes and steps are made as TLC makes them, from the same states and in the same order:
 * see `LiveChecker.addNextState`, and the two methods with that name in `TableauLiveChecker`.
 */
final class Alike {
  /** What is said about a state that TLC has at hand, and about the steps from it. */
  static final class Near {
    /** The tests of states; for each order of solution the nodes that the state is consistent with; the number of what is said about the step to itself. */
    final long[] state, nodes; final int self;
    /** The next states inside of the constraints: how many; for each of them its number, the state itself, the nodes, and the number of what is said about the step; and the first one in this list with the same number. */
    int n; int[] to = new int[8], step = new int[8], same = new int[8]; Object[] who = new Object[8]; long[][] next = new long[8][];
    Near(long[] state, long[] nodes, int self) { this.state = state; this.nodes = nodes; this.self = self; }
    private java.util.HashMap<Integer, Integer> seen;
    /** What the parts of the tests say about the state itself, see `Live.say`. */
    byte[] one;
    void add(int k, Object w, long[] x, int said) {
      if (n == to.length) { int m = n * 2; to = java.util.Arrays.copyOf(to, m); step = java.util.Arrays.copyOf(step, m); same = java.util.Arrays.copyOf(same, m); who = java.util.Arrays.copyOf(who, m); next = java.util.Arrays.copyOf(next, m); }
      int f = 0; if (n < 16) while (f < n && to[f] != k) f++; else { if (seen == null) { seen = new java.util.HashMap<>(); for (int i = 0; i < n; i++) seen.putIfAbsent(to[i], i); } Integer g = seen.putIfAbsent(k, n); f = g == null ? n : g; }
      to[n] = k; who[n] = w; next[n] = x; step[n] = said; same[n++] = f;
    }
  }
  /** Whoever has the states: says this about one of them, with all next states in the order of the actions. Null if something fails. */
  interface Source { Near near(Object who); }

  private final Live live; final Live.Side s; private final int each; private final int[][] ways;
  /** A node is a state with a node of the tableau; without a tableau, only a state. For each of these pairs its number, from 1 on, or 0 if TLC does not know it. For each number: the pair; where its steps stand in `succ`, 0 if they are not known; and the next one with the same
   *  state. For each state the first and the last one. The numbers are in the order in which TLC finds the nodes. */
  private final Ints number = new Ints(), owner = new Ints(), more = new Ints(), first = new Ints(), last = new Ints(); final Ints start = new Ints();
  /** How many steps a node has, then the numbers of the nodes that they lead to; and beside each step the number of what is said about it. */
  final Ints succ = new Ints(), said = new Ints();
  /** For each node what the tests of states say. */
  final Bits rows;
  /** The nodes with steps, in the order in which TLC gets them. */
  private final Ints order = new Ints();
  /** Numbers below this one are those of initial states. */
  int inits;

  Alike(Live l, Live.Side s) {
    live = l; this.s = s; each = Math.max(1, s.nodes); rows = new Bits(l.stateTests.size()); ways = new int[each][]; if (s.nodes == 0) ways[0] = new int[] {0}; else for (int i = 0; i < each; i++) ways[i] = s.ways(i);
    room(owner, 1); room(more, 1); room(start, 1); room(succ, 1); room(said, 1); owner.add(0); more.add(0); start.add(0); succ.add(0); said.add(0); inits = 1; mark();
  }
  /** Which node of the tableau it is. */
  int node(int x) { return owner.get(x) % each; }
  int nodes() { return owner.size; }

  @SuppressWarnings("serial") static final class Full extends RuntimeException { Full() { super(null, null, false, false); } }
  private void room(Ints l, long n) { if (n > Integer.MAX_VALUE - 64 || !live.take(l.needs(n))) throw new Full(); l.room(n); }
  private int find(int k, int t) { return number.get(k * each + t); }
  /** `recordNode` */
  private int record(int k, int t) {
    int x = owner.size; room(owner, x + 1L); room(more, x + 1L); room(start, x + 1L); owner.add(k * each + t); more.add(0); start.add(0); start.set(x, 0); more.set(x, 0); number.set(k * each + t, x);
    int l = last.get(k); if (l == 0) first.set(k, x); else more.set(l, x); last.set(k, x); return x;
  }
  /** An initial state, and the nodes that a behavior can begin with. False if there is no memory. */
  boolean init(int k, long nodes) { try { states(k + 1); if (!s.tableau) record(k, 0); else for (; nodes != 0; nodes &= nodes - 1) record(k, Long.numberOfTrailingZeros(nodes)); inits = owner.size; mark(); given = owner.size; return true; } catch (Full e) { return false; } }
  /** For so many states there is room. */
  private int known;
  private void states(int n) { if (n <= known) return; known = n; room(number, (long) n * each); room(first, n); room(last, n); }

  // The state that is in work: its number, and who knows the states. The steps of the nodes that are in work, one node after the other: where each step leads to, and what is said about it.
  private int me; private Source source; private int[] work = new int[64]; private int used;
  private int marked, ordered, stepped;
  /** Everything from here on can be taken back. */
  void mark() { marked = owner.size; ordered = order.size; stepped = succ.size; }
  /** Takes back everything since `mark`. */
  void undo() {
    for (int i = order.size; i-- > ordered; ) start.set(order.get(i), 0);
    for (int x = owner.size; x-- > marked; ) {
      int o = owner.get(x), k = o / each, f = first.get(k); number.set(o, 0); if (f == x) { first.set(k, 0); last.set(k, 0); continue; }
      while (more.get(f) != x) f = more.get(f);
      more.set(f, 0); last.set(k, f);
    }
    owner.size = more.size = start.size = marked; order.size = ordered; succ.size = said.size = stepped;
  }
  /** A state is done. `n` has its next states in the order in which TLC goes through its set, `states` is how many states there are. False if TLC has to do this itself. Then `undo` has to follow. */
  boolean add(int me, Near n, Source source, int states) {
    this.me = me; this.source = source; used = 0;
    try {
      states(states); if (!s.tableau) return steps(find(me, 0) == 0 ? record(me, 0) : find(me, 0), n, false);
      // Nodes that the state gets on the way are none of these: they come late.
      for (int x = first.get(me), z = last.get(me); x != 0; x = x == z ? 0 : more.get(x)) if (!steps(x, n, false)) return false;
      return true;
    } catch (Full | StackOverflowError e) { return false; }
  }
  /** Makes the steps of a node. `late`: its state was done before, or is just the one that is done. Then TLC looks at the step to itself first, and at the others in the order of the actions. */
  private boolean steps(int x, Near n, boolean late) {
    int k = owner.get(x) / each, t = owner.get(x) % each, base = used, side = s.number; long own = 0; long[] had = new long[n.n];
    if (late) for (int u : ways[t]) if ((n.nodes[side] >>> u & 1) != 0) {
      if (s.stops && (s.ends >>> u & 1) != 0) return false; // TLC ends the search here
      int y = find(k, u); boolean fresh = y == 0; if (fresh) y = record(k, u); push(y, n.self); own |= 1L << u; if (fresh && !steps(y, n, true)) return false;
    }
    for (int i = 0; i < n.n; i++) {
      int to = n.to[i], f = n.same[i]; if (f == i && to == k) had[i] = own;
      for (int u : ways[t]) {
        if (s.tableau && (n.next[i][side] >>> u & 1) == 0) continue;
        int y = find(to, u); boolean fresh = y == 0;
        // The same step twice: TLC only looks for that if it knows the node already. Without a tableau, it knows those that are done.
        if ((had[f] >>> u & 1) != 0 && (s.tableau ? !fresh : to < me)) continue;
        if (fresh) y = record(to, u); push(y, n.step[i]); had[f] |= 1L << u;
        if (s.tableau && fresh && to <= me) { Near m = source.near(n.who[i]); if (m == null || !steps(y, m, true)) return false; }
      }
    }
    if (late && used == base) return true; // TLC adds no node without steps then
    int c = (used - base) / 2; room(succ, succ.size + c + 1L); room(said, said.size + c + 1L); room(order, order.size + 1L); if (!live.take(rows.needs(x + 1L))) throw new Full(); rows.room(x + 1L);
    start.set(x, succ.size); succ.add(c); said.add(0); for (int i = base; i < used; i += 2) { succ.add(work[i]); said.add(work[i + 1]); } used = base;
    for (int w = 0; w < n.state.length; w++) rows.set(x, w * Records.WORD, Math.min(Records.WORD, live.stateTests.size() - w * Records.WORD), n.state[w]);
    order.add(x); return true;
  }
  /** A word of what the tests of states say for a node. */
  long state(int x, int w) { return rows.get(x, w * Records.WORD, Math.min(Records.WORD, live.stateTests.size() - w * Records.WORD)); }
  private void push(int y, int step) { if (used + 2 > work.length) work = java.util.Arrays.copyOf(work, used * 2); work[used++] = y; work[used++] = step; }

  /** How many states TLC's graph has: those that are done, and with a tableau those that have got a node. */
  long size(int done, int states) { long r = done; if (s.tableau) for (int k = done; k < states && k < known; k++) if (first.get(k) != 0) r++; return r; }

  // How much of this TLC's own graph has: states, nodes that it has found, and nodes with steps. And how much there was at the last check.
  private int givenStates, given = 1, givenOrder, checkedStates, checked = 1, checkedOrder;
  void check(int done) { checkedStates = done; checked = owner.size; checkedOrder = order.size; }
  /** TLC's own graph gets everything that it does not have yet. `fp`: the fingerprints of all states. */
  void give(java.util.function.IntToLongFunction fp, int done) throws IOException {
    AbstractDiskGraph g = s.checker.getDiskGraph();
    if (checkedStates > givenStates) { give(g, fp, checkedStates, checked, checkedOrder); g.recordSize(); }
    give(g, fp, done, owner.size, order.size);
  }
  private void give(AbstractDiskGraph g, java.util.function.IntToLongFunction fp, int states, int nodes, int added) throws IOException {
    if (s.tableau) { for (; given < nodes; given++) ((TableauDiskGraph) g).recordNode(fp.applyAsLong(owner.get(given) / each), owner.get(given) % each); for (; givenStates < states; givenStates++) ((TableauDiskGraph) g).setDone(fp.applyAsLong(givenStates)); }
    givenStates = states; given = nodes;
    for (; givenOrder < added; givenOrder++) {
      int x = order.get(givenOrder), a = start.get(x), c = succ.get(a); GraphNode n = g.getNode(fp.applyAsLong(owner.get(x) / each), s.tableau ? owner.get(x) % each : -1); boolean[] st = new boolean[s.state.length]; for (int i = 0; i < st.length; i++) st[i] = rows.get(x, s.state[i], 1) != 0; n.setCheckState(st);
      for (int i = 1; i <= c; i++) { int y = succ.get(a + i), o = owner.get(y); BitVector b = new BitVector(s.step.length); for (int j = 0; j < s.step.length; j++) if (live.said(said.get(a + i), s.step[j])) b.set(j); n.addTransition(fp.applyAsLong(o / each), s.tableau ? o % each : -1, s.state.length, s.step.length, b, 0, c - i + 1); }
      n.realign(); g.addNode(n);
    }
  }
}
