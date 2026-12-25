package stla.spec;

import java.io.IOException;
import java.util.*;
import java.util.List;
import java.util.function.Supplier;
import tlc2.TLC;
import tlc2.TLCGlobals;
import tlc2.output.*;
import tlc2.tool.*;
import tlc2.tool.impl.Tool;
import tlc2.tool.liveness.*;
import tlc2.util.BitVector;
import tlc2.util.SetOfStates;
import tlc2.util.statistics.IBucketStatistics;

/**
 * Temporal properties while the {@link Store} searches. TLC keeps a behavior graph on the disk: for each state its next states, and what the predicates in the properties and in the fairness say
 * about the state and about each step. Here the same is kept as numbers of rows and bits, and the predicates are code. At the points where TLC checks, {@link Cycle} looks for a counterexample. If there is none,
 * that is all, and the messages are TLC's. If there is one, or if anything is not certain, the store hands over everything, and TLC's own graph gets the same nodes and edges, in the same order,
 * as if TLC had done all states itself. Then TLC finds and prints its own counterexample.
 *
 * TLC evaluates the predicates of a state again and again, and with a tableau also its steps. So all of this is only done if nobody can notice how often something is evaluated: see {@link Pure}.
 */
final class Live implements ILiveCheck {
  /** Kinds of tests: whether a state is consistent with a node of the tableau; `checkState`, what a state says; `checkAction`, what a step says. */
  static final int NODE = 0, STATE = 1, STEP = 2;
  /** For tests: when its own check has found nothing, the store hands over everything, and TLC checks once more. */
  private static final boolean PROVE = Boolean.getBoolean("stla.compile.prove");

  final LiveCheck tlc; final Tool tool; final Side[] sides; private final boolean possible;

  /** One order of solution. */
  static final class Side {
    final OrderOfSolution o; final ILiveChecker checker; final int number;
    /** Nodes of the tableau, 0 without one; tests of states and steps, and how many words they take. */
    final int nodes, states, steps, stateWords, stepWords;
    /** For each node of the tableau those that can come next, and the promises that it keeps. The nodes that a behavior can start with, and all promises. */
    final long[] next, keeps; final long start, promised;
    /** Whether TLC ends the search as soon as a behavior has reached a node after which everything is allowed; those nodes. */
    final boolean stops; final long ends;
    final Group[] groups;
    /** Where its bits stand in the record of a state and of a step. */
    int nodeAt, stateAt, reachAt, stepAt;
    /** How many nodes it had when it was checked last. */
    long last = 1;
    Side(ILiveChecker c, int number) {
      checker = c; o = c.getSolution(); this.number = number; TBGraph g = o.getTableau(); nodes = g == null ? 0 : g.size(); states = o.getCheckState().length; steps = o.getCheckAction().length; stateWords = states + 63 >> 6; stepWords = steps + 63 >> 6;
      int p = Parts.promises(o); promised = p == 0 ? 0 : -1L >>> 64 - Math.min(p, 64); next = new long[nodes]; keeps = new long[nodes]; start = nodes == 0 ? 0 : -1L >>> 64 - Math.min(64, Math.max(1, g.getInitCnt())); long e = 0;
      if (small()) for (int i = 0; i < nodes; i++) {
        TBGraphNode n = g.getNode(i); for (int j = 0; j < n.nextSize(); j++) next[i] |= 1L << n.nextAt(j).getIndex();
        for (int j = 0; j < p; j++) if (Parts.fulfills(o, j, n)) keeps[i] |= 1L << j; if (n.isAccepting()) e |= 1L << i;
      }
      ends = e; stops = nodes > 0 && o.hasEmptyPEM() && e != 0;
      Map<List<Long>, List<int[][]>> m = new LinkedHashMap<>();
      for (PossibleErrorModel x : o.getPems()) { int[][] k = Parts.model(x); List<Long> l = new ArrayList<>(); for (long w : words(k[0], stepWords)) l.add(w); m.computeIfAbsent(l, y -> new ArrayList<>()).add(k); }
      groups = new Group[m.size()]; int i = 0; for (Map.Entry<List<Long>, List<int[][]>> x : m.entrySet()) { long[] all = new long[stepWords]; for (int j = 0; j < all.length; j++) all[j] = x.getKey().get(j); groups[i++] = new Group(all, x.getValue(), stateWords, stepWords); }
    }
    /** The order of the ways out of a node of the tableau matters for TLC's files. */
    int[] ways(int t) { TBGraphNode n = o.getTableau().getNode(t); int[] r = new int[n.nextSize()]; for (int i = 0; i < r.length; i++) r[i] = n.nextAt(i).getIndex(); return r; }
    boolean small() { return nodes <= 64 && Parts.promises(o) <= 64 && (nodes == 0 || o.getTableau().getInitCnt() > 0); }
  }
  private static long[] words(int[] l, int n) { long[] r = new long[n]; for (int i : l) r[i >> 6] |= 1L << (i & 63); return r; }

  /** Possible error models with the same <>[]. */
  static final class Group {
    /** The tests of steps that have to hold on every edge; for each model those that have to hold on one, and for one state. */
    private final long[] all; private final long[][] state, step; final boolean free;
    Group(long[] all, List<int[][]> models, int stateWords, int stepWords) { this.all = all; state = new long[models.size()][]; step = new long[state.length][]; boolean f = true; for (long x : all) f &= x == 0; free = f; for (int i = 0; i < state.length; i++) { state[i] = words(models.get(i)[1], stateWords); step[i] = words(models.get(i)[2], stepWords); } }
    boolean allows(Live l, Side s, int edge) { for (int w = 0; w < all.length; w++) if (all[w] != 0 && (all[w] & ~l.step(s, edge, w)) != 0) return false; return true; }
    /** Whether a component with these tests, each of which holds somewhere in it, can satisfy a model. Without a <>[] it does then. */
    boolean may(long[] st, long[] sp) {
      if (!within(all, sp)) return false;
      for (int i = 0; i < state.length; i++) if (within(state[i], st) && within(step[i], sp)) return true;
      return false;
    }
    private static boolean within(long[] a, long[] b) { for (int i = 0; i < a.length; i++) if ((a[i] & ~b[i]) != 0) return false; return true; }
  }

  Live(LiveCheck l, Tool t) {
    tlc = l; tool = t; sides = new Side[l.getNumChecker()]; for (int i = 0; i < sides.length; i++) sides[i] = new Side(l.getChecker(i), i);
    possible = plan();
  }
  /** Whether this can be done here at all. */
  boolean possible() { return possible; }
  /** For each side its tests, by kind and number: all parts of a test have to hold, from the first one on. */
  Parts[][][][] tests;
  private boolean plan() {
    tests = new Parts[sides.length][3][][]; Pure p = new Pure(tool); int at = 2, width = 0;
    for (Side s : sides) {
      if (!s.small()) return false;
      Parts[][] l = new Parts[s.nodes][]; for (int i = 0; i < l.length; i++) { LiveExprNode[] x = Parts.tests(s.o.getTableau().getNode(i)); l[i] = new Parts[x.length]; for (int j = 0; j < x.length; j++) l[i][j] = Parts.of(x[j]); }
      tests[s.number][NODE] = l; tests[s.number][STATE] = one(s.o.getCheckState()); tests[s.number][STEP] = one(s.o.getCheckAction());
      for (Parts[][] x : tests[s.number]) for (Parts[] y : x) for (Parts z : y) if (z == null || !pure(z, p)) return false;
      s.nodeAt = at; at += s.nodes; s.stateAt = at; at += s.states; s.reachAt = at; if (s.stops) at += s.nodes; s.stepAt = width; width += s.steps;
    }
    rows = new Bits(at); steps = new Bits(width);
    // With a tableau, TLC makes the steps of a state again when it gets another node later.
    for (Action a : tool.getActions()) if (!p.of(a.pred) || !p.all(a.con)) return false;
    for (tla2sany.semantic.ExprNode e : tool.getModelConstraints()) if (!p.of(e)) return false;
    for (tla2sany.semantic.ExprNode e : tool.getActionConstraints()) if (!p.of(e)) return false;
    return true;
  }
  private static Parts[][] one(LiveExprNode[] l) { Parts[][] r = new Parts[l.length][]; for (int i = 0; i < r.length; i++) r[i] = new Parts[] {Parts.of(l[i])}; return r; }
  private static boolean pure(Parts x, Pure p) { for (Parts y : x.of) if (!pure(y, p)) return false; return p.of(x.body) && p.of(x.sub) && (x.con == null || p.all(x.con)); }

  // ---------------------------------------------------------------- the graph

  /** For each state that is done where its next states begin, and one more; the next states, by their numbers, each once, in the order in which TLC finds them. The state itself is one of them, the last one if no
   *  action leads to it. */
  final Ints first = new Ints(), succ = new Ints();
  /** For each state: whether it is known how it stands to the nodes of the tableaux, and whether an action leads from it to itself; then the bits of the sides. For each step: the tests of steps. */
  Bits rows, steps; private static final int KNOWN = 0, OWN = 1;
  /** States that are initial ones. */
  int[] inits;
  /** How many states are in the graph. TLC did the first `from` of them itself, so its own graph has them, too. */
  volatile int done; private int from;
  /** What the search has. TLC does everything as long as this is null. */
  volatile States states;

  long consistent(Side s, int k) { return rows.get(k, s.nodeAt, s.nodes); }
  long state(Side s, int k, int word) { return rows.get(k, s.stateAt + word * 64, Math.min(64, s.states - word * 64)); }
  long step(Side s, int edge, int word) { return steps.get(edge, s.stepAt + word * 64, Math.min(64, s.steps - word * 64)); }

  /** Begins with the states of `s`: TLC has done `from` of them. They have to be added again. */
  void enter(States s, int[] inits, int from) { this.inits = inits; this.from = from; places = placesAtStart = s.host().places(); first.room(1); first.add(0); states = s; }

  /** The next states of the present state. */
  int[] list = new int[16]; int n;
  private long[] marks = new long[64]; private int round;
  /** The next one is another state. */
  void begin() { n = 0; closed = false; if (++round == 0) { Arrays.fill(marks, 0); round = 1; } }
  /** TLC finds a next state that is inside of the constraints. */
  void saw(int k) {
    if (n * 2 >= marks.length) { marks = new long[marks.length * 2]; for (int i = 0; i < n; i++) mark(list[i]); }
    if (!mark(k)) return;
    if (n == list.length) list = Arrays.copyOf(list, n * 2);
    list[n++] = k;
  }
  private boolean mark(int k) { long x = (long) round << 32 | k; int m = marks.length - 1, q = k * 0x9e3779b9 >>> 7 & m; while (marks[q] >>> 32 == (round & 0xffffffffL)) { if (marks[q] == x) return false; q = q + 1 & m; } marks[q] = x; return true; }

  /**
   * The present state is done, it is number `me`. This puts its next states into the graph, but it only counts after `added`: first, somebody has to say with `tell` what the tests of states say about it, those of steps about each step,
   * and those of nodes about each next state that is not `known` yet. False if there is no memory for it.
   */
  boolean add(int me) {
    if (!closed) { int k = n; saw(me); own = n == k; closed = true; } succ.size = first.get(done); long need = first.needs(1) + succ.needs(n) + steps.needs((long) succ.size + n) + rows.needs(states.count());
    if ((long) succ.size + n > Integer.MAX_VALUE - 64 || !states.take(need)) return false;
    first.room(1); succ.room(n); steps.room((long) succ.size + n); rows.room(states.count()); at = succ.size; for (int i = 0; i < n; i++) succ.add(list[i]);
    return true;
  }
  /** Makes room for what is known about the states that are there. */
  boolean room() { if (!states.take(rows.needs(states.count()))) return false; rows.room(states.count()); return true; }
  private boolean own, closed; private int at;
  /** How many next states TLC has found so far, without the state itself if no action leads to it. */
  int found() { return closed && !own ? n - 1 : n; }
  boolean own() { return own; }
  boolean known(int k) { return rows.get(k, KNOWN, 1) != 0; }
  void know(int k) { rows.set(k, KNOWN, 1, 1); }
  /** What `size` tests of a side say, from number `test` on: about the state `x`, or for steps about the one to number `x` of the list. */
  void tell(Side s, int kind, int test, int size, int x, long bits) { if (kind == STEP) steps.set(at + x, s.stepAt + test, size, bits); else rows.set(x, (kind == NODE ? s.nodeAt : s.stateAt) + test, size, bits); }
  /** All of this has been said. False if TLC ends the search here, because a behavior has come to a point from which on nothing matters. */
  boolean added(int me) {
    if (me != done) throw new IllegalStateException("a state out of turn");
    if (own) rows.set(me, OWN, 1, 1);
    first.add(succ.size);
    for (Side s : sides) if (s.stops && !reach(s, me)) return false;
    done = me + 1; if (me >= from) places = more(n, own, places); return true;
  }

  /** TLC's `SetOfStates` for the next states of a state: how many places it has in the end, if it begins with `m` times 16. The state itself comes last, also if it is there already. */
  private static int grown(int n, boolean own, int m) { int l = m * 16, t = l / 2; for (int i = 0; i < n; i++) if (i >= t) { l = (int) Math.min(2L * l + 1, Integer.MAX_VALUE); t = l / 2; } if (own && n >= t) l = (int) Math.min(2L * l + 1, Integer.MAX_VALUE); return l; }
  private static int more(int n, boolean own, int m) { return grown(n, own, m) > m * 16 ? m + 1 : m; }
  private int places, placesAtStart;
  int places() { return places; }
  /** The order in which TLC goes through this set. */
  static int[] order(long[] fp, int n, boolean own, int m) {
    int l = m * 16, t = l / 2; int[] p = new int[l];
    for (int i = 0; i < n || own && i == n; i++) {
      if (i >= t) { int[] o = p; l = (int) Math.min(2L * l + 1, Integer.MAX_VALUE); t = l / 2; p = new int[l]; for (int x : o) if (x != 0) place(p, fp[x - 1], x); }
      if (i < n) place(p, fp[i], i + 1);
    }
    int[] r = new int[n]; int k = 0; for (int x : p) if (x != 0) r[k++] = x - 1;
    return r;
  }
  private static void place(int[] p, long fp, int x) { int q = ((int) fp & 0x7FFFFFFF) % p.length; while (p[q] != 0) q = (q + 1) % p.length; p[q] = x; }

  /**
   * With a tableau, a state can get a node after it was done, and TLC adds that node at once. When it finds that everything is allowed from there on, it prints a counterexample and ends the search. So here the
   * nodes that a behavior can reach are kept for each state, for the orders of solution where that can happen.
   */
  private long[] todo = new long[64]; private int[] where = new int[64]; private int open;
  private boolean reach(Side s, int me) {
    open = 0; long mine = rows.get(me, s.reachAt, s.nodes); // for an initial state: see `start`
    around(s, me, mine, me);
    while (open > 0) { open--; int k = where[open]; long m = todo[open], in = consistent(s, k) & s.ends; for (long x = m; x != 0; x &= x - 1) if ((s.next[Long.numberOfTrailingZeros(x)] & in) != 0) return false; around(s, k, m, me); }
    return true;
  }
  private void around(Side s, int k, long nodes, int me) {
    long next = 0; for (long x = nodes; x != 0; x &= x - 1) next |= s.next[Long.numberOfTrailingZeros(x)]; if (next == 0) return;
    for (int e = first.get(k), stop = first.get(k + 1); e < stop; e++) {
      int to = succ.get(e); long add = consistent(s, to) & next & ~rows.get(to, s.reachAt, s.nodes); if (add == 0) continue;
      rows.set(to, s.reachAt, s.nodes, add); if (to > me) continue;
      if (open == where.length) { where = Arrays.copyOf(where, open * 2); todo = Arrays.copyOf(todo, open * 2); } where[open] = to; todo[open++] = add;
    }
  }
  /** The nodes that the initial states have from the start. It has to be known how they stand to all nodes. */
  void start() { for (Side s : sides) if (s.stops) for (int k : inits) rows.set(k, s.reachAt, s.nodes, consistent(s, k) & s.start); }

  // ---------------------------------------------------------------- to TLC

  /** TLC's own graph gets all states that are done, in the order and with the edges in the order that it would have. From then on TLC goes on alone. */
  void give(long[] fp) throws IOException {
    int m = placesAtStart;
    for (int k = from; k < done; k++) {
      int a = first.get(k), n = first.get(k + 1) - a; boolean own = rows.get(k, OWN, 1) != 0; long[] f = new long[n]; for (int i = 0; i < n; i++) f[i] = fp[succ.get(a + i)];
      int[] o = order(f, n, own, m); m = more(n, own, m);
      for (Side s : sides) if (s.nodes == 0) plain(s, fp, k, a, o); else tableau(s, fp, k, a, o);
      if (k + 1 == checked) for (Side s : sides) s.checker.getDiskGraph().recordSize();
    }
    states.host().places(m); states = null; Run.count("gave" + (done > from ? " " + (done - from) + " states" : " nothing"));
  }
  private static boolean[] tests(Bits b, int record, int at, int n) { boolean[] r = new boolean[n]; for (int i = 0; i < n; i++) r[i] = b.get(record, at + i, 1) != 0; return r; }
  private BitVector edge(Side s, int e) { BitVector r = new BitVector(s.steps); for (int i = 0; i < s.steps; i++) if (steps.get(e, s.stepAt + i, 1) != 0) r.set(i); return r; }
  /** `LiveChecker.addNextState` */
  private void plain(Side s, long[] fp, int k, int a, int[] o) throws IOException {
    DiskGraph g = (DiskGraph) s.checker.getDiskGraph(); GraphNode x = g.getNode(fp[k]); x.setCheckState(tests(rows, k, s.stateAt, s.states)); int left = o.length;
    for (int i : o) { long f = fp[succ.get(a + i)]; if (g.getPtr(f) == -1 || !x.transExists(f, -1)) x.addTransition(f, -1, s.states, s.steps, edge(s, a + i), 0, left); left--; }
    x.realign(); g.addNode(x);
  }
  /** `TableauLiveChecker.addNextState`: what TLC does when it has done a state. */
  private void tableau(Side s, long[] fp, int k, int a, int[] o) throws IOException {
    TableauDiskGraph g = (TableauDiskGraph) s.checker.getDiskGraph(); int[] nodes = g.getNodesByLoc(g.setDone(fp[k])); if (nodes == null) return;
    boolean[] st = tests(rows, k, s.stateAt, s.states); int each = g.getElemLength(), left = nodes.length / each * o.length;
    for (int j = 2; j < nodes.length; j += each) {
      int[] ways = s.ways(nodes[j]); GraphNode x = g.getNode(fp[k], nodes[j]); x.setCheckState(st);
      for (int i : o) {
        int to = succ.get(a + i); long f = fp[to]; boolean finished = g.isDone(f); BitVector b = edge(s, a + i);
        for (int t : ways) { long p = g.getPtr(f, t); if ((consistent(s, to) >>> t & 1) != 0 && (p == -1 || !x.transExists(f, t))) { x.addTransition(f, t, s.states, s.steps, b, 0, left); if (p == -1) { g.recordNode(f, t); if (finished) later(s, g, fp, to, t); } } left--; }
      }
      x.realign(); g.addNode(x);
    }
  }
  /** The other `addNextState` there: for a state that was done before it got this node. TLC makes the steps of the state again, in the order of the actions; first comes the one to the state itself. */
  private void later(Side s, TableauDiskGraph g, long[] fp, int k, int t) throws IOException {
    GraphNode x = g.getNode(fp[k], t); int had = x.succSize(), a = first.get(k), z = first.get(k + 1), self = a; while (succ.get(self) != k) self++; x.setCheckState(tests(rows, k, s.stateAt, s.states)); int[] ways = s.ways(t); int left = ways.length;
    for (int e = -1, i = self; ; i = e) {
      if (i < z) {
        int to = succ.get(i); long f = fp[to]; boolean finished = g.isDone(f); BitVector b = edge(s, i);
        for (int u : ways) { long p = g.getPtr(f, u); if ((consistent(s, to) >>> u & 1) != 0 && (p == -1 || !x.transExists(f, u))) { x.addTransition(f, u, s.states, s.steps, b, 0, left); if (p == -1) { g.recordNode(f, u); if (finished) later(s, g, fp, to, u); } } left--; }
      }
      if (e < 0) e = a - 1; if (++e >= z) break;
    }
    if (had < x.succSize()) { x.realign(); g.addNode(x); }
  }

  // ---------------------------------------------------------------- the checks

  private void complete() throws IOException { States s = states; if (s != null) s.leave(); }
  /** How many states were done at the last check. */
  private int checked;
  /** How many nodes TLC's graph would have now. With a tableau, a state counts as soon as a behavior can get to it with a node. */
  private long nodes(Side s, Cycle c) { return done + (s.nodes == 0 ? 0 : c.beyond()); }
  private boolean grown(ITool t) { for (Side s : sides) if ((done - s.last) / (s.last * 1.d) > TLCGlobals.livenessThreshold) return true; return false; }

  /** `LiveCheck.check0` if there is no counterexample; -1 if TLC has to look itself. */
  private int look(boolean last) {
    long start = System.currentTimeMillis(), sum = 0; long[] size = new long[sides.length];
    try { for (Side s : sides) { Cycle c = new Cycle(this, s, done); if (c.bad()) return -1; sum += size[s.number] = nodes(s, c); } } catch (OutOfMemoryError e) { return -1; }
    if (PROVE) return -1;
    MP.printMessage(EC.TLC_CHECKING_TEMPORAL_PROPS, new String[] {last ? "complete" : "current", Long.toString(sum), sides.length == 1 ? "" : sides.length + " branches of "});
    MP.printMessage(EC.TLC_CHECKING_TEMPORAL_PROPS_END, TLC.convertRuntimeToHumanReadable(System.currentTimeMillis() - start));
    for (Side s : sides) s.last = size[s.number]; checked = done; Run.count("checked " + (last ? "at the end" : "on the way") + (done > from ? ", " + (done - from) + " states" : ", nothing")); return EC.NO_ERROR;
  }
  @Override public boolean doLiveCheck() { return states == null ? tlc.doLiveCheck() : grown(tool); }
  @Override public int check(ITool t, boolean force) throws Exception {
    if (states == null) return tlc.check(t, force);
    if (!force && (!TLCGlobals.doLiveness() || !grown(t))) return EC.NO_ERROR;
    int r = look(false); if (r >= 0) return r;
    complete(); return tlc.check(t, true);
  }
  @Override public int finalCheck(ITool t) throws Exception {
    if (states == null) return tlc.finalCheck(t);
    if ("off".equals(TLCGlobals.lnCheck)) return EC.NO_ERROR;
    int r = look(true); if (r >= 0) return r;
    complete(); return tlc.finalCheck(t);
  }

  // Everything else is up to TLC. Whoever needs its files gets them.
  @Override public void addInitState(ITool t, TLCState s, long fp) { tlc.addInitState(t, s, fp); }
  @Override public void addNextState(ITool t, TLCState s, long fp, SetOfStates next) throws IOException { complete(); tlc.addNextState(t, s, fp, next); }
  @Override public void checkTrace(ITool t, Supplier<StateVec> trace) throws IOException, InterruptedException { tlc.checkTrace(t, trace); }
  @Override public String getMetaDir() { return tlc.getMetaDir(); }
  @Override public IBucketStatistics getOutDegreeStatistics() { return tlc.getOutDegreeStatistics(); }
  @Override public ILiveChecker getChecker(int i) { return tlc.getChecker(i); }
  @Override public int getNumChecker() { return tlc.getNumChecker(); }
  @Override public void close() throws IOException { tlc.close(); }
  @Override public void beginChkpt() throws IOException { complete(); tlc.beginChkpt(); }
  @Override public void commitChkpt() throws IOException { tlc.commitChkpt(); }
  @Override public void flushWritesToDiskFiles() throws IOException { tlc.flushWritesToDiskFiles(); }
  @Override public void recover() throws IOException { tlc.recover(); }
  @Override public IBucketStatistics calculateInDegreeDiskGraphs(IBucketStatistics s) throws IOException { complete(); return tlc.calculateInDegreeDiskGraphs(s); }
  @Override public IBucketStatistics calculateOutDegreeDiskGraphs(IBucketStatistics s) throws IOException { complete(); return tlc.calculateOutDegreeDiskGraphs(s); }
  @Override public void reset() throws IOException { tlc.reset(); }
}
