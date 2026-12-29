package stla.spec;

import java.util.*;
import tlc2.value.impl.*;

/** LookT LIBRARY SEED COUNT: random code with questions, loops, cells and fields of records, by the machine and by the interpreter. Everything that comes out has to be the same, also when the tables run full and start again. */
public final class LookT {
  static Random r; static Code c; static List<Integer> have; static List<Integer> cells; static int deep, inputs; static Terms t; static Terms.Question[] q;
  static int pick() { return have.get(r.nextInt(have.size())); }
  /** Values that both have, each with six members or more, so a place up to 7 is there in each of them. Some have a piece of their own. */
  static long[] words; static int word() { int a = c.constant(words[r.nextInt(words.length)]); return r.nextInt(5) == 0 ? a : c.pick(c.op(Code.LT, pick(), pick()), a, word()); }
  static long[] values(Terms t, Random r) {
    long[] w = new long[8]; for (int i = 0; i < w.length; i++) { int m = i < 2 ? 70000 : 6 + r.nextInt(30); if (i < 2 && r.nextInt(10) > 0) m = 20; int[] p = new int[m]; int x = r.nextInt(100) - 50; for (int k = 0; k < m; k++) p[k] = t.atom(Terms.INT, x += 1 + r.nextInt(3)); w[i] = t.word(t.tuple(i % 2 == 0 ? Terms.SET : Terms.TUPLE, p, m)); } return w;
  }
  /** Records with one to twelve fields, and the classes of all names, of which some are in no record. The first record has a name that is less than 0 as a number of 32 bits, if there is one. */
  static long[] records; static int[] names;
  static long[] records(Terms t, Random r) {
    int[] all = new int[16]; for (int i = 0; i < all.length; i++) all[i] = i * 7 + r.nextInt(7); long[] w = new long[6]; names = new int[all.length];
    for (int i = 0; i < w.length; i++) { int m = 1 + r.nextInt(12); int[] p = new int[m], v = new int[m]; int at = r.nextInt(3); for (int k = 0; k < m; k++) { p[k] = all[at]; at += 1 + (at + m - k < 13 ? r.nextInt(2) : 0); v[k] = t.atom(Terms.INT, r.nextInt(1000) - 500); } w[i] = t.word(t.function(Terms.RECORD, p, v)); }
    for (int i = 0; i < all.length; i++) names[i] = t.cls(t.atom(Terms.STR, all[i])); return w;
  }
  static int record() { int a = c.constant(records[r.nextInt(records.length)]); return r.nextInt(3) == 0 ? a : c.pick(c.op(Code.LT, pick(), pick()), a, record()); }
  static void write(int n) {
    int mark = have.size();
    for (int k = 0; k < n; k++) if (words != null && r.nextInt(6) == 0) have.add(c.field(record(), names[r.nextInt(names.length)])); else if (words != null && r.nextInt(5) == 0) { int w = word(); have.add(r.nextBoolean() ? c.read(w, c.op(Code.AND, pick(), c.constant(3)), 2 + r.nextInt(3)) : r.nextBoolean() ? c.kind(w) : c.parts(w)); } else switch (r.nextInt(deep > 2 ? 9 : 13)) {
      case 0: have.add(c.constant(r.nextInt(3) == 0 ? r.nextLong() : r.nextInt(20) - 5)); break;
      case 1: case 2: { int[] ops = {Code.ADD, Code.SUB, Code.MUL, Code.AND, Code.OR, Code.XOR, Code.EQ, Code.LT}; have.add(c.op(ops[r.nextInt(ops.length)], pick(), pick())); break; }
      case 3: have.add(c.pick(c.op(Code.LT, pick(), pick()), pick(), pick())); break;
      case 4: case 5: case 6: have.add(c.look(q[r.nextInt(q.length)], c.op(Code.AND, pick(), c.constant(r.nextInt(4) == 0 ? 0xffff : 31)), r.nextBoolean() ? pick() : c.constant(r.nextInt(4)))); break;
      case 7: if (!cells.isEmpty()) c.set(cells.get(r.nextInt(cells.size())), pick()); break;
      case 8: if (!cells.isEmpty()) have.add(c.get(cells.get(r.nextInt(cells.size())))); else cells.add(c.cell(pick())); break;
      case 9: case 10: { deep++; int count = c.op(Code.AND, pick(), c.constant(r.nextInt(4) == 0 ? 15 : 3)), size = have.size(), cs = cells.size(), stop = cs == 0 || r.nextInt(3) == 0 ? 0 : cells.get(r.nextInt(cs)); c.loop(count, stop, i -> { have.add(i); write(1 + r.nextInt(5)); }); while (have.size() > size) have.remove(have.size() - 1); while (cells.size() > cs) cells.remove(cells.size() - 1); deep--; break; }
      case 11: { deep++; int size = have.size(), cs = cells.size(); c.when(c.op(Code.LT, pick(), pick()), () -> write(1 + r.nextInt(5))); while (have.size() > size) have.remove(have.size() - 1); while (cells.size() > cs) cells.remove(cells.size() - 1); deep--; break; }
      default: emit();
    }
    if (deep > 0) while (have.size() > mark) have.remove(have.size() - 1);
  }
  static void emit() { V[] v = new V[1 + r.nextInt(4)]; for (int k = 0; k < v.length; k++) v[k] = new V.Int(pick()); c.add(c.emit(v, -1)); }
  static String show(Code.Text l, String in) { StringBuilder b = new StringBuilder(); for (Code.Ins i = l.first; i != null; i = i.next) { b.append(in).append(i.op).append(" to ").append(i.op == Code.MOVE ? i.k : i.to).append(" from ").append(i.a).append(" ").append(i.b).append(" ").append(i.c).append(" k ").append(i.k); if (i.state != null) for (V v : i.state) b.append(" r").append(((V.Int) v).r); b.append("\n"); if (i.yes != null) b.append(show(i.yes, in + "  ")); if (i.no != null) b.append(in).append("else\n").append(show(i.no, in + "  ")); } return b.toString(); }
  public static void main(String[] a) throws Exception {
    System.load(a[0]); long seed = Long.parseLong(a[1]); int count = Integer.parseInt(a[2]), same = 0, asks = 0, looks = 0, loops = 0, late = 0; long misses = 0;
    for (int k = 0; k < count; k++) {
      r = new Random(seed * 1000003 + k); r.nextInt(); Kept kept = new Kept(); long room = r.nextInt(3) == 0 ? 30000 : 100000000; t = new Terms(kept, room); kept.terms = t; Terms other = new Terms(new Kept(), room);
      q = new Terms.Question[3]; Terms.Question[] p = new Terms.Question[3];
      for (int i = 0; i < 3; i++) { int x = i; q[i] = question(x); p[i] = question(x); if (x == 2) q[i].sure = p[i].sure = true; t.number(q[i]); other.number(p[i]); }
      long o1 = r.nextLong(); words = null; if (room > 1000000) { words = values(t, new Random(o1)); if (!Arrays.equals(words, values(other, new Random(o1)))) throw new RuntimeException("other numbers for the same values"); records = records(t, new Random(o1)); int[] n = names; if (!Arrays.equals(records, records(other, new Random(o1))) || !Arrays.equals(n, names)) throw new RuntimeException("other numbers for the same records"); }
      inputs = 1 + 1 + r.nextInt(5); c = new Code(inputs, 5000); c.terms = t; have = new ArrayList<>(); cells = new ArrayList<>(); for (int i = 1; i < inputs; i++) have.add(i); deep = 0;
      try { write(4 + r.nextInt(25)); emit(); } catch (Code.Ask e) { c.ask(e); } catch (Code.TooLong e) { late++; continue; }
      c.verify(inputs); if (r.nextBoolean()) { Clean.drop(c); c.verify(inputs); }
      Mach m = new Mach(c, false); long at = Machine.code(m.code()); if (c.looks) looks++;
      boolean bad = false;
      for (int s = 0; s < 6 && !bad; s++) {
        long[] in = new long[Math.max(m.slots, inputs) + 1], u = new long[c.regs]; for (int i = 1; i < inputs; i++) in[i] = u[i] = r.nextInt(3) == 0 ? r.nextLong() : r.nextInt(40) - 8;
        List<V[]> out = new ArrayList<>(); List<long[]> regs = new ArrayList<>(); String x, y;
        try { x = Code.run(c, u, out, regs, other) ? "ends" : "asks " + Code.asked; } catch (Terms.Full e) { x = "full"; }
        long[] o = new long[Math.max(4096, m.most * 4) + 2]; int w;
        try { while (true) { o[0] = 2; o[1] = o.length - m.most; w = Machine.go(at, in.clone(), o, t, c); if (w != 2) break; if (o.length > 1 << 22) break; o = new long[o.length * 2]; } long[] g = in.clone(); if (w == 0) { o[0] = 2; Machine.go(at, g, o, t, c); y = "asks " + g[0]; } else y = w == 1 ? "ends" : "too much"; } catch (Terms.Full e) { y = "full"; }
        if (x.equals("full") || y.equals("full")) { late++; break; }
        if (!x.equals(y)) { bad = true; System.out.println("DIFFERENT " + seed + "/" + k + ": interpreter " + x + ", machine " + y); break; }
        if (x.startsWith("asks")) { asks++; continue; }
        int z = 2; for (int i = 0; i < out.size() && !bad; i++) { V[] v = out.get(i); z++; for (V b : v) if (o[z++] != regs.get(i)[((V.Int) b).r]) bad = true; } if (z != o[0]) bad = true;
        if (bad) { System.out.println("DIFFERENT " + seed + "/" + k + ": results of " + out.size()); if (Boolean.getBoolean("show")) { System.out.println(show(c.all, "")); for (int i = 0; i < out.size(); i++) { for (V b : out.get(i)) System.out.print(regs.get(i)[((V.Int) b).r] + " "); System.out.println(); } System.out.println(Arrays.toString(Arrays.copyOf(o, (int) Math.min(40, o[0]))) + " in " + Arrays.toString(in)); return; } } else same++;
      }
      Machine.free(at, m.n); misses += t.dropped;
    }
    System.out.println(count + " programs: " + same + " runs the same, " + asks + " ask the same, " + looks + " programs with questions, " + late + " without room, tables emptied " + misses + " times");
  }
  static Terms.Question question(int x) { return new Terms.Question() { @Override long answer(long a, long b) { return x == 0 ? a * 31 + b : x == 1 ? (a + b & 7) == 3 ? Terms.NO : a ^ b : a - b & 63; } }; }
}
