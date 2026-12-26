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
import tlc2.util.LongVec;
import tlc2.util.SetOfStates;
import tlc2.util.statistics.IBucketStatistics;

/**
 * TLC's behavior graph, for one worker. TLC keeps it on the disk: for each state its next states, and what the predicates in the properties and in the fairness say about the state and about each step.
 * Here the same is kept as numbers and bits. At the points where TLC checks, {@link Cycle} looks for a counterexample. If there is none, that is all, and the messages are TLC's. If there is one, or if anything is not
 * certain, TLC's own graph gets the same nodes and edges, in the same order, as if they had been there from the start. Then TLC finds and prints its own counterexample.
 *
 * States are numbers from 0 on, in the order in which TLC finds them. As they go through a queue, they are also done in this order. Either TLC has the states: then it evaluates the predicates itself, in its own order and
 * as often as always, and only what they say is kept here. Or somebody else has them, see {@link States}: then TLC has not evaluated anything, so if it has to go on, it does that afterwards. That is only possible if
 * nobody can notice how often something is evaluated: see {@link Pure}.
 */
public final class Live implements ILiveCheck {
  /** Kinds of tests: whether a state is consistent with a node of the tableau; `checkState`, what a state says; `checkAction`, what a step says. */
  static final int NODE = 0, STATE = 1, STEP = 2;
  /** For tests: when its own check has found nothing, TLC gets everything and checks once more. */
  private static final boolean PROVE = Boolean.getBoolean("stla.compile.prove");

  final LiveCheck tlc; final Tool tool; final Side[] sides;
  /** Whether there is a view or symmetry, so that several states count as the same one. If nobody can notice how often something is evaluated, each side has a graph of its own then. */
  final boolean keyed; private Alike[] alike;
  /** False as soon as TLC goes on with its own graph alone. */
  private volatile boolean used = true;
  /** Whether somebody else than TLC may have the states, and why not. */
  final boolean possible; String why = "";

  /** One order of solution. */
  static final class Side {
    final OrderOfSolution o; final ILiveChecker checker; final int number;
    /** A tableau can also have no nodes at all, if the formula contradicts itself. Then no behavior is a counterexample. */
    final boolean tableau;
    /** Nodes of the tableau, 0 without one. */
    final int nodes;
    /** The numbers of its tests of states and of steps in `stateTests` and `stepTests`; and those that no order of solution in front of it has. */
    int[] state, step, newState, newStep;
    /** For each node of the tableau what has to hold in a state. */
    Parts[][] nodeTests;
    /** For each node of the tableau those that can come next, and the promises that it keeps; and all promises. */
    final long[] next, keeps; final long promised;
    /** The nodes with which a behavior can begin. */
    final long first;
    /** Whether TLC ends the search as soon as a behavior has reached a node after which everything is allowed; those nodes. */
    final boolean stops; final long ends;
    Group[] groups;
    /** Where its bits stand in the record of a state. */
    int nodeAt, startAt, reachAt;
    /** How many of TLC's entries for initial states have been looked at. */
    private int begun;
    /** How many nodes TLC's graph had at the last check. */
    private long last = 1;
    Side(ILiveChecker c, int number) {
      checker = c; o = c.getSolution(); this.number = number; TBGraph g = o.getTableau(); tableau = g != null; nodes = g == null ? 0 : g.size();
      int p = Parts.promises(o); promised = p == 0 ? 0 : -1L >>> 64 - Math.min(p, 64); next = new long[nodes]; keeps = new long[nodes]; first = nodes == 0 || g.getInitCnt() == 0 ? 0 : -1L >>> 64 - Math.min(64, g.getInitCnt()); long e = 0;
      if (small()) for (int i = 0; i < nodes; i++) {
        TBGraphNode n = g.getNode(i); for (int j = 0; j < n.nextSize(); j++) next[i] |= 1L << n.nextAt(j).getIndex();
        for (int j = 0; j < p; j++) if (Parts.fulfills(o, j, n)) keeps[i] |= 1L << j; if (n.isAccepting()) e |= 1L << i;
      }
      ends = e; stops = nodes > 0 && o.hasEmptyPEM() && e != 0;
    }
    /** Makes the groups, when all tests have their numbers. */
    private void group(int stateWords, int stepWords) {
      Map<List<Long>, List<long[][]>> m = new LinkedHashMap<>();
      for (PossibleErrorModel x : o.getPems()) { int[][] k = Parts.model(x); long[][] w = {words(k[0], step, stepWords), words(k[1], state, stateWords), words(k[2], step, stepWords)}; List<Long> l = new ArrayList<>(); for (long y : w[0]) l.add(y); m.computeIfAbsent(l, y -> new ArrayList<>()).add(w); }
      groups = new Group[m.size()]; int i = 0; for (List<long[][]> x : m.values()) groups[i++] = new Group(x);
    }
    /** The nodes that can come next, in TLC's order. */
    int[] ways(int t) { TBGraphNode n = o.getTableau().getNode(t); int[] r = new int[n.nextSize()]; for (int i = 0; i < r.length; i++) r[i] = n.nextAt(i).getIndex(); return r; }
    /** The nodes that can come after one of `m`. */
    private long after(long m) { long r = 0; for (; m != 0; m &= m - 1) r |= next[Long.numberOfTrailingZeros(m)]; return r; }
    private boolean small() { return nodes <= 64 && Parts.promises(o) <= 64; }
  }
  private static long[] words(int[] l, int[] number, int n) { long[] r = new long[n]; for (int i : l) r[number[i] >> 6] |= 1L << (number[i] & 63); return r; }

  /** Possible error models with the same <>[]. */
  static final class Group {
    /** The tests of steps that have to hold on every edge; for each model those that have to hold for one state, and on one edge. */
    private final long[] all; private final long[][] state, step; final boolean free;
    Group(List<long[][]> models) { all = models.get(0)[0]; state = new long[models.size()][]; step = new long[state.length][]; boolean f = true; for (long x : all) f &= x == 0; free = f; for (int i = 0; i < state.length; i++) { state[i] = models.get(i)[1]; step[i] = models.get(i)[2]; } }
    boolean allows(Cycle c, int edge) { for (int w = 0; w < all.length; w++) if (all[w] != 0 && (all[w] & ~c.step(edge, w)) != 0) return false; return true; }
    /** Whether a component with these tests, each of which holds somewhere in it, can satisfy a model. Without a <>[] it does then. */
    boolean may(long[] st, long[] sp) {
      if (!within(all, sp)) return false;
      for (int i = 0; i < state.length; i++) if (within(state[i], st) && within(step[i], sp)) return true;
      return false;
    }
    private static boolean within(long[] a, long[] b) { for (int i = 0; i < a.length; i++) if ((a[i] & ~b[i]) != 0) return false; return true; }
  }

  Live(LiveCheck l, Tool t) {
    tlc = l; tool = t; keyed = t.hasSymmetry() || t.getViewSpec() != null; sides = new Side[l.getNumChecker()]; boolean tableau = false; Parts[][] st = new Parts[sides.length][], sp = new Parts[sides.length][];
    for (int i = 0; i < sides.length; i++) {
      Side s = sides[i] = new Side(l.getChecker(i), i); tableau |= s.tableau; st[i] = parts(s.o.getCheckState()); sp[i] = parts(s.o.getCheckAction());
      s.nodeTests = new Parts[s.nodes][]; for (int j = 0; j < s.nodes; j++) s.nodeTests[j] = parts(Parts.tests(s.o.getTableau().getNode(j)));
    }
    possible = quiet(st, sp);
    // With a tableau, TLC evaluates the steps of a state again when it gets another node later.
    used &= possible || !tableau;
    if (used) for (Side s : sides) {
      s.state = new int[st[s.number].length]; s.newState = number(st[s.number], stateTests, s.state); s.step = new int[sp[s.number].length]; s.newStep = number(sp[s.number], stepTests, s.step);
      if (possible) { for (Parts x : st[s.number]) Parts.number(x, ones, twos); for (Parts x : sp[s.number]) Parts.number(x, ones, twos); for (Parts[] y : s.nodeTests) for (Parts x : y) Parts.number(x, ones, twos); }
    }
    int at = STATES + stateTests.size(); stateWords = stateTests.size() + 63 >> 6; stepWords = stepTests.size() + 63 >> 6;
    if (used) for (Side s : sides) { s.nodeAt = at; at += s.nodes; s.startAt = at; at += s.nodes; s.reachAt = at; if (s.stops) at += s.nodes; s.group(stateWords, stepWords); }
    rows = new Bits(at); steps = new Bits(stepTests.size());
    if (keyed && possible) { alike = new Alike[sides.length]; for (Side s : sides) alike[s.number] = new Alike(this, s); }
  }
  /** Gives numbers to the tests of a side, and answers with those that are new. */
  private int[] number(Parts[] l, List<Parts> all, int[] to) { int[] r = new int[l.length]; int n = 0; for (int i = 0; i < l.length; i++) { int k = all.size(); if (possible) to[i] = Parts.find(all, l[i]); else { all.add(l[i]); to[i] = k; } if (to[i] == k) r[n++] = k; } return Arrays.copyOf(r, n); }
  private static Parts[] parts(LiveExprNode[] l) { Parts[] r = new Parts[l.length]; for (int i = 0; i < r.length; i++) r[i] = Parts.of(l[i]); return r; }

  /** The different tests of states and of steps of all orders of solution, and how many words of 64 bits their answers take; and the parts that are evaluated for them and for the nodes, about one state and about a step. If somebody can
   *  notice how often something is evaluated, no test and no part counts as equal to another one. */
  final List<Parts> stateTests = new ArrayList<>(), stepTests = new ArrayList<>(), ones = new ArrayList<>(), twos = new ArrayList<>(); final int stateWords, stepWords;
  private boolean no(String s) { why = s; return false; }
  private boolean no(Parts x) { return no("a predicate that somebody notices" + (x == null ? "" : ": " + x.node)); }
  /** Whether nobody can notice how often something is evaluated. */
  private boolean quiet(Parts[][] st, Parts[][] sp) {
    for (Side s : sides) if (!s.small()) { used = false; return no("a large tableau: " + s.nodes + " nodes"); }
    Pure p = new Pure(tool); if (tool.getViewSpec() != null && !p.of(tool.getViewSpec())) return no("a view that somebody notices");
    for (Side s : sides) { for (Parts x : st[s.number]) if (!pure(x, p)) return no(x); for (Parts x : sp[s.number]) if (!pure(x, p)) return no(x); for (Parts[] y : s.nodeTests) for (Parts x : y) if (!pure(x, p)) return no(x); }
    for (Action a : tool.getActions()) if (!p.of(a.pred) || !p.all(a.con)) return no("an action that somebody notices: " + a.getName());
    for (tla2sany.semantic.ExprNode e : tool.getModelConstraints()) if (!p.of(e)) return no("a constraint that somebody notices");
    for (tla2sany.semantic.ExprNode e : tool.getActionConstraints()) if (!p.of(e)) return no("a constraint that somebody notices");
    return true;
  }
  private static boolean pure(Parts x, Pure p) { if (x == null) return false; for (Parts y : x.of) if (!pure(y, p)) return false; return p.of(x.body) && p.of(x.sub) && (x.con == null || p.all(x.con)); }

  // ---------------------------------------------------------------- the graph

  /** For each state where its next states stand in `succ`. There, first comes how many there are, then their numbers, each once, in the order in which TLC finds them. The state itself is one of them, the last one if no
   *  action leads to it. */
  Ints start = new Ints(), succ = new Ints();
  /** For each state: whether it is known how it stands to the nodes of the tableaux, whether an action leads from it to itself, the tests of states, and the bits of the sides. For each place in `succ`: the tests of steps. */
  Bits rows, steps; private static final int KNOWN = 0, OWN = 1, STATES = 2;
  /** How many initial states there are. They have the first numbers. */
  int inits;
  /** How many states are in the graph, how many of them TLC's own graph has, too, and how many there are at all; and how many initial states TLC's own graph has. */
  volatile int done; private int given, count, begun;
  /** Who has the states, if it is not TLC. */
  private volatile States states;
  /** The states as TLC has them; null while somebody else has them. */
  private Numbers numbers = new Numbers();
  /** Words of memory that the graph may still take. */
  private long left = Runtime.getRuntime().maxMemory() / 32;
  boolean take(long words) { if (left < words) return false; left -= words; return true; }

  long consistent(Side s, int k) { return rows.get(k, s.nodeAt, s.nodes); }
  /** The nodes that a behavior can begin with in an initial state. */
  long begins(Side s, int k) { return rows.get(k, s.startAt, s.nodes); }
  long state(int k, int word) { return rows.get(k, STATES + word * 64, Math.min(64, stateTests.size() - word * 64)); }
  long step(int edge, int word) { return steps.get(edge, word * 64, Math.min(64, stepTests.size() - word * 64)); }
  boolean used() { return used; }
  int count() { return count; }

  /** The next states of the present state. */
  int[] list = new int[16]; int n;
  /** Which states are in the list: the number of this round and that of the state; and where they stand in it. */
  private long[] marks = new long[64]; private int[] place = new int[64]; private int round;
  /** The next one is another state. */
  void begin() { n = 0; closed = false; if (++round == 0) { Arrays.fill(marks, 0); round = 1; } }
  /** There is a next state that is inside of the constraints: a state that has a number, or that gets the next one. */
  void saw(int k) {
    if (k >= count) count = k + 1;
    if (n * 2 >= marks.length) { marks = new long[marks.length * 2]; place = new int[marks.length]; for (int i = 0; i < n; i++) { int q = find(list[i]); marks[q] = mark(list[i]); place[q] = i; } }
    int q = find(k); if (marks[q] == mark(k)) return;
    if (n == list.length) list = Arrays.copyOf(list, n * 2);
    marks[q] = mark(k); place[q] = n; list[n++] = k;
  }
  private long mark(int k) { return (long) round << 32 | k; }
  /** The place of a state in `marks`, or the free place for it. */
  private int find(int k) { long x = mark(k); int m = marks.length - 1, q = k * 0x9e3779b9 >>> 7 & m; while (marks[q] != x && marks[q] >>> 32 == (round & 0xffffffffL)) q = q + 1 & m; return q; }
  /** How many next states TLC has found so far, without the state itself if no action leads to it. */
  int found() { return closed && !own ? n - 1 : n; }

  /**
   * The present state is done, it has number `me`. This puts its next states into the graph, but it only counts after `added`: first, somebody has to say with `tell` what the tests of states say about it, those of steps about each step,
   * and those of nodes about each next state that is not `known` yet. False if there is no memory for it.
   */
  boolean add(int me) {
    if (me != done) throw new IllegalStateException("a state out of turn");
    if (!closed) { int k = n; saw(me); own = n == k; closed = true; }
    succ.size = top; long z = (long) top + n + 1; if (z > Integer.MAX_VALUE - 64 || !take(start.needs(count) + succ.needs(z) + steps.needs(z) + rows.needs(count))) return false;
    start.room(count); succ.room(z); steps.room(z); rows.room(count); start.set(me, top); succ.add(n); at = succ.size; for (int i = 0; i < n; i++) succ.add(list[i]);
    return true;
  }
  private boolean own, closed; private int at, top;
  boolean own() { return own; }
  boolean known(int k) { return rows.get(k, KNOWN, 1) != 0; }
  void know(int k) { rows.set(k, KNOWN, 1, 1); }
  /** What `size` tests say, from number `test` on: about the state `x`, or for steps about the one to number `x` of the list. `s` is the side for nodes. */
  void tell(Side s, int kind, int test, int size, int x, long bits) { if (kind == STEP) steps.set(at + x, test, size, bits); else rows.set(x, (kind == NODE ? s.nodeAt : STATES) + test, size, bits); }
  /** All of this has been said. False if TLC ends the search here, because a behavior has come to a point from which on nothing matters. */
  boolean added(int me) { if (stopped) return false; for (Side s : sides) if (s.stops && !reach(s, me)) { stopped = true; return false; } close(me); return true; }
  /** Whether TLC has to put the present state into its own graph. */
  private boolean stopped;
  private void close(int me) { if (own) rows.set(me, OWN, 1, 1); top = succ.size; places = more(n, own, places); done = me + 1; }

  /** TLC's `SetOfStates` for the next states of a state: how many places it has in the end, if it begins with `m` times 16. The state itself comes last, also if it is there already. */
  static int grown(int n, boolean own, int m) { int l = m * 16, t = l / 2; for (int i = 0; i < n; i++) if (i >= t) { l = wider(l); t = l / 2; } return own && n >= t ? wider(l) : l; }
  private static int wider(int l) { return (int) Math.min(2L * l + 1, Integer.MAX_VALUE); }
  private static int more(int n, boolean own, int m) { return grown(n, own, m) > m * 16 ? m + 1 : m; }
  /** The `multiplier` of TLC's worker: now, and after the states that TLC's own graph has. */
  private int places = 1, placesGiven = 1;
  int places() { return places; }
  /** The order in which TLC goes through this set. */
  static int[] order(long[] fp, int n, boolean own, int m) {
    int l = m * 16, t = l / 2; int[] p = new int[l];
    for (int i = 0; i < n || own && i == n; i++) {
      if (i >= t) { int[] o = p; l = wider(l); t = l / 2; p = new int[l]; for (int x : o) if (x != 0) place(p, fp[x - 1], x); }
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
    open = 0; around(s, me, rows.get(me, s.reachAt, s.nodes), me);
    while (open > 0) { open--; int k = where[open]; long m = todo[open], in = consistent(s, k) & s.ends; for (long x = m; x != 0; x &= x - 1) if ((s.next[Long.numberOfTrailingZeros(x)] & in) != 0) return false; around(s, k, m, me); }
    return true;
  }
  private void around(Side s, int k, long nodes, int me) {
    long next = s.after(nodes); if (next == 0) return;
    for (int e = start.get(k) + 1, stop = e + succ.get(e - 1); e < stop; e++) {
      int to = succ.get(e); long add = consistent(s, to) & next & ~rows.get(to, s.reachAt, s.nodes); if (add == 0) continue;
      rows.set(to, s.reachAt, s.nodes, add); if (to > me) continue;
      if (open == where.length) { where = Arrays.copyOf(where, open * 2); todo = Arrays.copyOf(todo, open * 2); } where[open] = to; todo[open++] = add;
    }
  }

  // ---------------------------------------------------------------- the states as TLC has them

  @Override public void addInitState(ITool t, TLCState s, long fp) {
    tlc.addInitState(t, s, fp); if (!used) return;
    if (done > 0 || numbers.find(fp) >= 0 || !take(numbers.needs() + rows.needs(count + 1))) { end(); return; } // nothing is done yet, so TLC's graph has all
    int k = numbers.add(fp); begun = inits = count = k + 1; rows.room(count);
    for (Side x : sides) if (x.nodes > 0) {
      LongVec v = x.checker.getDiskGraph().getInitNodes(); long m = 0; for (int i = x.begun; i < v.size(); i += 2) m |= 1L << v.elementAt(i + 1);
      x.begun = v.size(); rows.set(k, x.startAt, x.nodes, m); if (x.stops) rows.set(k, x.reachAt, x.nodes, m);
    }
    if (alike != null) for (Side x : sides) if (!alike[x.number].init(k, begins(x, k))) { end(); return; }
  }
  // Somebody else has found the other initial states: `n` in all. Before they count, it has to be said with `begin` which nodes a behavior can begin with in each of them. TLC's own graph gets them when it is needed.
  /** Whether that is possible: nobody has done a state yet, and there is memory. */
  boolean room(int n) { if (!used || !possible || keyed || done > 0 || states != null || n < count || !take(rows.needs(n))) return false; rows.room(n); roomy = n; return true; }
  int inits() { return inits; }
  /** `m`: the nodes that the initial state `k` is consistent with, at least all with which a behavior can begin. */
  void begin(Side s, int k, long m) { m &= s.first; rows.set(k, s.startAt, s.nodes, m); if (s.stops) rows.set(k, s.reachAt, s.nodes, m); }
  void begun(int n) { inits = count = n; }
  /** What was said about the states from number `from` on does not count: TLC finds them itself. */
  void forget(int from) { for (int k = from; k < roomy; k++) rows.clear(k); roomy = 0; }
  private int roomy;

  /** For `Worker`: it begins with a state. Whoever has given it that state has said so already. */
  public void next() { if (used && states == null) begin(); }
  /** For `Worker`: it could not find all next states of the present state, because something is violated or fails. With a tableau, TLC may look for them again when it puts the state into its graph, and find the others, too. */
  public void failed() { stopped = true; }
  boolean stopped() { return stopped; }
  /** For `Worker`: it puts a next state into its set. */
  public void saw(long fp) throws IOException {
    if (!used) return;
    int k = numbers.find(fp); if (k < 0) { if (!take(numbers.needs())) { alone(); return; } k = numbers.add(fp); }
    saw(k);
  }
  /** Somebody has all states now. False if these are not the ones that are known here. */
  boolean take(States s, int first, int all) { if (!used || !possible || first != done || all != count) return false; states = s; numbers = null; return true; }
  /** Whether these are the fingerprints of all states. */
  boolean same(long[] fp) { return Arrays.equals(fp, numbers.all()); }
  /** TLC has the states again. `fp`: the fingerprints of all of them, also of the last one, which TLC's worker holds and has not put into its queue. */
  void back(long[] fp) { states = null; numbers = new Numbers(); for (long x : fp) { left -= numbers.needs(); numbers.add(x); } }

  /** What TLC says to a test about the state `s`, or about the step to `y`. Each part is evaluated once for a state and a step, when it has its turn: `one` and `two` have 0 for a part that has not been evaluated, 1 for false, 2 for true. */
  static boolean say(Parts x, ITool t, TLCState s, TLCState y, byte[] one, byte[] two) {
    switch (x.kind) {
      case Parts.BOOL: return x.value;
      case Parts.NOT: return !say(x.of[0], t, s, y, one, two);
      case Parts.AND: for (Parts z : x.of) if (!say(z, t, s, y, one, two)) return false; return true;
      case Parts.OR: for (Parts z : x.of) if (say(z, t, s, y, one, two)) return true; return false;
      default: { byte[] l = x.kind == Parts.STEP ? two : one; if (l[x.number] == 0) l[x.number] = (byte) (x.node.eval(t, s, y) ? 2 : 1); return l[x.number] == 2; }
    }
  }
  /** `LiveCheck.addNextState`: TLC evaluates the predicates, in its own order. What they say goes into the graph here. */
  @Override public void addNextState(ITool t, TLCState s, long fp, SetOfStates next) throws IOException {
    if (states != null) throw new IllegalStateException("a state that TLC does not have");
    int me = used ? numbers.find(fp) : -1;
    if (used && alike != null) { if (!stopped && me == done && alike(t, s, me, next)) return; alone(); }
    if (used && (stopped || me != done || !add(me) || next.size() != n)) alone();
    if (!used) { tlc.addNextState(t, s, fp, next); return; }
    int[] in = new int[n]; for (int i = 0; i < n; i++) { int k = numbers.find(next.next().fingerPrint()); in[i] = place[find(k)]; if (list[in[i]] != k) throw new IllegalStateException("another next state"); } next.resetNext();
    byte[] saysOne = null; byte[][] saysTwo = null, saysNode = null; if (possible) { saysOne = new byte[ones.size()]; saysTwo = new byte[n][twos.size()]; saysNode = new byte[n][ones.size()]; }
    for (Side x : sides) {
      try {
        if (possible) {
          for (int i = 0; i < n; i++) { TLCState y = next.next(); byte[] two = saysTwo[i]; for (int j : x.newStep) if (say(stepTests.get(j), t, s, y, saysOne, two)) steps.set(at + in[i], j, 1, 1); } next.resetNext();
          for (int j : x.newState) if (say(stateTests.get(j), t, s, null, saysOne, null)) rows.set(me, STATES + j, 1, 1);
          for (int j = 0; j < x.nodes; j++) { for (int i = 0; i < n; i++) { TLCState y = next.next(); if (known(list[in[i]])) continue; boolean r = true; for (Parts z : x.nodeTests[j]) if (!(r = say(z, t, y, null, saysNode[i], null))) break; if (r) rows.set(list[in[i]], x.nodeAt + j, 1, 1); } next.resetNext(); }
        } else {
          LiveExprNode[] l = x.o.getCheckAction();
          for (int i = 0; i < n; i++) { TLCState y = next.next(); for (int j = 0; j < l.length; j++) if (l[j].eval(t, s, y)) steps.set(at + in[i], x.step[j], 1, 1); } next.resetNext();
          l = x.o.getCheckState(); for (int j = 0; j < l.length; j++) if (l[j].eval(t, s, null)) rows.set(me, STATES + x.state[j], 1, 1);
        }
      } catch (Throwable e) {
        // TLC has added the state for the orders of solution in front of this one.
        next.resetNext(); give(); int[] o = order(me, placesGiven); for (Side y : sides) if (y.number < x.number) give(y, me, o); end(); throw e;
      }
      if (x.stops && !reach(x, me)) { alone(); tlc.addNextState(t, s, fp, next); return; }
    }
    for (int i = 0; i < n; i++) know(list[i]);
    close(me);
  }

  // ---------------------------------------------------------------- with a view or symmetry

  /** What is said about steps of `Alike`: `steps` has it, one after the other. */
  private int told;
  int tell(long[] w) { if (!take(steps.needs(told + 1L))) throw new OutOfMemoryError(); steps.room(told + 1L); for (int i = 0; i < w.length; i++) steps.set(told, i * 64, Math.min(64, stepTests.size() - i * 64), w[i]); return told++; }
  long about(int k, int word) { return steps.get(k, word * 64, Math.min(64, stepTests.size() - word * 64)); }
  boolean said(int k, int test) { return steps.get(k, test, 1) != 0; }
  /** A state is done: `n` has its next states in the order in which TLC goes through its set, which has `places` places. False if TLC has to do this itself. */
  boolean add(int me, Alike.Near n, Alike.Source source, int places) {
    for (Alike a : alike) a.mark();
    for (Alike a : alike) if (!a.add(me, n, source, count)) { for (Alike b : alike) b.undo(); stopped = true; return false; }
    if (places > this.places * 16) this.places++; done = me + 1; return true;
  }
  /** The same with TLC's own objects. */
  private boolean alike(ITool t, TLCState s, int me, SetOfStates next) {
    try {
      Alike.Near n = about(t, s); for (int i = next.size(); i > 0; i--) if (!step(t, s, next.next(), n)) { next.resetNext(); return false; } next.resetNext();
      return add(me, n, source(t, w -> (TLCState) w), next.capacity());
    } catch (RuntimeException | StackOverflowError | OutOfMemoryError e) { next.resetNext(); return false; } // TLC finds the error again
  }
  /** What TLC says about other states that it has at hand, for the present state. It makes their next states for that. */
  Alike.Source source(ITool t, java.util.function.Function<Object, TLCState> state) {
    Map<TLCState, Alike.Near> known = new IdentityHashMap<>();
    return w -> {
      try {
        TLCState y = state.apply(w); Alike.Near x = known.get(y); if (x != null) return x;
        x = about(t, y); for (Action a : t.getActions()) { StateVec v = t.getNextStates(a, y); for (int i = 0; i < v.size(); i++) if (t.isInModel(v.elementAt(i)) && t.isInActions(y, v.elementAt(i)) && !step(t, y, v.elementAt(i), x)) return null; }
        known.put(y, x); return x;
      } catch (RuntimeException | StackOverflowError | OutOfMemoryError e) { return null; }
    };
  }
  private Alike.Near about(ITool t, TLCState s) {
    byte[] one = new byte[ones.size()]; long[] st = new long[stateWords]; for (int i = 0; i < stateTests.size(); i++) if (say(stateTests.get(i), t, s, null, one, null)) st[i >> 6] |= 1L << (i & 63);
    Alike.Near n = new Alike.Near(st, nodes(t, s), tell(steps(t, s, s, one))); n.one = one; return n;
  }
  private long[] nodes(ITool t, TLCState s) { byte[] one = new byte[ones.size()]; long[] r = new long[sides.length]; for (Side x : sides) for (int i = 0; i < x.nodes; i++) { boolean k = true; for (Parts p : x.nodeTests[i]) if (!(k = say(p, t, s, null, one, null))) break; if (k) r[x.number] |= 1L << i; } return r; }
  private long[] steps(ITool t, TLCState s, TLCState y, byte[] one) { byte[] two = new byte[twos.size()]; long[] r = new long[stepWords]; for (int i = 0; i < stepTests.size(); i++) if (say(stepTests.get(i), t, s, y, one, two)) r[i >> 6] |= 1L << (i & 63); return r; }
  /** Puts a next state of `s` into the list. False if the search has not found it: with a view, that is possible. */
  private boolean step(ITool t, TLCState s, TLCState y, Alike.Near n) { States o = states; int k = o != null ? o.number(y) : numbers.find(y.fingerPrint()); if (k < 0) return false; n.add(k, y, nodes(t, y), tell(steps(t, s, y, n.one))); return true; }

  // ---------------------------------------------------------------- to TLC

  /** TLC's own graph gets all states that are done, in the order and with the edges in the order that it would have. */
  private void give() throws IOException {
    if (alike != null) { for (Alike a : alike) a.give(k -> numbers.get(k), done); given = done; placesGiven = places; return; }
    for (; begun < inits; begun++) for (Side s : sides) {
      AbstractDiskGraph g = s.checker.getDiskGraph(); long f = numbers.get(begun); if (!s.tableau) { g.addInitNode(f, -1); continue; }
      for (long m = begins(s, begun); m != 0; m &= m - 1) { int t = Long.numberOfTrailingZeros(m); g.addInitNode(f, t); ((TableauDiskGraph) g).recordNode(f, t); }
    }
    for (; given < done; given++) {
      int k = given; int[] o = order(k, placesGiven); placesGiven = more(o.length, rows.get(k, OWN, 1) != 0, placesGiven); for (Side s : sides) give(s, k, o);
      if (k + 1 == checked) for (Side s : sides) s.checker.getDiskGraph().recordSize();
    }
  }
  private int[] order(int k, int m) { int a = start.get(k), z = succ.get(a); long[] f = new long[z]; for (int i = 0; i < z; i++) f[i] = numbers.get(succ.get(a + 1 + i)); return order(f, z, k < done ? rows.get(k, OWN, 1) != 0 : own, m); }
  private void give(Side s, int k, int[] o) throws IOException { if (s.tableau) tableau(s, k, start.get(k) + 1, o); else plain(s, k, start.get(k) + 1, o); }
  /** Whoever needs TLC's own graph gets it. */
  private void complete() throws IOException { if (!used) return; States s = states; if (s != null) s.leave(); give(); }
  /** From here on TLC goes on alone. */
  private void alone() throws IOException { complete(); end(); Run.count("alone after " + given); }
  /** From here on several workers put states into the graph: that is only made for one. */
  void release() throws IOException { if (used) alone(); }
  private void end() { used = false; numbers = null; rows = steps = null; start = succ = null; alike = null; }

  /** What the tests of a side say about a state, and about a step, as TLC writes them down. */
  private boolean[] about(Side s, int k) { boolean[] r = new boolean[s.state.length]; for (int i = 0; i < r.length; i++) r[i] = rows.get(k, STATES + s.state[i], 1) != 0; return r; }
  private BitVector edge(Side s, int e) { BitVector r = new BitVector(s.step.length); for (int i = 0; i < s.step.length; i++) if (steps.get(e, s.step[i], 1) != 0) r.set(i); return r; }
  /** `LiveChecker.addNextState` */
  private void plain(Side s, int k, int a, int[] o) throws IOException {
    DiskGraph g = (DiskGraph) s.checker.getDiskGraph(); GraphNode x = g.getNode(numbers.get(k)); x.setCheckState(about(s, k)); int left = o.length;
    for (int i : o) { long f = numbers.get(succ.get(a + i)); if (g.getPtr(f) == -1 || !x.transExists(f, -1)) x.addTransition(f, -1, s.state.length, s.step.length, edge(s, a + i), 0, left); left--; }
    x.realign(); g.addNode(x);
  }
  /** `TableauLiveChecker.addNextState`: what TLC does when it has done a state. */
  private void tableau(Side s, int k, int a, int[] o) throws IOException {
    TableauDiskGraph g = (TableauDiskGraph) s.checker.getDiskGraph(); int[] nodes = g.getNodesByLoc(g.setDone(numbers.get(k))); if (nodes == null) return;
    boolean[] st = about(s, k); int each = g.getElemLength(), left = nodes.length / each * o.length;
    for (int j = 2; j < nodes.length; j += each) {
      int[] ways = s.ways(nodes[j]); GraphNode x = g.getNode(numbers.get(k), nodes[j]); x.setCheckState(st);
      for (int i : o) {
        int to = succ.get(a + i); long f = numbers.get(to); boolean finished = g.isDone(f); BitVector b = edge(s, a + i);
        for (int t : ways) { long p = g.getPtr(f, t); if ((consistent(s, to) >>> t & 1) != 0 && (p == -1 || !x.transExists(f, t))) { x.addTransition(f, t, s.state.length, s.step.length, b, 0, left); if (p == -1) { g.recordNode(f, t); if (finished) late(s, g, to, t); } } left--; }
      }
      x.realign(); g.addNode(x);
    }
  }
  /** The other `addNextState` there: for a state that was done before it got this node. TLC makes the steps of the state again, in the order of the actions; first comes the one to the state itself. */
  private void late(Side s, TableauDiskGraph g, int k, int t) throws IOException {
    GraphNode x = g.getNode(numbers.get(k), t); int had = x.succSize(), a = start.get(k) + 1, z = a + succ.get(a - 1), self = a; while (succ.get(self) != k) self++; x.setCheckState(about(s, k)); int[] ways = s.ways(t); int left = ways.length;
    for (int e = a - 1, i = self; ; i = e) {
      int to = succ.get(i); long f = numbers.get(to); boolean finished = g.isDone(f); BitVector b = edge(s, i);
      for (int u : ways) { long p = g.getPtr(f, u); if ((consistent(s, to) >>> u & 1) != 0 && (p == -1 || !x.transExists(f, u))) { x.addTransition(f, u, s.state.length, s.step.length, b, 0, left); if (p == -1) { g.recordNode(f, u); if (finished) late(s, g, to, u); } } left--; }
      if (++e >= z) break;
    }
    if (had < x.succSize()) { x.realign(); g.addNode(x); }
  }

  // ---------------------------------------------------------------- the checks

  /** How many states were done at the last check. */
  private int checked;
  /** How many nodes TLC's graph would have now. With a tableau, a state that is not done yet counts as soon as a behavior can get to it. */
  private long size(Side s) {
    if (alike != null) return alike[s.number].size(done, count);
    if (s.nodes == 0 || done == count) return done;
    long[] has = new long[count], todo = new long[count]; int[] open = new int[1024]; int n = 0; long r = done;
    for (int k = 0; k < inits; k++) { if ((has[k] = begins(s, k)) == 0) continue; if (k >= done) { r++; continue; } todo[k] = has[k]; if (n == open.length) open = Arrays.copyOf(open, n * 2); open[n++] = k; }
    while (n > 0) {
      int k = open[--n]; long next = s.after(todo[k]); todo[k] = 0; if (next == 0) continue;
      for (int e = start.get(k) + 1, stop = e + succ.get(e - 1); e < stop; e++) {
        int to = succ.get(e); long add = consistent(s, to) & next & ~has[to]; if (add == 0) continue;
        if (to >= done) { if (has[to] == 0) r++; has[to] |= add; continue; }
        has[to] |= add; if (todo[to] == 0) { if (n == open.length) open = Arrays.copyOf(open, n * 2); open[n++] = to; } todo[to] |= add;
      }
    }
    return r;
  }
  private static boolean more(Side s, long now) { return (now - s.last) / (s.last * 1.d) > TLCGlobals.livenessThreshold; }

  /** `LiveCheck.check0` if there is no counterexample; -1 if TLC has to look itself. */
  private int look(boolean last) { int o = Run.doing(Run.LIVENESS); try { return look1(last); } finally { Run.doing(o); } }
  private int look1(boolean last) {
    long begin = System.currentTimeMillis(), sum = 0; long[] size = new long[sides.length]; boolean bad = false;
    try {
      for (Side s : sides) sum += size[s.number] = size(s);
      if (!PROVE) { MP.printMessage(EC.TLC_CHECKING_TEMPORAL_PROPS, new String[] {last ? "complete" : "current", Long.toString(sum), sides.length == 1 ? "" : sides.length + " branches of "}); tlc.told = true; }
      for (Side s : sides) if (!bad) bad = new Cycle(this, s, alike == null ? null : alike[s.number]).bad();
    } catch (OutOfMemoryError e) { bad = true; }
    if (bad || PROVE) return -1;
    tlc.told = false; MP.printMessage(EC.TLC_CHECKING_TEMPORAL_PROPS_END, TLC.convertRuntimeToHumanReadable(System.currentTimeMillis() - begin));
    for (Side s : sides) { s.last = size[s.number]; if (alike != null) alike[s.number].check(done); } checked = done; Run.count("checked " + (last ? "at the end" : "on the way") + (states != null ? ", with a store" : "")); return EC.NO_ERROR;
  }
  /** Before the workers stop, only bounds are known for it. `check` looks at the exact number. */
  @Override public boolean doLiveCheck() { if (!used) return tlc.doLiveCheck(); for (Side s : sides) if (more(s, s.nodes == 0 ? done : count)) return true; return false; }
  @Override public int check(ITool t, boolean force) throws Exception {
    if (!used) return tlc.check(t, force);
    if (!force) { if (!TLCGlobals.doLiveness()) return EC.NO_ERROR; boolean grown = false; for (Side s : sides) grown |= more(s, size(s)); if (!grown) return EC.NO_ERROR; }
    int r = look(false); if (r >= 0) return r;
    alone(); return tlc.check(t, true);
  }
  @Override public int finalCheck(ITool t) throws InterruptedException, IOException {
    if (!used) return tlc.finalCheck(t);
    if ("off".equals(TLCGlobals.lnCheck)) return EC.NO_ERROR;
    int r = look(true); if (r >= 0) return r;
    alone(); return tlc.finalCheck(t);
  }

  // Everything else is up to TLC. Whoever needs its files gets them.
  @Override public void checkTrace(ITool t, Supplier<StateVec> trace) throws IOException, InterruptedException { tlc.checkTrace(t, trace); }
  @Override public String getMetaDir() { return tlc.getMetaDir(); }
  @Override public IBucketStatistics getOutDegreeStatistics() { return tlc.getOutDegreeStatistics(); }
  @Override public ILiveChecker getChecker(int i) { return tlc.getChecker(i); }
  @Override public int getNumChecker() { return tlc.getNumChecker(); }
  @Override public void close() throws IOException { tlc.close(); }
  @Override public void beginChkpt() throws IOException { complete(); tlc.beginChkpt(); }
  @Override public void commitChkpt() throws IOException { tlc.commitChkpt(); }
  @Override public void flushWritesToDiskFiles() throws IOException { complete(); tlc.flushWritesToDiskFiles(); }
  @Override public void recover() throws IOException { end(); tlc.recover(); }
  @Override public IBucketStatistics calculateInDegreeDiskGraphs(IBucketStatistics s) throws IOException { complete(); return tlc.calculateInDegreeDiskGraphs(s); }
  @Override public IBucketStatistics calculateOutDegreeDiskGraphs(IBucketStatistics s) throws IOException { complete(); return tlc.calculateOutDegreeDiskGraphs(s); }
  @Override public void reset() throws IOException { tlc.reset(); }
}
