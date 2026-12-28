package stla.spec;

import java.util.*;
import java.util.concurrent.*;

/**
 * CrowdT LIBRARY SEED ROUNDS [THREADS]: several threads run the same code at the same moment, and it asks questions that nobody has asked before. One of them answers while the others read the table (`Terms.shared`). Each answer has to be there as a whole or not at all, so the result of each run
 * is known. No answer is 0: that is what stands in a place before it is filled.
 *
 * CrowdT write FILE: only writes the code, for `crowd.c`, which does the same on a machine without Java.
 */
public final class CrowdT {
  static final int EACH = 48;
  static long answer(long a, long b) { return (a * 31 + b * 1000003 ^ 0x5DEECE66DL) | 1; }
  public static void main(String[] a) throws Exception {
    boolean write = a[0].equals("write"); if (!write) System.load(a[0]); long seed = write ? 0 : Long.parseLong(a[1]); int rounds = write ? 0 : Integer.parseInt(a[2]), n = a.length > 3 ? Integer.parseInt(a[3]) : 4; Kept kept = new Kept(); Terms t = new Terms(kept, 1L << 28); kept.terms = t;
    Terms.Question q = new Terms.Question() { @Override long answer(long x, long y) { return CrowdT.answer(x, y); } }; t.number(q);
    Code c = new Code(2, 5000); c.terms = t; int sum = c.cell(c.constant(0)), wrong = c.cell(c.constant(0));
    c.loop(c.constant(EACH), i -> { int r = c.look(q, i, 1); c.set(sum, c.op(Code.ADD, c.op(Code.MUL, c.get(sum), c.constant(31)), r)); c.set(wrong, c.op(Code.ADD, c.get(wrong), c.op(Code.EQ, r, c.constant(0)))); });
    c.add(c.emit(new V[] {new V.Int(c.get(sum)), new V.Int(c.get(wrong))}, -1)); c.verify(2); Mach m = new Mach(c, false);
    if (write) { byte[] k = m.code(); java.nio.ByteBuffer w = java.nio.ByteBuffer.allocate(20 + k.length).order(java.nio.ByteOrder.LITTLE_ENDIAN); w.putInt(k.length).putInt(Math.max(c.regs, m.slots) + 1).putInt(c.ask).putInt(m.most + 8).putInt(EACH).put(k); java.nio.file.Files.write(java.nio.file.Path.of(a[1]), w.array()); return; }
    long at = Machine.code(m.code());
    CyclicBarrier b = new CyclicBarrier(n); long[] bad = new long[n], asked = new long[n], none = new long[n]; Throwable[] end = new Throwable[1]; Thread[] l = new Thread[n];
    for (int k = 0; k < n; k++) { int me = k; l[k] = new Thread(() -> { try {
      long[] g = new long[Math.max(c.regs, m.slots) + 1], o = new long[m.most + 8], table; synchronized (t) { table = t.table; }
      for (int i = 0; i < rounds; i++) {
        long s = seed * 1000003 + i, want = 0; for (int j = 0; j < EACH; j++) want = want * 31 + answer(j, s); b.await(); Arrays.fill(g, 0); g[1] = s; o[0] = 2; o[1] = o.length - m.most; int k1;
        while ((k1 = Machine.exec(at, g, o, table, t.cells)) == 3) { asked[me]++; synchronized (t) { if (!t.shared(g, c.ask)) throw new IllegalStateException("no room"); table = t.table; } }
        if (k1 != 1 || o[3] != want) bad[me]++; none[me] += o[4];
      } } catch (Throwable e) { synchronized (end) { if (end[0] == null) end[0] = e; } b.reset(); } }); l[k].start(); }
    for (Thread x : l) x.join(); if (end[0] != null) throw new IllegalStateException("a thread has failed", end[0]); long w = 0, z = 0, y = 0; for (int k = 0; k < n; k++) { w += bad[k]; z += asked[k]; y += none[k]; }
    System.out.println(n + " threads, " + rounds + " rounds: " + z + " questions of " + (long) rounds * EACH + " that were new, " + w + " wrong results, " + y + " answers that nobody had written yet"); if (w > 0) System.exit(1);
  }
}
