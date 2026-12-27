package stla.spec;

import java.util.*;
import tlc2.tool.*;
import tlc2.tool.impl.*;
import util.SimpleFilenameToStream;
import util.ToolIO;

/**
 * WholeT SPEC CONFIG [STATES [SEED]]: the code for a whole state against the code of the single actions. For each state both make their next states.
 * The new rows must be the packed words of the old ones, in the same order, with the hash that {@link Pack} computes; the new code may only ask
 * where the old one does or where a value has no place. The tests of rows must say the same as those of the words. Layouts are also made
 * too narrow on purpose, with a random seed.
 */
public final class WholeT {
  /** The answers of the engine: code can ask for them, and for parts of values. */
  private static Terms terms;
  static long[] run(Code c, long[] in, int inputs, List<V[]> out, List<long[]> regs) { long[] r = Arrays.copyOf(in, c.regs); return Code.run(c, r, out, regs, terms) ? r : null; }
  /** The number of an EMIT. */
  static int which(Code c, V[] s) { return Math.max(0, which(c.all, s, new int[1])); }
  /** The same EMIT, and which action it stands for: in the loop over a group the member counts, too. */
  private static Code.Ins emit(Code.Text l, V[] s) { for (Code.Ins i = l.first; i != null; i = i.next) { if (i.op == Code.EMIT && i.state == s) return i; if (i.yes != null) { Code.Ins k = emit(i.yes, s); if (k != null) return k; } if (i.no != null) { Code.Ins k = emit(i.no, s); if (k != null) return k; } } return null; }
  static int action(Code c, V[] s, long[] r, List<Integer> of, List<Integer> each) { Code.Ins i = emit(c.all, s); int k = (int) i.k; return of.get(k) + (i.member > 0 ? each.get(k) * (int) r[i.member] : 0); }
  private static int which(Code.Text l, V[] s, int[] n) { for (Code.Ins i = l.first; i != null; i = i.next) { if (i.op == Code.EMIT) { if (i.state == s) return n[0]; n[0]++; } if (i.yes != null) { int k = which(i.yes, s, n); if (k >= 0) return k; } if (i.no != null) { int k = which(i.no, s, n); if (k >= 0) return k; } } return -1; }
  public static void main(String[] a) throws Exception {
    tlc2.util.FP64.Init(1);
    int most = a.length > 2 ? Integer.parseInt(a[2]) : 2000; Random rnd = new Random(a.length > 3 ? Long.parseLong(a[3]) : 1);
    ToolIO.out = new java.io.PrintStream(java.io.OutputStream.nullOutputStream()); ToolIO.err = ToolIO.out; java.io.PrintStream o = System.out;
    FastTool tool;
    try { tool = new FastTool(a[0], a[1], new SimpleFilenameToStream()); } catch (Throwable e) { o.println("NOT READ " + e); return; }
    Set<Long> seen = new HashSet<>(); ArrayDeque<TLCState> q = new ArrayDeque<>(); List<TLCState> all = new ArrayList<>();
    try {
      StateVec v = tool.getInitStates();
      for (int i = 0; i < v.size(); i++) if (tool.isInModel(v.elementAt(i)) && seen.add(v.elementAt(i).fingerPrint())) { q.add(v.elementAt(i)); all.add(v.elementAt(i)); }
      while (!q.isEmpty() && all.size() < most) { TLCState s = q.poll(); for (Action x : tool.getActions()) { StateVec n = tool.getNextStates(x, s); for (int i = 0; i < n.size(); i++) { TLCState t = n.elementAt(i); if (tool.isInModel(t) && tool.isInActions(s, t) && seen.add(t.fingerPrint())) { q.add(t); all.add(t); } } } }
    } catch (Throwable e) { }
    if (all.isEmpty()) { o.println("NO STATES"); return; }
    Engine n = new Engine(tool); terms = n.terms; int learn = 1 + rnd.nextInt(all.size());
    for (TLCState s : all.subList(0, learn)) n.learn(s);
    for (Shape s : n.shapes) if (s.holds()) { o.println("HELD"); return; }
    n.compile();
    Pack.Seen z = new Pack.Seen(n.words); List<long[]> rows = new ArrayList<>();
    for (TLCState s : all) { long[] w = n.read(s); if (w != null) { rows.add(w); if (rows.size() <= learn) z.add(w, 1); } }
    if (z.states == 0) { o.println("NO ROWS"); return; }
    Pack p = Pack.of(n.shapes, z, false); long same = 0, asked = 0, narrow = 0, tests = 0, wider = 0; int size = 0, before = 0, regs = 0; String bad = null;
    if (rnd.nextInt(3) == 0) p = p.squeeze(rnd);
    Code w = null; Code[] t = null; List<Integer> of = null, each = null; V[] now = null; int[] at = {n.words + 1}; V[] old = new V[n.shapes.length]; int[] at0 = {1}; for (int i = 0; i < old.length; i++) old[i] = n.shapes[i].value(at0); now = V2.renumber(old, at); V[] next = now, one = old;
    Code[] plain = n.tests();
    for (long[] in : rows) {
      while (!p.fits(in, 1)) { p = p.with(in, 1); w = null; wider++; }
      if (w == null) { w = Whole.next(n.codes, n.groups, n.shapes, p, n.kept, of = new ArrayList<>(), each = new ArrayList<>(), new ArrayList<>()); t = new Code[plain.length]; for (int i = 0; i < t.length; i++) t[i] = plain[i] == null ? null : Whole.test(plain[i], p, i == 1 || i == 2 ? 2 : 1, i == 3 ? 1 : 0); size = w.size; regs = w.regs; for (Code c : n.codes) before += c.size; }
      long[] row = new long[p.width + 1], back = new long[n.words + 1]; if (!p.pack(in, 1, row, 1)) { bad = "a row that does not fit"; break; }
      p.unpack(row, 1, back, 1); if (!Arrays.equals(in, back)) { bad = "another state from the row"; break; }
      List<V[]> out = new ArrayList<>(); List<long[]> r = new ArrayList<>(); if (run(w, row, p.width + 1, out, r) == null) { bad = "the new code ends early"; break; }
      int up = 0;
      for (int c = 0; c < n.codes.length && bad == null; c++) {
        // What the single action says: null if it asks, or if one of its next states has no place.
        List<V[]> l = new ArrayList<>(); List<long[]> qr = new ArrayList<>(), x = new ArrayList<>(); boolean ok = run(n.codes[c], n.inputs(c, in), n.words + 2, l, qr) != null, place = true;
        if (ok) for (int i = 0; i < l.size(); i++) { long[] words = new long[n.words + 1]; Fit f = Fit.of(l.get(i), n.shapes, n.kept); List<Integer> k = new ArrayList<>(); for (V v : l.get(i)) V2.registers(v, k); long[] u = new long[k.size() + 1]; for (int j = 0; j < k.size(); j++) u[j + 1] = qr.get(i)[k.get(j)]; if (f == null || !f.of(u, 1, words, 1) || !p.fits(words, 1)) place = false; else x.add(words); }
        if (up < out.size() && out.get(up) == null && r.get(up)[0] == c) { asked++; long why = r.get(up)[1]; up++; if (ok && place || why >= Whole.OWN && ok) bad = "the new code asks: " + w.reasons.get((int) why); else if (ok) narrow++; continue; }
        if (!ok || !place) { bad = "the new code does not ask"; break; }
        for (int i = 0; i < x.size() && bad == null; i++, up++) {
          if (up >= out.size() || out.get(up) == null || action(w, out.get(up), r.get(up), of, each) != c) { bad = "next state " + (i + 1) + " of action " + (c + 1) + " is missing"; break; }
          long[] e = new long[p.width + 1]; p.pack(x.get(i), 1, e, 1); long[] g = new long[p.width + 1]; for (int k = 0; k < p.width; k++) g[k + 1] = r.get(up)[((V.Int) out.get(up)[k]).r];
          if (!Arrays.equals(e, g)) bad = "next state " + (i + 1) + ": " + Arrays.toString(e) + " and " + Arrays.toString(g);
          else if (r.get(up)[((V.Int) out.get(up)[p.width]).r] != p.hash(e, 1)) bad = "the hash of next state " + (i + 1);
          for (int k = 0; k < t.length && bad == null; k++) if (t[k] != null) {
            long[] u = new long[2 * n.words + 2], v = new long[2 * p.width + 2]; if (k == 3) u[n.words + 1] = v[p.width + 1] = -1;
            if (k == 0 || k == 3) { System.arraycopy(x.get(i), 1, u, 1, n.words); System.arraycopy(e, 1, v, 1, p.width); } else { System.arraycopy(in, 1, u, 1, n.words); System.arraycopy(x.get(i), 1, u, n.words + 1, n.words); System.arraycopy(row, 1, v, 1, p.width); System.arraycopy(e, 1, v, p.width + 1, p.width); }
            long[] y = run(plain[k], u, 0, new ArrayList<>(), new ArrayList<>()), d = run(t[k], v, 0, new ArrayList<>(), new ArrayList<>()); tests++;
            if (y == null != (d == null) || y != null && y[0] != d[0]) bad = "test " + k + ": " + (y == null ? "asks" : "" + y[0]) + " and " + (d == null ? "asks" : "" + d[0]);
          }
          same++;
        }
      }
      if (bad == null && up != out.size()) bad = "too many next states";
      if (bad != null) break;
    }
    o.println((bad == null ? "ok " : "DIFFERENT ") + rows.size() + " states, " + n.words + " words in " + p.width + ", " + same + " next states the same, " + asked + " ask, " + narrow + " of them for a place, " + tests + " tests, " + wider + " wider layouts, " + before + " instructions became " + size + ", " + regs + " registers");
    if (bad != null) o.println(bad);
  }
}
