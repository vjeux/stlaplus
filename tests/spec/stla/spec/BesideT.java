package stla.spec;

import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import tlc2.value.impl.*;

/**
 * BesideT LIBRARY SEED ROUNDS [THREADS [SECONDS]]: several threads work out the same answers at the same moment, each on its own view of the values (`Terms.asked`), as the workers of `Crew` do, and what one step gives is what the next ones are about. Some questions fail for some values, some have no answer beside the others.
 * All of them have to get the same answer to the same question, and it has to be the one that a single thread finds with values of its own. After each round everything is looked through, see `Terms.sound` and `Terms.finds`. The values and the answers begin small, so their tables grow while everybody uses them.
 * Then each thread asks other questions than the rest at the same moment, or the same ones in another order, and every answer is known: many of them want the same place in the table.
 * Then each thread makes other values than the rest, so that different new values come into the tables at the same moment.
 * At the end, for so many seconds (2), all of them make equal values at the same moment, see {@link #races}, and half as long values with types that nobody has made before, see {@link #types}. That needs little time for each value, so with 0 rounds it is the test for a machine on which only this counts.
 */
public final class BesideT {
  static Random r; static final int STEPS = 400, FIRST = 40;
  interface Op { long of(Terms t, long a, long b); }
  /** What has failed beside the others and does not say that TLC has to do it. The worker asks again under the monitor then, so nobody would notice. */ static volatile Throwable strange;
  /** `later`: 0 for one that a worker can answer; 1 where it says that it can't; from 2 on something fails there each time, in the middle of its work, and has left some values behind. */
  static Terms.Question question(Terms own, Op o, int later) { return new Terms.Question() {
    @Override long answer(long a, long b) { return o.of(own, a, b); }
    @Override long beside(Terms t, long a, long b) {
      if (later == 1) return Terms.LATER; if (later == 0) try { return o.of(t, a, b); } catch (Code.Ask e) { throw e; } catch (RuntimeException | StackOverflowError e) { strange = e; throw e; }
      t.word(t.atom(Terms.INT, (int) (a * 7 + b))); try { o.of(t, a, b); } catch (Code.Ask e) { } if (later == 2) throw new UnsupportedOperationException("for a test"); if (later == 3) throw new StackOverflowError(); throw new Code.Ask("for a test"); }
  }; }
  static int f(long w) { return Terms.form(w); }
  /** The code only asks what fits: a function for its domain, a set with members for one of these. And nothing here gets long. */
  static int map(Terms t, long w) { int x = f(w); if (!t.function(x) || t.count(x) == 0 || t.count(x) > LONG) throw new Code.Ask("no function"); return x; } static int set(Terms t, long w) { int x = f(w); if (!t.set(x) || t.count(x) == 0 || t.count(x) > LONG) throw new Code.Ask("no set"); return x; } private static final int LONG = 60;
  static List<Op> ops() {
    List<Op> l = new ArrayList<>(); l.add((t, a, b) -> t.word(t.append(map(t, a), f(b)))); l.add((t, a, b) -> t.word(t.concat(map(t, a), map(t, b)))); l.add((t, a, b) -> t.word(t.tail(map(t, a)))); l.add((t, a, b) -> t.word(t.cup(set(t, a), set(t, b)))); l.add((t, a, b) -> t.word(t.cap(set(t, a), set(t, b), false))); l.add((t, a, b) -> t.word(t.with(set(t, a), f(b)))); l.add((t, a, b) -> t.word(t.without(set(t, a), f(b))));
    l.add((t, a, b) -> t.word(t.merge(map(t, a), map(t, b)))); l.add((t, a, b) -> t.word(t.except(map(t, a), t.argument(f(a), 0), f(b)))); l.add((t, a, b) -> t.word(t.listed(new int[] {f(a), f(b)}, 2))); l.add((t, a, b) -> t.word(t.tuple(Terms.TUPLE, new int[] {f(a), f(b), f(a)}, 3))); l.add((t, a, b) -> t.has(set(t, a), f(b)) ? 1 : 0); l.add((t, a, b) -> t.equal(f(a), f(b)) ? 1 : 0);
    l.add((t, a, b) -> t.word(t.function(Terms.FUNCTION, new int[] {f(a)}, new int[] {f(b)}))); l.add((t, a, b) -> t.word(t.member(set(t, a), t.count(f(a)) - 1))); l.add((t, a, b) -> t.word(t.domain(map(t, a))));
    // Two values that are equal and not the same, and nobody has made them before: only one of them is the first of its class. Which ones doesn't depend on the numbers of the values: what fails can leave some behind.
    for (int i = 0; i < 3; i++) l.add((t, a, b) -> { int x = (int) ((t.print(f(a), 17) ^ t.print(f(b), 31) * 3) >>> 40), y = t.atom(Terms.INT, x), z = t.atom(Terms.INT, x + 1); return t.word(t.tuple(Terms.TUPLE, new int[] {t.listed(new int[] {z, y}, 2), t.range(x, x + 1), t.function(Terms.INTERVAL, new int[] {1}, new int[] {y, z}), t.tuple(Terms.TUPLE, new int[] {y, z}, 2)}, 4)); });
    return l;
  }
  static final class Hold { final Terms t; final int[] q; Hold() { Kept k = new Kept(); t = new Terms(k, 1L << 30); k.terms = t; List<Op> l = ops(); q = new int[l.size()]; for (int i = 0; i < q.length; i++) q[i] = t.number(question(t, l.get(i), i % 4 == 3 ? 1 + i / 4 % 4 : 0)); } }
  /** A value for a number and a kind: x..x + 1, {x, x + 1}, <<x, x + 1>>, a function with some arguments, one with a model value among them, two functions that are equal to the tuple, and a number alone. */
  static int value(Terms t, int x, int kind) {
    int y = t.atom(Terms.INT, x), z = t.atom(Terms.INT, x + 1); switch (kind) {
      case 0: return t.range(x, x + 1); case 1: return t.tuple(Terms.SET, new int[] {y, z}, 2); case 2: return t.tuple(Terms.TUPLE, new int[] {y, z}, 2);
      case 3: case 4: { int m = 1 + x % 50, g = kind == 4 ? 1 : 0; int[] d = new int[m], v = new int[m]; for (int i = 0; i < m; i++) { d[i] = i < g ? t.atom(Terms.MOD, 0) : t.atom(Terms.INT, x + 2 * i); v[i] = y; } return t.function(Terms.FUNCTION, d, v); }
      case 5: return t.function(Terms.FUNCTION, new int[] {t.atom(Terms.INT, 1), t.atom(Terms.INT, 2)}, new int[] {y, z}); case 6: return t.function(Terms.INTERVAL, new int[] {1}, new int[] {y, z});
      default: return t.atom(Terms.INT, 1000000 + x);
    }
  }
  private static final int KINDS = 8;
  /** Kinds of values that are equal to each other: an interval and a set, and a tuple and two functions. */
  private static final int[][] EQUAL = {{0, 1}, {2, 5, 6}};
  /**
   * All threads make values of the same class at the same moment, each one in its own form. Only one of them may be the first of the class, and all have to find the same one. Nobody goes on before all others are there, too, so nearly each value is such a race, and the numbers in it are another one: all want to
   * put in the same value. What a thread finds it looks at right away: on ARM it could see a value before its class or its parts, if nobody took care of that. Answers how many values there were.
   */
  private static long races(ExecutorService x, int n, long seed, long nanos) throws Exception {
    long all = 0, begin = System.nanoTime(); for (int k = 0; System.nanoTime() - begin < nanos; k++) {
      Kept kept = new Kept(); Terms t = new Terms(kept, 1L << 30); kept.terms = t; t.cells = Arrays.copyOf(t.cells, 1 << 18); int m = 64 << k % 4, from = new Random((seed * 1000003L + k) * 0x9E3779B97F4A7C15L).nextInt(1 << 28); AtomicIntegerArray at = new AtomicIntegerArray(n * 16); List<Future<int[]>> l = new ArrayList<>(); Terms[] views = new Terms[n];
      for (int c = 0; c < n; c++) { int me = c; Terms v = views[c] = new Terms(t); l.add(x.submit(() -> {
        int[] f = new int[2 * m]; v.look(); try {
          for (int i = 0; i < m; i++) { at.set(me * 16, i + 1); for (int o = 0; o < n; o++) for (int z = 0; at.get(o * 16) <= i; z++) if (z > 100) Thread.yield(); else Thread.onSpinWait(); int[] e = EQUAL[i % 2]; int g = value(v, from + 3 * i, e[(me + i / 2) % e.length]); f[2 * i] = g; f[2 * i + 1] = v.cls(g); if (v.count(g) != 2 || v.atom(i % 2 == 0 ? v.member(g, 1) : v.entry(g, 1)) != from + 3 * i + 1) throw new IllegalStateException("a value without its parts"); }
        } finally { at.set(me * 16, Integer.MAX_VALUE); } return f; })); }
      int[][] f = new int[n][]; for (int c = 0; c < n; c++) f[c] = l.get(c).get(300, TimeUnit.SECONDS); for (int i = 0; i < m; i++) for (int c = 0; c < n; c++) if (f[c][2 * i + 1] != t.cls(f[0][2 * i])) throw new IllegalStateException("two classes for equal values: " + t.value(t.word(f[c][2 * i])) + " and " + t.value(t.word(f[0][2 * i])));
      if (k % 16 == 0) { t.sound(); for (Terms v : views) v.gives(); t.sound(); } all += m;
    }
    return all;
  }
  /** A value of a form that nobody has made before, for a number: a tuple of ten parts, each of them an integer, a boolean, a string, or a set or a tuple with one of these. So its type is made of several new pairs. */
  private static int shape(Terms t, int x) {
    int[] e = new int[10]; for (int i = 0; i < e.length; i++, x /= 9) { int o = x % 3, y = t.atom(o == 0 ? Terms.INT : o == 1 ? Terms.BOOL : Terms.STR, o == 0 ? 5 : 1); e[i] = x % 9 < 3 ? y : t.tuple(x % 9 < 6 ? Terms.SET : Terms.TUPLE, new int[] {y}, 1); } return t.tuple(Terms.TUPLE, e, e.length);
  }
  /**
   * The same for types (`Terms.Types`): all threads make values with new types at the same moment, and half of them the same value at the same step. All have to get the same number for one type, and different ones for different types. What a single thread finds with values of its own says which are which: there two values
   * have the same type exactly if they have it here. Answers how many values there were.
   */
  private static long types(ExecutorService x, int n, long seed, long nanos) throws Exception {
    long all = 0, begin = System.nanoTime(); for (int k = 0; System.nanoTime() - begin < nanos; k++) {
      Kept kept = new Kept(), kept1 = new Kept(); Terms t = new Terms(kept, 1L << 30), u = new Terms(kept1, 1L << 30); kept.terms = t; kept1.terms = u; t.cells = Arrays.copyOf(t.cells, 1 << 20); int m = 32 << k % 5, from = new Random((seed * 1000003L + k) * 0x9E3779B97F4A7C15L).nextInt(1 << 28); AtomicIntegerArray at = new AtomicIntegerArray(n * 16); List<Future<int[]>> l = new ArrayList<>(); Terms[] views = new Terms[n];
      for (int c = 0; c < n; c++) { int me = c; Terms v = views[c] = new Terms(t); l.add(x.submit(() -> {
        int[] f = new int[2 * m]; v.look(); try {
          for (int i = 0; i < m; i++) { at.set(me * 16, i + 1); for (int o = 0; o < n; o++) for (int z = 0; at.get(o * 16) <= i; z++) if (z > 100) Thread.yield(); else Thread.onSpinWait(); int y = from + 7 * i + (me % 2 == 0 ? 0 : 1000003 * (1 + me)), g = shape(v, y); f[2 * i] = y; f[2 * i + 1] = v.type(g); }
        } finally { at.set(me * 16, Integer.MAX_VALUE); } return f; })); }
      Map<Integer, Integer> here = new HashMap<>(), there = new HashMap<>(); for (Future<int[]> z : l) { int[] f = z.get(300, TimeUnit.SECONDS); for (int i = 0; i < f.length; i += 2) { int one = u.type(shape(u, f[i])); Integer a = here.put(one, f[i + 1]), b = there.put(f[i + 1], one); if (a != null && a != f[i + 1] || b != null && b != one) throw new IllegalStateException("two numbers for one type, or one for two: " + u.value(u.word(shape(u, f[i])))); } }
      t.sound(); for (Terms v : views) v.gives(); t.sound(); all += (long) m * n;
    }
    return all;
  }
  public static void main(String[] a) throws Exception {
    System.load(a[0]); long seed = Long.parseLong(a[1]); int rounds = Integer.parseInt(a[2]), n = a.length > 3 ? Integer.parseInt(a[3]) : 4; tlc2.util.FP64.Init(1); TermsT.mod = new Value[] {ModelValue.make("m1"), ModelValue.make("m2"), ModelValue.make("m3")}; ModelValue.setValues();
    long steps = 0, none = 0; ExecutorService x = Executors.newFixedThreadPool(n, z -> { Thread t = new Thread(z); t.setDaemon(true); return t; });
    for (int k = 0; k < rounds; k++) {
      r = TermsT.r = new Random((seed * 1000003L + k) * 0x9E3779B97F4A7C15L); r.nextInt(); Hold h = new Hold(), one = new Hold(), plan = new Hold(); List<long[]> first = new ArrayList<>();
      while (first.size() < FIRST) { Value v = TermsT.value(3); try { v.deepNormalize(); v.fingerPrint(17); v.deepNormalize(); } catch (RuntimeException e) { continue; } long[] l = new long[3]; boolean all = true; for (int i = 0; i < 3; i++) try { l[i] = List.of(h, one, plan).get(i).t.of(v); } catch (Code.Ask e) { all = false; } if (all) first.add(l); } // also where it has no number: some of its parts can have one
      // First one thread with values of its own finds out what is made from what: two of the last results or of the first values, and something that goes with them, but for one step in ten. From time to time it is a pair of numbers.
      int m = STEPS; int[] op = new int[m], p = new int[m], q = new int[m]; long[] s = new long[FIRST + m]; for (int i = 0; i < FIRST; i++) s[i] = first.get(i)[2];
      for (int i = 0; i < m; i++) {
        p[i] = r.nextInt(3) == 0 ? r.nextInt(FIRST) : Math.max(0, FIRST + i - 1 - r.nextInt(30)); q[i] = r.nextInt(3) == 0 ? r.nextInt(FIRST) : Math.max(0, FIRST + i - 1 - r.nextInt(30)); long y = Terms.NO; boolean any = r.nextInt(10) == 0; op[i] = r.nextInt(8) == 0 ? -1 : r.nextInt(h.q.length);
        for (int z = 0; op[i] >= 0; z++) { y = plan.t.ask(plan.q[op[i]], s[p[i]], s[q[i]]); if (y != Terms.NO || any || z == 20) break; op[i] = r.nextInt(h.q.length); if (z % 5 == 4) p[i] = r.nextInt(FIRST + i); }
        s[FIRST + i] = y == Terms.NO || y == 0 || y == 1 ? s[p[i]] : y;
      }
      // Then one does these steps, and only these: what there is already can decide whether a question has an answer.
      for (int i = 0; i < FIRST; i++) s[i] = first.get(i)[1]; for (int i = 0; i < m; i++) { long y = op[i] < 0 ? Terms.NO : one.t.ask(one.q[op[i]], s[p[i]], s[q[i]]); if (op[i] >= 0 && y == Terms.NO) none++; s[FIRST + i] = y == Terms.NO || y == 0 || y == 1 ? s[p[i]] : y; steps++; }
      CyclicBarrier b = new CyclicBarrier(n); List<Future<long[]>> l = new ArrayList<>(); Terms[] views = new Terms[n]; for (int c = 0; c < n; c++) views[c] = new Terms(h.t); h.t.cells = Arrays.copyOf(h.t.cells, 1 << 18); // these don't move while there are several workers
      for (int c = 0; c < n; c++) { int me = c; Random own = new Random((seed * 31 + k * 7L + c) * 0x9E3779B97F4A7C15L); l.add(x.submit(() -> {
        Terms v = views[me]; v.look(); long[] w = new long[FIRST + m], ask = new long[3]; for (int i = 0; i < FIRST; i++) w[i] = first.get(i)[0]; b.await();
        for (int i = 0; i < m; i++) {
          if (own.nextInt(64) == 0) for (int z = own.nextInt(3000); z > 0; z--) Thread.onSpinWait(); // so that not all of them are always at the same step
          boolean pair = op[i] < 0; ask[0] = w[p[i]]; ask[1] = w[q[i]]; ask[2] = pair ? h.t.pair.number : h.q[op[i]]; if (!v.asked(ask, 0)) throw new IllegalStateException("no room"); long y = v.said(ask[2], ask[0], ask[1]);
          if (pair) { if (h.t.pair.first(y) != ask[0] || h.t.pair.second(y) != ask[1]) throw new IllegalStateException("another pair"); w[FIRST + i] = w[p[i]]; } else w[FIRST + i] = y == Terms.NO || y == 0 || y == 1 ? w[p[i]] : y;
          if (!pair && y != Terms.NO && y != 0 && y != 1) v.print(f(y), 17); // reads all of it
        }
        return w; })); }
      long[][] w = new long[n][]; for (int c = 0; c < n; c++) w[c] = l.get(c).get(300, TimeUnit.SECONDS); h.t.sound(); for (Terms v : views) v.gives(); h.t.sound(); new Terms(h.t).finds(); if (strange != null) throw new IllegalStateException("something has failed beside the others", strange);
      for (int i = 0; i < m; i++) {
        for (int c = 0; c < n; c++) { if (w[c][FIRST + i] != w[0][FIRST + i]) throw new IllegalStateException("two threads have different answers for step " + i + " of round " + k); }
        if (h.t.print(f(w[0][FIRST + i]), 17) != one.t.print(f(s[FIRST + i]), 17) || !h.t.value(w[0][FIRST + i]).toString().equals(one.t.value(s[FIRST + i]).toString())) throw new IllegalStateException("step " + i + " of round " + k + " is " + h.t.value(w[0][FIRST + i]) + " and not " + one.t.value(s[FIRST + i]));
      }
    }
    long asked = 0;
    for (int k = 0; k < rounds; k++) {
      Kept kept = new Kept(); Terms t = new Terms(kept, 1L << 30); kept.terms = t; Terms.Question q = new Terms.Question() { @Override long answer(long y, long z) { return CrowdT.answer(y, z); } @Override long beside(Terms v, long y, long z) { return CrowdT.answer(y, z); } }; t.number(q); int s = k, m = 200 << k % 5; List<Future<long[]>> l = new ArrayList<>(); CyclicBarrier b = new CyclicBarrier(n); Terms[] views = new Terms[n]; for (int c = 0; c < n; c++) views[c] = new Terms(t);
      for (int c = 0; c < n; c++) { int me = c; l.add(x.submit(() -> {
        Terms v = views[me]; v.look(); Random own = new Random((seed * 1000003 + s * 64L + me) * 0x9E3779B97F4A7C15L); long[] ask = new long[3]; long had = 0; b.await();
        for (int i = 0; i < m; i++) { boolean pair = own.nextInt(4) == 0; ask[0] = own.nextInt(m); ask[1] = own.nextInt(3); ask[2] = pair ? t.pair.number : q.number; if (!v.asked(ask, 0)) throw new IllegalStateException("no room"); long y = v.said(ask[2], ask[0], ask[1]); if (pair ? t.pair.first(y) != ask[0] || t.pair.second(y) != ask[1] : y != CrowdT.answer(ask[0], ask[1])) throw new IllegalStateException("another answer: " + y + " for " + ask[0] + " and " + ask[1]); had++; }
        return new long[] {had}; })); }
      for (Future<long[]> z : l) asked += z.get(300, TimeUnit.SECONDS)[0]; t.sound(); for (Terms v : views) v.gives(); t.sound();
    }
    // Then all of them make values that nobody has made before, each thread other ones than the rest, and now and then two of them the same one. The tables are small and grow meanwhile, so many of these want the same place in them. Of an interval and the set with the same members only one can be the first of its class.
    long made = 0;
    for (int k = 0; k < rounds; k++) {
      Kept kept = new Kept(); Terms t = new Terms(kept, 1L << 30); kept.terms = t; int s = k, m = 300 << k % 4, all = m * n / 2; List<Future<long[]>> l = new ArrayList<>(); CyclicBarrier b = new CyclicBarrier(n); Terms[] views = new Terms[n]; for (int c = 0; c < n; c++) views[c] = new Terms(t);
      // A third of them can only be made under the monitor, while the others go on.
      Terms.Question q = new Terms.Question() { @Override long answer(long y, long z) { return t.word(value(t, (int) y, (int) z)); } @Override long beside(Terms v, long y, long z) { return (y * 7 + z) % 3 == 0 ? Terms.LATER : v.word(value(v, (int) y, (int) z)); } }; t.number(q); t.cells = Arrays.copyOf(t.cells, 1 << 22);
      for (int c = 0; c < n; c++) { int me = c; l.add(x.submit(() -> {
        Terms v = views[me]; v.look(); Random own = new Random((seed * 1000003 + s * 64L + me) * 0x9E3779B97F4A7C15L); long[] ask = new long[3], w = new long[2 * m]; b.await();
        for (int i = 0; i < m; i++) { ask[0] = own.nextInt(all); ask[1] = own.nextInt(KINDS); ask[2] = q.number; if (!v.asked(ask, 0)) throw new IllegalStateException("no room"); w[2 * i] = ask[0] * KINDS + ask[1]; w[2 * i + 1] = v.said(ask[2], ask[0], ask[1]); }
        return w; })); }
      Map<Long, Long> one = new HashMap<>(); for (Future<long[]> z : l) { long[] w = z.get(300, TimeUnit.SECONDS); for (int i = 0; i < w.length; i += 2) { Long y = one.put(w[i], w[i + 1]); if (y != null && y != w[i + 1]) throw new IllegalStateException("two threads have different numbers for one value"); } } made += one.size();
      t.sound(); for (Terms v : views) v.gives(); t.sound(); new Terms(t).finds(); Kept kept1 = new Kept(); Terms u = new Terms(kept1, 1L << 30); kept1.terms = u;
      for (Map.Entry<Long, Long> e : one.entrySet()) { int y = (int) (e.getKey() / KINDS), z = (int) (e.getKey() % KINDS), v = value(u, y, z); if (u.print(v, 17) != t.print(f(e.getValue()), 17)) throw new IllegalStateException("another value: " + t.value(e.getValue()) + " and not " + u.value(u.word(v))); for (int same : z < 2 ? new int[] {0, 1} : z == 2 || z == 5 || z == 6 ? new int[] {2, 5, 6} : new int[0]) { Long o = one.get((long) y * KINDS + same); if (o != null && !t.equal(f(e.getValue()), f(o))) throw new IllegalStateException("two equal values are not: " + t.value(e.getValue()) + " and " + t.value(o)); } }
    }
    long time = 1000000000L * (a.length > 4 ? Long.parseLong(a[4]) : 2), races = races(x, n, seed, time), types = types(x, n, seed, time / 2);
    x.shutdown(); System.out.println(n + " threads, " + rounds + " rounds, " + steps + " steps, " + none + " of them without an answer, and " + asked + " questions and " + made + " values apart, " + races + " values of all at the same moment, and " + types + " with new types: all the same");
  }
}
