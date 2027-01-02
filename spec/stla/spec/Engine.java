package stla.spec;

import java.util.*;
import tla2sany.semantic.ExprNode;
import tlc2.tool.*;
import tlc2.tool.impl.Tool;
import tlc2.util.Context;
import tlc2.value.impl.*;
import util.UniqueString;

/** For now the check of the compiler: runs the code of each action for each state, and compares the next states with TLC's own, in order. */
public final class Engine {
  boolean constrained, implies; final Kept kept = new Kept(); final Terms terms; final Forms forms; final Pool pool; final Tool tool; final Compiler comp; final Action[] actions; Shape[] shapes; Code[] codes, tests; int words; Mach[] machs; long[] at; long[] regs, out = new long[4096]; final Action[] invariants;
  public long states, same, asked, other, late; public final Map<String, Integer> why = new TreeMap<>(); public final Map<String, Long> hit = new TreeMap<>(); public String first;
  public Engine(Tool tool) { this(tool, heap()); }
  /** With several workers, each engine can only count on a part of the memory. */
  Engine(Tool tool, long heap) { room = left = room(heap); tries = 4 * room; lists = lists(heap); kept.terms = terms = new Terms(kept, Share.quarter(heap)); terms.viewed = tool.getViewSpec() != null; forms = new Forms(terms, kept); pool = new Pool(heap / 32); this.tool = tool; comp = new Compiler(tool, kept, terms, forms); actions = tool.getActions(); invariants = tool.getInvariants(); constrained = tool.getModelConstraints().length + tool.getActionConstraints().length > 0; implies = tool.getImpliedActions().length > 0; judge = new Judge(this); comp.q.engine = this; comp.quiet.bodies = new Hot(this); Run.report(this); }
  /** The fingerprint, or what TLC says when there is none. */
  static String print(Value v) { try { return String.valueOf(v.fingerPrint(1)); } catch (RuntimeException e) { return String.valueOf(e.getMessage()); } }
  static Value value(TLCState s, int i) { return (Value) s.lookup(s.getVars()[i].getName()); }

  /** The same, with the list of its values in place of each function that TLC keeps as it was written, see `Compiler.lists`. TLC has made the fingerprint of the state already, and so these lists are there. */
  Value given(TLCState s, int i) { return open(value(s, i)); }
  Value open(Value v) { return comp.lists && !Compiler.plain(v) ? Filled.open(v) : v; }
  /** Whether all parts of a value are listed and sorted. */
  /** For `Once`: whether an expression that TLC has evaluated already gives the same again in the same state, and nobody notices it. */
  public static boolean still(Tool t, tla2sany.semantic.SemanticNode e) { Pure p = new Pure(t); p.again = p.still = true; return p.of(e); }
  /** The same, and it only depends on the state: no prime, nothing temporal and no ENABLED in all that it comes to. */
  public static boolean state(Tool t, tla2sany.semantic.SemanticNode e) { Pure p = new Pure(t); p.again = p.still = p.state = true; return p.of(e); }
  /** The same while TLC still works out the definitions: one that has no value yet is worked out anew at each use, and then `ToString` shows it as it was written, not sorted. */
  public static boolean early(Tool t, tla2sany.semantic.SemanticNode e) { Pure p = new Pure(t); p.still = true; return p.of(e); }
  /** Whether something in it can find something else once somebody has listed or sorted a constant. Not known counts as yes. */
  public static boolean tells(Tool t, tla2sany.semantic.SemanticNode e) { Pure p = new Pure(t); p.again = true; return !p.of(e) || p.tells; }
  public static boolean listed(Value v) { return Compiler.plain(v); }
  /** Whether TLC goes through a set in the same order before and after it has listed it. */
  public static boolean steady(Value v) { return Questions.steady(v); }
  /** The same for one of TLC's own objects. It is made again for that: to go through SUBSET S, TLC counts the members of S, and lists them. False if TLC can't go through it: `[a : Seq(S)]` has no end. */
  public static boolean ordered(Value v) { return ordered(v, null); }
  public static boolean ordered(Value v, java.util.function.Predicate<Value> own) { try { return Questions.steady(Compiler.fresh(v, false, own)); } catch (IllegalStateException e) { Run.slip(e, "while a value was looked at"); return false; } catch (RuntimeException e) { return false; } }
  /** Whether TLC can compare each two of these values. */
  public static boolean fit(Value[] l, int n) { return Questions.near(l, n); }
  /** The same for one value after the other: whether TLC can compare it with each one that came before. As soon as one can't be compared, nobody may ask any more. */
  public static final class Fits { private final Questions.Common all = new Questions.Common(false); public boolean add(Value v) { return all.add(v); } }
  /** Whether TLC can compare a value with everything that may be in a set. */
  public static boolean meets(Value s, Value x) { return Questions.endless(s) || Questions.meets(s, x); }
  /** The registers for a state; null if it has another form. */
  long[] read(TLCState s) { return read(s, new long[words + 1]); }
  long[] read(TLCState s, long[] in) {
    if (terms.full) return null;
    int[] at = {1}; kept.clear();
    UniqueString[] n = names(s);
    try { for (int i = 0; i < shapes.length; i++) { Value v = (Value) s.lookup(n[i]), w; int p = at[0]; if (shapes[i].write(v, in, at, kept)) continue; w = open(v); if (w == v) return null; at[0] = p; if (!shapes[i].write(w, in, at, kept)) return null; } } catch (Code.Ask | Terms.Full e) { return null; }
    return in;
  }
  /** With VIEW or SYMMETRY: what TLC takes the fingerprint of; null if that is the state. Only the store knows it, so it is only there for the store. */
  Keys keys;
  /** Looks for a way to the keys. False if there is none. */
  boolean keyed() { keys = Keys.of(this); if (keys == null) return false; comp.keys = keys.asks() ? keys : null; return true; }
  /** The words of a state for the store, and its key behind them. */
  long[] all(TLCState s) {
    long[] w = read(s, new long[words + 2]); if (w == null || keys == null || !keys.asks()) return w;
    try { w[words + 1] = keys.of(s); return w; } catch (IllegalStateException e) { Run.slip(e, "in the key of a state"); return null; } catch (RuntimeException | StackOverflowError e) { Run.mine(e); return null; }
  }
  /** Instructions that all code may have together, and that may be written for it: code must not take a large part of the memory, or of the time. */
  private final long room; private long left, tries; private static long room(long heap) { return Math.max(5000, Math.min(500000, heap / 10000)); }
  /** More actions than this get no code: each of them needs some memory of its own, however short it is. */
  static final long ACTIONS = room(heap()) / 20;
  /** What `Whole` may write for a state. */
  static final int MOST = (int) (2 * room(heap()));
  /** Words that the next states of one state may take, and the lists of those that are made ahead. */
  static final int WORDS = lists(heap()); final int lists; private static int lists(long heap) { return (int) Math.max(1 << 14, Math.min(1 << 23, heap / 128)); }
  /** The part of the heap that a worker may count on: each has an engine of its own. */
  static long share() { return Blocks.HEAP / Math.max(1, tlc2.TLCGlobals.getNumWorkers()); }
  /** The same for the first of several workers: it works for all of them, if there is a store. */
  static long heap() { return Run.STORE ? Blocks.HEAP : share(); }
  /** With less than this for each worker, TLC does everything: what an engine needs besides its code would be too much. */
  static final long LEAST = 10L << 20;
  /** While code is made, it needs much more memory than afterwards. So only one worker at a time makes any. */
  private static final Object MAKING = new Object();
  /** Instructions that were written for the code as it is now, also those that were dropped again. */
  long wrote() { return 8 * room - tries; }
  /** About how many parts the values of a state have: the words, and the members of what is kept as it is. */
  int parts(TLCState s) {
    if (shapes == null) return 1;
    int n = 0; UniqueString[] x = names(s);
    for (int i = 0; i < shapes.length; i++) { n += shapes[i].words(); if (shapes[i].kind == Shape.HELD) { Value v = (Value) s.lookup(x[i]); n += v instanceof SetEnumValue ? ((SetEnumValue) v).elems.size() : v instanceof FcnRcdValue ? ((FcnRcdValue) v).values.length : v instanceof TupleValue ? ((TupleValue) v).elems.length : 1; } }
    return n;
  }
  /** Drops all code. */
  /** The code is made again when somebody needs it. */
  void anew() { if (codes != null) Run.anew++; free(); codes = null; }
  /** Whether there was a set in a state that TLC keeps as it was written when the code was made, see `Terms.kept`, or there can be one, as far as the analysis knows: `keeps`. The code for these is another one, and else all of it would be written once more as soon as the first one comes. */
  private boolean expects; boolean keeps;
  /** Whether there is code that does not expect the first of these sets. */
  boolean surprised() { return codes != null && terms.written && !expects; }
  void drop() { try { free(); } finally { codes = null; tests = null; later = null; machs = null; comp.code = null; } }
  /** The same, and nobody uses it afterwards: its values can go, too. */
  void leave() { drop(); if (comp.quiet.bodies instanceof Hot) ((Hot) comp.quiet.bodies).leave(); }
  /** Whether at least one action can do something. */
  boolean helps() { for (Code c : codes) if (!Code.always(c.all)) return true; return false; }
  /** Whether there is machine code, made for the forms as they are now. */
  boolean ready() { return at != null && codes != null; }
  /** Machine code for all actions. Each of them gets it when it runs for the first time: mostly none of them does, because the store has code of its own. Answers false where the system does not allow any. */
  boolean machine() { synchronized (MAKING) { try { return load(); } catch (LinkageError e) { free(); return false; } } }
  private boolean load() {
    free(); if (!Machine.works()) return false; machs = new Mach[codes.length]; at = new long[codes.length]; regs = new long[words + 1]; later = new Tests[codes.length][]; return true;
  }
  /** The same for one of them. False if there is no memory for it: then TLC does this action. */
  private boolean load(int action) {
    int i = base(action); if (at[i] != 0) return at[i] != NONE; int o = Run.doing(Run.MAKING); at[i] = NONE;
    try { synchronized (MAKING) { Mach m = new Mach(codes[i]); byte[] b = m.code(); if (codes[i].slots > regs.length) regs = Arrays.copyOf(regs, codes[i].slots); Tests[] l = new Tests[m.states.size()]; for (int j = 0; j < l.length; j++) l[j] = new Tests(); Run.fails(); long t = Machine.code(b); if (t == 0) return false; machs[i] = m; later[i] = l; at[i] = t; return true; } } catch (OutOfMemoryError e) { return false; } catch (IllegalStateException e) { Run.slip(e, "while code was made"); return false; } finally { Run.doing(o); }
  }
  private static final long NONE = -1;
  /** Nothing here may need memory: whoever fails in the middle would give the same pieces back once more. */
  void free() { long[] a = at; at = null; if (a != null) for (int i = 0; i < a.length; i++) if (a[i] != 0 && a[i] != NONE) Machine.free(a[i], machs[i].n); Tests[][] m = later; later = null; if (m != null) for (Tests[] l : m) if (l != null) for (Tests t : l) { free(t.model); free(t.implied); free(t.valid); } made = 0; }
  private static void free(Test t) { if (t != null) Machine.free(t.at, t.mach.n); }
  /** Runs the machine code of an action. False if it asks; else the next states lie in `out`, from word 2 up to the one that out[0] says. */
  /** Whether the last action has more next states than a list of them may have. */ boolean gave;
  boolean go(int action) {
    gave = false; if (!load(action)) return done = false; int b = base(action); Mach m = machs[b]; int k;
    while (true) {
      if (groups[action] != null) regs[words + 1] = member(action); if (codes[b].leveled) regs[codes[b].level] = level;
      if (out.length < m.most + 2) { out = new long[m.most * 2 + 2]; }
      out[0] = 2; out[1] = out.length - m.most;
      try { k = Machine.go(at[b], regs, out, terms, codes[b]); } catch (Terms.Full e) { k = 0; regs[0] = 0; }
      if (k != 2) { done = k != 0; break; }
      if (out.length * 2L > lists) { done = false; gave = true; return false; } // TLC takes them one after the other
      out = new long[out.length * 2];
    }
    return k != 0;
  }
  /** The next state whose words begin at `p`. */
  TLCState state(int action, TLCState s, int p) {
    V[] v = machs[base(action)].shown.get((int) out[p]); int[] q = {p + 1}; UniqueString[] n = names(s);
    TLCState t = TLCState.Empty.createEmpty(); t.setPredecessor(s).setAction(actions[action]);
    for (int j = 0; j < v.length; j++) if (v[j] == old[j]) { t.bind(n[j], s.lookup(n[j])); q[0] += wide[j]; } else t.bind(n[j], pool.read(v[j], out, q, kept));
    return t;
  }
  /** The state in a row: its level, and behind that its words. */
  TLCState state(long[] row, int at) {
    TLCState t = TLCState.Empty.createEmpty(); UniqueString[] n = names(t); int[] q = {at + 1};
    for (int j = 0; j < old.length; j++) t.bind(n[j], pool.read(old[j], row, q, kept));
    return level(t, (int) row[at]);
  }
  TLCState state(long[] w, int at, int level) { long x = w[at]; w[at] = level; try { return state(w, at); } finally { w[at] = x; } }
  private static TLCState level(TLCState t, int level) { return t.atLevel(level); }
  /** Where the words of the next one begin. */
  int after(int action, int p) { return p + 1 + machs[base(action)].states.get((int) out[p]).length; }
  /** Makes the fingerprint of a state from its words; null if that is not possible. */
  Print print(int action, int p) { return machs[base(action)].print((int) out[p]); }
  /** How many words each variable has. */
  private int[] wide;
  /** Whether the last run of machine code came to its end. */
  boolean done;
  private UniqueString[] names;
  UniqueString[] names(TLCState s) { if (names == null) { UniqueString[] l = new UniqueString[s.getVars().length]; for (int i = 0; i < l.length; i++) l[i] = s.getVars()[i].getName(); names = l; } return names; }
  /** The next states by the code of an action, in TLC's order; null if it asks. */
  List<TLCState> run(int action, TLCState s, long[] in) {
    List<V[]> out = new ArrayList<>(); Code.Small regs = new Code.Small();
    if (!Code.run(codes[action], inputs(action, in), out, regs, terms)) return null;
    List<TLCState> l = new ArrayList<>(out.size());
    for (int k = 0; k < out.size(); k++) { TLCState t = TLCState.Empty.createEmpty(); t.setPredecessor(s).setAction(actions[action]); for (int j = 0; j < shapes.length; j++) { UniqueString x = s.getVars()[j].getName(); t.bind(x, regs.states.get(k)[j] == old[j] ? s.lookup(x) : V2.build(out.get(k)[j], regs.get(k), kept)); } l.add(t); }
    return l;
  }

  /** Widens the forms with a state, and answers whether they have changed. */
  public boolean learn(TLCState s) {
    int n = s.getVars().length; boolean changed = shapes == null; kept.clear();
    if (shapes == null) shapes = new Shape[n];
    for (int i = 0; i < n; i++) try { Value v = given(s, i); if (shapes[i] == null) { shapes[i] = Shape.of(v); continue; } long[] r = new long[shapes[i].words()]; while (!shapes[i].write(v, r, new int[1], kept)) { shapes[i] = shapes[i].widen(v, kept); r = new long[shapes[i].words()]; changed = true; } } catch (Code.Ask | Terms.Full x) { shapes[i] = new Shape(Shape.HELD); changed = true; }
    if (changed) { if (keys != null) shapes = keys.close(shapes); free(); codes = null; layout(); } // the words of a state mean something else from now on
    return changed;
  }
  /** For tests. */
  final Judge judge;
  /** The forms that {@link Infer} has found from the specification, before there was any code. */
  Shape[] guess; private boolean guessed; private static final boolean INFER = !"false".equals(System.getProperty("stla.compile.infer"));
  private void guess() {
    if (INFER && !guessed) { guessed = true; int o = Run.doing(Run.AHEAD); try { long t = System.nanoTime(); guess = Infer.of(this); if (Infer.WHY) System.err.println("forms found in " + (System.nanoTime() - t) / 1000 + " us"); } finally { Run.doing(o); } }
  }
  /**
   * Takes the forms of the analysis where they have room for this state, and before there is any code. Nobody looks at more states for that: a form that is too small is found when the search comes to a value without a place, and grows then.
   *
   * The design follows blood-tla (https://github.com/BeLazy167/blood-tla), Copyright (c) 2026 BeLazy167, MIT license, see spec/LICENSE-blood-tla: the forms are known before the search, and only a value that has no place makes them wider, from docs/engine.md, section 2.
   */
  void look(TLCState s) {
    guess(); Shape[] l = shapes.clone(); for (Shape x : l) if (x == null || x.holds()) return; boolean more = false;
    for (int i = 0; i < l.length; i++) { Shape g = guess == null || guess[i] == null ? null : Infer.mix(guess[i], l[i]); try { if (g != null && g != l[i] && g.write(given(s, i), new long[g.words()], new int[1], kept)) { l[i] = g; more = true; } } catch (Code.Ask e) { } }
    if (more) take(l);
  }
  /** The forms before there is any state: those of the analysis, and where it knows nothing the number of the value. As in blood-tla. */
  Shape[] first(int vars) { shapes = new Shape[vars]; guess(); Shape[] l = new Shape[vars]; for (int i = 0; i < vars; i++) l[i] = Infer.mix(guess == null ? null : guess[i], new Shape(Shape.ANY)); return l; }
  /** The same, but only where the forms have no room for the state. */
  boolean widen(TLCState s) { return read(s) == null && learn(s); }
  /** Whether a value of `s` is outside of all that this variable has had in any state with words, whichever way it is written. Then `s` is a state that is not there. */
  boolean beyond(TLCState s) { for (int i = 0; i < shapes.length; i++) try { if (shapes[i].beyond(given(s, i), kept)) return true; } catch (Code.Ask | Terms.Full e) { } return false; }
  /** The forms that have room for `s`, too. Null if one of its values would have to be kept as it is. */
  /** `from`: forms that are wider than the present ones already, or null. */
  Shape[] wider(TLCState s, Shape[] from) {
    Shape[] l = (from == null ? shapes : from).clone(); kept.clear();
    for (int i = 0; i < l.length; i++) try { Value v = given(s, i); while (!l[i].write(v, new long[l[i].words()], new int[1], kept)) l[i] = l[i].widen(v, kept); } catch (Code.Ask | Terms.Full x) { return null; }
    for (Shape x : l) if (x.holds()) return null;
    if (keys == null) return l; Shape[] r = keys.close(l); for (Shape x : r) if (x.holds()) return null; return r;
  }
  /** Takes other forms. There is no code for them yet. */
  void take(Shape[] l) { if (keys != null) l = keys.close(l); free(); codes = null; shapes = l; layout(); }
  private void layout() {
    for (Shape x : shapes) if (x == null) return;
    words = 0; wide = new int[shapes.length]; for (int i = 0; i < wide.length; i++) words += wide[i] = shapes[i].words();
    old = new V[shapes.length]; int[] at = {1};
    for (int i = 0; i < old.length; i++) old[i] = shapes[i].value(at);
  }
  void compile() { int o = Run.doing(Run.MAKING); try { synchronized (MAKING) { compile1(); } } finally { Run.doing(o); } }
  /**
   * The same. False if no action can do anything, whatever the state is. If the code got as long as it may before that was clear, it has taken as long as anything here can take. Then it is written down, and nobody finds it out again for the same
   * specification with the same forms, the same kind of keys and no more room: the start of the search comes first, then the first worker, then all others, one after the other. Whoever takes the answer has no code, as if it had made it.
   */
  boolean useful() {
    synchronized (MAKING) {
      if (idle == tool && idleRoom >= room && idleKeys == (comp.keys != null) && Shape.alike(idleFor, shapes)) return false; compile(); if (helps()) return true;
      if (Deopt.ON) for (int i = 0; i < actions.length; i++) Deopt.none(this, "action " + Deopt.name(actions[i]), codes[i]);
      // What is cheap is made again: by then TLC may have listed a constant that no code could use before.
      if (wrote() < Compiler.ROOM) return false; idle = tool; idleRoom = room; idleKeys = comp.keys != null; idleFor = shapes.clone(); return false;
    }
  }
  private static Tool idle; private static Shape[] idleFor; private static long idleRoom; private static boolean idleKeys;
  private void compile1() {
    layout(); comp.forget(); expects = comp.q.expects = terms.written || keeps; comp.unsure = expects ? "a set that TLC keeps as it was written" : null; V[] old = this.old; left = room; tries = 8 * room;
    // All actions are written in the same way, and together they have the room of one piece of code.
    //
    // Ported from blood-tla (https://github.com/BeLazy167/blood-tla), Copyright (c) 2026 BeLazy167, MIT license, see spec/LICENSE-blood-tla: `ways`, from src/code.blood.
    Code[] had = null; Group[] with = null; int lost = 0;
    for (int hard = way; ; hard = next(hard)) {
      // Where that is too short even for the last way, TLC would do every state. So this one may take more, and leaves one such piece for the tests.
      Code[] l = new Code[actions.length]; Group[] g = new Group[l.length]; long most = Math.min(hard >= Compiler.HARD ? Math.max(Compiler.ROOM, left - Compiler.ROOM) : Compiler.ROOM, left); comp.effort(); boolean good = write(hard, most, l, g);
      int less = 0; if (hard >= Compiler.HARD) for (Code c : l) less += c == null ? 1000 : c.large(); if (hard == Compiler.HARD && less > 0 && loops) { had = l; with = g; lost = less; continue; }
      if (good || hard >= Compiler.HARD) {
        // If loops leave as much to TLC as copies do, copies are better, and nobody tries it again.
        if (had != null && less >= lost) { l = had; g = with; hard = Compiler.HARD; loops = false; } way = hard; codes = l; groups = g; for (int i = 0; i < l.length; i++) if (l[i] != null && (g[i] == null || i < g[i].from + g[i].each)) left -= l[i].size;
        // What found no room is left to TLC.
        for (int j = 0; j < l.length; j++) if (l[j] == null) l[j] = none(words + 1); break;
      }
    }
    tests = null;
  }
  /** The level of the state that is in work, for code that needs it, see `Compiler.level`. */
  int level;
  /** The register that has it in the code that is written now; 0 if there is none. */ private int leveled;
  /** Code with `n - 1` inputs, and behind them the level, if something in the specification can ask for it. */
  private Code deep(int n, java.util.function.IntFunction<Code> f) { if (!comp.gets) return f.apply(n); leveled = n; try { return f.apply(n + 1); } finally { leveled = 0; } }
  private Code action(int i, int hard, long most) { return deep(words + 1, n -> once(old, n, hard, (int) Math.max(0, most), () -> { if (comp.shared(actions, i, old)) throw Compiler.ask("an argument that several actions share"); comp.next(actions[i].pred, null, comp.scope(actions[i].con), new V[old.length]); })); }

  /**
   * TLC takes \E apart where it stands in front of everything else in the next-state relation: it makes an action for each member of its set, or several if there is a disjunction behind it. These are `count` members with `each` actions; the ones of the first member stand from `from` on, and those of all others have the same
   * expressions in the same order. When code of its own for every one of them gets too long, one stands for all members: it has one word more, behind those of the state, that says which member it is, and `Whole` puts it into a loop. So the order of the next states stays TLC's, and also the action that each comes from.
   *
   * Ported from blood-tla (https://github.com/BeLazy167/blood-tla), Copyright (c) 2026 BeLazy167, MIT license, see spec/LICENSE-blood-tla: `step_bounds` and `step_loop`, from src/code.blood. There, \E in front of an action is not another thing than one inside of it.
   */
  static final class Group {
    final int from, each, count; Group(int from, int each, int count) { this.from = from; this.each = each; this.count = count; }
    /** How long the code of one member is, by the longest of those that are there. */
    long one(Code[] l) { long n = 0; for (int j = 0; j < each; j++) n += one(l, j); return n; }
    int one(Code[] l, int j) { int n = 0; for (int m = 0; m < count; m++) { Code c = l[from + m * each + j]; if (c != null) n = Math.max(n, c.size); } return n; }
  }
  /** For each action the group that it is in, if there is one code for all its members now; else null. */
  Group[] groups;
  /** The action of the first member of the group that has the same code; the action itself if it is in no group. */
  private int base(int action) { Group g = groups[action]; return g == null ? action : g.from + (action - g.from) % g.each; }
  /** Which member of its group an action belongs to. */
  private int member(int action) { Group g = groups[action]; return (action - g.from) / g.each; }
  /** The registers for the code of an action, with the words of a state in them. */
  long[] inputs(int action, long[] in) { Code c = codes[action]; long[] r = Arrays.copyOf(in, c.regs); if (groups[action] != null) r[words + 1] = member(action); if (c.level > 0) r[c.level] = level; return r; }
  /** The same for all groups that there are; `-Dstla.compile.groups=false`, for tests: none. */
  private Group[] all; private static final boolean GROUPS = !"false".equals(System.getProperty("stla.compile.groups"));
  private Group[] groups() {
    if (all != null) return all; int n = actions.length; all = new Group[n]; if (!GROUPS) return all; String[] k = new String[n]; Map<Object, Integer> id = new IdentityHashMap<>();
    for (int i = 0; i < n; i++) { StringBuilder s = new StringBuilder().append(id.computeIfAbsent(actions[i].pred, x -> id.size())); for (Context c = actions[i].con; !c.isEmpty(); c = c.next()) s.append(' ').append(c.getName() == null ? "|" : "" + c.getName().getUid()); k[i] = s.toString(); }
    for (int i = 0; i < n; ) {
      int each = 0, count = 1; for (int p = 1; p <= MOST_EACH && i + 2 * p <= n; p++) { int c = 1; while (i + (c + 1) * p <= n && same(k, i, i + c * p, p)) c++; if (c > 1 && (c - 1) * p > (count - 1) * each) { each = p; count = c; } }
      if (each == 0) { i++; continue; } Group g = new Group(i, each, count); Arrays.fill(all, i, i += each * count, g);
    }
    return all;
  }
  private static final int MOST_EACH = 64, LITTLE = 200;
  private static boolean same(String[] k, int i, int j, int n) { for (int q = 0; q < n; q++) if (!k[i + q].equals(k[j + q])) return false; return true; }
  /**
   * Writes all actions in one way; false if there is no room for all of them. First comes what is in no group, and one member of each group: then it is known about how long everything gets if each member has code of its own. These copies are the fastest, because the member is known in them. A loop takes their place if it
   * is hardly longer than the code for one member, or if there is no room for them; the groups with the most members come first.
   */
  private boolean write(int hard, long most, Code[] l, Group[] g) {
    Group[] in = groups(); List<Group> all = new ArrayList<>(); long sum = 0, copies = 0;
    for (int i = 0; i < l.length; ) {
      Group x = in[i]; int end = i + (x == null ? 1 : x.each); long had = sum; for (; i < end; i++) { if ((l[i] = action(i, hard, most - sum)) == null) return false; sum += l[i].size; }
      if (x == null) copies += sum - had; else { all.add(x); copies += (sum - had) * x.count; i = x.from + x.each * x.count; }
    }
    all.sort(Comparator.comparingLong((Group x) -> -x.count).thenComparingLong(x -> -x.one(l))); Set<Group> tried = new HashSet<>();
    for (Group x : all) { long one = x.one(l); if (!Compiler.many(one, 1, x.count, hard)) continue; tried.add(x); long n = loop(x, hard, most - sum + one, copies <= most ? NEAR : Math.max(NEAR, x.count), l, g); if (n >= 0) { sum += n - one; copies += n - one * x.count; } }
    for (Group x : all) {
      if (g[x.from] != null) continue; long size = 0; for (int j = 0; j < x.each; j++) size += l[x.from + j].size;
      for (int m = 1; m < x.count; m++) {
        boolean good = true; for (int i = x.from + m * x.each, end = i + x.each; i < end && good; i++) { good = (l[i] = action(i, hard, most - sum)) != null; if (good) { sum += l[i].size; size += l[i].size; } }
        // The first member can be one for which nothing is left of the action, as in \E a, b \in S : a # b /\ ... Then it is only clear now how long the others are.
        if (good && (m + 1 == x.count || tried.contains(x) || !Compiler.many(size, m + 1, x.count, hard))) continue;
        tried.add(x); long n = loop(x, hard, most - sum + size, good && sum + size / (m + 1) * (x.count - m - 1) <= most ? NEAR : Math.max(NEAR, x.count), l, g); if (n >= 0) { sum += n - size; break; } if (!good) return false;
      }
    }
    return true;
  }
  /** How much longer than the code for one member a loop may be if there is room for copies. Without room, it may be as long as all copies together. */
  private static final double NEAR = Compiler.COPIED == 0 ? 1000000 : 1.3;
  /** Gives all members of a group one code, if that is at most `times` as long as the one for a single member; -1 if there is none, else its instructions. */
  private long loop(Group x, int hard, long most, double times, Code[] l, Group[] g) {
    Code[] c = members(x, hard, most, times, l); if (c == null) return -1; long n = 0; for (Code k : c) n += k.size;
    if (Run.COUNTS) Run.count("group of " + x.count + " members with " + x.each + " actions each, way " + hard + ": " + n + " instructions for all, " + x.one(l) + " for one member"); for (int i = 0; i < x.each * x.count; i++) { l[x.from + i] = c[i % x.each]; g[x.from + i] = x; } return n;
  }
  /** One code for all members; null if it gets too long, or if it is of no use: one of its actions would ask in every case, or at a place where that of the first member does not. `l` has the code of that one. */
  private Code[] members(Group x, int hard, long most, double times, Code[] l) {
    Code[] r = new Code[x.each]; int at = words + 1; long sum = 0, room = Math.min(most, (long) (LITTLE + times * x.one(l))); for (int j = 0; j < x.each; j++) {
      long may = room - sum; // in the last way, code without room asks instead of ending, so there its length is only looked at afterwards
      Context[] n = new Context[x.count]; for (int m = 0; m < n.length; m++) { int i = x.from + m * x.each + j; n[m] = actions[i].con; } int q = j; boolean[] lost = {false};
      long left = hard >= Compiler.HARD ? most - sum : may; Code c = r[j] = deep(words + 2, in -> once(old, in, hard, (int) Math.max(0, left), () -> {
        for (int m = 0; m < x.count; m++) if (comp.shared(actions, x.from + m * x.each + q, old)) throw Compiler.ask("an argument that several actions share"); comp.code.span(at, 0, x.count - 1); Compiler.Scope s = comp.scope(n, at); if (s == null) { lost[0] = true; throw Compiler.ask("a member that has to be known"); }
        comp.next(actions[x.from + q].pred, null, s, new V[old.length]);
      }));
      if (c == null || lost[0] || c.size > may) return null; Code own = l[x.from + j]; if (c.hopeless > own.hopeless || Code.always(c.all) && !Code.always(own.all)) return null; sum += c.size;
    }
    return r;
  }
  /** The state as the code sees it. */
  V[] old;
  /** What TLC looks at in a next state, as code on the words of the state before it and its own. Each of them may ask. */
  static final class Tests { int used; boolean made; Test model, implied, valid; }
  static final class Test { final Code code; final Mach mach; final long at; Test(Code c, Mach m, long at) { code = c; mach = m; this.at = at; } }
  private Tests[][] later; private int made;
  /** Tests that are to be made, by action and EMIT. */
  private final List<int[]> wanted = new ArrayList<>();
  /** Makes them. This takes some time, so a worker does it when it holds no state. */
  void make() { if (wanted.isEmpty()) return; List<int[]> l = new ArrayList<>(wanted); wanted.clear(); if (later != null) synchronized (MAKING) { for (int[] w : l) make(w[0], w[1]); } }
  /** The tests for the next state at `p`; null as long as there are none. With `after` = 1 they are made at once. */
  Tests tests(int action, int p, int after) {
    action = base(action); Tests t = later[action][(int) out[p]];
    if (t.made) return t;
    t.used++;
    if (after > 1) { if (t.used == after) wanted.add(new int[] {action, (int) out[p]}); return null; }
    return make(action, (int) out[p]);
  }
  private Tests make(int action, int emit) {
    action = base(action); Tests t = later[action][emit];
    if (t.made) return t;
    if (made > 2000) return null;
    t.made = true;
    int[] next = {words + 1}; V[] now = V2.renumber(machs[action].shown.get(emit), next); int n = next[0];
    ExprNode[] a = tool.getModelConstraints(), b = tool.getActionConstraints(); Action[] c = tool.getImpliedActions(); comp.then = now; try {
    if (a.length + b.length > 0) t.model = test(n, () -> comp.result(comp.all(comp.all(comp.code.constant(1), a, now, null), b, old, now)));
    if (c.length > 0) t.implied = test(n, () -> comp.result(comp.all(comp.code.constant(1), c, old, now)));
    if (invariants.length > 0) t.valid = test(n, () -> comp.result(comp.all(comp.code.constant(1), invariants, now, null)));
    return t; } finally { comp.then = null; }
  }
  /** The tests of a next state: the constraints on it, those on the step to it, the implied actions, the invariants. They read the words of the
   *  next state, for a step those of the state in front of them. The one for the invariants has one word more: a bit for each of its conditions that has to be looked at. Null where there is nothing to test. */
  Code[] tests() {
    ExprNode[] a = tool.getModelConstraints(), b = tool.getActionConstraints(); Action[] c = tool.getImpliedActions(); int n = 2 * words + 1; int[] at = {words + 1}; V[] one = old, two = V2.renumber(old, at);
    int k = actions.length; Code[] r = new Code[4];
    if (a.length > 0) r[0] = deep(words + 1, in -> check(one, in, k, () -> comp.result(comp.all(comp.code.constant(1), a, one, null))));
    comp.then = two; try {
      if (b.length > 0) r[1] = deep(n, in -> check(one, in, k + 1, () -> comp.result(comp.all(comp.code.constant(1), b, one, two))));
      if (c.length > 0) r[2] = deep(n, in -> check(one, in, k + 2, () -> comp.result(comp.all(comp.code.constant(1), c, one, two))));
    } finally { comp.then = null; }
    if (invariants.length > 0) r[3] = deep(words + 2, in -> check(one, in, k + 3, () -> comp.result(comp.hold(invariants, one, words + 1)))); return r;
  }
  /** What TLC says to the same tests. */
  boolean holds(int test, TLCState s, TLCState t) { int o = Hush.mute(); try { return holds1(test, s, t); } finally { Hush.back(o); } }
  private boolean holds1(int test, TLCState s, TLCState t) {
    if (test == 0) return tool.isInModel(t);
    if (test == 1) return tool.isInActions(s, t);
    if (test == 2) { for (Action x : tool.getImpliedActions()) if (!tool.isValid(x, s, t)) return false; return true; }
    for (Action x : invariants) if (!tool.isValid(x, t)) return false; return true;
  }
  Print print() { return new Print(old); }
  /** The next state of `s` that has these words, from 1 on. */
  TLCState next(TLCState s, Action a, long[] w) {
    TLCState t = TLCState.Empty.createEmpty(); t.setPredecessor(s).setAction(a); UniqueString[] n = names(s); int[] q = {1};
    for (int j = 0; j < old.length; j++) t.bind(n[j], pool.read(old[j], w, q, kept));
    return t;
  }
  private Test test(int inputs, Part p) { Code c = deep(inputs, n -> check(old, n, p)); Mach m; try { m = new Mach(c); } catch (IllegalStateException e) { Run.slip(e, "while code was made"); return null; } long at = Machine.code(m.code()); if (at == 0) return null; made++; return new Test(c, m, at); }
  /** 1 or 0: what a test says about the next state at `p`. 2: TLC has to look itself. */
  int look(Test t, int action, int p) {
    if (t == null) return 2;
    if (regs.length < t.code.slots) { long[] n = new long[t.code.slots]; System.arraycopy(regs, 0, n, 0, words + 1); regs = n; }
    System.arraycopy(out, p + 1, regs, words + 1, machs[base(action)].states.get((int) out[p]).length); if (t.code.leveled) regs[t.code.level] = level;
    try { return Machine.go(t.at, regs, out, terms, t.code) == 1 ? (int) regs[0] : 2; } catch (Terms.Full e) { return 2; }
  }
  private long[] work = new long[64];
  private void fill(Test t, long[] in, int action, int p) { if (work.length < t.code.regs) work = new long[t.code.regs * 2]; System.arraycopy(in, 0, work, 0, words + 1); System.arraycopy(out, p + 1, work, words + 1, machs[base(action)].states.get((int) out[p]).length); if (t.code.level > 0) work[t.code.level] = level; }
  /** The same by the interpreter. */
  int slow(Test t, long[] in, int action, int p) { if (t == null) return 2; fill(t, in, action, p); return Code.run(t.code, work, new ArrayList<>(), new ArrayList<>(), terms) ? (int) work[0] : 2; }
  interface Part { void write(); }
  /** The code of one action or test. */
  Code code(V[] old, Part p) { return code(old, words + 1, -1, p); }
  /** The same for something that is only true or false. */
  Code check(V[] old, int inputs, Part p) { return check(old, inputs, -1, p); }
  private Code check(V[] old, int inputs, int which, Part p) { comp.test = true; try { return code(old, inputs, which, p); } finally { comp.test = false; } }
  private Code code(int inputs, int limit) { Code c = new Code(inputs, limit); c.terms = terms; return c; }
  /** Whether code is being written. */
  boolean writing;
  /** Why there was no such code the last time. */
  String none;
  /** Code for something else than the actions and what is tested: it has room of its own. Null if there is none, or if it would always ask. */
  private static final int APART = 60000;
  Code extra(V[] old, int inputs, Part p) { long l = left, t = tries; left = APART; tries = 2 * APART; try { Code c = code(old, inputs, p); none = "" + c.asks; return Code.always(c.all) ? null : c; } finally { left = l; tries = t; } }
  Code code(V[] old, int inputs, Part p) { return code(old, inputs, -1, p); }
  /** `which`: the number of an action, or of a test behind them; -1 for something that comes only once. */
  private Code code(V[] old, int inputs, int which, Part p) { return write(old, inputs, which, p); }
  /** How the actions were written the last time, see `Compiler.HARD`. When a form grows, a way that was too long then is so again. */
  private int way = FIRST; /** `-Dstla.compile.way=N`, for tests: the first way that is tried. Small specifications never need the others. */ private static final int FIRST = Integer.getInteger("stla.compile.way", 0);
  /** Whether there may be code in the last way, see `Compiler.LAST`. */ private boolean loops = true;
  /** The next way: loops do not help if it takes too long to look at it all. */
  private int next(int hard) { return hard >= Compiler.HARD ? Compiler.LAST : hard == 0 && !comp.tired() ? 1 : Compiler.HARD; }
  private Code write(V[] old, int inputs, int which, Part p) {
    Code had = null; for (int hard = FIRST; ; hard = next(hard)) {
      comp.effort(); Code c = once(old, inputs, hard, (int) Math.max(0, Math.min(Compiler.ROOM, left)), p); if (hard == Compiler.HARD && (c == null || c.large() > 0)) { had = c; continue; }
      if (had != null && (c == null || c.large() >= had.large())) c = had; if (c != null) { left -= c.size; return c; } if (hard == Compiler.LAST) return none(inputs);
    }
  }
  /** The code for all initial states, see `Compiler.first`; null if that takes too long. Only the first way and the last one can make a difference for it. */
  Code first() { Code c = initial(0); if (c == null) c = initial(Compiler.LAST); if (c != null) left -= c.size; return c; }
  private Code initial(int hard) { return once(old, words + 1, hard, (int) Math.max(0, Math.min(Compiler.ROOM, left)), () -> comp.first(tool.getInitStateSpec())); }
  /** Code that leaves everything to TLC. */
  private Code none(int inputs) { Code c = comp.code = code(inputs, 100); c.ask(new Code.Ask("something that can't be compiled")); return c; }
  /** Writes it in one way. Null if that is too long. While that goes on, TLC's evaluator may work something out, and must not begin with code of its own. */
  private Code once(V[] old, int inputs, int hard, int room, Part p) {
    if (writing) throw new IllegalStateException("code inside of other code"); writing = true; try { return one(old, inputs, hard, room, p); } finally { writing = false; }
  }
  private Code one(V[] old, int inputs, int hard, int room, Part p) {
    comp.old = old; comp.shapes = shapes; Code c = comp.code = code(inputs, (int) Math.max(0, Math.min(room, tries))); if ((c.level = leveled) > 0) c.span(leveled, 0, Integer.MAX_VALUE); if (old == this.old) single(c, old); comp.begin(hard); boolean good = false, late = false;
    int looks = comp.looks(); long t = System.nanoTime();
    try { p.write(); Run.slips(); c.close(); good = true; }
    catch (Code.Ask e) { try { c.ask(e); c.close(); good = true; } catch (RuntimeException | StackOverflowError x) { Run.mine(x); } }
    catch (Terms.Full e) { throw e; }
    catch (Code.TooLong e) { late = true; }
    catch (IllegalStateException e) { Run.slip(e, "while code was made"); } // then TLC does what this piece was for
    catch (RuntimeException | StackOverflowError e) { Run.mine(e); } // also what TLC's own classes throw, for a part that TLC may never look at
    if (Run.COUNTS) Run.count("way " + hard + ": " + (late ? "too long, " : "") + c.size + " instructions, " + (comp.looks() - looks) + " looks, " + (System.nanoTime() - t) / 1000 + " us");
    tries -= c.size + c.wasted / 4; return good ? c : late ? null : none(inputs);
  }
  /**
   * A form with one value only: what stands in its word is known, in the state that the code reads first. The word has no bits in a row, so its value comes from the layout there, also for the initial states, which have no state in front of them. If the variable gets another value, the
   * form gets wider, and the code is made again.
   *
   * Ported from blood-tla (https://github.com/BeLazy167/blood-tla), Copyright (c) 2026 BeLazy167, MIT license, see spec/LICENSE-blood-tla: a part of a state without bits is a known value (`read_part`), from src/code.blood.
   */
  private void single(Code c, V[] l) { for (V v : l) single(c, v); }
  private void single(Code c, V v) {
    if (v instanceof V.Int && ((V.Int) v).lo == ((V.Int) v).hi) { c.known(((V.Int) v).r, ((V.Int) v).lo); return; } if (v instanceof V.Place && ((V.Place) v).list.length == 1) { c.known(((V.Place) v).r, 0); return; }
    if (v instanceof V.Fcn) single(c, ((V.Fcn) v).vals); else if (v instanceof V.Set && ((V.Set) v).list.length == 0) for (int r : ((V.Set) v).w) c.known(r, 0);
  }
  /** Why the last run of the interpreter has asked. */
  private String why(Code c) { String s = c.reasons.get(Code.asked); if (!s.startsWith("something that TLC has to do")) return s; s = comp.q.why(terms.no).replace('\n', ' ').replaceAll("[,={}]", ";"); return s.length() > 300 ? s.substring(0, 300) : s; }
  public long right, open, wrong;
  /** Compares the invariants with TLC's. */
  void test(TLCState s, long[] in) {
    if (tests == null) { tests = new Code[invariants.length]; for (int i = 0; i < tests.length; i++) { int j = i; tests[i] = check(old, words + 1, () -> comp.test(invariants[j])); } }
    for (int i = 0; i < tests.length; i++) {
      long[] r = Arrays.copyOf(in, tests[i].regs);
      if (!Code.run(tests[i], r, null, null, terms)) { open++; hit.merge("invariant: " + why(tests[i]), 1L, Long::sum); continue; }
      String t, h = r[0] != 0 ? "true" : "false";
      try { t = String.valueOf(tool.isValid(invariants[i], s)); } catch (RuntimeException e) { t = "an error: " + e.getMessage(); }
      if (t.equals(h)) right++; else { wrong++; if (first == null) first = "invariant " + tool.getInvNames()[i] + " in\n" + s + "\nTLC " + t + ", here " + h; }
    }
  }
  public long printed, unprinted; private final Map<V[], Print> prints = new IdentityHashMap<>();
  /** Compares the fingerprint made from the words of a next state with TLC's. */
  private String prints(TLCState n, V[] state, long[] r, int k) {
    if (!prints.containsKey(state)) { Print p; try { p = new Print(state); } catch (Code.Ask x) { p = null; } prints.put(state, p); }
    Print p = prints.get(state);
    if (p == null) { unprinted++; return null; }
    List<Integer> l = new ArrayList<>(); for (V v : state) V2.registers(v, l);
    long[] w = new long[l.size() + 1]; for (int i = 0; i < l.size(); i++) w[i + 1] = r[l.get(i)];
    String a, b; try { long f = tlc2.util.FP64.New(); for (int j = 0; j < shapes.length; j++) f = value(n, j).fingerPrint(f); a = String.valueOf(f); } catch (RuntimeException x) { a = "an error"; }
    try { b = String.valueOf(p.of(w, 1, kept)); } catch (RuntimeException x) { b = "an error"; }
    printed++;
    return a.equals(b) ? null : "fingerprint of next state " + (k + 1) + ": TLC " + a + ", here " + b;
  }
  public long fitted, unfitted; private final Map<V[], Fit> fits = new IdentityHashMap<>();
  /** Compares the row made from the words of a next state with the one made from TLC's values. */
  private String fits(TLCState n, V[] state, long[] r, int k) {
    if (!fits.containsKey(state)) fits.put(state, Fit.of(state, shapes, kept));
    Fit f = fits.get(state); if (f == null) { unfitted++; return null; }
    List<Integer> l = new ArrayList<>(); for (V v : state) V2.registers(v, l);
    long[] w = new long[l.size() + 1], a = new long[words + 1], b = new long[words + 1]; for (int i = 0; i < l.size(); i++) w[i + 1] = r[l.get(i)];
    int[] at = {1}; boolean x = true;
    try { for (int i = 0; i < shapes.length && x; i++) x = shapes[i].write(value(n, i), a, at, kept); } catch (Code.Ask u) { return null; }
    boolean y = f.of(w, 1, b, 1); if (f.words != words) return "row of next state " + (k + 1) + " has " + f.words + " words instead of " + words;
    if (y) fitted++; else unfitted++;
    return x == y && (!x || Arrays.equals(a, b)) ? null : "row of next state " + (k + 1) + ": by TLC's values " + (x ? Arrays.toString(a) : "none") + ", here " + (y ? Arrays.toString(b) : "none");
  }
  /** Compares the next states of all actions for one state. */
  public void check(TLCState s) {
    if (codes == null) compile();
    states++; level = s.getLevel();
    long[] in = new long[words + 1]; int[] at = {1}; kept.clear();
    for (int i = 0; i < shapes.length; i++) if (!shapes[i].write(given(s, i), in, at, kept)) { late++; return; }
    test(s, in);
    for (int i = 0; i < actions.length; i++) {
      List<V[]> out = new ArrayList<>(); List<long[]> regs = new ArrayList<>();
      long[] r = inputs(i, in);
      if (!Code.run(codes[i], r, out, regs, terms)) { asked++; hit.merge(why(codes[i]), 1L, Long::sum); continue; }
      StateVec t; String bad = null;
      try { t = tool.getNextStates(actions[i], s); } catch (RuntimeException e) { t = null; bad = "TLC fails: " + e.getMessage(); }
      if (t != null) {
        if (t.size() != out.size()) bad = t.size() + " next states in TLC, " + out.size() + " here";
        else for (int k = 0; k < out.size() && bad == null; k++) { TLCState n = t.elementAt(k); for (int j = 0; j < shapes.length; j++) { Value x = value(n, j), y = V2.build(out.get(k)[j], regs.get(k), kept); boolean f = print(x).equals(print(y)); String p = f && states > 60 ? "" : x.toString(), q = f && states > 60 ? "" : y.toString(); if (!f || !p.equals(q)) { bad = "next state " + (k + 1) + ", " + s.getVars()[j].getName() + ": " + p + " in TLC, " + q + " here"; break; } } }
      }
      if (bad == null && t != null) for (int k = 0; k < out.size() && bad == null; k++) { bad = prints(t.elementAt(k), out.get(k), regs.get(k), k); if (bad == null) bad = fits(t.elementAt(k), out.get(k), regs.get(k), k); }
      if (bad == null) same++; else { other++; if (first == null) first = "action " + (i + 1) + " " + actions[i].getLocation() + " from\n" + s + "\n" + bad; }
    }
  }
}
