package stla.spec;

import java.nio.file.*;
import java.util.*;
import tlc2.tool.impl.FastTool;
import tlc2.tool.liveness.*;
import tlc2.util.statistics.DummyBucketStatistics;
import util.SimpleFilenameToStream;
import util.ToolIO;

/**
 * LoopsT SPEC CONFIG [COUNT [SEED]]: {@link Loops} and {@link Cycle} on random behavior graphs. The specification only says which properties there are, and with them the tableaux and what a counterexample needs. The graphs, what the predicates say, and
 * with which nodes each state goes are random. The answers are compared with the plain definitions, worked out here with sets and as slowly as it takes:
 *
 * - `Cycle.bad`: there is a component of the pairs of a state and a node that a behavior can reach, along steps that satisfy the <>[] of a case, which has a circle, all []<> of this case, and all promises.
 * - `Loops.may`: a component of the states, with those nodes only that a behavior can have there, has all of that somewhere.
 * - `Loops.reach`: these are the nodes that can come after each other from an initial state on, no more and no less.
 *
 * In half of the graphs, what is said about a step only comes when `Loops` asks for it (`Live.settle`).
 *
 * And where there is a counterexample, `Loops` must not say that there is none. A whole run of TLC would nearly never show such a mistake: the graph has to be just so, and the predicates, too.
 */
public final class LoopsT {
  private static Random r; private static int n, done; private static int[][] to; private static boolean[][][] step; private static boolean[][] state;
  private static long some(int nodes) { long m = r.nextLong() & r.nextLong(); if (r.nextInt(3) == 0) m |= r.nextLong(); return nodes == 0 ? 0 : m & -1L >>> 64 - nodes; }

  public static void main(String[] a) throws Exception {
    tlc2.util.FP64.Init(1); java.io.PrintStream o = System.out; ToolIO.out = new java.io.PrintStream(java.io.OutputStream.nullOutputStream()); ToolIO.err = ToolIO.out;
    int count = a.length > 2 ? Integer.parseInt(a[2]) : 1000; long seed = a.length > 3 ? Long.parseLong(a[3]) : 1; Path dir = Files.createTempDirectory("loops"); FastTool tool = new FastTool(a[0], a[1], new SimpleFilenameToStream());
    int bad = 0, may = 0, sides = 0, many = 0;
    for (int i = 0; i < count; i++) {
      r = new Random(seed * 1000003 + i); r.nextInt(); Path d = Files.createDirectories(dir.resolve("" + i)); LiveCheck c = new LiveCheck(tool, d.toString(), new DummyBucketStatistics()); Live l = new Live(c, tool);
      if (!l.possible || l.keyed) { o.println("NOT POSSIBLE " + l.why); return; } if (l.stops()) { o.println("TLC ENDS EARLY"); return; }
      graph(l); boolean[] m = new Loops(l).may(); many = Math.max(many, l.graph.nodes);
      // The nodes that a behavior can have in each state, exactly.
      for (int w = 0; w < l.graph.nodes; w++) {
        long all = 0; for (Live.Side s : l.sides) if (s.nodes > 0 && s.word == w) all |= s.all << s.shift; if (all == 0) continue; long[] h = new Loops(l).reach(w, all);
        for (Live.Side s : l.sides) if (s.nodes > 0 && s.word == w) { long[] has = reach(l, s); for (int k = 0; k < done; k++) if ((h[k] >>> s.shift & s.all) != has[k]) { o.println("DIFFERENT graph " + i + " of seed " + seed + ", side " + s.number + ": in state " + k + " a behavior can have the nodes " + Long.toBinaryString(has[k]) + ", Loops says " + Long.toBinaryString(h[k] >>> s.shift & s.all) + show(l, s)); System.exit(1); } }
      }
      for (Live.Side s : l.sides) {
        sides++; long[] has = reach(l, s); boolean x = component(l, s, has); if (x != m[s.number]) { o.println("DIFFERENT graph " + i + " of seed " + seed + ", side " + s.number + ": some component could be enough: " + x + ", Loops says " + m[s.number] + show(l, s)); System.exit(1); }
        if (x) may++; if ((long) done * Math.max(1, s.nodes) > 400) continue;
        boolean y = counterexample(l, s, has), z = new Cycle(l, s, null).bad(); if (y != z) { o.println("DIFFERENT graph " + i + " of seed " + seed + ", side " + s.number + ": a counterexample: " + y + ", Cycle says " + z + show(l, s)); System.exit(1); }
        if (y) bad++; if (y && !m[s.number]) { o.println("OVERLOOKED graph " + i + " of seed " + seed + ", side " + s.number + show(l, s)); System.exit(1); }
      }
      c.close(); try (var z = Files.walk(d)) { for (Path p : z.sorted(Comparator.reverseOrder()).toList()) Files.delete(p); }
    }
    Files.delete(dir); o.println("the same: " + count + " graphs, " + sides + " orders of solution with up to " + many + " words of nodes, " + may + " where a component could be enough, " + bad + " counterexamples");
  }
  private static String show(Live l, Live.Side s) { StringBuilder b = new StringBuilder(", " + n + " states, " + done + " done"); if (n > 12) return b.toString(); for (int k = 0; k < done; k++) b.append("\n  ").append(k).append(" -> ").append(Arrays.toString(to[k])).append(" nodes ").append(Long.toBinaryString(s.nodes == 0 ? 0 : l.consistent(s, k))); return b.toString(); }

  /** Fills the graph as somebody who has the states does it. */
  private static void graph(Live l) {
    int most = r.nextInt(4) == 0 ? 400 : 2 + r.nextInt(12), first = 1 + r.nextInt(3); n = first; if (!l.room(first)) throw new IllegalStateException();
    for (int k = 0; k < first; k++) { for (Live.Side s : l.sides) if (s.nodes > 0) { long m = some(s.nodes); l.node(k, s.word * 64 + s.shift, m); l.begin(s, k, m); } l.know(k); } l.begun(first);
    int ways = 1 + r.nextInt(3), back = r.nextInt(3); to = new int[most + 8][]; step = new boolean[to.length][][]; state = new boolean[to.length][]; int st = l.stateTests.size(), sp = l.stepTests.size(), often = 1 + r.nextInt(4); boolean last = r.nextInt(3) > 0;
    // In some graphs a step only leads on, or to the state itself: then each state is a component of its own, and what is said about one of them can decide.
    boolean on = r.nextInt(3) == 0; if (on) often = 2 + r.nextInt(6);
    // And in some, the same is said about many states: then only the way to them makes a difference.
    // In some, what a step says only comes when somebody asks for it. Whoever looks at one without asking finds that nothing holds.
    boolean late = r.nextInt(2) == 0; l.late((a, m) -> { long[] w = new long[m * l.stepWords]; for (int i = 0; i < m; i++) { int k = Steps.from(a[i]), z = Steps.to(a[i]), t = 0; while (to[k][t] != z) t++; for (int j = 0; j < sp; j++) if (step[k][t][j]) w[i * l.stepWords + j / Records.WORD] |= 1L << j % Records.WORD; } return w; });
    int few = r.nextInt(3) == 0 ? 1 + r.nextInt(3) : 0; long[][] nodes = new long[few][l.sides.length]; boolean[][] says = new boolean[few][st], steps = new boolean[few][sp]; for (int i = 0; i < few; i++) { for (Live.Side s : l.sides) nodes[i][s.number] = some(s.nodes); for (int j = 0; j < st; j++) says[i][j] = r.nextInt(often) == 0; for (int j = 0; j < sp; j++) steps[i][j] = r.nextInt(often) == 0; }
    for (done = 0; done < n && (last || done < most); done++) {
      l.begin(); for (int i = r.nextInt(ways + 1); i > 0; i--) l.saw(r.nextInt(3) >= back && n < most ? n++ : on ? done + r.nextInt(n - done) : r.nextInt(n)); if (!l.add(done)) throw new OutOfMemoryError();
      to[done] = Arrays.copyOf(l.list, l.n); step[done] = new boolean[l.n][sp]; state[done] = new boolean[st];
      for (int i = 0; i < l.n; i++) { int same = 0; while (to[done][same] != to[done][i]) same++; for (int j = 0; j < sp; j++) if (late && same < i ? step[done][same][j] : few > 0 ? steps[done % few][j] : r.nextInt(often) == 0) { step[done][i][j] = true; if (!late) l.step(i, j, 1); } int k = to[done][i]; if (!l.known(k)) { for (Live.Side s : l.sides) if (s.nodes > 0) l.node(k, s.word * 64 + s.shift, few > 0 ? nodes[k % few][s.number] : some(s.nodes)); l.know(k); } }
      for (int j = 0; j < st; j++) if (few > 0 ? says[done % few][j] : r.nextInt(often) == 0) { state[done][j] = true; l.state(j, 1); }
      if (!late) l.said(); if (!l.added(done)) throw new IllegalStateException("TLC would end");
    }
  }

  // ---------------------------------------------------------------- the definitions

  /** The nodes that a behavior can have in each state. */
  private static long[] reach(Live l, Live.Side s) {
    long[] has = new long[n]; if (s.nodes == 0) return has; for (int k = 0; k < l.inits(); k++) has[k] = l.begins(s, k);
    for (boolean more = true; more; ) { more = false; for (int k = 0; k < done; k++) for (int x : to[k]) for (int t = 0; t < s.nodes; t++) if ((has[k] >>> t & 1) != 0) { long m = s.next[t] & l.consistent(s, x) & ~has[x]; if (m != 0) { has[x] |= m; more = true; } } }
    return has;
  }
  /** Which of `n` things can come after each other, in any number of steps from one on. */
  private static boolean[][] closed(boolean[][] e) { int n = e.length; boolean[][] c = new boolean[n][]; for (int i = 0; i < n; i++) { c[i] = new boolean[n]; int[] q = new int[n]; int k = 0; for (int j = 0; j < n; j++) if (e[i][j]) { c[i][j] = true; q[k++] = j; } while (k > 0) { int x = q[--k]; for (int j = 0; j < n; j++) if (e[x][j] && !c[i][j]) { c[i][j] = true; q[k++] = j; } } } return c; }
  private static boolean component(Live l, Live.Side s, long[] has) {
    if (s.tableau && s.nodes == 0) return false; boolean[][] e = new boolean[done][done]; for (int k = 0; k < done; k++) for (int x : to[k]) if (x < done) e[k][x] = true; boolean[][] c = closed(e);
    for (int k = 0; k < done; k++) {
      Set<Integer> in = new TreeSet<>(); for (int x = 0; x < done; x++) if ((x == k || c[k][x] && c[x][k]) && (s.nodes == 0 || (has[x] & s.loops) != 0)) in.add(x); if (in.isEmpty()) continue;
      long kept = 0; for (int x : in) for (int t = 0; t < s.nodes; t++) if ((has[x] & s.loops & 1L << t) != 0) kept |= s.keeps[t]; if (kept != s.promised) continue;
      for (PossibleErrorModel p : s.o.getPems()) { int[][] m = Parts.model(p); if (steps(m[0], s, in) && steps(m[2], s, in) && states(m[1], s, in)) return true; }
    }
    return false;
  }
  private static boolean steps(int[] all, Live.Side s, Set<Integer> in) { for (int i : all) { boolean y = false; for (int k : in) for (int x = 0; x < to[k].length; x++) y |= in.contains(to[k][x]) && step[k][x][s.step[i]]; if (!y) return false; } return true; }
  private static boolean states(int[] all, Live.Side s, Set<Integer> in) { for (int i : all) { boolean y = false; for (int k : in) y |= state[k][s.state[i]]; if (!y) return false; } return true; }
  /** What TLC looks for, with all pairs of a state and a node. */
  private static boolean counterexample(Live l, Live.Side s, long[] has) {
    if (s.tableau && s.nodes == 0) return false; int w = Math.max(1, s.nodes), z = done * w; boolean[] there = new boolean[z]; for (int k = 0; k < done; k++) for (int t = 0; t < w; t++) there[k * w + t] = s.nodes == 0 || (has[k] >>> t & 1) != 0;
    for (PossibleErrorModel p : s.o.getPems()) {
      int[][] m = Parts.model(p); boolean[][] e = new boolean[z][z]; int[][] by = new int[z][z];
      for (int k = 0; k < done; k++) for (int x = 0; x < to[k].length; x++) { int q = to[k][x]; if (q >= done) continue; boolean y = true; for (int i : m[0]) y &= step[k][x][s.step[i]]; if (y) for (int t = 0; t < w; t++) for (int u = 0; u < w; u++) if (there[k * w + t] && there[q * w + u] && (s.nodes == 0 || (s.next[t] >>> u & 1) != 0)) { e[k * w + t][q * w + u] = true; by[k * w + t][q * w + u] = x; } }
      boolean[][] c = closed(e);
      for (int i = 0; i < z; i++) {
        if (!c[i][i]) continue; List<Integer> in = new ArrayList<>(); for (int j = 0; j < z; j++) if (c[i][j] && c[j][i]) in.add(j); boolean y = true;
        for (int q : m[1]) { boolean f = false; for (int j : in) f |= state[j / w][s.state[q]]; y &= f; }
        for (int q : m[2]) { boolean f = false; for (int j : in) for (int h : in) f |= e[j][h] && step[j / w][by[j][h]][s.step[q]]; y &= f; }
        long kept = 0; if (s.nodes > 0) for (int j : in) kept |= s.keeps[j % w]; if (y && kept == s.promised) return true;
      }
    }
    return false;
  }
}
