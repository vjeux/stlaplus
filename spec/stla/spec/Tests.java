package stla.spec;

import java.util.*;
import tlc2.tool.*;
import tlc2.tool.impl.Tool;
import tlc2.tool.liveness.*;
import tlc2.util.SetOfStates;

/**
 * What the predicates in temporal properties and in the fairness say about the states of {@link Store}: they are code on rows, like the tests that {@link Store} has. What ENABLED says depends on the first state
 * of a step alone, so it is worked out once for each state. Where the code asks, TLC evaluates the predicate itself. If this fails, TLC has to do the whole state, and it fails there in its own way.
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
  private final Live live; private final Engine engine; private final Tool tool;
  /** The different ENABLED in tests of steps, and all batches: these, the tests of steps and of states of all sides together, and the nodes of each side. */
  private final List<Parts> atoms = new ArrayList<>(); private Batch[] enabled, steps, states; private final Batch[][] nodes;
  /** For the report: states whose tests were all decided by code, and the others. */
  long coded, asked;

  Tests(Live l, Engine e) {
    live = l; engine = e; tool = e.tool; for (Parts x : l.stepTests) atoms(x);
    enabled = cut(null, ENABLED, atoms.size()); steps = cut(null, Live.STEP, l.stepTests.size()); states = cut(null, Live.STATE, l.stateTests.size()); nodes = new Batch[l.sides.length][]; for (Live.Side s : l.sides) nodes[s.number] = cut(s, Live.NODE, s.nodes);
  }
  private void atoms(Parts x) { if (x.kind == Parts.ENABLED) Parts.find(atoms, x); for (Parts y : x.of) atoms(y); }
  private static Batch[] cut(Live.Side s, int kind, int n) { Batch[] r = new Batch[(n + 61) / 62]; for (int i = 0; i < r.length; i++) r[i] = new Batch(s, kind, i * 62, Math.min(62, n - i * 62)); return r; }
  /** What has to hold for a test of a batch, from the first part on. */
  private Parts[] parts(Batch b, int i) { i += b.from; return b.kind == Live.NODE ? b.s.nodeTests[i] : new Parts[] {(b.kind == ENABLED ? atoms : b.kind == Live.STEP ? live.stepTests : live.stateTests).get(i)}; }

  // ---------------------------------------------------------------- code

  /** The code for a test, as TLC goes through it. `more`: where the results for ENABLED stand; 0 if they are a part of the code. */
  private int form(Compiler c, Parts x, V[] s0, V[] s1, int more) {
    switch (x.kind) {
      case Parts.BOOL: return c.code.constant(x.value ? 1 : 0);
      case Parts.NOT: return c.code.not(form(c, x.of[0], s0, s1, more));
      case Parts.AND: return both(c, x.of, s0, s1, more);
      case Parts.OR: { int r = c.code.constant(0); for (Parts y : x.of) r = c.lazily(c.code.not(r), () -> form(c, y, s0, s1, more), 1); return r; }
      case Parts.STATE: return c.bool(c.eval(x.body, c.scope(x.con), s0, null));
      case Parts.ENABLED: { if (x.box && x.sub != null) return c.code.constant(1); if (more == 0) return c.enabled(x.body, x.sub, c.scope(x.con), s0); int i = Parts.find(atoms, x); return c.code.op(Code.AND, c.code.op(Code.SHR, more + i / 62, c.code.constant(i % 62)), c.code.constant(1)); }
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
  void free() { made = null; free(enabled); free(steps); free(states); for (Batch[] x : nodes) free(x); }
  private static void free(Batch[] l) { for (Batch b : l) { if (b.at != 0) Machine.free(b.at, b.bytes); b.at = 0; } }
  /** Makes the code for a layout; false if that is not possible. */
  boolean make(Pack p) {
    free(); boolean again = codes != engine.codes; codes = engine.codes;
    Batch[] l = make(enabled, p, again); if (l == null) return false; enabled = l; if ((l = make(steps, p, again)) == null) return false; steps = l; if ((l = make(states, p, again)) == null) return false; states = l;
    for (int i = 0; i < nodes.length; i++) { if ((l = make(nodes[i], p, again)) == null) return false; nodes[i] = l; }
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
      if (regs.length < b.code.slots) regs = new long[b.code.slots * 2];
    }
    if (regs.length < 2 * p.total + 1 + enabled.length) regs = new long[2 * p.total + 1 + enabled.length];
    return r.toArray(new Batch[0]);
  }

  // ---------------------------------------------------------------- answers

  private boolean open, ready;
  /** Lets a batch answer for entry `i`, on the rows in `regs`. */
  private void ask(Batch b, int i) { if (i >= b.says.length) b.says = Arrays.copyOf(b.says, i * 2); long r = -1; if (ready && !b.always) try { if (Machine.go(b.at, regs, NONE, engine.terms, b.code) == 1) r = regs[0]; } catch (Terms.Full e) { } b.says[i] = r; if (r < 0) open = true; }

  /**
   * Says to {@link Live} what the tests say about state `me` and the next states in its list. `s` is the state as TLC's object, if there is one. False if TLC has to do it.
   */
  boolean tell(Store t, int me, TLCState s) {
    int n = live.n, w = t.width(); int[] list = live.list; open = false; ready = made == t.layout(); if (regs.length < 2 * w + 1 + enabled.length) regs = new long[2 * w + 1 + enabled.length];
    t.row(me, regs, 1); for (Batch b : enabled) ask(b, 0);
    boolean closed = open;
    for (Batch b : states) ask(b, 0);
    for (int i = 0; i < n; i++) {
      if (!live.known(list[i])) for (Batch[] l : nodes) if (l.length > 0) { t.row(list[i], regs, 1); for (Batch b : l) ask(b, i); }
      if (steps.length == 0) continue;
      t.row(me, regs, 1); t.row(list[i], regs, w + 1); for (int j = 0; j < enabled.length; j++) regs[2 * w + 1 + j] = enabled[j].says[0];
      for (Batch b : steps) if (closed) { if (i >= b.says.length) b.says = Arrays.copyOf(b.says, i * 2); b.says[i] = -1; } else ask(b, i);
    }
    if (Run.MACHINE == 2) check(t, me, s);
    if (open) { asked++; if (!tlc(t, me, s)) return false; } else coded++;
    for (Batch b : states) live.tell(null, Live.STATE, b.from, b.size, me, b.says[0]);
    for (int i = 0; i < n; i++) {
      for (Batch b : steps) live.tell(null, Live.STEP, b.from, b.size, i, b.says[i]);
      if (!live.known(list[i])) { for (Batch[] l : nodes) for (Batch b : l) live.tell(b.s, Live.NODE, b.from, b.size, list[i], b.says[i]); live.know(list[i]); }
    }
    return true;
  }
  /**
   * With a view or symmetry: what the tests say about the present state `me` and about each next state in `kin`, in the order `o`. `s` is the state as an object, if there is one. Null if TLC has to do it, or if there is no memory.
   */
  Alike.Near near(Store t, int me, TLCState s, Kin kin, int[] o) {
    int n = kin.n, w = t.width(); open = false; ready = made == t.layout(); if (regs.length < 2 * w + 1 + enabled.length) regs = new long[2 * w + 1 + enabled.length];
    t.row(me, regs, 1); for (Batch b : enabled) ask(b, 0); long[] on = new long[enabled.length]; boolean closed = false; for (int j = 0; j < on.length; j++) { on[j] = enabled[j].says[0]; closed |= on[j] < 0; }
    byte[] one = new byte[live.ones.size()]; TLCState z = s;
    try {
      for (Batch b : states) ask(b, 0); for (Batch[] l : nodes) for (Batch b : l) ask(b, 0);
      if (open || Run.MACHINE == 2) z = s != null ? s : t.state(me);
      long[] st = new long[live.stateWords]; for (Batch b : states) set(st, b, open(b, 0, z, null, one, null)); long[] in = new long[nodes.length]; for (int i = 0; i < in.length; i++) in[i] = nodes(nodes[i], 0, z);
      Alike.Near r = new Alike.Near(st, in, live.tell(step(t, me, null, -1, z, on, closed, one)));
      for (int i : o) {
        TLCState y = null; boolean have = ready && kin.row(i, made, regs, 1); for (Batch[] l : nodes) for (Batch b : l) if (have) ask(b, 0); else no(b);
        long[] x = new long[nodes.length]; for (int j = 0; j < x.length; j++) { if (y == null && asks(nodes[j])) y = kin.state(i); x[j] = nodes(nodes[j], 0, y); }
        r.add(kin.number[i], i, x, live.tell(step(t, me, kin, i, z, on, closed, one)));
        if (y != null || open) { if (z == null) z = t.state(me); asked++; } else coded++;
      }
      return r;
    } catch (RuntimeException | StackOverflowError | OutOfMemoryError e) { if (Run.MACHINE == 2 && e instanceof IllegalStateException) throw e; Run.mine(e); return null; }
  }
  private static void no(Batch b) { b.says[0] = -1; }
  private static boolean asks(Batch[] l) { if (Run.MACHINE == 2) return true; for (Batch b : l) if (b.says[0] < 0) return true; return false; }
  /** The answer of a batch at entry `i`, from TLC if the code asks. */
  private long open(Batch b, int i, TLCState s, TLCState y, byte[] one, byte[] two) {
    long r = b.says[i]; if (r >= 0 && Run.MACHINE == 2) { long q = tlc(b, s, y); if (q != r) throw new IllegalStateException("temporal test " + b.kind + " from " + b.from + ": machine code " + r + ", TLC " + q + " for\n" + s + "\n" + y); }
    return r >= 0 ? r : tlc(b, s, y, one, two);
  }
  private long nodes(Batch[] l, int i, TLCState s) { long r = 0; byte[] one = null; for (Batch b : l) { if (b.says[i] < 0 && one == null) one = new byte[live.ones.size()]; r |= open(b, i, s, null, one, null) << b.from; } return r; }
  /** What is said about the step from `me` to the next state `i`, or to itself. */
  private long[] step(Store t, int me, Kin kin, int i, TLCState s, long[] on, boolean closed, byte[] one) {
    long[] r = new long[live.stepWords]; if (steps.length == 0) return r;
    int w = t.width(); boolean have = ready && !closed; if (have) { t.row(me, regs, 1); if (kin == null) t.row(me, regs, w + 1); else have = kin.row(i, made, regs, w + 1); System.arraycopy(on, 0, regs, 2 * w + 1, on.length); }
    for (Batch b : steps) if (have) ask(b, 0); else no(b);
    TLCState y = null, x = s; byte[] two = null; if (asks(steps)) { if (x == null) x = t.state(me); y = kin == null ? x : kin.state(i); two = new byte[live.twos.size()]; }
    for (Batch b : steps) set(r, b, open(b, 0, x, y, one, two)); return r;
  }
  private static void set(long[] w, Batch b, long x) { int i = b.from >> 6, j = b.from & 63; w[i] |= x << j; if (j + b.size > 64) w[i + 1] |= x >>> 64 - j; }

  /** Says with which nodes a behavior can begin in the initial states from number `from` on. False if TLC has to do that. */
  boolean first(Store t, int from, int n) {
    if (!live.room(n)) return false; ready = made == t.layout(); if (regs.length < t.width() + 1) regs = new long[t.width() + 1];
    try {
      for (int k = from; k < n; k++) {
        TLCState s = null; boolean all = true; if (nodes.length > 0) t.row(k, regs, 1);
        for (Batch[] l : nodes) {
          if (l.length == 0) continue;
          Live.Side x = l[0].s; long m = 0; boolean asks = false; for (Batch b : l) { ask(b, 0); asks |= b.says[0] < 0; m |= b.says[0] << b.from; }
          // TLC looks only at the nodes with which a behavior can begin. If one of the others fails, that comes later, when the state is a next state.
          if (asks || Run.MACHINE == 2) { if (s == null) s = t.state(k); long q = 0; for (long y = x.first; y != 0; y &= y - 1) { int i = Long.numberOfTrailingZeros(y); if (x.o.getTableau().getNode(i).isConsistent(s, tool)) q |= 1L << i; } if (!asks && (m & x.first) != q) throw new IllegalStateException("nodes " + m + " for an initial state, TLC " + q); if (asks) { m = q; all = false; } }
          live.begin(x, k, m); if (!asks) live.tell(x, Live.NODE, 0, x.nodes, k, m);
        }
        if (all) live.know(k);
      }
      return true;
    } catch (RuntimeException | StackOverflowError | OutOfMemoryError e) { if (Run.MACHINE == 2 && e instanceof IllegalStateException) throw e; Run.mine(e); return false; }
  }

  /** What TLC says to one test. */
  private boolean tlc(Batch b, int i, TLCState s, TLCState t) { for (Parts x : parts(b, i)) if (!x.node.eval(tool, s, t)) return false; return true; }
  private long tlc(Batch b, TLCState s, TLCState t) { long r = 0; for (int i = 0; i < b.size; i++) if (tlc(b, i, s, t)) r |= 1L << i; return r; }
  /** All that is still open: TLC evaluates it. Nobody notices the order, because if something fails, TLC does the state again. */
  private boolean tlc(Store t, int me, TLCState s) {
    int n = live.n; int[] list = live.list;
    try {
      if (s == null) s = t.state(me);
      byte[] one = new byte[live.ones.size()]; for (Batch b : states) if (b.says[0] < 0) b.says[0] = tlc(b, s, null, one, null);
      for (int i = 0; i < n; i++) {
        TLCState y = null; byte[] two = new byte[live.twos.size()], node = new byte[live.ones.size()];
        for (Batch b : steps) if (b.says[i] < 0) { if (y == null) y = next(t, s, me, list[i]); b.says[i] = tlc(b, s, y, one, two); }
        if (!live.known(list[i])) for (Batch[] l : nodes) for (Batch b : l) if (b.says[i] < 0) { if (y == null) y = next(t, s, me, list[i]); b.says[i] = tlc(b, y, null, node, null); }
      }
    } catch (RuntimeException | StackOverflowError | OutOfMemoryError e) { return false; }
    return true;
  }
  /** The next state as TLC's object. TLC has made its fingerprint before, which sorts its values. */
  private static TLCState next(Store t, TLCState s, int me, int k) { if (k == me) return s; TLCState y = t.next(s, k); y.fingerPrint(); return y; }
  private long tlc(Batch b, TLCState s, TLCState t, byte[] one, byte[] two) { long r = 0; for (int i = 0; i < b.size; i++) { boolean k = true; for (Parts x : parts(b, i)) if (!(k = Live.say(x, tool, s, t, one, two))) break; if (k) r |= 1L << i; } return r; }
  /** Compares the machine code with the interpreter, and both with TLC. */
  private void check(Store t, int me, TLCState s) {
    int n = live.n; int[] list = live.list; if (s == null) s = t.state(me); long[] one = t.words(me);
    for (Batch b : enabled) check(b, 0, one, null, s, null);
    for (Batch b : states) check(b, 0, one, null, s, null);
    for (int i = 0; i < n; i++) { TLCState y = t.next(s, list[i]); y.fingerPrint(); long[] two = t.words(list[i]); if (!live.known(list[i])) for (Batch[] l : nodes) for (Batch b : l) check(b, i, two, null, y, null); for (Batch b : steps) check(b, i, one, two, s, y); }
  }
  private void check(Batch b, int i, long[] one, long[] two, TLCState s, TLCState y) {
    long r = b.says[i], q; if (b.always || !ready) return;
    long[] u = new long[b.plain.regs]; System.arraycopy(one, 1, u, 1, engine.words); boolean closed = false;
    if (two != null) { System.arraycopy(two, 1, u, engine.words + 1, engine.words); for (int j = 0; j < enabled.length; j++) { u[2 * engine.words + 1 + j] = enabled[j].says[0]; closed |= enabled[j].says[0] < 0; } }
    if (closed) return;
    q = Code.run(b.plain.all, u, null, null, engine.terms) ? u[0] : -1; String c = "" + r; if (r >= 0) try { c = "" + tlc(b, s, y); } catch (RuntimeException e) { c = "an error: " + e.getMessage(); }
    if (q != r || !c.equals("" + r)) throw new IllegalStateException("temporal test " + b.kind + " from " + b.from + ": machine code " + r + ", interpreter " + q + ", TLC " + c + " for\n" + s + "\n" + y);
  }
}
