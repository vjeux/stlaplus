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
  /** Tests that follow each other, at most `Records.WORD`, in one piece of code; its result has a bit for each of them. */
  private static final class Batch {
    final int kind, from, size; Code plain, code; long at; int bytes; boolean always;
    /** What it has said to the present state, or to each entry of the list; -1 where it asks. */
    long[] says = new long[16];
    Batch(int kind, int from, int size) { this.kind = kind; this.from = from; this.size = size; }
  }
  private static final int ENABLED = 3, ASKS = 4;
  /** What a batch is about, for reports. */ private static final String[] KINDS = {"node", "state", "step", "enabled", "asks"};
  private final Live live; private final Engine engine; private final Tool tool;
  /** The different ENABLED in tests of steps, and all batches: these, the tests of steps, of states, and of nodes. A batch for nodes is about one word of what is said about them, see {@link Live#nodeTests}. */
  private final List<Parts> atoms = new ArrayList<>(); private Batch[] enabled, steps, states, nodes;
  /** Pieces of code that only ask. If none of them does, and code alone has made the next states of a state, then nothing asks that these tests leave out: see {@link Sure} and `certain`. They must not run for any other state: they read answers without looking whether there is one. */ private Batch[] ones = {};
  /** Whether what a step says is worked out when somebody needs it: only if no test of a step can ask. `lazy`: whether that is possible at all. */ private boolean late; private final boolean lazy;
  /** `-Dstla.compile.late=false`, for tests: what each step says is worked out while the search runs. */ private static final boolean LATE = !"false".equals(System.getProperty("stla.compile.late"));
  /** For the report: states whose tests were all decided by code, and the others. */
  long coded, asked;

  Tests(Live l, Engine e) {
    fair(l, e); live = l; engine = e; tool = e.tool; for (Parts x : l.stepTests) atoms(x);
    enabled = cut(ENABLED, atoms.size(), Records.WORD); steps = cut(Live.STEP, l.stepTests.size(), Records.WORD); states = cut(Live.STATE, l.stateTests.size(), Records.WORD); nodes = cut(Live.NODE, l.nodeTests.size(), 64); lazy = lazy(l) && steps.length > 0;
    if (lazy) { for (int i = 0; i < atoms.size(); i++) if (whole(atoms.get(i))) { all = atoms.size() - 1; Collections.swap(atoms, i, all); break; } if (all >= 0) { List<Batch> r = new ArrayList<>(Arrays.asList(cut(ENABLED, all, Records.WORD))); while (r.size() * Records.WORD < all) r.add(null); r.add(new Batch(ENABLED, all, 1)); enabled = r.toArray(new Batch[0]); } }
  }
  private static boolean lazy(Live l) { return LATE && !l.keyed && !l.loud; }
  /** Before the first code is made: whether it has to say if TLC can compare all values that Next gives the variables, see `certain`. */
  static void fair(Live l, Engine e) { if (e.comp.fair || e.comp.alien || !lazy(l)) return; for (Parts x : l.stepTests) if (fair(x, e)) { e.comp.fair = true; if (e.codes != null) e.anew(); return; } }
  private static boolean fair(Parts x, Engine e) { if (whole(x, e)) return true; for (Parts y : x.of) if (fair(y, e)) return true; return false; }
  /** Whether a part is about the whole next-state relation, and v' = v only if all of the state stays. */
  private boolean whole(Parts x) { return whole(x, engine); }
  private static boolean whole(Parts x, Engine engine) {
    if (x.kind != Parts.STEP && x.kind != Parts.ENABLED || x.sub == null || x.box || x.con == null || !x.con.isEmpty()) return false; Action next = engine.tool.getNextStateSpec(); if (next == null || !next.con.isEmpty()) return false;
    if (written(x.body, engine) != written(next.pred, engine)) return false;
    BitSet v = new BitSet(); return variables(x.sub, v, 0, engine) && v.cardinality() == TLCState.Empty.getVars().length;
  }
  /** What a name without arguments stands for, through all names in between; anything else is itself. */
  private static tla2sany.semantic.SemanticNode written(tla2sany.semantic.SemanticNode e, Engine engine) {
    for (int d = 0; d < 100 && e instanceof tla2sany.semantic.OpApplNode && ((tla2sany.semantic.OpApplNode) e).getArgs().length == 0; d++) { Object o = engine.comp.lookup(((tla2sany.semantic.OpApplNode) e).getOperator(), Compiler.Scope.Empty); if (!(o instanceof tla2sany.semantic.OpDefNode) || BuiltInOPs.getOpCode(((tla2sany.semantic.OpDefNode) o).getName()) != 0) break; e = ((tla2sany.semantic.OpDefNode) o).getBody(); } return e;
  }
  /** Whether an expression is nothing but variables, by themselves or in tuples; and which ones. */
  private static boolean variables(tla2sany.semantic.SemanticNode e, BitSet v, int d, Engine engine) {
    if (d > 20 || !(e instanceof tla2sany.semantic.OpApplNode)) return false; tla2sany.semantic.OpApplNode a = (tla2sany.semantic.OpApplNode) e; int k = engine.comp.variable(e, Compiler.Scope.Empty); if (k >= 0) { v.set(k); return true; }
    if (BuiltInOPs.getOpCode(a.getOperator().getName()) == ToolGlobals.OPCODE_tup) { for (tla2sany.semantic.ExprOrOpArgNode y : a.getArgs()) if (!variables(y, v, d + 1, engine)) return false; return true; }
    Object o = engine.comp.lookup(a.getOperator(), Compiler.Scope.Empty); return a.getArgs().length == 0 && o instanceof tla2sany.semantic.OpDefNode && BuiltInOPs.getOpCode(((tla2sany.semantic.OpDefNode) o).getName()) == 0 && variables(((tla2sany.semantic.OpDefNode) o).getBody(), v, d + 1, engine);
  }
  /** The atom with ENABLED <<Next>>_v, or -1: a step to another state shows it, so only a state without one is asked. */ private int all = -1;
  /**
   * Whether nobody has to look at <<Next>>_v, as a formula about a step, after a state whose next states the code has made alone. All conditions in it were worked out there. But it also compares the values that Next gives the variables with those of the next state, and that can fail: see `Compiler.near`.
   */
  private boolean certain() { return all >= 0 && engine.comp.fair && engine.comp.unsure == null; }
  /** The tests of steps for the other states, with all of <<Next>>_v. Made when one of these comes. */ private Batch[] exact; private boolean exactly;
  private Batch[] exact(Pack p) { if (exact == null) { exactly = true; try { exact = make(cut(Live.STEP, live.stepTests.size(), Records.WORD), p, true); } finally { exactly = false; } if (exact == null) { exact = cut(Live.STEP, live.stepTests.size(), Records.WORD); for (Batch b : exact) b.always = true; } } return exact; }
  private void atoms(Parts x) { if (x.kind == Parts.ENABLED) Parts.find(atoms, x); for (Parts y : x.of) atoms(y); }
  /** Batches for `n` tests, so that each of them is about one word with `word` bits. */
  private static Batch[] cut(int kind, int n, int word) { List<Batch> r = new ArrayList<>(); for (int w = 0; w < n; w += word) for (int i = w, z = Math.min(n, w + word); i < z; i += Records.WORD) r.add(new Batch(kind, i, Math.min(Records.WORD, z - i))); return r.toArray(new Batch[0]); }
  /** What has to hold for a test of a batch, from the first part on. Null for a node that does not exist. */
  private Parts[] parts(Batch b, int i) { i += b.from; return b.kind == Live.NODE ? live.nodeTests.get(i) : new Parts[] {(b.kind == ENABLED ? atoms : b.kind == Live.STEP ? live.stepTests : live.stateTests).get(i)}; }

  // ---------------------------------------------------------------- code

  /** The code for a test, as TLC goes through it. `more`: where the results for ENABLED stand; 0 if they are a part of the code. */
  private int form(Compiler c, Parts x, V[] s0, V[] s1, int more) {
    switch (x.kind) {
      case Parts.BOOL: return c.code.constant(x.value ? 1 : 0);
      case Parts.NOT: return c.code.not(form(c, x.of[0], s0, s1, more));
      case Parts.AND: return both(c, x.of, s0, s1, more);
      case Parts.OR: { int r = c.code.constant(0); for (Parts y : x.of) r = c.lazily(c.code.not(r), () -> form(c, y, s0, s1, more), 1); return r; }
      case Parts.STATE: return c.bool(c.eval(x.body, c.scope(x.con), s0, null));
      case Parts.ENABLED: { if (x.box && x.sub != null) return c.code.constant(1); if (more == 0) return c.enabled(x.body, x.sub, c.scope(x.con), s0); int i = Parts.find(atoms, x), w = 0; while (i >= enabled[w].from + enabled[w].size) w++; return c.code.op(Code.AND, c.code.op(Code.SHR, more + w, c.code.constant(i - enabled[w].from)), c.code.constant(1)); }
      default: {
        Compiler.Scope k = c.scope(x.con); if (x.sub == null) return c.bool(c.eval(x.body, k, s0, s1));
        int same = c.equal(c.eval(x.sub, k, s0, null), c.eval(x.sub, k, s1, null)); if (!exactly && certain() && whole(x)) return c.code.not(same); return c.lazily(c.code.not(same), () -> c.bool(c.eval(x.body, k, s0, s1)), x.box ? 1 : 0);
      }
    }
  }
  private int both(Compiler c, Parts[] l, V[] s0, V[] s1, int more) { int r = c.code.constant(1); for (Parts y : l) r = c.lazily(r, () -> form(c, y, s0, s1, more), 0); return r; }
  /** Finds out what can still ask once code has made all next states of a state. */
  private boolean asks(Pack p, boolean again) {
    if (again) {
      sure = null; looks = null; List<Batch> l = new ArrayList<>(); late = true; for (Batch b : steps) late = late && left(b.plain, true) == null;
      if (near != null) add(l, left(near, false));
      // All of ENABLED has to ask where TLC would, also ENABLED <<Next>>_v for a state with a step to another one, although its answer is known there: behind the last variable that gets a value, TLC evaluates a condition of an action as a formula when it makes the next states, but takes it as an action in ENABLED. So
      // it goes back to the other parts of a disjunction there, takes the members of \A in another order, and warns at UNCHANGED.
      if (late) for (Batch b : enabled) add(l, left(b.plain, false));
      sure = null; looks = null; ones = l.toArray(new Batch[0]); if (Run.COUNTS) Run.count("tests of steps: " + (late ? "late" : "at once") + ", " + ones.length + " pieces can ask" + (all < 0 ? "" : certain() ? ", Next is certain" : ", Next is not certain: " + engine.comp.unsure));
    }
    for (Batch b : ones) { if (b.always) continue; b.code = Whole.test(b.plain, p, 1, 0); Mach m = new Mach(b.code, false); b.bytes = m.n; b.at = Machine.code(m.code()); if (b.at == 0) return false; if (regs.length < b.code.slots) regs = new long[b.code.slots * 2]; } return true;
  }
  /**
   * What is left of a predicate, see `Sure.asks`. Often it alone says that nothing is left. What the actions say takes much longer to find: they can have more than a hundred thousand instructions. So with large actions it is not looked for if the predicate asks something that no action asks, and only nothing would help (`none`).
   * A condition in front of that could still say that nobody comes there, but that is rare, and then all is as if this was not there.
   */
  private Code left(Code c, boolean none) {
    if (!Code.asks(c.all)) return null; Sure own = new Sure(); Code r = own.asks(c); if (r == null) return null;
    if (none && !own.open.isEmpty() && large()) { if (looks == null) { looks = new HashSet<>(); for (Code a : engine.codes) looks(a.all); } if (!looks.containsAll(own.open)) return r; }
    if (sure == null) { sure = new Sure(); for (Code a : engine.codes) sure.made(a, engine.words); } return sure.asks(c);
  }
  /** `-Dstla.compile.large=N`, for tests: actions with more instructions than this together are large. */ private static final int LARGE = Integer.getInteger("stla.compile.large", 20000);
  private boolean large() { long n = 0; for (Code a : engine.codes) n += a.size; return n > LARGE; }
  /** What the actions say, and the numbers of all questions that are looked up in them; only there while somebody needs them. */ private Sure sure; private Set<Long> looks;
  private void looks(Code.Text l) { if (l != null) for (Code.Ins i = l.first; i != null; i = i.next) { if (i.op == Code.LOOK) looks.add(i.k); looks(i.yes); looks(i.no); } }
  private static void add(List<Batch> l, Code c) { if (c == null) return; Batch b = new Batch(ASKS, 0, 1); b.plain = c; b.always = Code.always(c.all); l.add(b); }
  /** The code that asks if a value of the present state can't be compared with all that Next gives the variables; null if nobody needs it. */ private Code near;
  private Code plain(Batch b) {
    int w = engine.words, in = b.kind == Live.STEP ? 2 * w + 1 + enabled.length : w + 1; int[] at = {w + 1}; V[] one = engine.old, two = b.kind == Live.STEP ? V2.renumber(one, at) : null; Compiler c = engine.comp;
    return engine.check(one, in, () -> { int r = c.code.constant(0); if (DOUBT > 0) { int s = r; for (int i = 1; i <= w; i++) s = c.code.op(Code.ADD, s, c.code.op(Code.AND, i, c.code.constant(0xffff))); c.code.need(c.code.op(Code.REM, s, c.code.constant(DOUBT)), "a state that a test asks for"); } for (int i = 0; i < b.size; i++) { Parts[] l = parts(b, i); if (l == null) continue; int k = both(c, l, one, two, b.kind == Live.STEP ? 2 * w + 1 : 0); r = c.code.op(Code.OR, r, c.code.op(Code.SHL, k, c.code.constant(i))); } c.result(r); });
  }

  /** `-Dstla.compile.doubt=N`, for tests: all predicates ask where the words of the state have a sum that can be divided by N. */
  private static final int DOUBT = Integer.getInteger("stla.compile.doubt", 0);
  private Code[] codes; private long[] regs = new long[0]; private static final long[] NONE = new long[2];
  /** The layout that the code is for. While the store changes its rows, there is none for a while, and TLC evaluates everything. */
  private Pack made;
  void free() { made = null; if (stepsAt != 0) Machine.free(stepsAt, stepsSize); stepsAt = 0; for (Batch[] x : List.of(enabled, steps, states, nodes, ones)) free(x); if (exact != null) free(exact); exact = null; }
  private static void free(Batch[] l) { for (Batch b : l) { if (b.at != 0) Machine.free(b.at, b.bytes); b.at = 0; } }
  /** Makes the code for a layout; false if that is not possible. If the memory ends in the middle, some tests still have what belongs to the code that was there before. */
  boolean make(Pack p) { try { return make1(p); } catch (OutOfMemoryError e) { codes = null; throw e; } }
  private boolean make1(Pack p) {
    free(); boolean again = codes != engine.codes; codes = engine.codes; if (again) { near = null; if (certain()) { Code c = engine.check(engine.old, engine.words + 1, () -> { engine.comp.near(engine.old); engine.comp.result(engine.comp.code.constant(1)); }); if (certain()) near = c; } }
    Batch[] l = make(enabled, p, again); if (l == null) return false; enabled = l; if ((l = make(steps, p, again)) == null) return false; steps = l; if ((l = make(states, p, again)) == null) return false; states = l; if ((l = make(nodes, p, again)) == null) return false; nodes = l;
    if (lazy && !asks(p, again)) return false;
    made = p; return true;
  }
  /** `-Dstla.compile.single=true`, for tests: each test has code of its own, as if they were too long together. */
  private static final boolean SINGLE = Boolean.getBoolean("stla.compile.single");
  private Batch[] make(Batch[] l, Pack p, boolean again) {
    List<Batch> r = new ArrayList<>();
    for (Batch b : l) {
      if (again) { b.plain = plain(b); b.always = Code.always(b.plain.all); }
      // If one test can't be compiled, or if they are too long together, each in the batch has code of its own.
      if ((b.always || SINGLE) && b.size > 1) for (int i = 0; i < b.size; i++) { Batch x = new Batch(b.kind, b.from + i, 1); x.plain = plain(x); x.always = Code.always(x.plain.all); r.add(x); } else r.add(b);
    }
    for (Batch b : r) {
      if (b.always) continue;
      int n = b.kind == Live.STEP ? enabled.length : 0; b.code = Whole.test(b.plain, p, b.kind == Live.STEP ? 2 : 1, n); Mach m = new Mach(b.code, false); b.bytes = m.n; b.at = Machine.code(m.code()); if (b.at == 0) return null; if (Run.COUNTS) Run.count("piece " + KINDS[b.kind] + " " + Long.toHexString(b.at) + " " + b.bytes);
      if (regs.length < b.code.slots) regs = new long[b.code.slots * 2];
    }
    if (regs.length < 2 * p.total + 1 + enabled.length) regs = new long[2 * p.total + 1 + enabled.length];
    return r.toArray(new Batch[0]);
  }

  // ---------------------------------------------------------------- in the machine code of the search

  private List<Batch> all() { List<Batch> r = new ArrayList<>(); for (Batch[] l : late ? List.of(ones, states, nodes) : List.of(ones, enabled, steps, states, nodes)) r.addAll(Arrays.asList(l)); return r; }
  /** Where everything stands if the search does this for rows with `w` words, from the word `at` on. Null if a predicate has no code: then TLC has to look each time. */
  Graph graph(int at, int w) {
    if (!late && steps.length != live.stepWords || states.length != live.stateWords) return null; // a record has one word for each piece
    List<Batch> l = all(); int[] holds = new int[l.size()], bit = new int[nodes.length]; int two = 2 * w + 1 + enabled.length, one = w + 1; for (int i = 0; i < holds.length; i++) { Batch b = l.get(i); if (b.always) return null; holds[i] = b.code.hold; if (b.kind == Live.STEP) two = Math.max(two, b.code.slots); else one = Math.max(one, b.code.slots); }
    for (int i = 0; i < bit.length; i++) bit[i] = nodes[i].from; return new Graph(w, at, ones.length, late ? 0 : enabled.length, late ? 0 : steps.length, states.length, bit, live.graph, holds, two, one, late, l.stream().map(b -> b.code).toArray(Code[]::new));
  }
  /**
   * Whether it is known for all initial states with which nodes they go. TLC has only looked at the first nodes, and looks at the others when a state is a next state, at the latest of itself. The records only have what is said about new states.
   * So this comes before. Nobody notices that, but if a predicate asks, it has to stay as it is.
   */
  boolean known(Store t) {
    if (nodes.length == 0) return true; ready = made == t.layout();
    for (int k = 0; k < live.inits; k++) { if (live.known(k)) continue; t.row(k, regs, 1); for (Batch b : nodes) { ask(b, 0); if (b.says[0] < 0) return false; } for (Batch b : nodes) live.node(k, b.from, b.says[0]); live.know(k); }
    return true;
  }
  void addresses(long[] w, Graph g) { int i = g.code; for (Batch b : all()) w[i++] = b.at; }

  // ---------------------------------------------------------------- answers

  private boolean open, ready;
  /** Lets a batch answer for entry `i`, on the rows in `regs`. */
  private void ask(Batch b, int i) { if (i >= b.says.length) b.says = Arrays.copyOf(b.says, i * 2); long r = -1; if (ready && !b.always) try { if (Machine.go(b.at, regs, NONE, engine.terms, b.code) == 1) r = regs[0]; } catch (Terms.Full e) { } b.says[i] = r; if (r < 0) open = true; }

  /**
   * Says to {@link Live} what the tests say about state `me` and the next states in its list. `s` is the state as TLC's object, if there is one. False if TLC has to do it.
   */
  boolean tell(Store t, int me, TLCState s) {
    int n = live.n, w = t.width(); int[] list = live.list; open = false; ready = made == t.layout(); if (regs.length < 2 * w + 1 + enabled.length) regs = new long[2 * w + 1 + enabled.length];
    // `made`: code has made all next states, and nothing asks that depends on that.
    boolean made = s == null && ready && (late || certain()) && quiet(t, me), later = late && made; if (later && Run.MACHINE != 2) { open = false; return rest(t, me); }
    Batch[] steps = made || !certain() || !ready ? this.steps : exact(t.layout()); // this can make another array of registers
    open = false; t.row(me, regs, 1); for (Batch b : enabled) ask(b, 0); boolean closed = open;
    for (Batch b : states) ask(b, 0);
    for (int i = 0; i < n; i++) {
      if (nodes.length > 0 && (live.loudNodes || !live.known(list[i]))) { t.row(list[i], regs, 1); for (Batch b : nodes) ask(b, i); }
      if (steps.length == 0) continue;
      t.row(me, regs, 1); t.row(list[i], regs, w + 1); for (int j = 0; j < enabled.length; j++) regs[2 * w + 1 + j] = enabled[j].says[0];
      for (Batch b : steps) if (closed) { if (i >= b.says.length) b.says = Arrays.copyOf(b.says, i * 2); b.says[i] = -1; } else ask(b, i);
    }
    if (Run.MACHINE == 2) check(t, me, s, steps);
    if (later && !engine.terms.full) { for (Batch b : enabled) sure(b, 0); for (int i = 0; i < n; i++) for (Batch b : steps) sure(b, i); }
    if (open) { asked++; if (!(live.loud || live.ordered ? inOrder(t, me, s, steps) : tlc(t, me, s, steps))) return false; } else coded++;
    for (Batch b : states) live.state(b.from, b.says[0]);
    for (int i = 0; i < n; i++) {
      if (!later) for (Batch b : steps) live.step(i, b.from, b.says[i]);
      if (!live.known(list[i])) { for (Batch b : nodes) live.node(list[i], b.from, b.says[i]); live.know(list[i]); }
    }
    if (!later) live.said(); return true;
  }
  private void sure(Batch b, int i) { if (!b.always && b.says[i] < 0) throw new IllegalStateException("a temporal test asks that nobody has expected to ask: " + b.kind + " from " + b.from); }
  /** Whether nothing asks for a state whose next states were made by code alone. */
  private boolean quiet(Store t, int me) { open = false; t.row(me, regs, 1); for (Batch b : ones) { ask(b, 0); if (open) return false; } return true; }
  /** What the tests of the state say, and those about the nodes of its next states; nothing about its steps. */
  private boolean rest(Store t, int me) {
    int n = live.n; int[] list = live.list; t.row(me, regs, 1); for (Batch b : states) ask(b, 0); if (nodes.length > 0) for (int i = 0; i < n; i++) if (!live.known(list[i])) { t.row(list[i], regs, 1); for (Batch b : nodes) ask(b, i); }
    if (open) { asked++; if (!(live.ordered ? inOrder(t, me, null, new Batch[0]) : tlc(t, me, null, new Batch[0]))) return false; } else coded++;
    for (Batch b : states) live.state(b.from, b.says[0]); if (nodes.length > 0) for (int i = 0; i < n; i++) if (!live.known(list[i])) { for (Batch b : nodes) live.node(list[i], b.from, b.says[i]); live.know(list[i]); } return true;
  }
  /**
   * What the tests say about `n` steps between states that are done, see `Steps.step`: for each of them as many words as there are for what is said about a step.
   */
  long[] late(Store t, long[] l, int n) {
    if (made != t.layout()) try { if (engine.codes == null) { engine.compile(); if (Run.MACHINE == 2) engine.machine(); } if (!make(t.layout())) free(); } catch (Terms.Full | Code.TooLong | StackOverflowError e) { free(); }
    int w = t.width(), each = live.stepWords, one = 2 * w + 1 + enabled.length; long[] r = new long[n * each]; ready = made == t.layout(); int k = 0; boolean code = ready && Run.MACHINE == 1 && steps.length == each; for (Batch b : steps) { code &= !b.always; if (!b.always) one = Math.max(one, b.code.slots); } for (Batch b : enabled) code &= !b.always;
    if (code) {
      int[] e = new int[enabled.length], s = new int[each]; int slots = one + w + 1; for (int i = 0; i < e.length; i++) { e[i] = enabled[i].code.hold; slots = Math.max(slots, one + enabled[i].code.slots); } for (int i = 0; i < each; i++) s[i] = steps[i].code.hold; if (regs.length < slots) regs = new long[slots];
      if (stepsAt == 0) { Steps m = new Steps(w, t.compared(), e, s, one, certain()); byte[] c = m.code(); stepsSize = m.n; stepsAt = Machine.code(c); }
      if (stepsAt != 0) { long[] words = new long[Loop.LENGTH + e.length + each + 1]; int p = Loop.LENGTH; for (Batch b : enabled) words[p++] = b.at; for (Batch b : steps) words[p++] = b.at; for (int i = 0; i < n; i++) r[i * each] = l[i]; words[Loop.LIMIT] = n; while (k < n) { words[Loop.HEAD] = k; t.sweep(stepsAt, words, r, regs); k = (int) words[Loop.HEAD]; if (k < n) { late(t, l[k], r, k * each); k++; } } return r; }
    }
    for (; k < n; k++) late(t, l[k], r, k * each); return r;
  }
  /** The code for that, with the layout and the pieces that there are now. */ private long stepsAt; private int stepsSize;
  /** The same for one of them. Where the code asks, TLC evaluates the tests. */
  private void late(Store t, long step, long[] r, int at) {
    int me = Steps.from(step), to = Steps.to(step), w = t.width(); if (regs.length < 2 * w + 1 + enabled.length) regs = new long[2 * w + 1 + enabled.length]; open = false; Arrays.fill(r, at, at + live.stepWords, 0);
    t.row(me, regs, 1); long[] on = new long[enabled.length]; boolean closed = false; for (int j = 0; j < on.length; j++) { if (Steps.more(step) && certain() && j == on.length - 1) { on[j] = 1; continue; } ask(enabled[j], 0); on[j] = enabled[j].says[0]; closed |= on[j] < 0; }
    TLCState s = null, y = null; byte[] one = null, two = null;
    for (Batch b : steps) {
      if (closed) no(b); else { t.row(me, regs, 1); t.row(to, regs, w + 1); System.arraycopy(on, 0, regs, 2 * w + 1, on.length); ask(b, 0); }
      if (b.says[0] < 0 || Run.MACHINE == 2) { if (s == null) { s = t.state(me); s.fingerPrint(); y = next(t, s, me, to); one = new byte[live.ones.size()]; two = new byte[live.twos.size()]; } int o = Hush.mute(); try { b.says[0] = open(b, 0, s, y, one, two); } finally { Hush.back(o); } }
      r[at + b.from / Records.WORD] |= b.says[0] << b.from % Records.WORD;
    }
  }
  /**
   * With a view or symmetry: what the tests say about the present state `me` and about each next state in `kin`, in the order `o`. `s` is the state as an object, if there is one. Null if TLC has to do it, or if there is no memory.
   */
  Alike.Near near(Store t, int me, TLCState s, Kin kin, int[] o) {
    int n = kin.n, w = t.width(); open = false; ready = made == t.layout(); if (regs.length < 2 * w + 1 + enabled.length) regs = new long[2 * w + 1 + enabled.length];
    t.row(me, regs, 1); for (Batch b : enabled) ask(b, 0); long[] on = new long[enabled.length]; boolean closed = false; for (int j = 0; j < on.length; j++) { on[j] = enabled[j].says[0]; closed |= on[j] < 0; }
    byte[] one = new byte[live.ones.size()]; TLCState z = s;
    try {
      for (Batch b : states) ask(b, 0); for (Batch b : nodes) ask(b, 0);
      if (open || Run.MACHINE == 2) z = s != null ? s : t.state(me);
      long[] st = new long[live.stateWords]; for (Batch b : states) set(st, b, open(b, 0, z, null, one, null));
      Alike.Near r = new Alike.Near(st, nodes(z), live.tell(step(t, me, null, -1, z, on, closed, one)));
      for (int i : o) {
        TLCState y = null; boolean have = ready && kin.row(i, made, regs, 1); for (Batch b : nodes) if (have) ask(b, 0); else no(b);
        if (asks(nodes)) y = kin.state(i); r.add(kin.number[i], i, nodes(y), live.tell(step(t, me, kin, i, z, on, closed, one)));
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
  /** The nodes that a state goes with, for each side: what the batches have said, or TLC says it. */
  private long[] nodes(TLCState s) {
    // Only with a view or symmetry, and then there is no large tableau.
    long[] w = new long[live.graph.nodes], r = new long[live.sides.length]; byte[] one = null; for (Batch b : nodes) { if (b.says[0] < 0 && one == null) one = new byte[live.ones.size()]; w[b.from >> 6] |= open(b, 0, s, null, one, null) << b.from; }
    for (Live.Side x : live.sides) if (x.nodes > 0) r[x.number] = w[x.word] >>> x.shift & x.all; return r;
  }
  /** What is said about the step from `me` to the next state `i`, or to itself. */
  private long[] step(Store t, int me, Kin kin, int i, TLCState s, long[] on, boolean closed, byte[] one) {
    long[] r = new long[live.stepWords]; if (steps.length == 0) return r;
    int w = t.width(); boolean have = ready && !closed; if (have) { t.row(me, regs, 1); if (kin == null) t.row(me, regs, w + 1); else have = kin.row(i, made, regs, w + 1); System.arraycopy(on, 0, regs, 2 * w + 1, on.length); }
    for (Batch b : steps) if (have) ask(b, 0); else no(b);
    TLCState y = null, x = s; byte[] two = null; if (asks(steps)) { if (x == null) x = t.state(me); y = kin == null ? x : kin.state(i); two = new byte[live.twos.size()]; }
    for (Batch b : steps) set(r, b, open(b, 0, x, y, one, two)); return r;
  }
  private static void set(long[] w, Batch b, long x) { w[b.from / Records.WORD] |= x << b.from % Records.WORD; }

  /** Says with which nodes a behavior can begin in the initial states from number `from` on. False if TLC has to do that. */
  boolean first(Store t, int from, int n) {
    if (!live.room(n)) return false; ready = made == t.layout(); if (regs.length < t.width() + 1) regs = new long[t.width() + 1]; if (nodes.length == 0) return true;
    long at = 0; int bytes = 0, each = nodes.length; int[] bit = new int[each]; long[] words = new long[Loop.LENGTH + each], said = new long[MANY * each];
    try {
      boolean code = ready && Run.MACHINE == 1; int[] holds = new int[each]; for (int i = 0; i < each; i++) { Batch b = nodes[i]; bit[i] = b.from; code &= !b.always; if (code) { holds[i] = b.code.hold; words[Loop.LENGTH + i] = b.at; } }
      if (code) { Sweep s = new Sweep(t.width(), t.compared(), holds); byte[] c = s.code(); bytes = s.n; at = Machine.code(c); }
      for (int k = from; k < n; k++) {
        // As many as possible at once; where a predicate asks, this one is done alone.
        if (at != 0) { int z = Math.min(n, k + MANY); words[Loop.HEAD] = k; words[Loop.LIMIT] = z; t.sweep(at, words, said, regs); int stop = (int) words[Loop.HEAD]; live.begin(k, stop, bit, said); if (stop == z) { k = z - 1; continue; } k = stop; }
        TLCState s = null; boolean all = true; long[] w = new long[live.graph.nodes], open = new long[w.length]; t.row(k, regs, 1);
        for (Batch b : nodes) { ask(b, 0); if (b.says[0] < 0) open[b.from >> 6] |= (1L << b.size) - 1 << b.from; else w[b.from >> 6] |= b.says[0] << b.from; }
        for (Live.Side x : live.sides) {
          if (x.nodes == 0) continue;
          if (x.wide != null) { all &= first(x, x.wide, t, k, w, open); continue; }
          long m = w[x.word] >>> x.shift & x.all; boolean asks = (open[x.word] >>> x.shift & x.all) != 0;
          // TLC looks only at the nodes with which a behavior can begin. If one of the others fails, that comes later, when the state is a next state.
          if (asks || Run.MACHINE == 2) { if (s == null) s = t.state(k); long q = 0; for (long y = x.first; y != 0; y &= y - 1) { int i = Long.numberOfTrailingZeros(y); if (x.o.getTableau().getNode(i).isConsistent(s, tool)) q |= 1L << i; } if (!asks && (m & x.first) != q) throw new IllegalStateException("nodes " + m + " for an initial state, TLC " + q); if (asks) { m = q; all = false; } }
          live.begin(x, k, m);
        }
        if (all) { for (Batch b : nodes) live.node(k, b.from, b.says[0]); live.know(k); }
      }
      return true;
    } catch (RuntimeException | StackOverflowError | OutOfMemoryError e) { if (Run.MACHINE == 2 && e instanceof IllegalStateException) throw e; Run.mine(e); return false; } finally { if (at != 0) Machine.free(at, bytes); }
  }
  /** The same for one state and a large tableau. `w`: what the predicates say, `open`: where they ask. Answers whether none of them does. */
  private boolean first(Live.Side x, Wide v, Store t, int k, long[] w, long[] open) {
    boolean asks = false; for (int i = 0; i < v.words; i++) asks |= open[v.word + i] != 0; TLCState s = asks || Run.MACHINE == 2 ? t.state(k) : null;
    for (int i = 0; i < v.first; i++) { boolean b = !asks && v.goes(w, v.word, i); if (s != null) { boolean q = x.o.getTableau().getNode(i).isConsistent(s, tool); if (!asks && b != q) throw new IllegalStateException("node " + i + " for an initial state, TLC " + q); b = q; } if (b) live.begin(x, k, i); }
    return !asks;
  }
  /** So many initial states at once. */
  private static final int MANY = 1024;

  /** What TLC says to one test. */
  private boolean tlc(Batch b, int i, TLCState s, TLCState t) { Parts[] l = parts(b, i); if (l == null) return false; for (Parts x : l) if (!x.node.eval(tool, s, t)) return false; return true; }
  private long tlc(Batch b, TLCState s, TLCState t) { long r = 0; for (int i = 0; i < b.size; i++) if (tlc(b, i, s, t)) r |= 1L << i; return r; }
  /** All that is still open: TLC evaluates it. Nobody notices the order, because if something fails, TLC does the state again. */
  private boolean tlc(Store t, int me, TLCState s, Batch[] steps) {
    int n = live.n, old = Hush.stop(); int[] list = live.list;
    try {
      if (s == null) s = t.state(me);
      byte[] one = new byte[live.ones.size()]; for (Batch b : states) if (b.says[0] < 0) b.says[0] = tlc(b, s, null, one, null);
      for (int i = 0; i < n; i++) {
        TLCState y = null; byte[] two = new byte[live.twos.size()], node = new byte[live.ones.size()];
        for (Batch b : steps) if (b.says[i] < 0) { if (y == null) y = next(t, s, me, list[i]); b.says[i] = tlc(b, s, y, one, two); }
        if (!live.known(list[i])) for (Batch b : nodes) if (b.says[i] < 0) { if (y == null) y = next(t, s, me, list[i]); b.says[i] = tlc(b, y, null, node, null); }
      }
    } catch (RuntimeException | StackOverflowError | OutOfMemoryError e) { Hush.failed(); return false; } finally { Hush.back(old); }
    return true;
  }
  /**
   * The same if something can print, or make a string for the text of an error (`Live.ordered`). The code asks before it comes to that, so nothing is printed for what it has answered. All other tests are evaluated in TLC's order: for each order of solution those of all steps, those of the state, and for each node of the tableau the
   * predicates about each next state; and the next states come in the order in which TLC goes through its set. See `Live.addNextState`.
   */
  private boolean inOrder(Store t, int me, TLCState s, Batch[] steps) {
    int n = live.n, old = Hush.stop(); int[] list = live.list;
    try {
      if (s == null) s = t.state(me); TLCState[] y = new TLCState[n]; byte[] one = new byte[live.ones.size()]; byte[][] two = new byte[n][live.twos.size()], node = new byte[n][one.length];
      int[] turn = Live.order(t.prints(list, n), n, live.own(), live.places());
      for (Batch b : states) if (b.says[0] < 0) b.says[0] = OPEN; for (int i = 0; i < n; i++) { for (Batch b : steps) if (b.says[i] < 0) b.says[i] = OPEN; }
      for (Live.Side x : live.sides) {
        if (steps.length > 0) for (int k = 0; k < n; k++) { int i = turn[k]; for (int j : x.newStep) { Batch b = of(steps, j); if (b.says[i] >= 0) continue; if (y[i] == null) y[i] = made(t, s, me, i); if (Live.say(live.stepTests.get(j), tool, s, y[i], one, two[i])) b.says[i] |= 1L << j - b.from; } }
        for (int j : x.newState) { Batch b = of(states, j); if (b.says[0] < 0 && Live.say(live.stateTests.get(j), tool, s, null, one, null)) b.says[0] |= 1L << j - b.from; }
        for (int a = 0; a < x.nodes; a++) for (int k = 0; k < n; k++) { int i = turn[k]; if (!asks(x, i)) continue; if (y[i] == null) y[i] = made(t, s, me, i); for (Parts z : x.nodeTests[a]) if (!Live.say(z, tool, y[i], null, node[i], null)) break; }
      }
      for (Batch b : states) b.says[0] &= ~OPEN; for (int i = 0; i < n; i++) for (Batch b : steps) b.says[i] &= ~OPEN;
      // What the predicates of the nodes have said stands in `node`: nothing is evaluated once more.
      for (int i = 0; i < n; i++) if (!live.known(list[i])) for (Batch b : nodes) if (b.says[i] < 0) b.says[i] = heard(b, node[i]);
    } catch (RuntimeException | StackOverflowError | OutOfMemoryError e) { Hush.failed(); return false; } finally { Hush.back(old); }
    return true;
  }
  private static final long OPEN = Long.MIN_VALUE;
  /** The batch that has this test. */
  private static Batch of(Batch[] l, int j) { int a = 0, z = l.length; while (z - a > 1) { int m = a + z >>> 1; if (l[m].from <= j) a = m; else z = m; } return l[a]; }
  /** Whether the code has asked for a node of this side, in the next state `i`. */
  private boolean asks(Live.Side x, int i) { if (!live.loudNodes && live.known(live.list[i])) return false; int a = x.wide != null ? x.wide.word * 64 : x.word * 64 + x.shift, z = a + (x.wide != null ? x.wide.words * 64 : x.nodes); for (Batch b : nodes) if (b.from < z && b.from + b.size > a && b.says[i] < 0) return true; return false; }
  /** What the evaluated predicates say about a batch of nodes. */
  private long heard(Batch b, byte[] one) { Wide w = live.wide(b.from); if (w != null) return w.said(b.from - 64 * w.word, b.size, one); long r = 0; for (int i = 0; i < b.size; i++) { Parts[] l = parts(b, i); if (l == null) continue; boolean k = true; for (Parts x : l) if (!(k = Wide.holds(x, one))) break; if (k) r |= 1L << i; } return r; }
  /** The next state as TLC's object. TLC has made its fingerprint before, which sorts its values. */
  private static TLCState next(Store t, TLCState s, int me, int k) { if (k == me) return s; TLCState y = t.next(s, k); y.fingerPrint(); return y; }
  /** The same for number `i` in the list, as the action has made it. */
  private TLCState made(Store t, TLCState s, int me, int i) { TLCState y = t.hand == null ? null : t.hand.state(i, s); if (y == null) return next(t, s, me, live.list[i]); y.fingerPrint(); return y; }
  private long tlc(Batch b, TLCState s, TLCState t, byte[] one, byte[] two) { Wide w = b.kind == Live.NODE ? live.wide(b.from) : null; if (w != null) { w.say(tool, s, one); return w.said(b.from - 64 * w.word, b.size, one); } long r = 0; for (int i = 0; i < b.size; i++) { Parts[] l = parts(b, i); if (l == null) continue; boolean k = true; for (Parts x : l) if (!(k = Live.say(x, tool, s, t, one, two))) break; if (k) r |= 1L << i; } return r; }
  /** Compares the machine code with the interpreter, and both with TLC. */
  private void check(Store t, int me, TLCState s, Batch[] steps) { int o = Hush.mute(); ArrayList<String> l = Hush.hold(); try { check1(t, me, s, steps); } finally { Hush.release(l, false); Hush.back(o); } }
  private void check1(Store t, int me, TLCState s, Batch[] steps) {
    int n = live.n; int[] list = live.list; if (s == null) s = t.state(me); long[] one = t.words(me);
    for (Batch b : enabled) check(b, 0, one, null, s, null);
    for (Batch b : states) check(b, 0, one, null, s, null);
    for (int i = 0; i < n; i++) { TLCState y = t.next(s, list[i]); y.fingerPrint(); long[] two = t.words(list[i]); if (!live.known(list[i])) for (Batch b : nodes) check(b, i, two, null, y, null); for (Batch b : steps) check(b, i, one, two, s, y); }
  }
  private void check(Batch b, int i, long[] one, long[] two, TLCState s, TLCState y) {
    long r = b.says[i], q; if (b.always || !ready) return;
    long[] u = new long[b.plain.regs]; System.arraycopy(one, 1, u, 1, engine.words); boolean closed = false;
    if (two != null) { System.arraycopy(two, 1, u, engine.words + 1, engine.words); for (int j = 0; j < enabled.length; j++) { u[2 * engine.words + 1 + j] = enabled[j].says[0]; closed |= enabled[j].says[0] < 0; } }
    if (closed) return;
    q = Code.run(b.plain, u, null, null, engine.terms) ? u[0] : -1; String c = "" + r; if (r >= 0) try { c = "" + tlc(b, s, y); } catch (RuntimeException e) { c = "an error: " + e.getMessage(); }
    if (q != r || !c.equals("" + r)) throw new IllegalStateException("temporal test " + b.kind + " from " + b.from + ": machine code " + r + ", interpreter " + q + ", TLC " + c + " for\n" + s + "\n" + y);
  }
}
