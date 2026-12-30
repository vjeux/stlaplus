package stla.spec;

import java.util.*;
import java.util.concurrent.*;
import tlc2.value.impl.*;

/**
 * BesideT LIBRARY SEED ROUNDS [THREADS]: several threads work out the same answers at the same moment, each on its own view of the values (`Terms.asked`), as the workers of `Crew` do, and what one step gives is what the next ones are about. Some questions fail for some values, some have no answer beside the others.
 * All of them have to get the same answer to the same question, and it has to be the one that a single thread finds with values of its own. After each round everything is looked through, see `Terms.sound` and `Terms.finds`. The values and the answers begin small, so their tables grow while everybody uses them.
 * Then each thread asks other questions than the rest at the same moment, or the same ones in another order, and every answer is known: many of them want the same place in the table.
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
  public static void main(String[] a) throws Exception {
    System.load(a[0]); long seed = Long.parseLong(a[1]); int rounds = Integer.parseInt(a[2]), n = a.length > 3 ? Integer.parseInt(a[3]) : 4; tlc2.util.FP64.Init(1); TermsT.mod = new Value[] {ModelValue.make("m1"), ModelValue.make("m2"), ModelValue.make("m3")}; ModelValue.setValues();
    long steps = 0, none = 0; ExecutorService x = Executors.newFixedThreadPool(n, z -> { Thread t = new Thread(z); t.setDaemon(true); return t; });
    for (int k = 0; k < rounds; k++) {
      r = TermsT.r = new Random(seed * 1000003 + k); r.nextInt(); Hold h = new Hold(), one = new Hold(), plan = new Hold(); List<long[]> first = new ArrayList<>();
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
      for (int c = 0; c < n; c++) { int me = c; Random own = new Random(seed * 31 + k * 7L + c); l.add(x.submit(() -> {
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
        Terms v = views[me]; v.look(); Random own = new Random(seed * 1000003 + s * 64L + me); long[] ask = new long[3]; long had = 0; b.await();
        for (int i = 0; i < m; i++) { boolean pair = own.nextInt(4) == 0; ask[0] = own.nextInt(m); ask[1] = own.nextInt(3); ask[2] = pair ? t.pair.number : q.number; if (!v.asked(ask, 0)) throw new IllegalStateException("no room"); long y = v.said(ask[2], ask[0], ask[1]); if (pair ? t.pair.first(y) != ask[0] || t.pair.second(y) != ask[1] : y != CrowdT.answer(ask[0], ask[1])) throw new IllegalStateException("another answer: " + y + " for " + ask[0] + " and " + ask[1]); had++; }
        return new long[] {had}; })); }
      for (Future<long[]> z : l) asked += z.get(300, TimeUnit.SECONDS)[0]; t.sound(); for (Terms v : views) v.gives(); t.sound();
    }
    x.shutdown(); System.out.println(n + " threads, " + rounds + " rounds, " + steps + " steps, " + none + " of them without an answer, and " + asked + " questions apart: all the same");
  }
}
