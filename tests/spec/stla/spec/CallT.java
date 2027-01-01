package stla.spec;

import java.util.*;

/**
 * CallT LIBRARY SEED COUNT: random code with functions that call themselves and each other, deeper than there may be calls at times, and with groups of actions whose members ask; by the machine and by the interpreter of `Code`. Everything that comes out has to be the same: the result, the next states, and
 * which action of which member has asked. Behind the words of the code stand some that nobody may write. In half of the runs there is no room for the next states, so the machine has to say so, and may not write behind the end.
 */
public final class CallT {
  static final int DEEPER = Function.DEEP + 12; static Random r; static Code c; static List<Integer> have; static Terms t; static Terms.Question q; static List<Function> all;
  static int any() { return have.get(r.nextInt(3) == 0 ? r.nextInt(have.size()) : have.size() - 1 - r.nextInt(Math.min(have.size(), 5))); }
  static void work(int n) { for (int i = 0; i < n; i++) { int[] ops = {Code.ADD, Code.SUB, Code.MUL, Code.AND, Code.OR, Code.XOR, Code.EQ, Code.LT}; have.add(r.nextInt(6) == 0 ? c.constant(r.nextInt(3) == 0 ? r.nextLong() : r.nextInt(100)) : r.nextInt(8) == 0 ? c.look(q, c.op(Code.AND, any(), c.constant(15)), c.constant(r.nextInt(3))) : c.op(ops[r.nextInt(ops.length)], any(), any())); } }
  /** The first argument says how many calls there are still to be: 0 is the end. */
  static Function function(int id) {
    int args = 1 + 1 + r.nextInt(5), results = 1 + r.nextInt(6); Function f = new Function("f" + id, args, results); Code k = new Code(f.inputs(), 20000), was = c; List<Integer> old = have; k.terms = t; c = k; have = new ArrayList<>(); for (int i = 0; i < args; i++) have.add(Function.HEAD + i);
    try {
      int n = Function.HEAD; work(3 + r.nextInt(8)); int[] cells = new int[results]; for (int i = 0; i < results; i++) cells[i] = k.cell(any()); int before = have.size();
      k.when(k.op(Code.LT, k.constant(0), n), () -> {
        int less = k.op(Code.SUB, n, k.constant(1)); if (r.nextInt(4) == 0) k.need(k.not(k.op(Code.EQ, k.op(Code.AND, any(), k.constant(1023)), k.constant(7))), "a member that asks"); Function g = all.isEmpty() || r.nextInt(3) > 0 ? f : all.get(r.nextInt(all.size())); int[] in = new int[g.args]; in[0] = less; for (int i = 1; i < in.length; i++) in[i] = any(); int first = k.call(g, in);
        for (int i = 0; i < g.results; i++) have.add(first + i); work(1 + r.nextInt(5)); for (int i = 0; i < results; i++) k.set(cells[i], any());
      });
      while (have.size() > before) have.remove(have.size() - 1); int[] out = new int[results]; for (int i = 0; i < results; i++) out[i] = r.nextInt(3) == 0 ? any() : k.get(cells[i]); k.results(f, out); k.verify(f.inputs()); if (r.nextBoolean()) Clean.drop(k); f.code = k;
    } finally { c = was; have = old; } return f;
  }
  static void emit(int member) { V[] v = new V[1 + r.nextInt(5)]; for (int i = 0; i < v.length; i++) v[i] = new V.Int(any()); Code.Ins i = c.emit(v, -1); i.member = member; c.add(i); }
  /** Some go exactly as deep as they may, or one call less or more: there a limit that is off by one shows. */
  static int deepest(Random s) { int k = s.nextInt(8); return k == 0 ? DEEPER : k < 3 ? Function.DEEP - 3 + s.nextInt(6) : s.nextInt(12); }
  public static void main(String[] a) throws Exception {
    System.load(a[0]); long seed = Long.parseLong(a[1]); int count = Integer.parseInt(a[2]), ends = 0, asks = 0, marks = 0, deep = 0, full = 0, late = 0; long states = 0;
    for (int k = 0; k < count; k++) {
      r = new Random((seed * 1000003L + k) * 0x9E3779B97F4A7C15L); Kept kept = new Kept(); t = new Terms(kept, 1 << 24); kept.terms = t; Terms other = new Terms(new Kept(), 1 << 24); q = question(); t.number(q); other.number(question()); all = new ArrayList<>(); int inputs = 3 + r.nextInt(5); c = new Code(inputs, 100000); c.terms = t; have = new ArrayList<>(); for (int i = 1; i < inputs; i++) have.add(i);
      try {
        for (int i = r.nextInt(4); i >= 0; i--) all.add(function(all.size())); work(3 + r.nextInt(6));
        for (int i = 1 + r.nextInt(3); i > 0; i--) if (r.nextInt(3) == 0) {
          // A group of actions: the same code for each member, and what asks is written down with the number of the action.
          int each = 1 + r.nextInt(3), size = have.size(), from = r.nextInt(20); int[] members = {c.constant(2 + r.nextInt(5))};
          c.loop(members[0], m -> { int base = have.size(); have.add(m); int kept1 = c.op(Code.ADD, m, c.constant(1)); have.add(kept1); for (int j = 0; j < each; j++) { Code.Ins x = new Code.Ins(Code.TRY, c.regs++, 0, 0, 0, from + j); x.member = m; x.each = each; int had = have.size(); x.yes = c.block(() -> { work(1 + r.nextInt(3)); if (r.nextBoolean()) emit(m); c.need(c.not(c.op(Code.EQ, c.op(Code.AND, any(), c.constant(3)), c.constant(r.nextInt(4)))), "an action"); emit(m); }); while (have.size() > had) have.remove(have.size() - 1); c.add(x); } while (have.size() > base) have.remove(have.size() - 1); });
          while (have.size() > size) have.remove(have.size() - 1);
        } else { Function f = all.get(r.nextInt(all.size())); int[] in = new int[f.args]; in[0] = 1; for (int j = 1; j < in.length; j++) in[j] = any(); int first = c.call(f, in); for (int j = 0; j < f.results; j++) have.add(first + j); work(1 + r.nextInt(4)); emit(0); }
        c.add(new Code.Ins(Code.RESULT, 0, any(), 0, 0, 0));
      } catch (Code.Ask e) { late++; continue; } catch (Code.TooLong e) { late++; continue; }
      c.verify(inputs); if (r.nextBoolean()) Clean.drop(c); Mach m = new Mach(c, false); long at = Machine.code(m.code()); final int GUARD = 6; final long G = 0x5a5a5a5a5a5aL;
      for (int s = 0; s < 6; s++) {
        long[] in = new long[Math.max(m.slots, c.regs) + GUARD], u = new long[c.regs]; for (int i = 1; i < inputs; i++) in[i] = u[i] = i == 1 ? deepest(r) : r.nextInt(3) == 0 ? r.nextLong() : r.nextInt(300) - 20; for (int i = 0; i < GUARD; i++) in[in.length - 1 - i] = G; if (u[1] >= Function.DEEP) deep++; long[] first = in.clone();
        List<V[]> out = new ArrayList<>(); List<long[]> regs = new ArrayList<>(); boolean x = Code.run(c, u, out, regs, other); long[] o = new long[8192]; int w; while (true) { System.arraycopy(first, 0, in, 0, in.length); o[0] = 2; o[1] = o.length - m.most; w = Machine.go(at, in, o, t, c); if (w != 2) break; o = new long[o.length * 4]; }
        String bad = null; if (w != (x ? 1 : 0)) bad = "it ends with " + w; for (int i = 0; i < GUARD; i++) if (in[in.length - 1 - i] != G) bad = "it writes behind its words"; int z = 2;
        if (bad == null && x) { if (in[0] != u[0]) bad = "another result"; for (int i = 0; i < out.size() && bad == null; i++) { V[] v = out.get(i); long[] g = regs.get(i); if (v == null) { marks++; if (o[z] != -1 - g[0] || o[z + 1] != g[1]) bad = "another action asks: " + o[z] + " " + o[z + 1] + " and not " + (-1 - g[0]) + " " + g[1]; z += 2; continue; } states++; int id = (int) o[z], member = (int) (o[z] >>> 32); z++; if (id < 0 || id >= m.shown.size() || m.shown.get(id) != v) bad = "another next state"; for (V b : v) if (o[z++] != g[((V.Int) b).r]) bad = "another value"; } if (bad == null && z != o[0]) bad = "another number of next states"; }
        if (bad != null) { System.out.println("DIFFERENT " + seed + "/" + k + " run " + s + ": " + bad); System.exit(1); } if (x) ends++; else asks++;
        if (x && z > 40 && s % 2 == 0) { long[] p = new long[z / 2 + 8]; p[0] = 2; p[1] = Math.max(2, p.length - 4 - m.most); if (p[1] + m.most + 4 > p.length) continue; for (int i = p.length - 4; i < p.length; i++) p[i] = G; System.arraycopy(first, 0, in, 0, in.length); w = Machine.go(at, in, p, t, c); if (w != 2) bad = "no word that there is no room: " + w; for (int i = p.length - 4; i < p.length; i++) if (p[i] != G) bad = "it writes behind the room for next states"; if (bad != null) { System.out.println("DIFFERENT " + seed + "/" + k + " run " + s + ": " + bad); System.exit(1); } full++; }
      }
      Machine.free(at, m.n);
    }
    System.out.println(count + " programs: " + ends + " runs end the same, " + asks + " ask the same, " + states + " next states, " + marks + " actions that ask, " + deep + " runs with calls deeper than there may be, " + full + " without room, " + late + " programs left out");
  }
  static Terms.Question question() { return new Terms.Question() { @Override long answer(long a, long b) { return (a * 31 + b * 7) % 5 == 3 ? Terms.NO : a * 1003 ^ b; } }; }
}
