package stla.spec;

import java.nio.file.*;
import java.util.*;

/**
 * MachT DIR SEED N: random pieces of code. Writes what the interpreter says and the machine code into a file, for `macht.c`, which runs the machine
 * code. Every third piece keeps many values alive, so that most of them have no processor register. Every second one goes through Clean.drop first.
 */
public class MachT {
  static Random r; static Code c; static boolean tries;
  static int any(List<Integer> l) { int n = l.size(); return l.get(r.nextInt(3) == 0 ? r.nextInt(n) : n - 1 - r.nextInt(Math.min(n, 6))); }
  static long number() { long[] v = {0, 1, -1, 2, 7, 63, 127, 128, -128, -129, 255, 1L << 31, (1L << 31) - 1, -(1L << 31), -(1L << 31) - 1, 0xffffffffL, 1L << 32, Long.MIN_VALUE, Long.MAX_VALUE, r.nextLong(), r.nextInt(), r.nextInt(10), 1L << r.nextInt(64), (1L << r.nextInt(64)) - 1}; return v[r.nextInt(v.length)]; }
  static int constant(List<Integer> have) { int k = c.constant(number()); if (r.nextInt(3) == 0) have.add(k); return k; }
  static int value(List<Integer> have) { return r.nextInt(5) == 0 ? constant(have) : any(have); }
  static List<Code.Ins> inner(List<Integer> have, int d, int n, int... set) { List<Code.Ins> l = new ArrayList<>(), old = c.cur; List<Integer> h = new ArrayList<>(have); c.cur = l; list(h, d, n); for (int s : set) if (l.isEmpty() || l.get(l.size() - 1).op != Code.ASK) c.add(new Code.Ins(Code.MOVE, 0, any(h), 0, 0, s)); c.cur = old; return l; }
  static void list(List<Integer> have, int d, int n) {
    for (int i = 0; i < n; i++) {
      int k = r.nextInt(30);
      if (k < 12) { int[] ops = {Code.ADD, Code.SUB, Code.MUL, Code.AND, Code.OR, Code.XOR}; have.add(c.put(ops[r.nextInt(ops.length)], value(have), value(have), 0, 0)); }
      else if (k < 14) have.add(c.put(r.nextBoolean() ? Code.SHL : Code.SHR, value(have), r.nextInt(4) == 0 ? any(have) : c.constant(r.nextInt(64)), 0, 0));
      else if (k < 15) { int a = value(have); have.add(c.put(Code.COUNT, a, a, 0, 0)); }
      else if (k < 16) { long[] ds = {1, 2, 3, 5, 7, 100, 1 << 30, -3, 1L << 40}; have.add(c.put(r.nextBoolean() ? Code.DIV : Code.REM, c.put(Code.SHR, value(have), c.constant(1), 0, 0), c.constant(ds[r.nextInt(ds.length)]), 0, 0)); }
      else if (k < 18) have.add(c.put(Code.PICK, value(have), value(have), value(have), 0));
      else if (k < 25) { // a comparison, or its opposite, that something right behind it may use alone
        int one = c.constant(1), u = value(have), v = value(have), a = value(have), b = value(have), x = c.put(r.nextBoolean() ? Code.EQ : Code.LT, u, v, 0, 0);
        if (r.nextInt(3) == 0) x = r.nextBoolean() ? c.put(Code.XOR, x, one, 0, 0) : c.put(Code.XOR, one, x, 0, 0);
        if (r.nextInt(4) == 0) have.add(x);
        if (r.nextInt(3) == 0) { if (r.nextInt(6) == 0) a = x; if (r.nextInt(6) == 0) b = x; have.add(c.put(Code.PICK, x, a, b, 0)); }
        else if (d > 0) {
          int[] set = new int[r.nextInt(3)]; boolean first = r.nextBoolean(); for (int j = 0; j < set.length; j++) { set[j] = c.regs++; if (first) c.add(new Code.Ins(Code.MOVE, 0, value(have), 0, 0, set[j])); }
          Code.Ins y = new Code.Ins(Code.IF, 0, x, 0, 0, 0); int m = 1 + r.nextInt(6); y.yes = r.nextInt(8) == 0 ? null : inner(have, d - 1, m, set); y.no = !first || r.nextInt(3) == 0 ? inner(have, d - 1, m, set) : null; if (y.yes == null && !first) y.yes = inner(have, d - 1, 1, set);
          c.add(y); if (ends(y.yes) && ends(y.no)) return; for (int s : set) have.add(s);
        }
      }
      else if (k < 26 && d < 4 && r.nextInt(3) == 0) { c.reasons.add("x"); c.add(new Code.Ins(Code.ASK, 0, 0, 0, 0, c.reasons.size() - 1)); return; }
      else if (k < 27) { Code.Ins e = new Code.Ins(Code.EMIT, 0, 0, 0, 0, 0); e.state = new V[1 + r.nextInt(r.nextInt(4) == 0 ? 40 : 4)]; for (int j = 0; j < e.state.length; j++) e.state[j] = new V.Int(value(have)); c.add(e); }
      else if (k < 29 && tries && d > 1) { Code.Ins t = new Code.Ins(Code.TRY, c.regs++, 0, 0, 0, r.nextInt(50)); tries = false; t.yes = inner(have, d - 1, 2 + r.nextInt(10)); tries = true; c.add(t); }
    }
  }
  static boolean ends(List<Code.Ins> l) { if (l == null || l.isEmpty()) return false; Code.Ins i = l.get(l.size() - 1); return i.op == Code.ASK || i.op == Code.IF && ends(i.yes) && ends(i.no); }
  public static void main(String[] a) throws Exception {
    Path d = Path.of(a[0]); Files.createDirectories(d); int n = Integer.parseInt(a[2]); long bytes = 0; int asks = 0, emits = 0, marks = 0, memory = 0;
    try (java.io.OutputStream o = new java.io.BufferedOutputStream(Files.newOutputStream(d.resolve("cases.bin")))) {
      java.nio.ByteBuffer w = java.nio.ByteBuffer.allocate(1 << 27).order(java.nio.ByteOrder.LITTLE_ENDIAN);
      for (int i = 0; i < n; i++) {
        r = new Random(Long.parseLong(a[1]) * 7919 + i); int in = 1 + r.nextInt(8); c = new Code(in + 1, 100000); tries = r.nextInt(3) > 0;
        List<Integer> have = new ArrayList<>(); for (int j = 1; j <= in; j++) have.add(j);
        list(have, 5, 5 + r.nextInt(40));
        if (!ends(c.all)) { if (r.nextInt(3) == 0) { int s = any(have); for (int v : have) s = c.put(Code.XOR, c.put(Code.MUL, s, c.constant(31), 0, 0), v, 0, 0); have.add(s); } c.add(new Code.Ins(Code.RESULT, 0, any(have), 0, 0, 0)); }
        if (r.nextBoolean()) Clean.drop(c);
        c.verify(in + 1); Mach m = new Mach(c, false); byte[] code = m.code(); bytes += code.length; if (m.slots > in + 1) memory++;
        w.clear(); w.putInt(code.length); w.put(code); w.putInt(m.slots); w.putInt(m.most); w.putInt(10); // ten inputs
        for (int t = 0; t < 10; t++) {
          long[] g = new long[Math.max(c.regs, m.slots)]; for (int j = 1; j <= in; j++) g[j] = r.nextInt(3) == 0 ? r.nextLong() : r.nextInt(3) == 0 ? r.nextInt() : r.nextInt(6) - 1;
          for (int j = 0; j < m.slots; j++) w.putLong(j <= in ? g[j] : r.nextLong()); // nothing may read what nobody has written
          List<V[]> out = new ArrayList<>(); List<long[]> regs = new ArrayList<>(); boolean ok = Code.run(c.all, g, out, regs, null); if (!ok) asks++;
          w.putInt(ok ? 1 : 0); w.putLong(ok ? g[0] : Code.asked); int at = w.position(); w.putInt(0); int k = 0;
          if (ok) for (int e = 0; e < out.size(); e++) {
            if (out.get(e) == null) { marks++; w.putLong(-1 - regs.get(e)[0]); w.putLong(regs.get(e)[1]); k += 2; continue; }
            int id = -1; for (int q = 0; q < m.shown.size(); q++) if (m.shown.get(q) == out.get(e)) id = q; w.putLong(id); k++; emits++;
            for (V v : out.get(e)) { w.putLong(regs.get(e)[((V.Int) v).r]); k++; }
          }
          w.putInt(at, k); for (int j = 1; j <= in; j++) w.putLong(g[j]);
        }
        w.putInt(in); o.write(w.array(), 0, w.position());
      }
    }
    System.out.println(n + " pieces of code, " + bytes + " bytes, " + memory + " with values in the array, " + asks + " runs ask, " + emits + " next states, " + marks + " marks");
  }
}
