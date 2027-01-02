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
  /** `-Dstla.compile.loops=false`: every order of solution goes through all pairs of a state and a node. */
  private static final boolean LOOPS = !"false".equals(System.getProperty("stla.compile.loops"));
  /** For tests: when its own check has found nothing, TLC gets everything and checks once more. If it finds something then, that was overlooked here, and the run ends with an error. */
  private static final boolean PROVE = Boolean.getBoolean("stla.compile.prove"); private boolean none;
  private int proved(int r) { if (none && r != EC.NO_ERROR) throw new IllegalStateException("TLC has found a counterexample that was overlooked here"); none = false; return r; }

  final LiveCheck tlc; final Tool tool; final Side[] sides;
  /** Whether there is a view or symmetry, so that several states count as the same one. If nobody can notice how often something is evaluated, each side has a graph of its own then. */
  final boolean keyed; private Alike[] alike;
  /** False as soon as TLC goes on with its own graph alone. */
  private volatile boolean used = true;
  /** Whether somebody else than TLC may have the states, and why not. */
  /**
   * Whether a predicate can make a string for the text of an error, see `Pure.ends`. An ALIAS and a POSTCONDITION are evaluated after the error, and can print a set of strings: these come in the order in which they were made. So the first predicate that fails has to be the one that fails in TLC, and what the code leaves open is evaluated in TLC's order. The code itself asks
   * before it comes to such a string, and what TLC does once more after that makes the same strings again.
   */
  boolean ordered; /** Whether one in a tableau can. Then TLC adds the initial states, each before its invariants. */ boolean orderedNodes;
  final boolean possible; String why = "";
  /**
   * Whether a predicate, an action or a constraint prints, and nobody notices anything else. Then what prints is evaluated as often as TLC does it, and in the same order; and as soon as a state would get a node of a tableau after it was done, TLC goes on alone, because it
   * makes the next states of this state again. `loudNodes`: whether a predicate in a tableau prints. TLC evaluates these for all next states of each state, also for those that it knows.
   *
   * Ported from blood-tla (https://github.com/BeLazy167/blood-tla), Copyright (c) 2026 BeLazy167, MIT license, see spec/LICENSE-blood-tla: `look_for_print` and what depends on `PRINTING`, from src/live.blood.
   */
  boolean loud, loudNodes;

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
    /** The nodes that a behavior can come back to. */
    final long loops;
    Group[] groups;
    /** Its nodes stand in this word of what is said about the nodes of a state, from this bit on: see {@link Records}. All of them as bits. */
    int word, shift; final long all;
    /** Whether it is written down for each state which nodes a behavior can reach there. */ private boolean watched;
    /** If the tableau has more nodes than a word has bits. Nothing here that has a bit for each node counts then. */ Wide wide;
    /** How many of TLC's entries for initial states have been looked at. */
    private int begun;
    /** How many nodes TLC's graph had at the last check. */
    private long last = 1;
    Side(ILiveChecker c, int number) {
      checker = c; o = c.getSolution(); this.number = number; TBGraph g = o.getTableau(); tableau = g != null; nodes = g == null ? 0 : g.size(); all = nodes == 0 ? 0 : -1L >>> 64 - Math.min(64, nodes);
      int p = Parts.promises(o); promised = p == 0 ? 0 : -1L >>> 64 - Math.min(p, 64); next = new long[nodes]; keeps = new long[nodes]; boolean open = false; first = nodes == 0 || g.getInitCnt() == 0 ? 0 : -1L >>> 64 - Math.min(64, g.getInitCnt()); long e = 0;
      if (possible()) for (int i = 0; i < nodes; i++) {
        TBGraphNode n = g.getNode(i); for (int j = 0; j < p; j++) if (Parts.fulfills(o, j, n)) keeps[i] |= 1L << j; open |= n.isAccepting();
        if (small()) { for (int j = 0; j < n.nextSize(); j++) next[i] |= 1L << n.nextAt(j).getIndex(); if (n.isAccepting()) e |= 1L << i; }
      }
      ends = e; stops = nodes > 0 && o.hasEmptyPEM() && open; long l = 0; if (small()) for (int i = 0; i < nodes; i++) { long m = next[i]; for (long x = -1; x != m; ) { x = m; m |= after(m); } if ((m >>> i & 1) != 0) l |= 1L << i; } loops = l;
    }
    /** Whether these nodes keep all promises together. */
    boolean keeps(long m) { if (promised == 0) return true; if (wide != null) return wide.keeps(m); long p = 0; for (; m != 0; m &= m - 1) p |= keeps[Long.numberOfTrailingZeros(m)]; return p == promised; }
    /** Makes the groups, when all tests have their numbers. */
    private void group(int stateWords, int stepWords) {
      Map<List<Long>, List<long[][]>> m = new LinkedHashMap<>();
      for (PossibleErrorModel x : o.getPems()) { int[][] k = Parts.model(x); long[][] w = {words(k[0], step, stepWords), words(k[1], state, stateWords), words(k[2], step, stepWords)}; List<Long> l = new ArrayList<>(); for (long y : w[0]) l.add(y); m.computeIfAbsent(l, y -> new ArrayList<>()).add(w); }
      groups = new Group[m.size()]; int i = 0; for (List<long[][]> x : m.values()) groups[i++] = new Group(x); int n = 0; for (Group g : groups) n += g.models.state.length;
      long[][] a = new long[n][], b = new long[n][]; n = 0; for (Group g : groups) for (int j = 0; j < g.models.state.length; j++, n++) { a[n] = g.models.state[j]; b[n] = g.models.step[j]; if (!g.free) { b[n] = b[n].clone(); for (int w = 0; w < b[n].length; w++) b[n][w] |= g.all[w]; } } models = new Models(a, b);
    }
    /** All models of all groups, see `may`. */ private Models models;
    /** Whether one of the groups may be satisfied by a component with these tests, see `Group.may`. A <>[] counts here as something that has to hold on some edge. */
    boolean may(long[] st, long[] sp) { return models.may(st, sp); }
    /** The nodes that can come next, in TLC's order. */
    int[] ways(int t) { TBGraphNode n = o.getTableau().getNode(t); int[] r = new int[n.nextSize()]; for (int i = 0; i < r.length; i++) r[i] = n.nextAt(i).getIndex(); return r; }
    /** The nodes that can come after one of `m`. */
    long after(long m) { long r = 0; for (; m != 0; m &= m - 1) r |= next[Long.numberOfTrailingZeros(m)]; return r; }
    private boolean small() { return !WIDE && nodes <= 64 && Parts.promises(o) <= 64; }
    /** `Wide` needs a bit of its own beside those for the promises. */
    private boolean possible() { return small() || Parts.promises(o) < 64; }
    /** The first nodes: a behavior can only begin with one of these. */
    int first() { TBGraph g = o.getTableau(); return g == null ? 0 : g.getInitCnt(); }
  }
  private static long[] words(int[] l, int[] number, int n) { long[] r = new long[n]; for (int i : l) r[number[i] / Records.WORD] |= 1L << number[i] % Records.WORD; return r; }

  /** Possible error models with the same <>[]. */
  static final class Group {
    /** The tests of steps that have to hold on every edge; and the models, without these. */
    private final long[] all; private final Models models; final boolean free;
    Group(List<long[][]> l) { all = l.get(0)[0]; long[][] a = new long[l.size()][], b = new long[a.length][]; boolean f = true; for (long x : all) f &= x == 0; free = f; for (int i = 0; i < a.length; i++) { a[i] = l.get(i)[1]; b[i] = l.get(i)[2]; } models = new Models(a, b); }
    @Here boolean allows(Cycle c, long[] r, int edge) { for (int w = 0; w < all.length; w++) if (all[w] != 0 && (all[w] & ~c.step(r, edge, w)) != 0) return false; return true; }
    /** Whether a component with these tests, each of which holds somewhere in it, can satisfy a model. Without a <>[] it does then. */
    boolean may(long[] st, long[] sp) { return Models.within(all, sp) && models.may(st, sp); }
  }
  /** Possible error models: for each one the tests that have to hold for one state, and on one edge. They are asked one by one, and put together when that would have been faster. */
  static final class Models {
    private final long[][] state, step; private Few few; private boolean tried; private long looked;
    Models(long[][] state, long[][] step) { this.state = state; this.step = step; }
    /** Whether a component in which these tests hold, each of them somewhere, has all tests of a model. */
    boolean may(long[] st, long[] sp) {
      Few f = few; if (f == null && !tried && state.length >= MANY && looked > ONES * state.length) { tried = true; few = f = Few.of(state, step); if (Run.COUNTS) Run.count("temporal: " + state.length + " possible error models" + (f == null ? "" : " in " + f.size() + " places")); }
      if (f == null) return all(st, sp); boolean r = f.may(st, sp); if (Run.MACHINE == 2 && r != all(st, sp)) throw new IllegalStateException("the possible error models say " + r + " when they are put together"); return r;
    }
    private boolean all(long[] st, long[] sp) { int i = 0; while (i < state.length && !(within(state[i], st) && within(step[i], sp))) i++; looked += i; return i < state.length; }
    private static boolean within(long[] a, long[] b) { for (int i = 0; i < a.length; i++) if ((a[i] & ~b[i]) != 0) return false; return true; }
  }
  /** From so many models on they are put together, if each of them has been looked at so many times. `-Dstla.compile.models=N`, for tests: 1 for at once. */
  private static final int MANY = Integer.getInteger("stla.compile.models", 16), ONES = MANY < 16 ? -1 : 32;
  /**
   * Many possible error models. TLC writes strong fairness as <>[]~ENABLED <<A>>_v \/ []<><<A>>_v, and brings all of them together into a disjunctive normal form: that makes 2^N models out of N conditions. In blood-tla (docs/engine.md, "strong fairness") a condition stays one part. Here the models come from TLC, so they are put
   * together again: each one is a way from the first place to an end, through its tests, and what is the same from some place on is there only once. If the tests that never stand in the same model come one behind the other, N conditions need about N places.
   */
  static final class Few {
    /** For each place where its ways begin; for each way its test and the place behind it. A place comes behind all those that its ways lead to, so the first one is the last here. */
    private final int[] from, test, to; private final boolean[] end; private final int cut;
    private Few(int[] from, int[] test, int[] to, boolean[] end, int cut) { this.from = from; this.test = test; this.to = to; this.end = end; this.cut = cut; }
    /** Null if that is not shorter than the list, or if there are more tests than a word has bits. */
    static Few of(long[][] state, long[][] step) {
      int cut = state[0].length * 64, all = cut + step[0].length * 64, words = all / 64, n = state.length; long[][] with = new long[all][]; long[] m = new long[words];
      for (int i = 0; i < n; i++) { System.arraycopy(state[i], 0, m, 0, cut / 64); System.arraycopy(step[i], 0, m, cut / 64, words - cut / 64); for (int w = 0; w < words; w++) for (long b = m[w]; b != 0; b &= b - 1) { int x = w * 64 + Long.numberOfTrailingZeros(b); if (with[x] == null) with[x] = m.clone(); else for (int v = 0; v < words; v++) with[x][v] |= m[v]; } }
      // The order of the tests: those that never stand together, one behind the other. The first one gets the highest bit.
      int[] bit = new int[all], name = new int[64]; Arrays.fill(bit, -1); int k = 0;
      for (int x = 0; x < all; x++) if (with[x] != null && bit[x] < 0) { if (k > 62) return null; int head = k; name[bit[x] = 62 - k++] = x; for (; head < k; head++) { long[] y = with[name[62 - head]]; for (int z = 0; z < all; z++) if (with[z] != null && bit[z] < 0 && (y[z >> 6] >>> z & 1) == 0) { if (k > 62) return null; name[bit[z] = 62 - k++] = z; } } }
      long[] l = new long[n]; for (int i = 0; i < n; i++) { long r = 0; for (int w = 0; w < words; w++) for (long b = w < cut / 64 ? state[i][w] : step[i][w - cut / 64]; b != 0; b &= b - 1) r |= 1L << bit[w * 64 + Long.numberOfTrailingZeros(b)]; l[i] = r; } Arrays.sort(l);
      Parts1 p = new Parts1(l); if (p.place(0, n, -1L >>> 1) < 0) return null; int ways = 0; for (int[] q : p.places) ways += q.length / 2; if (ways > n) return null;
      int[] from = new int[p.places.size() + 1], test = new int[ways], to = new int[ways]; boolean[] end = new boolean[p.places.size()]; ways = 0;
      for (int i = 0; i < end.length; i++) { int[] q = p.places.get(i); end[i] = q[0] == 1; from[i] = ways; for (int j = 1; j < q.length; j += 2) { test[ways] = name[q[j]]; to[ways++] = q[j + 1]; } } from[end.length] = ways; return new Few(from, test, to, end, cut);
    }
    /** The places for a sorted list of models, each of them as bits. */
    private static final class Parts1 {
      private final long[] l; final List<int[]> places = new ArrayList<>(); /** The parts of the list that have a place already, by what is in them. */ private final Map<Long, List<long[]>> have = new HashMap<>();
      Parts1(long[] l) { this.l = l; }
      /** The place where the models from `lo` to `hi` go on. They have the same tests above those in `mask`. -1 if there are too many places. */
      int place(int lo, int hi, long mask) {
        long h = hi - lo; for (int i = lo; i < hi; i++) h = (h ^ l[i] & mask) * Pack.MIX + (h >>> 29); List<long[]> same = have.computeIfAbsent(h, x -> new ArrayList<>()); for (long[] x : same) if (x[1] - x[0] == hi - lo && equal(x, lo, hi, mask)) return (int) x[3];
        if (places.size() > l.length) return -1; int i = lo; while (i < hi && (l[i] & mask) == 0) i++; if (i > lo) return done(new int[] {1}, same, lo, hi, mask); // all tests are there: the other models here ask for more
        // The list is sorted, so the models with the highest test come last.
        int[] p = {0}; for (int z = hi; z > lo; ) { long b = Long.highestOneBit(l[z - 1] & mask); int y = z - 1; while (y > lo && (l[y - 1] & b) != 0) y--; int t = place(y, z, b - 1); if (t < 0) return -1; p = Arrays.copyOf(p, p.length + 2); p[p.length - 2] = Long.numberOfTrailingZeros(b); p[p.length - 1] = t; z = y; } return done(p, same, lo, hi, mask);
      }
      private int done(int[] p, List<long[]> same, int lo, int hi, long mask) { same.add(new long[] {lo, hi, mask, places.size()}); places.add(p); return places.size() - 1; }
      private boolean equal(long[] x, int lo, int hi, long mask) { int a = (int) x[0]; for (int i = lo; i < hi; i++) if ((l[a + i - lo] & x[2]) != (l[i] & mask)) return false; return true; }
    }
    /** Its places. */ int size() { return end.length; }
    boolean may(long[] st, long[] sp) {
      int n = end.length; boolean[] good = new boolean[n]; for (int i = 0; i < n; i++) { boolean g = end[i]; for (int j = from[i]; j < from[i + 1] && !g; j++) { int x = test[j]; g = good[to[j]] && ((x < cut ? st[x >> 6] : sp[x - cut >> 6]) >>> x & 1) != 0; } good[i] = g; }
      return good[n - 1];
    }
  }

  Live(LiveCheck l, Tool t) {
    tlc = l; tool = t; keyed = Keys.symmetric(t) || t.getViewSpec() != null; sides = new Side[l.getNumChecker()]; boolean tableau = false; Parts[][] st = new Parts[sides.length][], sp = new Parts[sides.length][];
    for (int i = 0; i < sides.length; i++) {
      Side s = sides[i] = new Side(l.getChecker(i), i); tableau |= s.tableau; table += s.tableau ? 3 : 2; st[i] = parts(s.o.getCheckState()); sp[i] = parts(s.o.getCheckAction());
      s.nodeTests = new Parts[s.nodes][]; for (int j = 0; j < s.nodes; j++) s.nodeTests[j] = parts(Parts.tests(s.o.getTableau().getNode(j)));
    }
    possible = quiet(st, sp); if (used && possible) for (Side s : sides) if (s.nodes > 0 && !s.small()) s.wide = new Wide(s, s.first());
    // With a tableau, TLC evaluates the steps of a state again when it gets another node later.
    used &= possible || !tableau;
    if (used) for (Side s : sides) {
      s.state = new int[st[s.number].length]; s.newState = number(st[s.number], stateTests, s.state); s.step = new int[sp[s.number].length]; s.newStep = number(sp[s.number], stepTests, s.step);
      if (possible) { for (Parts x : st[s.number]) Parts.number(x, ones, twos); for (Parts x : sp[s.number]) Parts.number(x, ones, twos); for (Parts[] y : s.nodeTests) for (Parts x : y) Parts.number(x, ones, twos); }
    }
    if (ordered || loud) for (Side s : sides) for (Parts[] y : s.nodeTests) for (Parts z : y) orderedNodes |= !pure(z, new Pure(tool));
    if (used && loud) {
      boolean[] one = loud(ones), two = loud(twos); for (Side s : sides) { for (Parts x : st[s.number]) loud(x, one, two); for (Parts x : sp[s.number]) loud(x, one, two); for (Parts[] y : s.nodeTests) for (Parts x : y) loudNodes |= loud(x, one, two); s.newState = s.state; s.newStep = s.step; }
      for (Parts x : stateTests) loud(x, one, two); for (Parts x : stepTests) loud(x, one, two);
    }
    stateWords = Records.words(stateTests.size()); stepWords = Records.words(stepTests.size()); int word = 0, shift = 0; boolean stop = false;
    if (used) for (Side s : sides) {
      if (shift > 0 && (s.wide != null || shift + s.nodes > NODES)) { word++; shift = 0; } stop |= s.watched = s.nodes > 0 && (s.stops || loud); s.group(stateWords, stepWords);
      if (s.wide != null) { s.wide.word = word; while (nodeTests.size() < word * 64) nodeTests.add(null); if (s.wide.tests.isEmpty()) nodeTests.add(null); for (Parts x : s.wide.tests) nodeTests.add(new Parts[] {x}); wides.put(word, s.wide); word += s.wide.words; continue; }
      s.word = word; s.shift = shift; shift += s.nodes;
      if (s.nodes > 0) { while (nodeTests.size() < word * 64 + s.shift) nodeTests.add(null); nodeTests.addAll(Arrays.asList(s.nodeTests)); }
    }
    nodeWords = nodeTests.size() + 63 >> 6; graph = new Records(stepTests.size(), stateTests.size(), nodeWords); int more = nodeWords; for (Side s : sides) if (s.wide != null && s.watched) { s.wide.reached = more; more += s.nodes + 63 >> 6; } reached = stop ? new Records(0, 0, more) : null; steps = new Bits(stepTests.size());
    starts = new long[nodeWords]; stopping = new long[nodeWords]; if (used) for (Side s : sides) if (s.nodes > 0 && s.wide == null) { long m = (s.first & s.all) << s.shift; starts[s.word] |= m; if (s.watched) stopping[s.word] |= m; }
    // Where there is no room for the graphs of all sides, TLC does everything itself from the start.
    if (keyed && possible) try { alike = new Alike[sides.length]; for (Side s : sides) alike[s.number] = new Alike(this, s); } catch (Alike.Full e) { alike = null; used = false; }
  }
  /** `-Dstla.compile.nodes=N`: at most so many nodes stand in a word if they are from several sides, for tests. */
  private static final int NODES = Math.min(64, Integer.getInteger("stla.compile.nodes", 64));
  /** `-Dstla.compile.wide=true`, for tests: every tableau counts as one with more nodes than a word has bits. */
  private static final boolean WIDE = Boolean.getBoolean("stla.compile.wide");
  /** What has to hold in a state for each node: the bit of a node in what is said about a state is its place here. For a large tableau each of its predicates stands here, see {@link Wide}. Null for bits that nobody needs. */
  final List<Parts[]> nodeTests = new ArrayList<>();
  /** The large tableaus, by the first word in which their bits stand; and the one to which a bit belongs, or null. */
  private final TreeMap<Integer, Wide> wides = new TreeMap<>(); Wide wide(int bit) { Map.Entry<Integer, Wide> e = wides.floorEntry(bit >> 6); return e == null || bit >> 6 >= e.getKey() + e.getValue().words ? null : e.getValue(); }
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
    for (Side s : sides) if (!s.small() && (keyed || !s.possible())) { used = false; return no("a large tableau: " + s.nodes + " nodes"); }
    // Each fingerprint works the view out, and here they are taken before the predicates.
    Pure p = new Pure(tool); if (tool.getViewSpec() != null && !p.of(tool.getViewSpec())) { used = false; return no("a view that somebody notices"); }
    if (quiet(st, sp, p)) return true; if (keyed) return false; p = new Pure(tool); p.ends = true; if (quiet(st, sp, p)) return ordered = true; p = new Pure(tool); p.ends = p.prints = true; return loud = quiet(st, sp, p);
  }
  private boolean quiet(Parts[][] st, Parts[][] sp, Pure p) {
    for (Side s : sides) { for (Parts x : st[s.number]) if (!pure(x, p)) return no(x); for (Parts x : sp[s.number]) if (!pure(x, p)) return no(x); for (Parts[] y : s.nodeTests) for (Parts x : y) if (!pure(x, p)) return no(x); }
    // An action or a constraint is only evaluated by TLC, and more often there than here. If it fails, it does so the first time.
    // Without a tableau TLC makes the next states of each state once, so the level of the state is the one that the search has. With one it makes them again when the state gets another node, and by then a longer way has led to it.
    boolean prints = p.prints, once = !keyed; for (Side s : sides) once &= !s.tableau; p = new Pure(tool); p.prints = prints; p.ends = true; p.level = once;
    for (Action a : tool.getActions()) if (!p.of(a.pred) || !p.all(a.con)) return no("an action that somebody notices: " + a.getName());
    for (tla2sany.semantic.ExprNode e : tool.getModelConstraints()) if (!p.of(e)) return no("a constraint that somebody notices");
    for (tla2sany.semantic.ExprNode e : tool.getActionConstraints()) if (!p.of(e)) return no("a constraint that somebody notices");
    return true;
  }
  /**
   * Whether TLC could print a warning again for something that is left out here, see {@link Hush}. Each predicate is evaluated here at least once where TLC evaluates it, and ends that if it warns. But TLC takes the fingerprints of the next states once
   * more for each way in which the properties can be wrong, with a view; and if a state gets a node of the tableau late, it makes the next states again.
   */
  boolean again() { if (!possible || !Hush.again()) return false; if (spots == null) spots(spots = new HashSet<>()); return Hush.again(spots); }
  private Set<String> spots;
  private void spots(Set<String> to) {
    Pure p = new Pure(tool); p.places = to; p.ends = true; boolean tableau = false; for (Side s : sides) tableau |= s.tableau; if (tool.getViewSpec() != null) p.of(tool.getViewSpec()); if (!tableau) return;
    for (Action a : tool.getActions()) if (p.of(a.pred)) p.all(a.con); for (tla2sany.semantic.ExprNode e : tool.getModelConstraints()) p.of(e); for (tla2sany.semantic.ExprNode e : tool.getActionConstraints()) p.of(e);
  }
  private boolean[] loud(List<Parts> l) { boolean[] r = new boolean[l.size()]; for (int i = 0; i < r.length; i++) { Pure p = new Pure(tool); p.ends = true; r[i] = !pure(l.get(i), p); } return r; }
  private static boolean loud(Parts x, boolean[] one, boolean[] two) { boolean r = false; for (Parts y : x.of) r |= loud(y, one, two); if (x.kind >= Parts.STATE) r = x.loud = (x.kind == Parts.STEP ? two : one)[x.number]; return r; }
  private static boolean pure(Parts x, Pure p) { if (x == null) return false; for (Parts y : x.of) if (!pure(y, p)) return false; return p.of(x.body) && p.of(x.sub) && (x.con == null || p.all(x.con)); }

  // ---------------------------------------------------------------- the graph

  /** For each state that is done its next states and what the tests say, and for all states with which nodes of the tableaux they go. */
  final Records graph; private final int nodeWords;
  /** Words like those about the nodes of a state: the nodes that a behavior can reach, if a side wants to know that. */
  private final Records reached;
  /** The initial states for which it is known with which nodes they go. For all others that are a next state of one that is done, it is known: their numbers are below `sure`. */
  private final BitSet asked = new BitSet(); private int sure; /** Whether this is known for all of them. */ private boolean certain;
  /** What is said about the steps of `Alike`, one after the other. */
  private Bits steps;
  /** How many initial states there are. They have the first numbers. */
  int inits;
  /** How many states are in the graph, how many of them TLC's own graph has, too, and how many there are at all; and how many initial states TLC's own graph has. */
  volatile int done; private int given, count, begun;
  /** Who has the states, if it is not TLC. */
  private volatile States states;
  /** The states as TLC has them; null while somebody else has them. */
  private Numbers numbers = new Numbers();
  /**
   * Words of memory that the graph has taken. It may take a quarter of the heap. If it needs more, TLC goes on with its own graph, which has the steps on the disk. But that one also has a table in memory, with an entry for each state and each side.
   * Where this table would take more than the graph here, to give up would only need more memory. Then the graph may take up to three eighths of the heap. `-Dstla.compile.graph.words=N`, for tests: N words in any case.
   */
  private long spent; private static final long WORDS = Long.getLong("stla.compile.graph.words", 0), LEAST = WORDS > 0 ? WORDS : Blocks.HEAP / 32, MOST = WORDS > 0 ? WORDS : Blocks.HEAP / 64 * 3;
  /** Words that TLC's table takes for a state, at least: an array of two numbers for each side with a tableau (`TableauNodePtrTable`), two words for each other one (`NodePtrTable`), without the places that are free. */
  private int table;
  private long limit() { return Math.max(LEAST, Math.min(MOST, (long) table * count)); }
  boolean take(long words) { if (spent + words > limit()) return false; spent += words; return true; }
  /** For tests: the graph never has more memory than was asked for, and that is never more than it may have. */
  private void check() { long n = graph.held() + (reached == null ? 0 : reached.held()); if (spent > limit() || n > spent) throw new IllegalStateException("the behavior graph has " + n + " words, but " + spent + " of " + limit() + " were counted"); }
  /** Room for so many states. False if there is no memory for that. */
  private boolean rows(long states) { if (states > Integer.MAX_VALUE - 64 || !take(graph.rows(states) + (reached == null ? 0 : reached.rows(states)))) return false; graph.room(states); if (reached != null) reached.room(states); return true; }
  /** Whether there is memory for more states that are done: their records take at most so many words, and `all` states can be new. */
  boolean fits(int words, int all) { return rows((long) count + all) && spent + graph.most(words) <= limit(); }
  /** Whether a search has to know after each state which nodes a behavior can have. */
  boolean stops() { return reached != null; }

  /** Whether a state goes with a node. */
  boolean goes(Side s, int k, int node) { return s.wide != null ? s.wide.goes(graph, k, node) : (consistent(s, k) >>> node & 1) != 0; }
  /** Whether a behavior can begin with it in an initial state. */
  boolean begins(Side s, int k, int node) { return s.wide != null ? node < s.wide.first && s.wide.starts.get(k, node, 1) != 0 : (begins(s, k) >>> node & 1) != 0; }
  /** Without a large tableau: the nodes that a state goes with. */
  long consistent(Side s, int k) { return graph.node(k, s.word) >>> s.shift & s.all; }
  /** The nodes that a behavior can begin with in an initial state, and a word with those of all sides. */
  long begins(Side s, int k) { return s.nodes == 0 ? 0 : begins(k, s.word) >>> s.shift & s.all; }
  long begins(int k, int word) { return graph.node(k, word) & starts[word]; }
  private long reached(Side s, int k) { return reached.node(k, s.word) >>> s.shift & s.all; }
  boolean used() { return used; }
  int count() { return count; }

  /** The next states of the present state, each once. */
  int[] list = new int[16]; int n;
  /** Which states are in the list: the number of this round and that of the state; and where they stand in it. */
  private long[] marks = new long[64]; private int[] place = new int[64]; private int round;
  /** The next one is another state. */
  void begin() { n = 0; closed = false; if (++round == 0) { Arrays.fill(marks, 0); round = 1; } }
  /** There is a next state that is inside of the constraints: a state that has a number, or that gets the next one. */
  boolean saw(int k) {
    if (k >= count) count = k + 1;
    if (n * 2 >= marks.length) { marks = new long[marks.length * 2]; place = new int[marks.length]; for (int i = 0; i < n; i++) { int q = find(list[i]); marks[q] = mark(list[i]); place[q] = i; } }
    int q = find(k); if (marks[q] == mark(k)) return false;
    if (n == list.length) list = Arrays.copyOf(list, n * 2);
    marks[q] = mark(k); place[q] = n; list[n++] = k; return true;
  }
  private long mark(int k) { return (long) round << 32 | k; }
  /** The place of a state in `marks`, or the free place for it. */
  private int find(int k) { long x = mark(k); int m = marks.length - 1, q = k * 0x9e3779b9 >>> 7 & m; while (marks[q] != x && marks[q] >>> 32 == (round & 0xffffffffL)) q = q + 1 & m; return q; }
  /** How many next states TLC has found so far, without the state itself if no action leads to it. */
  int found() { return closed && !own ? n - 1 : n; }

  /**
   * The present state is done, it has number `me`. This writes its record, but it only counts after `added`: first, somebody has to say with `tell` what the tests of states say about it, those of steps about each step,
   * and those of nodes about each next state that is not `known` yet. False if there is no memory for it.
   */
  boolean add(int me) {
    if (me != done) throw new IllegalStateException("a state out of turn");
    if (!closed) { int k = n; saw(me); own = n == k; closed = true; }
    int m = own ? n : n - 1, e = graph.each, z = 1 + (m + 1) * e + graph.states; if (!rows(count) || !take(graph.memory(z))) return false;
    if (work.length < z) work = new long[z * 2]; Arrays.fill(work, 0, z, 0); work[0] = m * e; for (int i = 0; i < m; i++) work[1 + i * e] = list[i]; work[1 + m * e] = me;
    long p = graph.put(work, 0, z); graph.set(me, p); record = graph.part(p); base = (int) p; self = base + 1 + m * e; return true;
  }
  /** The record of the present state: the piece, where it begins, and where the step to itself stands. */
  private long[] record = new long[0], work = new long[64]; private int base, self; private boolean own, closed;
  boolean known(int k) { return k < inits ? nodeWords == 0 || asked.get(k) : k < sure; }
  void know(int k) { if (k < inits || k < roomy) asked.set(k); }
  /** What `size` tests say about the state `me`, from number `test` on; about the step to number `x` of the list; or about the nodes of state `k`, from bit `test` of what is said about them on. */
  void state(int test, long bits) { record[self + graph.each + test / Records.WORD] |= bits << test % Records.WORD; }
  void step(int x, int test, long bits) { if (x == n - 1 && !own) put(test, bits, self); else { put(test, bits, base + 1 + x * graph.each); if (own && list[x] == done) put(test, bits, self); } }
  private void put(int test, long bits, int at) { if (graph.packed) record[at] |= bits << Records.LOW + test; else record[at + 1 + test / Records.WORD] |= bits << test % Records.WORD; }
  /** All that the tests say about the steps of the present state is written down now. */
  void said() { if (stepWords == 0) return; for (int i = base + 1; i <= self; i += graph.each) record[i] |= Records.SAID; }
  // What a step says is only needed between two states of one component, and most steps lead from one to another. So nobody works it out while the search runs, see `Tests.late`: whoever needs it asks for it with `settle`, and then calls `settled` before the first look at it.
  /** What the tests say about the first `n` of these steps, see `Tests.late`. */ interface Late { long[] of(long[] steps, int n); }
  private Late late; void late(Late l) { late = l; }
  /** The steps that somebody has asked for, see `Steps.step`, and where their records stand. */ private static final int ASKS = 1 << 12; private long[] asks = new long[0]; private long[][] asksIn = new long[0][]; private int[] asksAt = new int[0]; private int asking;
  /** What the tests say about the step at `i` of the record `r` of state `k` has to be known soon. */
  void settle(int k, long[] r, int i) {
    if (stepWords == 0 || (r[i] & Records.SAID) != 0) return; if (asks.length == 0) { asksIn = new long[ASKS][]; asksAt = new int[ASKS]; asks = new long[ASKS]; } if (asking == ASKS) settled();
    asks[asking] = Steps.step(k, (int) r[i], other(k)); asksIn[asking] = r; asksAt[asking++] = i;
  }
  /** All that somebody has asked for is known from here on. */
  void settled() {
    int n = asking; if (n == 0) return; asking = 0; long[] w = late.of(asks, n);
    for (int j = 0, p = 0; j < n; j++, p += stepWords) { long[] r = asksIn[j]; int i = asksAt[j]; asksIn[j] = null; if ((r[i] & Records.SAID) != 0) continue; if (graph.packed) r[i] |= w[p] << Records.LOW; else System.arraycopy(w, p, r, i + 1, stepWords); r[i] |= Records.SAID; settled++; }
  }
  /** Whether a state has a step to another one. */ private int otherOf = -1; private boolean otherIs;
  private boolean other(int k) { if (k == otherOf) return otherIs; otherOf = k; long p = graph.at(k); long[] r = graph.part(p); int i = (int) p + 1; for (int z = i + (int) r[i - 1]; i < z; i += graph.each) if ((int) r[i] != k) return otherIs = true; return otherIs = false; }
  /** The same for all steps from the states that are done. */
  void settle() { if (!used || stepWords == 0 || late == null || alike != null) return; for (int k = whole; k < done; k++) { long p = graph.at(k); long[] r = graph.part(p); int i = (int) p + 1; for (int z = i + (int) r[i - 1]; i <= z; i += graph.each) settle(k, r, i); } settled(); whole = done; }
  /** States below this one have all of it. For the report: how many steps were worked out late. */ private int whole; private long settled;
  void node(int k, int bit, long bits) { graph.node(k, bit >> 6, bits << bit); }
  /** All of this has been said. False if TLC ends the search here, because a behavior has come to a point from which on nothing matters. */
  boolean added(int me) { if (stopped) return false; for (Side s : sides) if (s.watched && !reach(s, me)) { stopped = true; return false; } sure = count; done = me + 1; return true; }
  /** Whether TLC has to put the present state into its own graph. */
  private boolean stopped;
  /** The search has done the states below number `to`, and has written down their records itself, as {@link Graph} describes it. There has to be room (`fits`). */
  void done(long[] w, Graph g, int to) {
    if (!certain) { if (nodeWords > 0 && asked.nextClearBit(0) < inits) throw new IllegalStateException("an initial state, and nobody knows with which nodes it goes"); certain = true; }
    g.check(w); int a = g.from, z = (int) w[Loop.FROM], me = done, all = (int) w[Loop.START], i = a + g.room(); if (to == me) return; if (all < count) throw new IllegalStateException("fewer states than before");
    for (int k = count; k < all; k++) for (int j = 0; j < nodeWords; j++) graph.node(k, j, w[i++]);
    spent += graph.memory(z - a); long p = graph.put(w, a, z - a) - a; for (i = a; i < z; i += 1 + (int) w[i] + graph.each + graph.states) graph.set(me++, p + i);
    if (me != to || i != z) throw new IllegalStateException("records of other states"); sure = count = all; done = me;
  }
  /** The next states of a state that is not done yet, as far as the search has found them. `all`: it has found all of them. `to` gets each of their numbers, and whether it comes for the first time; or null. */
  void begun(long[] w, Graph g, boolean all, Found to) { int a = (int) w[Loop.FROM] + 1; begin(); for (int z = all ? a + (int) w[a - 1] : (int) w[Loop.EDGE]; a < z; a += graph.each) { boolean first = saw((int) w[a]); if (to != null) to.state((int) w[a], first); } }
  interface Found { void state(int number, boolean first); }

  /** The next states of a state that is done, for TLC: each once, in the order in which they were found. The state itself comes last if no step leads to it. */
  private static final class Next { final int k; long[] r; int[] to, at; int n, state; boolean own; Next(int k) { this.k = k; } }
  private Next next(int k) {
    Next x = new Next(k); long p = graph.at(k); long[] r = x.r = graph.part(p); int a = (int) p + 1, z = a + (int) r[a - 1], e = graph.each, m = (z - a) / e + 1; x.to = new int[m]; x.at = new int[m]; x.state = z + e; Set<Integer> had = m > 32 ? new HashSet<>() : null;
    for (int i = a; i < z; i += e) { int to = (int) r[i], j = 0; if (had != null) { if (!had.add(to)) continue; } else { while (j < x.n && x.to[j] != to) j++; if (j < x.n) continue; } x.own |= to == k; x.to[x.n] = to; x.at[x.n++] = i; }
    if (!x.own) { x.to[x.n] = k; x.at[x.n++] = z; } return x;
  }

  /** TLC's `SetOfStates` for the next states of a state: how many places it has in the end, if it begins with `m` times 16. The state itself comes last, also if it is there already. */
  static int grown(int n, boolean own, int m) { int l = m * 16, t = l / 2; for (int i = 0; i < n; i++) if (i >= t) { l = wider(l); t = l / 2; } return own && n >= t ? wider(l) : l; }
  private static int wider(int l) { return (int) Math.min(2L * l + 1, Integer.MAX_VALUE); }
  private static int more(int n, boolean own, int m) { return n >= m * 8 && grown(n, own, m) > m * 16 ? m + 1 : m; }
  /** The `multiplier` of TLC's worker: after the first `counted` states, and after the states that TLC's own graph has. */
  private int places = 1, placesGiven = 1, counted;
  int places() { if (alike == null) for (; counted < done; counted++) { Next x = next(counted); places = more(x.n, x.own, places); } return places; }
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
    if (s.wide != null) return reach(s.wide, s.nodes, me);
    open = 0; around(s, me, reached(s, me), me); if (loud && open > 0) return false;
    while (open > 0) { open--; int k = where[open]; long m = todo[open], in = consistent(s, k) & s.ends; for (long x = m; x != 0; x &= x - 1) if ((s.next[Long.numberOfTrailingZeros(x)] & in) != 0) return false; around(s, k, m, me); }
    return true;
  }
  private void around(Side s, int k, long nodes, int me) {
    long next = s.after(nodes); if (next == 0) return; long p = graph.at(k); long[] r = graph.part(p); int i = (int) p + 1;
    for (int z = i + (int) r[i - 1]; i <= z; i += graph.each) {
      int to = (int) r[i]; long add = consistent(s, to) & next & ~reached(s, to); if (add == 0) continue;
      reached.node(to, s.word, add << s.shift); if (to > me) continue;
      if (open == where.length) { where = Arrays.copyOf(where, open * 2); todo = Arrays.copyOf(todo, open * 2); } where[open] = to; todo[open++] = add;
    }
  }

  /** The same for a large tableau, node by node. */
  private boolean reach(Wide w, int nodes, int me) {
    open = 0; for (int t = 0; t < nodes; t++) if (got(w, me, t)) around(w, me, t, me); if (loud && open > 0) return false;
    while (open > 0) { open--; int k = where[open], t = (int) todo[open]; for (int u : w.next[t]) if (w.ends[u]) return false; around(w, k, t, me); }
    return true;
  }
  private boolean got(Wide w, int k, int node) { return (reached.node(k, w.reached + (node >> 6)) >>> node & 1) != 0; }
  private void around(Wide w, int k, int t, int me) {
    long p = graph.at(k); long[] r = graph.part(p); int i = (int) p + 1;
    for (int z = i + (int) r[i - 1]; i <= z; i += graph.each) {
      int to = (int) r[i]; for (int u : w.next[t]) {
        if (got(w, to, u) || !w.goes(graph, to, u)) continue; reached.node(to, w.reached + (u >> 6), 1L << u); if (to > me) continue;
        if (open == where.length) { where = Arrays.copyOf(where, open * 2); todo = Arrays.copyOf(todo, open * 2); } where[open] = to; todo[open++] = u;
      }
    }
  }

  // ---------------------------------------------------------------- the states as TLC has them

  @Override public void addInitState(ITool t, TLCState s, long fp) {
    tlc.addInitState(t, s, fp); if (!used) return;
    if (done > 0 || numbers.find(fp) >= 0 || !take(numbers.needs()) || !rows(count + 1) || !starts(count + 1)) { end(); return; } // nothing is done yet, so TLC's graph has all
    int k = numbers.add(fp); begun = inits = count = k + 1;
    for (Side x : sides) if (x.nodes > 0) { LongVec v = x.checker.getDiskGraph().getInitNodes(); long m = 0; for (int i = x.begun; i < v.size(); i += 2) if (x.wide != null) begin(x, k, (int) v.elementAt(i + 1)); else m |= 1L << v.elementAt(i + 1); x.begun = v.size(); if (x.wide == null) begin(x, k, m); }
    if (alike != null) for (Side x : sides) if (!alike[x.number].init(k, begins(x, k))) { end(); return; }
  }
  // Somebody else has found the other initial states: `n` in all. Before they count, it has to be said with `begin` which nodes a behavior can begin with in each of them. TLC's own graph gets them when it is needed.
  /** Whether that is possible: nobody has done a state yet, and there is memory. */
  boolean room(int n) { if (!used || !possible || keyed || done > 0 || states != null || n < count || !rows(n) || !starts(n)) return false; roomy = n; return true; }
  /** Room for the nodes with which behaviors begin in so many initial states, for large tableaus. */
  private boolean starts(long n) { for (Wide w : wides.values()) { if (!take(w.starts.needs(n))) return false; w.starts.room(n); } return true; }
  int inits() { return inits; }
  /** Whether an action leads from the present state to itself. */
  boolean own() { return own; }
  /** `m`: the nodes that the initial state `k` is consistent with, at least all with which a behavior can begin. These are written down with the nodes of the state, also if nobody knows yet whether it goes with others, too: see `known`. */
  void begin(Side s, int k, long m) { m = (m & s.first) << s.shift; graph.node(k, s.word, m); if (s.watched) reached.node(k, s.word, m); }
  /** The same for one node of a large tableau. */
  void begin(Side s, int k, int node) { s.wide.starts.set(k, node, 1, 1); if (s.watched) reached.node(k, s.wide.reached + (node >> 6), 1L << node); }
  /** The same for the initial states from number `from` up to `to`, and all sides at once: `w` has one word for each state and each entry of `bit`, which says the number of the first node that this word is about. */
  void begin(int from, int to, int[] bit, long[] w) {
    for (int k = from, i = 0; k < to; k++) { for (int b : bit) { int j = b >> 6; long m = w[i++] << b; graph.node(k, j, m); if (reached != null) reached.node(k, j, m & stopping[j]); } if (!wides.isEmpty()) for (Side s : sides) if (s.wide != null) for (int j = 0; j < s.wide.first; j++) if (s.wide.goes(graph, k, j)) begin(s, k, j); }
    asked.set(from, to);
  }
  /** Words with the nodes with which a behavior can begin, of all sides, and of those that want to know at once what a behavior can reach. */
  private final long[] starts, stopping;
  void begun(int n) { inits = count = n; }
  /** What was said about the states from number `from` on does not count: TLC finds them itself. */
  void forget(int from) { asked.clear(from, Math.max(from, roomy)); for (int k = from; k < roomy; k++) { graph.clear(k); if (reached != null) reached.clear(k); for (Wide w : wides.values()) w.starts.clear(k); } roomy = 0; }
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
  void back(long[][] fp) { if (states != null) { states = null; numbers = new Numbers(); } for (long[] p : fp) for (long x : p) { spent += numbers.needs(); numbers.add(x); } }

  /** What TLC says to a test about the state `s`, or about the step to `y`. Each part is evaluated once for a state and a step, when it has its turn: `one` and `two` have 0 for a part that has not been evaluated, 1 for false, 2 for true. */
  static boolean say(Parts x, ITool t, TLCState s, TLCState y, byte[] one, byte[] two) {
    switch (x.kind) {
      case Parts.BOOL: return x.value;
      case Parts.NOT: return !say(x.of[0], t, s, y, one, two);
      case Parts.AND: for (Parts z : x.of) if (!say(z, t, s, y, one, two)) return false; return true;
      case Parts.OR: for (Parts z : x.of) if (say(z, t, s, y, one, two)) return true; return false;
      default: { byte[] l = x.kind == Parts.STEP ? two : one; if (x.loud) return loud(x, t, s, y, l); if (l[x.number] == 0) l[x.number] = (byte) (x.node.eval(t, s, y) ? 2 : 1); else if (Run.MACHINE == 2) again(x, t, s, y, l[x.number] == 2); return l[x.number] == 2; }
    }
  }
  /** For tests, with `-Dstla.compile.machine=2`: TLC asks this part again here, and has to get the same answer. If it can be another one, this graph isn't TLC's, and a rule is missing in `Keys.tells`. */
  private static void again(Parts x, ITool t, TLCState s, TLCState y, boolean r) { int o = Hush.mute(); try { if (x.node.eval(t, s, y) != r) throw new IllegalStateException("a part of a temporal property was " + r + ", and isn't any more: " + x.node + "\nfor " + s + (x.kind == Parts.STEP ? "\nand " + y : "")); } finally { Hush.back(o); } twice++; }
  /** How many answers were compared that way; a run in which none was proves nothing. */ static long twice;
  /** The same for the fingerprints of the next states: TLC takes them once more behind all questions. */
  private void again(SetOfStates next, int n, int[] in) { for (int i = 0; i < n; i++) { TLCState y = next.next(); if (numbers.find(y.fingerPrint()) != list[in[i]]) throw new IllegalStateException("a state has another fingerprint behind the questions of the temporal properties:\n" + y); twice++; } next.resetNext(); }
  /** The same for one that can print: what it has printed for these states comes once more. `printed`: by the list with the answers, and by its number. All of this only counts for one state, see `hush`. */
  private static boolean loud(Parts x, ITool t, TLCState s, TLCState y, byte[] l) {
    String[][] p = printed.get().computeIfAbsent(l, k -> new String[l.length][]); int n = x.number; if (l[n] != 0) { Hush.again(p[n]); return l[n] == 2; }
    int a = Hush.held(); boolean r = x.node.eval(t, s, y); l[n] = (byte) (r ? 2 : 1); p[n] = Hush.since(a); return r;
  }
  private static final ThreadLocal<IdentityHashMap<byte[], String[][]>> printed = ThreadLocal.withInitial(IdentityHashMap::new);
  /** Before the predicates about a state are evaluated: whatever they print is held back until `Hush.release`. */
  static ArrayList<String> hush() { printed.get().clear(); return Hush.hold(); }
  /** What TLC has said to the predicates of a large tableau for state `k`. */
  private void said(Wide w, int k, byte[] one) { for (int i = 0; i < w.words; i++) graph.node(k, w.word + i, w.said(64 * i, 64, one)); }
  /** `LiveCheck.addNextState`: TLC evaluates the predicates, in its own order. What they say goes into the graph here. */
  @Override public void addNextState(ITool t, TLCState s, long fp, SetOfStates next) throws IOException {
    if (states != null) throw new IllegalStateException("a state that TLC does not have");
    if (used && (tlc2.value.impl.Foreign.any || again())) alone();
    if (used && over && stopped && possible && alike == null && !closed && numbers.find(fp) == done) { if (tried || !last(t, s, next)) { alone(); tlc.addNextState(t, s, fp, next); } return; }
    int me = used ? numbers.find(fp) : -1;
    if (used && alike != null) { if (!stopped && me == done && alike(t, s, me, next)) return; alone(); }
    if (used && (stopped || me != done || !add(me) || next.size() != n)) alone();
    if (!used) { tlc.addNextState(t, s, fp, next); return; }
    int[] in = new int[n]; for (int i = 0; i < n; i++) { int k = numbers.find(next.next().fingerPrint()); in[i] = place[find(k)]; if (list[in[i]] != k) throw new IllegalStateException("another next state"); } next.resetNext();
    byte[] saysOne = null; byte[][] saysTwo = null, saysNode = null; if (possible) { saysOne = new byte[ones.size()]; saysTwo = new byte[n][twos.size()]; saysNode = new byte[n][ones.size()]; }
    int old = possible ? Hush.stop() : Hush.PRINT; ArrayList<String> before = loud ? hush() : null; boolean print = loud;
    try { for (Side x : sides) {
      try {
        if (possible) {
          for (int i = 0; i < n; i++) { TLCState y = next.next(); byte[] two = saysTwo[i]; for (int j : x.newStep) if (say(stepTests.get(j), t, s, y, saysOne, two)) step(in[i], j, 1); } next.resetNext();
          for (int j : x.newState) if (say(stateTests.get(j), t, s, null, saysOne, null)) state(j, 1);
          for (int j = 0; j < x.nodes; j++) { for (int i = 0; i < n; i++) { TLCState y = next.next(); if (known(list[in[i]]) && !loudNodes) continue; boolean r = true; for (Parts z : x.nodeTests[j]) if (!(r = say(z, t, y, null, saysNode[i], null))) break; if (r && x.wide == null) node(list[in[i]], x.word * 64 + x.shift + j, 1); } next.resetNext(); }
          if (x.wide != null) for (int i = 0; i < n; i++) if (!known(list[in[i]])) said(x.wide, list[in[i]], saysNode[i]);
        } else {
          LiveExprNode[] l = x.o.getCheckAction();
          for (int i = 0; i < n; i++) { TLCState y = next.next(); for (int j = 0; j < l.length; j++) if (l[j].eval(t, s, y)) step(in[i], x.step[j], 1); } next.resetNext();
          l = x.o.getCheckState(); for (int j = 0; j < l.length; j++) if (l[j].eval(t, s, null)) state(x.state[j], 1);
        }
      } catch (Throwable e) {
        if (possible) { boolean w = Hush.stopped(); Hush.back(old); if (w) { if (loud) { print = false; Hush.release(before, false); } next.resetNext(); alone(); tlc.addNextState(t, s, fp, next); return; } }
        // TLC has added the state for the orders of solution in front of this one.
        next.resetNext(); give(); Next z = next(me); int[] o = order(z, placesGiven); for (Side y : sides) if (y.number < x.number) give(y, z, o); end(); throw e;
      }
      if (x.watched && !reach(x, me)) { Hush.back(old); if (loud) { print = false; Hush.release(before, false); } alone(); tlc.addNextState(t, s, fp, next); return; }
    } } finally { if (possible) Hush.back(old); if (print) Hush.release(before, true); }
    if (Run.MACHINE == 2) again(next, n, in); said(); for (int i = 0; i < n; i++) know(list[i]);
    sure = count; done = me + 1;
  }

  /** For `Worker`: the search has ended with an error, and nobody will look at the graph any more. */
  public void over() { over = true; }
  private boolean over;
  /**
   * The state in which the search has ended. TLC still puts it into its graph, and that can only be noticed if something fails or warns then, or if a behavior comes to a point from which on nothing matters: that is one more error. TLC may make all
   * next states of this state again for that, also those behind the error. So all of them are looked at here, more than TLC does. If nothing happens, TLC's own graph is not needed, and it can have many millions of steps. False if TLC has to do it.
   */
  private boolean last(ITool t, TLCState s, SetOfStates next) {
    if (loud || ordered) return false;
    Map<Long, Integer> numbered = states == null ? null : new HashMap<>();
    int old = Hush.stop(); try {
      SetOfStates all = new SetOfStates(64); for (int i = next.size(); i > 0; i--) { TLCState y = next.next(); all.put(y.fingerPrint(), y, tool); } next.resetNext();
      for (Action a : t.getActions()) { StateVec v = t.getNextStates(a, s); for (int i = 0; i < v.size(); i++) { TLCState y = v.elementAt(i); if (!t.isGoodState(y)) return false; if (t.isInModel(y) && t.isInActions(s, y)) all.put(y.fingerPrint(), y, tool); } }
      int me = done, m = all.size(); TLCState[] l = new TLCState[m]; for (int i = 0; i < m; i++) { l[i] = all.next(); long fp = l[i].fingerPrint(); int k; if (numbered != null) { k = states.number(l[i]); if (k < 0) k = count; numbered.put(fp, k); } else { k = numbers.find(fp); if (k < 0) { if (!take(numbers.needs())) return false; k = numbers.add(fp); } } saw(k); }
      if (!add(me) || n != m) return false; byte[] one = new byte[ones.size()];
      for (TLCState y : l) {
        int k = numbered != null ? numbered.get(y.fingerPrint()) : numbers.find(y.fingerPrint()), at = place[find(k)]; byte[] two = new byte[twos.size()], node = new byte[ones.size()]; boolean known = known(k);
        for (Side x : sides) { for (int j : x.newStep) if (say(stepTests.get(j), t, s, y, one, two)) step(at, j, 1); if (!known && x.wide != null) { x.wide.say(t, y, node); said(x.wide, k, node); } else if (!known) for (int j = 0; j < x.nodes; j++) { boolean r = true; for (Parts z : x.nodeTests[j]) if (!(r = say(z, t, y, null, node, null))) break; if (r) node(k, x.word * 64 + x.shift + j, 1); } }
      }
      said(); for (Side x : sides) for (int j : x.newState) if (say(stateTests.get(j), t, s, null, one, null)) state(j, 1);
      for (Side x : sides) if (x.stops && !reach(x, me)) return false; end(); Run.count("the last state, without TLC's graph"); return true;
    } catch (RuntimeException | StackOverflowError | OutOfMemoryError e) { Hush.failed(); return false; } finally { next.resetNext(); Hush.back(old); }
  }

  /** The same while the store has the states: `s` is the present one. If TLC has to do it, what the search has found so far stays as it was. Nobody looks a second time: which nodes a behavior can reach is written down by now, so nothing would be new. */
  private boolean tried;
  boolean ended(ITool t, TLCState s) {
    tried = true; int had = count; int[] l = Arrays.copyOf(list, n); SetOfStates next = new SetOfStates(16); next.put(s.fingerPrint(), s, tool); if (last(t, s, next)) return true;
    count = had; begin(); for (int k : l) saw(k); return false;
  }

  // ---------------------------------------------------------------- with a view or symmetry

  /** What is said about steps of `Alike`: `steps` has it, one after the other. */
  private int told;
  int tell(long[] w) { if (!take(steps.needs(told + 1L))) throw new OutOfMemoryError(); steps.room(told + 1L); for (int i = 0; i < w.length; i++) steps.set(told, i * Records.WORD, Math.min(Records.WORD, stepTests.size() - i * Records.WORD), w[i]); return told++; }
  long about(int k, int word) { return steps.get(k, word * Records.WORD, Math.min(Records.WORD, stepTests.size() - word * Records.WORD)); }
  boolean said(int k, int test) { return steps.get(k, test, 1) != 0; }
  /** A state is done: `n` has its next states in the order in which TLC goes through its set, which has `places` places. False if TLC has to do this itself. */
  boolean add(int me, Alike.Near n, Alike.Source source, int places) {
    for (Alike a : alike) a.mark();
    for (Alike a : alike) if (!a.add(me, n, source, count)) { for (Alike b : alike) b.undo(); stopped = true; return false; }
    if (places > this.places * 16) this.places++; done = me + 1; return true;
  }
  /**
   * Whether nothing fails. With a VIEW or a SYMMETRY, TLC may not have sorted what is in a state, and whoever asks the formulas about it does that. TLC asks them, too, but in another order: if one fails, it has sorted less than we have, and a trace or a text shows that. So copies are asked first, and TLC's own states only if all of them have an answer. Then TLC would have
   * asked all of that as well. A state in which everything is sorted needs no copy, and one that can't be copied is asked itself.
   */
  private boolean tried(ITool t, TLCState s, SetOfStates next) {
    boolean loose = Exact.loose(s); for (int i = next.size(); i > 0; i--) loose |= Exact.loose(next.next()); next.resetNext(); if (!loose) return true;
    try { TLCState c = Exact.apart(s); byte[] one = about(t, c).one; for (int i = next.size(); i > 0; i--) { TLCState y = Exact.apart(next.next()); nodes(t, y); steps(t, c, y, one); } return true; } catch (RuntimeException | StackOverflowError e) { return false; } finally { next.resetNext(); }
  }
  /** The same with TLC's own objects. */
  private boolean alike(ITool t, TLCState s, int me, SetOfStates next) {
    int old = Hush.stop(); try {
      if (!tried(t, s, next)) { Hush.failed(); return false; }
      Alike.Near n = about(t, s); for (int i = next.size(); i > 0; i--) if (!step(t, s, next.next(), n)) { next.resetNext(); return false; } next.resetNext();
      if (!add(me, n, source(t, w -> (TLCState) w), next.capacity())) return false; if (Run.MACHINE == 2) again(t, s, n); return true;
    } catch (RuntimeException | StackOverflowError | OutOfMemoryError e) { if (Run.MACHINE == 2 && e instanceof IllegalStateException) throw e; Hush.failed(); next.resetNext(); return false; } finally { Hush.back(old); } // TLC finds the error again
  }
  /** Whether the same was said under both of these numbers. */
  private boolean told(int a, int b) { for (int i = 0; i < stepTests.size(); i++) if (steps.get(a, i, 1) != steps.get(b, i, 1)) return false; return true; }
  /** For tests, like the other two: once all questions are there, each of them gives the same again, and each next state has the same fingerprint. */
  private void again(ITool t, TLCState s, Alike.Near n) {
    Alike.Near m = about(t, s); if (!Arrays.equals(m.state, n.state) || !Arrays.equals(m.nodes, n.nodes) || !told(m.self, n.self)) throw new IllegalStateException("a part of a temporal property has another answer now for the state\n" + s);
    for (int i = 0; i < n.n; i++) { TLCState y = (TLCState) n.who[i]; if (!Arrays.equals(nodes(t, y), n.next[i]) || !told(tell(steps(t, s, y, n.one)), n.step[i])) throw new IllegalStateException("a part of a temporal property has another answer now for the step from\n" + s + "\nto\n" + y); if ((states != null ? states.number(y) : numbers.find(y.fingerPrint())) != n.to[i]) throw new IllegalStateException("a state has another fingerprint behind the questions of the temporal properties:\n" + y); twice += 3; }
    twice++;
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
    byte[] one = new byte[ones.size()]; long[] st = new long[stateWords]; for (int i = 0; i < stateTests.size(); i++) if (say(stateTests.get(i), t, s, null, one, null)) st[i / Records.WORD] |= 1L << i % Records.WORD;
    Alike.Near n = new Alike.Near(st, nodes(t, s), tell(steps(t, s, s, one))); n.one = one; return n;
  }
  private long[] nodes(ITool t, TLCState s) { byte[] one = new byte[ones.size()]; long[] r = new long[sides.length]; for (Side x : sides) for (int i = 0; i < x.nodes; i++) { boolean k = true; for (Parts p : x.nodeTests[i]) if (!(k = say(p, t, s, null, one, null))) break; if (k) r[x.number] |= 1L << i; } return r; }
  private long[] steps(ITool t, TLCState s, TLCState y, byte[] one) { byte[] two = new byte[twos.size()]; long[] r = new long[stepWords]; for (int i = 0; i < stepTests.size(); i++) if (say(stepTests.get(i), t, s, y, one, two)) r[i / Records.WORD] |= 1L << i % Records.WORD; return r; }
  /** Puts a next state of `s` into the list. False if the search has not found it: with a view, that is possible. */
  private boolean step(ITool t, TLCState s, TLCState y, Alike.Near n) { States o = states; int k = o != null ? o.number(y) : numbers.find(y.fingerPrint()); if (k < 0) return false; n.add(k, y, nodes(t, y), tell(steps(t, s, y, n.one))); return true; }

  // ---------------------------------------------------------------- to TLC

  /** For `Exact`: what TLC asks the formulas about a state and its next states, see `LiveCheck.asks`; and about an initial state. */
  static void asks(tlc2.tool.liveness.ILiveCheck l, ITool t, TLCState s, SetOfStates next) { LiveCheck c = l instanceof Live ? ((Live) l).tlc : l instanceof LiveCheck ? (LiveCheck) l : null; if (c == null) return; if (next == null) c.asks(t, s); else c.asks(t, s, next); }

  /** TLC's own graph gets all states that are done, in the order and with the edges in the order that it would have. */
  private void give() throws IOException {
    if (alike != null) { for (Alike a : alike) a.give(k -> numbers.get(k), done); given = done; placesGiven = places; return; }
    for (; begun < inits; begun++) for (Side s : sides) {
      AbstractDiskGraph g = s.checker.getDiskGraph(); long f = numbers.get(begun); if (!s.tableau) { g.addInitNode(f, -1); continue; }
      for (int t = 0, m = s.first(); t < m; t++) if (begins(s, begun, t)) { g.addInitNode(f, t); ((TableauDiskGraph) g).recordNode(f, t); }
    }
    for (; given < done; given++) {
      int k = given; Next x = next(k); int[] o = order(x, placesGiven); placesGiven = more(x.n, x.own, placesGiven); for (Side s : sides) give(s, x, o);
      if (k + 1 == checked) for (Side s : sides) s.checker.getDiskGraph().recordSize();
    }
  }
  private int[] order(Next x, int m) { long[] f = new long[x.n]; for (int i = 0; i < f.length; i++) f[i] = numbers.get(x.to[i]); return order(f, x.n, x.own, m); }
  private void give(Side s, Next x, int[] o) throws IOException { if (s.tableau) tableau(s, x, o); else plain(s, x, o); }
  /** Whoever needs TLC's own graph gets it. */
  private void complete() throws IOException { if (!used) return; States s = states; if (s != null) { settle(); s.leave(); } give(); }
  /** From here on TLC goes on alone. */
  private void alone() throws IOException { complete(); end(); Run.count("alone after " + given); }
  /** From here on several workers put states into the graph: that is only made for one. */
  void release() throws IOException { if (used) alone(); }
  /**
   * The same when an error is out with its trace already, and the others only go on for the numbers of states, see `Turns.goOn`. Nobody looks at the graph any more then, so TLC doesn't get it: with 12,000 states and a tableau that took half a second. TLC's own one begins empty, with the states that come now. So the predicates of a tableau are evaluated for
   * fewer states, which nobody can notice if none of them prints or fails. For a checkpoint, for `-continue`, and if somebody wants to know what is in the graph, TLC gets it.
   */
  void forget() throws IOException {
    if (!used) return; if (!possible || loud || ordered || TLCGlobals.continuation || TLCGlobals.chkptExplicitlyEnabled() || STATISTICS) { alone(); return; } if (states != null) throw new IllegalStateException("a graph without its states"); forgot = true; end(); Run.count("TLC goes on without the graph, after an error");
  }
  private boolean forgot; private static final boolean STATISTICS = Boolean.getBoolean(Liveness.class.getPackage().getName() + ".statistics");
  private void there() { if (forgot) throw new IllegalStateException("the graph is gone"); }
  private void end() { used = false; numbers = null; steps = null; alike = null; graph.drop(); }

  /** What the tests of a side say about a state, and about a step, as TLC writes them down. */
  private boolean[] about(Side s, Next x) { boolean[] r = new boolean[s.state.length]; for (int i = 0; i < r.length; i++) r[i] = (x.r[x.state + s.state[i] / Records.WORD] >>> s.state[i] % Records.WORD & 1) != 0; return r; }
  private BitVector edge(Side s, Next x, int e) { BitVector r = new BitVector(s.step.length); for (int i = 0; i < s.step.length; i++) if ((graph.step(x.r, x.at[e], s.step[i] / Records.WORD) >>> s.step[i] % Records.WORD & 1) != 0) r.set(i); return r; }
  /** `LiveChecker.addNextState` */
  private void plain(Side s, Next y, int[] o) throws IOException {
    DiskGraph g = (DiskGraph) s.checker.getDiskGraph(); GraphNode x = g.getNode(numbers.get(y.k)); x.setCheckState(about(s, y)); int left = o.length;
    for (int i : o) { long f = numbers.get(y.to[i]); if (g.getPtr(f) == -1 || !x.transExists(f, -1)) x.addTransition(f, -1, s.state.length, s.step.length, edge(s, y, i), 0, left); left--; }
    x.realign(); g.addNode(x);
  }
  /** `TableauLiveChecker.addNextState`: what TLC does when it has done a state. */
  private void tableau(Side s, Next y, int[] o) throws IOException {
    int k = y.k; TableauDiskGraph g = (TableauDiskGraph) s.checker.getDiskGraph(); int[] nodes = g.getNodesByLoc(g.setDone(numbers.get(k))); if (nodes == null) return;
    boolean[] st = about(s, y); int each = g.getElemLength(), left = nodes.length / each * o.length;
    for (int j = 2; j < nodes.length; j += each) {
      int[] ways = s.ways(nodes[j]); GraphNode x = g.getNode(numbers.get(k), nodes[j]); x.setCheckState(st);
      for (int i : o) {
        int to = y.to[i]; long f = numbers.get(to); boolean finished = g.isDone(f); BitVector b = edge(s, y, i);
        for (int t : ways) { long p = g.getPtr(f, t); if (goes(s, to, t) && (p == -1 || !x.transExists(f, t))) { x.addTransition(f, t, s.state.length, s.step.length, b, 0, left); if (p == -1) { g.recordNode(f, t); if (finished) late(s, g, to, t); } } left--; }
      }
      x.realign(); g.addNode(x);
    }
  }
  /** The other `addNextState` there: for a state that was done before it got this node. TLC makes the steps of the state again, in the order of the actions; first comes the one to the state itself. */
  private void late(Side s, TableauDiskGraph g, int k, int t) throws IOException {
    Next y = next(k); GraphNode x = g.getNode(numbers.get(k), t); int had = x.succSize(), self = 0; while (y.to[self] != k) self++; x.setCheckState(about(s, y)); int[] ways = s.ways(t); int left = ways.length;
    for (int e = -1, i = self; ; i = e) {
      int to = y.to[i]; long f = numbers.get(to); boolean finished = g.isDone(f); BitVector b = edge(s, y, i);
      for (int u : ways) { long p = g.getPtr(f, u); if (goes(s, to, u) && (p == -1 || !x.transExists(f, u))) { x.addTransition(f, u, s.state.length, s.step.length, b, 0, left); if (p == -1) { g.recordNode(f, u); if (finished) late(s, g, to, u); } } left--; }
      if (++e >= y.n) break;
    }
    if (had < x.succSize()) { x.realign(); g.addNode(x); }
  }

  // ---------------------------------------------------------------- the checks

  /** How many states were done at the last check. */
  private int checked;
  /** How many nodes TLC's graph would have now. With a tableau, a state that is not done yet counts as soon as a behavior can get to it. */
  private long size(Side s) { return size(s, done, count); }
  private long size(Side s, int done, int count) {
    if (alike != null) return alike[s.number].size(done, count);
    if (s.nodes == 0 || done == count) return done; if (s.wide != null) return size(s.wide, s.nodes, done, count);
    long[] has = new long[count], todo = new long[count]; int[] open = new int[1024]; int n = 0; long r = done;
    for (int k = 0; k < inits; k++) { if ((has[k] = begins(s, k)) == 0) continue; if (k >= done) { r++; continue; } todo[k] = has[k]; if (n == open.length) open = Arrays.copyOf(open, n * 2); open[n++] = k; }
    while (n > 0) {
      int k = open[--n]; long next = s.after(todo[k]); todo[k] = 0; if (next == 0) continue; long p = graph.at(k); long[] a = graph.part(p); int e = (int) p + 1;
      for (int z = e + (int) a[e - 1]; e <= z; e += graph.each) {
        int to = (int) a[e]; long add = consistent(s, to) & next & ~has[to]; if (add == 0) continue;
        if (to >= done) { if (has[to] == 0) r++; has[to] |= add; continue; }
        has[to] |= add; if (todo[to] == 0) { if (n == open.length) open = Arrays.copyOf(open, n * 2); open[n++] = to; } todo[to] |= add;
      }
    }
    return r;
  }
  /** The same for a large tableau, node by node. */
  private long size(Wide w, int nodes, int done, int count) {
    int each = nodes + 63 >> 6; if ((long) count * each > Integer.MAX_VALUE - 16) throw new OutOfMemoryError(); long[] has = new long[count * each]; long[] open = new long[1024]; int n = 0; long r = done;
    for (int k = 0; k < inits; k++) { boolean some = false; for (int t = 0; t < w.first; t++) { if (w.starts.get(k, t, 1) == 0) continue; some = true; has[k * each + (t >> 6)] |= 1L << t; if (k >= done) continue; if (n == open.length) open = Arrays.copyOf(open, n * 2); open[n++] = (long) k << 32 | t; } if (some && k >= done) r++; }
    while (n > 0) {
      long x = open[--n]; long p = graph.at((int) (x >>> 32)); long[] a = graph.part(p); int e = (int) p + 1;
      for (int z = e + (int) a[e - 1]; e <= z; e += graph.each) for (int u : w.next[(int) x]) {
        int to = (int) a[e], i = to * each; if ((has[i + (u >> 6)] >>> u & 1) != 0 || !w.goes(graph, to, u)) continue;
        if (to >= done) { boolean some = false; for (int j = 0; j < each; j++) some |= has[i + j] != 0; if (!some) r++; } else { if (n == open.length) open = Arrays.copyOf(open, n * 2); open[n++] = (long) to << 32 | u; } has[i + (u >> 6)] |= 1L << u;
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
      bad = bad();
    } catch (OutOfMemoryError e) { bad = true; }
    if (PROVE) check(); none = PROVE && !bad; if (bad || PROVE) return -1;
    tlc.told = false; MP.printMessage(EC.TLC_CHECKING_TEMPORAL_PROPS_END, TLC.convertRuntimeToHumanReadable(System.currentTimeMillis() - begin));
    for (Side s : sides) { s.last = size[s.number]; if (alike != null) alike[s.number].check(done); } checked = done; if (Run.COUNTS && settled > 0) Run.count("steps that were worked out late: " + settled); Run.count("checked " + (last ? "at the end" : "on the way") + (states != null ? ", with a store" : "")); return EC.NO_ERROR;
  }
  /**
   * TLC checks for the first time after three seconds, on whatever it has found by then. The search here has a hundred times as many states at that moment, or has ended, and a counterexample in such a graph takes TLC minutes. So the search remembers two places on its way, where 2^18 and 2^20 states had been generated.
   * When there are sixteen times as many, it looks whether the graph had a counterexample at that place. Nobody sees that, and it takes little of the time that the search has taken by then. If there was one, the search goes back there, and TLC makes its first check, as on a machine that has got so far in three
   * seconds. The same if the check by the clock comes first: so it does not matter for the place which of them does. TLC hardly generates 2^22 states in three seconds (in ten models on one machine it was 3 million at most). A search that ends with fewer has a check of the whole graph, unless the clock has come first: that is how TLC does it, too.
   * With several workers TLC gets three or four times as far in three seconds as with one, so these places are right for them, too, and there is as little memory for a graph with a hundred times as many states.
   * After a check there are no more looks, and there are none if TLC checks only at the end, with a view or symmetry, or if something prints. `-Dstla.compile.early=N`: the first place, 0 for none.
   */
  private static final long EARLY = Long.getLong("stla.compile.early", 1 << 18);
  /** `-Dstla.compile.early.any=true`, for tests: every place counts as one with a counterexample. So TLC checks there, may find nothing, and goes on alone from there to the end. */ private static final boolean ANY = Boolean.getBoolean("stla.compile.early.any");
  /** Places are only between two of these numbers of states that are done, so that they do not depend on how much memory there is; and not before the first state is done. */
  static final int ROUND = 2048;
  /** The search and the graph as they were at a place. */
  private static final class Place { final long[] search; final int done, count, counted, places; Place(Live l, long[] s) { search = s; done = l.done; count = l.count; counted = l.counted; places = l.places; } }
  private final Place[] marks2 = new Place[2]; /** The place with a counterexample. */ private Place found; /** How many of the two places are there, and then how many of them somebody has looked at; and when the next of these four things comes, 0 for never. */ private int turn; private long next = EARLY;
  boolean soon() { return next > 0; }
  /** Whether the next of these things is due after so many generated states. It comes as soon as `whole` allows it. */
  boolean due(long generated) { return next > 0 && generated >= next; }
  /** Whether there can be a place where so many states are done. */
  boolean whole(int done) { return EARLY <= 2 * ROUND || done % ROUND == 0; }
  /** Several workers in the order of one take at most so many states at once from number `k` on, so that a phase can end at each possible place, as with one worker. */
  int upto(int k) { return next == 0 ? Integer.MAX_VALUE : EARLY > 2 * ROUND ? k / ROUND * ROUND + ROUND : k + 1; }
  /** Between two states. Whether TLC has to check now. */
  boolean early(long generated) {
    if (generated < next || done == 0 || !whole(done)) return false; // before the first state is done, there is nothing to look at
    if (!used || checked > 0 || alike != null || Run.PEEK != 0 || !TLCGlobals.doLiveness()) { next = 0; return false; }
    int t = turn++; next = turn < 4 ? EARLY << 2 * turn : 0; if (t >= 2) { if (looks(marks2[t - 2])) found = marks2[t - 2]; return found != null; }
    long[] s = states.here(); if (s == null) next = 0; else marks2[t] = new Place(this, s); return false;
  }
  /** Whether the graph had a counterexample there, and TLC would have looked for one. The second question goes through all initial states, also through those that are not done yet, and mostly the first one says no. */
  private boolean looks(Place p) {
    int o = Run.doing(Run.LIVENESS); boolean r = false; try { only = p.done; if (ANY || bad()) for (Side s : sides) r |= more(s, size(s, p.done, p.count)); } catch (OutOfMemoryError e) { r = false; } finally { only = -1; Run.doing(o); }
    if (Run.COUNTS) Run.count("a look at the first " + p.done + " states: " + (r ? "a counterexample" : "nothing")); return r;
  }
  /** How many states count for a look: all that are done, or only the first ones. */
  private int only = -1; int upto() { return only < 0 ? done : only; }
  /**
   * For the first check: goes back to the first place with a counterexample, if there is one and nobody can notice what came after it. If this answers true, TLC has to go on alone, whatever it finds: the table of the search still has all states that came later, so a search that went on from here would take them for known
   * ones and never do them.
   */
  private boolean back() {
    Place p = found; if (p == null && next > 0) for (int k = Math.min(turn, 2) - 1; k >= Math.max(0, turn - 2) && looks(marks2[k]); k--) p = marks2[k]; // a graph has all counterexamples that it had before
    next = 0; found = marks2[0] = marks2[1] = null; if (p == null || states == null || !states.back(p.search)) return false; done = p.done; count = p.count; counted = p.counted; places = p.places; return true;
  }
  /** Whether TLC would check now: some graph has more than a tenth new nodes since the last time. */
  private boolean grown() { boolean r = false; for (Side s : sides) r |= more(s, size(s)); return r; }
  /** Whether some order of solution has a counterexample in the graph of the states that count. */
  private boolean bad() {
    if (!LOOPS) settle(); boolean[] may = alike == null && LOOPS ? new Loops(this).may() : null; if (may != null && Run.COUNTS) { int n = 0; for (boolean x : may) if (x) n++; Run.count("components: " + (n == 0 ? "enough for all" : n < may.length ? "enough for some" : "not enough")); }
    for (Side s : sides) if ((may == null || may[s.number]) && new Cycle(this, s, alike == null ? null : alike[s.number]).bad()) return true; return false;
  }
  /** Before the workers stop, only bounds are known for it. `check` looks at the exact number. */
  @Override public boolean doLiveCheck() { if (!used) return tlc.doLiveCheck(); for (Side s : sides) if (more(s, s.nodes == 0 ? done : count)) return true; return false; }
  @Override public int check(ITool t, boolean force) throws Exception {
    there();
    if (!used) return tlc.check(t, force);
    if (back()) { if (Run.COUNTS) Run.count("a check after " + done + " states that are done: gone back"); alone(); return tlc.check(t, true); }
    if (!force && (!TLCGlobals.doLiveness() || !grown())) return EC.NO_ERROR; if (Run.COUNTS) Run.count("a check after " + done + " states that are done");
    int r = look(false); if (r >= 0) return r;
    alone(); return proved(tlc.check(t, true));
  }
  @Override public int finalCheck(ITool t) throws InterruptedException, IOException {
    there();
    if (!used) return tlc.finalCheck(t);
    if ("off".equals(TLCGlobals.lnCheck)) return EC.NO_ERROR;
    int r = look(true); if (r >= 0) return r;
    alone(); return proved(tlc.finalCheck(t));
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
