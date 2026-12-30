package stla.spec;

import java.util.*;

/**
 * Code for one question. The words that the question is about stand in its registers from 1 on, and its result is the answer. It can ask other questions, also the same one for other words. So something
 * that uses itself has its answers by code, too, as deep as it goes.
 */
final class Alone {
  private final Questions q; private final Questions.Work work; private final Code code; private long at; private int slots;
  /** Registers that nobody uses at the moment: the question can be asked again before it is answered. */
  private final ArrayDeque<long[]> free = new ArrayDeque<>(); private final long[] out = new long[8];
  /** Whether the last answer is one. If not, TLC's evaluator has to look at it: it can do more, or finds out what is wrong. */
  boolean good;
  private int runs, open, last;
  /** Why the last run has asked. */
  String why() { return "code asks: " + code.reasons.get(last); }
  private Alone(Questions q, Questions.Work w, Code c) { this.q = q; work = w; code = c; }
  /** Null if there is no such code. */
  static Alone of(Questions q, Questions.Work w, Engine.Part p) {
    boolean early = q.quiet.early; q.quiet.early = w.early; int o = Run.doing(Run.MAKING);
    try {
      int in = Questions.INPUTS; Code c = q.engine.extra(new V[tlc2.tool.TLCState.Empty.getVars().length], in, () -> { q.engine.comp.code.fix(w.fixed); p.write(); }); if (c == null) { w.open = "no code: " + q.engine.none; return null; }
      Clean.drop(c); Alone r = new Alone(q, w, c); r.slots = c.regs;
      if (Run.MACHINE > 0) try { Mach m = new Mach(c); r.at = Machine.code(m.code()); r.slots = c.slots; } catch (LinkageError e) { }
      return r;
    } catch (Terms.Full e) { throw e; } catch (IllegalStateException e) { Run.slip(e, "while code was made"); w.open = "no code: " + e; return null; } catch (RuntimeException | StackOverflowError e) { Run.mine(e); w.open = "no code: " + e; return null; } finally { q.quiet.early = early; Run.doing(o); }
  }
  long of(long[] w) {
    long[] r = free.poll(); if (r == null) r = new long[slots]; System.arraycopy(w, 0, r, 1, work.n); runs++; boolean ok = false; long k = 0;
    try { ok = at == 0 ? Code.run(code, r, null, null, q.terms) : Machine.go(at, r, out, q.terms, code) == 1; k = r[0]; if (!ok) last = at == 0 ? Code.asked : (int) k; } finally { free.add(r); }
    if (ok && Run.MACHINE == 2) { long x; try { x = work.tlc(w); } catch (IllegalStateException | Terms.Full e) { throw e; } catch (tlc2.tool.impl.QuietTool.NewString e) { x = Terms.NO; } catch (tlc2.tool.impl.QuietTool.Stop e) { x = k; } catch (RuntimeException e) { x = Terms.NO; } if (x != k) throw new IllegalStateException("code gives " + q.terms.show(k, work.want) + ", TLC " + q.terms.show(x, work.want) + " for " + q.why(work.number)); }
    if (!ok) open++; good = ok; return k;
  }
  /**
   * The same for one of several workers, while the others go on: `t` is its view of the values. It has registers of its own there, and what the code asks it works out itself, too, where that is possible. Where the code comes to something that TLC has to do, this is `LATER`: then it runs once more under the monitor, which
   * decides what the answer is and whether there is still code for the question.
   */
  long beside(Terms t, long[] w) {
    if (at == 0 || t.deep >= 60) return Terms.LATER; long[] r = t.registers(slots); System.arraycopy(w, 0, r, 1, work.n); if (code.hold > 0) r[code.hold] = 0; t.deep++;
    try {
      int k; while ((k = Machine.exec(at, r, t.none, t.table, t.cells())) == 3) if (!t.asked(r, code.ask)) throw new Terms.Crowd();
      // Only for `bad`, so it doesn't have to be exact.
      if (k == 1 && (++t.turns & 15) == 0) runs += 16; return k == 1 ? r[0] : Terms.LATER;
    } finally { t.deep--; t.registers(r); }
  }
  /** Whether it asks so often that TLC's evaluator alone would be faster. */
  boolean bad(long took, int times) {
    if (runs > 100 && open > runs / 2) return true; if (asks == null || Questions.VALUES > 1) return false; double mean = (double) took / Math.max(1, times); return spent > 10000000 + 2 * mean * runs || runs > 100 && (spent > mean * runs || asks.times > runs / 2);
  }
  /** For code that asks TLC's evaluator about the values of names: that question, and how long all runs took. If these are nearly always new values, or if that takes longer than all of it in the evaluator, there is nothing to gain. */ Questions.Work asks; long spent;
}
