package stla.spec;

import java.util.*;
import tlc2.tool.*;
import tlc2.tool.impl.Tool;
import tlc2.tool.liveness.*;
import tlc2.util.SetOfStates;

/**
 * What the predicates in temporal properties and in the fairness say about the states of {@link Store}: they are code on rows, like the tests that {@link Store} has. What ENABLED says depends on the first state
 * of a step alone, so it is worked out once for each state. Where the code asks, TLC evaluates the predicate itself, in its own order: for each side the steps, the state, and the nodes for each next state. If this fails, TLC
 * has to do the whole state, and it fails there in the same way.
 */
final class Tests {
  /** Up to 62 tests that follow each other, in one piece of code; its result has a bit for each of them. */
  private static final class Batch {
    final Live.Side s; final int kind, from, size; Code plain, code; long at; int bytes; boolean always;
    /** What it has said to the present state, or to each entry of the list; -1 where it asks. */
    long[] says = new long[16];
    Batch(Live.Side s, int kind, int from, int size) { this.s = s; this.kind = kind; this.from = from; this.size = size; }
  }
  private static final int ENABLED = 3;
  private final Live live; private final Engine engine; private final Tool tool; private final Batch[][][] batches; private final List<Parts> atoms = new ArrayList<>(); private Batch[] enabled;
  /** For the report: states whose tests were all decided by code, and the others. */
  long coded, asked;

  Tests(Live l, Engine e) {
    live = l; engine = e; tool = e.tool; batches = new Batch[l.sides.length][3][];
    for (Live.Side s : l.sides) { for (Parts[] x : l.tests[s.number][Live.STEP]) atoms(x[0]); for (int k = 0; k < 3; k++) batches[s.number][k] = cut(s, k, l.tests[s.number][k].length); }
    enabled = cut(null, ENABLED, atoms.size());
  }
  private void atoms(Parts x) { if (x.kind == Parts.ENABLED && atom(x) < 0) atoms.add(x); for (Parts y : x.of) atoms(y); }
  private int atom(Parts x) { for (int i = 0; i < atoms.size(); i++) if (atoms.get(i).node == x.node || atoms.get(i).node.equals(x.node)) return i; return -1; }
  private static Batch[] cut(Live.Side s, int kind, int n) { Batch[] r = new Batch[(n + 61) / 62]; for (int i = 0; i < r.length; i++) r[i] = new Batch(s, kind, i * 62, Math.min(62, n - i * 62)); return r; }
  private Parts[] parts(Batch b, int i) { return b.kind == ENABLED ? new Parts[] {atoms.get(b.from + i)} : live.tests[b.s.number][b.kind][b.from + i]; }

  // ---------------------------------------------------------------- code

  /** The code for a test, as TLC goes through it. `more`: where the results for ENABLED stand; 0 if they are a part of the code. */
  private int form(Compiler c, Parts x, V[] s0, V[] s1, int more) {
    switch (x.kind) {
      case Parts.BOOL: return c.code.constant(x.value ? 1 : 0);
      case Parts.NOT: return c.code.not(form(c, x.of[0], s0, s1, more));
      case Parts.AND: return both(c, x.of, s0, s1, more);
      case Parts.OR: { int r = c.code.constant(0); for (Parts y : x.of) r = c.lazily(c.code.not(r), () -> form(c, y, s0, s1, more), 1); return r; }
      case Parts.STATE: return c.bool(c.eval(x.body, c.scope(x.con), s0, null));
      case Parts.ENABLED: { if (x.box && x.sub != null) return c.code.constant(1); if (more == 0) return c.enabled(x.body, x.sub, c.scope(x.con), s0); int i = atom(x); return c.code.op(Code.AND, c.code.op(Code.SHR, more + i / 62, c.code.constant(i % 62)), c.code.constant(1)); }
      default: {
        Compiler.Scope k = c.scope(x.con); if (x.sub == null) return c.bool(c.eval(x.body, k, s0, s1));
        int same = c.equal(c.eval(x.sub, k, s0, null), c.eval(x.sub, k, s1, null)); return c.lazily(c.code.not(same), () -> c.bool(c.eval(x.body, k, s0, s1)), x.box ? 1 : 0);
      }
    }
  }
  private int both(Compiler c, Parts[] l, V[] s0, V[] s1, int more) { int r = c.code.constant(1); for (Parts y : l) r = c.lazily(r, () -> form(c, y, s0, s1, more), 0); return r; }
  private Code plain(Batch b) {
    int w = engine.words, in = b.kind == Live.STEP ? 2 * w + 1 + enabled.length : w + 1; int[] at = {w + 1}; V[] one = engine.old, two = b.kind == Live.STEP ? V2.renumber(one, at) : null; Compiler c = engine.comp;
    return engine.check(one, in, () -> { int r = c.code.constant(0); for (int i = 0; i < b.size; i++) { int k = both(c, parts(b, i), one, two, b.kind == Live.STEP ? 2 * w + 1 : 0); r = c.code.op(Code.OR, r, c.code.op(Code.SHL, k, c.code.constant(i))); } c.result(r); });
  }

  private Code[] codes; private long[] regs = new long[0]; private static final long[] NONE = new long[2];
  /** The layout that the code is for. While the store changes its rows, there is none for a while, and TLC evaluates everything. */
  private Pack made;
  void free() { made = null; for (Batch[][] x : batches) for (Batch[] y : x) free(y); free(enabled); }
  private static void free(Batch[] l) { for (Batch b : l) { if (b.at != 0) Machine.free(b.at, b.bytes); b.at = 0; } }
  /** Makes the code for a layout; false if that is not possible. */
  boolean make(Pack p) {
    free(); boolean again = codes != engine.codes; codes = engine.codes;
    if ((enabled = make(enabled, p, again)) == null) { enabled = new Batch[0]; return false; }
    for (Batch[][] x : batches) for (int k = 0; k < x.length; k++) { Batch[] l = make(x[k], p, again); if (l == null) return false; x[k] = l; }
    made = p; return true;
  }
  private Batch[] make(Batch[] l, Pack p, boolean again) {
    List<Batch> r = new ArrayList<>();
    for (Batch b : l) {
      if (again) { b.plain = plain(b); b.always = Code.always(b.plain.all); }
      // If one test can't be compiled, the others in the batch have code of their own. ENABLED is looked up by its number, so these stay together.
      if (b.always && b.size > 1 && b.kind != ENABLED) for (int i = 0; i < b.size; i++) { Batch x = new Batch(b.s, b.kind, b.from + i, 1); x.plain = plain(x); x.always = Code.always(x.plain.all); r.add(x); } else r.add(b);
    }
    for (Batch b : r) {
      if (b.always) continue;
      int n = b.kind == Live.STEP ? enabled.length : 0; b.code = Whole.test(b.plain, p, b.kind == Live.STEP ? 2 : 1, n); Mach m = new Mach(b.code, false); b.bytes = m.n; b.at = Machine.code(m.code()); if (b.at == 0) return null;
      if (regs.length < b.code.regs) regs = new long[b.code.regs * 2];
    }
    if (regs.length < 2 * p.width + 1 + enabled.length) regs = new long[2 * p.width + 1 + enabled.length];
    return r.toArray(new Batch[0]);
  }

  // ---------------------------------------------------------------- answers

  private boolean open, ready;
  /** Lets a batch answer for entry `i`, on the rows in `regs`. */
  private void ask(Batch b, int i) { if (i >= b.says.length) b.says = Arrays.copyOf(b.says, i * 2); long r = ready && !b.always && Machine.run(b.at, regs, NONE) == 1 ? regs[0] : -1; b.says[i] = r; if (r < 0) open = true; }

  /**
   * Says to {@link Live} what the tests say about state `me` and the next states in its list. `s` is the state as TLC's object, if there is one. False if TLC has to do it.
   */
  boolean tell(Store t, int me, TLCState s) {
    int n = live.n, w = t.width(); int[] list = live.list; open = false; ready = made == t.layout(); if (regs.length < 2 * w + 1 + enabled.length) regs = new long[2 * w + 1 + enabled.length];
    t.row(me, regs, 1); for (Batch b : enabled) ask(b, 0);
    boolean closed = open;
    for (Live.Side x : live.sides) for (Batch b : batches[x.number][Live.STATE]) ask(b, 0);
    for (int i = 0; i < n; i++) {
      boolean known = live.known(list[i]);
      if (!known) for (Live.Side x : live.sides) if (x.nodes > 0) { t.row(list[i], regs, 1); for (Batch b : batches[x.number][Live.NODE]) ask(b, i); }
      t.row(me, regs, 1); t.row(list[i], regs, w + 1); for (int j = 0; j < enabled.length; j++) regs[2 * w + 1 + j] = enabled[j].says[0];
      for (Live.Side x : live.sides) for (Batch b : batches[x.number][Live.STEP]) if (closed) { if (i >= b.says.length) b.says = Arrays.copyOf(b.says, i * 2); b.says[i] = -1; } else ask(b, i);
    }
    if (Run.MACHINE == 2) check(t, me, s);
    if (open) { asked++; if (!tlc(t, me, s)) return false; } else coded++;
    for (Live.Side x : live.sides) {
      Batch[][] l = batches[x.number]; for (Batch b : l[Live.STATE]) live.tell(x, Live.STATE, b.from, b.size, me, b.says[0]);
      for (int i = 0; i < n; i++) { if (!live.known(list[i])) for (Batch b : l[Live.NODE]) live.tell(x, Live.NODE, b.from, b.size, list[i], b.says[i]); for (Batch b : l[Live.STEP]) live.tell(x, Live.STEP, b.from, b.size, i, b.says[i]); }
    }
    for (int i = 0; i < n; i++) live.know(list[i]);
    return true;
  }
  /** Finds out how a state stands to the nodes, before it is a next state of another one. False if that fails. */
  boolean nodes(Store t, int k) {
    if (live.known(k)) return true;
    TLCState s = null; ready = made == t.layout();
    for (Live.Side x : live.sides) for (Batch b : batches[x.number][Live.NODE]) { t.row(k, regs, 1); ask(b, 0); if (b.says[0] < 0) try { if (s == null) s = t.state(k); b.says[0] = tlc(b, s, null); } catch (RuntimeException | StackOverflowError | OutOfMemoryError e) { return false; } live.tell(x, Live.NODE, b.from, b.size, k, b.says[0]); }
    live.know(k); return true;
  }

  /** What TLC says to one test. */
  private boolean tlc(Batch b, int i, TLCState s, TLCState t) {
    i += b.from;
    switch (b.kind) {
      case Live.NODE: return b.s.o.getTableau().getNode(i).isConsistent(s, tool);
      case Live.STATE: return b.s.o.getCheckState()[i].eval(tool, s, null);
      case Live.STEP: return b.s.o.getCheckAction()[i].eval(tool, s, t);
      default: return atoms.get(i).node.eval(tool, s, null);
    }
  }
  private long tlc(Batch b, TLCState s, TLCState t) { long r = 0; for (int i = 0; i < b.size; i++) if (tlc(b, i, s, t)) r |= 1L << i; return r; }
  /** All that is still open: TLC evaluates it, side by side, and the next states in the order of its set. */
  private boolean tlc(Store t, int me, TLCState s) {
    int n = live.n; int[] list = live.list; TLCState[] next = new TLCState[n]; long[] fp = new long[n];
    try {
      if (s == null) s = t.state(me);
      for (int i = 0; i < n; i++) { next[i] = list[i] == me ? s : t.next(s, list[i]); fp[i] = next[i].fingerPrint(); }
      int[] o = Live.order(fp, n, live.own(), live.places());
      for (Live.Side x : live.sides) {
        Batch[][] l = batches[x.number];
        for (int i : o) for (Batch b : l[Live.STEP]) if (b.says[i] < 0) b.says[i] = tlc(b, s, next[i]);
        for (Batch b : l[Live.STATE]) if (b.says[0] < 0) b.says[0] = tlc(b, s, null);
        for (Batch b : l[Live.NODE]) for (int j = 0; j < b.size; j++) for (int i : o) if (b.says[i] < 0 && !live.known(list[i])) { if (j == 0) b.says[i] = Long.MIN_VALUE; if (tlc(b, j, next[i], null)) b.says[i] |= 1L << j; }
        for (Batch b : l[Live.NODE]) for (int i = 0; i < n; i++) if (!live.known(list[i])) b.says[i] &= Long.MAX_VALUE;
      }
    } catch (RuntimeException | StackOverflowError | OutOfMemoryError e) { return false; }
    return true;
  }
  /** Compares the machine code with the interpreter, and both with TLC. */
  private void check(Store t, int me, TLCState s) {
    int n = live.n; int[] list = live.list; if (s == null) s = t.state(me); long[] one = t.words(me);
    for (Batch b : enabled) check(b, 0, one, null, s, null);
    for (Live.Side x : live.sides) {
      for (Batch b : batches[x.number][Live.STATE]) check(b, 0, one, null, s, null);
      for (int i = 0; i < n; i++) { TLCState y = t.next(s, list[i]); y.fingerPrint(); long[] two = t.words(list[i]); if (!live.known(list[i])) for (Batch b : batches[x.number][Live.NODE]) check(b, i, two, null, y, null); for (Batch b : batches[x.number][Live.STEP]) check(b, i, one, two, s, y); }
    }
  }
  private void check(Batch b, int i, long[] one, long[] two, TLCState s, TLCState y) {
    long r = b.says[i], q; if (b.always || !ready) return;
    long[] u = new long[b.plain.regs]; System.arraycopy(one, 1, u, 1, engine.words); boolean closed = false;
    if (two != null) { System.arraycopy(two, 1, u, engine.words + 1, engine.words); for (int j = 0; j < enabled.length; j++) { u[2 * engine.words + 1 + j] = enabled[j].says[0]; closed |= enabled[j].says[0] < 0; } }
    if (closed) return;
    q = Code.run(b.plain.all, u, null, null) ? u[0] : -1; String c = "" + r; if (r >= 0) try { c = "" + tlc(b, s, y); } catch (RuntimeException e) { c = "an error: " + e.getMessage(); }
    if (q != r || !c.equals("" + r)) throw new IllegalStateException("temporal test " + b.kind + " from " + b.from + ": machine code " + r + ", interpreter " + q + ", TLC " + c + " for\n" + s + "\n" + y);
  }
}
