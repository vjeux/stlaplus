package stla.spec;
import java.nio.file.*; import java.util.*;
/** Random code: writes what the reference and the machine code say, for a small C program that runs the machine code. */
public class MachT {
  static Random r; static Code c; static int regs(List<Integer> l) { return l.get(r.nextInt(l.size())); }
  static void list(List<Code.Ins> to, List<Integer> have, int d, int n) {
    List<Code.Ins> old = c.cur; c.cur = to;
    for (int i = 0; i < n; i++) { int k = r.nextInt(24);
      if (k < 3) { long[] v = {0, 1, -1, 2, 7, 63, 1L << 31, -(1L << 31), r.nextLong(), r.nextInt(), 1L << r.nextInt(64)}; have.add(c.constant(v[r.nextInt(v.length)])); }
      else if (k < 16) { int[] ops = {Code.ADD, Code.SUB, Code.MUL, Code.AND, Code.OR, Code.XOR, Code.EQ, Code.LT, Code.COUNT}; int o = ops[r.nextInt(ops.length)], a = regs(have), b = r.nextInt(5) == 0 ? a : regs(have); have.add(c.put(o, a, b, 0, 0)); }
      else if (k < 18) { int s = c.constant(r.nextInt(64)); have.add(c.put(r.nextBoolean() ? Code.SHL : Code.SHR, regs(have), r.nextInt(6) == 0 ? regs(have) : s, 0, 0)); }
      else if (k == 18) { int[] ds = {1, 2, 3, 5, 7, 100, 1 << 30, -3}; int s = c.constant(ds[r.nextInt(ds.length)]); int a = regs(have), x = c.put(Code.SHR, a, c.constant(1), 0, 0); have.add(c.put(r.nextBoolean() ? Code.DIV : Code.REM, x, s, 0, 0)); }
      else if (k == 19) have.add(c.put(Code.PICK, regs(have), regs(have), regs(have), 0));
      else if (k < 22 && d > 0) { int to2 = c.regs++; c.add(new Code.Ins(Code.MOVE, 0, regs(have), 0, 0, to2)); have.add(to2); int cond = r.nextInt(3) == 0 ? regs(have) : c.put(Code.LT, regs(have), regs(have), 0, 0); List<Code.Ins> y = r.nextInt(5) == 0 ? null : new ArrayList<>(), z = r.nextInt(3) == 0 && y != null ? null : new ArrayList<>(); for (List<Code.Ins> q : Arrays.asList(y, z)) if (q != null) { List<Integer> h = new ArrayList<>(have); list(q, h, d - 1, 1 + r.nextInt(6)); if (r.nextInt(3) > 0) { c.cur = q; c.add(new Code.Ins(Code.MOVE, 0, regs(h), 0, 0, to2)); } c.cur = to; } c.branch(cond, y, z); }
      else if (k == 22 && d < 3 && r.nextInt(3) == 0) { c.reasons.add("x"); c.add(new Code.Ins(Code.ASK, 0, 0, 0, 0, c.reasons.size() - 1)); break; }
      else if (k == 23) { Code.Ins e = new Code.Ins(Code.EMIT, 0, 0, 0, 0, 0); e.state = new V[1 + r.nextInt(3)]; for (int j = 0; j < e.state.length; j++) e.state[j] = new V.Int(regs(have)); c.add(e); }
    }
    c.cur = old;
  }
  public static void main(String[] a) throws Exception { Path d = Path.of(a[0]); Files.createDirectories(d); int n = Integer.parseInt(a[2]); java.io.DataOutputStream o = new java.io.DataOutputStream(new java.io.BufferedOutputStream(Files.newOutputStream(d.resolve("cases"))));
    java.nio.ByteBuffer w = java.nio.ByteBuffer.allocate(1 << 26).order(java.nio.ByteOrder.LITTLE_ENDIAN); int asks = 0, emits = 0, bytes = 0;
    for (int i = 0; i < n; i++) { r = new Random(Long.parseLong(a[1]) * 7919 + i); int in = 1 + r.nextInt(8); c = new Code(in + 1, 100000); List<Integer> have = new ArrayList<>(); for (int j = 1; j <= in; j++) have.add(j); list(c.all, have, 3, 4 + r.nextInt(30)); if (r.nextInt(2) == 0) c.add(new Code.Ins(Code.RESULT, 0, regs(have), 0, 0, 0)); c.verify(in + 1); Mach m = new Mach(c); byte[] code = m.code(); bytes += code.length;
      w.clear(); w.putInt(code.length); w.put(code); w.putInt(c.regs); w.putInt(m.most); w.putInt(10); // ten inputs
      for (int t = 0; t < 10; t++) { long[] g = new long[c.regs]; for (int j = 1; j <= in; j++) g[j] = r.nextInt(3) == 0 ? r.nextLong() : r.nextInt(3) == 0 ? r.nextInt() : r.nextInt(6) - 1; for (long x : g) w.putLong(x); List<V[]> out = new ArrayList<>(); List<long[]> regs = new ArrayList<>(); long[] h = g.clone(); boolean ok; try { ok = Code.run(c.all, h, out, regs); } catch (ArithmeticException e) { w.putInt(-1); continue; }
        w.putInt(ok ? 1 : 0); w.putLong(ok ? h[0] : Code.asked); int at = w.position(); w.putInt(0); int k = 0; if (ok) for (int e = 0; e < out.size(); e++) { int id = -1; for (int q = 0, s = 0; q < 1; q++) id = number(c.all, out.get(e), new int[1]); w.putLong(id); k++; for (V v : out.get(e)) { w.putLong(regs.get(e)[((V.Int) v).r]); k++; } emits++; } else asks++; w.putInt(at, k); }
      o.write(w.array(), 0, w.position()); }
    o.close(); System.out.println(n + " pieces of code, " + bytes + " bytes, " + asks + " runs ask, " + emits + " next states"); }
  static int number(List<Code.Ins> l, V[] s, int[] n) { for (Code.Ins i : l) { if (i.op == Code.EMIT) { if (i.state == s) return n[0]; n[0]++; } if (i.yes != null) { int k = number(i.yes, s, n); if (k >= 0) return k; } if (i.no != null) { int k = number(i.no, s, n); if (k >= 0) return k; } } return -1; }
}
