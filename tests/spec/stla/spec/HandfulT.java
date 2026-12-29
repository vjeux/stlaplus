package stla.spec;

import java.io.File;
import java.nio.file.*;
import java.util.*;
import tlc2.tool.fp.*;

/**
 * HandfulT SEED COUNT: does the same with two of TLC's sets of fingerprints, one of them behind a `Handful`: puts and looks for random ones, among them those that TLC's set takes for no fingerprint, writes and reads checkpoints, and asks for the smallest distance. Then several threads put the same ones. Each answer has to be
 * the same. TLC's set can't write the fingerprint 0, so some rounds have it, and then both have to fail in the same way. With `-Dstla.handful=0`, TLC's set gets everything at once, and with a small number the change comes early.
 */
public class HandfulT {
  private static MultiFPSet set(int bits, Path dir) throws Exception {
    FPSetConfiguration c = new FPSetConfiguration(0.01, OffHeapDiskFPSet.class.getName().replace("OffHeap", "MSB")); c.setFpBits(bits); return (MultiFPSet) FPSetFactory.getFPSet(c);
  }
  /** What an error says. If several parts of a set fail, the first one counts, and which one that is depends on the threads. So the text only counts with `-Djava.util.concurrent.ForkJoinPool.common.parallelism=0`. */
  private static final boolean ALONE = Integer.getInteger("java.util.concurrent.ForkJoinPool.common.parallelism", 1) == 0;
  private static String part(Throwable e) { return ALONE ? e.toString().replaceAll("handful\\d+", "") : "an error"; }
  private interface Ask { Object of(FPSet s) throws Exception; }
  /** Both have to say the same, or fail in the same way. Answers whether they have failed. TLC's sets work on their parts in several threads. If one part fails, the others still go on for a while, so this waits for them: they write into files that are read next. */
  private static boolean same(String at, FPSet x, FPSet y, Ask q) {
    Object u, v; boolean f = false; try { u = q.of(x); } catch (Exception e) { u = part(e); f = true; } try { v = q.of(y); } catch (Exception e) { v = part(e); } if (!Objects.equals(u, v)) throw new IllegalStateException(at + ": " + u + ", " + v); if (f) java.util.concurrent.ForkJoinPool.commonPool().awaitQuiescence(1, java.util.concurrent.TimeUnit.MINUTES); return f;
  }
  private static Object point(FPSet s) throws Exception { s.beginChkpt("M"); s.commitChkpt("M"); s.beginChkpt(); s.commitChkpt(); return null; }
  /** Several threads put the same fingerprints, each in its own order: each one is new for exactly one of them. */
  private static long together(Random r, int count) throws Exception {
    long all = 0;
    for (int round = 0; round < count; round++) {
      Path d = Files.createTempDirectory("handful"); FPSet y = new Handful(set(1 + r.nextInt(3), d)).init(4, d.toString(), "M"); int n = 1 << r.nextInt(16); long[] l = new long[n]; Set<Long> known = new HashSet<>(); for (int i = 0; i < n; i++) known.add(l[i] = r.nextInt(3) == 0 && i > 0 ? l[r.nextInt(i)] : r.nextLong() | 1);
      Thread[] t = new Thread[4]; java.util.concurrent.atomic.AtomicLong fresh = new java.util.concurrent.atomic.AtomicLong(); java.util.concurrent.atomic.AtomicReference<Throwable> bad = new java.util.concurrent.atomic.AtomicReference<>();
      for (int k = 0; k < t.length; k++) { long seed = r.nextLong(); (t[k] = new Thread(() -> { try { Random q = new Random(seed); int at = q.nextInt(n), step = 2 * q.nextInt(n) + 1; for (int i = 0; i < n; i++, at = at + step & n - 1) { if (!y.put(l[at])) fresh.incrementAndGet(); if (!y.contains(l[at])) throw new IllegalStateException("a fingerprint is not there after it was put"); } } catch (Throwable e) { bad.set(e); } })).start(); }
      for (Thread x : t) x.join(); if (bad.get() != null) throw new IllegalStateException("round " + round, bad.get()); if (fresh.get() != known.size() || y.size() != known.size()) throw new IllegalStateException("round " + round + ": " + known.size() + " different ones, new " + fresh.get() + " times, size " + y.size());
      all += 4L * n; y.close(); for (File g : d.toFile().listFiles()) g.delete(); d.toFile().delete();
    }
    return all;
  }
  public static void main(String[] a) throws Exception {
    Random r = new Random(Long.parseLong(a[0])); int count = Integer.parseInt(a[1]); long puts = 0, looks = 0, points = 0, asked = 0, failed = 0; long[] odd = {-1, 1, Long.MIN_VALUE + 1, Long.MAX_VALUE, 1L << 32, 1L << 62, 0, Long.MIN_VALUE};
    for (int round = 0; round < count; round++) {
      int bits = 1 + r.nextInt(3), many = 1 << r.nextInt(16), odds = r.nextInt(8) == 0 ? odd.length : odd.length - 2; Path d = Files.createTempDirectory("handful"), e = Files.createTempDirectory("handful"); FPSet x = set(bits, d).init(1, d.toString(), "M"), y = new Handful(set(bits, e)).init(1, e.toString(), "M");
      List<Long> all = new ArrayList<>(); String at = "round " + round + ", " + bits + " bits, " + many + " calls"; boolean over = false;
      for (int i = 0; i < many && !over; i++) {
        // Few different ones, neighbors, those that differ only in the first bit, and any.
        int k = r.nextInt(100); long f = k < 2 ? odd[r.nextInt(odds)] : k < 40 && !all.isEmpty() ? all.get(r.nextInt(all.size())) ^ (k < 4 ? Long.MIN_VALUE : k < 6 ? 1 : k < 8 ? 1L << r.nextInt(64) : 0) : r.nextLong(); if (f << 1 == 0 && odds < odd.length) f = 2; all.add(f); long g = f;
        if (r.nextInt(4) == 0) { looks++; over |= same(at + ", contains " + f, x, y, s -> s.contains(g)); } else { puts++; over |= same(at + ", put " + f, x, y, s -> s.put(g)); }
        if (r.nextInt(50) == 0) over |= same(at + ", size", x, y, FPSet::size);
        if (!over && r.nextInt(20000) == 0) { points++; over = same(at + ", checkpoint", x, y, HandfulT::point); }
        if (!over && r.nextInt(30000) == 0) { asked++; over = same(at + ", distance", x, y, FPSet::checkFPs); }
      }
      over = over || same(at + ", size", x, y, FPSet::size); boolean point = r.nextInt(3) == 0;
      if (!over && !(point && r.nextBoolean())) { asked++; over = same(at + ", invariant", x, y, z -> z.checkInvariant()) || same(at + ", distance", x, y, FPSet::checkFPs); }
      if (!over && point) { // a checkpoint, read by another one; that one has the same files, so nobody asks the first one any more
        points++; over = same(at + ", checkpoint", x, y, HandfulT::point);
        if (!over) { FPSet u = set(bits, d).init(1, d.toString(), "M"), w = new Handful(set(bits, e)).init(1, e.toString(), "M"); if (!same(at + ", read", u, w, s -> { s.recover("M"); return s.size(); })) for (long f : all) same(at + ", after the checkpoint " + f, u, w, s -> s.contains(f)); u.close(); w.close(); }
      }
      if (over) failed++; x.close(); y.close(); for (Path z : new Path[] {d, e}) { File[] l = z.toFile().listFiles(); if (l != null) for (File g : l) g.delete(); z.toFile().delete(); }
    }
    System.out.println(puts + " put, " + looks + " looked for, " + points + " checkpoints, " + asked + " distances: the same, also the errors in " + failed + " of " + count + " rounds"); System.out.println(together(r, count / 4) + " put by four threads: each one is new once");
  }
}
