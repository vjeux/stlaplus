package stla.spec;

import java.util.*;
import java.util.function.*;
import tla2sany.semantic.*;
import tlc2.tool.*;
import tlc2.tool.impl.QuietTool;
import tlc2.tool.impl.Tool;
import tlc2.util.Context;
import tlc2.value.*;
import tlc2.value.impl.*;
import util.UniqueString;

/**
 * Turns the actions of a specification into {@link Code}. Each method follows the one of `Tool` with the same task, in the same order. Where there is no fast code, TLC works something out once
 * for its inputs ({@link Questions}): an operator for its operands, or a whole expression for all that it reads. Where TLC would report an error, or something else happens, the code asks.
 *
 * The design follows blood-tla (https://github.com/BeLazy167/blood-tla), Copyright (c) 2026 BeLazy167, MIT license, see spec/LICENSE-blood-tla: an expression is walked with a description in place of each value, sets are bits over a list, and what has no code of its own is worked out once by the evaluator and remembered by what it reads.
 */
final class Compiler implements ToolGlobals {
  /** Names of a scope: descriptions, operators with their scope, and expressions that are worked out where they are used. */
  static final class Scope {
    static final Scope Empty = new Scope(null, null, null);
    final SymbolNode name; final Object value; final Scope next;
    /** Which names stand in this piece of the list, by some bits of their numbers, and where the next piece begins: an operator that uses itself makes the list long, and most names that somebody looks for are not in it. */
    private final long some; private final Scope far; private final int n; /** The same for the whole list. */ final long all;
    Scope(SymbolNode name, Object value, Scope next) {
      this.name = name; this.value = value; this.next = next; long b = name == null ? 0 : bit(name); boolean first = next == null || next.n == 0 || next.n == 16;
      some = first ? b : b | next.some; far = first ? next : next.far; n = next == null ? 0 : first ? 1 : next.n + 1; all = next == null ? 0 : b | next.all;
    }
    static long bit(SymbolNode s) { return 1L << (int) (s.getUid() * 0x9e3779b97f4a7c15L >>> 58); }
    Scope cons(SymbolNode n, Object v) { return new Scope(n, v, this); }
    Object lookup(SymbolNode n) { return lookup(n, bit(n)); }
    Object lookup(SymbolNode n, long b) { if ((all & b) == 0) return null; for (Scope s = this; s != Empty; ) { if ((s.some & b) == 0) { s = s.far; continue; } if (s.name == n) return s.value; s = s.next; } return null; }
    /** The same, but not beyond the innermost ENABLED, which stands in the list without a name. */
    Object near(SymbolNode n) { for (Scope s = this; s != Empty && s.name != null; s = s.next) if (s.name == n) return s.value; return null; }
    /** The innermost ENABLED, or the end of the list. */
    Scope base() { Scope s = this; while (s != Empty && s.name != null) s = s.next; return s; }
  }
  /** An argument or definition that TLC works out when it is needed. */
  static final class Lazy {
    final SemanticNode expr; final Scope scope; Lazy(SemanticNode e, Scope s, boolean keeps) { expr = e; scope = s; this.keeps = keeps; }
    /** Whether TLC keeps its value for the next one who asks: that of an argument of an operator. A name of a LET has no `LazyValue` in an action, and what an instance puts in place of a name is not kept. See `use`. */
    final boolean keeps; private boolean asked, walked; private byte several;
    /** The value that it had last, and where that is there: in the code `in`, in what is written into `list`, for the states `s0` and `s1`. */
    private V value; private Code in; private int list; private V[] s0, s1; /** What all variables had in the next state then. */ private V[] all;
    /** Those that it had before for other states: something that is asked for x and for x' in turns is worked out once for each of the two. At most four. */
    private Had had;
    /** Whether it looks at the next state, if somebody has asked already. `kept`: TLC may have applied a function that is made here, and then keeps it without a list of its values. That is certain where `keptIn` and `keptAt` say so. `lam`: `value` was made in that way. */
    private Boolean steps; boolean kept, always, fresh; private boolean lam, listless; private Code keptIn; private int keptAt; /** What the variables had in the next state then: with other values TLC works it out again. */ private V[] keptFor;
    /** Whether TLC has one object for it as long as it runs, which keeps the last value. */ boolean stands;
    /** What it needs, and whether all of that was known when somebody asked last, for these states. */
    private Needs needs; private byte makes, settled; private boolean fixed; private V[] f0, f1; private int fat;
    /** What {@link Guess} knows of it. */ Object note;
  }
  private static final class Had { final V value; final Code in; final int list; final V[] s0, s1; final boolean lam; final Had next; Had(Had h, Had n) { value = h.value; in = h.in; list = h.list; s0 = h.s0; s1 = h.s1; lam = h.lam; next = n; } Had(Lazy z, Had n) { value = z.value; in = z.in; list = z.list; s0 = z.s0; s1 = z.s1; lam = z.lam; next = n; } }
  /** The names that an expression needs: those that are bound where it stands, and variables; and in which states. */
  static final class Needs { Scope[] bound; int[] at; SymbolNode[] vars; int[] in; /** Whether ENABLED is in it, or in an operator that a name of it stands for: see `again`. */ boolean enables; }
  /** What is left of the conjunction: TLC's list of actions. */
  static final class Rest { final SemanticNode pred; final Scope scope; final Rest next; final int kind; Rest(SemanticNode p, Scope s, Rest n, int k) { pred = p; scope = s; next = n; kind = k; } }
  static final int PRED = 0, UNCHANGED = 1, CHANGED = 2;

  final Tool tool; final QuietTool quiet; final int id; final Terms terms; final Forms forms; final Questions q;
  /** Steps that constants may take for one piece of code, and one of them. More is left for the time when it is needed. */
  /**
   * So many steps a constant may take now. For few initial states it is not worth more, because the code runs only once: what takes longer is asked for there, also once. The number is the one of blood-tla (`PATIENCE` in src/link.blood).
   */
  int may() { return initial && !many ? Math.min(steps, FEW_STEPS) : steps; } private static final int FEW_STEPS = Integer.getInteger("stla.compile.few", 20000);
  int steps; static final int STEPS = (int) Math.min(300000, Runtime.getRuntime().maxMemory() / 500);
  Code code;
  V[] old;
  /** The forms of the variables in a row. */
  Shape[] shapes;
  int deep;
  /** How many expressions may be looked at for one piece of code: something that uses itself can go on for ever without writing anything. */
  private final Code.Effort effort = new Code.Effort(); static final int WORK = 400000;
  /** Names that the code compares with. */
  private final Kept kept;
  private final Map<LazyValue, Lazy> lazies = new IdentityHashMap<>();
  /**
   * TLC's EvalControl.KeepLazy: while the function of f[x] is worked out, a function that is made anywhere in there is not listed, so what fails for other arguments does not come. It stays like that
   * also in a state, where some errors tell what kind of value it is. `made`: how many functions were made that way.
   */
  private boolean keep; private int made;
  /** Whether this is a constraint, an implied action or an invariant: its only result is true or false. */
  boolean test;
  /**
   * How the code is written. 0: each member of a set has a copy of what is done with it, because it is known there; if the copies get long, one of them stands in a loop. When all of it gets too long, it is written once more. 1: in an action
   * such a loop is there much earlier. 2: definitions that search for their value are remembered, too, and not written out. What is too long then is left to TLC, or written with more loops, see `LAST`.
   *
   * Ported from blood-tla (https://github.com/BeLazy167/blood-tla), Copyright (c) 2026 BeLazy167, MIT license, see spec/LICENSE-blood-tla: `LOOPING`, `SHARING` and the limits here, from src/code.blood.
   */
  static final int HARD = 2; private int hard;
  /** Only if the last of these ways has left something to TLC, because there was no more room: the same, but in a condition there is a loop as soon as there is one in an action. Three names with 60 members each would need 216,000 copies. */ static final int LAST = 3;
  /** Instructions of all actions together, or of one other piece of code. */ static final int ROOM = 120000;
  /** Instructions of the copies for the members of one set in an action. `-Dstla.compile.copied=N`, for tests: 0 for loops wherever there can be one. */ static final int COPIED = Integer.getInteger("stla.compile.copied", 3000);
  /** The same in a condition, where copies are worth more. `-Dstla.compile.spread=N`, for tests. */ private static final int SPREAD = Integer.getInteger("stla.compile.spread", 12000); private int spread() { return hard == LAST ? COPIED : SPREAD; }
  /** Instructions for a quantifier that are done without looking whether the first members decide. */ private static final int FOR_ALL = 40;
  /** Members of a list that each have a copy; and numbers of a range whose ends are only known later. */ private static final int LISTED = 256, NUMBERS = 16;
  /** Expressions that are looked at to write out a call of something that uses itself. */ private static final int WRITTEN_OUT = 30000;
  Compiler(Tool tool, Kept kept, Terms terms, Forms forms) {
    this.tool = tool; this.kept = kept; this.terms = terms; this.forms = forms; this.quiet = new QuietTool(tool); this.id = tool.getId(); rings = new Rings(tool); q = new Questions(terms, quiet, kept);
    tops();
    // Whether operators in Java go through sets as TLC holds them has to be known before the first question.
    boolean seen = false; try {
      // What TLC also asks about a state outside of the constraints comes first: nobody looks at a definition twice. The actions have the expression for a value of the next state, and not its number.
      for (ExprNode e : tool.getModelConstraints()) uses(e); for (ExprNode e : tool.getActionConstraints()) uses(e); for (Action a : tool.getInvariants()) reaches(a); for (Action a : tool.getImpliedActions()) reaches(a); for (Action a : tool.getImpliedInits()) reaches(a); seen = q.folds;
      for (Action a : tool.getActions()) reaches(a); if (tool.getViewSpec() != null) uses(tool.getViewSpec());
      // The initial predicate has tests, too, and so have temporal properties.
      boolean f = q.folds; for (Action a : tool.getTemporals()) reaches(a); for (Action a : tool.getImpliedTemporals()) reaches(a); for (int i = 0; i < tool.getInitStateSpec().size(); i++) reaches(tool.getInitStateSpec().elementAt(i)); q.folds = f;
      ahead();
    } catch (RuntimeException | StackOverflowError e) { Run.mine(e); seen = q.folds = q.finite = true; ahead = true; uses.clear(); } finally { ready = true; }
    boolean outside = tool.getModelConstraints().length + tool.getActionConstraints().length > 0; raw = outside && seen; early = outside || Keys.symmetric(tool); Written w = q.odd || q.finite ? new Written(tool) : null; written = q.odd ? w : null; boolean all = q.finite && w.knows(); for (ExprOrOpArgNode[] x : finites) all &= w.looked(x); if (all) { known_ = w; q.finite = w.sees; } lists = !q.finite && !q.strange && (written == null || !written.early) && Exact.always(tool) && tlc2.TLCGlobals.expand && tool.getViewSpec() == null;
  }
  /**
   * TLC keeps a function as it was written if its domain has no list, such as S \\X T, also in a state. For the fingerprint it works out all of its values and keeps them beside it. From then on it does the same with it as with any other function, but for these things:
   * `IsFiniteSet` fails and `IsInjective` sorts the values, the text of an error says what kind of function it is, and `-terse` prints it as it was written. An operator that the user has written in Java can tell, too. With a VIEW, TLC may never work out its values. For the text, `Exact` makes an error again with states that TLC has made; it does not if the specification prints, say, or with `-continue`. If there is none of that, a row has
   * such a function like any other one.
   */
  final boolean lists;
  private void reaches(Action a) { uses(a.pred); for (Context c = a.con; !c.isEmpty(); c = c.next()) if (c.getValue() instanceof LazyValue) uses(((LazyValue) c.getValue()).expr); else if (c.getValue() instanceof OpDefNode && c.getValue() != c.getName()) passes((OpDefNode) c.getValue()); else if (QuietTool.folds(c.getValue())) q.folds = true; else if (QuietTool.finite(c.getValue())) q.finite = true; else q.strange |= QuietTool.strange(c.getValue()); }

  /**
   * TLC keeps the value of an argument when somebody has asked for it. If the argument then stands as a part of an action, that value is one way (`LazyValue.getCachedValue` in `Tool.getNextStates`, and the same in `getInitStates`). As long as there is
   * none, TLC goes through the expression of the argument, and makes a next state for each way in which it is true. It also counts what TLC has done behind this place, for the way before. So where an argument that can have several ways is used in both
   * manners, TLC does all of it: the second one of the two asks, and nobody comes through both without it.
   */
  void use(Lazy z, boolean walks) {
    if (!z.keeps) return; if (walks) z.walked = true; else z.asked = true; if (z.walked && z.asked && several(z)) throw ask("an argument that is a part of the action and a value, too", true);
  }
  private boolean several(Lazy z) { if (z.several == 0) { boolean one; try { one = once(z.expr, z.scope, 0) && !turned; } catch (Code.Ask x) { one = false; } z.several = (byte) (one ? 2 : 1); } return z.several == 1; }

  /** The value of a name. As in TLC it is worked out where it is used first, and what uses it later gets the same registers, as long as it is written behind that place. */
  V lazy(Lazy z, V[] s0, V[] s1, int want) {
    // TLC takes the last value of a name again for a state with the same values, and that can be of another level: for a name that it has as long as it runs, or in a step that changes nothing, for l' after l.
    use(z, false); if (gets && (z.stands || then != null && s0 == then) && uses(z.expr).gets) throw ask("the level in a name that TLC keeps", true);
    boolean may = stays(z, s0, s1), stays = may && same(z, s1); V[] all = s1; if (s1 != null && !steps(z)) s1 = null;
    if (z.value != null && z.in == code && z.s0 == s0 && z.s1 == s1 && code.there(z.list)) { if (z.lam ? keep || stays : !keep || !shows(z, z.value, s0, all)) return given(z.value, z.lam); if (z.lam && !inside() && !z.fresh) throw ask(UNSURE); }
    // Where it can make a function that TLC keeps without its values, more than the last value counts, see `kept`. In a test nobody sees that.
    if (z.had != null && (inside() || !makes(z))) for (Had h = z.had; h != null; h = h.next) if (h.in == code && h.s0 == s0 && h.s1 == s1 && code.there(h.list) && (h.lam ? keep || stays : !keep || !odd(z) || !empty(h.value))) return given(h.value, h.lam);
    boolean sure = z.kept && stays && surely(z); if (z.kept && !keep && !sure && !inside() && !z.fresh && makes(z)) throw ask(UNSURE);
    boolean k = keep; keep |= sure; int m = made; boolean lam; V r; try { r = eval(z.expr, z.scope, s0, s1, want); lam = keep && made != m; if (lam && !sure) { z.kept = true; if (may && !(stays && surely(z))) { z.keptIn = code; z.keptAt = code.list; z.keptFor = all; } } } finally { keep = k; }
    // An empty function of several arguments is no sequence as long as TLC keeps it as it was written, see `all`, and that can be so here. That is the one thing that a test can see of it besides those in `Questions.finite` and `domains`.
    if (z.kept && !keep && !sure && !z.fresh && odd(z) && empty(r)) throw ask(UNSURE);
    // Also a value that is known only counts from here on. What it was made of can have been worked out here for the first time, with a test that TLC fails at: elsewhere, somebody has to make that test, too.
    if (z.value != null && z.in == code && (z.s0 != s0 || z.s1 != s1)) { Had h = null; int n = 0; for (Had x = z.had; x != null && n < 3; x = x.next) if (x.in == code && (x.s0 != z.s0 || x.s1 != z.s1) && code.there(x.list)) { h = new Had(x, h); n++; } z.had = new Had(z, h); }
    z.value = r; z.lam = lam; z.in = code; z.s0 = s0; z.s1 = s1; z.all = all; z.list = code.list; return r;
  }
  /** Whether there can be an empty function in a value. */
  private static boolean empty(V v) {
    if (v instanceof V.Known) return empty(((V.Known) v).v); if (v instanceof V.Place) { for (Value x : ((V.Place) v).list) if (empty(x)) return true; return false; } if (v instanceof V.Int || v instanceof V.Bool || v instanceof V.Str || v instanceof V.Mod || v instanceof V.Range) return false;
    if (v instanceof V.Fcn) { V[] l = ((V.Fcn) v).vals; for (V x : l) if (empty(x)) return true; return l.length == 0; } if (v instanceof V.Set) { for (Value x : ((V.Set) v).list) if (empty(x)) return true; return false; } return true;
  }
  private static boolean empty(Value v) {
    if (v instanceof FunctionValue && ((FunctionValue) v).getDomain() instanceof Enumerable && none(((FunctionValue) v).getDomain())) return true; if (v instanceof IntervalValue || v instanceof SetEnumValue && v.size() == 0) return false; Value[] l = v instanceof TupleValue ? ((TupleValue) v).elems : v instanceof RecordValue ? ((RecordValue) v).values : v instanceof FcnRcdValue ? ((FcnRcdValue) v).values : v instanceof SetEnumValue ? ((SetEnumValue) v).elems.toArray() : null;
    if (l == null) return Shape.atom(v) == 0; for (Value x : l) if (empty(x)) return true; return false;
  }
  /**
   * Whether somebody can see that this value was listed, although TLC may work it out again here, and then has a function in it as it was written. It works a name of a LET in an action out again each time, and an argument as soon as a variable has
   * another value in the next state (`TLCState.isSubset`). Where the function of f[x] is worked out, a new one has no list. That shows if it has no arguments but several names for them, see `all`, and for `Questions.finite`.
   */
  private boolean shows(Lazy z, V v, V[] s0, V[] all) { return makes(z) && (!inside() || odd(z) && empty(v)) && !(stays(z, s0, all) && had(z, all)); }
  private static boolean had(Lazy z, V[] s1) { if (z.all == null) return true; if (s1 == null) return false; for (int i = 0; i < z.all.length; i++) if (z.all[i] != null && z.all[i] != s1[i]) return false; return true; }
  /** For a question: whether nobody knows if TLC has this value with a list or works it out again. */
  boolean doubt(Lazy z, V[] s0, V[] s1) { V[] n = s1 != null && !steps(z) ? null : s1; return !z.fresh && z.value != null && !z.lam && z.in == code && z.s0 == s0 && z.s1 == n && shows(z, z.value, s0, s1); }
  /** A value that is there already. If a function in it has no list, that counts for whoever asks as if it was made there: a name that only stands for another one is kept like that one. */
  private V given(V v, boolean lam) { if (lam && keep) made++; return v; }
  /**
   * Whether nobody can see here if TLC has kept a function or has a list of its values. A test is only true or false, so no function gets out of it, and only IsFiniteSet and IsInjective ask for the kind. An error in one of the values
   * can come or not: so the code works out all of them where TLC may have done that, and asks if one fails. The same holds in an action if a row has such a function like any other one, see `lists`.
   */
  boolean inside() { return (test || lists) && !q.finite; }
  private static final String UNSURE = "a function that TLC may keep without its values";
  /** Whether TLC remembers the value of a name that it has worked out here. Without a next state (in x', ENABLED) it does not, nor for what an instance puts in the place of a name in an action. */
  private boolean stays(Lazy z, V[] s0, V[] s1) { return !z.fresh && apart == 0 && (s1 != null || test && s0 == old); }
  private int apart;
  private boolean surely(Lazy z) { return z.always || z.keptIn == code && code.there(z.keptAt); }
  /** Whether TLC has kept it for certain, at this place. */
  boolean surely(Lazy z, V[] s0, V[] s1) { return z.kept && stays(z, s0, s1) && same(z, s1) && surely(z); }
  /** Whether each variable that had a value in the next state when TLC kept it certainly still has that one (`TLCState.isSubset`). If not, nobody knows if TLC works it out again. */
  private static boolean same(Lazy z, V[] s1) { if (z.keptIn == null || z.keptFor == null) return true; if (s1 == null) return false; for (int i = 0; i < z.keptFor.length; i++) if (z.keptFor[i] != null && z.keptFor[i] != s1[i]) return false; return true; }
  /** The evaluator or a function of code may have looked at it first, and may have applied it: nobody here sees that. */
  void touched(Lazy z, V[] s0, V[] s1) { if (z.kept || !makes(z)) return; V[] n = s1 != null && !steps(z) ? null : s1; if (z.value != null && !z.lam && stays(z, s0, s1) && z.in == code && z.s0 == s0 && z.s1 == n && code.there(z.list)) return; z.kept = true; }
  /** The same where its value is there already, but TLC works it out later. */
  void passed(Lazy z) { if (!z.kept && makes(z)) { z.kept = true; z.value = null; z.had = null; } }
  boolean unsure(Lazy z, V[] s0, V[] s1) { return unsure(z, s0, s1, false); }
  /** `other`: whether it is somewhere else in the same question already, see `touched`. */
  boolean unsure(Lazy z, V[] s0, V[] s1, boolean other) { return (z.kept || other) && !z.fresh && !surely(z, s0, s1) && makes(z); }

  /** The value of a name if it has been worked out before this place, and TLC would list it; else null. */
  V have(Lazy z, V[] s0, V[] s1) { V[] all = s1; if (s1 != null && !steps(z)) s1 = null; return z.value != null && !z.lam && z.in == code && z.s0 == s0 && z.s1 == s1 && code.there(z.list) && plain(z.value) && !shows(z, z.value, s0, all) ? z.value : null; }

  // ---------------------------------------------------------------- what an expression reads

  /** In which state a name is looked at: the one in which the expression stands, the next one, or none that is known here. */
  static final int NOW = 1, THEN = 2, NONE = 4;
  /** The names that an expression needs from outside, with all that they stand for in TLC, and in which states. */
  static final class Uses {
    final Map<SymbolNode, Integer> names = new LinkedHashMap<>(); boolean strange; /** Whether a function is made in it. */ boolean makes; /** Whether ENABLED is in it: there TLC works names out once more, and remembers what it finds then. */ boolean enables;
    /** In which states definitions are looked at that stand in no scope, all of them together: see `outer`. */ int others; /** Whether TLCGet is in it. */ boolean gets;
    /** Whether it asks for the next state itself. A prime around that leads to a state that TLC doesn't have: SANY refuses x'', but it can't see it if the configuration puts a definition with a prime in place of one without. Then TLC fails for everything that keeps a state, such as a function, also if nobody asks that state for anything. So all of that is strange. */ boolean primes;
    boolean put(SymbolNode n, int at) { Integer o = names.get(n); if (o != null && (o | at) == o) return false; names.put(n, o == null ? at : o | at); return true; }
    void add(Uses u, int at) { primes |= u.primes; gets |= u.gets; strange |= u.strange; makes |= u.makes; enables |= u.enables; others |= in(at, u.others); for (Map.Entry<SymbolNode, Integer> x : u.names.entrySet()) put(x.getKey(), in(at, x.getValue())); }
    boolean same(Uses u) { return primes == u.primes && gets == u.gets && strange == u.strange && makes == u.makes && enables == u.enables && others == u.others && names.equals(u.names); }
  }
  /** Where something is looked at that stands in an expression which is looked at in `at`. */
  static int in(int at, int b) { return ((at & NOW) != 0 ? b : 0) | ((at & THEN) != 0 ? ((b & NOW) != 0 ? THEN : 0) | ((b & ~NOW) != 0 ? NONE : 0) : 0) | ((at & NONE) != 0 ? NONE : 0); }
  static boolean add(Map<SymbolNode, Integer> need, Uses u, int at) {
    if (u.strange) throw ask("something that TLC has to do", true); boolean more = false;
    for (Map.Entry<SymbolNode, Integer> x : u.names.entrySet()) { int b = in(at, x.getValue()); Integer o = need.get(x.getKey()); if (o == null || (o | b) != o) { need.put(x.getKey(), o == null ? b : o | b); more = true; } }
    return more;
  }
  /**
   * The definitions of the modules themselves. Only arguments, bound names, names of a LET and what an instance puts in place of a constant or variable can stand in a scope. A definition of a module never does, so there is nothing to say of its name if it is an operator: what counts is what
   * its body needs. A specification can have thousands of them that all use each other, and then each of them would need all others.
   */
  private final Set<SymbolNode> outer = Collections.newSetFromMap(new IdentityHashMap<>());
  private void tops() { for (tla2sany.semantic.ModuleNode m : tool.getSpecProcessor().getSpecObj().getExternalModuleTable().getModuleNodes()) Collections.addAll(outer, m.getOpDefs()); }
  private final Map<SemanticNode, Uses> uses = new IdentityHashMap<>();
  /** What is known of definitions while others are looked at that use them, and those that were seen in this round. */
  private Map<SemanticNode, Uses> parts; private Set<SemanticNode> seen; private boolean grown;
  Uses uses(SemanticNode e) {
    Uses u = uses.get(e); if (u != null) return u; if (parts != null) return look(e);
    parts = new IdentityHashMap<>();
    try { do { grown = false; seen = Collections.newSetFromMap(new IdentityHashMap<>()); u = look(e); } while (grown); uses.putAll(parts); uses.put(e, u); return u; } finally { parts = null; seen = null; }
  }
  private Uses look(SemanticNode e) { Uses u = new Uses(); look(e, NOW, u); return u; }
  /** The same for an expression some of whose parts have a value already. */
  Uses uses(OpApplNode e, SemanticNode[] nodes) { Uses u = uses(e); if (nodes == null) return u; skip = nodes; try { return look(e); } finally { skip = null; } }
  private SemanticNode[] skip;
  /** The same for the body of a definition. */
  private Uses body(SemanticNode b) {
    Uses u = uses.get(b); if (u != null) return u; if (parts == null) return uses(b); u = parts.get(b); if (!seen.add(b)) return u == null ? new Uses() : u;
    if (u == null) parts.put(b, u = new Uses()); Uses n = look(b); if (!n.same(u)) { grown = true; parts.put(b, n); } return n;
  }
  /** What a definition needs besides its arguments. */
  Uses uses(OpDefNode d) { Uses u = new Uses(); u.add(uses(d.getBody()), NOW); for (FormalParamNode p : d.getParams()) u.names.remove(p); return u; }
  private void look(SemanticNode e, int at, Uses u) {
    if (e == null) return; if (skip != null) for (SemanticNode x : skip) if (x == e) return;
    switch (e.getKind()) {
      case ASTConstants.OpApplKind: look((OpApplNode) e, at, u); return;
      case ASTConstants.LetInKind: { Uses n = new Uses(); look(((LetInNode) e).getBody(), NOW, n); for (OpDefNode d : ((LetInNode) e).getLets()) n.names.remove(d); u.add(n, at); return; }
      case ASTConstants.SubstInKind: { Uses n = new Uses(); look(((SubstInNode) e).getBody(), NOW, n); for (Subst s : ((SubstInNode) e).getSubsts()) { Integer b = n.names.remove(s.getOp()); if (b != null) argument(s.getExpr(), in(at, b), u); } u.add(n, at); return; }
      case ASTConstants.LabelKind: look(((LabelNode) e).getBody(), at, u); return;
      case ASTConstants.OpArgKind: argument((OpArgNode) e, at, u); return;
      case ASTConstants.AtNodeKind: u.put(EXCEPT_AT, at); return;
      case ASTConstants.NumeralKind: case ASTConstants.DecimalKind: case ASTConstants.StringKind: return;
      default: u.strange = true;
    }
  }
  private void argument(ExprOrOpArgNode a, int at, Uses u) { if (at == 0) return; if (a instanceof OpArgNode) name(((OpArgNode) a).getOp(), null, at, u); else { Uses n = new Uses(); look(a, NOW, n); u.strange |= n.primes && (at & ~NOW) != 0; u.add(n, at); } }
  /**
   * Whether an operator that is passed on looks at one of its arguments in another state than the one that it is used in, as in `Apply(LAMBDA x : x', v)`. Whoever calls it only knows its name. Mostly none does, and then what it gets is looked at where it stands: so ENABLED, where nothing is known of the next state,
   * can ask for `Apply(Op, v)`. What each of them does is found with the assumption that none of the others does that; if all of them agree with it, it holds.
   */
  private boolean ahead; /** Those that are passed on somewhere, and whether all of them are known. */ private final Set<OpDefNode> passed = Collections.newSetFromMap(new IdentityHashMap<>()); private boolean ready;
  private void ahead() { Set<OpDefNode> seen = Collections.newSetFromMap(new IdentityHashMap<>()); for (boolean more = true; more && !ahead; ) { more = false; for (OpDefNode d : new ArrayList<>(passed)) if (seen.add(d)) { more = true; ahead |= ahead(d); } } if (ahead) uses.clear(); }
  private boolean ahead(OpDefNode d) { int op = BuiltInOPs.getOpCode(d.getName()); if (op != 0) return op == OPCODE_prime || op == OPCODE_unchanged || op == OPCODE_enabled || op == OPCODE_sa || op == OPCODE_aa || op >= OPCODE_cdot; Uses u = uses(d.getBody()); if (u.strange) return true; for (FormalParamNode p : d.getParams()) { Integer b = u.names.get(p); if (b != null && b != NOW) return true; } return false; }
  /** False if it comes too late: somebody could have counted on it that there is none of its kind. */
  private boolean passes(OpDefNode d) { return passed.contains(d) || !ready && passed.add(d) || ahead; }
  /** A name with its arguments; null if it is only passed on. Answers which operator of TLA+ it is, or 0. */
  private int name(SymbolNode n, ExprOrOpArgNode[] args, int at, Uses u) {
    if (n.getKind() == ASTConstants.VariableDeclKind) { u.put(n, at); return 0; }
    Object v = tool.lookup(n, Context.Empty, false); if (v instanceof OpDefNode && outer.contains(n)) u.others |= at; else u.put(n, at);
    if (v instanceof LazyValue || args == null && v instanceof OpDefNode && !passes((OpDefNode) v) || !(v instanceof Value || v instanceof OpDefNode || v instanceof OpDeclNode || v instanceof FormalParamNode)) { u.strange = true; return 0; } // or the name of a theorem, whose formula nobody has looked at
    if (v instanceof OpDefNode) {
      OpDefNode d = (OpDefNode) v; int op = BuiltInOPs.getOpCode(d.getName()); if (op != 0) return op;
      Uses b = body(d.getBody()); u.gets |= b.gets; u.primes |= b.primes; u.strange |= b.strange || b.primes && (at & ~NOW) != 0; u.makes |= b.makes; u.enables |= b.enables; u.others |= in(at, b.others); FormalParamNode[] p = d.getParams();
      for (Map.Entry<SymbolNode, Integer> x : new ArrayList<>(b.names.entrySet())) { int i = 0; while (i < p.length && p[i] != x.getKey()) i++; if (i == p.length) u.put(x.getKey(), in(at, x.getValue())); else if (args != null) argument(args[i], in(at, x.getValue()), u); }
      return 0;
    }
    if (QuietTool.gets(v)) gets = u.gets = true; if (QuietTool.folds(v)) q.folds = true; if (QuietTool.finite(v)) { if (known_ == null) finites.add(args); if (known_ == null || !known_.looked(args)) q.finite = true; } q.strange |= QuietTool.strange(v); q.odd = q.odd || v instanceof Value && !(v instanceof OpValue) && kept((Value) v);
    // An operator that is bound to a name can look at its arguments in both states, see `ahead`.
    if (args != null) for (ExprOrOpArgNode a : args) argument(a, v == n && ahead ? in(at, NOW | THEN) : at, u);
    return 0;
  }
  /** The same for what stands in ENABLED. */
  private static int tried(int at, int b) { return ((b & NOW) != 0 ? at : 0) | ((b & ~NOW) != 0 ? NONE : 0); }
  private void look(OpApplNode a, int at, Uses u) {
    ExprOrOpArgNode[] args = a.getArgs(); int op = BuiltInOPs.getOpCode(a.getOperator().getName()); if (op == 0) { op = name(a.getOperator(), args, at, u); if (op == 0) return; }
    switch (op) {
      case OPCODE_prime: argument(args[0], in(at, THEN), u); u.primes = true; return;
      case OPCODE_unchanged: argument(args[0], in(at, NOW | THEN), u); u.primes = true; return;
      case OPCODE_sa: case OPCODE_aa: look(args[0], at, u); argument(args[1], in(at, NOW | THEN), u); u.primes = true; return;
      case OPCODE_enabled: { u.enables = true; Uses n = new Uses(); look(args[0], NOW, n); u.gets |= n.gets; u.strange |= n.strange; u.makes |= n.makes; u.others |= tried(at, n.others); for (Map.Entry<SymbolNode, Integer> x : n.names.entrySet()) u.put(x.getKey(), tried(at, x.getValue())); return; }
      case OPCODE_exc: {
        look(args[0], at, u);
        for (int i = 1; i < args.length; i++) { ExprOrOpArgNode[] p = ((OpApplNode) args[i]).getArgs(); look(p[0], at, u); Uses n = new Uses(); look(p[1], NOW, n); n.names.remove(EXCEPT_AT); u.add(n, at); }
        return;
      }
      case OPCODE_cdot: u.strange = true; return;
      default: {
        if (op > OPCODE_cdot) { u.strange = true; for (ExprOrOpArgNode x : args) if (x != null) look(x, NOW, new Uses()); return; } // nobody does this here, but what stands in it says how TLC has the values
        if (op == OPCODE_fc || op == OPCODE_nrfs || op == OPCODE_rfs) { u.makes = true; q.odd = q.odd || odd(a); }
        ExprNode[] b = a.getBdedQuantBounds(); if ((b == null || b.length == 0) && a.getUnbdedQuantSymbols() == null) { for (ExprOrOpArgNode x : args) look(x, at, u); return; }
        if (b != null) for (ExprNode x : b) look(x, at, u);
        Uses n = new Uses(); for (ExprOrOpArgNode x : args) look(x, NOW, n);
        if (a.getBdedQuantSymbolLists() != null) for (FormalParamNode[] l : a.getBdedQuantSymbolLists()) for (FormalParamNode x : l) n.names.remove(x);
        if (a.getUnbdedQuantSymbols() != null) for (FormalParamNode x : a.getUnbdedQuantSymbols()) n.names.remove(x);
        u.add(n, at);
      }
    }
  }
  /** Whether there is a function in a constant that TLC keeps as it was written. */
  private static boolean kept(Value v) { if (plain(v)) return false; if (v instanceof FcnLambdaValue) return true; for (Value x : v instanceof SetEnumValue ? ((SetEnumValue) v).elems.toArray() : v instanceof FcnRcdValue ? ((FcnRcdValue) v).values : tlc2.value.impl.Filled.parts(v)) if (kept(x)) return true; return false; }
  /** Whether a function has several arguments, or one from a set that TLC may keep as it was written. */
  private boolean odd(OpApplNode a) { FormalParamNode[][] p = a.getBdedQuantSymbolLists(); return p == null || p.length != 1 || p[0].length != 1 && !a.isBdedQuantATuple()[0] || !lists(a.getBdedQuantBounds()[0], 0); }
  /** Whether TLC certainly has a list or an interval for a set (`Reducible`). */
  private boolean lists(SemanticNode e, int d) {
    if (e instanceof LabelNode) return lists(((LabelNode) e).getBody(), d); if (!(e instanceof OpApplNode) || d > 20) return false; OpApplNode a = (OpApplNode) e; ExprOrOpArgNode[] x = a.getArgs(); Object v = null; int op = BuiltInOPs.getOpCode(a.getOperator().getName());
    if (op == 0) {
      v = tool.lookup(a.getOperator(), Context.Empty, false); if (v instanceof OpDefNode) { OpDefNode f = (OpDefNode) v; op = BuiltInOPs.getOpCode(f.getName()); if (op == 0) return f.getArity() == 0 && !loops(f) && lists(f.getBody(), d + 1); }
      else return v instanceof Reducible || v instanceof MethodValue && QuietTool.method(v).endsWith(".DotDot");
    }
    switch (op) { case OPCODE_se: case OPCODE_soa: return true; case OPCODE_sso: return lists(a.getBdedQuantBounds()[0], d + 1); case OPCODE_setdiff: return lists(x[0], d + 1); case OPCODE_cap: return lists(x[0], d + 1) || lists(x[1], d + 1); case OPCODE_cup: return lists(x[0], d + 1) && lists(x[1], d + 1); default: return false; }
  }
  /** What is known of the arguments of IsFiniteSet and IsInjective. Null if there are none, or if nobody knows. */ private Written known_; /** The calls of these that are there, by their arguments; null for one that is only passed on. */ private final List<ExprOrOpArgNode[]> finites = new ArrayList<>();
  /** Where a function can come out that TLC keeps as it was written, with a domain that is no list. Null if there is no such function. */
  private final Written written;
  /** Asks if DOMAIN is in an expression, and can see such a function there. */
  void domains(SemanticNode e) { if (written != null && written.domains(e)) throw ask(UNSURE, true); }
  /** Whether a name can stand for such a function, or for something with one in it. */
  boolean odd(Lazy z) { return written != null && written.kept(z.expr); }
  Needs needs(Uses u, Scope c) {
    Map<SymbolNode, Integer> need = new LinkedHashMap<>(); add(need, u, NOW); List<Scope> l = new ArrayList<>(); boolean enables = u.enables;
    // What an operator that is bound to a name needs, comes from the same place.
    for (boolean more = true; more; ) {
      more = false; l.clear();
      scope: for (Scope s = c; s != Scope.Empty; s = s.next) { Integer m = need.get(s.name); if (m == null) continue; for (Scope x : l) if (x.name == s.name) continue scope; l.add(s); if (s.value instanceof OpDefNode && s.value != s.name) { if (!passes((OpDefNode) s.value)) throw ask("an operator that nobody has passed on before", true); Uses o = uses((OpDefNode) s.value); enables |= o.enables; more |= add(need, o, m); } }
    }
    Needs n = new Needs(); n.enables = enables; n.bound = l.toArray(new Scope[0]); n.at = new int[n.bound.length]; for (int i = 0; i < n.at.length; i++) n.at[i] = need.get(n.bound[i].name);
    List<SymbolNode> v = new ArrayList<>(); variables: for (SymbolNode x : need.keySet()) if (x.getKind() == ASTConstants.VariableDeclKind) { for (Scope s : l) if (s.name == x) continue variables; v.add(x); }
    n.vars = v.toArray(new SymbolNode[0]); n.in = new int[n.vars.length]; for (int i = 0; i < n.in.length; i++) n.in[i] = need.get(n.vars[i]); return n;
  }
  /** Whether a function can be made while something is worked out, there or in what it uses. */
  private boolean makes(SemanticNode e, Scope c) {
    Uses u = uses(e); if (u.makes || u.strange) return true;
    boolean more = false; for (SymbolNode n : u.names.keySet()) { Object v = bound(n, c); if (v instanceof Lazy && makes((Lazy) v)) return true; more |= v instanceof OpDefNode && v != n; } if (!more) return false;
    for (Scope s : needs(u, c).bound) if (s.value instanceof Lazy ? makes((Lazy) s.value) : s.value instanceof OpDefNode && uses((OpDefNode) s.value).makes) return true; return false;
  }
  /** What a name is bound to, or null. */
  private static Object bound(SymbolNode n, Scope c) { for (Scope s = c; s != Scope.Empty; s = s.next) if (s.name == n) return s.value; return null; }
  private boolean makes(Lazy z) { if (z.makes == 0) z.makes = (byte) (makes(z.expr, z.scope) ? 1 : 2); return z.makes == 1; }
  Needs needs(Lazy z) { return z.needs != null ? z.needs : (z.needs = needs(uses(z.expr), z.scope)); }
  /** Whether all that something reads is known. */
  boolean fixed(SemanticNode e, Scope c, V[] s0, V[] s1) { Uses u = uses(e); if (s1 == null && u.primes) throw ask("a prime where there is no next state", true); return fixed(u, c, s0, s1, NOW); }
  private boolean fixed(Uses u, Scope c, V[] s0, V[] s1, int at) {
    if (u.strange) throw ask("something that TLC has to do", true);
    for (Map.Entry<SymbolNode, Integer> x : u.names.entrySet()) {
      SymbolNode n = x.getKey(); int m = in(at, x.getValue()); Scope s = c; while (s != Scope.Empty && s.name != n) s = s.next;
      if (s == Scope.Empty) { if (n.getKind() != ASTConstants.VariableDeclKind) continue; int k = n.getName().getVarLoc(); if (k < 0 || (m & NOW) != 0 && s0 != null && s0[k] != null && !fixed(s0[k]) || (m & THEN) != 0 && s1 != null && s1[k] != null && !fixed(s1[k])) return false; continue; }
      Object v = s.value; if (v instanceof OpDefNode && v != n) return fixed(needs(u, c), s0, s1, at); // it needs more names
      if (v instanceof V && !fixed((V) v) || v instanceof Lazy && !fixed((Lazy) v, s0, s1, m)) return false;
    }
    return true;
  }
  private boolean fixed(Needs n, V[] s0, V[] s1, int at) {
    for (int i = 0; i < n.vars.length; i++) { int m = in(at, n.in[i]), k = n.vars[i].getName().getVarLoc(); if (k < 0) return false; if ((m & NOW) != 0 && s0 != null && s0[k] != null && !fixed(s0[k]) || (m & THEN) != 0 && s1 != null && s1[k] != null && !fixed(s1[k])) return false; }
    for (int i = 0; i < n.bound.length; i++) { Object v = n.bound[i].value; if (v instanceof V && !fixed((V) v)) return false; if (v instanceof Lazy && !fixed((Lazy) v, s0, s1, in(at, n.at[i]))) return false; }
    return true;
  }
  private boolean fixed(Lazy z, V[] s0, V[] s1, int at) { if (z.fat == at && z.f0 == s0 && z.f1 == s1) return z.fixed; boolean f = fixed(uses(z.expr), z.scope, s0, s1, at); z.fat = at; z.f0 = s0; z.f1 = s1; return z.fixed = f; }
  private boolean fixed(int r) { return code.consts.containsKey(r); }
  private boolean fixed(V[] l) { for (V v : l) if (!fixed(v)) return false; return true; }
  boolean fixed(V v) {
    if (v instanceof V.Known || v instanceof V.Other) return true; if (v instanceof V.Any) return fixed(((V.Any) v).r); if (v instanceof V.Place) return fixed(((V.Place) v).r); if (v instanceof V.Int) return fixed(((V.Int) v).r); if (v instanceof V.Bool) return fixed(((V.Bool) v).r); if (v instanceof V.Str) return fixed(((V.Str) v).r); if (v instanceof V.Mod) return fixed(((V.Mod) v).r);
    if (v instanceof V.Fcn) return fixed(((V.Fcn) v).vals); if (v instanceof V.Seq) return fixed(((V.Seq) v).len) && fixed(((V.Seq) v).vals); if (v instanceof V.Range) return fixed(((V.Range) v).lo) && fixed(((V.Range) v).hi); if (v instanceof V.One) return fixed(((V.One) v).of); if (v instanceof V.Lots) return fixed(((V.Lots) v).parts);
    if (v instanceof V.Set) { for (int r : ((V.Set) v).w) if (!fixed(r)) return false; return true; }
    if (v instanceof V.Few) { for (int r : ((V.Few) v).head()) if (!fixed(r)) return false; return fixed(((V.Few) v).vals); }
    if (v instanceof V.Lam) return fixed(((V.Lam) v).expr, ((V.Lam) v).scope, ((V.Lam) v).s0, ((V.Lam) v).s1); if (v instanceof V.Filter) return fixed(((V.Filter) v).expr, ((V.Filter) v).scope, ((V.Filter) v).s0, ((V.Filter) v).s1); if (v instanceof V.Open) return fixed(((V.Open) v).expr, ((V.Open) v).scope, ((V.Open) v).s0, ((V.Open) v).s1);
    return false;
  }
  /**
   * Whether a name has another value inside of ENABLED than here: ENABLED makes the next state itself, so TLC works out again there what looks at the next state, and fails if a variable has no value yet. So whoever gets ENABLED as a part of something needs what the name stands for, not the value that it has
   * in this step.
   */
  boolean again(Lazy z) { return steps(z); }
  /** Whether something can look at the next state. */
  private boolean steps(Lazy z) { if (z.steps == null) { z.steps = true; z.steps = steps(z.expr, z.scope); } return z.steps; }
  private boolean steps(SemanticNode e, Scope c) {
    Uses u = uses(e); if (u.strange || (u.others & ~NOW) != 0) return true;
    for (int b : u.names.values()) if (b != NOW) return true;
    for (SymbolNode n : u.names.keySet()) { Object v = bound(n, c); if (v != null && (v instanceof Lazy ? steps((Lazy) v) : v instanceof OpDefNode ? v != n && steps(((OpDefNode) v).getBody(), c) : !(v instanceof V || v instanceof MethodValue))) return true; }
    return false;
  }

  static Code.Ask ask(String why) { return new Code.Ask(why); }
  /** `never`: also TLC's evaluator can't work it out ahead of time, or once for many states. */
  static Code.Ask ask(String why, boolean never) { return new Code.Ask(why, never); }
  /** Something that uses itself in a way that is only known later, or a part of ENABLED that has no meaning outside of it. All of it is left to TLC's evaluator. */
  private static final class Whole extends RuntimeException { Whole() { super("all of it", null, false, false); } }

  /**
   * Whether another action has an argument in common with this one that TLC makes once for each state, and that is no number, boolean, string or model value.
   * The fingerprint of the first next state sorts it, and a function in it may stay without its values, so a later action sees something else. The code would
   * leave TLC's object as it is. So TLC does all of these actions, always.
   */
  boolean shared(Action[] all, int i, V[] s0) {
    if (several == null) { several = new IdentityHashMap<>(); for (Action a : all) { Set<Object> l = Collections.newSetFromMap(new IdentityHashMap<>()); for (Context k = a.con; !k.isEmpty(); k = k.next()) if (k.getValue() instanceof LazyValue && l.add(k.getValue())) several.merge(k.getValue(), 1, Integer::sum); } }
    for (Context k = all[i].con; !k.isEmpty(); k = k.next()) if (k.getValue() instanceof LazyValue && several.get(k.getValue()) > 1 && single((LazyValue) k.getValue(), s0)) return true; return false;
  }
  /** In how many actions each argument stands. */
  private Map<Object, Integer> several;
  private final Map<LazyValue, Boolean> singles = new IdentityHashMap<>();
  /** The variables can have other forms from now on, and then an argument can be of another kind. */
  void forget() { singles.clear(); }
  /** Whether each evaluation makes a new object with parts. */
  private boolean single(LazyValue v, V[] s0) {
    Boolean b = singles.get(v); if (b != null) return b;
    boolean r;
    try { r = !there(v.expr, scope(v.con)); if (r) { int[] k = new int[1]; code.block(() -> k[0] = kind(eval(v.expr, scope(v.con), s0, null))); r = k[0] == 0 || k[0] > 4; } } catch (Code.Ask x) { r = true; }
    singles.put(v, r); return r;
  }
  /** Whether an expression is only a name for something that is there already. */
  private boolean there(SemanticNode e, Scope c) {
    if (!(e instanceof OpApplNode) || ((OpApplNode) e).getArgs().length != 0) return e.getKind() == ASTConstants.NumeralKind || e.getKind() == ASTConstants.StringKind;
    SymbolNode n = ((OpApplNode) e).getOperator(); Object v = lookup(n, c);
    return v instanceof Lazy ? there(((Lazy) v).expr, ((Lazy) v).scope) : v instanceof Value && !(v instanceof LazyValue) && !(v instanceof OpValue) || v == n && n.getKind() == ASTConstants.VariableDeclKind;
  }

  // ---------------------------------------------------------------- names

  Object lookup(SymbolNode n, Scope c) {
    Object v = c.lookup(n);
    if (v != null) return v;
    v = tool.lookup(n, Context.Empty, false);
    if (v instanceof LazyValue || v instanceof OpDefNode && v != n && ((OpDefNode) v).getArity() != n.getArity()) throw ask("a value that is lazy", true);
    return v;
  }
  /**
   * What stands in the contexts of actions, and only has to be sorted: `A([type |-> "x"])` is worked out once, before the search, and TLC sorts that record when somebody compares it or takes the fingerprint of a state with it. The code has a sorted one of its own. That is the same value, but texts and the
   * order in which TLC looks for a member can differ as long as TLC's own is not sorted. So the code asks until it is, see `sorted`: TLC does the action with its own object, and sorts it when it would. Nobody can notice when the code takes over, because from then on both are sorted, and stay it.
   */
  private Set<Object> waits; private Set<Object> waits() { if (waits == null) { waits = Collections.newSetFromMap(new IdentityHashMap<>()); for (Action a : tool.getActions()) for (Context c = a.con; !c.isEmpty(); c = c.next()) { Object v = c.getValue(); if (v instanceof Value && late((Value) v)) waits.add(v); } } return waits; }
  /** Whether nothing is missing in a value but that it is sorted. */
  static boolean late(Value v) { if (v instanceof OpValue || v instanceof LazyValue || plain(v)) return false; try { return Questions.sorted(v) != null; } catch (IllegalStateException e) { Run.slip(e, "while a value was looked at"); return false; } catch (RuntimeException e) { return false; } } // {1, "a"} can't be sorted
  private static V waiting(Value v) { V.Known k = new V.Known(Questions.sorted(v)); k.own = v; return k; }
  /** A value from a context, at a place where the code uses it. */
  V sorted(V v) { if (v instanceof V.Known && ((V.Known) v).own != null && !plain(((V.Known) v).own)) q.sorted(code, ((V.Known) v).own); return v; }
  Scope scope(Context c) {
    List<Context> l = new ArrayList<>();
    for (; !c.isEmpty(); c = c.next()) l.add(c);
    Scope s = Scope.Empty;
    for (int i = l.size() - 1; i >= 0; i--) {
      SymbolNode n = l.get(i).getName(); Object v = l.get(i).getValue();
      if (n == null) throw ask("a branch of a context", true);
      if (v instanceof LazyValue) { LazyValue z = (LazyValue) v; Lazy y = lazies.get(z); if (y == null) { lazies.put(z, y = new Lazy(z.expr, scope(z.con), true)); y.stands = true; } s = s.cons(n, y); }
      else if (v instanceof Value && !(v instanceof OpValue)) s = s.cons(n, plain((Value) v) ? new V.Known((Value) v) : waits().contains(v) ? waiting((Value) v) : new V.Other(quiet.copy((Value) v, Compiler::fresh), null));
      else s = s.cons(n, v);
    }
    return s;
  }
  /**
   * The names of several actions with the same expression: TLC makes one for each member of a set that \E goes through. What is the same in all of them stays as it is, everything else depends on the register `at`, which says which one of them it is. Null if some name has no such value.
   */
  Scope scope(Context[] l, int at) {
    Context c = l[0]; boolean one = true; for (Context x : l) one &= x == c; if (one) return scope(c); Scope next; for (Context x : l) if (x.isEmpty() || x.getName() != c.getName() || x.getName() == null) return null;
    Context[] n = new Context[l.length]; for (int i = 0; i < n.length; i++) n[i] = l[i].next(); if ((next = scope(n, at)) == null) return null; Object v = c.getValue(); one = true; for (Context x : l) one &= x.getValue() == v;
    if (one) return next.cons(c.getName(), scope(Context.Empty.cons(c.getName(), v)).value);
    if (v instanceof LazyValue) {
      LazyValue[] z = new LazyValue[l.length]; for (int i = 0; i < z.length; i++) { if (!(l[i].getValue() instanceof LazyValue)) return null; z[i] = (LazyValue) l[i].getValue(); if (z[i].expr != z[0].expr) return null; }
      Alike a = alike.get(z[0]); if (a == null) { for (int i = 0; i < n.length; i++) n[i] = z[i].con; Scope s = scope(n, at); if (s == null) return null; alike.put(z[0], a = new Alike(z, new Lazy(z[0].expr, s, true))); } else for (int i = 0; i < z.length; i++) if (a.all[i] != z[i]) return null; return next.cons(c.getName(), a.lazy);
    }
    Value[] w = new Value[l.length]; for (int i = 0; i < w.length; i++) { Object x = l[i].getValue(); if (!(x instanceof Value) || x instanceof OpValue || !plain((Value) x)) return null; w[i] = (Value) x; } return next.cons(c.getName(), column(w, at));
  }
  private static final class Alike { final LazyValue[] all; final Lazy lazy; Alike(LazyValue[] l, Lazy z) { all = l; lazy = z; } } private final Map<LazyValue, Alike> alike = new IdentityHashMap<>();
  Object argument(ExprOrOpArgNode e, Scope c, boolean keeps) { return e instanceof ExprNode ? new Lazy(e, c, keeps) : lookup(((OpArgNode) e).getOp(), c); }
  Scope call(OpDefNode d, ExprOrOpArgNode[] args, Scope c) {
    FormalParamNode[] f = d.getParams();
    Scope r = c;
    for (int i = 0; i < args.length; i++) r = r.cons(f[i], argument(args[i], c, true));
    return r;
  }
  Scope subst(Subst[] l, Scope c) { Scope r = c; for (Subst s : l) r = r.cons(s.getOp(), argument(s.getExpr(), c, false)); return r; }
  private Scope fresh(Subst[] l, Scope c) { Scope r = subst(l, c), x = r; for (int i = 0; i < l.length; i++, x = x.next) if (x.value instanceof Lazy && l[l.length - 1 - i].getExpr() instanceof ExprNode) ((Lazy) x.value).fresh = true; return r; }
  /** The names of a LET that TLC works out again wherever they are used. */
  private Scope anew(LetInNode e, Scope c) { Scope r = lets(e, c); for (Scope x = r; x != c; x = x.next) ((Lazy) x.value).fresh = true; return r; }
  Scope lets(LetInNode e, Scope c) { Scope r = c; for (OpDefNode d : e.getLets()) if (d.getArity() == 0) r = r.cons(d, new Lazy(d.getBody(), r, false)); return r; }

  // ---------------------------------------------------------------- next states

  /**
   * Whether somebody wants to know if TLC can compare each value that an action gives a variable with those that this variable has in the states, also where the action goes on to no next state: see `Tests.certain`. Where the code comes to a value that can't be compared, it asks.
   *
   * The design follows blood-tla (https://github.com/BeLazy167/blood-tla), Copyright (c) 2026 BeLazy167, MIT license, see spec/LICENSE-blood-tla: `of_another_kind`, from src/code.blood: a step asks when it comes to a value of another kind.
   */
  boolean fair;
  /** Why that is not certain, although no code asks; null if it is. */ String unsure;
  /** The code has come to a value that can't be compared with all others. From then on nobody leaves anything out, else TLC would have to do each such state. */ boolean alien;
  private void near(int x, V v) {
    if (!fair || unsure != null || initial || v == old[x]) return; if (shapes == null) { unsure = "no forms"; return; } V[] w = {null}; if (!code.attempt(() -> w[0] = listed(v)) || opens(w[0])) unsure = "a value that TLC does not list for variable " + x; else near(w[0], old[x], shapes[x], "" + x);
  }
  /** The same for x' \in s: there TLC compares x' with the members. Those of a set that it has listed get into `near` one by one. A filter, a difference or an intersection can have others in it, and an empty set of functions has a domain. */
  private V told(V s) { near(s); return s; }
  private void near(V s) { if (fair && !initial && unsure == null && open(s) && !(s instanceof V.Lots && ((V.Lots) s).kind == V.Lots.SUBSETS && !open(((V.Lots) s).parts[0]) || s instanceof V.Other && ((V.Other) s).v instanceof SubsetValue && !(((V.Other) s).v instanceof KSubsetValue) && plain(((SubsetValue) ((V.Other) s).v).set))) unsure = "a variable that gets a member of a set that TLC does not list"; }
  /**
   * TLC takes the members of \A in two orders: in an action the first one, then the last one, and so on back to the second; in a formula one after the other. It ends at the first one that is FALSE. So a member that fails can come in one of the two only. If somebody counts on both, all members are looked at here,
   * and the code asks if one of them can fail.
   */
  private void every(OpApplNode e, Scope c, V[] s0, V[] s1) {
    if (!fair || initial || unsure != null) return; Code.Text l = code.block(() -> walk(e, bounds(e, domains(e, c, s0, s1)), c, (s, in) -> code.when(in, () -> truth(e.getArgs()[0], s, s0, s1))));
    if (Code.always(l)) unsure = "a \\A of which nobody knows whether a member can fail"; else if (Code.asks(l)) code.cur.take(l);
  }
  /** Whatever is certain about a value and all values of a form needs no code. `o`: what stands there in the present state, if that is known; its values are looked at once for each state. */
  private void near(V v, V o, Shape s, String at) {
    if (s == null || v == o || kind(v) == 3 || s.kind == Shape.MOD && s.type == 3) return; // everything can be compared with a model value without a type
    switch (s.kind) {
      case Shape.INT: if (kind(v) == 1) return; break; case Shape.STR: if (kind(v) == 2) return; break; case Shape.BOOL: if (kind(v) == 4) return; break; case Shape.MOD: if (kind(v) == s.type) return; break; case Shape.RANGE: if (interval(v)) return; break;
      case Shape.ONE: if (v instanceof V.Place && meet(((V.Place) v).list, s.list)) return; break;
      case Shape.SET: if (v instanceof V.Set && meet(((V.Set) v).list, s.list)) return; break;
      case Shape.SEQ: if (v instanceof V.Seq || v instanceof V.Fcn && ((V.Fcn) v).kind == V.TUPLE) { V[] p = o instanceof V.Seq ? ((V.Seq) o).vals : null; if (s.parts.length > 0) for (V y : v instanceof V.Seq ? ((V.Seq) v).vals : ((V.Fcn) v).vals) { boolean had = false; if (p != null) for (V z : p) had |= y == z; if (!had) near(y, null, s.parts[0], at + "."); } return; } break;
      case Shape.FCN: {
        V[] l = v instanceof V.Seq && s.form == V.TUPLE ? ((V.Seq) v).vals : v instanceof V.Fcn && ((V.Fcn) v).kind == s.form && V2.same(((V.Fcn) v).dom, s.list) ? ((V.Fcn) v).vals : null; if (l == null) break;
        V[] p = o instanceof V.Fcn ? ((V.Fcn) o).vals : null; for (int i = 0; i < l.length && i < s.parts.length; i++) near(l[i], p != null && i < p.length ? p[i] : null, s.parts[i], at + "." + i); return;
      }
      default:
    }
    if (s.kind == Shape.HELD || v instanceof V.Held) { unsure = "a value that TLC keeps as it is"; return; }
    int r = box(v); Long k = code.known(r); if (k != null && !some(s) && near(Terms.form(k), s, at)) return;
    code.look(suits.computeIfAbsent(s.kind == Shape.ANY ? at : at + " " + number(s), z -> new Suits(s, at)), k == null ? r : code.later(k), code.constant(0));
  }
  /** Whether the row has only the number of a value at one of the places of a form. */ private static boolean some(Shape s) { if (s.kind == Shape.ANY) return true; if (s.parts != null) for (Shape p : s.parts) if (p != null && some(p)) return true; return false; }
  /** Whether TLC can compare each value of the first list with each of the second one. */
  private static boolean meet(Value[] a, Value[] b) {
    if (a.length == 0 || b.length == 0) return true; if (Shape.atoms(a) && Shape.atoms(b)) return Shape.meets(Shape.atom(a[0]), Shape.atom(b[0])); if ((long) a.length * b.length > 10000) return false;
    for (Value x : a) for (Value y : b) if (Shape.atom(x) != 0 && Shape.atom(y) != 0 ? !Shape.meets(Shape.atom(x), Shape.atom(y)) : !Shape.fits(x, y)) return false; return true;
  }
  /** Whether a value can be compared with all values of a form, at this place of the state. Where the row has only the number of a value, all of them that come there have to fit together, see {@link Mould}. */
  private final class Suits extends Terms.Question { final Shape s; final String at; Suits(Shape s, String at) { this.s = s; this.at = at; terms.number(this); } @Override long answer(long a, long b) { if (near(Terms.form(a), s, at)) return 1; alien = true; return Terms.NO; } }
  private final Map<String, Suits> suits = new HashMap<>(); private final Map<String, Mould> moulds = new HashMap<>(); private final Map<Shape, Integer> shaped = new IdentityHashMap<>();
  private int number(Shape s) { Integer n = shaped.get(s); if (n == null) shaped.put(s, n = shaped.size()); return n; }
  /** What the values of a list are made of, and all others that came to this place. */
  private Mould mould(String at, Shape s) { String k = s == null ? at : at + " " + number(s); Mould m = moulds.get(k); if (m == null) { m = new Mould(terms, new Mould.Known()); if (s != null) for (Value v : s.list) m.apart |= !m.takes(Terms.form(terms.of(v))); moulds.put(k, m); } return m; }
  /** Nothing fits to a list of which TLC can't compare all values. */ private static boolean takes(Mould m, int f) { return !m.apart && m.takes(f); }
  private boolean members(int f, Mould m) { int k = terms.kind(f), n = terms.count(f); if (!terms.set(f)) return false; if (k == Terms.RANGE) return n == 0 || takes(m, terms.member(f, 0)); for (int i = 0; i < n; i++) if (!takes(m, terms.member(f, i))) return false; return true; }
  private boolean near(int f, Shape s, String at) {
    int k = terms.kind(f); if (s == null || k == Terms.MOD && terms.model(f) == 0) return true;
    switch (s.kind) {
      case Shape.ANY: return mould(at, null).takes(f);
      case Shape.INT: return k == Terms.INT; case Shape.STR: return k == Terms.STR; case Shape.BOOL: return k == Terms.BOOL; case Shape.MOD: return s.type == 3 || k == Terms.MOD && -terms.model(f) == s.type;
      case Shape.RANGE: { if (!terms.set(f)) return false; if (k != Terms.RANGE) for (int i = 0; i < terms.count(f); i++) if (terms.kind(terms.member(f, i)) != Terms.INT) return false; return true; }
      case Shape.ONE: return takes(mould(at, s), f); case Shape.SET: return members(f, mould(at, s));
      case Shape.SETS: { if (!terms.set(f) || k == Terms.RANGE) return false; for (int i = 0; i < terms.count(f); i++) if (!members(terms.member(f, i), mould(at, s))) return false; return true; }
      case Shape.SEQ: { if (terms.function(f) && terms.count(f) == 0) return true; if (k != Terms.TUPLE) return false; if (s.parts.length > 0) for (int i = 0; i < terms.count(f); i++) if (!near(terms.entry(f, i), s.parts[0], at + ".")) return false; return true; }
      case Shape.FCN: {
        // TLC first looks at how many arguments there are, then at these, and at the values only if all arguments are the same. Between a tuple and another function it takes only numbers.
        if (!terms.function(f)) return false; int n = terms.count(f); if (n != s.list.length || n == 0) return true; if (k == Terms.RECORD != (s.form == V.RECORD)) return false; boolean row = k == Terms.TUPLE || k == Terms.INTERVAL; if (row != (s.form == V.TUPLE || s.form == V.INTERVAL)) for (int i = 0; i < n; i++) if (!(s.list[i] instanceof IntValue) || terms.kind(terms.argument(f, i)) != Terms.INT) return false;
        boolean same = true; for (int i = 0; i < n; i++) { if (!takes(mould(at + " of", s), terms.argument(f, i))) return false; same &= Terms.form(terms.of(s.list[i])) == terms.argument(f, i); } if (!same) return true;
        for (int i = 0; i < n; i++) if (!near(terms.entry(f, i), s.parts[i], at + "." + i)) return false; return true;
      }
      default: return false;
    }
  }
  /** The same for the values of the present state. */
  void near(V[] s) { for (int i = 0; i < s.length && unsure == null; i++) near(s[i], null, shapes[i], "" + i); }
  void next(SemanticNode pred, Rest rest, Scope c, V[] now) {
    if (deep >= 400) throw ask("too deep"); code.look(); deep++; // whoever gives up here must not count: with the next thing it goes on
    try {
      switch (pred.getKind()) {
        case ASTConstants.OpApplKind: appl((OpApplNode) pred, rest, c, now); return;
        // TLC goes into it without a value for the names, so it works them out again at each place; in `eval` it keeps them. The first one that behaves like that needs all variables to have a value, see `go`.
        case ASTConstants.LetInKind: next(((LetInNode) pred).getBody(), rest, anew((LetInNode) pred, c), now); return;
        case ASTConstants.SubstInKind: next(((SubstInNode) pred).getBody(), rest, fresh(((SubstInNode) pred).getSubsts(), c), now); return;
        case ASTConstants.LabelKind: next(((LabelNode) pred).getBody(), rest, c, now); return;
        default: throw ask("a next state of kind " + pred.getKind(), true);
      }
    } finally { deep--; }
  }
  /** The rest if this condition holds. */
  private void given(SemanticNode e, Rest rest, Scope c, V[] now) { int k = truth(e, c, s0(now), s1(now)); code.when(k, () -> go(rest, now)); }
  void go(Rest rest, V[] now) {
    if (rest == null) { emit(now); return; }
    boolean all = true;
    for (V v : now) all &= v != null;
    if (rest.kind == UNCHANGED) { unchanged(rest.pred, rest.next, rest.scope, now); return; }
    if (rest.kind == CHANGED) { V a = eval(rest.pred, rest.scope, old, now), b = eval(rest.pred, rest.scope, now, null); code.when(code.not(equal(a, b)), () -> go(rest.next, now)); return; }
    if (all && (initial || TLCGlobals_warn())) { given(rest.pred, rest.next, rest.scope, now); return; }
    next(rest.pred, rest.next, rest.scope, now);
  }
  private void emit(V[] now) {
    for (V v : now) if (v == null) throw ask("a variable without a value", true);
    V[] s = now.clone(); for (int i = 0; i < s.length; i++) { s[i] = finished(s[i]); if (!plain(s[i])) s[i] = stored(s[i], shapes == null ? null : shapes[i]); if (s[i] != old[i] && shapes != null) s[i] = fit(s[i], shapes[i]); }
    code.add(code.emit(s, keys != null ? keys.of(this, s) : -1));
  }
  /** A value as it stands in a row: see `lists`. For the fingerprint TLC works out all values of a function that it keeps as it was written. If one of them fails, the code asks. */
  private V finished(V v) {
    if (!lists || plain(v)) return v;
    if (v instanceof V.Lam) {
      V.Lam f = (V.Lam) v; if (f.self != null) return v; // Who goes through its domain before the fingerprint, in a state outside of the constraints, takes the members in the order that they have without a list.
      if (raw) for (V d : f.doms) if (open(d) && !(d instanceof V.Other && Questions.steady(((V.Other) d).v))) return v;
      V r = all(f); if (arguments(f) > 1 && !(r instanceof V.Fcn)) { if (!Terms.READS) return v; code.need(code.op(Code.LT, code.constant(0), code.parts(box(r))), "a function of several arguments that has none"); } return finished(r);
    }
    if (v instanceof V.Open) { V r = values(v); return r == v ? way((V.Open) v, x -> x) : finished(r); }
    if (v instanceof V.Fcn) { V.Fcn f = (V.Fcn) v; V[] l = f.vals.clone(); for (int i = 0; i < l.length; i++) l[i] = finished(l[i]); return new V.Fcn(f.kind, f.dom, l); }
    return v;
  }
  /** The same for an IF with such a function on one way: each way by itself. TLC has worked out the condition and one of the two already, and now it needs all values of that one. */
  private V way(V.Open o, java.util.function.UnaryOperator<V> then) {
    if (o.of != null || BuiltInOPs.getOpCode(o.expr.getOperator().getName()) != OPCODE_ite) return o; ExprOrOpArgNode[] a = o.expr.getArgs(); V[] r = {null}; boolean k = keep; keep = o.control != EvalControl.Clear;
    try { return code.attempt(() -> r[0] = choose(truth(a[0], o.scope, o.s0, o.s1), () -> then.apply(finished(eval(a[1], o.scope, o.s0, o.s1))), () -> then.apply(finished(eval(a[2], o.scope, o.s0, o.s1))))) ? r[0] : o; } finally { keep = k; }
  }
  /** How many arguments a function has, a tuple of names counts as one. */
  private static int arguments(V.Lam f) { FormalParamNode[][] p = f.expr.getBdedQuantSymbolLists(); boolean[] split = f.expr.isBdedQuantATuple(); int n = 0; for (int i = 0; i < p.length; i++) n += split[i] ? 1 : p[i].length; return n; }
  /** A value for a state in which TLC keeps something as it was written: that gets its number here, see `Terms.kept`. */
  private V stored(V v, Shape s) {
    if (plain(v)) return v; if (s != null && s.kind == Shape.ANY && v instanceof V.Open) { V r = way((V.Open) v, x -> stored(x, s)); if (r != v) return r; } if (s != null && s.kind == Shape.ANY) return new V.Any(sieved(v) ? q.sieve(this, "kept", Questions.KEPT, l -> apart(l[0]), (V.Filter) v) : q.ask(this, "kept", Questions.KEPT, l -> apart(l[0]), v));
    if (v instanceof V.Fcn && s != null && s.kind == Shape.FCN && ((V.Fcn) v).kind == s.form && V2.same(((V.Fcn) v).dom, s.list)) { V.Fcn f = (V.Fcn) v; V[] l = f.vals.clone(); for (int i = 0; i < l.length; i++) l[i] = stored(l[i], s.parts[i]); return new V.Fcn(f.kind, f.dom, l); }
    throw ask("a value that TLC does not list", true);
  }
  /**
   * A new object for a state: it gets a list there, for its fingerprint. In TLC, that can be a constant of the specification itself, and from then on its members come in another order, or each only once. So the copy of a constant gets a list here, too, if somebody can
   * notice that: then TLC has to do the first such state, see `QuietTool.filled`. With a VIEW, TLC only lists what is in the view, see `Terms.viewed`.
   */
  private Value apart(Value v) {
    if (Nests.none(v, terms, false)) throw ask("a set that is made of too many others");
    Terms t = terms.viewed ? null : terms;
    if (t != null && !tlc2.value.impl.Filled.still(v, t::own) && !(v instanceof Enumerable && more(v, Terms.WRITTEN_MOST))) {
      // Constraints look at it before the fingerprint, and what TLC sorts away then is still there for them. Where there are none, nobody does: the rest of the action has the expression, not this value. Then TLC does not have to work it out once more, which can take long.
      if (raw) throw ask("a set of a state as it was written"); if (early && Questions.loses(v, t)) throw ask("a set with equal members that are not the same"); v.fingerPrint(tlc2.util.FP64.New());
    }
    try { return fresh(v, false, t == null ? null : t::own); } catch (Code.Ask e) { return v; }
  }
  /** Whether somebody looks at a next state before TLC takes its fingerprint. With symmetry TLC sorts what it has permuted, and nobody has found a case where that shows. */ private final boolean early;
  /**
   * Whether an operator in Java can go through a set of a state before TLC has listed it: in a constraint, or in an invariant or a property for a state outside of the constraints. For those a set such as `msgs \cup [from : {p}, to : S]` still is what was written, and one member can come twice. Its number stands for the list. So such a set gets none when it comes into a state,
   * and TLC does the step. That doesn't show with a list, or if the members come in order and each once, see `Filled.still`.
   */
  final boolean raw;
  /** What TLC takes the fingerprint of, where that is not the state; null if it is. */
  Keys keys;
  /** The word of the view of a state. TLC has sorted all values by then. */
  int view(SemanticNode e, V[] s) { return box(eval(e, Scope.Empty, s, null)); }
  /** A value in the form that the state has for it, if that has numbers for some values or if this has any. */
  V fit(V v, Shape s) { return limit(fit1(v, s), s); }
  /** The same, each number in the range that the form has for it. The code asks where one is not. */
  private V limit(V v, Shape s) {
    if (s == null || !s.limits() || v instanceof V.Held || v instanceof V.Any || v instanceof V.One) return v; if (v instanceof V.Known) { if (!s.write(((V.Known) v).v, new long[s.words()], new int[1], kept)) throw ask(NEW); return v; }
    if (s.kind == Shape.INT) {
      if (!(v instanceof V.Int)) return v; V.Int i = (V.Int) v; if (i.lo >= s.lo && i.hi <= s.hi) return v; int r = num(v); long[] z = code.span(r); int out = code.constant(0);
      if (z == null || z[0] < s.lo) out = code.op(Code.LT, r, code.constant(s.lo)); if (z == null || z[1] > s.hi) out = code.or(out, code.op(Code.LT, code.constant(s.hi), r)); code.need(code.not(out), NEW); return new V.Int(r, s.lo, s.hi);
    }
    if (v instanceof V.Fcn && (s.kind == Shape.FCN && s.parts.length == ((V.Fcn) v).vals.length || s.kind == Shape.SEQ && s.parts.length >= ((V.Fcn) v).vals.length)) { V.Fcn f = (V.Fcn) v; V[] l = f.vals.clone(); for (int i = 0; i < l.length; i++) l[i] = limit(l[i], s.parts[i]); return new V.Fcn(f.kind, f.dom, l); }
    if (v instanceof V.Seq && (s.kind == Shape.SEQ || s.kind == Shape.FCN)) { V.Seq q = (V.Seq) v; V[] l = q.vals.clone(); for (int i = 0; i < l.length && i < s.parts.length; i++) l[i] = limit(l[i], s.parts[i]); return new V.Seq(q.len, l); }
    return v;
  }
  private V fit1(V v, Shape s) {
    if (s.kind == Shape.ONE) return v instanceof V.Known ? v : new V.Place(s.list, spot(v, s.list)); if (s.kind != Shape.HELD) v = opened(v);
    if (s.kind == Shape.SETS) { if (v instanceof V.Known) return v; V.Few f = v instanceof V.Any ? null : slots(v); return f != null ? row(f, s.list, s.most) : forms.open(code, box(v), s); }
    if (v instanceof V.One && s.kind == Shape.SET) { int p = q.index(code, s.list, box(((V.One) v).of)); code.need(code.not(code.op(Code.LT, p, code.constant(0))), NEW); return with(new V.Set(s.list, none(s.list.length)), p, true); }
    if (v instanceof V.One && s.kind != Shape.ANY) v = new V.Any(box(v));
    if (s.kind == Shape.HELD || v instanceof V.Held) return one(v) ? new V.Any(box(v)) : v;
    if (v instanceof V.Set && s.kind == Shape.SET) return ((V.Set) v).w.length == 1 && s.words() == 1 ? v : spread((V.Set) v, s.list);
    if (suits(v, s)) return v;
    if (s.kind == Shape.ANY) return new V.Any(box(v));
    if (v instanceof V.Fcn && s.kind == Shape.FCN && ((V.Fcn) v).kind == s.form && V2.same(((V.Fcn) v).dom, s.list)) { V.Fcn f = (V.Fcn) v; V[] l = f.vals.clone(); for (int i = 0; i < l.length; i++) l[i] = fit(l[i], s.parts[i]); return new V.Fcn(f.kind, f.dom, l); }
    if (s.kind == Shape.SET) return over(new V.Any(box(v)), s.list, true);
    if (s.kind == Shape.SEQ && s.parts.length > 0 && s.parts[0] != null && (v instanceof V.Seq || tuple(v) != null)) { V[] r = {null}; V z = v; if (code.attempt(() -> r[0] = into(z, s))) return r[0]; }
    return forms.open(code, box(v), s);
  }
  /**
   * A sequence in the form that a row has for it, element by element. What stands behind its end has only zeros, whatever is there now, so that equal states have equal rows. The code asks if it is too long, or if one of its elements has no place.
   *
   * Ported from blood-tla (https://github.com/BeLazy167/blood-tla), Copyright (c) 2026 BeLazy167, MIT license, see spec/LICENSE-blood-tla: `into_row` and `recoded`, from src/seqs.blood.
   */
  private V into(V v, Shape s) {
    V.Seq q = seq(v); int n = s.parts.length, m = q.vals.length; if (m > n) code.need(code.not(code.op(Code.LT, code.constant(n), q.len)), NEW); V[] l = new V[n];
    for (int i = 0; i < n; i++) { Shape e = s.parts[i]; if (i < m) { V x = q.vals[i]; l[i] = ifThere(before(q, i).get(), () -> { V y = written(fit(x, e), e); if (!suits(y, e)) throw ask("an element without a place"); return y; }, true); } if (l[i] == null) l[i] = nothing(e); }
    return new V.Seq(q.len, l);
  }
  /** A value that is known, in registers. */
  private V written(V y, Shape e) {
    if (!(y instanceof V.Known)) return y; int r; switch (e.kind) { case Shape.INT: return new V.Int(num(y)); case Shape.BOOL: return new V.Bool(bool(y)); case Shape.ONE: return new V.Place(e.list, spot(y, e.list)); case Shape.STR: r = str(y); if (r < 0) break; return new V.Str(r); case Shape.MOD: r = mod(y); if (r < 0 || kind(y) != e.type) break; return new V.Mod(r, e.type);
      case Shape.SET: { V.Set t = interval(y) ? null : set(y); if (t != null) return spread(t, e.list); break; } default: break; }
    throw ask("an element without a place");
  }
  /** What a row has where no value of this form is. */
  private V nothing(Shape e) {
    int no = code.constant(0); switch (e.kind) { case Shape.INT: return new V.Int(no); case Shape.BOOL: return new V.Bool(no); case Shape.STR: return new V.Str(no); case Shape.MOD: return new V.Mod(no, e.type); case Shape.ONE: return new V.Place(e.list, no); case Shape.SET: return new V.Set(e.list, none(e.list.length)); default: throw ask("a sequence of such values"); }
  }
  /** The same set with another list. Members that have no place there must not be in it. */
  private V.Set spread(V.Set s, Value[] l) {
    if (terms.lists.same(s.list, l)) return s; int[] r = none(l.length), at = terms.lists.places(s.list, l); long[] lost = new long[s.w.length];
    for (int i = 0; i < at.length; i++) if (at[i] < 0) lost[i / V.EACH] |= 1L << i % V.EACH;
    for (int j = 0; j < lost.length; j++) if (lost[j] != 0) code.need(code.op(Code.EQ, code.op(Code.AND, s.w[j], code.constant(lost[j])), code.constant(0)), NEW);
    for (int i = 0; i < at.length; ) {
      int j = at[i]; if (j < 0) { i++; continue; } int n = 1, x = i % V.EACH, y = j % V.EACH; while (x + n < V.EACH && y + n < V.EACH && i + n < at.length && at[i + n] == j + n) n++;
      int part = code.op(Code.AND, s.w[i / V.EACH], code.constant((-1L >>> 64 - n) << x)), k = j / V.EACH; r[k] = code.op(Code.OR, r[k], y > x ? code.op(Code.SHL, part, code.constant(y - x)) : y < x ? code.op(Code.SHR, part, code.constant(x - y)) : part); i += n;
    }
    return new V.Set(l, r);
  }
  private static boolean suits(V v, Shape s) {
    if (s.kind == Shape.SETS) { if (v instanceof V.Known) return true; if (!(v instanceof V.Few) || !((V.Few) v).row() || ((V.Few) v).vals.length != s.most) return false; for (V x : ((V.Few) v).vals) if (!(x instanceof V.Set) || ((V.Set) x).list != s.list && !V2.same(((V.Set) x).list, s.list)) return false; return true; }
    if (v instanceof V.Few) return false;
    if (v instanceof V.One) return false; if (v instanceof V.Place || s.kind == Shape.ONE) return v instanceof V.Known || v instanceof V.Place && s.kind == Shape.ONE && (((V.Place) v).list == s.list || V2.same(((V.Place) v).list, s.list)); if (v instanceof V.Any || s.kind == Shape.ANY) return v instanceof V.Any && s.kind == Shape.ANY;
    if (!plain(v)) return false; if (v instanceof V.Known) return !s.numbered();
    // One word of bits can be moved when the row is written. For more words, the list has to be the one of the row.
    if (v instanceof V.Set && s.kind == Shape.SET) return ((V.Set) v).w.length == 1 && s.words() == 1 || ((V.Set) v).list == s.list || V2.same(((V.Set) v).list, s.list);
    if (v instanceof V.Fcn && s.kind == Shape.FCN && ((V.Fcn) v).vals.length == s.parts.length) { for (int i = 0; i < s.parts.length; i++) if (!suits(((V.Fcn) v).vals[i], s.parts[i])) return false; return true; }
    V[] l = v instanceof V.Seq ? ((V.Seq) v).vals : v instanceof V.Fcn ? ((V.Fcn) v).vals : null; if (l == null) return true;
    if (s.kind == Shape.SEQ && s.parts.length > 0 && s.parts[0] != null) { for (V x : l) if (!suits(x, s.parts[0])) return false; return true; }
    return !numbered(v) && !s.numbered() && !wide(v);
  }
  /** Whether a set of one member that is only known later is in it: that has no registers. */
  private static boolean one(V v) { if (v instanceof V.One) return true; V[] l = v instanceof V.Seq ? ((V.Seq) v).vals : v instanceof V.Fcn ? ((V.Fcn) v).vals : null; if (l != null) for (V x : l) if (one(x)) return true; return false; }
  /** Whether a set in it has several words: then its list has to be that of the row. */
  private static boolean wide(V v) { if (v instanceof V.Set) return ((V.Set) v).w.length > 1; V[] l = v instanceof V.Seq ? ((V.Seq) v).vals : v instanceof V.Fcn ? ((V.Fcn) v).vals : null; if (l != null) for (V x : l) if (wide(x)) return true; return false; }
  private static boolean numbered(V v) { if (v instanceof V.Any || v instanceof V.One) return true; V[] l = v instanceof V.Seq ? ((V.Seq) v).vals : v instanceof V.Fcn ? ((V.Fcn) v).vals : null; if (l != null) for (V x : l) if (numbered(x)) return true; return false; }
  static boolean plain(V v) { if (v.plain == 0) v.plain = (byte) (plainly(v) ? 1 : 2); return v.plain == 1; }
  private static boolean plainly(V v) {
    if (v instanceof V.Lam) return false;
    if (v instanceof V.Known) return plain(((V.Known) v).v) && !Shape.wide(((V.Known) v).v);
    if (v instanceof V.Fcn) { for (V x : ((V.Fcn) v).vals) if (!plain(x)) return false; return plain(((V.Fcn) v).dom); }
    if (v instanceof V.Seq) { for (V x : ((V.Seq) v).vals) if (!plain(x)) return false; return true; }
    if (v instanceof V.One) return plain(((V.One) v).of); if (v instanceof V.Few) { for (V x : ((V.Few) v).vals) if (!plain(x)) return false; return true; }
    return v instanceof V.Set ? plain(((V.Set) v).list) : !open(v);
  }
  static boolean plain(Value[] l) { for (Value v : l) if (!good(v)) return false; return true; }
  /** Whether it is plain and nothing in it is wide. If it is made of others, these are good already, so only what it has itself can be wide. */
  private static boolean good(Value v) {
    if (v instanceof RecordValue) { RecordValue r = (RecordValue) v; if (tlc2.value.impl.Itself.narrow(r)) return true; if (!plain(v)) return false; for (util.UniqueString s : r.names) if (s.wide()) return false; tlc2.value.impl.Itself.found(r); return true; }
    if (!plain(v)) return false;
    return !(v instanceof StringValue || v instanceof IntervalValue) || !Shape.wide(v);
  }
  static boolean plain(Value v) {
    if (tlc2.value.impl.Foreign.any && tlc2.value.impl.Foreign.is(v)) return false;
    if (v instanceof IntValue || v instanceof BoolValue || v instanceof StringValue || v instanceof ModelValue || v instanceof IntervalValue) return true;
    if (tlc2.value.impl.Itself.plain(v)) return true; if (!plainly(v) || !tlc2.value.impl.Claims.sorted(v)) return false; tlc2.value.impl.Itself.found(v); return true;
  }
  private static boolean plainly(Value v) {
    if (v instanceof TupleValue) return plain(((TupleValue) v).elems);
    if (v instanceof RecordValue) return v.isNormalized() && plain(((RecordValue) v).values);
    if (v instanceof FcnRcdValue) return v.isNormalized() && plain(((FcnRcdValue) v).values) && (((FcnRcdValue) v).domain == null || plain(((FcnRcdValue) v).domain));
    if (v instanceof SetEnumValue) return v.isNormalized() && plain(((SetEnumValue) v).elems.toArray());
    return false;
  }
  /** An invariant, constraint or other test of one state. */
  void test(Action a) { result(truth(a.pred, scope(a.con), old, null)); }
  /** Whether all of these are true, in TLC's order: on the next state alone, or on both states. */
  int all(int k, ExprNode[] l, V[] s0, V[] s1) { for (ExprNode x : l) k = lazily(k, () -> truth(x, Scope.Empty, s0, s1), 0); return k; }
  int all(int k, Action[] l, V[] s0, V[] s1) { for (Action a : l) k = lazily(k, () -> truth(a.pred, scope(a.con), s0, s1), 0); return k; }
  void result(int k) { code.add(new Code.Ins(Code.RESULT, 0, k, 0, 0, 0)); }

  // ---------------------------------------------------------------- the invariants in parts

  /** One condition of several that all have to hold: how it is written, its text, and what was written for it; null if that asks, or if something before it does. */
  static final class Piece { final Reg of; final SemanticNode text; final Scope scope; int bit, result; boolean always; Code.Text code; Piece(Reg o, SemanticNode e, Scope c) { of = o; text = e; scope = c; } }
  private static final int PIECES = 252, BITS = 63;
  /**
   * The invariants, taken apart. A step leaves most of a state as it was, and that state has passed the same conditions. So a condition about what has not changed still holds. Each of them has a bit in the word `mask`, which stands behind
   * the words of the state, and is only looked at if that is 1. `reads` says what each of them is about.
   */
  int hold(Action[] l, V[] s, int mask) {
    if (hard > 0) return all(code.constant(1), l, s, null);
    List<Piece> p = new ArrayList<>(); Pure pure = new Pure(tool); pure.level = code.level > 0; loose.clear();
    for (Action a : l) { Scope c = scope(a.con); if (pure.of(a.pred) && pure.all(a.con)) split(a.pred, c, s, p, 0); else { Piece x = new Piece(() -> truth(a.pred, c, s, null), a.pred, c); x.always = true; p.add(x); } }
    int n = p.size(), r = code.constant(1); for (int i = 0; i < n; i++) p.get(i).bit = n <= BITS ? i : (int) ((long) i * BITS / n);
    for (int i = 0; i < n; ) {
      int from = i, g = p.get(i).bit / 8; while (i < n && p.get(i).bit / 8 == g) i++; int end = i;
      r = code.and(r, unless(some(mask, 255L << 8 * g), () -> {
        int q = code.constant(1);
        for (int j = from; j < end; ) { int a = j, b = p.get(j).bit; while (j < end && p.get(j).bit == b) j++; int e = j; q = code.and(q, unless(some(mask, 1L << b), () -> { int x = code.constant(1); for (int k = a; k < e; k++) x = code.and(x, write(p.get(k))); return x; })); }
        return q;
      }));
    }
    code.pieces = p; return r;
  }
  private int some(int mask, long bits) { return code.not(code.op(Code.EQ, code.op(Code.AND, mask, code.constant(bits)), code.constant(0))); }
  private int write(Piece p) { Code.Text l = code.cur; Code.Ins from = l.last; int r = p.of.get(); p.code = l.behind(from); p.result = r; return r; }
  /** The value of `then` if `k` is 1, else 1. Always with a branch, so that nothing is worked out for nothing. */
  private int unless(int k, Reg then) {
    int[] r = {0}; Code.Text l = code.block(() -> r[0] = then.get()); if (Code.ends(l)) { code.need(code.not(k), code.reason(l)); return code.constant(1); } int one = code.constant(1); if (l.isEmpty() && r[0] == one) return one;
    int to = code.regs++; code.either(to, r[0], one); Code.Text no = new Code.Text(); no.add(new Code.Ins(Code.MOVE, 0, one, 0, 0, to)); l.add(new Code.Ins(Code.MOVE, 0, r[0], 0, 0, to)); code.branch(k, l, no); return to;
  }
  /** Conditions that hold together exactly if `e` does. Nothing is written yet. */
  private void split(SemanticNode e, Scope c, V[] s, List<Piece> l, int d) {
    int had = l.size(); if (had < PIECES && d < 60) try { if (apart(e, c, s, l, d + 1)) return; } catch (Code.Ask x) { } while (l.size() > had) l.remove(l.size() - 1); l.add(new Piece(() -> truth(e, c, s, null), e, c));
  }
  private boolean apart(SemanticNode e, Scope c, V[] s, List<Piece> l, int d) {
    switch (e.getKind()) {
      case ASTConstants.LabelKind: split(((LabelNode) e).getBody(), c, s, l, d); return true;
      case ASTConstants.LetInKind: split(((LetInNode) e).getBody(), lets((LetInNode) e, c), s, l, d); return true;
      case ASTConstants.SubstInKind: split(((SubstInNode) e).getBody(), subst(((SubstInNode) e).getSubsts(), c), s, l, d); return true;
      case ASTConstants.OpApplKind: break; default: return false;
    }
    OpApplNode a = (OpApplNode) e; ExprOrOpArgNode[] args = a.getArgs(); int op = BuiltInOPs.getOpCode(a.getOperator().getName());
    if (op == 0) {
      Object v = lookup(a.getOperator(), c); if (!(v instanceof OpDefNode)) return false; OpDefNode f = (OpDefNode) v; op = BuiltInOPs.getOpCode(f.getName());
      if (op == 0) { if (loops(f)) return false; split(f.getBody(), call(f, args, c), s, l, d); return true; }
    }
    switch (op) {
      case OPCODE_cl: case OPCODE_land: for (ExprOrOpArgNode x : args) split(x, c, s, l, d); return true;
      case OPCODE_bf: { List<Scope> b = new ArrayList<>(); if (!idle(() -> b.addAll(bindings(a, c, s))) || b.size() > PIECES - l.size()) return false; members(a, c, b); for (Scope x : b) split(args[0], x, s, l, d); return true; }
      case OPCODE_in: { V[] v = {null, null}; if (!idle(() -> { v[0] = eval(args[0], c, s, null); v[1] = eval(args[1], c, s, null); })) return false; return among(v[0], v[1], e, c, l); }
      default: return false;
    }
  }
  /** Runs something that must not write anything. False if it does, or asks. */
  private boolean idle(Runnable r) { int had = code.size; return code.attempt(() -> { r.run(); if (code.size != had) throw ask("something that takes work"); }); }
  /** The same for a function or record that is a member of a set of all of them: each of its values has to be in a set. False if this is something else. */
  private boolean among(V x, V s, SemanticNode e, Scope c, List<Piece> l) {
    if (!(x instanceof V.Fcn)) return false; V.Fcn f = (V.Fcn) x; if (l.size() + f.vals.length > PIECES) return false; V[] in = new V[f.vals.length];
    if (s instanceof V.Lots && ((V.Lots) s).kind == V.Lots.FUNCTIONS) { V.Lots w = (V.Lots) s; if (!idle(() -> { if (!code.is(equal(domain(f), w.parts[0]), 1)) throw ask("another domain"); })) return false; Arrays.fill(in, w.parts[1]); }
    else if (s instanceof V.Known || s instanceof V.Other) {
      Value v = value(s);
      if (v instanceof SetOfFcnsValue) { SetOfFcnsValue w = (SetOfFcnsValue) v; if (!plain(w.domain) || !idle(() -> { if (!code.is(equal(domain(f), known(w.domain)), 1)) throw ask("another domain"); })) return false; Arrays.fill(in, known(w.range)); }
      else if (v instanceof SetOfRcdsValue) { SetOfRcdsValue w = (SetOfRcdsValue) v; if (f.kind != V.RECORD || f.vals.length != w.names.length) return false; for (int i = 0; i < in.length; i++) { if (!((StringValue) f.dom[i]).val.equals(w.names[i])) return false; in[i] = known(w.values[i]); } }
      else return false;
    } else return false;
    for (int i = 0; i < in.length; i++) { V y = f.vals[i], t = in[i]; int had = l.size(); boolean good = false; try { good = among(y, t, e, c, l); } catch (Code.Ask q) { } if (good) continue; while (l.size() > had) l.remove(l.size() - 1); l.add(new Piece(() -> member(y, t), e, c)); }
    return true;
  }
  /** For each bit the registers with words of the state `s` that its conditions can depend on; null for a bit without one. Those that have to be looked at each time have register 0, which has no word. */
  BitSet[] reads(Code c, V[] s) {
    if (c.pieces == null) return null; BitSet[] r = new BitSet[BITS], made = new BitSet[BITS];
    for (Piece p : c.pieces) {
      BitSet x = r[p.bit], m = made[p.bit]; if (x == null) { x = r[p.bit] = new BitSet(); m = made[p.bit] = new BitSet(); } if (p.always) { x.set(0); continue; }
      if (p.code != null) { reads(p.code, c, x, m); read(p.result, c, x, m); if (!leaves(p.code)) continue; }
      // Where the code leaves it to TLC, TLC looks at the text, and that can read more than the code has.
      if (history(p.text, p.scope, Collections.newSetFromMap(new IdentityHashMap<>()))) x.set(0); else about(p, s, x);
    }
    // Two parts can use the same object: the value of a name of a LET, an argument, or a member of a set. TLC has one for each state, and what the first part does with it can change it: it sorts it, or lists it, or keeps it as it was written. Then the second part can find something else in it. So all
    // that share an object are looked at together, unless nothing in TLC can change it, see `settled`: the second one if something changes for the first one, and the first one if something changes for the second one, because the code only knows from the first one what TLC has done. Each of them is
    // about all variables in the texts of all of them, also those that its code doesn't have to look at.
    int n = c.pieces.size(); List<Set<Object>> objects = new ArrayList<>(); BitSet[] all = new BitSet[n]; for (Piece p : c.pieces) { Set<Object> o = Collections.newSetFromMap(new IdentityHashMap<>()); objects(p.text, p.scope, o, Collections.newSetFromMap(new IdentityHashMap<>())); objects.add(o); }
    for (int j = 0; j < n; j++) for (int i = 0; i < j; i++) if (shares(objects.get(i), objects.get(j)) && (all[i] == null || all[i] != all[j])) {
      BitSet a = new BitSet(), u = all[i], v = all[j]; for (int k : new int[] {i, j}) if (all[k] != null) a.or(all[k]); else { a.or(r[c.pieces.get(k).bit]); about(c.pieces.get(k), s, a); } all[i] = all[j] = a; for (int k = 0; k < n; k++) if (all[k] != null && (all[k] == u || all[k] == v)) all[k] = a;
    }
    for (int j = 0; j < n; j++) if (all[j] != null) r[c.pieces.get(j).bit].or(all[j]);
    return r;
  }
  /** All variables in the text of a condition. */
  private void about(Piece p, V[] s, BitSet x) { BitSet v = new BitSet(); if (!variables(p.text, p.scope, v, Collections.newSetFromMap(new IdentityHashMap<>()))) x.set(0); else for (int i = v.nextSetBit(0); i >= 0; i = v.nextSetBit(i + 1)) for (int q : V2.registers(s[i], new ArrayList<>())) x.set(q); }
  private static boolean shares(Set<Object> a, Set<Object> b) { return !a.isEmpty() && !b.isEmpty() && (a.contains(ANY) || b.contains(ANY) || !Collections.disjoint(a, b)); }
  /** Stands for objects of which nobody knows which ones they are. */ private static final Object ANY = new Object();
  /** For the values that stand for the names of a quantifier over parts of an invariant: the objects in them that TLC can still change. */ private final Map<Object, Set<Object>> loose = new IdentityHashMap<>();
  /** Each member is an object of its own, and what its set needs can be a part of several of them. */
  private void members(OpApplNode e, Scope c, List<Scope> bindings) {
    ExprNode[] d = e.getBdedQuantBounds(); for (int i = 0; i < d.length; i++) {
      boolean good = settled(d[i], c); Set<Object> of = Collections.newSetFromMap(new IdentityHashMap<>()); if (!good) objects(d[i], c, of, Collections.newSetFromMap(new IdentityHashMap<>())); List<FormalParamNode> names = Arrays.asList(e.getBdedQuantSymbolLists()[i]);
      for (Scope b : bindings) for (Scope x = b; x != c; x = x.next) if (names.contains(x.name)) { Set<Object> o = loose.computeIfAbsent(x.value, k -> Collections.newSetFromMap(new IdentityHashMap<>())); if (!good && !rigid((V) x.value)) { o.addAll(of); o.add(x.value instanceof V.Known ? ((V.Known) x.value).v : x.value); } }
    }
  }
  /** Whether there is nothing in a value that somebody could sort or list. */
  private static boolean rigid(V v) { if (v instanceof V.Known) return ((V.Known) v).own == null && rigid(((V.Known) v).v); if (v instanceof V.Fcn && ((V.Fcn) v).kind == V.TUPLE) { for (V x : ((V.Fcn) v).vals) if (!rigid(x)) return false; return true; } return v instanceof V.Int || v instanceof V.Bool || v instanceof V.Str || v instanceof V.Mod || v instanceof V.Range; }
  private static boolean rigid(Value v) { if (v instanceof TupleValue) { for (Value x : ((TupleValue) v).elems) if (!rigid(x)) return false; return true; } return v instanceof IntValue || v instanceof BoolValue || v instanceof StringValue || v instanceof ModelValue || v instanceof IntervalValue; }
  /** The objects that TLC has for one state in what an expression needs, and that it can still change. What a name needs counts, too, also if its own value does not: to work out `Cardinality(q)`, TLC sorts q. */
  private void objects(SemanticNode e, Scope c, Set<Object> r, Set<Object> seen) {
    Uses u; Needs n; try { u = uses(e); n = needs(u, c); } catch (Code.Ask x) { r.add(ANY); return; } if (u.strange) r.add(ANY);
    for (Scope b : n.bound) if (b.value instanceof Lazy) { if (!seen.add(b.value)) continue; Lazy z = (Lazy) b.value; if (!settled(z)) r.add(z); objects(z.expr, z.scope, r, seen); } else if (b.value instanceof V) { Set<Object> o = loose.get(b.value); if (o != null) r.addAll(o); else if (!settled((V) b.value)) r.add(b.value); }
  }
  private boolean settled(Lazy z) { if (z.settled == 0) { z.settled = 2; z.settled = (byte) (settled(z.expr, z.scope) ? 1 : 2); } return z.settled == 1; }
  /** The same for the value of a name. */
  private boolean settled(V v) { Set<Object> o = loose.get(v); return o != null ? o.isEmpty() : rigid(v) || v instanceof V.Known && ((V.Known) v).own == null && plain(((V.Known) v).v); }
  /** So many parts of definitions are looked at for one of them. What is longer can change. */ private int patience; private static final int PATIENCE = 3000;
  private boolean settled(SemanticNode e, Scope c) { int had = patience; patience = PATIENCE; try { return settled(e, c, 0); } finally { patience = had; } }
  /**
   * Whether it is certain that nothing in TLC can change the object that an expression gives, in an invariant: a number, a string, a boolean or a model value; an interval; what comes out of the state, because TLC has sorted and listed all of that for the fingerprint; a constant that is sorted and listed
   * already; a tuple of these; and what EXCEPT makes of one of these with others. All else can change: also `{2, 1}`, a record or a function are only sorted when somebody asks for it, and are looked through in another way before that. What is not known here can change.
   */
  private boolean settled(SemanticNode e, Scope c, int d) {
    if (d > 40 || --patience < 0) return false; try { switch (e.getKind()) {
      case ASTConstants.NumeralKind: case ASTConstants.DecimalKind: case ASTConstants.StringKind: return true;
      case ASTConstants.LabelKind: return settled(((LabelNode) e).getBody(), c, d + 1);
      case ASTConstants.LetInKind: return settled(((LetInNode) e).getBody(), lets((LetInNode) e, c), d + 1);
      case ASTConstants.SubstInKind: return settled(((SubstInNode) e).getBody(), subst(((SubstInNode) e).getSubsts(), c), d + 1);
      case ASTConstants.AtNodeKind: return c.lookup(EXCEPT_AT) == ANY; // only stands there if the function is one of these
      case ASTConstants.OpApplKind: break; default: return false;
    } OpApplNode a = (OpApplNode) e; ExprOrOpArgNode[] x = a.getArgs(); int op = BuiltInOPs.getOpCode(a.getOperator().getName());
    if (op == 0) {
      Object v = lookup(a.getOperator(), c); if (v instanceof SymbolNode && ((SymbolNode) v).getKind() == ASTConstants.VariableDeclKind) return ((SymbolNode) v).getName().getVarLoc() >= 0; if (v instanceof Lazy) return settled((Lazy) v);
      if (v instanceof V) return settled((V) v); if (v instanceof OpValue) return settled(QuietTool.method(v), x, c, d);
      if (v instanceof Value) return plain((Value) v); if (!(v instanceof OpDefNode)) return false; OpDefNode f = (OpDefNode) v; op = BuiltInOPs.getOpCode(f.getName()); if (op == 0) return !loops(f) && settled(f.getBody(), call(f, x, c), d + 1);
    }
    switch (op) {
      case OPCODE_eq: case OPCODE_noteq: case OPCODE_lnot: case OPCODE_land: case OPCODE_lor: case OPCODE_implies: case OPCODE_equiv: case OPCODE_cl: case OPCODE_dl: case OPCODE_in: case OPCODE_notin: case OPCODE_subseteq: case OPCODE_be: case OPCODE_bf: case OPCODE_enabled: case OPCODE_neg: return true;
      case OPCODE_se: return x.length == 0;
      case OPCODE_tup: return settled(x, 0, c, d);
      case OPCODE_fa: case OPCODE_rs: case OPCODE_domain: case OPCODE_nop: return x[0] instanceof ExprNode && settled((ExprNode) x[0], c, d + 1);
      case OPCODE_ite: return settled(x, 1, c, d);
      case OPCODE_case: for (ExprOrOpArgNode y : x) if (!settled(((OpApplNode) y).getArgs(), 1, c, d)) return false; return true;
      case OPCODE_bc: { ExprNode[] b = a.getBdedQuantBounds(); if (b == null) return false; for (ExprNode y : b) if (!settled(y, c, d + 1)) return false; return b.length == 1 && a.getBdedQuantSymbolLists()[0].length == 1; }
      case OPCODE_exc: if (!settled(x, 0, 1, c, d)) return false; for (int i = 1; i < x.length; i++) if (!settled(((OpApplNode) x[i]).getArgs(), 1, 2, c.cons(EXCEPT_AT, ANY), d)) return false; return true;
      default: return false;
    } } catch (Code.Ask y) { return false; }
  }
  private boolean settled(ExprOrOpArgNode[] x, int from, Scope c, int d) { return settled(x, from, x.length, c, d); }
  private boolean settled(ExprOrOpArgNode[] x, int from, int to, Scope c, int d) { for (int i = from; i < to; i++) if (!(x[i] instanceof ExprNode) || !settled((ExprNode) x[i], c, d + 1)) return false; return true; }
  /** The same for what an operator in Java gives back. */
  private boolean settled(String f, ExprOrOpArgNode[] x, Scope c, int d) {
    String m = f.substring(0, Math.max(0, f.lastIndexOf('.'))), o = f.substring(f.lastIndexOf('.') + 1); if (m.equals("tlc2.module.Naturals") || m.equals("tlc2.module.Integers") || f.equals("tlc2.module.FiniteSets.Cardinality") || f.equals("tlc2.module.FiniteSets.IsFiniteSet") || f.equals("tlc2.module.TLC.ToString")) return true;
    return m.equals("tlc2.module.Sequences") && (o.equals("Len") || (o.equals("Head") || o.equals("Tail") || o.equals("Append") || o.equals("Concat") || o.equals("SubSeq")) && settled(x, 0, c, d));
  }
  /** Whether there is a constant in it that TLC may list later: what TLC says about it can be something else from then on, whatever the state is. */
  private boolean history(SemanticNode e, Scope c, Set<Object> seen) {
    Uses u = uses(e); for (SymbolNode n : u.names.keySet()) if (n.getKind() != ASTConstants.VariableDeclKind && BuiltInOPs.getOpCode(n.getName()) == 0) { Object v = tool.lookup(n, Context.Empty, false); if (QuietTool.gets(v) || v instanceof Value && !(v instanceof OpValue) && !plain((Value) v)) return true; }
    Needs n; try { n = needs(u, c); } catch (Code.Ask x) { return true; } for (Scope b : n.bound) if (b.value instanceof Lazy ? seen.add(b.value) && history(((Lazy) b.value).expr, ((Lazy) b.value).scope, seen) : b.value instanceof V && !plain((V) b.value)) return true; return false;
  }
  /** Whether a piece of code can leave something to TLC. */
  static boolean leaves(Code.Text l) { if (l != null) for (Code.Ins i = l.first; i != null; i = i == l.last ? null : i.next) if (i.op == Code.ASK || leaves(i.yes) || leaves(i.no)) return true; return false; }
  /** A register that a condition reads: a word of the state, or a number, or something that was made for conditions with the same bit. For anything else nobody knows what it is about. */
  private static void read(int r, Code c, BitSet x, BitSet made) { if (r < c.inputs - (c.level > 0 ? 2 : 1)) x.set(r); else if (!made.get(r) && !c.consts.containsKey(r)) x.set(0); }
  private static void reads(Code.Text l, Code c, BitSet x, BitSet made) {
    if (l != null) for (Code.Ins i = l.first; i != null; i = i == l.last ? null : i.next) switch (i.op) {
      case Code.CONST: made.set(i.to); break;
      case Code.ASK: break;
      case Code.EMIT: case Code.TRY: case Code.RESULT: case Code.RETURN: x.set(0); break; // there are none in a condition
      case Code.IF: read(i.a, c, x, made); reads(i.yes, c, x, made); reads(i.no, c, x, made); break;
      case Code.LOOP: read(i.a, c, x, made); made.set(i.to); reads(i.yes, c, x, made); break;
      // Behind a call the code can always ask, so all variables of the text count anyway, see `reads` above.
      case Code.CALL: for (int r : i.in) read(r, c, x, made); made.set(i.to); made.set(i.a, i.a + i.f.results); break;
      case Code.MOVE: read(i.a, c, x, made); made.set((int) i.k); break;
      case Code.PICK: read(i.c, c, x, made); // and the other two
      default: read(i.a, c, x, made); if (i.op != Code.COUNT) read(i.b, c, x, made); made.set(i.to);
    }
  }
  /** The variables that an expression can read, also in what its names stand for. False if that is not known. */
  private boolean variables(SemanticNode e, Scope c, BitSet r, Set<Object> seen) {
    Needs n; try { n = needs(uses(e), c); } catch (Code.Ask x) { return false; } for (SymbolNode v : n.vars) { int k = v.getName().getVarLoc(); if (k < 0) return false; r.set(k); }
    for (Scope b : n.bound) if (b.value instanceof Lazy) { if (seen.add(b.value) && !variables(((Lazy) b.value).expr, ((Lazy) b.value).scope, r, seen)) return false; } else if (b.value instanceof V ? !fixed((V) b.value) : !(b.value instanceof Value || b.value instanceof OpDefNode)) return false;
    return true;
  }
  static boolean TLCGlobals_warn() { return tlc2.TLCGlobals.warn; }

  void appl(OpApplNode e, Rest rest, Scope c, V[] now) {
    ExprOrOpArgNode[] args = e.getArgs();
    int op = BuiltInOPs.getOpCode(e.getOperator().getName());
    if (op == 0) {
      Object v = lookup(e.getOperator(), c);
      if (v instanceof OpDefNode) {
        OpDefNode d = (OpDefNode) v;
        op = BuiltInOPs.getOpCode(d.getName());
        if (op == 0) {
          if (!loops(d)) { next(d.getBody(), rest, call(d, args, c), now); return; }
          if (once(e, c, 0) && !turned) { given(e, rest, c, now); return; } again(d, () -> { next(d.getBody(), rest, call(d, args, c), now); return null; }); return;
        }
      } else if (v instanceof Lazy) { Lazy z = (Lazy) v; use(z, true); next(z.expr, rest, z.scope, now); return; }
      else { given(e, rest, c, now); return; }
    }
    switch (op) {
      case OPCODE_cl: case OPCODE_land: {
        Rest r = rest;
        for (int i = args.length - 1; i > 0; i--) r = new Rest(args[i], c, r, PRED);
        next(args[0], r, c, now);
        return;
      }
      case OPCODE_dl: case OPCODE_lor: if (counted(e, rest, c, now)) return; for (ExprOrOpArgNode a : args) alone(() -> next(a, rest, c, now)); return;
      case OPCODE_be: {
        // What comes behind does not see the witness, so each of them makes the same next states: they are counted, and all that comes is written once. Nothing else can happen on the way to them.
        // Ported from blood-tla (https://github.com/BeLazy167/blood-tla), Copyright (c) 2026 BeLazy167, MIT license, see spec/LICENSE-blood-tla: `N_EX` of `step`, `witnesses` and `go_on_times` in src/code.blood.
        if (once(args[0], c, 0)) { boolean turn = turned; V[] d = through(e, c, s0(now), s1(now)); V.Set t = bits(e, d); int[] n = {0}; if (t != null && code.attempt(() -> { Pass p = passing(e, c, t, s0(now), s1(now), true, false, turn, 8 * t.list.length); if (p == null) throw BRANCH; n[0] = count(p.words()); })) { times(n[0], () -> go(rest, now)); return; } }
        each(e, c, s0(now), s1(now), s -> next(args[0], rest, s, now)); return;
      }
      case OPCODE_bf: {
        List<Name> b = bounds(e, through(e, c, s0(now), s1(now))); List<Scope> l = new ArrayList<>(); boolean known = size(b) <= 5000;
        if (known) for (Name x : b) for (int i = 0; i < x.bound.size(); i++) known &= code.is(x.bound.there(i), 1);
        if (!known) {
          if (level(e, c, 0) >= LevelConstants.ActionLevel) throw ask("a set that is not known"); boolean one = once(e, c, 0); int w = ways(e, c, s0(now), s1(now));
          if (one) code.when(w, () -> go(rest, now)); else times(w, () -> go(rest, now)); return;
        }
        walk(b, b.size() - 1, c, code.constant(1), new Integer[b.size()], (s, in) -> l.add(s));
        if (l.isEmpty()) { go(rest, now); return; } if (l.size() > 2) every(e, c, s0(now), s1(now));
        Rest r = rest;
        for (int i = 1; i < l.size(); i++) r = new Rest(args[0], l.get(i), r, PRED);
        next(args[0], r, l.get(0), now);
        return;
      }
      case OPCODE_ite: { if (counted(e, rest, c, now)) return; int k = truth(args[0], c, s0(now), s1(now)); either(k, () -> next(args[1], rest, c, now), () -> next(args[2], rest, c, now)); return; }
      case OPCODE_case: if (counted(e, rest, c, now)) return; cases(args, 0, null, c, s0(now), s1(now), a -> next(a, rest, c, now)); return;
      case OPCODE_eq: case OPCODE_in: case OPCODE_subseteq: {
        int x = initial ? variable(args[0], c) : primed(args[0], c);
        if (x < 0) { given(e, rest, c, now); return; }
        if (now[x] != null) { V v = eval(args[1], c, s0(now), s1(now)); int k = op == OPCODE_eq ? equal(now[x], v) : op == OPCODE_in ? member(now[x], v) : subset(now[x], v); code.when(k, () -> go(rest, now)); return; }
        if (op == OPCODE_eq) { V v = toward(shapes == null ? null : shapes[x], () -> eval(args[1], c, s0(now), s1(now))); near(x, v); V[] n = now.clone(); n[x] = v; go(rest, n); return; }
        Consumer<V> then = y -> { V[] n = now.clone(); n[x] = y; go(rest, n); }; if (op == OPCODE_in && (initial ? through(x, args[1], c, now, rest, then) : rounds(x, args[1], c, now, rest))) return;
        V v = op == OPCODE_in ? ordered(args[1], c, s0(now), s1(now), shapes == null ? null : shapes[x]) : subsets(told(eval(args[1], c, s0(now), s1(now))));
        if (initial) { elements(v, then); return; } elements(v, y -> { near(x, y); V[] n = now.clone(); n[x] = y; go(rest, n); });
        return;
      }
      case OPCODE_implies: { if (counted(e, rest, c, now)) return; int k = truth(args[0], c, s0(now), s1(now)); either(k, () -> next(args[1], rest, c, now), () -> go(rest, now)); return; }
      case OPCODE_unchanged: if (initial) throw ask("a step as an initial predicate", true); unchanged(args[0], rest, c, now); return;
      case OPCODE_aa: if (initial) throw ask("a step as an initial predicate", true); next(args[0], new Rest(args[1], c, rest, CHANGED), c, now); return;
      case OPCODE_sa: if (initial) throw ask("a step as an initial predicate", true); alone(() -> next(args[0], rest, c, now)); alone(() -> unchanged(args[1], rest, c, now)); return;
      case OPCODE_nop: next(args[0], rest, c, now); return;
      case OPCODE_fa: { if (initial || level(args[0], c, 0) >= LevelConstants.ActionLevel) throw ask("a function with an action in it"); given(e, rest, c, now); return; }
      case OPCODE_cdot: throw ask("operator " + op + " as an action", true);
      default: given(e, rest, c, now);
    }
  }
  /**
   * A condition with several ways to come through it: each of them does the rest of the action once more, and always the same. So where copies of all that got too long, the ways are counted, and the rest is written once, as for the witnesses of \E. Several such conditions behind each other
   * would else have a copy for each way through all of them.
   */
  private boolean counted(OpApplNode e, Rest rest, Scope c, V[] now) {
    if (hard == 0 || initial || rest == null || level(e, c, 0) >= LevelConstants.ActionLevel) return false; int[] n = {0}; if (!code.attempt(() -> n[0] = ways(e, c, s0(now), s1(now)))) return false; times(n[0], () -> go(rest, now)); return true;
  }
  /**
   * How often TLC comes through a condition in an action, one without primes: once for each part of a disjunction that holds, and each time it does again what is left of the action. The order is that
   * of `getNextStates`, and it ends where nothing holds, so what fails behind that does not come.
   */
  private int ways(SemanticNode e, Scope c, V[] s0, V[] now) {
    if (e instanceof LabelNode) return ways(((LabelNode) e).getBody(), c, s0, now);
    if (e instanceof LetInNode) return ways(((LetInNode) e).getBody(), here == null ? anew((LetInNode) e, c) : lets((LetInNode) e, c), s0, now); // in ENABLED, TLC keeps what a name stands for
    if (e instanceof SubstInNode) return ways(((SubstInNode) e).getBody(), subst(((SubstInNode) e).getSubsts(), c), s0, now);
    if (!(e instanceof OpApplNode)) return truth(e, c, s0, now);
    OpApplNode a = (OpApplNode) e; ExprOrOpArgNode[] args = a.getArgs(); int op = BuiltInOPs.getOpCode(a.getOperator().getName());
    if (op == 0) { Object v = lookup(a.getOperator(), c); if (v instanceof Lazy) { use((Lazy) v, true); return ways(((Lazy) v).expr, ((Lazy) v).scope, s0, now); } if (!(v instanceof OpDefNode)) return truth(e, c, s0, now); OpDefNode d = (OpDefNode) v; op = BuiltInOPs.getOpCode(d.getName()); if (op == 0) { if (loops(d)) { if (once(e, c, 0) && !turned) return truth(e, c, s0, now); return num(again(d, () -> new V.Int(ways(d.getBody(), call(d, args, c), s0, now)))); } return ways(d.getBody(), call(d, args, c), s0, now); } }
    switch (op) {
      case OPCODE_cl: case OPCODE_land: { int r = ways(args[0], c, s0, now); for (int i = 1; i < args.length; i++) { int j = i, k = r; r = lazily(some(k), () -> few(code.op(Code.MUL, k, ways(args[j], c, s0, now))), 0); } return r; }
      case OPCODE_dl: case OPCODE_lor: { int r = code.constant(0); for (ExprOrOpArgNode x : args) r = few(code.op(Code.ADD, r, ways(x, c, s0, now))); return r; }
      case OPCODE_be: {
        // Each witness is one way, so their bits are counted if nothing else can happen on the way to them.
        V[] d = through(a, c, s0, now); V.Set t = bits(a, d); int[] n = {0}; boolean one = t != null && once(args[0], c, 0), turn = turned; if (one && code.attempt(() -> { Pass p = passing(a, c, t, s0, now, true, false, turn, 8 * t.list.length); if (p == null) throw BRANCH; n[0] = count(p.words()); })) return n[0];
        List<Name> b = bounds(a, d); int x = code.cell(code.constant(0)); walk(a, b, c, (s, in) -> code.when(in, () -> { int w = ways(args[0], s, s0, now); code.set(x, few(code.op(Code.ADD, code.get(x), w))); })); return code.get(x); }
      case OPCODE_bf: {
        // The first binding, and then the others from the last one to the second. A bound can have places for more than what is there now, but its first place is always there: that of the empty set.
        V[] d = through(a, c, s0, now); List<Name> b = bounds(a, d); if (b.size() != 1) throw ask("sets that are not known"); Name x = b.get(0); int size = x.bound.size(), had = code.effects; int[] all = {0}; boolean seen = perhaps(args[0], c);
        // If nothing can fail in any of them, their order does not matter.
        if (size >= 0 && size <= 64 && code.attempt(() -> { int r = code.constant(1); for (int i = 0; i < size; i++) { int in = x.bound.there(i); if (code.is(in, 0)) continue; int j = i; int[] k = {0}; perhaps(seen, () -> k[0] = ways(args[0], bind(c, x, x.bound.value(j)), s0, now)); r = few(code.op(Code.MUL, r, code.pick(in, k[0], code.constant(1)))); if (code.effects != had) throw BRANCH; } all[0] = r; })) return all[0];
        if (size != 1 && size != 2 && here == null) every(a, c, s0, now);
        boolean there = size > 0 && size <= 64; for (int i = 0; i < size && there; i++) there = code.is(x.bound.there(i), 1);
        if (there && code.attempt(() -> { int r = ways(args[0], bind(c, x, x.bound.value(0)), s0, now); for (int i = size - 1; i > 0; i--) { int k = r, j = i; r = lazily(some(k), () -> few(code.op(Code.MUL, k, ways(args[0], bind(c, x, x.bound.value(j)), s0, now))), 0); } all[0] = r; })) return all[0];
        // The same for places of which some have no member: the first one that is there can stand anywhere.
        Bound y = d[0] instanceof V.Set || d[0] instanceof V.Few && !((V.Few) d[0]).row() ? new Places(box(d[0])) : x.bound;
        int n = y.count(), r = code.cell(code.constant(1)), zero = code.constant(0);
        code.loop(n, i -> { int at = code.pick(code.op(Code.EQ, i, zero), zero, code.op(Code.SUB, n, i)); code.when(code.and(y.here(at), some(code.get(r))), () -> { int w = ways(args[0], bind(c, x, y.at(at)), s0, now); code.set(r, few(code.op(Code.MUL, code.get(r), w))); }); });
        return code.get(r);
      }
      case OPCODE_ite: return num(choose(truth(args[0], c, s0, now), () -> new V.Int(ways(args[1], c, s0, now)), () -> new V.Int(ways(args[2], c, s0, now))));
      case OPCODE_implies: return num(choose(truth(args[0], c, s0, now), () -> new V.Int(ways(args[1], c, s0, now)), () -> new V.Int(code.constant(1))));
      case OPCODE_case: { int[] r = {code.cell(code.constant(0))}; cases(args, 0, null, c, s0, now, x -> code.set(r[0], ways(x, c, s0, now))); return code.get(r[0]); }
      case OPCODE_nop: return ways(args[0], c, s0, now);
      case OPCODE_sa: case OPCODE_aa: case OPCODE_unchanged: case OPCODE_cdot: throw ask("a step inside of a condition");
      default: return truth(e, c, s0, now);
    }
  }
  private int some(int n) { return code.not(code.op(Code.EQ, n, code.constant(0))); }
  /** Does something as often as a register says. */
  private void times(int n, Runnable r) { long[] s = code.span(n); if (s != null && s[0] >= 0 && s[1] <= 1) code.when(n, () -> alone(r)); else code.loop(n, i -> alone(r)); }
  /** A number of ways. Two of them always have room in one register, multiplied or added. Nobody waits for more than that. */
  private int few(int n) { long[] s = code.span(n); if (s == null || s[1] > Integer.MAX_VALUE) code.need(code.op(Code.LT, n, code.constant(1L << 31)), "more ways than anybody can wait for"); return n; }
  private final Set<Object> met = Collections.newSetFromMap(new IdentityHashMap<>());
  /**
   * Whether something in an action is only a condition: no variable gets a value in it, and there are not several ways to do it. Afterwards, `turned` says whether there is a \A in it, or a function in a LET: TLC goes through that in the order of `ways`, and not in the
   * one of `truth`, which ends at the first member that is FALSE. An error or a print of another member would be missing.
   */
  private boolean turned;
  private boolean once(SemanticNode e, Scope c, int d) {
    if (d > 40) return false; if (d == 0) { met.clear(); turned = false; if (level(e, c, 0) >= LevelConstants.ActionLevel) return false; }
    if (e instanceof LabelNode) return once(((LabelNode) e).getBody(), c, d + 1);
    // The names of a LET are worked out again wherever they are used, see `anew`: with a function in one, that is something else than in `truth`.
    if (e instanceof LetInNode) { Scope in = lets((LetInNode) e, c); for (Scope x = in; x != c; x = x.next) turned |= makes((Lazy) x.value); return once(((LetInNode) e).getBody(), in, d + 1); }
    if (e instanceof SubstInNode) return once(((SubstInNode) e).getBody(), subst(((SubstInNode) e).getSubsts(), c), d + 1);
    if (!(e instanceof OpApplNode)) return true; OpApplNode a = (OpApplNode) e; ExprOrOpArgNode[] args = a.getArgs(); int op = BuiltInOPs.getOpCode(a.getOperator().getName());
    if (op == 0) { Object v = lookup(a.getOperator(), c); if (v instanceof Lazy) return once(((Lazy) v).expr, ((Lazy) v).scope, d + 1); if (!(v instanceof OpDefNode)) return v instanceof V || v instanceof Value || v instanceof OpDeclNode; op = BuiltInOPs.getOpCode(((OpDefNode) v).getName()); if (op == 0) {
      OpDefNode f = (OpDefNode) v; if (!loops(f)) return once(f.getBody(), call(f, args, c), d + 1);
      // Inside of itself it has one way if all that it passes on has one: the next round gets that in place of its arguments, and what an argument is differs from call to call.
      if (!met.add(f)) { for (ExprOrOpArgNode x : args) if (x instanceof OpArgNode || !once(x, c, d + 1)) return false; return true; }
      try { return once(f.getBody(), call(f, args, c), d + 1); } finally { met.remove(f); }
    } }
    switch (op) {
      case OPCODE_dl: case OPCODE_lor: case OPCODE_be: case OPCODE_sa: case OPCODE_aa: case OPCODE_unchanged: case OPCODE_cdot: return false;
      case OPCODE_cl: case OPCODE_land: case OPCODE_bf: case OPCODE_nop: turned |= op == OPCODE_bf; for (ExprOrOpArgNode x : args) if (!once(x, c, d + 1)) return false; return true;
      case OPCODE_eq: case OPCODE_in: case OPCODE_subseteq: return !initial || variable(args[0], c) < 0; // it can give a variable its value
      case OPCODE_ite: return once(args[1], c, d + 1) && once(args[2], c, d + 1);
      case OPCODE_implies: return once(args[1], c, d + 1);
      case OPCODE_case: for (ExprOrOpArgNode x : args) if (!once(((OpApplNode) x).getArgs()[1], c, d + 1)) return false; return true;
      default: return true;
    }
  }
  /** One way of several: what can't be compiled in it asks where it stands. */
  void alone(Runnable r) { try { r.run(); } catch (Code.Ask e) { code.ask(e); } }
  void either(int k, Runnable yes, Runnable no) {
    if (code.is(k, 1)) { yes.run(); return; }
    if (code.is(k, 0)) { no.run(); return; }
    Code.Text a = code.block(yes), b = code.block(no);
    code.branch(k, a, b);
  }
  void cases(ExprOrOpArgNode[] args, int i, ExprOrOpArgNode other, Scope c, V[] s0, V[] s1, Consumer<SemanticNode> then) {
    if (i == args.length) { if (other == null) throw ask("CASE without a true condition", true); then.accept(other); return; }
    ExprOrOpArgNode[] p = ((OpApplNode) args[i]).getArgs();
    if (p[0] == null) { cases(args, i + 1, p[1], c, s0, s1, then); return; }
    int k = truth(p[0], c, s0, s1);
    either(k, () -> then.accept(p[1]), () -> cases(args, i + 1, other, c, s0, s1, then));
  }

  /** The place of the variable that `x'` names, or -1. */
  int primed(SemanticNode e, Scope c) {
    if (e instanceof LabelNode) return primed(((LabelNode) e).getBody(), c);
    if (e instanceof LetInNode) return primed(((LetInNode) e).getBody(), lets((LetInNode) e, c));
    if (e instanceof SubstInNode) return primed(((SubstInNode) e).getBody(), subst(((SubstInNode) e).getSubsts(), c));
    if (!(e instanceof OpApplNode)) return -1;
    OpApplNode a = (OpApplNode) e;
    if (BuiltInOPs.getOpCode(a.getOperator().getName()) == OPCODE_prime) return variable(a.getArgs()[0], c);
    if (a.getOperator().getArity() != 0) return -1;
    Object v = lookup(a.getOperator(), c);
    return v instanceof Lazy ? primed(((Lazy) v).expr, ((Lazy) v).scope) : v instanceof OpDefNode ? primed(((OpDefNode) v).getBody(), c) : -1;
  }
  int variable(SemanticNode e, Scope c) {
    if (e instanceof LabelNode) return variable(((LabelNode) e).getBody(), c);
    if (e instanceof LetInNode) return variable(((LetInNode) e).getBody(), lets((LetInNode) e, c));
    if (e instanceof SubstInNode) return variable(((SubstInNode) e).getBody(), subst(((SubstInNode) e).getSubsts(), c));
    if (!(e instanceof OpApplNode) || ((OpApplNode) e).getOperator().getArity() != 0) return -1;
    SymbolNode n = ((OpApplNode) e).getOperator();
    Object v = lookup(n, c);
    if (v instanceof Lazy) return variable(((Lazy) v).expr, ((Lazy) v).scope);
    if (v instanceof OpDefNode) return variable(((OpDefNode) v).getBody(), c);
    return n.getKind() == ASTConstants.VariableDeclKind && v == n ? n.getName().getVarLoc() : -1;
  }
  /** Whether an expression is nothing but variables, by themselves or in tuples, and names for these. */
  private boolean variables(SemanticNode e, Scope c, int d) {
    if (variable(e, c) >= 0) return true; if (d > 20 || !(e instanceof OpApplNode)) return false; OpApplNode a = (OpApplNode) e; int op = BuiltInOPs.getOpCode(a.getOperator().getName());
    if (op == OPCODE_tup) { for (ExprOrOpArgNode y : a.getArgs()) if (!variables(y, c, d + 1)) return false; return true; } if (op != 0 || a.getArgs().length > 0) return false;
    Object v = lookup(a.getOperator(), c); return v instanceof OpDefNode ? variables(((OpDefNode) v).getBody(), c, d + 1) : v instanceof Lazy && variables(((Lazy) v).expr, ((Lazy) v).scope, d + 1);
  }
  void unchanged(SemanticNode e, Rest rest, Scope c, V[] now) {
    int x = variable(e, c);
    if (x >= 0) {
      if (now[x] == null) { V[] n = now.clone(); n[x] = old[x]; go(rest, n); return; }
      int k = equal(old[x], now[x]);
      either(k, () -> go(rest, now), () -> { throw ask("a changed variable that is UNCHANGED", true); });
      return;
    }
    if (e instanceof OpApplNode) {
      OpApplNode a = (OpApplNode) e;
      ExprOrOpArgNode[] args = a.getArgs();
      if (BuiltInOPs.getOpCode(a.getOperator().getName()) == OPCODE_tup) {
        if (args.length == 0) { go(rest, now); return; }
        if (fair && !initial && unsure == null && !variables(a, c, 0)) unsure = "UNCHANGED of a tuple with something else than variables";
        Rest r = rest;
        for (int i = args.length - 1; i > 0; i--) r = new Rest(args[i], c, r, UNCHANGED);
        unchanged(args[0], r, c, now);
        return;
      }
      if (args.length == 0 && BuiltInOPs.getOpCode(a.getOperator().getName()) == 0) {
        Object v = lookup(a.getOperator(), c);
        if (v instanceof OpDefNode) { unchanged(((OpDefNode) v).getBody(), rest, c, now); return; }
        if (v instanceof Lazy) { unchanged(((Lazy) v).expr, rest, ((Lazy) v).scope, now); return; }
      }
    }
    int k = equal(eval(e, c, old, null), eval(e, c, now, null));
    code.when(k, () -> go(rest, now));
  }

  // ---------------------------------------------------------------- initial states

  /**
   * Whether the initial predicate is written. It is done like an action, but there is no state in front of the new one, and names without a prime are those of the new one.
   *
   * Ported from blood-tla (https://github.com/BeLazy167/blood-tla), Copyright (c) 2026 BeLazy167, MIT license, see spec/LICENSE-blood-tla: `INITIALLY`, `go_through`, `go_through_all`, `go_through_one`, `members`, `begin_rounds` and the limits here, from src/code.blood.
   */
  private boolean initial; private V[] s0(V[] now) { return initial ? now : old; } private V[] s1(V[] now) { return initial ? null : now; }
  /** Expressions that are looked at for few initial states: the code runs only once. For more than `MANY_FIRST` it may be as many as for the actions. */ private static final int FEW_LOOKS = 5000, MANY_FIRST = 1000;
  /** Copies of what is left of the predicate, for the members of all sets around a place, above which there are loops. */ private static final int TOO_MANY = 8; private static final long LOTS = 1000000000;
  /** How often a place is reached in the loops around it, how many copies of it there are, and whether there are many states. */ private long times = 1, copies = 1; private boolean many;
  /** The initial states, each of them as often as TLC makes it, and in its order. */
  void first(tlc2.util.Vect<Action> l) {
    initial = true; many = false; times = copies = 1; effort.begin(FEW_LOOKS);
    try { Rest r = null; for (int i = l.size() - 1; i > 0; i--) r = new Rest(l.elementAt(i).pred, scope(l.elementAt(i).con), r, PRED); next(l.elementAt(0).pred, r, scope(l.elementAt(0).con), new V[old.length]); } finally { initial = false; times = copies = 1; }
  }
  /** A set whose members come one after the other: a list of them, or a set of functions, records or tuples with a set for each part. The last part goes fastest. `sets`: several of these, one after the other. */
  private static final class Members1 { /** For `sets`: the set itself. */ Value of; Value[] list; int form; Value[] dom; Members1[] parts, sets; long size() { if (sets != null) { long n = 0; for (Members1 s : sets) n += s.size(); return n; } if (parts == null) return list.length; long n = 1; for (Members1 p : parts) { n *= p.size(); if (n > LOTS) return n; } return n; } }
  /** Sequences of several lengths: UNION {[1..n -> S] : ...}. TLC has the sets in the order of their sizes, which is that of the lengths; two of one length would have members in common. Null if it is something else. */
  private Members1 lengths(UnionValue v) {
    if (!(v.set instanceof SetEnumValue)) return null; TreeMap<Integer, Members1> l = new TreeMap<>(); Value range = null;
    for (Value x : ((SetEnumValue) v.set).elems.toArray()) {
      if (!(x instanceof SetOfFcnsValue)) return null; SetOfFcnsValue f = (SetOfFcnsValue) x; if (range != null && f.range != range && !(plain(f.range) && plain(range) && Questions.alike(f.range, range) && f.range.equals(range))) return null; range = f.range;
      if (!(f.domain instanceof IntervalValue) || ((IntervalValue) f.domain).low != 1 || ((IntervalValue) f.domain).high < 1 || many((IntervalValue) f.domain, LISTED)) return null; Members1 p = parts(f); if (p.parts == null || l.put(((IntervalValue) f.domain).high, p) != null) return null;
    }
    if (l.isEmpty() || l.firstEntry().getValue().size() < 2) return null; Members1 r = new Members1(); r.of = v; r.sets = l.values().toArray(new Members1[0]); return r;
  }
  private Members1 parts(Value v) {
    if (v instanceof UnionValue) { Members1 u = lengths((UnionValue) v); if (u != null) return u; } Members1 r = new Members1(); Value[] p = v instanceof SetOfFcnsValue ? null : v instanceof SetOfRcdsValue ? ((SetOfRcdsValue) v).values : v instanceof SetOfTuplesValue ? ((SetOfTuplesValue) v).sets : new Value[0];
    if (p == null) { Value d = ((SetOfFcnsValue) v).domain; List<Value> l = d instanceof Enumerable ? list(d, true) : null; p = new Value[l == null ? 0 : l.size()]; Arrays.fill(p, ((SetOfFcnsValue) v).range); }
    if (p.length > 0) {
      ValueEnumeration n = ((Enumerable) fresh(v, true)).elements(); Value one = n.nextElement(); if (one == null) { r.list = new Value[0]; return r; } one.deepNormalize(); V.Fcn f = plain(one) ? V2.open(one) : null;
      if (f != null && f.vals.length == p.length) { r.form = f.kind; r.dom = f.dom; r.parts = new Members1[p.length]; for (int i = 0; i < p.length; i++) r.parts[i] = i > 0 && p[i] == p[i - 1] ? r.parts[i - 1] : parts(p[i]); return r; }
    }
    r.list = list(v, false).toArray(new Value[0]); return r;
  }
  /** The member of a list at a place that is known later, in the form that its variable has: a table for each word. */
  private V member(Value[] l, Shape s, int i) {
    if (numbers(l) || s == null || s.holds()) return new Listed(l).at(i); int n = s.words(); long[][] w = new long[n][l.length]; long[] r = new long[n];
    for (int k = 0; k < l.length; k++) { if (!s.write(l[k], r, new int[1], kept)) return new Listed(l).at(i); for (int j = 0; j < n; j++) w[j][k] = r[j]; }
    int[] t = new int[n]; for (int j = 0; j < n; j++) t[j] = code.table(w[j], i); int zero = code.constant(0), from = code.regs;
    for (int y : t) { long[] z = code.span(y); Long k = code.known(y); int o = code.regs++; code.add(new Code.Ins(Code.ADD, o, y, zero, 0, 0)); if (z != null) code.span(o, z[0], z[1]); else if (k != null) code.span(o, k, k); } return s.value(new int[] {from});
  }
  /** Whether each member has a copy of what comes behind it, because there are few. */
  private boolean apiece;
  private void rounds(Members1 p, Shape s, Consumer<V> then) {
    if (p.sets != null) { for (Members1 q : p.sets) rounds(q, s, then); return; }
    if (p.parts != null) { rounds(p, s, 0, new V[p.parts.length], then); return; } int n = p.list.length; if (n == 0) return; if (n == 1) { then.accept(known(p.list[0])); return; }
    if (apiece) { long o = copies; copies = Math.min(copies * n, LOTS); for (Value v : p.list) alone(() -> { then.accept(known(v)); }); copies = o; return; }
    long o = times; times = Math.min(times * n, LOTS); try { code.loop(code.constant(n), i -> then.accept(member(p.list, s, i))); } finally { times = o; }
  }
  private void rounds(Members1 p, Shape s, int i, V[] l, Consumer<V> then) {
    if (i == l.length) { then.accept(new V.Fcn(p.form, p.dom, l.clone())); return; }
    Shape q = s != null && s.kind == Shape.FCN && s.form == p.form && s.parts.length == l.length && V2.same(s.list, p.dom) ? s.parts[i] : null; rounds(p.parts[i], q, v -> { l[i] = v; rounds(p, s, i + 1, l, then); });
  }
  /** Whether a set is made of nothing but lists and intervals. */
  private static boolean flat(Value v) {
    if (v instanceof SetOfFcnsValue) return plain(((SetOfFcnsValue) v).domain) && flat(((SetOfFcnsValue) v).range); Value[] l = v instanceof SetOfRcdsValue ? ((SetOfRcdsValue) v).values : v instanceof SetOfTuplesValue ? ((SetOfTuplesValue) v).sets : null;
    if (l == null) return v instanceof Enumerable && plain(v); for (Value y : l) if (!flat(y)) return false; return true;
  }
  /** `-Dstla.compile.rounds=N`, for tests: loops for a set with more than so many members. */
  private static final int ROUNDS = Integer.getInteger("stla.compile.rounds", LISTED);
  /**
   * The same for x' \in S in an action, for an S that is made of nothing but lists and intervals, such as [1..n -> 1..n]. TLC sorts these lists before it goes through them, so its members come in order and each once, whether somebody has listed S before or not. In loops only if there are
   * more of them than `LISTED`: copies are faster.
   *
   * The design follows blood-tla (https://github.com/BeLazy167/blood-tla), Copyright (c) 2026 BeLazy167, MIT license, see spec/LICENSE-blood-tla: `go_through` and `begin_rounds`, from src/code.blood, which do this for initial states.
   */
  private boolean rounds(int x, SemanticNode e, Scope c, V[] now, Rest rest) {
    if (here != null) return false; Members1 p; Value s; boolean even; try { s = q.constant(this, e, c, s0(now), s1(now), STEPS, control()); if (s == null || plain(s)) return false; even = flat(s); if (!even && !(s instanceof Enumerable && tlc2.value.impl.Filled.quiet(s))) return false; p = parts(s); } catch (Code.Ask y) { return false; }
    long n = p.size(); if (p.parts == null || n <= ROUNDS || n > LOTS || !even && fair) return false; if (n * times > MANY_FIRST && !many) { many = true; effort.left += WORK - FEW_LOOKS; } if (!fair && pruned(p, x, rest, now)) return true; if (!even) return false;
    near(new V.Other(s, null)); boolean was = apiece; apiece = false; try { rounds(p, shapes == null ? null : shapes[x], v -> alone(() -> { V[] m = now.clone(); m[x] = v; go(rest, m); })); } finally { apiece = was; } return true;
  }
  /**
   * x \in S for a variable without a value, where S is known and has many members: a loop for each part of a member. A filter is tested in the loops, and one over another filter behind that one, as in TLC. The set below all of them has its members in order, each once, so it doesn't matter which of the filters TLC has listed before.
   * False if there is none; then nothing is written.
   */
  private boolean through(int x, SemanticNode e, Scope c, V[] now, Rest rest, Consumer<V> then) {
    SemanticNode m = e; Scope k = c; OpApplNode f = null; SetPredValue made = null;
    for (int i = 0; i < 20; i++) {
      if (m instanceof LabelNode) { m = ((LabelNode) m).getBody(); continue; } if (m instanceof LetInNode) { k = lets((LetInNode) m, k); m = ((LetInNode) m).getBody(); continue; } if (m instanceof SubstInNode) { k = subst(((SubstInNode) m).getSubsts(), k); m = ((SubstInNode) m).getBody(); continue; }
      if (!(m instanceof OpApplNode)) break; OpApplNode a = (OpApplNode) m; int op = BuiltInOPs.getOpCode(a.getOperator().getName()); if (op == OPCODE_sso && !a.isBdedQuantATuple()[0]) f = a; if (op != 0) break; Object v = lookup(a.getOperator(), k);
      if (v instanceof Lazy) { use((Lazy) v, false); m = ((Lazy) v).expr; k = ((Lazy) v).scope; } else if (v instanceof OpDefNode && BuiltInOPs.getOpCode(((OpDefNode) v).getName()) == 0 && !loops((OpDefNode) v)) { k = call((OpDefNode) v, a.getArgs(), k); m = ((OpDefNode) v).getBody(); } else { if (v instanceof SetPredValue && filter((SetPredValue) v)) made = (SetPredValue) v; break; }
    }
    OpApplNode g = f; Scope in = k; List<SetPredValue> below = new ArrayList<>(); List<Scope> of = new ArrayList<>();
    Members1 p; Value s; try {
      s = made != null ? made : g == null ? q.constant(this, e, c, now, null, STEPS, control()) : q.constant(this, g.getBdedQuantBounds()[0], k, now, null, STEPS, control());
      while (s instanceof SetPredValue && filter((SetPredValue) s)) { SetPredValue h = (SetPredValue) s; below.add(h); of.add(scope(h.con)); s = h.inVal; } if (s == null || !(s instanceof Enumerable)) return false; p = parts(s);
    } catch (Code.Ask y) { return false; }
    long n = p.size(); boolean test = g != null || !below.isEmpty(); if (test && s instanceof Reducible && Questions.many(n)) return false; // TLC lists such a filter, and may fail
    boolean few = n < 2 || n * copies <= TOO_MANY || n <= TOO_MANY && p.list != null && test; if (n > LOTS || few && !test) return false; if (n * times * copies > MANY_FIRST && !many) { many = true; effort.left += WORK - FEW_LOOKS; }
    if (!test && !few && pruned(p, x, rest, now)) return true;
    boolean was = apiece; apiece = few; try { rounds(p, shapes == null ? null : shapes[x], v -> { apiece = was; try { tested(below, of, below.size() - 1, v, now.length, () -> { if (g == null) then.accept(v); else code.when(truth(g.getArgs()[0], in.cons(g.getBdedQuantSymbolLists()[0][0], v), now, null), () -> then.accept(v)); }); } finally { apiece = few; } }); } finally { apiece = was; } return true;
  }
  // ---------------------------------------------------------------- conditions on parts of a member

  /** A condition behind x' \in S. `parts`: which parts of x' it reads. `at`: the last of the parts that have to be known where it is tested, -1 for none. `asks`: whether its code can leave something to TLC. */
  private static final class Clause { final SemanticNode e; final Scope c; final BitSet parts = new BitSet(); int at; boolean asks = true; Clause(SemanticNode e, Scope c) { this.e = e; this.c = c; } }
  /** `-Dstla.compile.clauses=false`, for tests: conditions on a member are only tested when all of it is known. */ private static final boolean CLAUSES = !"false".equals(System.getProperty("stla.compile.clauses")); private static final int MOST_CLAUSES = 64;
  /** Whether `x` is the last variable without a value. What comes behind it is evaluated as a formula then, see `go`. */
  private boolean last(int x, V[] now) { if (!initial && !TLCGlobals_warn()) return false; for (int i = 0; i < now.length; i++) if (i != x && now[i] == null) return false; return true; }
  /**
   * Takes the first part of what stands behind x' \in S apart, or puts it into `l` if it's a condition that can't be taken apart. Gives what is left then; `r` itself if it is more than a condition: there it can give a variable a value, or there are several ways to go on. `all`: whether everything is a formula.
   * The order is the one in which TLC evaluates them, and that is another one for \A in an action, see `ways`.
   */
  private Rest clause(Rest r, int x, V[] now, boolean all, List<Clause> l) {
    SemanticNode e = r.pred; Scope c = r.scope; Rest n = r.next; if (e instanceof LabelNode) return new Rest(((LabelNode) e).getBody(), c, n, PRED);
    if (e instanceof LetInNode) return new Rest(((LetInNode) e).getBody(), all ? lets((LetInNode) e, c) : anew((LetInNode) e, c), n, PRED); if (e instanceof SubstInNode) return new Rest(((SubstInNode) e).getBody(), all ? subst(((SubstInNode) e).getSubsts(), c) : fresh(((SubstInNode) e).getSubsts(), c), n, PRED);
    if (e instanceof OpApplNode) {
      OpApplNode a = (OpApplNode) e; ExprOrOpArgNode[] args = a.getArgs(); int op = BuiltInOPs.getOpCode(a.getOperator().getName());
      if (op == 0) { Object v = lookup(a.getOperator(), c); if (v instanceof OpDefNode) { OpDefNode f = (OpDefNode) v; op = BuiltInOPs.getOpCode(f.getName()); if (op == 0 && !loops(f)) return new Rest(f.getBody(), call(f, args, c), n, PRED); } }
      if (op == OPCODE_cl || op == OPCODE_land) { for (int i = args.length - 1; i >= 0; i--) n = new Rest(args[i], c, n, PRED); return n; }
      if (op == OPCODE_bf) { List<Scope> b = new ArrayList<>(); if (idle(() -> b.addAll(bindings(a, c, initial ? null : old))) && b.size() <= MOST_CLAUSES) { int k = b.size(); for (int i = 1; i < k; i++) n = new Rest(args[0], b.get(all ? k - i : i), n, PRED); return k == 0 ? n : new Rest(args[0], b.get(0), n, PRED); } }
    }
    if (!all && !mere(e, c, x, now, 0) || !inside() && makes(e, c)) return r; l.add(new Clause(e, c)); return n;
  }
  /** Whether something in an action is one condition for TLC, and the order in it is that of a formula: no variable gets a value in it, there is one way through it, and no \A or LET. */
  private boolean mere(SemanticNode e, Scope c, int x, V[] now, int d) {
    if (d > 40) return false; if (e instanceof LabelNode) return mere(((LabelNode) e).getBody(), c, x, now, d + 1); if (!(e instanceof OpApplNode)) return false; OpApplNode a = (OpApplNode) e; ExprOrOpArgNode[] args = a.getArgs(); int op = BuiltInOPs.getOpCode(a.getOperator().getName());
    if (op == 0) { Object v = lookup(a.getOperator(), c); if (!(v instanceof OpDefNode)) return v instanceof Value; OpDefNode f = (OpDefNode) v; op = BuiltInOPs.getOpCode(f.getName()); if (op == 0) return !loops(f) && mere(f.getBody(), call(f, args, c), x, now, d + 1); }
    switch (op) {
      case OPCODE_dl: case OPCODE_lor: case OPCODE_be: case OPCODE_bf: case OPCODE_case: case OPCODE_sa: case OPCODE_aa: case OPCODE_unchanged: case OPCODE_cdot: case OPCODE_fa: return false;
      case OPCODE_cl: case OPCODE_land: case OPCODE_nop: for (ExprOrOpArgNode y : args) if (!mere(y, c, x, now, d + 1)) return false; return true;
      case OPCODE_implies: return mere(args[1], c, x, now, d + 1); case OPCODE_ite: return mere(args[1], c, x, now, d + 1) && mere(args[2], c, x, now, d + 1);
      case OPCODE_eq: case OPCODE_in: case OPCODE_subseteq: { int k = initial ? variable(args[0], c) : primed(args[0], c); return k < 0 || k == x || now[k] != null; }
      default: return true;
    }
  }
  /** How often the code behind a member is written: once for each length of a sequence, and that for each part. */
  private static long lengths(Members1 p) { long n = p.sets != null ? 0 : 1; if (p.sets != null) for (Members1 q : p.sets) n += lengths(q); else if (p.parts != null) for (Members1 q : p.parts) n = Math.min(n * lengths(q), LOTS); return n; }
  /** The same members with a list in place of a set for each length. Asks if TLC has them in another order. */
  private static Members1 listed(Members1 p) {
    if (p.sets == null && p.parts == null) return p; Members1 r = new Members1(); if (p.sets != null) { if (Questions.many(p.size())) throw ask("a large set"); r.list = list(p.of, false).toArray(new Value[0]); return r; }
    r.form = p.form; r.dom = p.dom; r.parts = new Members1[p.parts.length]; for (int i = 0; i < r.parts.length; i++) r.parts[i] = i > 0 && p.parts[i] == p.parts[i - 1] ? r.parts[i - 1] : listed(p.parts[i]); return r;
  }
  /** x' \in S for a set of functions, records or tuples with conditions on x' behind it, as in `x' \in [D -> T] /\ x'[i] = 1 /\ \A j \in D \ {i} : x'[j] = x[j]`. False if no condition can be tested before the whole member is known; then nothing is written. */
  private boolean pruned(Members1 m, int x, Rest rest, V[] now) {
    if (!CLAUSES || m.parts == null || m.parts.length < 2 || m.size() <= ROUNDS) return false; Members1 p; try { p = lengths(m) > TOO_MANY ? listed(m) : m; } catch (Code.Ask y) { return false; } boolean all = last(x, now); List<Clause> l = new ArrayList<>(); Rest r = rest;
    for (int i = 0; i < 16 * MOST_CLAUSES && r != null && r.kind == PRED && l.size() < MOST_CLAUSES; i++) { code.step(); Rest n = clause(r, x, now, all, l); if (n == r) break; r = n; }
    boolean was = apiece; apiece = false; try { boolean good = !l.isEmpty() && new Pruned(p, x, now, l, r).write(); if (good && Run.COUNTS) Run.count("conditions on parts: " + l.size() + " for " + p.size() + " members"); return good; } finally { apiece = was; }
  }
  /**
   * TLC makes each member and tests all conditions. Here there is a loop for each part, and each condition is tested as soon as the parts that it reads are known: 40 values for each of three parts are 120 rounds then, and not 64,000.
   *
   * The members that are left come in TLC's order. But a condition that fails ends the search, so none that can fail may be left out. If one can, all that stand behind it wait until the parts are known that it reads, and it waits for all in front of it: else the code would ask where TLC doesn't come to it.
   * Only the conditions at the front that all read the same part need no such care. TLC evaluates them for each value of that part, whatever the others say. So the code does the same before the loops, and there are only loops if they hold for one of these values.
   */
  private final class Pruned {
    final Members1 p; final int x, n, hole; final V[] now; final List<Clause> l; final Rest rest; /** Whether something reads a part that is not known there, or can ask although it was found that it can't. */ private boolean bad; /** The same for the condition that was written last. */ private boolean left;
    Pruned(Members1 p, int x, V[] now, List<Clause> l, Rest rest) { this.p = p; this.x = x; this.now = now; this.l = l; this.rest = rest; n = p.parts.length; hole = code.regs; code.regs += n; }
    private Shape shape(int i) { Shape s = shapes == null ? null : shapes[x]; return s != null && s.kind == Shape.FCN && s.form == p.form && s.parts.length == n && V2.same(s.list, p.dom) ? s.parts[i] : null; }
    /** The state with a member of which some parts are known. In place of each other one stands a register that nobody writes: code that reads it shows, and `verify` would not let it pass either. */
    private V[] state(V[] part) { V[] v = part.clone(), m = now.clone(); for (int i = 0; i < n; i++) if (v[i] == null) v[i] = new V.Any(hole + i); m[x] = new V.Fcn(p.form, p.dom, v); return m; }
    private void hole(int r, BitSet b) { if (r >= hole && r < hole + n) b.set(r - hole); }
    private void holes(Code.Text t, BitSet b) {
      if (t != null) for (Code.Ins i = t.first; i != null; i = i == t.last ? null : i.next) { switch (i.op) { case Code.CONST: case Code.ASK: break; case Code.CALL: for (int r : i.in) hole(r, b); break; case Code.PICK: hole(i.c, b); default: hole(i.a, b); hole(i.b, b); } holes(i.yes, b); holes(i.no, b); }
    }
    /** Writes a condition. `open`: gets the parts that it reads and that are not known. */
    private int truth(Clause y, V[] m, BitSet open) { Code.Text t = code.cur; Code.Ins from = t.last; int k = Compiler.this.truth(y.e, y.c, s0(m), s1(m)); Code.Text w = t.behind(from); holes(w, open); hole(k, open); left = leaves(w); return k; }
    private int test(Clause y, V[] m) { BitSet b = new BitSet(); int k; try { k = truth(y, m, b); } catch (Code.Ask e) { bad |= !y.asks; throw e; } bad |= !b.isEmpty() || left && !y.asks; return k; }
    /** Goes through all values of the parts that a condition reads. */
    private void each(Clause y, int i, V[] part, Consumer<V[]> then) { int j = y.parts.nextSetBit(i); if (j < 0) { then.accept(state(part)); return; } rounds(p.parts[j], shape(j), v -> { V[] a = part.clone(); a[j] = v; each(y, j + 1, a, then); }); }
    /** Finds out which parts a condition reads, and whether it can ask. */
    private void look(Clause y) {
      boolean[] k = {false}; code.attempt(() -> { truth(y, state(new V[n]), y.parts); k[0] = true; throw BRANCH; }); if (!k[0]) y.parts.set(0, n); y.at = y.parts.length() - 1;
      code.attempt(() -> { BitSet b = new BitSet(); Code.Text t = code.block(() -> each(y, 0, new V[n], m -> truth(y, m, b))); y.asks = leaves(t) || !b.isEmpty(); throw BRANCH; });
    }
    boolean write() {
      for (Clause y : l) look(y); BitSet b = new BitSet(); int k = 0; for (; k < l.size(); k++) { BitSet u = (BitSet) b.clone(); u.or(l.get(k).parts); if (u.cardinality() > 1) break; b = u; } int part = b.length() - 1, front = k; boolean first = false, some = false;
      for (int j = 0; j < l.size(); j++) { Clause y = l.get(j); for (int i = 0; i < j; i++) { Clause z = l.get(i); if (y.at < z.at && (y.asks || z.asks)) { if (i < front) first = true; else y.at = z.at; } } }
      for (Clause y : l) some |= y.at < n - 1; if (!some) return false; boolean before = first;
      return code.attempt(() -> {
        if (!before) next(-1, new V[n]); else { int ok = code.cell(code.constant(0)); rounds(p.parts[part], shape(part), v -> { V[] a = new V[n]; a[part] = v; front(0, front, state(a), ok); }); code.when(code.get(ok), () -> next(-1, new V[n])); }
        if (bad) throw BRANCH;
      });
    }
    /** The conditions at the front for one value of the part that they read. */
    private void front(int j, int k, V[] m, int ok) { if (j == k) code.set(ok, code.constant(1)); else code.when(test(l.get(j), m), () -> front(j + 1, k, m, ok)); }
    /** The parts up to `i` are known: tests what can be tested now, and goes on with the next part. */
    private void next(int i, V[] part) { V[] m = state(part); tested(0, i, m, () -> { if (i == n - 1) alone(() -> go(rest, m)); else rounds(p.parts[i + 1], shape(i + 1), v -> { V[] a = part.clone(); a[i + 1] = v; next(i + 1, a); }); }); }
    private void tested(int j, int i, V[] m, Runnable then) { while (j < l.size() && l.get(j).at != i) j++; if (j == l.size()) { then.run(); return; } int k = j; code.when(test(l.get(k), m), () -> tested(k + 1, i, m, then)); }
  }
  /** What comes behind the conditions of these filters, from the last one on. */
  private void tested(List<SetPredValue> l, List<Scope> of, int i, V v, int state, Runnable then) { if (i < 0) then.run(); else code.when(truth(l.get(i).pred, of.get(i).cons((FormalParamNode) l.get(i).vars, v), new V[state], null), () -> tested(l, of, i - 1, v, state, then)); }
  /** Whether a filter that TLC has made already, for a constant definition, depends on nothing but constants. */
  private boolean filter(SetPredValue v) { if (!(v.vars instanceof FormalParamNode)) return false; for (SymbolNode n : uses(v.pred).names.keySet()) if (n.getKind() == ASTConstants.VariableDeclKind) return false; return true; }

  // ---------------------------------------------------------------- ENABLED

  /** The state in which ENABLED is asked for; null outside of it. */
  private V[] here;
  /** Places for the variables of instances in the next state: inside of ENABLED, x' is the x of the instance itself, whatever the instance puts in its place. TLC takes variables by their names there. */
  private static final int MORE = 8; private final Map<UniqueString, Integer> more = new HashMap<>();
  private int slot(SymbolNode n) { int i = n.getName().getVarLoc(); if (i >= 0) return i; Integer k = more.get(n.getName()); if (k == null) { if (more.size() == MORE) throw ask("many variables of instances"); more.put(n.getName(), k = more.size()); } return old.length + k; }
  private V chosen(SymbolNode n, V[] s) { V v = s[slot(n)]; if (v == null) throw ask("a variable without a value"); return v; }
  /**
   * 1 if there is a next state for `pred` in the state `s0`, one in which `sub` has another value if that is not null. This follows the methods `enabled` of `Tool`: they
   * go through the parts as those for next states do, but end with the first one that they find, also if some variables have no value.
   */
  int enabled(SemanticNode pred, SemanticNode sub, Scope c, V[] s0) {
    if (s0 == null || s0.length != old.length) throw ask("ENABLED inside of ENABLED");
    Scope b = new Scope(null, null, c); if (replaces(c)) { boolean fits = simple(pred, b, b, 0) && (sub == null || all(sub, b, b, 0)); if (Run.COUNTS) Run.count("ENABLED in an instance that puts something in place of a variable: " + (fits ? "code" : "TLC")); if (!fits) throw ask("a variable of an instance in ENABLED"); }
    V[] h = here; here = s0;
    try { return can(pred, sub == null ? null : new Rest(sub, b, null, CHANGED), b, new V[old.length + MORE]); } catch (Whole x) { throw ask("ENABLED"); } finally { here = h; }
  }
  /** Whether an instance has put something in place of a variable, other than the state's own variable with the same name. */
  private boolean replaces(Scope c) { for (Scope s = c; s != Scope.Empty; s = s.next) if (s.name != null && s.name.getKind() == ASTConstants.VariableDeclKind && !itself(s)) return true; return false; }
  /**
   * Whether what stands in place of a variable is the state's own variable with the same name, as for all variables of an INSTANCE without WITH. TLC asks a state for a variable by its name, so then both have the same value in each state. But an instance further out can put something else in place of that one. So each name
   * is followed to the list that its expression belongs to: the list at hand can be that of a question, and that has only the innermost of all with one name.
   */
  boolean itself(Scope s) {
    for (UniqueString v = s.name.getName(); ; ) {
      if (!(s.value instanceof Lazy) || !(((Lazy) s.value).expr instanceof OpApplNode)) return false; SymbolNode n = ((OpApplNode) ((Lazy) s.value).expr).getOperator(); if (n.getKind() != ASTConstants.VariableDeclKind || n.getName() != v) return false;
      Scope c = ((Lazy) s.value).scope; while (c != Scope.Empty && c.name != n) c = c.next; if (c != Scope.Empty) { s = c; continue; }
      OpDeclNode[] l = TLCState.Empty.getVars(); int i = v.getVarLoc(); return i >= 0 && i < l.length && l[i] == n;
    }
  }
  /**
   * Whether an ENABLED has code although an instance has put something in place of a variable v. There, v has two meanings: what the instance puts in its place, and a variable of the instance's own in the next state. TLC doesn't decide that by the expression, but by where it is in its evaluator: it looks
   * for v up to the branch of its chain only while it knows that it works for the next state, and it forgets that in some places. So the code has only shapes in which nobody can ask twice: conditions of the present state, `v' = e`, `v' \in e` and `v' \subseteq e` with such an e, and UNCHANGED v or a list of
   * variables, with everything that puts actions together. TLC does all of the ENABLED for all others. `b`: the ENABLED. A name is only followed if it was bound inside of it.
   */
  private boolean simple(SemanticNode e, Scope c, Scope b, int d) {
    if (d > 100) return false; if (!steps(e, c)) return true;
    switch (e.getKind()) {
      case ASTConstants.LabelKind: return simple(((LabelNode) e).getBody(), c, b, d + 1);
      case ASTConstants.LetInKind: return simple(((LetInNode) e).getBody(), lets((LetInNode) e, c), b, d + 1);
      case ASTConstants.SubstInKind: return simple(((SubstInNode) e).getBody(), subst(((SubstInNode) e).getSubsts(), c), b, d + 1);
      case ASTConstants.OpApplKind: break;
      default: return false;
    }
    OpApplNode a = (OpApplNode) e; ExprOrOpArgNode[] args = a.getArgs(); int op = BuiltInOPs.getOpCode(a.getOperator().getName());
    if (op == 0) {
      Object v = lookup(a.getOperator(), c); if (v instanceof Lazy) return ((Lazy) v).scope.base() == b && simple(((Lazy) v).expr, ((Lazy) v).scope, b, d + 1); if (!(v instanceof OpDefNode)) return false;
      OpDefNode f = (OpDefNode) v; op = BuiltInOPs.getOpCode(f.getName()); if (op == 0) return !loops(f) && simple(f.getBody(), call(f, args, c), b, d + 1);
    }
    switch (op) {
      case OPCODE_cl: case OPCODE_land: case OPCODE_dl: case OPCODE_lor: case OPCODE_nop: for (ExprOrOpArgNode y : args) if (!simple(y, c, b, d + 1)) return false; return true;
      case OPCODE_ite: return !steps(args[0], c) && simple(args[1], c, b, d + 1) && simple(args[2], c, b, d + 1);
      case OPCODE_implies: return !steps(args[0], c) && simple(args[1], c, b, d + 1);
      case OPCODE_case: for (ExprOrOpArgNode y : args) { ExprOrOpArgNode[] q = ((OpApplNode) y).getArgs(); if (q[0] != null && steps(q[0], c) || !simple(q[1], c, b, d + 1)) return false; } return true;
      case OPCODE_be: case OPCODE_bf: for (ExprNode y : a.getBdedQuantBounds()) if (steps(y, c)) return false; return simple(args[0], c, b, d + 1);
      case OPCODE_eq: case OPCODE_in: case OPCODE_subseteq: { if (!(args[0] instanceof OpApplNode) || steps(args[1], c)) return false; OpApplNode l = (OpApplNode) args[0]; return BuiltInOPs.getOpCode(l.getOperator().getName()) == OPCODE_prime && own(l.getArgs()[0], c, b); }
      case OPCODE_unchanged: return all(args[0], c, b, d + 1);
      case OPCODE_sa: case OPCODE_aa: return simple(args[0], c, b, d + 1) && all(args[1], c, b, d + 1);
      default: return false;
    }
  }
  /** A variable, or a list of them, also behind the name of a definition such as `vars`. */
  private boolean all(SemanticNode e, Scope c, Scope b, int d) {
    if (d > 100) return false; if (own(e, c, b)) return true; if (e instanceof LabelNode) return all(((LabelNode) e).getBody(), c, b, d + 1); if (e instanceof SubstInNode) return all(((SubstInNode) e).getBody(), subst(((SubstInNode) e).getSubsts(), c), b, d + 1); if (!(e instanceof OpApplNode)) return false; OpApplNode a = (OpApplNode) e; int op = BuiltInOPs.getOpCode(a.getOperator().getName());
    if (op == OPCODE_tup) { for (ExprOrOpArgNode y : a.getArgs()) if (!all(y, c, b, d + 1)) return false; return true; } if (op != 0 || a.getArgs().length > 0) return false;
    Object v = lookup(a.getOperator(), c); return v instanceof OpDefNode && BuiltInOPs.getOpCode(((OpDefNode) v).getName()) == 0 && !loops((OpDefNode) v) && all(((OpDefNode) v).getBody(), c, b, d + 1);
  }
  /** The name of a variable for which nothing stands inside of the ENABLED, or something of this kind again: that of an instance in there. */
  private boolean own(SemanticNode e, Scope c, Scope b) {
    if (!(e instanceof OpApplNode)) return false; SymbolNode n = ((OpApplNode) e).getOperator(); if (n.getKind() != ASTConstants.VariableDeclKind || c.base() != b) return false;
    Object v = c.near(n); return v == null || v instanceof Lazy && own(((Lazy) v).expr, ((Lazy) v).scope, b);
  }
  private int can(SemanticNode e, Rest rest, Scope c, V[] now) {
    if (deep >= 400) throw ask("too deep"); deep++;
    try {
      switch (e.getKind()) {
        case ASTConstants.OpApplKind: return can((OpApplNode) e, rest, c, now);
        case ASTConstants.LetInKind: return can(((LetInNode) e).getBody(), rest, lets((LetInNode) e, c), now);
        case ASTConstants.SubstInKind: return can(((SubstInNode) e).getBody(), rest, subst(((SubstInNode) e).getSubsts(), c), now);
        case ASTConstants.LabelKind: return can(((LabelNode) e).getBody(), rest, c, now);
        default: throw new Whole();
      }
    } catch (Code.Ask x) { if (x.never) throw x; throw new Whole(); } finally { deep--; }
  }
  private int can(Rest rest, V[] now) {
    if (rest == null) return code.constant(1);
    if (rest.kind == UNCHANGED) return keeps(rest.pred, rest.next, rest.scope, now);
    if (rest.kind == CHANGED) { V a = eval(rest.pred, rest.scope, here, null), b = eval(rest.pred, rest.scope, now, null); return lazily(code.not(equal(a, b)), () -> can(rest.next, now), 0); }
    return can(rest.pred, rest.next, rest.scope, now);
  }
  /** The first way that leads to a next state decides, so an error behind it does not come. */
  private int ways(int n, IntFunction<Reg> way) { int r = code.constant(0); for (int i = 0; i < n; i++) r = lazily(code.not(r), way.apply(i), 1); return r; }
  private int fork(int k, Reg yes, Reg no) { int a = lazily(k, yes, 0); return code.or(a, lazily(code.not(k), no, 0)); }
  private V[] with(V[] now, int slot, V v) { V[] n = now.clone(); n[slot] = v; return n; }
  /**
   * The same as `counted` for ENABLED: behind a condition with several ways through it comes the same for each of them. TLC goes on with the next way only if this has led nowhere, and then it leads nowhere again. So it is enough that there is a way, and the rest is written once. -1 if that is not possible.
   * TLC does not look at the ways behind the one that leads to a next state, but here all of them are looked at: so the code can ask where TLC has no error.
   */
  private int through(OpApplNode e, Rest rest, Scope c, V[] now) {
    if (hard == 0 || rest == null || level(e, c, 0) >= LevelConstants.ActionLevel) return -1; int[] n = {0}; return code.attempt(() -> n[0] = ways(e, c, here, now)) ? lazily(some(n[0]), () -> can(rest, now), 0) : -1;
  }
  private int can(OpApplNode e, Rest rest, Scope c, V[] now) {
    ExprOrOpArgNode[] args = e.getArgs(); int op = BuiltInOPs.getOpCode(e.getOperator().getName());
    if (op == 0) {
      Object v = lookup(e.getOperator(), c);
      if (v instanceof OpDefNode) {
        OpDefNode d = (OpDefNode) v; op = BuiltInOPs.getOpCode(d.getName());
        if (op == 0) { if (loops(d)) throw new Whole(); return can(d.getBody(), rest, call(d, args, c), now); }
      } else if (v instanceof Lazy) return can(((Lazy) v).expr, rest, ((Lazy) v).scope, now);
      else return lazily(truth(e, c, here, now), () -> can(rest, now), 0);
    }
    if (op == OPCODE_dl || op == OPCODE_lor || op == OPCODE_be || op == OPCODE_ite || op == OPCODE_case || op == OPCODE_implies) { int k = through(e, rest, c, now); if (k >= 0) return k; }
    switch (op) {
      case OPCODE_cl: case OPCODE_land: { Rest r = rest; for (int i = args.length - 1; i > 0; i--) r = new Rest(args[i], c, r, PRED); return can(args[0], r, c, now); }
      case OPCODE_dl: case OPCODE_lor: return ways(args.length, i -> () -> can(args[i], rest, c, now));
      case OPCODE_be: {
        List<Name> b = bounds(e, through(e, c, here, now));
        return possible(b, b.size() - 1, c, s -> can(args[0], rest, s, now));
      }
      case OPCODE_bf: {
        List<Name> b = bounds(e, through(e, c, here, now)); boolean known = size(b) <= 5000; if (known) for (Name x : b) for (int i = 0; i < x.bound.size(); i++) known &= code.is(x.bound.there(i), 1);
        // Nobody knows how many members there are. A condition without primes takes them in the same order as for next states, and what comes behind it is the same for each way through it: so whether there is one is enough.
        if (!known) { if (level(e, c, 0) >= LevelConstants.ActionLevel) throw new Whole(); return lazily(some(ways(e, c, here, now)), () -> can(rest, now), 0); }
        List<Scope> l = new ArrayList<>(); walk(b, b.size() - 1, c, code.constant(1), new Integer[b.size()], (s, in) -> l.add(s)); if (l.isEmpty()) return can(rest, now);
        Rest r = rest; for (int i = 1; i < l.size(); i++) r = new Rest(args[0], l.get(i), r, PRED); return can(args[0], r, l.get(0), now);
      }
      case OPCODE_ite: return fork(truth(args[0], c, here, now), () -> can(args[1], rest, c, now), () -> can(args[2], rest, c, now));
      case OPCODE_case: return canCase(args, 0, null, rest, c, now);
      case OPCODE_implies: return fork(truth(args[0], c, here, now), () -> can(args[1], rest, c, now), () -> can(rest, now));
      case OPCODE_aa: return can(args[0], new Rest(args[1], c, rest, CHANGED), c, now);
      case OPCODE_sa: return ways(2, i -> () -> i == 0 ? can(args[0], rest, c, now) : keeps(args[1], rest, c, now));
      case OPCODE_unchanged: return keeps(args[0], rest, c, now);
      case OPCODE_nop: return can(args[0], rest, c, now);
      case OPCODE_fa: if (level(args[0], c, 0) >= LevelConstants.ActionLevel) throw new Whole(); return lazily(truth(e, c, here, now), () -> can(rest, now), 0);
      case OPCODE_eq: case OPCODE_in: case OPCODE_subseteq: {
        int x = next(args[0], c);
        if (x < 0) return lazily(truth(e, c, here, now), () -> can(rest, now), 0);
        if (now[x] != null) { V v = eval(args[1], c, here, now); return lazily(op == OPCODE_eq ? equal(now[x], v) : op == OPCODE_in ? member(now[x], v) : subset(now[x], v), () -> can(rest, now), 0); }
        if (op == OPCODE_eq) return can(rest, with(now, x, eval(args[1], c, here, now)));
        // Which way is taken first makes no difference, only whether one before it fails. So a set must come in the same order before and after TLC has listed it.
        V v = op == OPCODE_in ? ordered(args[1], c, here, now, null) : subsets(eval(args[1], c, here, now)); Bound b = v instanceof V.Other && value(v) instanceof Enumerable ? new Listed(written(value(v))) : through(v);
        if (!b.loops()) return ways(b.size(), i -> () -> lazily(b.there(i), () -> can(rest, with(now, x, b.value(i))), 0));
        int r = code.cell(code.constant(0)), n = b.count(); b.start(); code.loop(n, r, i -> code.when(b.here(i), () -> code.set(r, can(rest, with(now, x, b.at(i)))))); return flag(r);
      }
      case OPCODE_cdot: case OPCODE_te: case OPCODE_tf: case OPCODE_uc: case OPCODE_ue: case OPCODE_uf: case OPCODE_sf: case OPCODE_wf: case OPCODE_box: case OPCODE_diamond: case OPCODE_leadto: case OPCODE_arrow: throw ask("operator " + op + " inside of ENABLED", true);
      default: return lazily(truth(e, c, here, now), () -> can(rest, now), 0);
    }
  }
  private int canCase(ExprOrOpArgNode[] args, int i, ExprOrOpArgNode other, Rest rest, Scope c, V[] now) {
    if (i == args.length) { if (other == null) throw ask("CASE without a true condition", true); return can(other, rest, c, now); }
    ExprOrOpArgNode[] p = ((OpApplNode) args[i]).getArgs(); if (p[0] == null) return canCase(args, i + 1, p[1], rest, c, now);
    return fork(truth(p[0], c, here, now), () -> can(p[1], rest, c, now), () -> canCase(args, i + 1, other, rest, c, now));
  }
  /** UNCHANGED e. TLC goes through a tuple from the first part to the last one and then back to the second. */
  private int keeps(SemanticNode e, Rest rest, Scope c, V[] now) {
    int x = named(e, c);
    if (x >= 0) { V v = eval(e, c, here, now); if (now[x] == null) return can(rest, with(now, x, v)); code.need(equal(now[x], v), "a changed variable that is UNCHANGED"); return can(rest, now); }
    if (e instanceof OpApplNode) {
      OpApplNode a = (OpApplNode) e; ExprOrOpArgNode[] args = a.getArgs(); int op = BuiltInOPs.getOpCode(a.getOperator().getName());
      if (op == OPCODE_tup) { if (args.length == 0) return can(rest, now); Rest r = rest; for (int i = 1; i < args.length; i++) r = new Rest(args[i], c, r, UNCHANGED); return keeps(args[0], r, c, now); }
      if (op == 0 && args.length == 0) { Object v = lookup(a.getOperator(), c); if (v instanceof Lazy) return keeps(((Lazy) v).expr, rest, ((Lazy) v).scope, now); if (v instanceof OpDefNode) return keeps(((OpDefNode) v).getBody(), rest, c, now); return can(rest, now); }
    }
    return lazily(equal(eval(e, c, here, null), eval(e, c, now, null)), () -> can(rest, now), 0);
  }
  /** The place in the next state of the variable that x' names, or -1; and the one that x names. The variables of an instance are their own ones here. */
  private int next(SemanticNode e, Scope c) {
    if (e instanceof LabelNode) return next(((LabelNode) e).getBody(), c);
    if (e instanceof LetInNode) return next(((LetInNode) e).getBody(), lets((LetInNode) e, c));
    if (e instanceof SubstInNode) return next(((SubstInNode) e).getBody(), subst(((SubstInNode) e).getSubsts(), c));
    if (!(e instanceof OpApplNode)) return -1;
    OpApplNode a = (OpApplNode) e; SymbolNode n = a.getOperator(); if (BuiltInOPs.getOpCode(n.getName()) == OPCODE_prime) return named(a.getArgs()[0], c);
    if (n.getArity() != 0) return -1;
    Object v = n.getKind() == ASTConstants.VariableDeclKind ? c.near(n) : lookup(n, c);
    return v instanceof Lazy ? next(((Lazy) v).expr, ((Lazy) v).scope) : v instanceof OpDefNode ? next(((OpDefNode) v).getBody(), c) : -1;
  }
  private int named(SemanticNode e, Scope c) {
    if (e instanceof LabelNode) return named(((LabelNode) e).getBody(), c);
    if (e instanceof LetInNode) return named(((LetInNode) e).getBody(), lets((LetInNode) e, c));
    if (e instanceof SubstInNode) return named(((SubstInNode) e).getBody(), subst(((SubstInNode) e).getSubsts(), c));
    if (!(e instanceof OpApplNode) || ((OpApplNode) e).getOperator().getArity() != 0) return -1;
    SymbolNode n = ((OpApplNode) e).getOperator(); boolean x = n.getKind() == ASTConstants.VariableDeclKind; Object v = x ? c.near(n) : lookup(n, c);
    return v instanceof Lazy ? named(((Lazy) v).expr, ((Lazy) v).scope) : v instanceof OpDefNode ? named(((OpDefNode) v).getBody(), c) : x && v == null ? slot(n) : -1;
  }

  /** The level of an expression with everything that its names stand for, at least. */
  int level(SemanticNode e, Scope c, int d) {
    if (d > 50) throw ask("too deep");
    if (!(e instanceof LevelNode)) return LevelConstants.TemporalLevel;
    int l = ((LevelNode) e).getLevel();
    for (Object p : ((LevelNode) e).getLevelParams()) { Object v = c.lookup((SymbolNode) p); if (v instanceof Lazy) l = Math.max(l, level(((Lazy) v).expr, ((Lazy) v).scope, d + 1)); else if (v instanceof LevelNode) l = Math.max(l, level((LevelNode) v, c, d + 1)); }
    return l;
  }

  // ---------------------------------------------------------------- values

  V eval(SemanticNode e, Scope c, V[] s0, V[] s1) { return eval(e, c, s0, s1, Questions.ANY); }
  /** The same for something that has to be true or false. */
  int truth(SemanticNode e, Scope c, V[] s0, V[] s1) { return bool(eval(e, c, s0, s1, Questions.BOOL)); }
  /** `want`: what TLC may answer if it has to do all of it. */
  /**
   * The form of the variable, or the part of it, that gets the value which is worked out next. A set for it can have the list of that form from the start, and is never a number. `aim` hands it to
   * the operator. It only helps: any description is right.
   */
  private Shape goal, aim;
  private <T> T toward(Shape g, Supplier<T> r) { goal = g; try { return r.get(); } finally { goal = null; } }
  private static boolean branches(OpApplNode e) { int op = BuiltInOPs.getOpCode(e.getOperator().getName()); return op == OPCODE_ite || op == OPCODE_case; }
  V eval(SemanticNode e, Scope c, V[] s0, V[] s1, int want0) {
    // Only a question about this very expression may be answered with a list: whatever a name stands for can be used for something else, too, where it counts whether TLC has a list.
    // An IF has the value of one of its ways, and that is a question about this very expression, too.
    int want = want0 == Questions.LIST && e instanceof OpApplNode && !branches((OpApplNode) e) ? Questions.ANY : want0, asked = want0;
    Shape g = goal; goal = null; if (deep >= 400) throw ask("too deep"); code.look(); deep++; SemanticNode at = Deopt.now; if (Deopt.ON) Deopt.now = e;
    try {
      switch (e.getKind()) {
        case ASTConstants.OpApplKind: {
          quick = QUICK; Value small = quick(e, c, 0); if (small != null) return new V.Known(small);
          // Only functions stay unlisted: where none is made, there is nothing to keep.
          V[] r = {null}; boolean k = keep, now = k && makes(e, c); keep = now;
          try {
          if (hard >= HARD && known == null && searches((OpApplNode) e, c)) try { if (code.flat()) throw SEARCH; return recalled((OpApplNode) e, c, s0, s1, asked, SEARCH); } catch (Code.Ask x) { if (x.never || code.flat()) throw x; keep = now; }
          Code.Ins from = code.cur.last; int had = code.worked.size();
          if (code.attempt(() -> { aim = g; r[0] = apply((OpApplNode) e, c, s0, s1, want); if (code.worked.size() > had + 1 && once((OpApplNode) e, c, s0, s1, r[0], from)) throw ONCE; })) return r[0];
          if (code.why == ONCE) { keep = now; if (code.hopeful(() -> r[0] = recalled((OpApplNode) e, c, s0, s1, asked, ONCE))) return r[0]; keep = now; unfit.add((OpApplNode) e); if (code.attempt(() -> { aim = g; r[0] = apply((OpApplNode) e, c, s0, s1, want); })) return r[0]; }
          Code.Ask why = code.why; if (why.never || code.flat()) throw why; if (known != null) throw new Whole(); keep = now; return recalled((OpApplNode) e, c, s0, s1, asked, why);
          } finally { keep = k; }
        }
        case ASTConstants.LabelKind: return toward(g, () -> eval(((LabelNode) e).getBody(), c, s0, s1, want));
        case ASTConstants.LetInKind: return toward(g, () -> eval(((LetInNode) e).getBody(), lets((LetInNode) e, c), s0, s1, want));
        case ASTConstants.SubstInKind: return toward(g, () -> eval(((SubstInNode) e).getBody(), subst(((SubstInNode) e).getSubsts(), c), s0, s1, want));
        case ASTConstants.NumeralKind: case ASTConstants.DecimalKind: case ASTConstants.StringKind: return new V.Known((Value) e.getToolObject(id));
        case ASTConstants.AtNodeKind: { Object v = c.lookup(EXCEPT_AT); if (v == null) throw ask("@", true); return (V) v; }
        default: throw ask("a value of kind " + e.getKind(), true);
      }
    } finally { deep--; if (Deopt.ON) Deopt.now = at; }
  }
  /**
   * The value of a small expression of values that are known, by TLC's own operators: nothing is written, nobody is asked, and it does not count for `steps`. Null if there is anything else in it, or if TLC fails.
   *
   * Ported from blood-tla (https://github.com/BeLazy167/blood-tla), Copyright (c) 2026 BeLazy167, MIT license, see spec/LICENSE-blood-tla: `closed_fast`, from src/code.blood.
   */
  private Value quick(SemanticNode e, Scope c, int d) {
    if (e instanceof NumeralNode || e instanceof StringNode) return (Value) e.getToolObject(id); if (--quick < 0 || d > 16 || !(e instanceof OpApplNode)) return null; ExprOrOpArgNode[] x = ((OpApplNode) e).getArgs(); SymbolNode n = ((OpApplNode) e).getOperator();
    try {
      switch (BuiltInOPs.getOpCode(n.getName())) {
        case 0: {
          if (d == 0 && x.length == 0) return null; // a name has its value already, or gets one that it keeps
          if (n.getKind() == ASTConstants.VariableDeclKind) return null; // also one of another module that an instance puts something in place of: inside of ENABLED it is a variable of its own under a prime
          Object v = c.lookup(n); if (v == null) v = tool.lookup(n, Context.Empty, false); if (v instanceof V.Known && ((V.Known) v).own != null) return null; Value k = v instanceof V.Known ? ((V.Known) v).v : null; if (k != null) return x.length == 0 && plain(k) ? k : null;
          if (v instanceof Lazy && x.length == 0) { Lazy z = (Lazy) v; Value r = quick(z.expr, z.scope, d + 1); if (r != null) use(z, false); return r; }
          if (!(v instanceof MethodValue)) return v instanceof Value && !(v instanceof OpValue) && x.length == 0 && plain((Value) v) ? (Value) v : null; if (!numbers(QuietTool.method(v))) return null;
          Value[] a = new Value[x.length]; for (int i = 0; i < a.length; i++) if (!((a[i] = quick(x[i], c, d + 1)) instanceof IntValue)) return null; return ((MethodValue) v).eval(a, EvalControl.Clear);
        }
        case OPCODE_eq: case OPCODE_noteq: { Value a = quick(x[0], c, d + 1), b = a == null ? null : quick(x[1], c, d + 1); if (b == null || !(a instanceof BoolValue && b instanceof BoolValue || Shape.atom(a) != 0 && Shape.atom(a) == Shape.atom(b))) return null; return a.equals(b) == (BuiltInOPs.getOpCode(n.getName()) == OPCODE_eq) ? BoolValue.ValTrue : BoolValue.ValFalse; }
        case OPCODE_lnot: { Value a = quick(x[0], c, d + 1); return a instanceof BoolValue ? ((BoolValue) a).val ? BoolValue.ValFalse : BoolValue.ValTrue : null; }
        case OPCODE_implies: { Value a = quick(x[0], c, d + 1); if (!(a instanceof BoolValue)) return null; if (!((BoolValue) a).val) return BoolValue.ValTrue; Value b = quick(x[1], c, d + 1); return b instanceof BoolValue ? b : null; }
        case OPCODE_cl: case OPCODE_land: for (ExprOrOpArgNode y : x) { Value a = quick(y, c, d + 1); if (!(a instanceof BoolValue)) return null; if (!((BoolValue) a).val) return BoolValue.ValFalse; } return BoolValue.ValTrue;
        case OPCODE_dl: case OPCODE_lor: for (ExprOrOpArgNode y : x) { Value a = quick(y, c, d + 1); if (!(a instanceof BoolValue)) return null; if (((BoolValue) a).val) return BoolValue.ValTrue; } return BoolValue.ValFalse;
        case OPCODE_fa: { Value f = x.length == 2 ? quick(x[0], c, d + 1) : null, a = f instanceof FunctionValue ? quick(x[1], c, d + 1) : null, r = a == null ? null : ((FunctionValue) f).apply(a, EvalControl.Clear); return r != null && plain(r) ? r : null; }
        case OPCODE_rs: { Value f = quick(x[0], c, d + 1), r = f instanceof RecordValue ? ((RecordValue) f).select((Value) x[1].getToolObject(id)) : null; return r != null && plain(r) ? r : null; }
        case OPCODE_tup: { Value[] a = new Value[x.length]; for (int i = 0; i < a.length; i++) if ((a[i] = quick(x[i], c, d + 1)) == null) return null; return new TupleValue(a); }
        case OPCODE_se: { if (x.length > 1) return null; Value a = x.length == 0 ? null : quick(x[0], c, d + 1); return x.length == 0 ? new SetEnumValue(new Value[0], true) : a == null ? null : new SetEnumValue(new Value[] {a}, true); }
        case OPCODE_setdiff: { Value a = quick(x[0], c, d + 1), b = a instanceof SetEnumValue ? quick(x[1], c, d + 1) : null; if (!(b instanceof SetEnumValue) || b.size() > 1) return null; Value w = ((SetEnumValue) a).diff(b); return plain(w) ? w : null; }
        case OPCODE_bc: {
          OpApplNode o = (OpApplNode) e; if (o.isBdedQuantATuple() == null || o.isBdedQuantATuple()[0] || !(x[0] instanceof OpApplNode) || c.lookup(((OpApplNode) x[0]).getOperator()) != null || BuiltInOPs.getOpCode(((OpApplNode) x[0]).getOperator().getName()) != 0 || tool.lookup(((OpApplNode) x[0]).getOperator(), Context.Empty, false) != BoolValue.ValTrue) return null;
          Value a = quick(o.getBdedQuantBounds()[0], c, d + 1); return a instanceof SetEnumValue && a.size() > 0 ? ((SetEnumValue) a).elems.elementAt(0) : null;
        }
        default: return null;
      }
    } catch (Code.Ask y) { throw y; } catch (RuntimeException y) { return null; }
  }
  /** Expressions that it may still look at for the present one. Names that use names twice each would double it with each of them. */ private int quick; private static final int QUICK = 100;
  /** Operators of TLC for numbers that do nothing else than to compute a number, or to compare two. */
  private static final Set<String> ARITHMETIC = new HashSet<>(Arrays.asList("Plus", "Minus", "Times", "Divide", "Mod", "Neg", "LT", "LE", "GT", "GEQ"));
  private static boolean numbers(String method) { int i = method.lastIndexOf('.'); return i > 0 && ARITHMETIC.contains(method.substring(i + 1)) && (method.startsWith("tlc2.module.Naturals.") || method.startsWith("tlc2.module.Integers.")) && i == 20; }
  /**
   * The answer to a question of its own, with all that the expression reads in registers. `given`: the sets of its quantifier, if these are there already.
   */
  int alone(OpApplNode e, Scope c, V[] s0, V[] s1, int want, int control, V[] given) {
    top = e; topIn = c; first = null; this.given = given; keep = control != EvalControl.Clear;
    try {
      Code.Ins from = code.cur.last; int had = code.worked.size(); V r = apply(e, c, s0, s1, want); if (code.worked.size() > had + 1 && once(e, c, s0, s1, r, from)) throw ONCE; // two of these would take as long as this one
      return want == Questions.INT ? num(r) : want == Questions.BOOL ? bool(r) : box(r); } finally { top = null; topIn = null; this.given = null; }
  }
  /**
   * The answer to such a question if there is no code for the expression itself. TLC's evaluator has to do it, but it doesn't need all that the question is about: `\A c \in Cycles(V, E) : P(c)` reads E, and E is made from half of the state. So the code works out what the names in it stand for, and TLC's evaluator is
   * asked about these values. In 129,040 states of one model there were only 19 different ones. A name whose value can't be worked out here stays as it is, and then the names in its own text count. So does one with a function that is made in it, where somebody can see whether TLC has a list of its values: TLC may work the name out for the first time to apply that function, and this comes before it.
   *
   * TLC may never need the value of a name. Nobody notices that it is worked out: nothing in it prints or stores, and where it fails, the code asks, and TLC's evaluator does all of it as before.
   *
   * The design follows blood-tla (https://github.com/BeLazy167/blood-tla), Copyright (c) 2026 BeLazy167, MIT license, see spec/LICENSE-blood-tla: names that are worked out before an expression is remembered by its key, where that can't ask, from src/recall.blood (`IN_KEY`).
   */
  int valued(OpApplNode e, Scope c, V[] s0, V[] s1, int want, int n) {
    keep = false;
    // For the call of a definition, the names in its body are what counts: they stand for the arguments.
    for (int i = 0; i < 20 && BuiltInOPs.getOpCode(e.getOperator().getName()) == 0; i++) {
      Object v = lookup(e.getOperator(), c); if (!(v instanceof OpDefNode) || BuiltInOPs.getOpCode(((OpDefNode) v).getName()) != 0) break; Scope k = call((OpDefNode) v, e.getArgs(), c); SemanticNode b = ((OpDefNode) v).getBody();
      while (b instanceof LabelNode || b instanceof LetInNode) if (b instanceof LabelNode) b = ((LabelNode) b).getBody(); else { k = lets((LetInNode) b, k); b = ((LetInNode) b).getBody(); } if (!(b instanceof OpApplNode)) break; e = (OpApplNode) b; c = k;
    }
    Map<Object, V> m = new IdentityHashMap<>(); values(needs(uses(e), c), NOW, s0, s1, m, 0); int k = m.isEmpty() ? -1 : q.recall(this, e, c, s0, s1, want, m, n); if (k < 0) throw ask("nothing better to ask about");
    V r = of(k, want); return want == Questions.INT ? num(r) : want == Questions.BOOL ? bool(r) : box(r);
  }
  private void values(Needs l, int at, V[] s0, V[] s1, Map<Object, V> m, int deep) {
    if (deep > 20 || l.enables) return;
    for (int i = 0; i < l.bound.length; i++) {
      Object o = l.bound[i].value; int k = in(at, l.at[i]); if (!(o instanceof Lazy) || k != NOW || m.containsKey(o)) continue; Lazy z = (Lazy) o; V[] v = {null};
      if (code.attempt(() -> { V y = lazy(z, s0, s1, Questions.ANY); if (makes(z) && (!inside() || odd(z) && empty(y))) throw ask(UNSURE); v[0] = shut(y); })) m.put(z, v[0]); else values(needs(z), k, s0, s1, m, deep + 1);
    }
  }
  /** A value as TLC's evaluator can get it: a filter that TLC keeps as it was written only with its members. Asks where that is not possible. */
  private V shut(V v) {
    if (!open(v)) { if (!plain(v)) throw ask("a value with a part that TLC does not list"); return v; }
    if (!inOrder(v)) throw ask("a set whose members may come in another order"); if (v instanceof V.Lots) { V.Lots w = (V.Lots) v; V[] p = new V[w.parts.length]; for (int i = 0; i < p.length; i++) p[i] = shut(w.parts[i]); return new V.Lots(w.kind, p, w.names); }
    if (v instanceof V.Other) return v; if (!sieved(v)) throw ask("a set that TLC may have listed or not"); V.Set[] t = {null}; if (code.attempt(SPREAD, () -> t[0] = bits(v))) return new V.Only(t[0]);
    // TLC may never go through this set, and it can have more members than anybody can list.
    V.Filter f = (V.Filter) v; q.ask(this, "few", Questions.BOOL, l -> { if (Questions.long_(l[0])) throw ask("a large set that TLC may not go through"); return BoolValue.ValTrue; }, f.set); return new V.Only(new V.Any(passed(f.expr, f.scope, f.s0, f.s1, Questions.LIST)));
  }
  /**
   * Whether TLC finds the members of a set that it keeps as it was written in their order, and each one once. Then its list says all about it, but for how TLC looks for something in it, and nobody can notice whether two who use the same name have the same object, of which the first one makes a list, or one each.
   */
  private boolean inOrder(V s) {
    if (!open(s)) return plain(s); if (s instanceof V.Filter) return inOrder(((V.Filter) s).set); if (s instanceof V.Other) return orders.computeIfAbsent(value(s), v -> !Questions.long_(v) && Engine.ordered(v)); if (!(s instanceof V.Lots)) return false; V.Lots w = (V.Lots) s; if (w.kind == V.Lots.CAP || w.kind == V.Lots.DIFF) return inOrder(w.parts[0]) && inOrder(w.parts[1]);
    if (w.kind > V.Lots.SUBSETS) return false; for (V x : w.parts) if (!inOrder(x)) return false; return true;
  }
  private final Map<Value, Boolean> orders = new IdentityHashMap<>();
  /** The same for the body of a loop, with the member in registers. */
  int body(SemanticNode e, Scope c, V[] s0, boolean truth, int control) { keep = control != EvalControl.Clear; V r = eval(e, c, s0, null, truth ? Questions.BOOL : Questions.ANY); return truth ? bool(r) : box(r); }
  private OpApplNode top; private Scope topIn; private V[] given; /** What uses itself in it first. */ private Object first;
  private static final Code.Ask SEARCH = ask("a definition that searches");
  /**
   * Whether TLC's evaluator would work out all of an expression as often as it now works out several parts of it: if at least two questions for it are always asked here that read all that the expression reads. Then one question is enough. It is the same
   * for the result, since the evaluator does with the expression what TLC does.
   *
   * The design follows blood-tla (https://github.com/BeLazy167/blood-tla), Copyright (c) 2026 BeLazy167, MIT license, see spec/LICENSE-blood-tla: one value for the smallest expression with a value that can be stored, by all that it reads, from
   * src/recall.blood and `in_place_of_ask` in src/code.blood.
   */
  private boolean once(OpApplNode e, Scope c, V[] s0, V[] s1, V v, Code.Ins from) {
    if (opens(v) || code.flat() || known != null || here != null || keep && e != top || unfit.contains(e)) return false; List<int[]> l = new ArrayList<>();
    for (Code.Ins i = from == null ? code.cur.first : from.next; i != null; i = i.next) if (i.op == Code.LOOK) { int[] w = code.worked.get(i.to); if (w != null) l.add(w); } if (l.size() < 2) return false;
    int[] k = q.reads(this, e, c, s0, s1); if (k == null || k.length == 0) return false; int n = 0; for (int[] w : l) { boolean all = true; for (int x : k) { boolean in = false; for (int y : w) in |= x == y; all &= in; } if (all) n++; } return n > 1;
  }
  private static final Code.Ask ONCE = ask("an expression that is worked out once"); /** Expressions for which that was no way. */ private final Set<OpApplNode> unfit = Collections.newSetFromMap(new IdentityHashMap<>());
  /**
   * Whether an expression is a call of a definition whose text goes through a set to find its value. A tuple or a record is put together from its parts, because all of it would often be another value in each state.
   *
   * Ported from blood-tla (https://github.com/BeLazy167/blood-tla), Copyright (c) 2026 BeLazy167, MIT license, see spec/LICENSE-blood-tla: `searches` and `searches_in`, from src/code.blood.
   */
  private boolean searches(OpApplNode e, Scope c) {
    if (BuiltInOPs.getOpCode(e.getOperator().getName()) != 0) return false; Object v = lookup(e.getOperator(), c); return v instanceof OpDefNode && BuiltInOPs.getOpCode(((OpDefNode) v).getName()) == 0 && !itself((OpDefNode) v) && searches((OpDefNode) v);
  }
  private final Map<OpDefNode, Boolean> searching = new IdentityHashMap<>();
  private boolean searches(OpDefNode d) {
    Boolean k = searching.get(d); if (k != null) return k; searching.put(d, false); SemanticNode b = d.getBody(); if (b == null) return false; int op = b instanceof OpApplNode ? BuiltInOPs.getOpCode(((OpApplNode) b).getOperator().getName()) : 0;
    boolean r = op != OPCODE_tup && op != OPCODE_rc && searchesIn(b); searching.put(d, r); return r;
  }
  private boolean searchesIn(SemanticNode e) {
    if (e instanceof LabelNode) return searchesIn(((LabelNode) e).getBody()); if (e instanceof LetInNode) return searchesIn(((LetInNode) e).getBody());
    if (e instanceof SubstInNode) { for (Subst s : ((SubstInNode) e).getSubsts()) if (searchesIn(s.getExpr())) return true; return searchesIn(((SubstInNode) e).getBody()); }
    if (!(e instanceof OpApplNode)) return false; OpApplNode a = (OpApplNode) e; int op = BuiltInOPs.getOpCode(a.getOperator().getName()); if (op == OPCODE_bc || op == OPCODE_sso || op == OPCODE_soa) return true;
    if (op == 0 && a.getOperator() instanceof OpDefNode && searches((OpDefNode) a.getOperator())) return true;
    for (ExprOrOpArgNode x : a.getArgs()) if (searchesIn(x)) return true; if (a.getBdedQuantBounds() != null) for (ExprNode x : a.getBdedQuantBounds()) if (searchesIn(x)) return true; return false;
  }
  /** The way out: TLC works all of it out, once for everything that it reads. */
  private V recalled(OpApplNode e, Scope c, V[] s0, V[] s1, int want, Code.Ask why) { return recalled(e, c, s0, s1, want, why, null, null); }
  private V recalled(OpApplNode e, Scope c, V[] s0, V[] s1, int want, Code.Ask why, SemanticNode[] nodes, V[] given) {
    if (e == top && c == topIn || gets && uses(e).gets) { code.lost(); throw why; } if (want == Questions.ANY && logical(e, c)) want = Questions.BOOL; // the question itself is no way to answer it
    try { V k = nodes == null ? constant(e, c, s0, s1) : null; if (k == null && (why.open || keep && want == Questions.ANY && here == null)) return later(e, c, s0, s1); return k != null ? k : of(q.recall(this, e, c, s0, s1, want, control(), nodes, given), want); }
    catch (Code.Ask x) { code.lost(); if (x.never) throw x; if (here != null) throw new Whole(); throw why; }
  }
  /** How TLC's evaluator works something out here. */
  private int control() { return keep ? EvalControl.KeepLazy : EvalControl.Clear; }
  /** Whether TLC's answer is true or false, or an error. */
  private boolean logical(OpApplNode e, Scope c) {
    int op = BuiltInOPs.getOpCode(e.getOperator().getName());
    switch (op) {
      case OPCODE_cl: case OPCODE_land: case OPCODE_dl: case OPCODE_lor: case OPCODE_implies: case OPCODE_equiv: case OPCODE_lnot: case OPCODE_eq: case OPCODE_noteq: case OPCODE_in: case OPCODE_notin: case OPCODE_subseteq:
      case OPCODE_be: case OPCODE_bf: case OPCODE_sa: case OPCODE_aa: case OPCODE_unchanged: case OPCODE_enabled: return true;
      default: return false;
    }
  }
  /** The description of an answer. */
  private V of(int r, int want) {
    Long k = code.known(r);
    if (want == Questions.INT) return k != null ? new V.Known(IntValue.gen((int) (long) k)) : new V.Int(r);
    if (want == Questions.BOOL) return k != null ? new V.Known(k != 0 ? BoolValue.ValTrue : BoolValue.ValFalse) : new V.Bool(r);
    return k != null ? known(terms.value(k)) : new V.Any(r);
  }
  /** What TLC makes of an operator with these operands. */
  private V made(String name, int want, Questions.Does does, V... v) { return of(q.ask(this, name, want, does, v), want); }
  /** What the code asks for when a state gets a member that no state had so far. */
  private static final String NEW = "a member that no state had so far";
  /** A set or function that TLC keeps as it was written. */
  static boolean open(V v) { return v instanceof V.Lots || v instanceof V.Filter || v instanceof V.Open || v instanceof V.Other || v instanceof V.Lam || v instanceof V.Loose; }
  /** Whether TLC has a list or an interval as soon as it has worked out a set (`Reducible`): 1 yes, 0 no, -1 not known. If so, it does `\cup`, `\cap`, `\`, filters and functions over it at once, else only when somebody asks. */
  static int reduced(V v) {
    if (v instanceof V.Other) return ((V.Other) v).v instanceof Reducible ? 1 : 0; if (!open(v)) return 1; if (v instanceof V.Filter) return reduced(((V.Filter) v).set); if (!(v instanceof V.Lots)) return -1; V[] p = ((V.Lots) v).parts;
    switch (((V.Lots) v).kind) {
      case V.Lots.SET: return 1;
      // Each part is asked once: with an operator that uses itself, one union can stand in the other, many levels deep.
      case V.Lots.CUP: { int a = reduced(p[0]); if (a == 0) return 0; int b = reduced(p[1]); return b == 0 ? 0 : Math.min(a, b); }
      case V.Lots.CAP: { int a = reduced(p[0]); if (a > 0) return 1; int b = reduced(p[1]); return b > 0 ? 1 : Math.min(a, b); }
      case V.Lots.DIFF: return reduced(p[0]);
      case V.Lots.UNION: { if (interval(p[0]) || reduced(p[0]) == 0) return 0; if (!(p[0] instanceof V.Lots) || ((V.Lots) p[0]).kind != V.Lots.SET) return -1; int r = 1; for (V x : ((V.Lots) p[0]).parts) { if (interval(x) || reduced(x) == 0) return 0; if (!(x instanceof V.Set || x instanceof V.One || x instanceof V.Known || x instanceof V.Lots && ((V.Lots) x).kind == V.Lots.SET)) r = -1; } return r; }
      default: return 0;
    }
  }
  /** What TLC works out at once can fail, also if nobody asks for it afterwards. */
  private V soon(V v) { if (reduced(v) != 0) fine(v); return v; }
  private void fine(V v) { q.ask(this, "fine", Questions.BOOL, l -> BoolValue.ValTrue, v); }
  private static boolean opens(V v) { if (v.opens == 0) v.opens = (byte) (opens1(v) ? 1 : 2); return v.opens == 1; }
  private static boolean opens1(V v) { if (open(v)) return true; if (v instanceof V.One) return opens(((V.One) v).of); V[] l = v instanceof V.Fcn ? ((V.Fcn) v).vals : v instanceof V.Seq ? ((V.Seq) v).vals : null; if (l != null) for (V x : l) if (opens(x)) return true; return false; }

  private Map<V, int[]> boxes = new IdentityHashMap<>();
  /** The word of a value, whatever its form is. */
  int box(V v) {
    if (v instanceof V.Any) return ((V.Any) v).r;
    if (v instanceof V.Known) return code.constant(terms.of(((V.Known) v).v));
    if (v instanceof V.Place) { V.Place p = (V.Place) v; return code.table(terms.lists.of(p.list).words, p.r); }
    int[] b = boxes.get(v); if (b != null && code.there(b[1])) return b[0]; int r; V key = v;
    if (v instanceof V.Lam && listed((V.Lam) v)) r = box(all((V.Lam) v)); else if (opens(v)) throw new Code.Ask("a value that TLC does not list", false, true);
    else if (v instanceof V.Bool) r = code.pick(bool(v), code.constant(terms.of(BoolValue.ValTrue)), code.constant(terms.of(BoolValue.ValFalse)));
    else {
      // Parts with several words first: they come more often than all of it together.
      if (v instanceof V.Fcn) { V.Fcn f = (V.Fcn) v; V[] l = f.vals.clone(); boolean any = false; for (int i = 0; i < l.length; i++) if (V2.words(l[i]) > 1) { l[i] = new V.Any(box(l[i])); any = true; } if (any) v = new V.Fcn(f.kind, f.dom, l); }
      else if (v instanceof V.One) v = new V.One(new V.Any(box(((V.One) v).of)));
      else if (v instanceof V.Seq) { V.Seq s = (V.Seq) v; V[] l = s.vals.clone(); boolean any = false; for (int i = 0; i < l.length; i++) if (V2.words(l[i]) > 1) { int j = i; l[i] = new V.Any(lazily(code.op(Code.LT, code.constant(i), s.len), () -> box(s.vals[j]), 0)); any = true; } if (any) v = new V.Seq(s.len, l); }
      r = q.ask(this, "", Questions.ANY, l -> l[0], v);
    }
    boxes.put(key, new int[] {r, code.list}); return r;
  }

  private V apply(OpApplNode e, Scope c, V[] s0, V[] s1, int want) {
    Shape g = aim; aim = null; ExprOrOpArgNode[] args = e.getArgs();
    SymbolNode n = e.getOperator();
    int op = BuiltInOPs.getOpCode(n.getName());
    if (op == 0) {
      if (s0 != null && s0.length > old.length && n.getKind() == ASTConstants.VariableDeclKind && c.near(n) == null) return chosen(n, s0); // a variable with a prime inside of ENABLED
      Object v = lookup(n, c);
      if (v instanceof V) return sorted((V) v);
      if (v instanceof Lazy) return toward(g, () -> lazy((Lazy) v, s0, s1, want));
      if (v == n && n.getKind() == ASTConstants.VariableDeclKind) { V x = s0 == null ? null : s0[n.getName().getVarLoc()]; if (x == null) throw ask("a variable without a value", here == null); return x; }
      if (v instanceof OpDefNode) {
        OpDefNode d = (OpDefNode) v;
        op = BuiltInOPs.getOpCode(d.getName());
        if (op == 0) { if (!itself(d) && args.length == 0 && d.getArity() == 0) { Lazy z = named(d, c, s0, s1); if (z != null) return toward(g, () -> lazy(z, s0, s1, want)); } if (!itself(d)) return toward(g, () -> eval(d.getBody(), call(d, args, c), s0, s1, want)); V k = tried(e, c, s0, s1); return k != null ? k : self(d, e, c, s0, s1, want, () -> toward(g, () -> eval(d.getBody(), call(d, args, c), s0, s1, want))); }
      }
      else if (v instanceof OpValue) { intoForm = g != null && g.kind == Shape.SEQ; try { return java((OpValue) v, e, c, s0, s1, want); } finally { intoForm = false; } }
      else if (v instanceof Value) return constant((Value) v, n, s0, s1); // also with arguments: TLC does not look at them
      else throw ask("the name " + n.getName(), true);
    }
    return builtin(op, e, args, c, s0, s1, want, g);
  }
  /** Whether a variable gets what an operator in Java makes now, and its form is a sequence: if that is too long, the variable needs another form in any case. */ private boolean intoForm;
  /** What TLC has for a name of the specification. */
  private V constant(Value v, SymbolNode n, V[] s0, V[] s1) {
    Value w = Questions.sorted(v); if (w != null) return new V.Known(w);
    boolean d = n instanceof OpDefNode && ((OpDefNode) n).getArity() == 0; if (d && sequences(v)) return eval(((OpDefNode) n).getBody(), Scope.Empty, s0, s1);
    return d ? new V.Other(v, n) : new V.Other(quiet.copy(v, Compiler::fresh), null);
  }
  /**
   * Something that uses itself. As long as nothing depends on a condition that is only known later, it is written out: it comes to its end while the code is written, or it never does, and then it is TLC's. `strict`: it must not go on behind such
   * a condition at all.
   */
  private V again(Object name, Supplier<V> r) {
    int[] n = depth.computeIfAbsent(name, k -> new int[3]); int count = n[0], list = n[1], far = n[2];
    // In the code of a question about something that uses itself, the next round is a question again.
    boolean mine = topIn != null && (count == 0 ? n[2] == 0 && first == null : first == name); if (mine) first = name;
    if (count > 0 && list != code.branch && strict == name) throw new Whole();
    if (count > 0 && list != code.branch && ++n[2] > (mine || hard > 0 ? 0 : FAR)) { n[2] = far; if (here != null) throw new Whole(); throw ask("something that uses itself"); }
    n[0]++; n[1] = code.branch;
    try { return r.get(); }
    catch (Whole x) { if (count > 0 || known != null) throw x; throw ask("something that uses itself"); } finally { n[0] = count; n[1] = list; n[2] = far; }
  }
  /** How often something that uses itself is written out behind conditions that are only known later, where it can't be a question. What goes further than that is up to TLC. */
  private static final int FAR = 100;
  private Map<Object, int[]> depth = new IdentityHashMap<>();
  /** Operators that use themselves, as functions. */
  final Calls calls = new Calls(this); private static final boolean CALLS = !"false".equals(System.getProperty("stla.compile.calls"));
  /** Writes another piece of code in the middle of this one. All that belongs to the present one is put aside. */
  void apart(Code k, Runnable r) {
    Code code0 = code; boolean keep0 = keep; int made0 = made; V[] here0 = here, given0 = given; Shape goal0 = goal, aim0 = aim; OpApplNode top0 = top; Scope in0 = topIn; Object first0 = first, strict0 = strict; Map<V, int[]> boxes0 = boxes; Map<Object, int[]> depth0 = depth; Known known0 = known; int stop0 = effort.stop; effort.stop = 0;
    code = k; k.effort = effort; keep = false; here = given = null; goal = aim = null; top = null; topIn = null; first = strict = null; known = null; boxes = new IdentityHashMap<>(); depth = new IdentityHashMap<>(); for (Lazy z : lazies.values()) z.fat = 0;
    try { r.run(); } catch (Code.TooLong x) { if (x.looks) throw x; throw ask("a function that gets too long"); } catch (Whole x) { throw ask("something that uses itself"); }
    finally { code = code0; keep = keep0; made = made0; here = here0; given = given0; goal = goal0; aim = aim0; top = top0; topIn = in0; first = first0; strict = strict0; boxes = boxes0; depth = depth0; known = known0; effort.stop = stop0; for (Lazy z : lazies.values()) z.fat = 0; }
  }
  /** What must not go on behind a condition that is only known later: then a function is shorter. */
  private Object strict;
  /**
   * A call of an operator that uses itself. Written out, it needs no function and no question, but how deep it goes has to be known here: some argument decides it, such as a known set of which each call takes one member away. So it is written out
   * as long as an argument is known and changes, nothing in it asks in every case, and it stays short. Otherwise it is a function; and if there is none, a question.
   *
   * Ported from blood-tla (https://github.com/BeLazy167/blood-tla), Copyright (c) 2026 BeLazy167, MIT license, see spec/LICENSE-blood-tla: `value_of`, `write_out`, `known_arguments` and `write_call_out`, from src/code.blood.
   */
  private V self(OpDefNode d, OpApplNode e, Scope c, V[] s0, V[] s1, int want, Supplier<V> r) {
    if (known != null) { Known k = known(d, e, c, s0, s1); if (k == null) throw new Whole(); return with(k, r); }
    V[] v = {null}; if (!tooDeep.contains(source(d))) { Known k = known(d, e, c, s0, s1); if (k != null) { int stop = effort.stop; effort.stop = Math.max(stop, effort.left - WRITTEN_OUT); try { if (code.attempt(() -> v[0] = with(k, r))) return v[0]; if (code.why == Code.LARGE) throw code.why; } catch (Whole x) { } catch (Code.TooLong x) { if (!x.looks || effort.spent(stop)) throw x; } finally { effort.stop = stop; } if (!code.flat()) tooDeep.add(source(d)); } }
    if (CALLS && (here == null || s0 == here) && !keep && calls.can(d)) { if (calls.open(d)) return calls.call(d, e, c, s0, s1, want); if (code.attempt(() -> v[0] = calls.call(d, e, c, s0, s1, want))) return v[0]; if (code.why == Code.LARGE) throw code.why; calls.no(d, code.why); }
    if (e != top || c != topIn) try { return recalled(e, c, s0, s1, want, ask("something that uses itself")); } catch (Code.Ask x) { if (x.never) throw x; }
    return again(d, r);
  }
  /**
   * The value of a function that uses itself: worked out before if its names have only a few values, written out if the argument is known and that comes to an end, else a question. The code of that question calls the function. An action does not do so itself: the same argument comes again and again there, and the answers of a question are kept.
   */
  private V itself(V.Lam f, V a, OpApplNode e, Scope c, V[] s0, V[] s1) {
    boolean may = CALLS && !keep && (here == null || f.s0 == here); if (calls.open(f.expr)) { if (!may) throw ask("a function that uses itself"); return calls.call(f, a); } V[] r = {null};
    if (topIn == null) { if (code.attempt(() -> r[0] = worked(e, c, s0, s1))) return r[0]; Object o = strict; strict = f.expr; try { if (fixed(a) && code.attempt(() -> r[0] = at(f, a))) return r[0]; } finally { strict = o; } throw ask("a function that uses itself"); }
    if (may && calls.can(f.expr)) { if (code.attempt(() -> r[0] = calls.call(f, a))) return r[0]; if (code.why == Code.LARGE) throw code.why; calls.no(f.expr, code.why); } return at(f, a);
  }
  /** What a function that uses itself needs: its arguments, and all that its domains and its body need besides itself. */
  Uses inner(OpApplNode e) { Uses u = new Uses(); u.add(uses(e), NOW); for (FormalParamNode[] p : e.getBdedQuantSymbolLists()) for (FormalParamNode x : p) u.put(x, NOW); return u; }
  /** The names of the place where a function was made, and its arguments. */
  Scope bound(V.Lam f, V a) { for (boolean x : f.expr.isBdedQuantATuple()) if (x) throw ask("a tuple of names for an argument of a function that uses itself"); return bind(f, f.scope, a); }
  /**
   * The value of such a function, in code of its own: `c` has its names and its arguments. TLC has worked out the domains where it made the function, from the same values, so they are the same here. For each application it looks whether the arguments are in them, the first one first, and then works out the body.
   */
  V inside(OpApplNode e, Scope c, V[] s0) {
    V.Lam f = new V.Lam(e, c, s0, null, domains(e, c, s0, null), e.getUnbdedQuantSymbols()[0]); FormalParamNode[][] p = e.getBdedQuantSymbolLists();
    for (int i = 0; i < p.length; i++) for (FormalParamNode x : p[i]) code.need(member((V) c.lookup(x), f.doms[i]), "an argument outside of the domain"); return eval(e.getArgs()[0], inside(f), s0, null);
  }
  /**
   * The value of something that reads no variable by itself, but names that have only a few values together, see `Questions.each`. Where TLC's evaluator fails, the code asks.
   *
   * Ported from blood-tla (https://github.com/BeLazy167/blood-tla), Copyright (c) 2026 BeLazy167, MIT license, see spec/LICENSE-blood-tla: `by_values` and `opened_up`, from src/code.blood.
   */
  private V worked(OpApplNode e, Scope c, V[] s0, V[] s1) {
    ready(needs(uses(e), c), s0, s1, 0); Questions.Each a = q.each(this, e, c, s0, s1, control()); Value[] v = a.all; int n = v.length; long[] good = new long[n]; Value one = null; for (int i = 0; i < n; i++) if (v[i] != null) { good[i] = 1; one = v[i]; }
    if (one == null) throw ask("something that always fails"); code.need(code.table(good, a.at), "something that fails"); for (int i = 0; i < n; i++) if (v[i] == null) v[i] = one; return column(v, a.at);
  }
  /** Works out the arguments that something needs, so that their values are there. */
  private void ready(Needs n, V[] s0, V[] s1, int d) {
    if (n.vars.length > 0 || d > 60) throw ask("something that depends on the state");
    for (int i = 0; i < n.bound.length; i++) if (n.bound[i].value instanceof Lazy) { Lazy z = (Lazy) n.bound[i].value; if (n.at[i] != NOW) throw ask("something about the next state"); if (n.bound[i].name instanceof OpDefNode) ready(needs(z), s0, s1, d + 1); else if (!fixed(z, s0, s1, NOW)) lazy(z, s0, s1, Questions.ANY); }
  }
  /**
   * A definition without arguments: its value is worked out once for each place, like that of an argument. TLC goes into the LET at the start of an action before it makes the action, so the names of that LET are definitions here, too. It works them
   * out again each time, and makes a new function each time. Nobody can see that: what prints or draws something is TLC's. `keep`: the value of a function that TLC does not list counts only where it does not list it either. Null if it needs something
   * that nobody knows.
   *
   * Ported from blood-tla (https://github.com/BeLazy167/blood-tla), Copyright (c) 2026 BeLazy167, MIT license, see spec/LICENSE-blood-tla: `meaning`, from src/code.blood.
   */
  private Lazy named(OpDefNode d, Scope c, V[] s0, V[] s1) {
    Needs n; try { n = needs(uses(d.getBody()), c); } catch (Code.Ask x) { return null; } Lazy z = named(d, c, n, false); return !keep || (inside() || !makes(z)) && have(z, s0, s1) != null ? z : named(d, c, n, true);
  }
  private Lazy named(OpDefNode d, Scope c, Needs n, boolean kept) {
    List<Lazy> l = names.computeIfAbsent(d, k -> new ArrayList<>()); for (Lazy z : l) if (z.listless == kept && Arrays.equals(z.needs.bound, n.bound)) return z;
    Lazy z = new Lazy(d.getBody(), c, false); z.fresh = true; z.listless = kept; z.needs = n; l.add(z); return z;
  }
  private Map<OpDefNode, List<Lazy>> names = new IdentityHashMap<>();
  /** Whether an operator uses itself, also one that comes from an instance of another module: that is another definition, and the one that it comes from is used in it. */
  private boolean itself(OpDefNode d) { return rings.itself(d) || source(d) != d && rings.itself(source(d)); }
  /** The same for one that is written out where it stands. */ boolean loops(OpDefNode d) { return rings.itself(d); }
  private final Rings rings;
  private static OpDefNode source(OpDefNode d) { return d.getSource(); }
  /** The arguments of a call that are known while the code is written; null for each of the others. */
  private static final class Known { final OpDefNode of; final Value[] v; Known(OpDefNode d, Value[] v) { of = d; this.v = v; } }
  /** Those of the call that is being written out. */ private Known known; /** Definitions for which it has failed. */ private final Set<OpDefNode> tooDeep = Collections.newSetFromMap(new IdentityHashMap<>());
  /** Null when none is known, or when they are those of the call around it: then nothing decides how deep it goes. */
  private Known known(OpDefNode d, OpApplNode e, Scope c, V[] s0, V[] s1) {
    ExprOrOpArgNode[] a = e.getArgs(); Value[] v = new Value[a.length]; boolean some = false, same = known != null && known.of == source(d);
    for (int i = 0; i < a.length; i++) {
      if (a[i] instanceof ExprNode) try { Value x = q.constant(this, a[i], c, s0, s1, STEPS, control()); v[i] = x == null ? null : Questions.sorted(x); } catch (Code.Ask x) { } catch (Terms.Full x) { throw x; } catch (RuntimeException | StackOverflowError x) { Run.mine(x); }
      some |= v[i] != null; if (same) try { same = v[i] == null ? known.v[i] == null : known.v[i] != null && v[i].equals(known.v[i]); } catch (RuntimeException x) { same = false; }
    }
    return some && !same ? new Known(source(d), v) : null;
  }
  private V with(Known k, Supplier<V> r) { Known o = known; known = k; try { return r.get(); } finally { known = o; } }
  /** Expressions that were looked at in this try so far. */ int looks() { return WORK - effort.left; }
  /** Before a try to write something. */
  void effort() { effort.begin(WORK); } /** Whether it has looked at too many expressions. */ boolean tired() { return effort.spent(0); }
  /** Before each piece of code. The last one may have ended anywhere. */
  void begin(int hard) { deep = 0; apart = 0; code.effort = effort; known = null; effort.begin(hard >= HARD, terms); this.hard = hard; for (Lazy z : lazies.values()) z.fat = 0; given_.clear(); keep = false; goal = aim = null; made = 0; steps = 1000000; here = null; depth.clear(); boxes.clear(); names.clear(); alike.clear(); }
  private V builtin(int op, OpApplNode e, ExprOrOpArgNode[] args, Scope c, V[] s0, V[] s1, int want, Shape g) {
    switch (op) {
      case OPCODE_cl: case OPCODE_land: return new V.Bool(both(args, 0, c, s0, s1, true));
      case OPCODE_dl: case OPCODE_lor: return new V.Bool(both(args, 0, c, s0, s1, false));
      case OPCODE_implies: { int a = truth(args[0], c, s0, s1); return new V.Bool(lazily(a, () -> truth(args[1], c, s0, s1), 1)); }
      case OPCODE_equiv: { int a = truth(args[0], c, s0, s1), b = truth(args[1], c, s0, s1); return new V.Bool(code.op(Code.EQ, a, b)); }
      case OPCODE_lnot: return new V.Bool(code.not(truth(args[0], c, s0, s1)));
      case OPCODE_eq: case OPCODE_noteq: { V a = eval(args[0], c, s0, s1), b = eval(args[1], c, s0, s1); int k = equal(a, b); return new V.Bool(op == OPCODE_eq ? k : code.not(k)); }
      case OPCODE_in: case OPCODE_notin: { V a = eval(args[0], c, s0, s1), b = eval(args[1], c, s0, s1); int k = member(a, b); return new V.Bool(op == OPCODE_in ? k : code.not(k)); }
      case OPCODE_ite: { int k = truth(args[0], c, s0, s1); return choose(k, () -> toward(g, () -> eval(args[1], c, s0, s1, want)), () -> toward(g, () -> eval(args[2], c, s0, s1, want))); }
      case OPCODE_case: return caseOf(args, 0, null, c, s0, s1, want, g);
      case OPCODE_prime: { if (s1 == null) throw ask("a prime"); return eval(args[0], c, s1, null, want); }
      case OPCODE_nop: return toward(g, () -> eval(args[0], c, s0, s1, want));
      case OPCODE_tup: { V[] v = new V[args.length]; for (int i = 0; i < v.length; i++) { int j = i; v[i] = toward(g != null && g.kind == Shape.FCN && g.form == V.TUPLE && g.parts.length == v.length ? g.parts[i] : null, () -> eval(args[j], c, s0, s1)); } return pack(new V.Fcn(V.TUPLE, V2.numbers(1, args.length), v)); }
      case OPCODE_rc: return record(args, c, s0, s1, g);
      case OPCODE_fc: case OPCODE_nrfs: case OPCODE_rfs: return function(e, c, s0, s1, op == OPCODE_rfs, g);
      case OPCODE_fa: { if (args.length != 2) throw ask("an application"); boolean k = keep; keep = true; V f; try { f = eval(args[0], c, s0, s1); } finally { keep = k; } V a = eval(args[1], c, s0, s1); return f instanceof V.Lam && ((V.Lam) f).self != null ? itself((V.Lam) f, a, e, c, s0, s1) : at(f, a); }
      case OPCODE_rs: { V r = eval(args[0], c, s0, s1); return at(r, new V.Known((Value) args[1].getToolObject(id))); }
      case OPCODE_exc: return except(e, c, s0, s1, g);
      case OPCODE_be: case OPCODE_bf: return any(e, c, s0, s1, op == OPCODE_bf);
      case OPCODE_se: return enumerated(evals(args, c, s0, s1));
      case OPCODE_cup: case OPCODE_cap: case OPCODE_setdiff: { V a = eval(args[0], c, s0, s1), b = eval(args[1], c, s0, s1); V.Set r = op == OPCODE_cup && g != null && g.kind == Shape.SET ? both(a, b, g.list) : null; return r != null ? r : sets(op, a, b, g != null && g.kind == Shape.SET); }
      case OPCODE_subseteq: { V a = eval(args[0], c, s0, s1), b = eval(args[1], c, s0, s1); return new V.Bool(subset(a, b)); }
      case OPCODE_sso: return filter(e, c, s0, s1);
      case OPCODE_domain: domains(e); return domain(eval(args[0], c, s0, s1));
      case OPCODE_union: return union(eval(args[0], c, s0, s1));
      case OPCODE_subset: return subsets(eval(args[0], c, s0, s1));
      case OPCODE_cp: case OPCODE_sof: case OPCODE_sor: { V k = tried(e, c, s0, s1); return k != null && !sequences(value(k)) ? k : lots(op, e, c, s0, s1); }
      case OPCODE_soa: return map(e, c, s0, s1, g != null && g.kind == Shape.EACH ? g.parts[0] : null);
      case OPCODE_bc: return first(e, c, s0, s1);
      // [A]_v, <A>_v and UNCHANGED v in a property or a constraint of a step. TLC works v out in both states, and only if A leaves it open.
      case OPCODE_sa: { int a = truth(args[0], c, s0, s1); return new V.Bool(lazily(code.not(a), () -> same(args[1], c, s0, s1), 1)); }
      case OPCODE_aa: { int a = truth(args[0], c, s0, s1); return new V.Bool(lazily(a, () -> code.not(same(args[1], c, s0, s1)), 0)); }
      case OPCODE_unchanged: return new V.Bool(same(args[0], c, s0, s1));
      case OPCODE_enabled: { apart++; try { return new V.Bool(enabled(args[0], null, c, s0)); } finally { apart--; for (Scope b : needs(uses(args[0]), c).bound) if (b.value instanceof Lazy) passed((Lazy) b.value); } }
      default: throw ask("operator " + op, true);
    }
  }
  private V[] evals(ExprOrOpArgNode[] args, Scope c, V[] s0, V[] s1) { V[] v = new V[args.length]; for (int i = 0; i < v.length; i++) v[i] = eval(args[i], c, s0, s1); return v; }
  private int same(SemanticNode e, Scope c, V[] s0, V[] s1) { if (s1 == null) throw ask("a step without a next state"); V a, b; apart++; try { a = eval(e, c, s0, null); b = eval(e, c, s1, null); } finally { apart--; } return equal(a, b); }
  /** Whether Seq(S) is a part of a set that TLC does not list. */
  static boolean sequences(Value v) {
    if (v instanceof UserValue) return Filled.range(v) != null; // its text would sort the S of TLC's own object
    if (v instanceof SetOfFcnsValue) return sequences(((SetOfFcnsValue) v).domain) || sequences(((SetOfFcnsValue) v).range);
    if (v instanceof SetOfRcdsValue) { for (Value x : ((SetOfRcdsValue) v).values) if (sequences(x)) return true; return false; }
    if (v instanceof SetOfTuplesValue) { for (Value x : ((SetOfTuplesValue) v).sets) if (sequences(x)) return true; return false; }
    if (v instanceof SetCupValue) return sequences(((SetCupValue) v).set1) || sequences(((SetCupValue) v).set2);
    return v instanceof SubsetValue && !(v instanceof KSubsetValue) && sequences(((SubsetValue) v).set);
  }
  /** A set that depends on the state. TLC works its parts out first, in this order, and nothing else until a member is looked for. */
  V lots(int op, OpApplNode e, Scope c, V[] s0, V[] s1) {
    ExprOrOpArgNode[] args = e.getArgs(); V[] p = new V[args.length]; UniqueString[] n = null;
    if (op == OPCODE_sor) {
      n = new UniqueString[p.length];
      for (int i = 0; i < p.length; i++) { ExprOrOpArgNode[] q = ((OpApplNode) args[i]).getArgs(); n[i] = ((StringValue) q[0].getToolObject(id)).getVal(); p[i] = eval(q[1], c, s0, s1); }
      Integer[] o = new Integer[n.length]; for (int i = 0; i < o.length; i++) o[i] = i;
      UniqueString[] m = n; Arrays.sort(o, (a, b) -> m[a].compareTo(m[b]));
      V[] q = new V[p.length]; UniqueString[] w = new UniqueString[p.length];
      for (int i = 0; i < o.length; i++) { q[i] = p[o[i]]; w[i] = n[o[i]]; if (i > 0 && w[i].equals(w[i - 1])) throw ask("a field that comes twice", true); }
      p = q; n = w;
    } else for (int i = 0; i < p.length; i++) p[i] = eval(args[i], c, s0, s1);
    return new V.Lots(op == OPCODE_cp ? V.Lots.PRODUCT : op == OPCODE_sof ? V.Lots.FUNCTIONS : V.Lots.RECORDS, p, n);
  }
  V subsets(V s0) { V s = opened(s0); return s instanceof V.Known && !(((V.Known) s).v instanceof IntervalValue && Shape.long_(((V.Known) s).v)) ? new V.Other(new SubsetValue(((V.Known) s).v), null) : new V.Lots(V.Lots.SUBSETS, new V[] {s}, null); }
  /** A value that was made here. */
  static V known(Value v) { return plain(v) ? new V.Known(v) : new V.Other(v, null); }
  static Value value(V v) { return v instanceof V.Known ? ((V.Known) v).v : ((V.Other) v).v; }
  /** A function with the same domain. */
  static Value sample(V.Fcn f) { Value[] z = new Value[f.vals.length]; Arrays.fill(z, BoolValue.ValFalse); V[] k = V2.known(z); return V2.build(new V.Fcn(f.kind, f.dom, k), null, null); }

  /** The value of something that reads nothing which is only known later, by TLC; null if it does. */
  V constant(OpApplNode e, Scope c, V[] s0, V[] s1) {
    try {
      Value v = q.constant(this, e, c, s0, s1, STEPS, control()); if (v == null) return null;
      Value w = Questions.sorted(v); return w != null ? new V.Known(w) : new V.Other(v, null);
    } catch (Code.Ask | Terms.Full x) { throw x; } catch (RuntimeException | StackOverflowError x) { Run.mine(x); throw ask("a constant that can't be worked out: " + x.getMessage(), true); }
  }
  /** The same, and null also where that is not possible. */
  V tried(OpApplNode e, Scope c, V[] s0, V[] s1) { try { return constant(e, c, s0, s1); } catch (Code.Ask x) { return null; } }

  int both(ExprOrOpArgNode[] args, int i, Scope c, V[] s0, V[] s1, boolean and) {
    int a = truth(args[i], c, s0, s1);
    if (i == args.length - 1) return a;
    return lazily(and ? a : code.not(a), () -> both(args, i + 1, c, s0, s1, and), and ? 0 : 1);
  }
  interface Reg { int get(); }
  /** The value of `then` if `k` is 1, else `other`. What `then` can ask only counts if `k` is 1. */
  /** The value of `yes` if `k` is 1, else that of `no`. */
  int lazily(int k, Reg yes, Reg no) {
    if (code.is(k, 1)) return yes.get(); if (code.is(k, 0)) return no.get(); int to = code.regs++; int[] v = new int[2]; Code.Text a = code.block(() -> { v[0] = yes.get(); code.set(to, v[0]); }), b = code.block(() -> { v[1] = no.get(); code.set(to, v[1]); });
    if (Code.ends(a) && Code.ends(b)) throw ask(code.reason(a)); if (Code.ends(a)) { code.need(code.not(k), code.reason(a)); code.cur.take(b); return v[1]; } if (Code.ends(b)) { code.need(k, code.reason(b)); code.cur.take(a); return v[0]; }
    code.either(to, v[0], v[1]); code.branch(k, a, b); return to;
  }
  int lazily(int k, Reg then, int other) {
    if (code.is(k, 1)) return then.get();
    if (code.is(k, 0)) return code.constant(other);
    int[] r = new int[1];
    Code.Text l = code.block(() -> r[0] = then.get());
    if (Code.ends(l)) { code.need(code.not(k), code.reason(l)); return code.constant(other); }
    if (Code.simple(l)) { code.cur.take(l); int o = code.constant(other); return code.pick(k, r[0], o); }
    int to = code.regs++, with = code.constant(other); code.either(to, r[0], with);
    Code.Text no = new Code.Text(); no.add(new Code.Ins(Code.MOVE, 0, with, 0, 0, to));
    l.add(new Code.Ins(Code.MOVE, 0, r[0], 0, 0, to));
    code.branch(k, l, no);
    return to;
  }
  V choose(int k, Supplier<V> yes, Supplier<V> no) {
    if (code.is(k, 1)) return yes.get();
    if (code.is(k, 0)) return no.get();
    V[] r = new V[2];
    Code.Text a = code.block(() -> r[0] = yes.get()), b = code.block(() -> r[1] = no.get());
    if (Code.ends(a)) { code.need(code.not(k), code.reason(a)); code.cur.take(b); if (r[1] == null) throw ask(code.reason(b)); return r[1]; }
    if (Code.ends(b)) { code.need(k, code.reason(b)); code.cur.take(a); return r[0]; }
    if (Code.simple(a) && Code.simple(b) && merges(r[0], r[1])) { code.cur.take(a); code.cur.take(b); return merge(r[0], r[1], (x, y) -> code.pick(k, x, y)); }
    List<int[]> moves = new ArrayList<>();
    V m = merge(r[0], r[1], new Two() {
      public int of(int x, int y) { int to = code.regs++; moves.add(new int[] {to, x, y}); code.either(to, x, y); return to; }
      public int first(Reg q) { return within(a, q); }
      public int second(Reg q) { return within(b, q); }
    });
    for (int[] t : moves) { a.add(new Code.Ins(Code.MOVE, 0, t[1], 0, 0, t[0])); b.add(new Code.Ins(Code.MOVE, 0, t[2], 0, 0, t[0])); }
    code.branch(k, a, b);
    return m;
  }
  interface Two { int of(int a, int b); default int first(Reg r) { return r.get(); } default int second(Reg r) { return r.get(); } }
  static V.Fcn tuple(V v) { V.Fcn f = v instanceof V.Fcn ? (V.Fcn) v : v instanceof V.Known && ((V.Known) v).v instanceof TupleValue ? V2.open(((V.Known) v).v) : null; return f != null && f.kind == V.TUPLE ? f : null; }
  /** So many places a sequence may have in registers. */ private static final int PLACES = 16;
  V.Seq seq(int len, V[] vals) { if (vals.length > PLACES) throw ask("a long sequence"); if (code.known(len) == null) code.most.merge(len, vals.length, Math::min); return new V.Seq(len, vals); }
  /** Any tuple as a sequence. */
  V.Seq seq(V v) { return seq(v, null); }
  /**
   * The same for a value that may stand behind the end of another sequence: `there` says whether it does not; null if that is certain. What stands behind an end has only zeros, whatever its form is, and that has to stay so when it gets
   * another form: a tuple of two that is not there is a sequence of length 0, not of length 2. Else a state could have two rows, and would count twice.
   */
  private V.Seq seq(V v, Reg there) {
    if (v instanceof V.Seq) { V.Seq s = (V.Seq) v; if (code.known(s.len) == null) code.most.merge(s.len, s.vals.length, Math::min); return s; } V.Fcn f = tuple(v); if (f == null) throw ask("a sequence");
    int n = code.constant(f.vals.length); return seq(there == null ? n : code.pick(there.get(), n, code.constant(0)), f.vals);
  }
  /** Whether a place of a sequence is before its end. */
  private Reg before(V.Seq s, int i) { return () -> i < s.vals.length ? code.op(Code.LT, code.constant(i), s.len) : code.constant(0); }
  /** The number of a value, 0 if it is not there. */
  private int box(V v, Reg there) { return there == null || v instanceof V.Any ? box(v) : behindEnd(v) ? code.constant(0) : lazily(there.get(), () -> box(v), 0); }
  /** Whether this is what stands behind the end of a sequence, see `zero`, with a string in it: no string has the number 0. Nobody ever takes such an element, so nobody has to ask for its number either. */
  private boolean behindEnd(V v) { if (v instanceof V.Str) return code.is(((V.Str) v).r, 0); if (v instanceof V.Seq) return false; V.Fcn f = v instanceof V.Fcn ? (V.Fcn) v : null; if (f != null) for (V x : f.vals) if (behindEnd(x)) return true; return false; }
  /** What stands behind the end of a sequence with elements of this form. */
  V zero(V v) {
    int k = kind(v);
    if (v instanceof V.Any) return new V.Any(code.constant(0));
    if (v instanceof V.Place) return new V.Place(((V.Place) v).list, code.constant(0));
    if (k == 1) return new V.Int(code.constant(0));
    if (k == 2) return new V.Str(code.constant(0));
    if (Shape.model(k)) return new V.Mod(code.constant(0), k);
    if (k == 4) return new V.Bool(code.constant(0));
    if (v instanceof V.Seq) { V[] l = new V[((V.Seq) v).vals.length]; for (int i = 0; i < l.length; i++) l[i] = zero(((V.Seq) v).vals[i]); return new V.Seq(code.constant(0), l); }
    if (k == 5 && !interval(v)) { V.Set s = set(v); if (s != null) return new V.Set(s.list, none(s.list.length)); }
    if (k == 6) { V.Fcn f = fcn(v); V[] l = new V[f.vals.length]; for (int i = 0; i < l.length; i++) l[i] = zero(f.vals[i]); return new V.Fcn(f.kind, f.dom, l); }
    throw ask("a sequence of such values");
  }
  V nth(V.Seq s, int i, V like) { return i < s.vals.length ? s.vals[i] : zero(like); }
  int within(Code.Text l, Reg r) { int[] k = new int[1]; code.more(l, () -> k[0] = r.get()); return k[0]; }
  /** Whether it is a string with a character that TLC's fingerprint takes only a part of. In a register nobody would see that any more, and such a value must not get into a state, see `Shape.wide`. */
  private static boolean far(V v) { return v instanceof V.Known && ((V.Known) v).v instanceof StringValue && Shape.wide(((V.Known) v).v); }
  /** Whether one description of a fast form fits both. It writes nothing. */
  private boolean merges(V a, V b) {
    if (a == b) return true; if (far(a) || far(b)) return false; if (a instanceof V.Place || b instanceof V.Place) return joint(a, b) != null; if (a instanceof V.Any || b instanceof V.Any) return a instanceof V.Any && b instanceof V.Any;
    int k = kind(a), l = kind(b); if (k != l || k == 0) return false; if (k < 5) return true; if (a instanceof V.Few || b instanceof V.Few) return together(a, b) != 0;
    if (k == 5) { if (interval(a) || interval(b)) return interval(a) && interval(b); V.Set s = set(a), t = set(b); return s != null && t != null && terms.lists.join(s.list, t.list) != null; }
    if (a instanceof V.Seq || b instanceof V.Seq || tuple(a) != null && tuple(b) != null && tuple(a).vals.length != tuple(b).vals.length) {
      V[] x = elements(a), y = elements(b); if (x == null || y == null || Math.max(x.length, y.length) > 16) return false; V e = null;
      for (V[] z : new V[][] {x, y}) for (V v : z) { if (!zeros(v)) return false; if (e == null) e = v; else if (!alike(e, v)) return false; } return true;
    }
    V.Fcn g = functions(a), h = functions(b); return g != null && h != null && g.kind == h.kind && V2.same(g.dom, h.dom);
  }
  /** The same for elements of a sequence: all parts have to fit, too. */
  private boolean alike(V a, V b) {
    code.step();
    if (!merges(a, b)) return false; if (a instanceof V.Place || b instanceof V.Place || kind(a) != 6 || a instanceof V.Any) return true; // a list has room for all of it if (a instanceof V.Seq || b instanceof V.Seq) return true;
    V.Fcn g = functions(a), h = functions(b); if (g == null || h == null || g.vals.length != h.vals.length) return true; for (int i = 0; i < g.vals.length; i++) if (!alike(g.vals[i], h.vals[i])) return false; return true;
  }
  static V.Fcn functions(V v) { return v instanceof V.Known ? V2.open(((V.Known) v).v) : v instanceof V.Fcn ? (V.Fcn) v : null; }
  private static V[] elements(V v) { if (v instanceof V.Seq) return ((V.Seq) v).vals; V.Fcn f = tuple(v); return f == null ? null : f.vals; }
  /** Whether a sequence can have such elements: all zeros are possible, and mean nothing. */
  private boolean zeros(V v) {
    if (v instanceof V.Any || v instanceof V.Place) return true; int k = kind(v); if (k == 0) return false; if (k < 5) return true; if (k == 5) return !interval(v) && set(v) != null;
    V[] l = v instanceof V.Seq ? ((V.Seq) v).vals : functions(v) == null ? null : functions(v).vals; if (l == null) return false; for (V x : l) if (!zeros(x)) return false; return true;
  }
  /** One description for two values. Constants stand outside of the branches, so they have been written before. */
  V merge(V a, V b, Two f) { return merge(a, b, f, null, null); }
  /** `x` and `y`: whether `a` and `b` are there, see `seq`. */
  private V merge(V a, V b, Two f, Reg x, Reg y) {
    if (a == b) return a;
    if (x == null && y == null && (a instanceof V.Lam || b instanceof V.Lam) && counts(a) && counts(b)) { V[] r = {a, b}; if (a instanceof V.Lam) f.first(() -> { r[0] = all((V.Lam) a); return 0; }); if (b instanceof V.Lam) f.second(() -> { r[1] = all((V.Lam) b); return 0; }); return merge(r[0], r[1], f, null, null); }
    if (x == null && y == null && calls.open() && (unites(a) || unites(b))) { V[] r = {a, b}; f.first(() -> { r[0] = united(a); return 0; }); f.second(() -> { r[1] = united(b); return 0; }); if (r[0] != a || r[1] != b) return merge(r[0], r[1], f, null, null); }
    if ((a instanceof V.Loose || b instanceof V.Loose) && x == null && y == null) {
      V.Loose[] w = {null, null}; f.first(() -> { w[0] = loose(a); return 0; }); f.second(() -> { w[1] = loose(b); return 0; }); Value[] l = terms.lists.join(w[0].set.list, w[1].set.list); if (l == null) throw ask("sets that don't fit"); Value[] from = beside(w[0].from, w[1].from);
      int[][] m = {null, null}; f.first(() -> { m[0] = move(w[0].set, l); return 0; }); f.second(() -> { m[1] = move(w[1].set, l); return 0; }); int[] r = new int[m[0].length]; for (int i = 0; i < r.length; i++) r[i] = f.of(m[0][i], m[1][i]); return new V.Loose(new V.Set(l, r), from);
    }
    if (a instanceof V.Known && b instanceof V.Known) { Value c = ((V.Known) a).v, d = ((V.Known) b).v; if (c == d || Shape.atom(c) != 0 && Shape.atom(c) == Shape.atom(d) && c.equals(d)) return a; }
    if (a instanceof V.Place || b instanceof V.Place || !merges(a, b)) {
      if (x == null && y == null && numbers(a) && numbers(b)) return new V.Int(f.of(f.first(() -> num(a)), f.second(() -> num(b))));
      Value[] l = joint(a, b); if (l != null) return new V.Place(l, f.of(f.first(() -> spot(a, l, x)), f.second(() -> spot(b, l, y))));
    }
    if (!merges(a, b) || a instanceof V.Any) { int c = f.first(() -> box(a, x)), d = f.second(() -> box(b, y)); return new V.Any(f.of(c, d)); }
    if (isInt(a)) return new V.Int(f.of(num(a), num(b)));
    if (isBool(a)) return new V.Bool(f.of(bool(a), bool(b)));
    if (str(a) >= 0) return new V.Str(f.of(str(a), str(b)));
    if (mod(a) >= 0) return new V.Mod(f.of(mod(a), mod(b)), kind(a));
    if (interval(a)) { V.Range[] r = new V.Range[2]; f.first(() -> { r[0] = range(a); return 0; }); f.second(() -> { r[1] = range(b); return 0; }); return new V.Range(f.of(r[0].lo, r[1].lo), f.of(r[0].hi, r[1].hi)); }
    if (a instanceof V.Seq || b instanceof V.Seq || tuple(a) != null && tuple(b) != null && tuple(a).vals.length != tuple(b).vals.length) {
      V.Seq[] q = new V.Seq[2];
      f.first(() -> { q[0] = seq(a, x); return 0; }); f.second(() -> { q[1] = seq(b, y); return 0; });
      V[] l = new V[Math.max(q[0].vals.length, q[1].vals.length)];
      for (int i = 0; i < l.length; i++) { int j = i; V[] p = new V[2]; f.first(() -> { p[0] = nth(q[0], j, q[1].vals.length > j ? q[1].vals[j] : null); return 0; }); f.second(() -> { p[1] = nth(q[1], j, q[0].vals.length > j ? q[0].vals[j] : null); return 0; }); l[i] = merge(p[0], p[1], f, before(q[0], j), before(q[1], j)); }
      return seq(f.of(q[0].len, q[1].len), l);
    }
    if (a instanceof V.Few || b instanceof V.Few) return both(a, b, f);
    V.Set s = kind(a) == 5 ? set(a) : null, t = s != null ? set(b) : null;
    if (s != null) { Value[] l = terms.lists.join(s.list, t.list); int[][] m = {null, null}; f.first(() -> { m[0] = move(s, l); return 0; }); f.second(() -> { m[1] = move(t, l); return 0; }); int[] w = new int[m[0].length]; for (int i = 0; i < w.length; i++) w[i] = f.of(m[0][i], m[1][i]); return new V.Set(l, w); }
    V.Fcn g = functions(a), h = functions(b); V[] v = new V[g.vals.length]; for (int i = 0; i < v.length; i++) v[i] = merge(g.vals[i], h.vals[i], f, x, y); return new V.Fcn(g.kind, g.dom, v);
  }
  V.Range range(V v) { if (v instanceof V.Range) return (V.Range) v; IntervalValue i = (IntervalValue) ((V.Known) v).v; return new V.Range(code.constant(i.low), code.constant(i.high)); }
  static boolean interval(V v) { return v instanceof V.Range || v instanceof V.Known && ((V.Known) v).v instanceof IntervalValue; }
  V caseOf(ExprOrOpArgNode[] args, int i, ExprOrOpArgNode other, Scope c, V[] s0, V[] s1, int want, Shape g) {
    if (i == args.length) { if (other == null) throw ask("CASE without a true condition", true); return eval(other, c, s0, s1, want); }
    ExprOrOpArgNode[] p = ((OpApplNode) args[i]).getArgs();
    if (p[0] == null) return caseOf(args, i + 1, p[1], c, s0, s1, want, g);
    int k = truth(p[0], c, s0, s1);
    return choose(k, () -> toward(g, () -> eval(p[1], c, s0, s1, want)), () -> caseOf(args, i + 1, other, c, s0, s1, want, g));
  }

  // ---------------------------------------------------------------- values of a list

  // This part is ported from blood-tla (https://github.com/BeLazy167/blood-tla), Copyright (c) 2026 BeLazy167, MIT license, see spec/LICENSE-blood-tla: one form for two descriptions (`joint`, from `in_one_list`), fields and
  // applications by a table (`column`, `applied`, from `field_of_one` and `selected`), the number of a value among all that a description stands for (`count`, `nth`, `spot`, from `count_values`, `value_at` and
  // `place_in`), and membership by a table (`within`, from `one_in`): src/code.blood and docs/engine.md, sections 3 and 4.

  /** The list for two descriptions together, if each of them is one of a few known values; else null. */
  private Value[] joint(V a, V b) { Value[] x = some(a), y = some(b); return x == null || y == null ? null : terms.lists.both(x, y); }
  /** All values that it can have, if there are only a few, in the order of `nth`; else null. Writes nothing. */
  private Value[] some(V v) { if (v instanceof V.Place) return ((V.Place) v).list; if (v instanceof V.Known) return ((V.Known) v).alone(); int n = v instanceof V.Set ? 0 : many(v); if (n == 0 || n > Shape.FEW) return null; Value[] l = new Value[n]; for (int i = 0; i < n; i++) l[i] = nth(v, i); return l; }
  private static boolean numbers(V v) { if (v instanceof V.Place) { for (Value x : ((V.Place) v).list) if (!(x instanceof IntValue)) return false; return true; } return isInt(v); }
  /**
   * One of the values that stand at the places of a list, by a table: again a place in a list if they can stand in one. So the field of a record that is one of a few is one of a few, too.
   */
  private V column(Value[] v, int p) { return column(terms.lists.column(v), p); }
  private V column(Lists.Column c, int p) { return c.list == null ? new V.Any(code.table(c.words, p)) : c.list.length == 1 ? known(c.list[0]) : new V.Place(c.list, code.table(c.words, p)); }
  /** The same value in a form that all operators know: a number, a set as bits, a function with a place in a list for each argument. All of it comes out of tables. Any other description stays as it is. */
  V opened(V v) {
    if (!(v instanceof V.Place)) return v; V.Place p = (V.Place) v; Value[] l = p.list; int n = l.length; Long k = code.known(p.r); if (k != null) return known(l[(int) (long) k]); if (n == 1) return known(l[0]);
    long[] w = new long[n]; int a = Shape.atom(l[0]); boolean same = true, bool = true, set = true; for (Value x : l) { same &= a != 0 && Shape.atom(x) == a; bool &= x instanceof BoolValue; set &= x instanceof SetEnumValue; }
    if (bool) { for (int i = 0; i < n; i++) w[i] = ((BoolValue) l[i]).val ? 1 : 0; return new V.Bool(code.table(w, p.r)); }
    if (same) { for (int i = 0; i < n; i++) w[i] = a == 1 ? ((IntValue) l[i]).val : a == 2 ? kept.add(((StringValue) l[i]).val) : ((ModelValue) l[i]).index; int r = code.table(w, p.r); return a == 1 ? new V.Int(r) : a == 2 ? new V.Str(r) : new V.Mod(r, a); }
    if (set) {
      List<Value> all = new ArrayList<>(); for (Value x : l) all.addAll(Arrays.asList(Shape.elements((SetEnumValue) x))); Value[] m = terms.lists.from(all);
      if (m != null) { int[] r = new int[V.words(m.length)]; for (int j = 0; j < r.length; j++) { Arrays.fill(w, 0); for (int i = 0; i < n; i++) for (Value x : Shape.elements((SetEnumValue) l[i])) { int q = place(m, x); if (q / V.EACH == j) w[i] |= 1L << q % V.EACH; } r[j] = code.table(w, p.r); } return new V.Set(m, r); }
    }
    V.Fcn[] f = new V.Fcn[n]; boolean all = true; for (int i = 0; i < n && all; i++) { f[i] = kind(new V.Known(l[i])) == 6 ? V2.open(l[i]) : null; all = f[i] != null && f[i].kind == f[0].kind && V2.same(f[i].dom, f[0].dom); }
    if (!all) return new V.Any(box(v)); V[] r = new V[f[0].vals.length]; for (int j = 0; j < r.length; j++) { Value[] c = new Value[n]; for (int i = 0; i < n; i++) c[i] = ((V.Known) f[i].vals[j]).v; r[j] = column(c, p.r); } return new V.Fcn(f[0].kind, f[0].dom, r);
  }
  private V[] opened(V[] l) { V[] r = new V[l.length]; for (int i = 0; i < r.length; i++) r[i] = opened(l[i]); return r; }
  /**
   * How many values a description can stand for, and in `at` the number of the one that is there: 0 if there are too many.
   *
   * Ported from blood-tla (https://github.com/BeLazy167/blood-tla), Copyright (c) 2026 BeLazy167, MIT license, see spec/LICENSE-blood-tla: `count_values`, `how_many`, `value_at` and `list_of`, from src/code.blood.
   */
  private int count(V v, int[] at) { int n = many(v); if (n > 0) at[0] = number(v); return n; }
  private int number(V v) {
    if (v instanceof V.Known) return code.constant(0); if (v instanceof V.Place) return ((V.Place) v).r; if (v instanceof V.Bool) return bool(v); if (v instanceof V.Set) return code.op(Code.AND, ((V.Set) v).r, code.constant((1L << ((V.Set) v).list.length) - 1)); if (v instanceof V.Int) { long low = ends((V.Int) v)[0]; return code.op(Code.SUB, num(v), code.constant(low)); }
    int r = code.constant(0); for (V x : ((V.Fcn) v).vals) r = code.op(Code.ADD, code.op(Code.MUL, r, code.constant(many(x))), number(x)); return r;
  }
  /** The least and the largest value that a number can have wherever its register can be read. What the number itself says holds everywhere only for the words that the code gets: a member that is not there has 0, and the code may look at it all the same. */
  long[] ends(V.Int i) { long[] s = code.span(i.r); return s != null ? s : i.r < code.inputs ? new long[] {i.lo, i.hi} : new long[] {Integer.MIN_VALUE, Integer.MAX_VALUE}; }
  /** The value with this number. */
  private Value nth(V v, int k) {
    if (v instanceof V.Known) return ((V.Known) v).v; if (v instanceof V.Place) return ((V.Place) v).list[k]; if (v instanceof V.Bool) return k == 1 ? BoolValue.ValTrue : BoolValue.ValFalse; if (v instanceof V.Int) return IntValue.gen((int) ends((V.Int) v)[0] + k); if (v instanceof V.Set) { Value[] l = ((V.Set) v).list; ValueVec w = new ValueVec(); for (int i = 0; i < l.length; i++) if ((k >> i & 1) != 0) w.addElement(l[i]); return new SetEnumValue(w, true); }
    V.Fcn f = (V.Fcn) v; Value[] e = new Value[f.vals.length]; for (int i = e.length - 1; i >= 0; i--) { int n = many(f.vals[i]); e[i] = nth(f.vals[i], k % n); k /= n; } return V2.whole(f, e);
  }
  private int many(V v) {
    if (v instanceof V.Known) return 1; if (v instanceof V.Place) return ((V.Place) v).list.length; if (v instanceof V.Bool) return 2; if (v instanceof V.Int) { long[] s = ends((V.Int) v); return s[0] > s[1] || s[1] - s[0] >= Shape.FEW ? 0 : (int) (s[1] - s[0]) + 1; } if (v instanceof V.Set) { int n = ((V.Set) v).list.length; return n <= 8 ? 1 << n : 0; }
    if (!(v instanceof V.Fcn)) return 0; int n = 1; for (V x : ((V.Fcn) v).vals) { int k = many(x); if (k == 0 || n * k > 1024) return 0; n *= k; } return n;
  }
  /** The place of a value in a list. The code asks if it is not there. */
  int spot(V v, Value[] l) {
    if (v instanceof V.Known) { int k = terms.lists.of(l).place(terms.of(((V.Known) v).v)); if (k < 0) throw ask(NEW); return code.constant(k); } if (v instanceof V.Place && terms.lists.same(((V.Place) v).list, l)) return ((V.Place) v).r;
    int[] at = {0}; int n = v instanceof V.Any || opens(v) ? 0 : count(v, at), p; if (n > 0) { Lists.One o = terms.lists.of(l); long[] w = new long[n]; for (int i = 0; i < n; i++) w[i] = Math.max(-1, o.place(terms.of(nth(v, i)))); p = code.table(w, at[0]); } else p = q.spot(code, l, box(v));
    int no = code.op(Code.LT, p, code.constant(0)); if (code.is(no, 0)) return p; code.need(code.not(no), NEW); return code.own(p); // only behind this test it is a place
  }
  /** The same for an element of a sequence, see `merge`: 0 if it is not there. */
  private int spot(V v, Value[] l, Reg there) { return there == null ? spot(v, l) : lazily(there.get(), () -> spot(v, l), 0); }
  /** For each value of a list the place of the one that is equal to it in another list, or -1. Null if TLC can't compare all of them. */
  private long[] equals(Value[] from, Value[] to) { if (!terms.lists.near(from, to)) return null; Lists.One o = terms.lists.of(to); long[] w = terms.lists.of(from).words, r = new long[w.length]; for (int i = 0; i < r.length; i++) r[i] = o.alike(w[i]); return r; }
  /** Whether a value of a list is equal to another value; -1 if there is no short way. */
  private int among(V a, V b) {
    if (!(a instanceof V.Place)) { V x = a; a = b; b = x; } V.Place p = (V.Place) a; Value[] l = some(b); if (l == null) return -1; long[] t = equals(l, p.list); if (t == null) return -1;
    return code.op(Code.EQ, p.r, code.table(t, number(b)));
  }
  /** Whether a value of a list is in a set. What TLC says for each of the values is a table; where it fails, the code asks. */
  private int within(V.Place p, V s) {
    if (s instanceof V.Set) { V.Set t = (V.Set) s; if (t.list.length == 0) return code.constant(0); long[] k = equals(p.list, t.list); if (k == null) return -1; for (int i = 0; i < k.length; i++) if (k[i] >= 0) k[i] = V.place((int) k[i]); int at = code.table(k, p.r); return lazily(code.not(code.op(Code.LT, at, code.constant(0))), () -> at(t, at), 0); }
    if (s instanceof V.Other) return among(p, (V.Other) s); if (!(s instanceof V.Known) || kind(s) != 5) return -1; Value v = ((V.Known) s).v; long[] in = new long[p.list.length], ok = new long[in.length]; boolean some = false;
    for (int i = 0; i < in.length; i++) try { in[i] = tlc2.value.impl.Filled.member(v, p.list[i]) ? 1 : 0; ok[i] = 1; some = true; } catch (RuntimeException e) { }
    if (!some) throw ask("a member that can't be compared"); code.need(code.table(ok, p.r), "a member that can't be compared"); return code.table(in, p.r);
  }
  /**
   * The same for a set that TLC does not list, such as the S of a Seq(S): the code finds out for each value of the list what it would say if it were that one, and the answers are a table. -1 if one of them needs a question or asks. Without this, each element of a sequence would be a question of its own. That is too much, so the whole sequence is one, and in
   * some models it gets a new answer for nearly each state.
   */
  private int among(V.Place p, V.Other s) {
    Map<Lists.One, long[]> m = whether.computeIfAbsent(s.v, k -> new IdentityHashMap<>()); Lists.One l = terms.lists.of(p.list); long[] in = m.get(l);
    if (in == null) {
      long[] w = new long[p.list.length]; in = code.attempt(() -> { Code.Ins had = code.cur.last; for (int i = 0; i < w.length; i++) { Long k = code.known(contains(known(p.list[i]), s)); if (k == null) throw ask("a member that is only known later"); w[i] = k; } if (Code.asks(had == null ? code.cur.first : had.next)) throw ask("a member that asks"); }) ? w : NEVER; m.put(l, in);
    }
    return in == NEVER ? -1 : code.table(in, p.r);
  }
  /** For each set that TLC does not list and each list the answers for all values. */ private final Map<Value, Map<Lists.One, long[]>> whether = new IdentityHashMap<>(); private static final long[] NEVER = new long[0];
  /** What one of some functions gives for an argument that is known; null if there is no short way. */
  private V applied(V.Place f, Value a) {
    Lists.Given g = terms.lists.given(f.list, a, x -> kind(new V.Known(x)) == 6 ? V2.open(x) : null); if (g == null) return null; code.need(code.table(g.ok, f.r), "an argument outside of the domain"); return column(g.vals, f.r);
  }

  // ---------------------------------------------------------------- atoms

  static boolean isInt(V v) { return v instanceof V.Int || v instanceof V.Known && ((V.Known) v).v instanceof IntValue; }
  static boolean isBool(V v) { return v instanceof V.Bool || v instanceof V.Known && ((V.Known) v).v instanceof BoolValue; }
  int num(V v) {
    if (v instanceof V.Place) { V o = opened(v); if (!(o instanceof V.Place)) return num(o); }
    if (v instanceof V.Any) { int r = forms.atom(code, ((V.Any) v).r, Terms.INT); if (code.span(r) == null) code.span(r, Integer.MIN_VALUE, Integer.MAX_VALUE); return r; }
    if (v instanceof V.Int) { V.Int i = (V.Int) v; if (code.span(i.r) == null) if (i.r < code.inputs) code.span(i.r, i.lo, i.hi); else code.span(i.r, Integer.MIN_VALUE, Integer.MAX_VALUE); return i.r; } if (isInt(v)) return code.constant(((IntValue) ((V.Known) v).v).val); throw ask("not a number", !open(v));
  }
  int bool(V v) {
    if (v instanceof V.Place) return bool(opened(v));
    if (v instanceof V.Any) { int r = ((V.Any) v).r, t = code.op(Code.EQ, r, code.constant(terms.of(BoolValue.ValTrue))); code.need(code.or(t, code.op(Code.EQ, r, code.constant(terms.of(BoolValue.ValFalse)))), "not a boolean"); return t; }
    if (v instanceof V.Bool) { int r = ((V.Bool) v).r; if (code.span(r) == null) code.span(r, 0, 1); return r; } if (isBool(v)) return code.constant(((BoolValue) ((V.Known) v).v).val ? 1 : 0); throw ask("not a boolean", true);
  }
  /** The register of a string, or -1. In it nobody sees any more what characters it has, so one that must not get into a state has none, see `far`. */
  int str(V v) { if (far(v)) throw ask("a string that TLC takes only a part of for its fingerprint"); return name(v); }
  /** The same for a comparison: there, TLC takes all of it. */
  private int name(V v) { return v instanceof V.Str ? ((V.Str) v).r : v instanceof V.Known && ((V.Known) v).v instanceof StringValue ? code.constant(kept.add(((StringValue) ((V.Known) v).v).val)) : -1; }
  int mod(V v) { return v instanceof V.Mod ? ((V.Mod) v).r : v instanceof V.Known && ((V.Known) v).v instanceof ModelValue ? code.constant(((ModelValue) ((V.Known) v).v).index) : -1; }
  /** 1 number, 2 string, 3 or less than 0 model value, see `Shape.atom`, 4 boolean, 5 set, 6 function, 0 not known. */
  static int kind(V v) {
    if (v instanceof V.Known) { Value x = ((V.Known) v).v; int a = Shape.atom(x); return a != 0 ? a : x instanceof BoolValue ? 4 : x instanceof TupleValue || x instanceof RecordValue || x instanceof FcnRcdValue ? 6 : x instanceof SetEnumValue || x instanceof IntervalValue ? 5 : 0; }
    return v instanceof V.Int ? 1 : v instanceof V.Str ? 2 : v instanceof V.Mod ? ((V.Mod) v).type : v instanceof V.Bool ? 4 : v instanceof V.Set || v instanceof V.Few || v instanceof V.One || v instanceof V.Range ? 5 : v instanceof V.Fcn || v instanceof V.Seq ? 6 : 0;
  }
  private static final Questions.Does EQUAL = v -> v[0].equals(v[1]) ? BoolValue.ValTrue : BoolValue.ValFalse, MEMBER = v -> tlc2.value.impl.Filled.member(v[1], v[0]) ? BoolValue.ValTrue : BoolValue.ValFalse,
      SUBSET = v -> v[0] instanceof Enumerable ? tlc2.value.impl.Filled.subset(v[0], v[1]) : null;
  private V listed(V v) { return v instanceof V.Lam ? all((V.Lam) v) : v; }
  /** Whether two values are equal. Asks where TLC can't compare them. */
  int equal(V a, V b) {
    if (a instanceof V.Place || b instanceof V.Place) { int k = among(a, b); return k >= 0 ? k : equal(opened(a), opened(b)); }
    V x = values(a), y = values(b); int[] r = {0};
    if (!(x instanceof V.Any || y instanceof V.Any || open(x) || open(y)) && code.attempt(() -> r[0] = equals(x, y))) return r[0];
    if ((open(x) || open(y)) && code.attempt(() -> { V.Set s = bits(x, true); r[0] = equals(s, bits(y, true)); })) return r[0];
    if (opens(x) || opens(y)) return q.ask(this, "=", Questions.BOOL, EQUAL, x, y);
    if (x instanceof V.Any && y instanceof V.Set || x instanceof V.Set && y instanceof V.Any) {
      V.Any u = (V.Any) (x instanceof V.Any ? x : y); V.Set v = (V.Set) (x instanceof V.Any ? y : x);
      return lazily(q.inside(code, v.list, u.r, 1), () -> { V.Set w = over(u, v.list, false); int k = code.constant(1); for (int i = 0; i < w.w.length; i++) k = code.and(k, code.op(Code.EQ, w.w[i], v.w[i])); return k; }, 0);
    }
    // Values with the same class are equal. For two others TLC says that they are not, or it can't compare them.
    int i = box(x), j = box(y), low = code.constant(0xFFFFFFFFL), k = code.op(Code.EQ, code.op(Code.AND, i, low), code.op(Code.AND, j, low));
    // Values of one type can be compared, see `Terms.type`.
    if (Terms.READS) return lazily(code.not(k), () -> { int t = code.type(i); return lazily(code.and(code.op(Code.EQ, t, code.type(j)), code.not(code.op(Code.EQ, t, code.constant(0)))), () -> code.constant(0), () -> q.ask(this, "=", Questions.BOOL, EQUAL, new V.Any(i), new V.Any(j))); }, 1);
    return lazily(code.not(k), () -> q.ask(this, "=", Questions.BOOL, EQUAL, new V.Any(i), new V.Any(j)), 1);
  }
  /** Whether two values are one and the same. A constant that is opened (`V2.open`) has a new `Known` for each part, also where two parts are the same object. */
  private static boolean one(V a, V b) { return a == b || a instanceof V.Known && b instanceof V.Known && ((V.Known) a).v == ((V.Known) b).v; }
  private int equals(V a, V b) {
    if (a instanceof V.Known && b instanceof V.Known) { Value x = ((V.Known) a).v, y = ((V.Known) b).v; if (interval(a) != interval(b) && (Shape.long_(x) || Shape.long_(y))) throw ask("a long interval"); try { return code.constant(x.equals(y) ? 1 : 0); } catch (RuntimeException e) { throw ask("values that can't be compared", true); } }
    int k = kind(a), l = kind(b);
    if (k == 0 || l == 0) throw ask("values that can't be compared");
    if (k != l) { if (k == 3 || l == 3) { few(a); few(b); return code.constant(0); } throw ask("values that can't be compared", true); }
    if (k == 1) return code.op(Code.EQ, num(a), num(b));
    if (k == 2) return code.op(Code.EQ, name(a), name(b));
    if (Shape.model(k)) return code.op(Code.EQ, mod(a), mod(b));
    if (k == 4) return code.op(Code.EQ, bool(a), bool(b));
    if (k == 5 && (a instanceof V.Few || b instanceof V.Few)) return equalSlots(a, b);
    if (k == 5 && interval(a) && interval(b)) { V.Range x = range(a), y = range(b); countable(x); countable(y); int none = code.op(Code.LT, x.hi, x.lo); return code.pick(none, code.op(Code.LT, y.hi, y.lo), code.and(code.op(Code.EQ, x.lo, y.lo), code.op(Code.EQ, x.hi, y.hi))); }
    if (k == 5) { V.Set s = set(a), t = set(b); if (s == null || t == null) throw ask("sets that don't fit"); Value[] j = terms.lists.join(s.list, t.list); if (j == null) throw ask("sets that don't fit"); int[] x = move(s, j), y = move(t, j); int r = code.constant(1); for (int i = 0; i < x.length; i++) r = code.and(r, code.op(Code.EQ, x[i], y[i])); return r; }
    if (a instanceof V.Seq || b instanceof V.Seq) {
      V.Seq s = seq(a), t = seq(b); int r = code.op(Code.EQ, s.len, t.len);
      for (int i = 0; i < s.vals.length && i < t.vals.length; i++) { int j = i, q = r; r = lazily(code.and(q, code.op(Code.LT, code.constant(i), s.len)), () -> equal(s.vals[j], t.vals[j]), 1); r = code.and(q, r); }
      return r;
    }
    V.Fcn f = fcn(a), g = fcn(b);
    if (!V2.same(f.dom, g.dom)) { if (f.dom.length != g.dom.length || f.dom.length > 0 && Shape.atoms(f.dom) && Shape.atoms(g.dom) && Shape.atom(f.dom[0]) == Shape.atom(g.dom[0])) return code.constant(0); throw ask("functions that can't be compared"); }
    if (f.kind != g.kind && (f.kind == V.RECORD || g.kind == V.RECORD)) throw ask("a record and a function");
    int r = code.constant(1);
    for (int i = 0; i < f.vals.length; i++) {
      // The same two values again: they are equal wherever it goes on.
      int j = i; boolean had = false; for (int p = Math.max(0, i - 8); p < i; p++) had |= one(f.vals[p], f.vals[i]) && one(g.vals[p], g.vals[i]); if (had) continue; int q = r; r = lazily(q, () -> equal(f.vals[j], g.vals[j]), 0);
    }
    return r;
  }
  /** TLC counts the members of an interval in 32 bits, and fails if there are more. */
  void countable(V.Range r) { code.need(code.op(Code.LT, code.op(Code.SUB, r.hi, r.lo), code.constant(Integer.MAX_VALUE)), "an interval that TLC finds too long"); }
  V pack(V.Fcn f) {
    boolean good = f.kind == V.TUPLE || f.kind == V.INTERVAL; for (V v : f.vals) { if (!(v instanceof V.Known)) return f; good = good && good((V.Known) v); }
    Value w = V2.build(f, null, null); if (!good) return known(w); V.Known k = new V.Known(w); k.good = 1; return k;
  }
  /** The same for a value that the code knows. It says so for the next one who asks: tuples of tuples would be looked at again and again. */
  private static boolean good(V.Known k) { if (k.good == 0) k.good = (byte) (good(k.v) ? 1 : 2); return k.good == 1; }
  V.Fcn fcn(V v) { if (v instanceof V.Fcn) return (V.Fcn) v; V.Fcn f = v instanceof V.Known ? V2.open(((V.Known) v).v) : null; if (f == null) throw ask("not a function that is known"); return f; }

  // ---------------------------------------------------------------- sets

  private static Value[] members(Value v) { if (v instanceof IntervalValue) return ((IntervalValue) v).low > ((IntervalValue) v).high ? new Value[0] : new Value[] {IntValue.gen(((IntervalValue) v).low)}; if (v instanceof SetEnumValue) return Shape.elements((SetEnumValue) v); throw ask("no set that is listed", true); }
  static void comparable(Value[] a, Value[] b) { if ((long) a.length * b.length > 1000000) throw ask("large sets"); for (Value x : a) for (Value y : b) if (!Shape.fits(x, y)) throw ask("members that can't be compared"); }
  /** TLC lists an interval when it compares it with something else. */
  void few(V v) { if (interval(v)) { V.Range r = range(v); code.need(code.op(Code.LT, code.op(Code.SUB, r.hi, r.lo), code.constant(1 << 20)), "a long interval"); } }
  static Value listed(Value v) { return v instanceof IntervalValue && !many((IntervalValue) v, V.MOST) ? ((IntervalValue) v).toSetEnum() : v; }
  /** Whether it has more than `n` members. TLC's `size` fails if there are too many for 32 bits. */
  static boolean many(IntervalValue i, int n) { return (long) i.high - i.low >= n; }
  /** How many members an interval can have at most from its lower end on, if that is known; else -1. */
  private int span(V.Range r) { Long l = code.known(r.lo); if (l == null) return -1; Integer m = code.most.get(r.hi); long[] s = code.span(r.hi); long h = Math.min(m == null ? 1L << 40 : m, s == null ? 1L << 40 : s[1]); return h - l > 1 << 20 ? -1 : (int) Math.max(0, h - l + 1); }
  /** A set as bits for a list, if it has such a form; null if not. */
  V.Set set(V v) {
    if (v instanceof V.Set) return (V.Set) v;
    if (v instanceof V.Range) {
      V.Range r = (V.Range) v; int n = span(r); if (n < 0 || n > 60) return null; int low = (int) (long) code.known(r.lo);
      int none = code.op(Code.LT, r.hi, r.lo), all = code.constant(n == 0 ? 0 : -1L >>> 64 - n), up = code.op(Code.SUB, code.op(Code.SHL, code.constant(1), code.op(Code.ADD, code.op(Code.SUB, r.hi, code.constant(low)), code.constant(1))), code.constant(1));
      return new V.Set(V2.numbers(low, n), code.pick(none, code.constant(0), code.op(Code.AND, up, all)));
    }
    if (!(v instanceof V.Known)) return null; V.Known known = (V.Known) v; if (known.in == code.number) return known.set; known.set = null; known.in = code.number;
    Value x = listed(known.v);
    if (!(x instanceof SetEnumValue)) return null;
    Value[] l = Shape.elements((SetEnumValue) x); if (l.length > V.MOST) return null; l = terms.lists.good(l); if (l == null) return null; int[] w = new int[V.words(l.length)]; for (int i = 0; i < w.length; i++) w[i] = code.constant(l.length == 0 ? 0 : -1L >>> 64 - V.bits(l.length, i)); return known.set = new V.Set(l, w);
  }
  /** The words of an empty set. */
  private int[] none(int n) { int[] w = new int[V.words(n)]; Arrays.fill(w, code.constant(0)); return w; }
  private int bit(int bits, int i) {
    // Where all bits that `i` can stand for are the same, there is nothing to look at: x \in 0..3 for a number from 0 to 3.
    Long b = code.known(bits); long[] s = code.span(i); if (b != null && code.known(i) == null && s != null && s[0] >= 0 && s[1] <= 63) { long m = (s[1] - s[0] == 63 ? -1L : (1L << s[1] - s[0] + 1) - 1) << s[0]; if ((b & m) == m) return code.constant(1); if ((b & m) == 0) return code.constant(0); }
    return code.op(Code.AND, code.op(Code.SHR, bits, i), code.constant(1));
  }
  /** Whether member number i of the list is there. */
  private int bit(V.Set s, int i) { return can(s, i) ? bit(s.w[i / V.EACH], code.constant(i % V.EACH)) : code.constant(0); }
  /** Whether it can be there at all. */
  private boolean can(V.Set s, int i) { return can(s.w, i); } private boolean can(int[] w, int i) { return (code.may(w[i / V.EACH]) >>> i % V.EACH & 1) != 0; }
  private void put(int[] w, int i, int k) { w[i / V.EACH] = code.op(Code.OR, w[i / V.EACH], code.op(Code.SHL, k, code.constant(i % V.EACH))); }
  /** The same for a place that is only known later, see `V.place`. */
  private int at(V.Set s, int p) { if (s.w.length == 1) return bit(s.r, p); int q = code.op(Code.SHR, p, code.constant(6)), r = s.w[s.w.length - 1]; for (int j = s.w.length - 2; j >= 0; j--) r = code.pick(code.op(Code.EQ, q, code.constant(j)), s.w[j], r); return bit(r, code.op(Code.AND, p, code.constant(63))); }
  /** The set with this member or without it. */
  private V.Set with(V.Set s, int p, boolean yes) {
    int[] w = s.w.clone(); int one = code.op(Code.SHL, code.constant(1), w.length == 1 ? p : code.op(Code.AND, p, code.constant(63))), q = w.length == 1 ? 0 : code.op(Code.SHR, p, code.constant(6));
    for (int j = 0; j < w.length; j++) { int m = w.length == 1 ? one : code.pick(code.op(Code.EQ, q, code.constant(j)), one, code.constant(0)); w[j] = yes ? code.op(Code.OR, w[j], m) : code.op(Code.AND, w[j], code.op(Code.XOR, m, code.constant(-1))); } return new V.Set(s.list, w);
  }
  /** The bits of a set for a longer list. */
  int[] move(V.Set s, Value[] l) {
    if (terms.lists.same(s.list, l)) return s.w;
    int[] r = none(l.length), at = terms.lists.places(s.list, l);
    for (int i = 0; i < at.length; ) {
      int j = at[i], n = 1, x = i % V.EACH, y = j % V.EACH; while (x + n < V.EACH && y + n < V.EACH && i + n < at.length && at[i + n] == j + n) n++;
      int part = code.op(Code.AND, s.w[i / V.EACH], code.constant((-1L >>> 64 - n) << x)), k = j / V.EACH;
      r[k] = code.op(Code.OR, r[k], y > x ? code.op(Code.SHL, part, code.constant(y - x)) : y < x ? code.op(Code.SHR, part, code.constant(x - y)) : part);
      i += n;
    }
    return r;
  }
  private int place(Value[] l, Value v) { return terms.lists.place(l, v); }
  /** For each value of a list a register that says whether it is this one. TLC can compare all of them with it, or the code asks. */
  private int[] which(V a, Value[] l) {
    if (a instanceof V.Place) { long[] t = equals(((V.Place) a).list, l); if (t == null) return which(opened(a), l); int k = code.table(t, ((V.Place) a).r); int[] r = new int[l.length]; for (int i = 0; i < r.length; i++) r[i] = code.op(Code.EQ, k, code.constant(i)); return r; }
    int[] r = new int[l.length]; if (a instanceof V.Known) { int p = place(l, ((V.Known) a).v); for (int i = 0; i < r.length; i++) r[i] = code.constant(i == p ? 1 : 0); return r; }
    if (a instanceof V.Any) { int p = q.index(code, l, ((V.Any) a).r); for (int i = 0; i < r.length; i++) r[i] = code.op(Code.EQ, p, code.constant(V.place(i))); return r; }
    for (int i = 0; i < r.length; i++) r[i] = equal(a, known(l[i])); return r;
  }

  int member(V a, V s) {
    if (a instanceof V.Place || s instanceof V.Place) { int k = a instanceof V.Place ? within((V.Place) a, opened(s)) : -1; return k >= 0 ? k : member(opened(a), opened(s)); }
    V x = listed(a); int[] r = {0};
    if ((!(x instanceof V.Any) || s instanceof V.Few) && !(s instanceof V.Any) && code.attempt(() -> r[0] = contains(x, s))) return r[0];
    if (x instanceof V.Any && s instanceof V.Filter) return within(x, (V.Filter) s);
    if (s instanceof V.Other && ((V.Other) s).v instanceof SetPredValue && !(x instanceof V.Known) && filter((SetPredValue) ((V.Other) s).v) && code.attempt(() -> r[0] = within(x, (SetPredValue) ((V.Other) s).v))) return r[0];
    if (x instanceof V.Any && !open(s) && !(s instanceof V.Any) && !interval(s)) { V.Set t = set(s); if (t != null) { int p = q.index(code, t.list, ((V.Any) x).r); return lazily(code.not(code.op(Code.LT, p, code.constant(0))), () -> at(t, p), 0); } }
    return q.ask(this, "in", Questions.BOOL, MEMBER, x, s);
  }
  /** A filter of a set that is not listed: first the set, then the condition. */
  private int within(V x, V.Filter f) { meets(x, f.set); return lazily(member(x, f.set), () -> truth(f.expr.getArgs()[0], bind(f.expr, 0, f.scope, x), f.s0, f.s1), 0); }
  /**
   * The same for a filter that TLC has made already, for a constant definition: whether it holds for one value takes much less than an answer for each value.
   *
   * Ported from blood-tla (https://github.com/BeLazy167/blood-tla), Copyright (c) 2026 BeLazy167, MIT license, see spec/LICENSE-blood-tla: `go_in_filter`, from src/code.blood.
   */
  private int within(V x, SetPredValue f) { V in = known(f.inVal); meets(x, in); return lazily(member(x, in), () -> truth(f.pred, scope(f.con).cons((FormalParamNode) f.vars, x), new V[old.length], null), 0); }
  /** Asks where TLC could not compare a value with each member of a filter of this set: once it has a list of them, it does that, see `QuietTool.meets`. */
  private void meets(V x, V s) {
    if (s instanceof V.Lots && ((V.Lots) s).kind == V.Lots.SEQUENCES) return;
    if (s instanceof V.Known || s instanceof V.Other) { Value v = value(s), a = like(x); boolean all = a != null || x instanceof V.Place; for (Value y : a != null ? new Value[] {a} : x instanceof V.Place ? ((V.Place) x).list : new Value[0]) all &= Engine.meets(v, y); if (all) return; }
    code.need(q.ask(this, "meets", Questions.BOOL, MEETS, x, s), "a value that TLC may have to compare with the members of a filter");
  }
  /** A set as `V.Loose`: worked out here, whether TLC does that or not. Asks if there is no such way, or if nobody knows what it is made of. */
  V.Loose loose(V v) { V s = opened(v); if (s instanceof V.Loose) return (V.Loose) s; V.Set b = parts(s, true); return new V.Loose(b, from(s)); }
  /** Values for all that TLC may compare something with when it looks for that in a set, so that what can be compared with each of them never makes TLC fail there. */
  private Value[] from(V s) {
    if (s instanceof V.Loose) return ((V.Loose) s).from; if (s instanceof V.Filter) return from(((V.Filter) s).set); if (!open(s)) { V.Set t = kind(s) == 5 ? set(s) : null; if (t == null) throw ask("a set that TLC does not list"); return t.list; }
    V[] p; int k; UniqueString[] names = null; if (s instanceof V.Lots) { p = ((V.Lots) s).parts; k = ((V.Lots) s).kind; names = ((V.Lots) s).names; } else {
      Value v = s instanceof V.Other ? value(s) : null; if (v instanceof SetOfTuplesValue) { p = others(((SetOfTuplesValue) v).sets); k = V.Lots.PRODUCT; } else if (v instanceof SetOfRcdsValue) { p = others(((SetOfRcdsValue) v).values); names = ((SetOfRcdsValue) v).names; k = V.Lots.RECORDS; }
      else if (v instanceof SubsetValue && !(v instanceof KSubsetValue)) { p = others(new Value[] {((SubsetValue) v).set}); k = V.Lots.SUBSETS; } else throw ask("a set that TLC does not list");
    }
    Value[][] f = new Value[p.length][]; for (int i = 0; i < f.length; i++) f[i] = from(p[i]); if ((k == V.Lots.CAP || k == V.Lots.DIFF) && !sought(f[0], f[1]) || k == V.Lots.CAP && !sought(f[1], f[0])) throw ask("members that TLC may not be able to look for in a set"); if (k == V.Lots.CUP || k == V.Lots.CAP || k == V.Lots.DIFF) return beside(f[0], f[1]);
    // Whoever looks for a tuple looks at its parts, one after the other; so each value for one part stands in one tuple. If a part has none, nobody knows what TLC meets there.
    List<Value> l = new ArrayList<>(); if (k == V.Lots.SUBSETS) { l.add(new SetEnumValue(new Value[0], true)); for (Value y : f[0]) l.add(new SetEnumValue(new Value[] {y}, true)); if (f[0].length == 0) throw ask("a set of nobody knows what"); return l.toArray(new Value[0]); }
    if (k != V.Lots.PRODUCT && k != V.Lots.RECORDS) throw ask("a set that TLC does not list"); for (Value[] g : f) if (g.length == 0) throw ask("a set of nobody knows what");
    for (int i = 0; i < f.length; i++) for (int j = i == 0 ? 0 : 1; j < f[i].length; j++) { Value[] y = new Value[f.length]; for (int n = 0; n < y.length; n++) y[n] = f[n][n == i ? j : 0]; l.add(k == V.Lots.PRODUCT ? new TupleValue(y) : new RecordValue(names.clone(), y, true)); } return l.toArray(new Value[0]);
  }
  /** Parts of a value of TLC, with a list or without one. */ private static V[] others(Value[] l) { V[] r = new V[l.length]; for (int i = 0; i < r.length; i++) r[i] = plain(l[i]) ? known(l[i]) : new V.Other(l[i], null); return r; }
  /** The values of both, if TLC can compare each of them with each other one. */
  Value[] beside(Value[] a, Value[] b) {
    if (a.length > 0 && b.length > 0 && !terms.lists.near(a, b)) throw ask("sets with members that TLC can't compare"); Map<Long, Value> m = new LinkedHashMap<>(); for (Value y : a) m.putIfAbsent(terms.of(y), y); for (Value y : b) m.putIfAbsent(terms.of(y), y);
    if (m.size() > V.MOST) throw ask("a set of many kinds of values"); return m.size() == a.length ? a : m.values().toArray(new Value[0]);
  }
  /** Whether TLC can compare whatever stands here with each of these values. */
  private boolean near(V x, Value[] from) { if (from.length == 0) return false; Value[] l = x instanceof V.Place ? ((V.Place) x).list : new Value[] {like(x)}; return l[0] != null && terms.lists.near(l, from) && sought(l, from); }
  /**
   * Whether TLC can also look for these values in a set without a list that is made of `from`. To compare them is not enough: m1 = {1} is FALSE for a model value m1, but m1 \in SUBSET S fails, because TLC wants to go through the members of m1. And whatever is looked for in [a : S] has to be
   * a record, also where a function with other arguments could be compared with one. In S \\X T it has to be a tuple, or a function on numbers.
   */
  private static boolean sought(Value[] l, Value[] from) { for (Value x : l) for (Value y : from) if (!sought(x, y)) return false; return true; }
  private static boolean sought(Value x, Value y) {
    if (x instanceof ModelValue) return !(y instanceof SetEnumValue || y instanceof IntervalValue);
    if (y instanceof SetEnumValue) return x instanceof IntervalValue || x instanceof SetEnumValue && sought(((SetEnumValue) x).elems.toArray(), ((SetEnumValue) y).elems.toArray());
    if (y instanceof TupleValue) { Value t = x.toTuple(); if (!(t instanceof TupleValue)) return x instanceof FcnRcdValue && (((FcnRcdValue) x).domain == null || Questions.numbers(((FcnRcdValue) x).domain)); Value[] a = ((TupleValue) t).elems, b = ((TupleValue) y).elems; for (int i = 0; i < a.length && i < b.length; i++) if (!sought(a[i], b[i])) return false; return true; }
    if (y instanceof RecordValue) { Value t = x.toRcd(); if (!(t instanceof RecordValue)) return false; RecordValue a = (RecordValue) t, b = (RecordValue) y; for (int i = 0; i < a.names.length; i++) for (int j = 0; j < b.names.length; j++) if (a.names[i].equals(b.names[j]) && !sought(a.values[i], b.values[j])) return false; }
    return true;
  }
  /**
   * Whether TLC can compare each of these values with everything that a set is made of, also with what does not get into it. For `S \subseteq T`, TLC asks T for each member of S, and a filter looks into its own set before it knows whether the condition holds. So
   * bits for the members that T has in the end say enough only then.
   */
  private boolean meets(Value[] l, V s) {
    if (s instanceof V.Loose) return l.length == 0 || ((V.Loose) s).from.length > 0 && terms.lists.near(l, ((V.Loose) s).from) && sought(l, ((V.Loose) s).from);
    if (s instanceof V.Filter) return meets(l, ((V.Filter) s).set); if (s instanceof V.Lots) { V.Lots w = (V.Lots) s; return (w.kind == V.Lots.CUP || w.kind == V.Lots.CAP || w.kind == V.Lots.DIFF) && meets(l, w.parts[0]) && meets(l, w.parts[1]); }
    if (!(s instanceof V.Set || s instanceof V.Range || s instanceof V.Known || s instanceof V.Other)) return false; Value v = s instanceof V.Set ? new SetEnumValue(((V.Set) s).list, true) : s instanceof V.Range ? new IntervalValue(0, 1) : value(s); for (Value x : l) if (!Engine.meets(v, x)) return false; return true;
  }
  private static final Questions.Does MEETS = v -> Engine.meets(v[1], v[0]) ? BoolValue.ValTrue : BoolValue.ValFalse;
  /** A value with all the parts that a description may have, so that TLC can compare it with exactly the same things; null if there is none. */
  private static Value like(V v) {
    if (v instanceof V.Known) return ((V.Known) v).v; if (v instanceof V.Int) return IntValue.gen(0); if (v instanceof V.Bool) return BoolValue.ValFalse; if (v instanceof V.Str) return new StringValue(TLCState.Empty.getVars()[0].getName());
    if (v instanceof V.Mod) { int y = ((V.Mod) v).type; for (ModelValue m : ModelValue.mvs) if (m != null && Shape.atom(m) == y) return m; return null; } if (v instanceof V.Set) return new SetEnumValue(((V.Set) v).list, true);
    if (v instanceof V.One) { Value x = like(((V.One) v).of); return x == null ? null : new SetEnumValue(new Value[] {x}, true); } if (!(v instanceof V.Seq || v instanceof V.Fcn)) return null;
    V[] l = v instanceof V.Seq ? ((V.Seq) v).vals : ((V.Fcn) v).vals; Value[] w = new Value[l.length]; for (int i = 0; i < w.length; i++) if ((w[i] = like(l[i])) == null) return null;
    return v instanceof V.Seq ? new TupleValue(w) : V2.build(new V.Fcn(((V.Fcn) v).kind, ((V.Fcn) v).dom, V2.known(w)), null, null);
  }
  /** Whether all elements of a sequence are in a set, one after the other as in TLC: `x \in Seq(S)`. */
  private int sequence(V x, V s) {
    if (kind(x) != 6) throw ask("a member of a set of sequences"); V.Seq q = seq(x); int r = code.constant(1);
    for (int i = 0; i < q.vals.length; i++) { int j = i, k = r; r = code.and(k, lazily(code.and(k, code.op(Code.LT, code.constant(i), q.len)), () -> member(q.vals[j], s), 1)); }
    return r;
  }
  private int contains(V x, V s) {
    if (s instanceof V.Filter) return within(x, (V.Filter) s);
    if (s instanceof V.Loose) { V.Loose w = (V.Loose) s; if (!near(x, w.from)) throw ask("a value that TLC may not be able to look for in a set"); return member(x, w.set); }
    if (s instanceof V.One) return equal(x, ((V.One) s).of);
    if (s instanceof V.Few) return in(x, (V.Few) s);
    if (s instanceof V.Lots) {
      V.Lots w = (V.Lots) s; V[] p = w.parts;
      switch (w.kind) {
        case V.Lots.SEQUENCES: return sequence(x, p[0]);
        case V.Lots.CUP: return lazily(code.not(member(x, p[0])), () -> member(x, p[1]), 1);
        case V.Lots.CAP: return lazily(member(x, p[0]), () -> member(x, p[1]), 0);
        case V.Lots.DIFF: return lazily(member(x, p[0]), () -> code.not(member(x, p[1])), 0);
        case V.Lots.UNION: case V.Lots.SET: throw ask("a member of a set of sets that TLC does not list");
        case V.Lots.SUBSETS: if (kind(x) != 5) throw ask("a member of a set of sets"); return subset(x, p[0]);
      }
      if (kind(x) != 6 || x instanceof V.Seq || w.kind > V.Lots.RECORDS) throw ask("a member of a set that is not listed");
      V.Fcn f = fcn(x);
      if (w.kind == V.Lots.PRODUCT) { if (f.kind != V.TUPLE) throw ask("a member of a set of tuples"); return f.vals.length != p.length ? code.constant(0) : each(f.vals, i -> p[i], 0); }
      if (w.kind == V.Lots.RECORDS) {
        if (f.kind != V.RECORD) throw ask("a member of a set of records");
        if (f.dom.length != w.names.length) return code.constant(0);
        return field(f, w, 0);
      }
      Value d = null; try { d = ((FunctionValue) sample(f)).getDomain(); } catch (RuntimeException e) { throw ask("a domain"); }
      if (f.dom.length > 0 && !Shape.domain(f.dom)) throw ask("a domain");
      return lazily(equal(known(d), p[0]), () -> each(f.vals, i -> p[1], 0), 0);
    }
    if (s instanceof V.Range && kind(x) == 1) { V.Range r = (V.Range) s; int n = num(x); return code.and(code.not(code.op(Code.LT, n, r.lo)), code.not(code.op(Code.LT, r.hi, n))); }
    if (s instanceof V.Range) throw ask("a member of an interval");
    if (s instanceof V.Known || s instanceof V.Other) {
      Value v = value(s);
      if (s instanceof V.Known && x instanceof V.Known) { if (v instanceof SetEnumValue) comparable(new Value[] {((V.Known) x).v}, members(v)); try { return code.constant(tlc2.value.impl.Filled.member(v, ((V.Known) x).v) ? 1 : 0); } catch (RuntimeException e) { throw ask("a member that can't be decided", true); } }
      int k = kind(x);
      if (v instanceof IntervalValue) { IntervalValue i = (IntervalValue) v; if (k == 3) return code.constant(0); if (k != 1) { if (i.low > i.high) return code.constant(0); throw ask("not a number in an interval", true); } int n = num(x); return code.and(code.not(code.op(Code.LT, n, code.constant(i.low))), code.not(code.op(Code.LT, code.constant(i.high), n))); }
      if (v instanceof UserValue) {
        Value of = Filled.range(v); if (of != null) {
          // Only if that needs no question and never leaves the state to TLC. Else one answer for the whole sequence is better: TLC can look into an S that nobody has sorted, and the code can't.
          Code.Ins had = code.cur.last; int r = sequence(x, known(of)); if (Code.asks(had == null ? code.cur.first : had.next)) throw ask("a member of a set of sequences"); return r;
        }
        String n = v.toString();
        if (k == 1 && n.equals("Nat")) return code.not(code.op(Code.LT, num(x), code.constant(0)));
        if (k == 1 && n.equals("Int") || k == 2 && n.equals("STRING")) return code.constant(1);
        throw ask("a member of " + n);
      }
      if (v instanceof SubsetValue && !(v instanceof KSubsetValue)) return subset(x, known(((SubsetValue) v).set));
      if (v instanceof SetOfFcnsValue && k == 6) {
        V.Fcn f = fcn(x); Value d = ((SetOfFcnsValue) v).domain; int r;
        // TLC compares the domain of the function with this one, and makes a list of S \X T for that. It keeps the list, but nobody can notice it.
        if (!plain(d)) { if (f.kind != V.FUNCTION || !(d instanceof Enumerable) || most(d) > V.MOST || !tlc2.value.impl.Filled.still(d)) throw ask("a domain"); d = new SetEnumValue(list(d, true).toArray(new Value[0]), true); }
        if (f.dom.length > 0 && !Shape.domain(f.dom)) throw ask("a domain");
        try { r = d.equals(((FunctionValue) sample(f)).getDomain()) ? 1 : 0; } catch (RuntimeException e) { throw ask("a domain"); }
        return r == 0 ? code.constant(0) : all(f.vals, i -> ((SetOfFcnsValue) v).range, 0);
      }
      if (v instanceof SetOfRcdsValue && k == 6) {
        SetOfRcdsValue w = (SetOfRcdsValue) v; V.Fcn f = fcn(x);
        if (f.kind != V.RECORD) throw ask("a member of a set of records");
        if (f.dom.length != w.names.length) return code.constant(0);
        return names(f, w, 0);
      }
      // Sets that TLC keeps as they were written: it asks the first part, and the second one only if that leaves it open.
      if (v instanceof SetDiffValue) { SetDiffValue w = (SetDiffValue) v; int m = member(x, known(w.set1)); return lazily(m, () -> code.not(member(x, known(w.set2))), 0); }
      if (v instanceof SetCapValue) { SetCapValue w = (SetCapValue) v; int m = member(x, known(w.set1)); return lazily(m, () -> member(x, known(w.set2)), 0); }
      if (v instanceof SetCupValue) { SetCupValue w = (SetCupValue) v; int m = member(x, known(w.set1)); return lazily(code.not(m), () -> member(x, known(w.set2)), 1); }
      if (v instanceof SetOfTuplesValue && k == 6) { V.Fcn f = fcn(x); if (f.kind != V.TUPLE) throw ask("a member of a set of tuples"); Value[] w = ((SetOfTuplesValue) v).sets; return f.vals.length != w.length ? code.constant(0) : all(f.vals, i -> w[i], 0); }
    }
    V.Set t = set(s);
    if (t == null) throw ask("a member of a set that is not known");
    if (t.list.length == 0) { return code.constant(0); }
    int k = kind(x);
    if (k == 6 && x instanceof V.Known || k == 5 && x instanceof V.Known) { int i = place(t.list, ((V.Known) x).v); return i < 0 ? code.constant(0) : bit(t, i); }
    if (!(x instanceof V.Known) && k != 4 && t.list.length > (k > 4 ? 8 : 24) && !(k == 1 && numbers(t.list))) { int p = q.index(code, t.list, box(x)); return lazily(code.not(code.op(Code.LT, p, code.constant(0))), () -> at(t, p), 0); }
    if (k == 6 && Shape.atom(t.list[0]) == 0) {
      int r = code.constant(0);
      for (int i = 0; i < t.list.length; i++) { int e = equal(x, known(t.list[i])); r = code.or(r, code.and(e, bit(t, i))); }
      return r;
    }
    if (k == 4 && t.list[0] instanceof BoolValue) {
      int b = bool(x), r = code.constant(0);
      for (int i = 0; i < t.list.length; i++) r = code.or(r, code.and(((BoolValue) t.list[i]).val ? b : code.not(b), bit(t, i)));
      return r;
    }
    if (k == 5 && t.list[0] instanceof SetEnumValue && set(x) != null) {
      for (Value y : t.list) if (!(y instanceof SetEnumValue)) throw ask("a member that can't be compared");
      int r = code.constant(0);
      for (int i = 0; i < t.list.length; i++) { int e = equal(x, known(t.list[i])); r = code.or(r, code.and(e, bit(t, i))); }
      return r;
    }
    if (k == 0 || k > 3 || k != Shape.atom(t.list[0])) { if (k == 3 || k != 0 && Shape.atom(t.list[0]) == 3) { few(x); return code.constant(0); } throw ask("a member that can't be compared"); }
    if (x instanceof V.Known) { int i = place(t.list, ((V.Known) x).v); return i < 0 ? code.constant(0) : bit(t, i); }
    if (k == 1 && numbers(t.list) && t.w.length == 1) { int low = ((IntValue) t.list[0]).val, n = code.op(Code.SUB, num(x), code.constant(low)), in = code.and(code.not(code.op(Code.LT, n, code.constant(0))), code.op(Code.LT, n, code.constant(t.list.length))); return code.pick(in, bit(t.r, code.op(Code.AND, n, code.constant(63))), code.constant(0)); }
    int r = code.constant(0);
    for (int i = 0; i < t.list.length; i++) r = code.or(r, code.and(equal(x, known(t.list[i])), bit(t, i)));
    return r;
  }
  /** Whether a list has all numbers from its first one to its last one. */
  private static boolean numbers(Value[] l) { for (int i = 0; i < l.length; i++) if (!(l[i] instanceof IntValue) || ((IntValue) l[i]).val != ((IntValue) l[0]).val + i) return false; return l.length > 0; }
  interface Of { V get(int i); }
  int each(V[] l, Of s, int i) { if (i == l.length) return code.constant(1); int k = member(l[i], s.get(i)); return i == l.length - 1 ? k : lazily(k, () -> each(l, s, i + 1), 0); }
  int field(V.Fcn f, V.Lots w, int i) { if (i == f.vals.length) return code.constant(1); if (!((StringValue) f.dom[i]).val.equals(w.names[i])) return code.constant(0); int k = member(f.vals[i], w.parts[i]); return i == f.vals.length - 1 ? k : lazily(k, () -> field(f, w, i + 1), 0); }
  interface At { Value get(int i); }
  int all(V[] l, At s, int i) { if (i == l.length) return code.constant(1); int k = member(l[i], known(s.get(i))); return i == l.length - 1 ? k : lazily(k, () -> all(l, s, i + 1), 0); }
  int names(V.Fcn f, SetOfRcdsValue w, int i) { if (i == f.vals.length) return code.constant(1); if (!((StringValue) f.dom[i]).val.equals(w.names[i])) return code.constant(0); int k = member(f.vals[i], known(w.values[i])); return i == f.vals.length - 1 ? k : lazily(k, () -> names(f, w, i + 1), 0); }

  int subset(V a0, V b0) { return subset(a0, b0, false); }
  /**
   * `every`: TLC goes through the first set in an order that is not known here, and ends at the first member that is not in the second one. So the answer only counts if TLC can look for each of them, whichever comes first, as in `Filled.subset`.
   */
  private int subset(V a0, V b0, boolean every) {
    V a = opened(a0), b = opened(b0);
    int[] r = {0}; if (a instanceof V.One) return member(((V.One) a).of, b); if (a instanceof V.Few && !(b instanceof V.Any) && code.attempt(() -> r[0] = allIn((V.Few) a, b))) return r[0];
    if (!(a instanceof V.Any || b instanceof V.Any || open(a)) && code.attempt(() -> r[0] = inside(a, b, every))) return r[0];
    if (a instanceof V.Set && b instanceof V.Any) return empty(less((V.Set) a, over((V.Any) b, ((V.Set) a).list, false)));
    if (a instanceof V.Any && b instanceof V.Set) { V.Set y = (V.Set) b; return lazily(q.inside(code, y.list, ((V.Any) a).r, 0), () -> empty(less(over((V.Any) a, y.list, false), y)), 0); }
    if (open(a) && code.attempt(() -> { V.Set s = bits(a); r[0] = subset(s, open(b) && meets(s.list, b) ? bits(b) : b, true); })) return r[0];
    if (every) throw ask("a set in an order that is not known");
    return q.ask(this, "sub", Questions.BOOL, SUBSET, a, b);
  }
  private int empty(V.Set s) { int r = code.constant(1); for (int w : s.w) r = code.and(r, code.op(Code.EQ, w, code.constant(0))); return r; }
  private int inside(V a, V b, boolean every) {
    if (a instanceof V.Known && b instanceof V.Known) { comparable(members(((V.Known) a).v), members(((V.Known) b).v)); try { return code.constant(((BoolValue) ((Enumerable) ((V.Known) a).v).isSubsetEq(((V.Known) b).v)).val ? 1 : 0); } catch (RuntimeException e) { throw ask("sets that can't be compared"); } }
    V.Set s = set(a);
    if (s == null) throw ask("a subset of a set that is not known");
    if (b instanceof V.Set) { V.Set t = (V.Set) b; Value[] j = terms.lists.join(s.list, t.list); if (j != null) { int[] x = move(s, j), y = move(t, j); int r = code.constant(1); for (int i = 0; i < x.length; i++) r = code.and(r, code.op(Code.EQ, code.op(Code.AND, x[i], code.op(Code.XOR, y[i], code.constant(-1))), code.constant(0))); return r; } }
    int r = code.constant(1);
    for (int i = 0; i < s.list.length; i++) { int j = i, q = r; Reg one = () -> lazily(bit(s, j), () -> member(known(s.list[j]), b), 1); r = every ? code.and(q, one.get()) : lazily(q, one, 0); }
    return r;
  }
  /**
   * For A \cup B, TLC puts all members of A into a new list as they were written, and then those of B that are not in A. If A is {e : x \in S} and nobody has sorted it yet, equal ones count each time, against the limit of `Questions.many`, and they still do in the next union with the result. Here they are gone, and nobody knows how many there were:
   * only that it were at most half of what the limit allows, because a set that has lost some and had more is left to TLC (`Questions.hides`). So the result fits for certain if it has no more than that half itself.
   *
   * A set with more members than that half has never lost any: such a list is left to TLC, and so is a union that gets that large if its first set could have lost some. So where A is that large, or an interval, the result has as many members in TLC as here, and TLC's own list has counted them.
   */
  static Value reduce(int op, Value a, Value b) {
    if (op == OPCODE_setdiff) return a instanceof Reducible ? ((Reducible) a).diff(b) : new SetDiffValue(a, b);
    if (op == OPCODE_cap) return a instanceof Reducible ? ((Reducible) a).cap(b) : b instanceof Reducible ? ((Reducible) b).cap(a) : new SetCapValue(a, b);
    Value first = a instanceof Reducible ? a : b, r = a instanceof Reducible ? ((Reducible) a).cup(b) : b instanceof Reducible ? ((Reducible) b).cup(a) : new SetCupValue(a, b);
    if (r instanceof SetEnumValue) { int n = ((SetEnumValue) r).elems.size(); if (Questions.many(2L * n) && !(first instanceof IntervalValue || first instanceof SetEnumValue && Questions.many(2L * ((SetEnumValue) first).elems.size()))) throw ask("a union close to TLC's limit"); } return r;
  }
  private static final String SIDE = "a union, and nobody knows into which side TLC looks first";
  V sets(int op, V a0, V b0) { return sets(op, a0, b0, false); }
  /** `known`: the result is for a variable whose sets have bits for the members of a list. */
  private V sets(int op, V a0, V b0, boolean known) {
    V a = opened(a0), b = opened(b0);
    if (kind(a) != 5 && !(a instanceof V.Any) && !open(a) || a instanceof V.Lam) throw ask("no set", true);
    // TLC may keep what comes out as it was written, or list it. All members of both can be compared, so it comes to the same.
    if (a instanceof V.Loose || b instanceof V.Loose) { V.Loose p = loose(a), q = loose(b); if (op != OPCODE_cup && !sought(p.from, q.from) || op == OPCODE_cap && !sought(q.from, p.from)) throw ask("members that TLC may not be able to look for in a set"); Value[] f = beside(p.from, q.from); V.Set r = set(joined(op, p.set, q.set)); if (r == null || f.length == 0) throw ask("a set that TLC does not list"); return new V.Loose(r, f); }
    // TLC keeps it as it was written if one of them is not listed, but takes the members out of a list one by one: for \cap out of the second one if only that is a list.
    // For \cup it looks into a list first, on whichever side that is: `Nat \cup {"none"}` is {"none"} \cup Nat, and to look for a number in it fails.
    if (op == OPCODE_cup && open(a) && reduced(a) < 1 && reduced(b) != 0) { if (reduced(a) != 0 || reduced(b) < 0) throw ask(SIDE);
      // A number can also stand for a set of a state that TLC keeps as it was written, see `Terms.kept`. Then it leaves both where they are.
      if (b instanceof V.Any && Terms.READS) { if (q.expects && !(a instanceof V.Other)) return made("s" + op, Questions.ANY, v -> reduce(op, v[0], v[1]), a, b); code.need(code.not(code.op(Code.EQ, code.kind(((V.Any) b).r), code.constant(Terms.WRITTEN))), SIDE); }
      return sets(op, b, a, known);
    }
    if (open(a) ? op != OPCODE_cap || open(b) || reduced(a) != 0 : open(b) && op == OPCODE_cup) return soon(new V.Lots(op == OPCODE_cup ? V.Lots.CUP : op == OPCODE_cap ? V.Lots.CAP : V.Lots.DIFF, new V[] {a, b}, null));
    if (a instanceof V.Few || b instanceof V.Few) { V[] z = {null}; if (!(a instanceof V.Any || op == OPCODE_cup && b instanceof V.Any) && code.attempt(() -> z[0] = slots(op, a, b))) return z[0]; }
    // {} \cup S is S itself. S \cup {} is a list of the members of S: a number can stand for an interval, or for no set at all.
    if (op == OPCODE_cup && nothing(a)) return b; if (op == OPCODE_cup && nothing(b) && !interval(a) && !(a instanceof V.Any)) return a;
    if (op == OPCODE_cup && !known && (b instanceof V.One && lacks(a, ((V.One) b).of) || a instanceof V.One && lacks(b, ((V.One) a).of))) { V[] z = {null}; if (code.attempt(() -> z[0] = slots(op, a, b))) return z[0]; }
    // One member that can have too many values for a list: less, or only this one. With one more, the set is the number of a value.
    if (b instanceof V.One && a instanceof V.Set && op != OPCODE_cup) { int p = q.index(code, ((V.Set) a).list, box(((V.One) b).of)), in = code.not(code.op(Code.LT, p, code.constant(0))); return choose(in, () -> op == OPCODE_setdiff ? with((V.Set) a, p, false) : and((V.Set) a, with(new V.Set(((V.Set) a).list, none(((V.Set) a).list.length)), p, true)), () -> op == OPCODE_setdiff ? a : new V.Set(((V.Set) a).list, none(((V.Set) a).list.length))); }
    V[] r = {null}; if (!(a instanceof V.Any || b instanceof V.Any) && code.attempt(() -> r[0] = joined(op, a, b))) return r[0];
    // The members of the result are those of the first set, or equal and written in the same way.
    if (op != OPCODE_cup && a instanceof V.Set && b instanceof V.Any) { V.Set x = (V.Set) a, y = over((V.Any) b, x.list, false); return op == OPCODE_cap ? and(x, y) : less(x, y); }
    if (op == OPCODE_cap && a instanceof V.Any && b instanceof V.Set) return and((V.Set) b, over((V.Any) a, ((V.Set) b).list, false));
    if (op == OPCODE_cup && (a instanceof V.One && deep(((V.One) a).of) || b instanceof V.One && deep(((V.One) b).of)) && code.attempt(() -> r[0] = slots(op, a, b))) return r[0];
    return made("s" + op, Questions.ANY, v -> reduce(op, v[0], v[1]), a, b);
  }
  /** Whether a set never has a member. */
  private boolean nothing(V v) { if (v instanceof V.Known) return ((V.Known) v).v instanceof SetEnumValue && ((SetEnumValue) ((V.Known) v).v).elems.size() == 0; if (v instanceof V.Set) { for (int w : ((V.Set) v).w) if (code.may(w) != 0) return false; return true; } return v instanceof V.Few && ((V.Few) v).vals.length == 0; }
  /** Whether a set can get this member, a set that is only known later, though there is no bit for each value that it can have: the list has fewer. */
  private boolean lacks(V s, V m) { if (!(s instanceof V.Set) || !(m instanceof V.Set) || ((V.Set) s).list.length >= V.Few.SLOTS) return false; int n = 0; for (int w : ((V.Set) m).w) n += Long.bitCount(code.may(w)); return n > 5 || ((V.Set) s).list.length < 1 << n; }
  private V.Set less(V.Set a, V.Set b) { int[] w = new int[a.w.length]; for (int i = 0; i < w.length; i++) w[i] = code.op(Code.AND, a.w[i], code.op(Code.XOR, b.w[i], code.constant(-1))); return new V.Set(a.list, w); }
  /** The bits of a set of which only the number is known. `all`: all of its members must have a place, and it must be no interval, because it goes on as this list. */
  private V.Set over(V.Any b, Value[] l, boolean all) { if (all) code.need(q.inside(code, l, b.r, 2), NEW); int[] w = new int[V.words(l.length)]; for (int j = 0; j < w.length; j++) w[j] = q.bits(code, l, b.r, j); return new V.Set(l, w); }
  /** The union of two sets, for a variable whose sets have this list. Null if there is no such way. */
  private V.Set both(V a0, V b0, Value[] l) {
    V a = opened(a0), b = opened(b0);
    if (!(a instanceof V.Any || b instanceof V.Any || a instanceof V.One || b instanceof V.One)) return null; V.Set[] r = {null}; if (code.attempt(() -> { V.Set x = on(a, l), y = on(b, l); int[] w = new int[x.w.length]; for (int i = 0; i < w.length; i++) w[i] = code.op(Code.OR, x.w[i], y.w[i]); r[0] = new V.Set(l, w); })) return r[0]; return null;
  }
  private V.Set on(V v, Value[] l) { if (v instanceof V.Any) return over((V.Any) v, l, true); if (v instanceof V.One) return (V.Set) fit(v, sets(l)); V.Set s = v instanceof V.Set || v instanceof V.Known || v instanceof V.Range ? set(v) : null; if (s == null || interval(v) && s.list.length > 0) throw ask("a set that is not known"); return spread(s, l); }
  private static Shape sets(Value[] l) { Shape s = new Shape(Shape.SET); s.list = l; return s; }
  private V.Set and(V.Set a, V.Set b) { int[] w = new int[a.w.length]; for (int i = 0; i < w.length; i++) w[i] = code.op(Code.AND, a.w[i], b.w[i]); return new V.Set(a.list, w); }
  private V joined(int op, V a, V b) {
    if (a instanceof V.Known && b instanceof V.Known) {
      try {
        Value x = ((V.Known) a).v, y = ((V.Known) b).v;
        comparable(members(x), members(y));
        if (x instanceof Reducible && y instanceof Reducible) { Value r = reduce(op, x, y); r.normalize(); return known(r); }
      } catch (RuntimeException e) { }
      throw ask("sets that can't be joined");
    }
    if (open(a) || open(b)) { // a list, and a set that is only asked for members
      V.Set l = set(open(a) ? b : a); V o = open(a) ? a : b; if (l == null) throw ask("sets that are not known"); int[] r = none(l.list.length);
      for (int i = 0; i < l.list.length; i++) { int j = i; put(r, i, lazily(bit(l, i), () -> { int m = member(known(l.list[j]), o); return op == OPCODE_cap ? m : code.not(m); }, 0)); }
      return new V.Set(l.list, r);
    }
    V.Set s = set(a), t = set(b);
    if (s == null || t == null) throw ask("sets that are not known");
    Value[] l = terms.lists.join(s.list, t.list);
    if (l == null) throw ask("sets that don't fit");
    int[] x = move(s, l), y = move(t, l), w = new int[x.length]; int none = code.constant(1);
    for (int i = 0; i < w.length; i++) { none = code.and(none, code.op(Code.EQ, x[i], code.constant(0))); w[i] = op == OPCODE_cup ? code.op(Code.OR, x[i], y[i]) : op == OPCODE_cap ? code.op(Code.AND, x[i], y[i]) : code.op(Code.AND, x[i], code.op(Code.XOR, y[i], code.constant(-1))); }
    // {} \cup S is S itself, so it can be an interval.
    return op == OPCODE_cup && interval(b) ? choose(none, () -> b, () -> new V.Set(l, w)) : new V.Set(l, w);
  }
  V enumerated(V[] v0) {
    V[] v = v0.length == 1 ? v0 : opened(v0);
    V[] r = {null}; boolean any = false; for (V x : v) { any |= x instanceof V.Any; if (opens(x)) return new V.Lots(V.Lots.SET, v, null); }
    if (!any && code.attempt(() -> r[0] = listed(v))) return r[0] != null ? r[0] : new V.Lots(V.Lots.SET, v, null); if (v.length == 1) return new V.One(listed(v[0]));
    if (!any && v.length <= V.Few.SLOTS && deep(v) && code.attempt(() -> { int[] t = new int[v.length], run = new int[v.length]; for (int i = 0; i < t.length; i++) { t[i] = code.constant(1); run[i] = i; } r[0] = checked(new V.Few(t, v, run, 0)); })) return r[0];
    return made("set", Questions.ANY, l -> new SetEnumValue(l.clone(), false), v);
  }
  // ---------------------------------------------------------------- a few members that are each worked out

  // The design of this part follows blood-tla (https://github.com/BeLazy167/blood-tla), Copyright (c) 2026 BeLazy167, MIT license, see spec/LICENSE-blood-tla: sets with a place for each member (`FEW`), what is asked of them,
  // how they are put in order and written into a row, from src/sets.blood and docs/engine.md, section 5.

  /** Whether member number i is there. */
  private int there(V.Few f, int i) { if (!f.row()) return f.there[i]; if (code.span(f.len) == null) code.span(f.len, 0, f.vals.length); return code.op(Code.LT, code.constant(i), f.len); }
  private static int[] runs(V.Few f) { return f.row() ? new int[f.vals.length] : f.run; }
  private static boolean one(int[] run) { for (int r : run) if (r != run[0]) return false; return true; }
  /** The members of a set that may be there; null if this form is not for it. Writes nothing. */
  private V[] inner(V v) {
    if (v instanceof V.Few) return ((V.Few) v).vals; if (v instanceof V.One) return new V[] {((V.One) v).of}; Value[] l = v instanceof V.Set ? ((V.Set) v).list : v instanceof V.Known && ((V.Known) v).v instanceof SetEnumValue ? Shape.elements((SetEnumValue) ((V.Known) v).v) : null; if (l == null || l.length > V.Few.SLOTS) return null;
    V[] r = new V[l.length]; for (int i = 0; i < r.length; i++) if (!((r[i] = known(l[i])) instanceof V.Known)) return null; return r;
  }
  /** Whether TLC can compare two values, whatever they are, and equal ones are written in the same way. Writes nothing. */
  private boolean agree(V a, V b) {
    code.step();
    if (a instanceof V.Any || b instanceof V.Any || a instanceof V.Held || b instanceof V.Held || a instanceof V.One || b instanceof V.One || open(a) || open(b) || interval(a) || interval(b)) return false;
    if (a instanceof V.Set && b instanceof V.Set && ((V.Set) a).list == ((V.Set) b).list) return true; if (a instanceof V.Place || b instanceof V.Place) return joint(a, b) != null; if (a instanceof V.Known && b instanceof V.Known) return Shape.fits(((V.Known) a).v, ((V.Known) b).v);
    int k = kind(a); if (k != kind(b) || k == 0) return false; if (k < 5) return true;
    if (k == 5) { if (!(a instanceof V.Few || b instanceof V.Few)) { V.Set s = set(a), t = set(b); return s != null && t != null && terms.lists.join(s.list, t.list) != null; } V[] x = inner(a), y = inner(b); return x != null && y != null && agree(x, y); }
    V.Fcn g = functions(a), h = functions(b); if (g == null || h == null || g.kind != h.kind || !V2.same(g.dom, h.dom)) return false; for (int i = 0; i < g.vals.length; i++) if (!agree(g.vals[i], h.vals[i])) return false; return true;
  }
  private boolean agree(V[] x, V[] y) { for (V a : x) for (V b : y) if (!agree(a, b)) return false; return true; }
  /** TLC compares the members when it makes a set. */
  private V.Few checked(V.Few f) { if (f.vals.length > V.Few.SLOTS || !agree(f.vals, f.vals)) throw ask("members that can't be compared"); return f; }
  /** Whether one of some members is a set that is only known later, or has one as a part: only then this form is worth it. */
  private static boolean deep(V[] l) { for (V v : l) if (deep(v)) return true; return false; }
  private static boolean deep(V v) { if (v instanceof V.Set || v instanceof V.Few) return true; if (v instanceof V.Fcn) for (V x : ((V.Fcn) v).vals) if (deep(x)) return true; return false; }
  /** Whether a value is a set, or has one as a part. */
  private static boolean set(V v, int d) { if (kind(v) == 5) return true; V.Fcn f = kind(v) == 6 && d < 4 ? functions(v) : null; if (f != null) for (V x : f.vals) if (set(x, d + 1)) return true; return false; }
  /** Any set in this form; null if that is not possible. */
  private V.Few slots(V v) {
    if (v instanceof V.Few) return (V.Few) v; V[] l = inner(v); if (l == null) return null; int n = l.length; int[] t = new int[n]; if (v instanceof V.One) { if (!agree(l, l)) return null; t[0] = code.constant(1); return new V.Few(t, l, new int[1], 0); }
    V.Set s = v instanceof V.Set ? (V.Set) v : null; for (int i = 0; i < n; i++) t[i] = s == null ? code.constant(1) : bit(s, i); return new V.Few(t, l, new int[n], s == null ? 0 : n);
  }
  /** Which form fits both: 0 none, 1 one with the same places, 2 a row. Writes nothing. */
  private int together(V a, V b) {
    V[] x = inner(a), y = inner(b); if (x == null || y == null || !agree(x, x) || !agree(y, y) || !agree(x, y)) return 0;
    if (a instanceof V.Few && b instanceof V.Few && !((V.Few) a).row() && !((V.Few) b).row() && Arrays.equals(((V.Few) a).run, ((V.Few) b).run)) { boolean all = true; for (int i = 0; i < x.length; i++) all &= merges(x[i], y[i]); if (all) return 1; }
    return list(x, y) == null ? 0 : 2;
  }
  /** The list for the members of all of these sets, if one word has bits for it; else null. Writes nothing. */
  private Value[] list(V[]... all) { Value[] l = new Value[0]; for (V[] x : all) for (V v : x) { V.Set s = kind(v) != 5 || interval(v) ? null : set(v); if (s == null || s.list != l && (l = terms.lists.join(l, s.list)) == null || l.length > V.EACH) return null; } return l; }
  private V both(V a, V b, Two f) {
    if (together(a, b) == 1) { V.Few p = (V.Few) a, q = (V.Few) b; int[] t = new int[p.there.length]; V[] v = new V[t.length]; for (int i = 0; i < t.length; i++) { t[i] = f.of(p.there[i], q.there[i]); v[i] = merge(p.vals[i], q.vals[i], f); } return new V.Few(t, v, p.run, Math.max(p.holes, q.holes)); }
    V[] x = inner(a), y = inner(b); Value[] l = list(x, y); int n = Math.max(x.length, y.length); V.Few[] r = new V.Few[2]; f.first(() -> { r[0] = row(slots(a), l, n); return 0; }); f.second(() -> { r[1] = row(slots(b), l, n); return 0; });
    V[] v = new V[n]; for (int i = 0; i < n; i++) v[i] = new V.Set(l, f.of(((V.Set) r[0].vals[i]).r, ((V.Set) r[1].vals[i]).r)); return new V.Few(f.of(r[0].len, r[1].len), v);
  }
  /** What `r` gives, if `in` is 1. Else it means nothing, and is never the reason to ask. Null if it always asks. */
  private V ifThere(int in, Supplier<V> r) { return ifThere(in, r, false); }
  /** `zeros`: else all of its registers are 0. */
  private V ifThere(int in, Supplier<V> r, boolean zeros) {
    if (code.is(in, 1)) return r.get(); if (code.is(in, 0)) return null; V[] v = {null}; Code.Text l = code.block(() -> v[0] = r.get()); if (Code.ends(l)) { code.need(code.not(in), code.reason(l)); return null; } if (Code.simple(l)) { code.cur.take(l); if (!zeros) return v[0]; List<Integer> all = V2.registers(v[0], new ArrayList<>()); int[] to = new int[all.size()]; for (int i = 0; i < to.length; i++) to[i] = code.pick(in, all.get(i), code.constant(0)); return Forms.put(v[0], to, new int[1]); }
    if (v[0] instanceof V.Held || opens(v[0]) || one(v[0])) throw ask("a value without registers"); Code.Text no = new Code.Text(); int zero = code.constant(0), first = code.regs; List<Integer> from = V2.registers(v[0], new ArrayList<>()); code.regs += from.size();
    for (int i = 0; i < from.size(); i++) { int to = first + i; code.either(to, from.get(i), zero); l.add(new Code.Ins(Code.MOVE, 0, from.get(i), 0, 0, to)); no.add(new Code.Ins(Code.MOVE, 0, zero, 0, 0, to)); } code.branch(in, l, no); return V2.renumber(v[0], new int[] {first});
  }
  /** Whether a value is a member. In a row all words behind the last member are 0, so for another value nobody has to know how many there are. */
  private int in(V x, V.Few f) {
    int r = code.constant(0); boolean sure = f.row() && x instanceof V.Known && ((V.Known) x).v instanceof SetEnumValue && Shape.elements((SetEnumValue) ((V.Known) x).v).length > 0;
    for (V v : f.vals) if (!(x instanceof V.Any) && !(x instanceof V.Range) && !agree(x, v)) throw ask("a member that can't be compared");
    for (int i = 0; i < f.vals.length; i++) { V v = f.vals[i]; r = code.or(r, sure ? equal(x, v) : lazily(there(f, i), () -> equal(x, v), 0)); } return r;
  }
  /** Whether all members are in a set. */
  private int allIn(V.Few f, V s) { int r = code.constant(1); for (int i = 0; i < f.vals.length; i++) { V v = f.vals[i]; r = code.and(r, lazily(there(f, i), () -> member(v, s), 1)); } return r; }
  private int equalSlots(V a, V b) {
    V.Few f = slots(a), g = slots(b); if (f == null || g == null || !agree(f.vals, g.vals)) throw ask("sets that don't fit"); Value[] l = list(f.vals, g.vals);
    if (l == null || !(f.row() && g.row()) && f.vals.length * g.vals.length <= 16) return code.and(allIn(f, g), allIn(g, f));
    int n = Math.max(f.vals.length, g.vals.length); V.Few x = row(f, l, n), y = row(g, l, n); int r = code.op(Code.EQ, x.len, y.len); for (int i = 0; i < n; i++) r = code.and(r, code.op(Code.EQ, ((V.Set) x.vals[i]).r, ((V.Set) y.vals[i]).r)); return r;
  }
  private V slots(int op, V a, V b) {
    if (op == OPCODE_cap && open(a)) { V.Few g = slots(b); if (g == null) throw ask("a set that is not known"); return kept(g, a, true, g.vals.length); } V.Few f = slots(a), g = open(b) || b instanceof V.Any ? null : slots(b); if (f == null) throw ask("a set that is not known");
    // Each member of the second set can take one place in each run.
    if (op != OPCODE_cup) return kept(f, b, op == OPCODE_cap, op == OPCODE_setdiff && g != null ? Math.min(f.vals.length, f.holes + g.vals.length) : f.vals.length);
    if (g == null) throw ask("a set that is not known"); int n = f.vals.length, m = g.vals.length, last = 0; int[] t = new int[n + m], run = Arrays.copyOf(runs(f), n + m), other = runs(g); V[] v = Arrays.copyOf(f.vals, n + m); for (int r : runs(f)) last = Math.max(last, r + 1);
    for (int i = 0; i < n; i++) t[i] = there(f, i); for (int i = 0; i < m; i++) { t[n + i] = there(g, i); run[n + i] = last + other[i]; v[n + i] = g.vals[i]; } return checked(new V.Few(t, v, run, Math.max(f.holes, g.holes)));
  }
  private V.Few kept(V.Few f, V s, boolean in, int holes) { int[] t = new int[f.vals.length]; for (int i = 0; i < t.length; i++) { V v = f.vals[i]; t[i] = lazily(there(f, i), () -> { int k = member(v, s); return in ? k : code.not(k); }, 0); } return new V.Few(t, f.vals, runs(f), holes); }
  /** UNION of such a set. */
  private V joined(V.Few f) {
    int n = f.vals.length; if (n == 0) return known(new SetEnumValue(new Value[0], true)); Value[] l = new Value[0]; boolean few = false; for (V v : f.vals) few |= v instanceof V.Few;
    if (few) { List<Integer> t = new ArrayList<>(), run = new ArrayList<>(); List<V> v = new ArrayList<>(); int last = 0, holes = 0; for (int i = 0; i < n; i++) { V.Few g = slots(f.vals[i]); if (g == null) throw ask("sets that don't fit"); int[] r = runs(g); int next = last; for (int j = 0; j < r.length; j++) { t.add(code.and(there(f, i), there(g, j))); run.add(last + r[j]); next = Math.max(next, last + r[j] + 1); v.add(g.vals[j]); } last = next; holes = Math.max(holes, r.length); }
      int[] a = new int[t.size()], b = new int[a.length]; for (int i = 0; i < a.length; i++) { a[i] = t.get(i); b[i] = run.get(i); } return checked(new V.Few(a, v.toArray(new V[0]), b, holes)); }
    for (V v : f.vals) { V.Set s = kind(v) != 5 || interval(v) ? null : set(v); if (s == null || (l = terms.lists.join(l, s.list)) == null) throw ask("sets that don't fit"); }
    int[] r = none(l.length); for (int i = 0; i < n; i++) { int[] w = move(set(f.vals[i]), l); for (int j = 0; j < r.length; j++) r[j] = code.op(Code.OR, r[j], f.row() ? w[j] : code.pick(there(f, i), w[j], code.constant(0))); } return new V.Set(l, r);
  }
  /** {e : x \in S} with a place for each member of S. */
  private V slots(List<Name> b, Scope c, SemanticNode body, V[] s0, V[] s1, Shape g) {
    List<Integer> t = new ArrayList<>(); List<V> l = new ArrayList<>();
    walk(b, b.size() - 1, c, code.constant(1), new Integer[b.size()], (s, in) -> { V v = ifThere(in, () -> { V y = toward(g, () -> eval(body, s, s0, s1)); return g != null && g.kind == Shape.SETS && !opens(y) ? fit(y, g) : y; }); if (v == null) return; if (opens(v)) throw ask("values that TLC does not list"); if (!set(v, 0)) throw ask("no sets"); t.add(in); l.add(v); });
    V[] v = l.toArray(new V[0]); if (v.length > 0 && !deep(v)) throw ask("no sets"); int[] a = new int[v.length], run = new int[v.length]; for (int i = 0; i < a.length; i++) { a[i] = t.get(i); run[i] = i; } return checked(new V.Few(a, v, run, 0));
  }
  /** How many members there are, if they all differ. */
  private int size(V.Few f) { if (f.row()) { there(f, 0); return f.len; } int n = code.constant(0); for (int t : f.there) n = code.op(Code.ADD, n, t); if (code.known(n) == null) code.span(n, 0, f.there.length); return n; }
  /** Whether the set with these bits comes before that one in TLC's order: it has fewer members, or as many and the lowest one that only one of them has. */
  private int less(int u, int v) {
    if (u == v) return code.constant(0); int zero = code.constant(0), d = code.op(Code.XOR, u, v), low = code.op(Code.AND, d, code.op(Code.SUB, zero, d)), mine = code.not(code.op(Code.EQ, code.op(Code.AND, u, low), zero));
    return code.op(Code.LT, code.op(Code.COUNT, u, u), code.op(Code.ADD, code.op(Code.COUNT, v, v), mine));
  }
  /** Whether `before` knows the order of two values that agree. Writes nothing. */
  private boolean ranks(V a, V b) {
    code.step();
    if (a instanceof V.Known && b instanceof V.Known || a instanceof V.Place || b instanceof V.Place) return true; int k = kind(a); if (k != kind(b)) return false; if (k == 1 || k == 4) return true;
    if (k == 5) { if (interval(a) || interval(b)) return false; if (a instanceof V.Few || b instanceof V.Few) { V[] x = inner(a), y = inner(b); return x != null && y != null && list(x, y) != null; } V.Set s = set(a), t = set(b); Value[] l = s == null || t == null ? null : terms.lists.join(s.list, t.list); return l != null && l.length <= V.EACH; }
    V.Fcn f = k == 6 ? functions(a) : null, g = k == 6 ? functions(b) : null; if (f == null || g == null || f.kind != g.kind || !V2.same(f.dom, g.dom)) return false; for (int i = 0; i < f.vals.length; i++) if (!ranks(f.vals[i], g.vals[i])) return false; return true;
  }
  /** Whether one value comes before another one in TLC's order. */
  private int before(V a, V b) {
    if (a instanceof V.Known && b instanceof V.Known) return code.constant(((V.Known) a).v.compareTo(((V.Known) b).v) < 0 ? 1 : 0);
    if (a instanceof V.Place || b instanceof V.Place) { Value[] l = joint(a, b); if (l == null) throw ask("values that can't be compared"); return code.op(Code.LT, spot(a, l), spot(b, l)); } int k = kind(a); if (k != kind(b)) throw ask("values that can't be compared");
    if (k == 1) return code.op(Code.LT, num(a), num(b)); if (k == 4) return code.op(Code.LT, bool(a), bool(b));
    if (k == 5 && !interval(a) && !interval(b)) {
      if (!(a instanceof V.Few || b instanceof V.Few)) { V.Set s = set(a), t = set(b); Value[] l = s == null || t == null ? null : terms.lists.join(s.list, t.list); if (l == null || l.length > V.EACH) throw ask("sets that don't fit"); return less(move(s, l)[0], move(t, l)[0]); }
      V.Few f = slots(a), g = slots(b); Value[] l = f == null || g == null ? null : list(f.vals, g.vals); if (l == null) throw ask("sets that don't fit"); int n = Math.max(f.vals.length, g.vals.length), r = code.constant(0); f = row(f, l, n); g = row(g, l, n);
      for (int i = n - 1; i >= 0; i--) { int u = ((V.Set) f.vals[i]).r, v = ((V.Set) g.vals[i]).r; r = code.or(less(u, v), code.and(code.op(Code.EQ, u, v), r)); } return code.or(code.op(Code.LT, f.len, g.len), code.and(code.op(Code.EQ, f.len, g.len), r));
    }
    V.Fcn f = k == 6 ? functions(a) : null, g = k == 6 ? functions(b) : null; if (f == null || g == null || f.kind != g.kind || !V2.same(f.dom, g.dom)) throw ask("values whose order is not known");
    int r = code.constant(0); for (int i = f.vals.length - 1; i >= 0; i--) { V u = f.vals[i], v = g.vals[i]; r = code.or(before(u, v), code.and(equal(u, v), r)); } return r;
  }
  /** The same set with its members in TLC's order, each once. */
  private V.Few inOrder(V.Few f) {
    if (f.vals.length < 2 || one(runs(f))) return f; int gone = 0; for (int x : f.there) if (code.is(x, 0)) gone++;
    if (gone > 0) { int m = f.vals.length - gone, k = 0; int[] t = new int[m], run = new int[m]; V[] v = new V[m]; for (int i = 0; i < f.vals.length; i++) if (!code.is(f.there[i], 0)) { t[k] = f.there[i]; run[k] = f.run[i]; v[k++] = f.vals[i]; } return inOrder(new V.Few(t, v, run, Math.min(f.holes, m))); }
    Value[] l = list(new V[][] {f.vals}); if (l != null) return row(f, l, f.vals.length);
    int n = f.vals.length, total = code.constant(0); if (n > 8) throw ask("a set that is not in order"); for (int i = 0; i < n; i++) for (int j = 0; j < i; j++) if (f.run[i] != f.run[j] && !ranks(f.vals[i], f.vals[j])) throw ask("values whose order is not known"); V[] v = f.vals.clone(); int[] t = f.there.clone(), rank = new int[n];
    for (int i = 0; i < n; i++) if (v[i] instanceof V.Few && !((V.Few) v[i]).row()) { V.Few g = (V.Few) v[i]; Value[] m = list(new V[][] {g.vals}); if (m != null) v[i] = ifThere(t[i], () -> row(g, m, g.vals.length)); if (v[i] == null) throw ask("a set that is not in order"); }
    for (int i = 0; i < n; i++) for (int j = 0; j < i; j++) if (f.run[i] != f.run[j]) { int a = i, b = j; t[i] = code.and(t[i], code.not(lazily(code.and(t[i], t[j]), () -> equal(v[b], v[a]), 0))); }
    Arrays.fill(rank, code.constant(0));
    for (int i = 0; i < n; i++) { total = code.op(Code.ADD, total, t[i]); for (int j = 0; j < i; j++) { int a = i, b = j, two = code.and(t[i], t[j]), k = f.run[i] == f.run[j] ? two : lazily(two, () -> before(v[b], v[a]), 0); rank[i] = code.op(Code.ADD, rank[i], k); rank[j] = code.op(Code.ADD, rank[j], code.and(two, code.not(k))); } }
    int[] there = new int[n]; V[] r = new V[n]; for (int p = 0; p < n; p++) { there[p] = code.op(Code.LT, code.constant(p), total); for (int i = 0; i < n; i++) { if (r[p] == null) { r[p] = v[i]; continue; } if (!merges(v[i], r[p])) throw ask("members with different forms"); int k = code.and(t[i], code.op(Code.EQ, rank[i], code.constant(p))); r[p] = merge(v[i], r[p], (x, y) -> code.pick(k, x, y)); } }
    return new V.Few(there, r, new int[n], 0);
  }
  /** Members that stand in order, each behind a word that says whether it is there; what is not there is 0. */
  private static final class Line { int[] there, bits; Line(int n) { there = new int[n]; bits = new int[n]; } }
  /** Closes `holes` places without a member. */
  private void close(Line l, int holes) {
    int n = l.there.length, zero = code.constant(0); for (int i = 0; i < n; i++) l.bits[i] = code.pick(l.there[i], l.bits[i], zero);
    for (; holes > 0; holes--) { int all = code.constant(1); int[] t = l.there.clone(), b = l.bits.clone(); for (int i = 0; i < n; i++) { all = code.and(all, t[i]); l.there[i] = code.pick(all, t[i], i + 1 < n ? t[i + 1] : zero); l.bits[i] = code.pick(all, b[i], i + 1 < n ? b[i + 1] : zero); } }
  }
  /** One member more, if `in` is 1 and it is not there yet. The members have no holes. */
  private Line insert(Line l, int in, int x) {
    int n = l.there.length, zero = code.constant(0), one = code.constant(1), same = zero; int[] less = new int[n]; for (int i = 0; i < n; i++) { less[i] = code.and(l.there[i], less(l.bits[i], x)); same = code.or(same, code.and(l.there[i], code.op(Code.EQ, l.bits[i], x))); }
    int go = code.and(in, code.not(same)); Line r = new Line(n + 1);
    for (int i = 0; i <= n; i++) {
      int mine = i < n ? less[i] : zero, last = i > 0 ? less[i - 1] : one, b = i < n ? l.bits[i] : zero, t = i < n ? l.there[i] : zero, stay = code.or(code.not(go), mine), here = code.and(go, code.and(last, code.not(mine)));
      r.bits[i] = code.pick(here, x, code.pick(stay, b, i > 0 ? l.bits[i - 1] : zero)); r.there[i] = code.pick(stay, t, i > 0 ? l.there[i - 1] : one);
    }
    return r;
  }
  /** Puts any number of members in order, each once: a function, so that this stands in the code once. */
  private final Map<Integer, Function> sorts = new HashMap<>();
  private Line sorted(int[] there, int[] bits) {
    int n = there.length; if (n > V.Few.SLOTS) throw ask("a large set of sets"); Function f = sorts.get(n); if (f == null) {
      Function g = f = new Function("in order", 2 * n, 2 * n); Code k = new Code(g.inputs(), 20000); k.terms = terms;
      apart(k, () -> { Line l = new Line(0); for (int i = 0; i < n; i++) { int t = Function.HEAD + 2 * i; k.span(t, 0, 1); l = insert(l, t, t + 1); } int[] r = new int[2 * n]; for (int i = 0; i < n; i++) { r[2 * i] = l.there[i]; r[2 * i + 1] = l.bits[i]; } k.results(g, r); k.verify(g.inputs()); Clean.drop(k); g.code = k; }); sorts.put(n, f);
    }
    int[] in = new int[2 * n]; for (int i = 0; i < n; i++) { in[2 * i] = there[i]; in[2 * i + 1] = bits[i]; } int first = code.call(f, in); Line l = new Line(n); for (int i = 0; i < n; i++) { l.there[i] = first + 2 * i; l.bits[i] = first + 2 * i + 1; if (code.span(l.there[i]) == null) code.span(l.there[i], 0, 1); } return l;
  }
  /** A set of sets as a row with `most` places, each member with the bits of this list. The code asks if one of them has no place, or if there are more. */
  private V.Few row(V.Few f, Value[] l, int most) {
    int n = f.vals.length; int[] bits = new int[n]; boolean same = f.row() && n == most;
    for (int i = 0; i < n; i++) {
      V.Set s = kind(f.vals[i]) != 5 || interval(f.vals[i]) ? null : set(f.vals[i]); if (s == null) throw ask("a set that is not known"); if (terms.lists.same(s.list, l)) { bits[i] = s.r; continue; } same = false; int[] at = terms.lists.places(s.list, l); long[] lost = new long[s.w.length]; int[] r = {code.constant(0)};
      for (int j = 0; j < at.length; j++) if (at[j] < 0) lost[j / V.EACH] |= 1L << j % V.EACH; for (int j = 0; j < lost.length; j++) if (lost[j] != 0) code.need(code.not(code.and(there(f, i), code.not(code.op(Code.EQ, code.op(Code.AND, s.w[j], code.constant(lost[j])), code.constant(0))))), NEW);
      moved(s, at, r); bits[i] = r[0];
    }
    if (same) return f; int len; if (f.row()) { there(f, 0); len = f.len; } else {
      List<Integer> p = new ArrayList<>(); for (int i = 0; i < n; i++) if (!code.is(f.there[i], 0)) p.add(i); n = p.size(); int[] t = new int[n], b = new int[n], run = new int[n]; for (int i = 0; i < n; i++) { t[i] = f.there[p.get(i)]; b[i] = bits[p.get(i)]; run[i] = f.run[p.get(i)]; }
      int alone = -1; if (n > 1 && !one(run)) for (int i : new int[] {0, n - 1}) { boolean others = true; int r = run[i == 0 ? 1 : 0]; for (int j = 0; j < n; j++) others &= j == i ? run[j] != r : run[j] == r; if (others) alone = i; }
      Line x; int holes = Math.min(f.holes, n); if (n > 1 && !one(run) && alone < 0 || holes * n > 32) x = sorted(t, b); else {
        x = new Line(alone < 0 ? n : n - 1); for (int i = 0, j = 0; i < n; i++) if (i != alone) { x.there[j] = t[i]; x.bits[j++] = b[i]; } close(x, holes); if (alone >= 0) x = insert(x, t[alone], b[alone]);
      }
      n = x.there.length; bits = x.bits; len = code.constant(0); for (int k : x.there) len = code.op(Code.ADD, len, k); if (code.known(len) == null) code.span(len, 0, n);
    }
    if (n > most) code.need(code.not(code.op(Code.LT, code.constant(most), len)), NEW); V[] v = new V[most]; for (int i = 0; i < most; i++) v[i] = new V.Set(l, i < n ? bits[i] : code.constant(0)); return new V.Few(len, v);
  }
  /** The members of such a set, which stand in TLC's order. */
  private final class Slots extends Bound {
    final V.Few f; Slots(V.Few f) { this.f = f; }
    @Override int size() { return f.vals.length; }
    @Override V value(int i) { return f.vals[i]; }
    @Override int there(int i) { return Compiler.this.there(f, i); }
    @Override int count() { return code.constant(f.vals.length); }
    @Override int here(int i) { int r = code.constant(0); for (int j = 0; j < f.vals.length; j++) r = code.or(r, code.and(code.op(Code.EQ, i, code.constant(j)), there(j))); return r; }
    @Override V at(int i) { V r = f.vals[0]; for (int j = 1; j < f.vals.length; j++) { V v = f.vals[j]; if (!merges(v, r)) throw ask("members with different forms"); int k = code.op(Code.EQ, i, code.constant(j)); r = merge(v, r, (x, y) -> code.pick(k, x, y)); } return r; }
  }

  // ---------------------------------------------------------------- which members pass

  // This part is ported from blood-tla (https://github.com/BeLazy167/blood-tla), Copyright (c) 2026 BeLazy167, MIT license, see spec/LICENSE-blood-tla: filters, quantifiers, CHOOSE and maps over a set that has one bit for each member (`passing`, `quantified`, `choose`, `map`, `move_known`, `those_in`), from src/sets.blood.

  /** Something can't be said about a member without a branch. */
  private static final Code.Ask BRANCH = ask("a branch");
  /**
   * Those members of a set for which a condition is `want`. Members with the same condition stand together, so it takes one mask and one choice for each condition: `always` has the bits of those that need none, `groups` the register of a
   * condition, the number of the word, and the bits of the members. `apart` has the bits of those that were tested alone, behind a test that they are there.
   */
  private final class Pass {
    final V.Set s; final boolean want; final long[] always; final Map<Long, long[]> groups = new LinkedHashMap<>(); final int[] apart;
    Pass(V.Set s, boolean want) { this.s = s; this.want = want; always = new long[s.w.length]; apart = none(s.list.length); }
    /** The bits of those that pass. */
    int[] words() {
      int[] r = apart.clone(); for (int j = 0; j < r.length; j++) r[j] = code.op(Code.OR, r[j], code.op(Code.AND, s.w[j], code.constant(always[j]))); int zero = code.constant(0);
      for (long[] g : groups.values()) { int j = (int) g[1], k = (int) g[0], x = code.op(Code.AND, s.w[j], code.constant(g[2])); r[j] = code.op(Code.OR, r[j], want ? code.pick(k, x, zero) : code.pick(k, zero, x)); } return r;
    }
    /** Whether one passes. For a member that is there for certain, its condition says it. */
    int some() {
      int bits = code.constant(0), flags = bits, zero = bits; for (int j = 0; j < always.length; j++) bits = code.op(Code.OR, bits, code.op(Code.OR, apart[j], code.op(Code.AND, s.w[j], code.constant(always[j]))));
      for (long[] g : groups.values()) { int k = (int) g[0], x = code.op(Code.AND, s.w[(int) g[1]], code.constant(g[2])); Long all = code.known(x); if (all != null) { if (all != 0) flags = code.or(flags, want ? k : code.not(k)); } else bits = code.op(Code.OR, bits, want ? code.pick(k, x, zero) : code.pick(k, zero, x)); }
      return code.or(code.not(code.op(Code.EQ, bits, zero)), flags);
    }
  }
  /** The first name of `e` goes through the members of `s`. With `asking`, a member whose condition needs a branch or can ask is tested alone. Else the answer is null then. */
  private Pass passing(OpApplNode e, Scope c, V.Set s, V[] s0, V[] s1, boolean want, boolean asking, boolean all) { return passing(e, c, s, s0, s1, want, asking, false, Integer.MAX_VALUE, all); }
  private Pass passing(OpApplNode e, Scope c, V.Set s, V[] s0, V[] s1, boolean want, boolean asking, boolean turn, int most) { return passing(e, c, s, s0, s1, want, asking, turn, most, false); }
  /** `turn`: the condition stands in an action and has a \A in it, see `once`. `most`: without `asking`, instructions that it may take; the answer is null if it takes more. `all`: copies for all members, however long they get. */
  private Pass passing(OpApplNode e, Scope c, V.Set s, V[] s0, V[] s1, boolean want, boolean asking, boolean turn, int most, boolean all) {
    Pass r = new Pass(s, want); SemanticNode p = e.getArgs()[0]; int n = s.list.length, from = code.size; boolean seen = perhaps(p, c); Copies l = n > 4 && !all ? new Copies(n, spread(), false) : null;
    for (int i = 0; i < n; i++) {
      code.member(); if (i > 0 && l != null) l.next(i);
      if (!can(s, i)) continue; int j = i / V.EACH; long one = 1L << i % V.EACH; Scope m = bind(e, 0, c, known(s.list[i])); int[] k = {0};
      if (code.flat(() -> perhaps(seen, () -> k[0] = turn ? ways(p, m, s0, s1) : truth(p, m, s0, s1)))) { Long v = code.known(k[0]); if (v != null) { if (v != 0 == want) r.always[j] |= one; } else r.groups.computeIfAbsent((long) k[0] << 8 | j, x -> new long[] {k[0], j, 0})[2] |= one; if (!asking && code.size - from > most) return null; continue; }
      if (!asking) return null; put(r.apart, i, lazily(bit(s, i), () -> { int y = truth(p, m, s0, s1); return want ? y : code.not(y); }, 0));
    }
    return r;
  }
  /**
   * The code works a condition out also for members that are not there, or that TLC does not come to any more. So it is not certain that TLC has worked out a name that stands in it, and if that is a function, somebody can
   * notice which of its uses was the first one.
   */
  private boolean perhaps(SemanticNode e, Scope c) { return !inside() && makes(e, c); }
  private void perhaps(boolean yes, Runnable r) { if (yes) code.perhaps(r); else r.run(); }
  /** The set of a quantifier as bits, if there is one name or one tuple of names and the set has such a form. */
  private V.Set bits(OpApplNode e, V[] d) { if (d.length != 1 || e.getBdedQuantSymbolLists()[0].length != 1 && !e.isBdedQuantATuple()[0]) return null; V s = opened(d[0]); return s instanceof V.Set || s instanceof V.Known && kind(s) == 5 || s instanceof V.Range ? set(s) : null; }
  /** How many bits are 1. */
  private int count(int[] w) { int n = code.constant(0); long most = 0; for (int x : w) { int k = Long.bitCount(code.may(x)); if (k == 0) continue; most += k; int y = code.op(Code.COUNT, x, x); if (code.known(y) == null) code.span(y, 0, k); n = code.op(Code.ADD, n, y); } return n; }
  /** The first member of those whose bits are 1. */
  private V lowest(Value[] l, int[] w) {
    Value[] v = new Value[l.length]; Value last = null; int n = 0, zero = code.constant(0), at = zero, any = zero; boolean some = false;
    for (int i = l.length - 1; i >= 0; i--) if (can(w, i)) { last = l[i]; n++; } for (int i = 0; i < l.length; i++) { if (can(w, i)) last = l[i]; v[i] = last; }
    if (n == 0) throw ask("CHOOSE without a value", true);
    for (int j = w.length - 1; j >= 0; j--) { if (code.may(w[j]) == 0) continue; int x = w[j], one = code.op(Code.AND, x, code.op(Code.SUB, zero, x)), p = code.op(Code.ADD, code.op(Code.COUNT, code.op(Code.SUB, one, code.constant(1)), zero), code.constant(j * V.EACH)); at = some ? code.pick(x, p, at) : p; any = code.op(Code.OR, any, x); some = true; }
    code.need(code.not(code.op(Code.EQ, any, zero)), "CHOOSE without a value"); return n == 1 ? known(last) : column(v, code.own(at)); // only behind this test the place is one of the list
  }
  /** Puts the bits of a set where they belong in the words `r` of another list: member number i has the place `to[i]` there, -1 for none. Bits that go equally far are moved together, or each place gets one test, whichever takes less. */
  private void moved(V.Set s, int[] to, int[] r) {
    Map<Long, long[]> moves = new LinkedHashMap<>(); Map<Integer, long[]> tests = new LinkedHashMap<>();
    for (int i = 0; i < to.length; i++) if (to[i] >= 0) { int j = i / V.EACH, x = i % V.EACH, q = to[i] / V.EACH, y = to[i] % V.EACH; moves.computeIfAbsent((long) j << 40 | (long) q << 20 | y - x + 64, k -> new long[] {j, q, y - x, 0})[3] |= 1L << x; tests.computeIfAbsent(to[i], k -> new long[s.w.length])[j] |= 1L << x; }
    if (moves.size() <= tests.size()) { for (long[] g : moves.values()) { int x = code.op(Code.AND, s.w[(int) g[0]], code.constant(g[3])), q = (int) g[1]; r[q] = code.op(Code.OR, r[q], g[2] > 0 ? code.op(Code.SHL, x, code.constant(g[2])) : g[2] < 0 ? code.op(Code.SHR, x, code.constant(-g[2])) : x); } return; }
    for (Map.Entry<Integer, long[]> g : tests.entrySet()) { int x = code.constant(0), q = g.getKey() / V.EACH; for (int j = 0; j < s.w.length; j++) x = code.op(Code.OR, x, code.op(Code.AND, s.w[j], code.constant(g.getValue()[j]))); r[q] = code.op(Code.OR, r[q], code.pick(x, code.constant(1L << g.getKey() % V.EACH), code.constant(0))); }
  }
  /** The same set for a list without the members that are never there. */
  private V.Set left(V.Set s) {
    int n = 0; int[] to = new int[s.list.length]; for (int i = 0; i < to.length; i++) to[i] = can(s, i) ? n++ : -1; if (n == to.length) return s;
    Value[] l = new Value[n]; for (int i = 0; i < to.length; i++) if (to[i] >= 0) l[to[i]] = s.list[i]; int[] w = none(n); if (n > 0) moved(s, to, w); return new V.Set(terms.lists.of(l).list, w);
  }
  /** The bits of the set that has only this value, for a list with all that it can be. */
  private int[] only(V v, Value[] l) {
    int[] r = none(l.length); if (v instanceof V.Place && l.length <= V.EACH) { long[] t = equals(((V.Place) v).list, l); if (t != null) { r[0] = code.op(Code.SHL, code.constant(1), code.table(t, ((V.Place) v).r)); return r; } }
    int[] w = which(v, l); for (int i = 0; i < l.length; i++) put(r, i, w[i]); return r;
  }

  /**
   * A set that is written out, with a bit for each value that one of its members can have. Null if TLC would lose something by sorting it: then it stays as it was written, see `Questions.hides`.
   *
   * Ported from blood-tla (https://github.com/BeLazy167/blood-tla), Copyright (c) 2026 BeLazy167, MIT license, see spec/LICENSE-blood-tla: `literal`, from src/code.blood.
   */
  private V listed(V[] v) {
    boolean all = true;
    for (V x : v) all &= x instanceof V.Known;
    if (all) { Value[] l = new Value[v.length]; for (int i = 0; i < l.length; i++) l[i] = ((V.Known) v[i]).v; comparable(l, l); try { SetEnumValue s = (SetEnumValue) new SetEnumValue(l, false).normalize(); return Questions.hides(l, s) ? null : known(s); } catch (RuntimeException e) { throw ask("a set that can't be put in order"); } }
    if (deep(v)) throw ask("a set of values that are not known"); List<Value> m = new ArrayList<>(); for (V x : v) { Value[] c = some(x); if (c == null) throw ask("a set of values that are not known"); m.addAll(Arrays.asList(c)); } Value[] l = terms.lists.from(m); if (l == null) throw ask("a set of values that are not known");
    if (Questions.hides(m.toArray(new Value[0]), new SetEnumValue(l, true))) return null;
    V.Set r = new V.Set(l, none(l.length)); for (V x : v) r = with(r, placed(spot(x, l), l.length), true); if (v.length == 1) r.one = v[0]; return r;
  }
  /** The place of a member in one number, see `V.place`, from the one in a list of so many. */
  private int placed(int p, int n) { if (n <= V.EACH) return p; long[] t = new long[n]; for (int i = 0; i < n; i++) t[i] = V.place(i); return code.table(t, p); }
  /** All values that a description may stand for. */
  List<Value> may(V x) {
    if (x instanceof V.Known) { if (!Shape.fits(((V.Known) x).v, ((V.Known) x).v)) throw ask("a set of values that are not known"); return Arrays.asList(((V.Known) x).v); }
    if (x instanceof V.Place) return Arrays.asList(((V.Place) x).list); if (x instanceof V.Bool) return Arrays.asList(BoolValue.ValFalse, BoolValue.ValTrue);
    if (x instanceof V.Int) { long[] s = code.span(((V.Int) x).r); if (s == null || s[1] - s[0] > 24) throw ask("a set of values that are not known"); List<Value> l = new ArrayList<>(); for (long i = s[0]; i <= s[1]; i++) l.add(IntValue.gen((int) i)); return l; }
    if (x instanceof V.Fcn && ((V.Fcn) x).kind != V.INTERVAL && ((V.Fcn) x).kind != V.FUNCTION) { V.Fcn f = (V.Fcn) x; List<V[]> l = new ArrayList<>(); l.add(new V[0]); for (V y : f.vals) { List<V[]> n = new ArrayList<>(); for (V[] a : l) for (Value w : may(y)) { V[] b = Arrays.copyOf(a, a.length + 1); b[a.length] = known(w); n.add(b); if (n.size() > 63) throw ask("a set of values that are not known"); } l = n; } List<Value> r = new ArrayList<>(); for (V[] a : l) r.add(V2.build(new V.Fcn(f.kind, f.dom, a), null, null)); return r; }
    throw ask("a set of values that are not known");
  }
  V union(V s0) {
    V s = opened(s0);
    V[] r = {null}; if (s instanceof V.Lam || kind(s) != 0 && kind(s) != 5) throw ask("no set", true);
    if (s instanceof V.Few && code.attempt(() -> r[0] = joined((V.Few) s))) return r[0];
    if (kind(s) == 5 && !interval(s) && code.attempt(() -> r[0] = joined(s))) return r[0];
    return soon(new V.Lots(V.Lots.UNION, new V[] {s}, null)); // TLC lists it at once if all sets in it are listed, and none of them is an interval; and never the union of an interval, not even of an empty one
  }
  /** UNION of a set that can have a number: the number of the union. TLC lists it at once if it has a list of each set in it, and only then there is an answer. */
  V united(V v) { return unites(v) ? new V.Any(q.ask(this, "union", Questions.ANY, q.union, new V.Any(box(((V.Lots) v).parts[0])))) : v; }
  private static boolean unites(V v) { return v instanceof V.Lots && ((V.Lots) v).kind == V.Lots.UNION && !opens(((V.Lots) v).parts[0]); }
  /** The members of all sets in a list of sets. */
  private V joined(V a) {
    V.Set s = set(a); if (s == null) throw ask("a set that is not known"); Value[] l = new Value[0]; V[] p = new V[s.list.length]; List<Value> all = new ArrayList<>();
    for (int i = 0; i < p.length; i++) { if (!(s.list[i] instanceof SetEnumValue)) throw ask("a set that TLC does not list"); p[i] = known(s.list[i]); V.Set t = set(p[i]); if (t == null) throw ask("sets that don't fit"); all.addAll(Arrays.asList(t.list)); }
    l = terms.lists.from(all); if (l == null) throw ask("sets that don't fit");
    // The first of two equal members stays, in the order in which the sets were written. Here they are sorted.
    if (Questions.hides(all.toArray(new Value[0]), new SetEnumValue(l, true))) throw ask("equal members of a union that are not the same");
    int[] r = none(l.length); boolean fix = true;
    for (int i = 0; i < p.length; i++) { int in = bit(s, i); int[] m = move(set(p[i]), l); for (int j = 0; j < r.length; j++) r[j] = code.op(Code.OR, r[j], code.pick(in, m[j], code.constant(0))); }
    for (int x : r) fix &= code.known(x) != null; if (!fix) return new V.Set(l, r);
    List<Value> m = new ArrayList<>(); for (int i = 0; i < l.length; i++) if ((code.known(r[i / V.EACH]) >>> i % V.EACH & 1) != 0) m.add(l[i]); return known(new SetEnumValue(m.toArray(new Value[0]), true));
  }

  // ---------------------------------------------------------------- loops

  /** What a name goes through: a list of values, some of which may not be there, or as many places as a register says. `names`: one name, or one for each part of a tuple. */
  private abstract class Bound {
    /** How many values may be there, if that is known; else -1. */
    int size() { return -1; }
    /** Whether it is a range of numbers one of whose ends is only known later. */ boolean ranges() { return false; }
    /** Whether there is no copy for each member, but a loop: for a long range of that kind, and where there is no list. */ final boolean loops() { return size() < 0 || size() > (ranges() ? NUMBERS : LISTED); }
    V value(int i) { throw new IllegalStateException(); }
    int there(int i) { return code.constant(1); }
    /** The same with registers, for a loop. */
    abstract int count(); abstract V at(int i); int here(int i) { return code.constant(1); }
    /** Before each time that a loop begins. */
    void start() { }
    /** One for another loop over the same set. What a loop still has to do belongs to that loop alone: the loops of two names over one set stand inside each other. */
    Bound own() { return this; }
  }
  private class Listed extends Bound {
    final Value[] list; Listed(Value[] l) { list = l; }
    @Override int size() { return list.length; }
    @Override V value(int i) { return known(list[i]); }
    @Override int count() { return code.constant(list.length); }
    @Override V at(int i) {
      if (numbers(list)) { int low = ((IntValue) list[0]).val, r = code.op(Code.ADD, i, code.constant(low)); return new V.Int(r); }
      V w = new V.Any(q.from(code, list, i)); return list[0] instanceof IntValue && Shape.atoms(list) ? new V.Int(num(w)) : w;
    }
  }
  /** Those members of a list whose bits are 1. A loop takes one after the other out of a copy of the words. */
  private final class Members extends Listed {
    final V.Set s; private int[] left; /** The word and the bit of the last one. */ int word, bit; Members(V.Set s) { super(s.list); this.s = s; }
    @Override Bound own() { return new Members(s); }
    @Override int there(int i) { return Compiler.this.bit(s, i); }
    @Override int count() { if (list.length == 0) { left = new int[0]; return code.constant(0); } left = new int[s.w.length]; int n = code.constant(0); for (int j = 0; j < left.length; j++) { left[j] = code.cell(s.w[j]); n = code.op(Code.ADD, n, code.op(Code.COUNT, s.w[j], s.w[j])); } return n; }
    @Override void start() { for (int j = 0; j < left.length; j++) code.set(left[j], s.w[j]); }
    @Override V at(int i) {
      int m = left.length, zero = code.constant(0); int[] x = new int[m]; for (int j = 0; j < m; j++) x[j] = code.get(left[j]); int v = x[m - 1]; word = code.constant(m - 1);
      for (int j = m - 2; j >= 0; j--) { int none = code.op(Code.EQ, x[j], zero); v = code.pick(none, v, x[j]); word = code.pick(none, word, code.constant(j)); }
      int low = code.op(Code.AND, v, code.op(Code.SUB, zero, v)); bit = code.op(Code.COUNT, code.op(Code.SUB, low, code.constant(1)), zero);
      for (int j = 0; j < m; j++) code.set(left[j], code.pick(code.op(Code.EQ, word, code.constant(j)), code.op(Code.XOR, x[j], low), x[j]));
      // As often as the loop runs there is a bit left, so this is always a place in the list. The number itself does not say so: how many bits there are below it can be up to 64.
      int p = m == 1 ? bit : code.op(Code.ADD, code.op(Code.MUL, word, code.constant(V.EACH)), bit); if (code.known(p) == null) { p = code.own(p); code.span(p, 0, list.length - 1); } return super.at(p);
    }
  }
  private final class Single extends Bound { final V v; Single(V v) { this.v = v; } @Override int size() { return 1; } @Override V value(int i) { return v; } @Override int count() { return code.constant(1); } @Override V at(int i) { return v; } }
  private final class Numbers extends Bound {
    final V.Range r; final int n; Numbers(V.Range r) { this.r = r; int k = span(r); n = k > LISTED ? -1 : k; }
    @Override int size() { return n; } @Override boolean ranges() { return code.known(r.lo) == null || code.known(r.hi) == null; }
    @Override V value(int i) { return known(IntValue.gen((int) (code.known(r.lo) + i))); }
    @Override int there(int i) { return code.not(code.op(Code.LT, r.hi, code.op(Code.ADD, r.lo, code.constant(i)))); }
    @Override int count() { countable(r); return code.pick(code.op(Code.LT, r.hi, r.lo), code.constant(0), code.op(Code.ADD, code.op(Code.SUB, r.hi, r.lo), code.constant(1))); }
    @Override V at(int i) { int x = code.op(Code.ADD, r.lo, i); long[] l = code.span(r.lo), h = code.span(r.hi); if (code.known(x) == null) code.span(x, l == null ? Integer.MIN_VALUE : l[0], h == null ? Integer.MAX_VALUE : h[1]); return new V.Int(x); }
  }
  private final class Places extends Bound {
    final int set; Places(int set) { this.set = set; }
    @Override int count() { return q.count(code, set); }
    @Override V at(int i) { return new V.Any(q.nth(code, set, i)); }
  }
  /** The member of a list at a place that is only known later. */
  V nth(Value[] l, int i) {
    Value[] all = new Value[0]; for (Value v : l) { if (!(v instanceof SetEnumValue)) return new Listed(l).at(i); all = Shape.join(all, Shape.elements((SetEnumValue) v)); if (all == null || all.length > V.EACH) return new Listed(l).at(i); }
    long[] m = new long[l.length]; for (int k = 0; k < m.length; k++) for (Value x : Shape.elements((SetEnumValue) l[k])) m[k] |= 1L << place(all, x); return new V.Set(all, code.look(bits(m), i, code.constant(0)));
  }
  /**
   * A set that TLC may keep as it was written, with a bit for each member: one that is known, such as S \X S, what is left of it without the members of another set, what two such sets have together, and a filter of one. They stand in order, as \E, \A and CHOOSE
   * want them. x' \in S takes them as they come, and that can be another order: `ordered` asks for it before. Asks if there is no such way.
   *
   * Ported from blood-tla (https://github.com/BeLazy167/blood-tla), Copyright (c) 2026 BeLazy167, MIT license, see spec/LICENSE-blood-tla: `as_set`, `worked_out` and `in_order_anyway`, from src/code.blood.
   */
  private V.Set bits(V s) { return bits(s, false); }
  /** `lists`: TLC lists the set for this use. If it is one of its own objects, it keeps the list, and later states can show that, see `Filled.still`. The union of an empty set and S is TLC's object of S. */
  private V.Set bits(V s, boolean lists) {
    if (s instanceof V.Loose) return ((V.Loose) s).set;
    if (s instanceof V.Other) {
      Value v = value(s); if (!(v instanceof Enumerable) || most(v) > V.MOST) throw ask("a set that TLC does not list"); Value[] l = terms.lists.good(list(v, true).toArray(new Value[0])); if (l == null) throw ask("a set that TLC does not list");
      if (lists && !tlc2.value.impl.Filled.still(v)) throw ask("a set that TLC has not listed yet"); int[] w = new int[V.words(l.length)]; for (int i = 0; i < w.length; i++) w[i] = code.constant(l.length == 0 ? 0 : -1L >>> 64 - V.bits(l.length, i)); return new V.Set(l, w);
    }
    if (s instanceof V.Lots) {
      V[] p = ((V.Lots) s).parts; int k = ((V.Lots) s).kind; if (k == V.Lots.CUP) return bits(sets(OPCODE_cup, bits(p[0], lists), bits(p[1], lists)));
      if (k == V.Lots.CAP || k == V.Lots.DIFF) return bits(sets(k == V.Lots.CAP ? OPCODE_cap : OPCODE_setdiff, bits(p[0]), p[1])); if (k <= V.Lots.SUBSETS) return made((V.Lots) s, lists); throw ask("a set that TLC does not list");
    }
    if (s instanceof V.Filter) { V.Filter f = (V.Filter) s; return bits(filter(f.expr, f.scope, f.s0, f.s1, bits(f.set))); }
    V.Set r = open(s) || kind(s) != 5 || interval(s) ? null : set(s); if (r == null) throw ask("a set that TLC does not list"); return r;
  }
  /**
   * The same for a set of tuples, records, functions or subsets: a member is there if all of its parts are. All that can ever be a member is made once, by TLC's own classes, so it is written and stands in order as TLC has it. If one of the parts of a product can be an interval or
   * another set, its members are the same.
   */
  private V.Set made(V.Lots s, boolean lists) {
    V[] p = s.parts; V.Set[] t = new V.Set[p.length]; Value[] l = new Value[p.length]; for (int i = 0; i < p.length; i++) { t[i] = left(i == 0 && s.kind == V.Lots.FUNCTIONS ? domains(p[i]) : parts(p[i], lists || s.kind == V.Lots.SUBSETS)); l[i] = new SetEnumValue(t[i].list.clone(), true); }
    Value v; switch (s.kind) {
      case V.Lots.PRODUCT: v = new SetOfTuplesValue(l); break; case V.Lots.RECORDS: v = new SetOfRcdsValue(s.names.clone(), l, true); break; case V.Lots.FUNCTIONS: v = new SetOfFcnsValue(value(p[0]), l[1]); break; default: v = new SubsetValue(l[0]);
    }
    if (most(v) > V.MOST) throw ask("a large set"); List<Value> m = new ArrayList<>(); ValueEnumeration n = ((Enumerable) v).elements(); Value x; while ((x = n.nextElement()) != null) { x.deepNormalize(); m.add(x); }
    Value[] a = terms.lists.from(m); if (a == null) throw ask("a set that can't be put in order"); int[] r = none(a.length);
    for (int i = 0; i < a.length; i++) {
      int in = code.constant(1); Value y = a[i];
      switch (s.kind) {
        case V.Lots.PRODUCT: for (int j = 0; j < p.length; j++) in = code.and(in, there(t[j], ((TupleValue) y).elems[j])); break;
        case V.Lots.RECORDS: for (int j = 0; j < p.length; j++) in = code.and(in, there(t[j], ((RecordValue) y).values[j])); break;
        case V.Lots.FUNCTIONS: for (Value z : y instanceof TupleValue ? ((TupleValue) y).elems : ((FcnRcdValue) y).values) in = code.and(in, there(t[1], z)); break;
        default: for (Value z : Shape.elements((SetEnumValue) y)) in = code.and(in, there(t[0], z));
      }
      put(r, i, in);
    }
    return new V.Set(a, r);
  }
  private int there(V.Set s, Value v) { int i = place(s.list, v); if (i < 0) throw new IllegalStateException("a member of a set without a place"); return bit(s, i); }
  /** The members of a part, also if it is an interval. */
  private V.Set parts(V s, boolean lists) { V.Set r = interval(s) ? set(s) : null; return r != null ? r : bits(s, lists); }
  /** The domain of a set of functions: it has to be known. */
  private V.Set domains(V s) { if (!(s instanceof V.Known) || kind(s) != 5) throw ask("a set that TLC does not list"); V.Set r = set(s); if (r == null) throw ask("a set that TLC does not list"); return r; }
  /**
   * Whether a set has more than `n` members, or at least comes to more if equal ones count each time. For the fingerprint of a state TLC goes through a set, and so may this. But it must not count what the set is made of, as `size` does for sets of records, of tuples and of functions:
   * in [a : S \cup T], S \cup T would get a list of its own by that. If it belongs to TLC, because a constant has it as well, x' \in S \cup T would take each member only once from then on, while in TLC they still come as they were written.
   */
  static boolean more(Value v, long n) { if (bound(v) <= n) return false; if (v instanceof SetPredValue) return tlc2.value.impl.Filled.more((SetPredValue) v, n); ValueEnumeration e = ((Enumerable) v).elements(); long k = 0; while (k <= n && e.nextElement() != null) k++; return k > n; }
  /** Whether a set is empty, without a trace in it. */
  private static boolean none(Value v) { if (bound(v) == 0) return true; if (v instanceof SetEnumValue || v instanceof IntervalValue || v instanceof SubsetValue) return false; Value w = tlc2.value.impl.Filled.copy(v); return ((Enumerable) (w == null ? v : w)).elements().nextElement() == null; }
  /** Like `most`; and a filter has at most as many members as what it filters. */
  static long bound(Value v) { boolean o = filters.get()[0]; filters.get()[0] = true; try { return most(v); } finally { filters.get()[0] = o; } } private static final ThreadLocal<boolean[]> filters = ThreadLocal.withInitial(() -> new boolean[1]);
  /** At most so many members, without listing anything; too many if nobody knows. */
  private static long most(Value v) {
    if (v instanceof SetPredValue && filters.get()[0]) return most(((SetPredValue) v).inVal);
    int have = tlc2.value.impl.Filled.size(v); if (have >= 0) return have;
    final long many = 1L << 20; if (v instanceof SetEnumValue) return ((SetEnumValue) v).elems.size(); if (v instanceof IntervalValue) return Math.max(0, (long) ((IntervalValue) v).high - ((IntervalValue) v).low + 1);
    if (v instanceof SetCupValue) return Math.min(many, most(((SetCupValue) v).set1) + most(((SetCupValue) v).set2)); if (v instanceof SetDiffValue) return most(((SetDiffValue) v).set1); if (v instanceof SetCapValue) return most(((SetCapValue) v).set1);
    if (v instanceof UnionValue && ((UnionValue) v).set instanceof SetEnumValue) { long n = 0; for (Value x : ((SetEnumValue) ((UnionValue) v).set).elems.toArray()) n = Math.min(many, n + most(x)); return n; } if (v instanceof SubsetValue) { long n = most(((SubsetValue) v).set); return n > 20 ? many : 1L << n; }
    Value[] l = v instanceof SetOfTuplesValue ? ((SetOfTuplesValue) v).sets : v instanceof SetOfRcdsValue ? ((SetOfRcdsValue) v).values : null; if (l != null) { long n = 1; for (Value x : l) n = Math.min(many, n * most(x)); return n; }
    if (v instanceof SetOfFcnsValue) { long d = most(((SetOfFcnsValue) v).domain), e = most(((SetOfFcnsValue) v).range), n = 1; if (d > 20) return e < 2 ? e : many; for (long i = 0; i < d; i++) n = Math.min(many, n * e); return n; } return many;
  }
  /** Whether the one who goes through a set can stop before its last member. TLC makes the members of SUBSET S one by one then, so it is no good to list a large set for that. */
  private boolean ends; private <T> T ending(Supplier<T> s) { boolean o = ends; ends = true; try { return s.get(); } finally { ends = o; } }
  /** How TLC goes through a set in its own order. */
  private Bound through(V s0) { return through(s0, true); }
  private Bound through(V s0, boolean order) {
    V s = opened(s0);
    if (s instanceof V.Lam || kind(s) != 0 && kind(s) != 5) throw ask("a set that can't be listed", true);
    if (s instanceof V.Any) return new Places(q.listed(code, ((V.Any) s).r));
    if (s instanceof V.Few && !order) return new Slots((V.Few) s); if (s instanceof V.Few) { V[] r = {null}; if (code.attempt(() -> r[0] = inOrder((V.Few) s))) return new Slots((V.Few) r[0]); return new Places(box(s)); }
    if (s instanceof V.Set && ((V.Set) s).one != null) return new Single(((V.Set) s).one); if (s instanceof V.Set) return new Members((V.Set) s); if (s instanceof V.One) return new Single(((V.One) s).of);
    if (s instanceof V.Range) return new Numbers((V.Range) s); if (s instanceof V.Loose) return new Members(((V.Loose) s).set);
    if (s instanceof V.Known) { Value v = ((V.Known) s).v; if (v instanceof IntervalValue) return new Numbers(range(s)); return new Listed(((SetEnumValue) v).elems.toArray()); }
    if (s instanceof V.Lots && ((V.Lots) s).kind == V.Lots.SUBSETS) { V p = ((V.Lots) s).parts[0]; V.Set t = p instanceof V.Set || p instanceof V.Range ? set(p) : null; if (t != null && (t = left(t)).list.length <= 8) return new Subsets(t); }
    if (s instanceof V.Other && value(s) instanceof UserValue) throw ask("a set that can't be listed", true); V.Set[] t = {null}; if ((s instanceof V.Lots || s instanceof V.Filter) && code.attempt(() -> t[0] = bits(s))) return new Members(t[0]);
    V l = of(sieved(s) ? q.sieve(this, "list", Questions.LIST, v -> v[0], (V.Filter) s) : ends ? q.ask(this, "first", Questions.LIST, v -> { if (Questions.many(v[0])) throw ask("a large set of which few members may be needed"); return v[0]; }, s) : q.ask(this, "list", Questions.LIST, v -> v[0], s), Questions.ANY); if (l instanceof V.Any) return new Places(((V.Any) l).r);
    Value v = ((V.Known) l).v; return v instanceof IntervalValue ? new Numbers(range(l)) : new Listed(((SetEnumValue) v).elems.toArray());
  }
  /** All subsets of a small set: those of the whole list that have no member which is not there. */
  private final class Subsets extends Bound {
    final V.Set s; final Value[] list; final long[] has;
    Subsets(V.Set s) { this.s = s; list = list(new SubsetValue(new SetEnumValue(s.list.clone(), true)), true).toArray(new Value[0]); has = new long[list.length]; for (int i = 0; i < has.length; i++) for (Value x : ((SetEnumValue) list[i]).elems.toArray()) has[i] |= 1L << place(s.list, x); }
    @Override int size() { return list.length; }
    @Override V value(int i) { return known(list[i]); }
    @Override int there(int i) { return code.op(Code.EQ, code.op(Code.AND, code.constant(has[i]), code.op(Code.XOR, s.r, code.constant(-1))), code.constant(0)); }
    @Override int count() { return code.constant(list.length); }
    @Override V at(int i) { return new V.Any(q.from(code, list, i)); }
    @Override int here(int i) { int m = code.look(bits(has), i, code.constant(0)); return code.op(Code.EQ, code.op(Code.AND, m, code.op(Code.XOR, s.r, code.constant(-1))), code.constant(0)); }
  }
  private Terms.Question bits(long[] l) { return masks.computeIfAbsent(Arrays.toString(l), k -> forms.sure((v, a, b) -> l[(int) a])); }
  private final Map<String, Terms.Question> masks = new HashMap<>();
  /** One name, or the names for the parts of a tuple, with what they go through. */
  private static final class Name { final FormalParamNode[] names; final boolean split; final Bound bound; Name(FormalParamNode[] n, boolean s, Bound b) { names = n; split = s; bound = b == null ? null : b.own(); } }
  /** The sets of a quantifier. TLC works all of them out before it goes through the first one. */
  private V[] domains(OpApplNode e, Scope c, V[] s0, V[] s1) { return domains(e, c, s0, s1, Questions.ANY); }
  private V[] domains(OpApplNode e, Scope c, V[] s0, V[] s1, int want) { if (e == top && c == topIn && given != null) return given; ExprNode[] d = e.getBdedQuantBounds(); V[] r = new V[d.length]; for (int i = 0; i < r.length; i++) r[i] = opened(eval(d[i], c, s0, s1, want)); return r; }
  /**
   * The same for whoever goes through the sets: \E, \A, CHOOSE and a map take the members in their order, whether TLC has a list of them or not. So where TLC's evaluator works out such a set, it says what the members are, also for one that TLC keeps as it was written.
   */
  private V[] through(OpApplNode e, Scope c, V[] s0, V[] s1) { return domains(e, c, s0, s1, Questions.LIST); }
  private List<Name> bounds(OpApplNode e, V[] d) { return bounds(e, d, true); }
  /** `order`: whether it matters which member comes first, and that each comes once. */
  private List<Name> bounds(OpApplNode e, V[] d, boolean order) {
    FormalParamNode[][] f = e.getBdedQuantSymbolLists(); boolean[] tuple = e.isBdedQuantATuple(); List<Name> l = new ArrayList<>();
    for (int i = 0; i < f.length; i++) { Bound b = through(d[i], order); if (tuple[i]) l.add(new Name(f[i], true, b)); else for (FormalParamNode x : f[i]) l.add(new Name(new FormalParamNode[] {x}, false, b)); }
    return l;
  }
  /** The names of a quantifier over sets that do not depend on the state, with each of their values, in the order in which TLC tries them. */
  List<Scope> bindings(OpApplNode e, Scope c, V[] none) {
    List<Name> b = bounds(e, domains(e, c, none, null)); if (size(b) > 1000) throw ask("many bindings"); List<Scope> l = new ArrayList<>();
    for (Name x : b) for (int i = 0; i < x.bound.size(); i++) if (!code.is(x.bound.there(i), 1)) throw ask("a set that is not known");
    walk(b, b.size() - 1, c, code.constant(1), new Integer[b.size()], (s, in) -> l.add(s)); return l;
  }
  /** The value of something that does not depend on the state, as TLC makes it; null if it does. */
  Value value(SemanticNode e, Scope c, V[] none) { Value v = q.constant(this, e, c, none, null, Integer.MAX_VALUE, EvalControl.Clear); q.quiet.allow(Integer.MAX_VALUE); return v; }
  private Scope bind(Scope c, Name n, V a) { if (!n.split) return c.cons(n.names[0], a); V[] l = tupled(a, n.names.length); for (int j = 0; j < l.length; j++) c = c.cons(n.names[j], l[j]); return c; }
  /** The names of one bound with a member of its set: one name, or one for each part of a tuple. */
  private Scope bind(OpApplNode e, int i, Scope c, V a) { return bind(c, new Name(e.getBdedQuantSymbolLists()[i], e.isBdedQuantATuple()[i], null), a); }
  private V[] tupled(V a0, int n) {
    V a = opened(a0);
    if (a instanceof V.Any) { V[] l = new V[n]; for (int i = 0; i < n; i++) l[i] = new V.Any(q.part(code, ((V.Any) a).r, n, i)); return l; }
    V.Fcn t = tuple(a); if (t == null || t.vals.length != n) throw ask("a tuple of names"); return t.vals;
  }
  /** How many bindings there are if all sets are lists that are known; else a large number. */
  private static long size(List<Name> l) { long n = 1; for (Name x : l) { int k = x.bound.size(); if (k < 0) return Long.MAX_VALUE; n *= k; if (n > 1 << 20) return Long.MAX_VALUE; } return n; }
  private interface To { void at(Scope s, int in); /** Whether what comes behind can't change anything any more. */ default boolean over() { return false; } }
  /**
   * Goes through all bindings as TLC does: the first name fastest. Where `count` has no register for a name, each value gets code of its own; else there is a loop. `in`: whether a binding is
   * there.
   */
  private void walk(List<Name> b, int k, Scope c, int in, Integer[] count, To then) {
    if (k < 0) { then.at(c, in); return; }
    Name x = b.get(k);
    if (count[k] == null) { for (int i = 0; i < x.bound.size() && !then.over(); i++) { code.member(); int t = code.and(in, x.bound.there(i)); if (!code.is(t, 0)) walk(b, k - 1, bind(c, x, x.bound.value(i)), t, count, then); } return; }
    x.bound.start(); code.loop(count[k], i -> code.when(code.and(in, x.bound.here(i)), () -> walk(b, k - 1, bind(c, x, x.bound.at(i)), code.constant(1), count, then)));
  }
  /**
   * The same in an action. One copy for each member is the fastest, because the member is known in it. When the copies get too long, they are taken back, and one copy stands in a loop. If something in that has to know which member it is, so that
   * the code would ask in every case, there are copies after all.
   *
   * Ported from blood-tla (https://github.com/BeLazy167/blood-tla), Copyright (c) 2026 BeLazy167, MIT license, see spec/LICENSE-blood-tla: `step_bounds` and `step_loop`, from src/code.blood.
   */
  private void walk(List<Name> b, int k, Scope c, Consumer<Scope> then) {
    if (k < 0) { then.accept(c); return; } Bound x = b.get(k).bound; if (x.loops()) { round(b, k, c, then); return; } if (x.ranges() || x.size() <= (hard > 0 ? 1 : 4)) { copies(b, k, c, then, null); return; }
    if (code.attempt(() -> copies(b, k, c, then, new Copies(x.size())))) return; if (code.why != MANY) throw code.why;
    if (!code.hopeful(() -> round(b, k, c, then))) { if (code.why != Code.HOPELESS) throw code.why; copies(b, k, c, then, null); }
  }
  private void copies(List<Name> b, int k, Scope c, Consumer<Scope> then, Copies l) {
    Name x = b.get(k); int n = x.bound.size(); for (int i = 0; i < n; i++) {
      code.member(); int j = i; Runnable one = () -> way(x.bound.there(j), () -> walk(b, k - 1, bind(c, x, x.bound.value(j)), then));
      if (l == null || hard < HARD || i == n - 1) one.run(); else if (!code.attempt(l.most(i + 1), one)) throw code.why == Code.LONG ? MANY : code.why; if (l != null) l.next(i + 1);
    }
  }
  private void round(List<Name> b, int k, Scope c, Consumer<Scope> then) { Name x = b.get(k); int n = x.bound.count(); x.bound.start(); code.loop(n, i -> way(x.bound.here(i), () -> walk(b, k - 1, bind(c, x, x.bound.at(i)), then))); }
  /** The copies so far tell early when all of them would be far too long. */
  private final class Copies {
    private final long all, may; private final int from = code.size, looks = effort.left; private final boolean acts; Copies(long n) { this(n, hard > 0 ? COPIED / 8 : COPIED, true); }
    /**
     * `acts`: whether the copies stand in an action. In a condition only the instructions count that are there, and before the last way nobody asks how many expressions were looked at: the members of a set of messages can be of different kinds, so the first ones say nothing about the others, and what takes long to look at can be short in the end.
     */
    Copies(long n, long may, boolean acts) { all = n; this.may = may; this.acts = acts || hard == LAST; }
    /**
     * What the next copy may write before it is certain that `next` gives all of them up. What is tried in it and taken back counts here, too, so it may write several times as much. In the last way a place that finds no more room asks and the others go
     * on: without this, a first copy goes through all that comes behind the quantifier, and each quantifier in there does the same once more.
     */
    int most(int done) { return (int) (TIMES * Math.min(COPIED / 8, 2L * COPIED * done / all)) - (code.size - from); } private static final int TIMES = 8;
    /** Whether they were given up: each copy of a CHOOSE stands in the block of the one before, which goes on with a question then. */ boolean over;
    void next(int done) { long seen = looks - effort.left; if (done < all && (code.size - from > may || acts && (many(code.size - from, done, all, may) || seen > WORK / 8) || hard == LAST && seen / done * all > WORK / 8)) { over = true; throw MANY; } }
  }
  /** Whether the copies for all members get too long, if `done` of them have so many instructions together. */
  static boolean many(long size, int done, int all, int hard) { return many(size, done, all, (long) (hard > 0 ? COPIED / 8 : COPIED)); }
  private static boolean many(long size, int done, long all, long may) { return size / done * all > 2 * COPIED || size > may; }
  private static final Code.Ask MANY = ask("copies that get too long");
  /**
   * How often the copies for the members of a set were given up in this piece of code, by the name that goes through it, or by the expression for all names of a quantifier together; and the number of the name that has to get a loop then. The same condition stands in many places, one for each member of the sets around it, and what was
   * written there and taken back counts for none of them: so after `GIVEN` times there is a loop at once.
   */
  private final Map<Object, int[]> given_ = new IdentityHashMap<>(); private int[] given(Object o) { return given_.computeIfAbsent(o, x -> new int[2]); } private static final int GIVEN = Integer.getInteger("stla.compile.given", 2);
  /** The first name whose copies were too long, if so many bindings were written until then: all of those for the names in front of it were among them. */
  private static int far(List<Name> b, int done) { long n = 1; for (int i = 0; i < b.size(); i++) { n *= b.get(i).bound.size(); if (n > done) return i; } return b.size() - 1; }
  /** Whether there is a next state for one of the bindings: 1 or 0. By the same rule. */
  private int possible(List<Name> b, int k, Scope c, ToIntFunction<Scope> then) { return possible(b, k, c, then, hard > 0 ? COPIED / 8 : COPIED, true, -1); }
  /** `may`: instructions for the copies of all members of one set; with more, there is a loop. `acts`: see `Copies`. `far`: the name whose copies are known to be too long, or -1. */
  private int possible(List<Name> b, int k, Scope c, ToIntFunction<Scope> then, long may, boolean acts, int far) {
    if (k < 0) return then.applyAsInt(c); Bound x = b.get(k).bound; int[] r = {0};
    if (!x.loops() && k != far) {
      if (may == Long.MAX_VALUE || x.ranges() || x.size() <= (hard > 0 ? 1 : 4)) return possible(b, k, c, then, may, acts, far, null);
      int[] g = given(b.get(k).names[0]); if (acts || g[0] < GIVEN) { if (code.attempt(() -> r[0] = possible(b, k, c, then, may, acts, far, new Copies(x.size(), may, acts)))) return r[0]; if (code.why != MANY) throw code.why; g[0]++; }
    }
    int n = x.count(), found = code.cell(code.constant(0)); x.start(); code.loop(n, found, i -> code.when(x.here(i), () -> code.set(found, possible(b, k - 1, bind(c, b.get(k), x.at(i)), then, may, acts, far)))); return flag(found);
  }
  private int possible(List<Name> b, int k, Scope c, ToIntFunction<Scope> then, long may, boolean acts, int far, Copies l) { Name x = b.get(k); int r = code.constant(0); for (int i = 0; i < x.bound.size() && !code.is(r, 1); i++) { code.member(); int j = i; r = lazily(code.not(r), () -> lazily(x.bound.there(j), () -> possible(b, k - 1, bind(c, x, x.bound.value(j)), then, may, acts, far), 0), 1); if (l != null) l.next(i + 1); } return r; }
  /** A quantifier in a condition or a value: a copy for each member, and a loop only where there is no list of them. */
  private void walk(OpApplNode e, List<Name> b, Scope c, To then) { int n = b.size(); Integer[] k = new Integer[n]; for (int i = 0; i < n; i++) if (b.get(i).bound.loops()) k[i] = b.get(i).bound.count(); walk(b, n - 1, c, code.constant(1), k, then); }
  private void way(int in, Runnable r) { if (code.is(in, 1)) alone(r); else code.when(in, r); }
  /** \E x \in S : A as an action. */
  void each(OpApplNode e, Scope c, V[] s0, V[] s1, Consumer<Scope> then) { List<Name> b; try { b = bounds(e, through(e, c, s0, s1)); } catch (Code.Ask x) { code.lost(); throw x; } walk(b, b.size() - 1, c, then); }

  /**
   * \E or \A: TLC stops at the first member that decides, so what comes later can't fail. First without a branch, if that is short and nothing in it can ask.
   *
   * Ported from blood-tla (https://github.com/BeLazy167/blood-tla), Copyright (c) 2026 BeLazy167, MIT license, see spec/LICENSE-blood-tla: `quantified` from src/sets.blood, `go_walk` and `each_member` from src/code.blood.
   */
  private V any(OpApplNode e, Scope c, V[] s0, V[] s1, boolean all) {
    V k = tried(e, c, s0, s1); if (k != null) return k; V[] d = through(e, c, s0, s1);
    List<Name> b = ending(() -> bounds(e, d)); SemanticNode body = e.getArgs()[0]; int[] r = {0}; int first = all ? 1 : 0; V.Set t = bits(e, d);
    if (t != null && code.attempt(() -> { Pass p = passing(e, c, t, s0, s1, !all, false, false, FOR_ALL); if (p == null) throw BRANCH; r[0] = all ? code.not(p.some()) : p.some(); })) return new V.Bool(r[0]);
    boolean loop = b.stream().anyMatch(x -> x.bound.loops());
    // Whether one of them decides: for \A one for which it does not hold. A copy for each is the fastest, so there are loops only for sets without a list, and for those whose copies get too long. If something there has to know the member, there are copies after all.
    int[] g = given(e), n = {0};
    java.util.function.LongConsumer some = may -> { int o = possible(b, b.size() - 1, c, s -> { int y = truth(body, s, s0, s1); return all ? code.not(y) : y; }, may, false, loop || hard == LAST ? -1 : g[1]); r[0] = all ? code.not(o) : o; };
    java.util.function.Consumer<Copies> copies = l -> {
      r[0] = code.constant(first); n[0] = 0;
      walk(e, b, c, new To() {
        // A member that decides in any case: neither TLC nor the code gets to those behind it.
        @Override public boolean over() { return code.is(r[0], 1 - first); }
        @Override public void at(Scope s, int in) {
          Reg one = () -> lazily(in, () -> truth(body, s, s0, s1), first);
          if (n[0]++ == 0) r[0] = one.get(); else { int q = r[0]; r[0] = lazily(all ? q : code.not(q), one, 1 - first); } if (l != null) l.next(n[0]);
        }
      });
    };
    long m = size(b); int had = effort.left; if (!loop && hard != LAST && (m <= 4 || g[0] < GIVEN)) { if (code.attempt(() -> copies.accept(m > 4 ? new Copies(m, spread(), false) : null))) return new V.Bool(r[0]); if (code.why != MANY) throw code.why; effort.back(had); g[0]++; g[1] = far(b, n[0]); }
    if (code.hopeful(() -> some.accept(spread()))) return new V.Bool(r[0]); if (hard == LAST && (loop || code.why != Code.HOPELESS)) throw code.why; effort.back(had);
    // A loop has less to go by than a copy. So there are copies after all, however long they get, where there is a list.
    if (loop) { if (b.size() > 1 && code.hopeful(() -> some.accept(Long.MAX_VALUE))) return new V.Bool(r[0]); throw code.why; } copies.accept(null); return new V.Bool(r[0]);
  }
  private int flag(int cell) { int r = code.get(cell); code.span(r, 0, 1); return r; }
  private int open(int cell, boolean all) { return all ? flag(cell) : code.not(flag(cell)); }
  /**
   * The code of a question for a filter that TLC keeps as it was written, as {<<u, v>> \in S \X S : u * v = n}: a loop over all members of the set. TLC goes through them for the fingerprint of the state, to count them, or for a quantifier. Its evaluator takes a call for each member, and for
   * a large set and many states that is all that the run does. With `KEPT` the answer is the set as it stands in a state, with `LIST` the set with a list, else how many members there are.
   *
   * The design follows blood-tla (https://github.com/BeLazy167/blood-tla), Copyright (c) 2026 BeLazy167, MIT license, see spec/LICENSE-blood-tla: the set below is worked out once if it is known (`closed` in src/code.blood), and the filter goes through that list (`list_filter` in src/eval.blood).
   */
  void sieve(OpApplNode e, Scope c, V[] s0, V[] s1, int want) { int r = passed(e, c, s0, s1, want); result(want == Questions.KEPT ? q.filtered(code, r) : r); }
  /** The register with the list of the members, or with their number. */
  private int passed(OpApplNode e, Scope c, V[] s0, V[] s1, int want) {
    keep = false; V s = domains(e, c, s0, s1)[0]; if (!single(s)) throw ask("a set with equal members that are not the same"); SemanticNode p = e.getArgs()[0]; Bound b = through(s); boolean set = want != Questions.INT;
    Value[] l = b instanceof Listed && !(b instanceof Members) ? ((Listed) b).list : null; Shape g = l == null ? null : common(l); int all = code.cell(code.constant(set ? Questions.NIL : 0)), n = b.count(), r; b.start();
    if (!set || l == null && !(b instanceof Places)) {
      code.loop(n, i -> code.when(b.here(i), () -> { V v = l == null ? b.at(i) : member(l, g, i); code.when(truth(p, bind(e, 0, c, v), s0, s1), () -> code.set(all, set ? code.pair(code.get(all), box(v)) : code.op(Code.ADD, code.get(all), code.constant(1)))); }));
      r = set ? q.ordered(code, code.get(all)) : code.get(all);
    } else {
      // The numbers of the members that pass: 32 of them in one word, and in front of these bits where they begin.
      int bits = code.cell(code.constant(0)), last = code.op(Code.SUB, n, code.constant(1));
      code.loop(n, i -> {
        int k = code.op(Code.AND, i, code.constant(31)); code.when(b.here(i), () -> { V v = l == null ? b.at(i) : member(l, g, i); code.when(truth(p, bind(e, 0, c, v), s0, s1), () -> code.set(bits, code.op(Code.OR, code.get(bits), code.op(Code.SHL, code.constant(1), k)))); });
        code.when(code.or(code.op(Code.EQ, k, code.constant(31)), code.op(Code.EQ, i, last)), () -> { int w = code.get(bits); code.when(code.not(code.op(Code.EQ, w, code.constant(0))), () -> { code.set(all, code.pair(code.get(all), code.op(Code.OR, code.op(Code.SHL, code.op(Code.SHR, i, code.constant(5)), code.constant(32)), w))); code.set(bits, code.constant(0)); }); });
      });
      r = q.chosen(code, l == null ? ((Places) b).set : code.constant(terms.of(new SetEnumValue(l, true))), code.get(all));
    }
    return r;
  }
  /** The form that all of these values have; null if some of them need TLC's own value, or if it is long. */
  private static Shape common(Value[] l) { if (l.length == 0 || l.length > 1 << 16) return null; Shape r = null; for (Value v : l) { Shape s = Shape.of(v); r = r == null ? s : Shape.join(r, s); if (r.holds() || r.words() > 16) return null; } return r; }
  /** Whether that is a filter for certain. Over a set that has a list at times, as in {x \in IF p THEN S \X S ELSE {} : ...}, TLC makes a list at once, and that is another value. With `-terse`, TLC writes the condition of a filter, and one that is made here has none. */
  private static boolean sieved(V v) { return v instanceof V.Filter && tlc2.TLCGlobals.expand && reduced(((V.Filter) v).set) == 0; }
  /**
   * Whether TLC finds each member of a set only once, or at least always written in the same way. To list a filter, it looks at every member that it finds below, equal ones too, and the condition can fail for one and not for the other, or print something else. Here only one of them is left.
   */
  private boolean single(V s) {
    if (!open(s)) return true; if (s instanceof V.Filter) return single(((V.Filter) s).set); if (s instanceof V.Other) return onces.computeIfAbsent(value(s), Compiler::single); if (!(s instanceof V.Lots)) return false; V.Lots w = (V.Lots) s;
    switch (w.kind) { case V.Lots.CAP: case V.Lots.DIFF: return single(w.parts[0]); case V.Lots.PRODUCT: case V.Lots.RECORDS: case V.Lots.FUNCTIONS: case V.Lots.SUBSETS: for (V x : w.parts) if (!single(x)) return false; return true; default: return false; }
  }
  private final Map<Value, Boolean> onces = new IdentityHashMap<>();
  private static boolean single(Value v) {
    if (v instanceof SetPredValue) return single(((SetPredValue) v).inVal); // a list, or the set below, from which each member comes as often as from the filter
    try { if (!(v instanceof Enumerable) || Questions.loses(v)) return false; if (Questions.steady(fresh(v, true))) return true; Value[] l = take(fresh(v, true), false).toArray(new Value[0]); return !Questions.hides(l, (SetEnumValue) new SetEnumValue(l.clone(), false).normalize()); } catch (Code.Ask x) { return false; } catch (RuntimeException | StackOverflowError x) { Run.mine(x); return false; }
  }
  V filter(OpApplNode e, Scope c, V[] s0, V[] s1) {
    V k = tried(e, c, s0, s1); if (k != null) return k;
    V[] d = domains(e, c, s0, s1); V s = d[0]; if (s instanceof V.Loose) return new V.Loose(filter(e, c, s0, s1, ((V.Loose) s).set), ((V.Loose) s).from); if (open(s)) return soon(new V.Filter(e, c, s0, s1, s));
    
    if (s instanceof V.Few) { V[] r = {null}; if (code.attempt(() -> { V.Few f = (V.Few) s; int[] t = new int[f.vals.length]; for (int i = 0; i < t.length; i++) { int j = i; t[i] = lazily(there(f, i), () -> truth(e.getArgs()[0], bind(e, 0, c, f.vals[j]), s0, s1), 0); } r[0] = new V.Few(t, f.vals, runs(f), t.length); })) return r[0]; }
    SemanticNode p = e.getArgs()[0]; V.Set t = s instanceof V.Set || s instanceof V.Known || s instanceof V.Range ? set(s) : null; if (t != null) return filter(e, c, s0, s1, t);
    // Each bit stands for a member with this number, not for a place.
    // TLC keeps a filter over a set that it keeps, and looks at the members later: `Places` asks there.
    Bound b = s instanceof V.Few || s instanceof V.Any ? new Places(box(s)) : through(s); int[] r = {0};
    int[] x = {0}; Runnable loop = () -> { int n = b.count(); x[0] = code.cell(code.constant(0)); b.start(); code.loop(n, i -> code.when(b.here(i), () -> code.set(x[0], code.op(Code.OR, code.get(x[0]), code.op(Code.SHL, truth(p, bind(e, 0, c, b.at(i)), s0, s1), i))))); r[0] = code.get(x[0]); };
    return choose(code.op(Code.LT, b.count(), code.constant(64)), () -> { loop.run(); return new V.Any(q.some(code, box(s), r[0])); }, () -> {
      int l = code.cell(code.constant(Questions.NIL)), n = b.count(); b.start(); code.loop(n, i -> code.when(b.here(i), () -> { V v = b.at(i); code.when(truth(p, bind(e, 0, c, v), s0, s1), () -> code.set(l, code.pair(code.get(l), box(v)))); })); return new V.Any(q.ordered(code, code.get(l)));
    });
  }
  private V.Set filter(OpApplNode e, Scope c, V[] s0, V[] s1, V.Set t) {
    V.Set[] r = {null}; int had = effort.left; int[] g = given(e); if (t.list.length <= 4 || g[0] < GIVEN) { if (code.attempt(() -> r[0] = new V.Set(t.list, passing(e, c, t, s0, s1, true, true, false).words()))) return r[0]; if (code.why != MANY) throw code.why; effort.back(had); g[0]++; }
    int[] x = new int[t.w.length]; Members b = new Members(t); code.hopeful(() -> {
      for (int j = 0; j < x.length; j++) x[j] = code.cell(code.constant(0)); int n = b.count(); b.start();
      code.loop(n, i -> { V v = b.at(i); int in = truth(e.getArgs()[0], bind(e, 0, c, v), s0, s1); for (int j = 0; j < x.length; j++) code.set(x[j], code.op(Code.OR, code.get(x[j]), code.op(Code.SHL, code.and(in, code.op(Code.EQ, b.word, code.constant(j))), b.bit))); });
      for (int j = 0; j < x.length; j++) { x[j] = code.get(x[j]); code.span(x[j], 0, -1L >>> 64 - V.bits(t.list.length, j)); } r[0] = new V.Set(t.list, x);
    }); if (r[0] != null) return r[0]; if (hard == LAST) throw code.why; return new V.Set(t.list, passing(e, c, t, s0, s1, true, true, true).words());
  }
  /** {e : x \in S} */
  V map(OpApplNode e, Scope c, V[] s0, V[] s1, Shape g) {
    V k = tried(e, c, s0, s1); if (k != null) return k; V[] d = through(e, c, s0, s1); 
    List<Name> b = bounds(e, d, false); SemanticNode body = e.getArgs()[0]; V[] r = {null};
    V.Set t = bits(e, d); if (size(b) <= 1024 && code.attempt(() -> r[0] = image(e, b, c, body, s0, s1, t))) return r[0];
    if (size(b) <= V.Few.MOST && code.attempt(() -> r[0] = slots(b, c, body, s0, s1, g))) return r[0];
    boolean[] open = {false}; int[] x = {0};
    if (code.attempt(() -> {
      x[0] = code.cell(code.constant(Questions.NIL)); walk(e, b, c, (s, in) -> code.when(in, () -> { V v = eval(body, s, s0, s1); if (opens(v)) { open[0] = true; return; } int w = box(v); code.set(x[0], code.pair(code.get(x[0]), w)); }));
      if (open[0]) throw ask("values that TLC does not list"); x[0] = q.set(code, code.get(x[0]));
    })) return new V.Any(x[0]);
    if (open[0]) return later(e, c, s0, s1); throw code.why;
  }
  /** Something that TLC works out here, but not all that is in it: so that is done each time that somebody looks at it. */
  private V later(OpApplNode e, Scope c, V[] s0, V[] s1) { V v = new V.Open(e, c, s0, s1, control()); fine(v); return v; }
  /** The same if there are only a few values that each member can give. `t`: the set, if there is one name. */
  private V image(OpApplNode e, List<Name> b, Scope c, SemanticNode body, V[] s0, V[] s1, V.Set t) {
    List<V> v = new ArrayList<>(); List<Integer> there = new ArrayList<>(), member = new ArrayList<>(); List<Scope> names = new ArrayList<>(); List<Value> may = new ArrayList<>();
    To one = (s, in) -> {
      V[] r = {null}; int had = code.effects; List<Value> can = new ArrayList<>(); if (!code.attempt(() -> { r[0] = eval(body, s, s0, s1); if (code.effects != had) throw BRANCH; can.addAll(may(r[0])); })) {
        // First only to see which values it can have. They are worked out again behind a test that the member is there.
        r[0] = null; can.clear(); if (code.why != BRANCH) throw code.why; code.attempt(() -> { can.addAll(may(eval(body, s, s0, s1))); throw BRANCH; }); if (code.why != BRANCH) throw code.why;
      }
      for (Value x : can) if (!Shape.fits(x, x)) throw ask("a set of values that are not known"); if (may.size() > 5000) throw ask("a set of values that are not known"); may.addAll(can); v.add(r[0]); there.add(in); names.add(s);
    };
    if (t == null) walk(b, b.size() - 1, c, code.constant(1), new Integer[b.size()], one); else for (int i = 0; i < t.list.length; i++) if (can(t, i)) { member.add(i); one.at(bind(e, 0, c, known(t.list[i])), bit(t, i)); }
    Value[] all = terms.lists.from(may); if (all == null) throw ask("a set that can't be put in order");
    int[] r = none(all.length), to = new int[t == null ? 0 : t.list.length]; Arrays.fill(to, -1);
    for (int i = 0; i < v.size(); i++) {
      V x = v.get(i); int in = there.get(i);
      if (x instanceof V.Known) { int p = place(all, ((V.Known) x).v); if (p < 0) throw new IllegalStateException("a value of a map without a place"); if (t != null) to[member.get(i)] = p; else put(r, p, in); continue; }
      if (x != null) { int[] w = only(x, all); for (int j = 0; j < r.length; j++) r[j] = code.op(Code.OR, r[j], code.pick(in, w[j], code.constant(0))); continue; }
      int[] cell = new int[r.length]; for (int j = 0; j < r.length; j++) cell[j] = code.cell(code.constant(0)); Scope s = names.get(i);
      code.when(in, () -> { V y = eval(body, s, s0, s1); for (Value z : may(y)) if (place(all, z) < 0) throw ask("a value of a map without a place"); int[] w = only(y, all); for (int j = 0; j < w.length; j++) code.set(cell[j], w[j]); }); for (int j = 0; j < r.length; j++) r[j] = code.op(Code.OR, r[j], code.get(cell[j]));
    }
    if (t != null) moved(t, to, r); return new V.Set(all, r);
  }
  /** CHOOSE x \in S : p, the first one in TLC's order. */
  V first(OpApplNode e, Scope c, V[] s0, V[] s1) {
    V k = tried(e, c, s0, s1); if (k != null) return k; V[] d = through(e, c, s0, s1); 
    Bound b = ending(() -> through(d[0])); V[] r = {null}; V.Set t = bits(e, d); if (t != null && t.list.length > 0 && code.attempt(() -> { Pass p = passing(e, c, t, s0, s1, true, false, false, 4 * t.list.length + 16); if (p == null) throw BRANCH; r[0] = lowest(t.list, p.words()); })) return r[0];
    if (b.loops()) return search(e, c, b, s0, s1); if (b.size() <= 4) return first(e, c, b, 0, s0, s1, null);
    int had = effort.left; int[] g = given(e); if (g[0] < GIVEN) { Copies l = new Copies(b.size(), spread(), false); if (code.attempt(() -> { r[0] = first(e, c, b, 0, s0, s1, l); if (l.over) throw MANY; })) return r[0]; if (code.why != MANY) throw code.why; effort.back(had); g[0]++; }
    if (code.hopeful(() -> r[0] = search(e, c, b, s0, s1))) return r[0]; return first(e, c, b, 0, s0, s1, null);
  }
  private V search(OpApplNode e, Scope c, Bound b, V[] s0, V[] s1) {
    int n = b.count(), found = code.cell(code.constant(0)), x = code.cell(code.constant(0)); V[] like = {null}; b.start();
    code.loop(n, found, i -> code.when(b.here(i), () -> { V m = b.at(i); like[0] = m; if (V2.words(m) != 1) throw ask("a member with several words"); int w = V2.registers(m, new ArrayList<>()).get(0); code.when(truth(e.getArgs()[0], bind(e, 0, c, m), s0, s1), () -> { code.set(x, w); code.set(found, code.constant(1)); }); }));
    code.need(flag(found), "CHOOSE without a value"); if (like[0] == null) throw ask("CHOOSE from an empty set", true); return V2.renumber(like[0], new int[] {code.get(x)});
  }
  private V first(OpApplNode e, Scope c, Bound b, int i, V[] s0, V[] s1, Copies l) {
    if (i == b.size()) throw ask("CHOOSE without a value", true);
    code.member(); V m = b.value(i); Scope t = bind(e, 0, c, m); int in = b.there(i); if (code.is(in, 0)) return first(e, c, b, i + 1, s0, s1, l);
    int k = lazily(in, () -> truth(e.getArgs()[0], t, s0, s1), 0); if (l != null) l.next(i + 1);
    return choose(k, () -> m, () -> first(e, c, b, i + 1, s0, s1, l));
  }

  /** The set on the right of x' \in S. TLC takes its members as they come, so it has to be listed already, or TLC finds them in the same order. */
  private V ordered(SemanticNode e, Scope c, V[] s0, V[] s1, Shape g) {
    V s = toward(Shape.each(g), () -> eval(e, c, s0, s1)); if (here == null) near(s); if (!open(s) || s instanceof V.Other || s instanceof V.Lots && ((V.Lots) s).kind == V.Lots.SUBSETS && !open(((V.Lots) s).parts[0])) return s;
    return of(q.ask(this, "order", Questions.ORDER, v -> v[0], s), Questions.ANY);
  }
  /** The members of a set for x' \in S, one next state for each. */
  void elements(V s, Consumer<V> then) {
    if (s instanceof V.Other && !(value(s) instanceof Enumerable)) throw ask("a set that can't be listed", true);
    Bound b = s instanceof V.Other ? new Listed(written(value(s))) : through(s);
    if (b.size() == 1 && code.is(b.there(0), 1)) { then.accept(b.value(0)); return; }
    if (!b.loops()) { long o = copies; copies = Math.min(copies * b.size(), LOTS); for (int i = 0; i < b.size(); i++) { code.member(); V v = b.value(i); way(b.there(i), () -> then.accept(v)); } copies = o; return; }
    int n = b.count(); b.start(); code.loop(n, i -> code.when(b.here(i), () -> alone(() -> then.accept(b.at(i)))));
  }
  /** A new object for the same set, without anything that TLC may have filled in or not. */
  static Value fresh(Value v) { return fresh(v, false, null); }
  private static Value fresh(Value v, boolean loose) { return fresh(v, loose, null); }
  /** `loose`: also with a part that nobody has sorted yet, such as the set in UNION {[1..n -> S] : n \in 0..3}. It stays as it was written. */
  static Value fresh(Value v, boolean loose, java.util.function.Predicate<Value> own) {
    if (plain(v) || own != null && own.test(v)) return v;
    if (v instanceof SubsetValue && !(v instanceof KSubsetValue)) return new SubsetValue(fresh(((SubsetValue) v).set, loose, own));
    if (v instanceof UnionValue) return new UnionValue(fresh(((UnionValue) v).set, loose, own));
    if (v instanceof SetCupValue) return new SetCupValue(fresh(((SetCupValue) v).set1, loose, own), fresh(((SetCupValue) v).set2, loose, own));
    if (v instanceof SetCapValue) return new SetCapValue(fresh(((SetCapValue) v).set1, loose, own), fresh(((SetCapValue) v).set2, loose, own));
    if (v instanceof SetDiffValue) return new SetDiffValue(fresh(((SetDiffValue) v).set1, loose, own), fresh(((SetDiffValue) v).set2, loose, own));
    if (v instanceof SetOfFcnsValue) return new SetOfFcnsValue(fresh(((SetOfFcnsValue) v).domain, loose, own), fresh(((SetOfFcnsValue) v).range, loose, own));
    if (v instanceof SetOfRcdsValue) return new SetOfRcdsValue(((SetOfRcdsValue) v).names.clone(), fresh(((SetOfRcdsValue) v).values, loose, own), true);
    if (v instanceof SetOfTuplesValue) return new SetOfTuplesValue(fresh(((SetOfTuplesValue) v).sets, loose, own));
    if (v instanceof UserValue) return v;
    if (v instanceof SetEnumValue && (loose || v.isNormalized())) return new SetEnumValue(fresh(((SetEnumValue) v).elems.toArray(), loose, own), v.isNormalized());
    // A filter with a list is one for good.
    if (v instanceof SetPredValue && tlc2.value.impl.Filled.itself(v)) return v; throw ask("a set that TLC may have listed or not");
  }
  private static Value[] fresh(Value[] l, boolean loose, java.util.function.Predicate<Value> own) { Value[] r = new Value[l.length]; for (int i = 0; i < r.length; i++) r[i] = fresh(l[i], loose, own); return r; }
  /**
   * The members of a set that TLC keeps as it was written, in the order in which it takes them. Each action that goes through the same constant asks for them, also for each way of writing it, and there can be 65,536 of them: so they are kept, and the array is always the same one, which `Lists` knows by itself. What could make another list
   * of it, or another order, has to be looked at each time: whether TLC has listed or sorted something in it meanwhile.
   */
  private Value[] written(Value v) {
    Value[] l = listed.get(v); if (l != null) { if (!tlc2.value.impl.Filled.quiet(v)) throw ask("a set for which TLC lists another one"); return l; }
    l = list(v, false).toArray(new Value[0]); effort.steps(l.length); if (l.length > LISTED) listed.put(v, l); return l;
  }
  private final Map<Value, Value[]> listed = new IdentityHashMap<>();
  static List<Value> list(Value v, boolean sorted) {
    if (!plain(v)) {
      if (!tlc2.value.impl.Filled.quiet(v)) throw ask("a set for which TLC lists another one"); List<Value> l = take(fresh(v, true), sorted);
      // As TLC finds them now or after it has listed the set: that is only the same without duplicates, and in order. If there is a part that nobody has sorted yet, TLC can do that without a list of the whole: `UNION {{1, 2}, {3}}` begins with 3 then.
      if (!sorted) { inOrder(l); if (Questions.loose(v)) { Value w = fresh(v, true); w.deepNormalize(); inOrder(take(w, false)); } }
      for (Value x : l) if (!plain(x)) throw ask("a member that is not listed");
      return l;
    }
    return take(v, sorted);
  }
  private static void inOrder(List<Value> l) { for (int i = 1; i < l.size(); i++) if (!Questions.alike(l.get(i - 1), l.get(i)) || l.get(i - 1).compareTo(l.get(i)) >= 0) throw ask("a set in an order that can change"); }
  private static List<Value> take(Value v, boolean sorted) {
    List<Value> l = new ArrayList<>();
    if (v instanceof IntervalValue && many((IntervalValue) v, 1 << 16) || v instanceof SubsetValue && Shape.long_(((SubsetValue) v).set)) throw ask("a large set");
    try { ValueEnumeration n = sorted ? ((Enumerable) v).elements(Enumerable.Ordering.NORMALIZED) : ((Enumerable) v).elements(); Value x; while ((x = n.nextElement()) != null) { if (l.size() == 1 << 16) throw ask("a large set"); if (Questions.loses(x)) throw ask("a set with equal members that are not the same"); x.deepNormalize(); l.add(x); } } catch (Code.Ask e) { throw e; } catch (RuntimeException e) { throw ask("a set that can't be listed"); }
    return l;
  }

  // ---------------------------------------------------------------- functions

  V record(ExprOrOpArgNode[] args, Scope c, V[] s0, V[] s1, Shape g) {
    UniqueString[] n = new UniqueString[args.length]; V[] v = new V[args.length];
    for (int i = 0; i < n.length; i++) { ExprOrOpArgNode[] p = ((OpApplNode) args[i]).getArgs(); n[i] = ((StringValue) p[0].getToolObject(id)).getVal(); Shape x = null; if (g != null && g.kind == Shape.FCN && g.form == V.RECORD) for (int j = 0; j < g.list.length; j++) if (((StringValue) g.list[j]).val.equals(n[i])) x = g.parts[j]; v[i] = toward(x, () -> eval(p[1], c, s0, s1)); }
    Integer[] o = new Integer[n.length]; for (int i = 0; i < o.length; i++) o[i] = i;
    Arrays.sort(o, (a, b) -> n[a].compareTo(n[b]));
    Value[] d = new Value[n.length]; V[] w = new V[n.length];
    for (int i = 0; i < o.length; i++) { if (i > 0 && n[o[i]].equals(n[o[i - 1]])) throw ask("a field that comes twice", true); d[i] = new StringValue(n[o[i]]); w[i] = v[o[i]]; }
    return pack(new V.Fcn(V.RECORD, d, w));
  }
  /** TLC works out the domains. It makes a list of the values if they are all listed, and if nobody is going to apply the function; and never for one that uses itself. */
  V function(OpApplNode e, Scope c, V[] s0, V[] s1, boolean self, Shape g) {
    V.Lam f = new V.Lam(e, c, s0, s1, domains(e, c, s0, s1), self ? e.getUnbdedQuantSymbols()[0] : null); f.goal = g;
    if (keep) { made++; f.kept = true; } if (listed(f)) return all(f); if (!f.kept && !self) { boolean some = true; for (V d : f.doms) some &= reduced(d) != 0; if (some) fine(new V.Open(e, c, s0, s1, control())); } return f; // not `f`: that is the function without its values
  }
  /** Whether a value is no function that TLC keeps as it was written, or one with one argument and a domain that has a list, where nobody can see the difference, see `inside`. If one way through an expression gives such a function and another way one with a list, both count as a list. */
  private boolean counts(V v) { if (!(v instanceof V.Lam) || listed((V.Lam) v)) return true; V.Lam f = (V.Lam) v; return inside() && f.self == null && arguments(f) == 1 && (!open(f.doms[0]) || f.doms[0] instanceof V.Other && ((V.Other) f.doms[0]).v instanceof Reducible); }
  /** Whether TLC makes a list of the values at once. */
  private static boolean listed(V.Lam f) { if (f.kept || f.self != null) return false; for (V d : f.doms) if (open(d) && !(d instanceof V.Other && ((V.Other) d).v instanceof Reducible)) return false; return true; }
  /** The names inside of a function: with itself, if it uses itself. */
  private static Scope inside(V.Lam f) { return f.self == null ? f.scope : f.scope.cons(f.self, f); }
  /** The same function with a list of its values. If one of them fails the code asks, also where TLC would not notice that. */
  private V all(V.Lam f) {
    if (f.list != null && f.in == code && code.there(f.at)) return f.list; boolean k = keep; keep = false; V v; try { v = list(f); } finally { keep = k; }
    // `toTuple` goes by the arguments there: with several of them an empty function is no sequence, while <<>> is one.
    if (arguments(f) > 1 && (f.kept || f.self != null || !listed(f))) { V x = opened(v); if (x instanceof V.Known) { if (((V.Known) x).v instanceof TupleValue && ((V.Known) x).v.size() == 0 || ((V.Known) x).v instanceof FcnRcdValue && ((V.Known) x).v.size() == 0) throw ask("a function of several arguments that has none"); }
      else if (!(x instanceof V.Fcn)) { if (!Terms.READS) throw ask("a function of several arguments that may have none"); code.need(code.op(Code.LT, code.constant(0), code.parts(box(x))), "a function of several arguments that has none"); } }
    f.list = v; f.in = code; f.at = code.list; return v;
  }
  /**
   * Whether nobody can notice that TLC lists the domains of a function. For all values it counts the domains first (`FcnParams.size`), and S \cup T gets a list of its own by that. If that is a constant, x' \in S \cup T takes other members from then on. What TLC lists to go through a
   * domain is a question for `list`.
   */
  private static boolean still(V.Lam l) { for (V x : l.doms) if (open(x) && !(x instanceof V.Other && tlc2.value.impl.Filled.still(((V.Other) x).v))) return false; return true; }
  private V list(V.Lam l) {
    for (V x : l.doms) if (open(x)) { V[] r = {null}; if (l.self == null && lists && still(l) && code.attempt(() -> r[0] = written(l))) return r[0]; return new V.Any(q.ask(this, "list", Questions.ANY, v -> v[0].toFcnRcd(), l)); } if (l.self != null) return new V.Any(q.ask(this, "list", Questions.ANY, v -> v[0].toFcnRcd(), l));
    V[] r = {null}; return code.attempt(() -> r[0] = written(l)) ? r[0] : chained(l);
  }
  private V chained(V.Lam l) {
    List<Name> b = bounds(l.expr, l.doms); if (b.size() != 1) return recalled(l.expr, l.scope, l.s0, l.s1, Questions.ANY, ask("a function of several arguments"), l.expr.getBdedQuantBounds(), l.doms);
    // The members of a list come in the order of the domain. If some of them may not be there, their set is another one each time.
    Bound d = b.get(0).bound; int[] x = {0}; boolean[] open = {false}; SemanticNode body = l.expr.getArgs()[0];
    if (code.attempt(() -> {
      int n = d.count(); x[0] = code.cell(code.constant(Questions.NIL)); d.start(); code.loop(n, i -> code.when(d.here(i), () -> { V v = eval(body, bind(l.scope, b.get(0), d.at(i)), l.s0, l.s1); if (opens(v)) { open[0] = true; return; } int w = box(v); code.set(x[0], code.pair(code.get(x[0]), w)); }));
      if (open[0]) throw ask("values that TLC does not list"); x[0] = q.function(code, q.listed(code, box(l.doms[0])), code.get(x[0]));
    })) return new V.Any(x[0]);
    if (open[0]) return later(l.expr, l.scope, l.s0, l.s1); throw code.why;
  }
  /** The same with code for each value, if the domain is known and small. */
  private V written(V.Lam l) {
    OpApplNode e = l.expr; Scope c = l.scope; V[] s0 = l.s0, s1 = l.s1; FormalParamNode[][] f = e.getBdedQuantSymbolLists(); boolean[] tuple = e.isBdedQuantATuple();
    if (f.length != 1 || f[0].length != 1 || tuple[0]) {
      List<Value[]> values = new ArrayList<>(); long size = 1;
      for (int i = 0; i < f.length; i++) { if (!(l.doms[i] instanceof V.Known || l.doms[i] instanceof V.Other) || !(value(l.doms[i]) instanceof Enumerable)) throw ask("a domain that is not known"); Value[] x = list(value(l.doms[i]), true).toArray(new Value[0]); for (int j = 0; j < (tuple[i] ? 1 : f[i].length); j++) { values.add(x); size *= x.length; } }
      if (size == 0 || size > LISTED) throw ask("a function of several arguments");
      int n = values.size(); int[] at = new int[n]; TreeMap<Value, V> m = new TreeMap<>((x, y) -> x.compareTo(y));
      for (long k = 0; k < size; k++) {
        Value[] t = new Value[n]; for (int i = 0; i < n; i++) t[i] = values.get(i)[at[i]];
        Value a = n == 1 ? t[0] : new TupleValue(t); Shape g = l.goal != null && l.goal.kind == Shape.FCN && l.goal.parts.length > 0 ? l.goal.parts[0] : null; m.put(a, toward(g, () -> eval(e.getArgs()[0], bind(l, c, known(a)), s0, s1)));
        for (int i = 0; i < n; i++) { if (++at[i] < values.get(i).length) break; at[i] = 0; }
      }
      Value[] d = m.keySet().toArray(new Value[0]);
      if (!Shape.domain(d)) throw ask("a domain");
      return pack(new V.Fcn(V.FUNCTION, d, m.values().toArray(new V[0])));
    }
    if (!(l.doms[0] instanceof V.Known || l.doms[0] instanceof V.Other && value(l.doms[0]) instanceof Enumerable && most(value(l.doms[0])) <= LISTED)) throw ask("a domain that is not known");
    Value s = value(l.doms[0]); Value[] d; int form = V.FUNCTION;
    if (s instanceof IntervalValue) { IntervalValue i = (IntervalValue) s; if (many(i, LISTED)) throw ask("a large domain"); d = V2.numbers(i.low, i.size()); form = V.INTERVAL; if (d.length == 0) throw ask("an empty domain"); }
    else if (s instanceof SetEnumValue) { d = Shape.elements((SetEnumValue) s); if (d.length == 0 || d.length > LISTED || !Shape.domain(d)) throw ask("a domain"); }
    else if (l.doms[0] instanceof V.Other) { d = list(s, true).toArray(new Value[0]); if (d.length == 0 || d.length > LISTED || !Shape.domain(d)) throw ask("a domain"); }
    else throw ask("a domain");
    V[] v = new V[d.length];
    for (int i = 0; i < v.length; i++) { int j = i; v[i] = toward(l.goal != null && l.goal.kind == Shape.FCN && l.goal.parts.length == v.length ? l.goal.parts[i] : null, () -> eval(e.getArgs()[0], c.cons(f[0][0], known(d[j])), s0, s1)); }
    return pack(new V.Fcn(form, d, v));
  }
  /** The names of a function with an argument that is in its domain. */
  private Scope bind(V.Lam f, Scope c, V a) {
    FormalParamNode[][] p = f.expr.getBdedQuantSymbolLists(); boolean[] split = f.expr.isBdedQuantATuple(); int n = 0; for (int i = 0; i < p.length; i++) n += split[i] ? 1 : p[i].length;
    V[] l = n == 1 ? new V[] {a} : tupled(a, n); int k = 0;
    for (int i = 0; i < p.length; i++) if (split[i]) { V[] x = tupled(l[k++], p[i].length); for (int j = 0; j < x.length; j++) c = c.cons(p[i][j], x[j]); } else for (FormalParamNode x : p[i]) c = c.cons(x, l[k++]);
    return c;
  }
  /** One value of a function that has no list of them. TLC looks whether the arguments are in the domains, the first one first, and then works out the body. */
  private V apply(V.Lam f, V a) {
    FormalParamNode[][] p = f.expr.getBdedQuantSymbolLists(); boolean[] split = f.expr.isBdedQuantATuple(); int n = 0; for (int i = 0; i < p.length; i++) n += split[i] ? 1 : p[i].length;
    V[] l = n == 1 ? new V[] {a} : tupled(a, n); int k = 0;
    for (int i = 0; i < p.length; i++) for (int j = 0; j < (split[i] ? 1 : p[i].length); j++) code.need(member(l[k++], f.doms[i]), "an argument outside of the domain");
    Scope c = bind(f, inside(f), a); return f.self == null ? eval(f.expr.getArgs()[0], c, f.s0, f.s1) : again(f.expr, () -> eval(f.expr.getArgs()[0], c, f.s0, f.s1));
  }
  V domain(V f0) { return domain(f0, false); }
  /** `may`: a function without a list can come here, and TLC does it then. Everywhere else it has one by now, and for tests it is a mistake if it hasn't. */
  private V domain(V f0, boolean may) {
    V f = opened(f0); if (f instanceof V.Lam) { boolean odd = arguments((V.Lam) f) > 1, never = odd; for (V d : ((V.Lam) f).doms) { odd |= reduced(d) != 1; never |= reduced(d) == 0; } if (never && !may && Run.STRICT) throw new IllegalStateException("a function that TLC keeps as it was written, where nobody expects one"); if (odd) throw ask(UNSURE, true); }
    if (f instanceof V.Seq) return new V.Range(code.constant(1), seq(f).len); if (f instanceof V.Lam) return domain((V.Lam) f);
    if (f instanceof V.Any && Terms.READS) { int w = ((V.Any) f).r; code.need(code.function(w), "something that TLC has to do"); int d = code.read(w, code.constant(0), 2); if (code.known(d) == null) code.domains.put(d, w); return new V.Any(d); }
    if (f instanceof V.Any) return made("domain", Questions.ANY, v -> v[0] instanceof FunctionValue ? ((FunctionValue) v[0]).getDomain() : null, f);
    if (f instanceof V.Known) { if (!(((V.Known) f).v instanceof FunctionValue)) throw ask("no function", true); return known(((FunctionValue) ((V.Known) f).v).getDomain()); }
    return known(((FunctionValue) sample(fcn(f))).getDomain());
  }
  private V domain(V.Lam f) {
    FormalParamNode[][] p = f.expr.getBdedQuantSymbolLists(); boolean[] split = f.expr.isBdedQuantATuple(); List<V> l = new ArrayList<>();
    for (int i = 0; i < p.length; i++) for (int j = 0; j < (split[i] ? 1 : p[i].length); j++) l.add(f.doms[i]);
    return l.size() == 1 ? l.get(0) : new V.Lots(V.Lots.PRODUCT, l.toArray(new V[0]), null);
  }
  private static final Questions.Does APPLY = v -> v[0] instanceof FunctionValue ? ((FunctionValue) v[0]).apply(v[1], EvalControl.Clear) : null;
  V at(V f0, V a) {
    if (f0 instanceof V.Place && a instanceof V.Known) { V r = applied((V.Place) f0, ((V.Known) a).v); if (r != null) return r; } V f = opened(f0);
    if (f instanceof V.Lam) return apply((V.Lam) f, a);
    V x = listed(a); V[] r = {null}; if (kind(f) != 6 && !(f instanceof V.Any || f instanceof V.Open)) throw ask("not a function", kind(f) != 0);
    if (!(f instanceof V.Any || f instanceof V.Open) && code.attempt(() -> r[0] = value(f, x))) return r[0];
    if (Terms.READS && f instanceof V.Any) { int i = q.own(code, ((V.Any) f).r, x); if (i >= 0) return new V.Any(code.read(((V.Any) f).r, i, 3)); }
    if (Terms.READS && f instanceof V.Any) return new V.Any(q.at(this, ((V.Any) f).r, x, () -> box(made("at", Questions.ANY, APPLY, f, x))));
    return made("at", Questions.ANY, APPLY, f, x);
  }
  private V value(V f, V a) {
    if (a instanceof V.Place && f instanceof V.Seq) a = opened(a);
    if (f instanceof V.Seq) {
      V.Seq s = seq(f); int n = num(a);
      if (s.vals.length == 0) throw ask("an argument outside of the domain", true);
      code.need(code.and(code.op(Code.LT, code.constant(0), n), code.not(code.op(Code.LT, s.len, n))), "an argument outside of the domain");
      if (code.known(n) != null) { long i = code.known(n); if (i < 1 || i > s.vals.length) throw ask("an argument outside of the domain", true); return s.vals[(int) i - 1]; }
      V r = s.vals[s.vals.length - 1];
      for (int i = s.vals.length - 2; i >= 0; i--) { int q = code.op(Code.EQ, n, code.constant(i + 1)); r = merge(s.vals[i], r, (x, y) -> code.pick(q, x, y)); }
      return r;
    }
    V.Fcn g = fcn(f);
    if (g.dom.length == 0) throw ask("an empty function", true);
    int k = kind(a);
    // Where the arguments are of two kinds, `which` compares with each of them, and asks if that is not possible.
    boolean two = Shape.atom(g.dom[0]) == 3 && Shape.atom(g.dom[g.dom.length - 1]) != 3;
    if (!(a instanceof V.Any || a instanceof V.Place) && (k == 0 || !two && (Shape.atom(g.dom[0]) != 0 && k != Shape.atom(g.dom[0]) || Shape.atom(g.dom[0]) == 0 && k != kind(known(g.dom[0]))))) throw ask("an argument of another kind");
    if (a instanceof V.Known) { int i = place(g.dom, ((V.Known) a).v); if (i < 0) throw ask("an argument outside of the domain", true); return g.vals[i]; }
    int[] is = which(a, g.dom); int any = code.constant(0); for (int i : is) any = code.or(any, i);
    code.need(any, "an argument outside of the domain");
    return pick(g.vals, is);
  }
  /** The value whose register is 1. */
  private V pick(V[] l, int[] is) {
    // Constants are the same as a function that is known: one question for a long list.
    V r = l[is.length - 1]; for (int i = is.length - 2; i >= 0; i--) { int q = is[i]; r = merge(l[i], r, (x, y) -> code.pick(q, x, y)); } return r;
  }
  V except(OpApplNode e, Scope c, V[] s0, V[] s1, Shape g) {
    ExprOrOpArgNode[] args = e.getArgs(); V r = eval(args[0], c, s0, s1); if (r instanceof V.Lam && !listed((V.Lam) r)) return beside(e, c, s0, s1, (V.Lam) r);
    for (int i = 1; i < args.length; i++) {
      ExprOrOpArgNode[] p = ((OpApplNode) args[i]).getArgs(); SemanticNode[] path = ((OpApplNode) p[0]).getArgs();
      V[] l = new V[path.length];
      for (int j = 0; j < l.length; j++) l[j] = listed(eval(path[j], c, s0, s1));
      V f = listed(r), at = f; for (V x : l) at = select(at, x);
      Shape z = g; for (V x : l) z = part(z, x); Scope with = c.cons(EXCEPT_AT, at); V v = toward(z, () -> eval(p[1], with, s0, s1));
      r = put(f, l, 0, v);
    }
    return r;
  }
  /** The same for a function that TLC keeps without its values: it stays as it is, and beside it stands what has changed. TLC works out what is there now, also if nobody uses @, and then the new value. */
  private V beside(OpApplNode e, Scope c, V[] s0, V[] s1, V.Lam f) {
    ExprOrOpArgNode[] a = e.getArgs(), p = ((OpApplNode) a[1]).getArgs(); SemanticNode[] path = ((OpApplNode) p[0]).getArgs(); V.Open r = new V.Open(e, c, s0, s1, control());
    return a.length == 2 && path.length == 1 && code.attempt(() -> { r.at = listed(eval(path[0], c, s0, s1)); V now = at(f, r.at); r.is = eval(p[1], c.cons(EXCEPT_AT, now), s0, s1); r.of = f; }) ? r : later(e, c, s0, s1);
  }
  /** The same as `listed`, for somebody who needs all values, as = does: also if one of them has changed. */
  private V values(V v) {
    V.Open o = v instanceof V.Open ? (V.Open) v : null; V[] r = {null}; return o != null && o.of != null && code.attempt(() -> r[0] = put(all(o.of), new V[] {o.at}, 0, listed(o.is))) ? r[0] : listed(v);
  }
  /** The form of one value of a function, if that is known. */
  private Shape part(Shape g, V x) {
    if (g == null || g.kind != Shape.FCN && g.kind != Shape.SEQ || g.parts.length == 0) return null; if (g.kind == Shape.FCN && x instanceof V.Known) { int i = place(g.list, ((V.Known) x).v); if (i >= 0) return g.parts[i]; }
    for (Shape y : g.parts) if (y != g.parts[0]) return null; return g.parts[0];
  }
  /** What stands there now. TLC only warns if there is nothing, and leaves the function as it is. */
  private V select(V f0, V x) { V f = opened(f0); if (f instanceof V.Any) { int i = q.own(code, ((V.Any) f).r, x); if (i >= 0) return new V.Any(code.read(((V.Any) f).r, i, 3)); } return f instanceof V.Any ? made("select", Questions.ANY, v -> v[0].select(new Value[] {v[1]}), f, x) : at(f, x); }
  V put(V f0, V[] path, int i, V v) {
    if (i == path.length) return v; if (f0 instanceof V.Lam && !listed((V.Lam) f0)) throw ask("a function that TLC keeps without its values"); V f = opened(f0);
    if (!(f instanceof V.Any)) { V[] r = {null}; if (code.attempt(() -> r[0] = change(f, path, i, v))) return r[0]; }
    V g = i == path.length - 1 ? v : put(select(f, path[i]), path, i + 1, v);
    // TLC warns if a field has a name of another kind. Nobody knows yet whether this is the place that is meant, so then it has to do that itself.
    return made("except", Questions.ANY, l -> { if (l[0] instanceof TupleValue && !(l[1] instanceof IntValue) || l[0] instanceof RecordValue && !(l[1] instanceof StringValue)) throw ask("a field name of another kind"); return l[0].takeExcept(new ValueExcept(new Value[] {l[1]}, l[2])); }, f, path[i], g);
  }
  /** Whether all of these values certainly have the place that the rest of the path names. */
  private boolean places(V[] l, V[] path, int i) {
    if (i == path.length) return true; List<V> next = new ArrayList<>(); Value[] dom = null;
    for (V v : l) {
      if (!(v instanceof V.Fcn)) return false; V.Fcn f = (V.Fcn) v;
      if (path[i] instanceof V.Known) { int j = place(f.dom, ((V.Known) path[i]).v); if (j < 0) return false; next.add(f.vals[j]); }
      else { if (dom == null) dom = f.dom; else if (!V2.same(dom, f.dom)) return false; next.addAll(Arrays.asList(f.vals)); }
    }
    return places(next.toArray(new V[0]), path, i + 1);
  }
  private V change(V f, V[] path, int i, V v) {
    if (f instanceof V.Seq) { // `at` has looked whether the place is there
      V.Seq s = (V.Seq) f; int n = num(path[i]); V[] w = s.vals.clone(); V only = w.length > 1 && code.known(n) == null && !places(w, path, i + 1) ? put(select(f, path[i]), path, i + 1, v) : null;
      for (int j = 0; j < w.length; j++) { int k = code.op(Code.EQ, n, code.constant(j + 1)); if (!code.is(k, 0)) { V x = only != null ? only : put(w[j], path, i + 1, v), y = w[j]; if (!merges(x, y) || !zeros(x)) throw ask("a sequence of such values"); w[j] = merge(x, y, (a, b) -> code.pick(k, a, b), null, before(s, j)); } }
      return seq(s.len, w);
    }
    V.Fcn g = fcn(f); V[] w = g.vals.clone(); int[] is = which(path[i], g.dom); List<V> may = new ArrayList<>(); for (int j = 0; j < w.length; j++) if (!code.is(is[j], 0)) may.add(w[j]);
    // It is only known later which value is meant. Where the others may have no such place, as None in a function of records, that one is taken first, and only it gets what is new: TLC doesn't look at the others. Else what is new goes into each of them, which picks one field instead of all.
    V only = may.size() > 1 && !places(may.toArray(new V[0]), path, i + 1) ? put(select(f, path[i]), path, i + 1, v) : null;
    for (int j = 0; j < w.length; j++) { int k = is[j]; if (!code.is(k, 0)) w[j] = code.is(k, 1) ? put(w[j], path, i + 1, v) : merge(only != null ? only : put(w[j], path, i + 1, v), w[j], (x, y) -> code.pick(k, x, y)); }
    return pack(new V.Fcn(g.kind, g.dom, w));
  }

  // ---------------------------------------------------------------- the standard modules

  /** Whether the specification uses `TLCGet` somewhere. Then the code of actions and tests has the level of a state behind its words. */
  boolean gets;
  /**
   * TLCGet("level"): the level of the state that it is asked about, which is the present state in an action, in an action constraint and in an implied action, and the next one in a constraint and an invariant. For any other state, and for whatever else TLCGet can say, TLC has to do it. It would be 0 where TLC
   * makes the initial states, so there is no such input in code for these.
   */
  private V level(OpApplNode e, Scope c, V[] s0, V[] s1) {
    if (code.level == 0 && !roots || s0 != old && (then == null || s0 != then) || initial || e.getArgs().length != 1) return null; V a = eval(e.getArgs()[0], c, s0, s1);
    if (!(a instanceof V.Known) || !(((V.Known) a).v instanceof StringValue) || ((StringValue) ((V.Known) a).v).val != tlc2.module.TLCGetSet.LEVEL) return null; if (roots) return known(IntValue.gen(TLCState.INIT_LEVEL)); code.leveled = true; return new V.Int(s0 == old ? code.level : code.op(Code.ADD, code.level, code.constant(1)));
  }
  /** The next state, where it stands beside the present one in a test; else null. */ V[] then; /** Whether a test is about initial states. */ boolean roots;
  /**
   * `ToString` of a number, a boolean, a string or a model value. Their text is always the same, while that of anything larger shows how it was written. The string has a number in the order in which TLC makes strings, so there is only an answer if TLC has it already, as for `\o`. Null if TLC has to do it. Where it is only known later what kind of value it is, the answer says so.
   */
  private V text(MethodValue m, OpApplNode e, Scope c, V[] s0, V[] s1) {
    if (e.getArgs().length != 1 || e.getArgs()[0] instanceof OpArgNode) return null; V[] a = {null}; if (!code.attempt(() -> { a[0] = opened(eval(e.getArgs()[0], c, s0, s1)); int k = kind(a[0]); if (!(a[0] instanceof V.Any || k >= 1 && k <= 4 || Shape.model(k))) throw BRANCH; })) return null;
    return made("java " + QuietTool.method(m), Questions.ANY, v -> quiet.called(m, v), a[0]);
  }
  private V java(OpValue m, OpApplNode e, Scope c, V[] s0, V[] s1, int want) {
    if (QuietTool.gets(m)) { V l = level(e, c, s0, s1); if (l != null) return l; }
    if (QuietTool.writes(m)) { V t = text((MethodValue) m, e, c, s0, s1); if (t != null) return t; }
    if (!QuietTool.pure(m) || QuietTool.made(m)) throw ask("the method " + QuietTool.method(m), true);
    boolean end = intoForm; intoForm = false; ExprOrOpArgNode[] args = e.getArgs(); boolean ops = false; for (ExprOrOpArgNode x : args) ops |= x instanceof OpArgNode;
    if (!(m instanceof MethodValue)) { if (!QuietTool.evaluates(m) || args.length != 1) throw ask("an operator in Java"); if (fixed(args[0])) throw ask("TLCEval of something that is a constant by its text"); }
    {
      V t = tried(e, c, s0, s1); if (t != null) return t;
      V[] a = new V[args.length]; for (int i = 0; i < a.length; i++) if (!(args[i] instanceof OpArgNode)) a[i] = eval(args[i], c, s0, s1);
      if (ops) {
        V[] r = {null}; if (m instanceof MethodValue && code.attempt(() -> r[0] = steps(QuietTool.method(m), args, a, c, s0, s1))) return r[0];
        List<SemanticNode> n = new ArrayList<>(); List<V> v = new ArrayList<>(); for (int i = 0; i < a.length; i++) if (a[i] != null) { n.add(args[i]); v.add(a[i]); } return recalled(e, c, s0, s1, want, ask("an operator as an argument"), n.toArray(new SemanticNode[0]), v.toArray(new V[0]));
      }
      if (!(m instanceof MethodValue)) return evaluated(a[0], m);
      intoForm = end; return method((MethodValue) m, a, want);
    }
  }
  /**
   * Whether TLC works out the argument of TLCEval without a state, although it depends on one. TLC goes by the text there, see `QuietTool.text`, but the configuration can have put another definition in place of one that is used in it: `CONSTANT Shown <- Really` with `Shown == 0` and `Really == n`. Then TLC fails, because nobody has a value for `n`.
   */
  private boolean fixed(ExprOrOpArgNode e) { if (!QuietTool.text(e)) return false; Uses u = uses(e); if (u.strange || u.gets) return true; for (SymbolNode n : u.names.keySet()) if (n.getKind() == ASTConstants.VariableDeclKind) return true; return false; }
  /** What TLCEval makes of a value: a set gets a list of its members, also an interval, and a tuple or a record becomes a function. They are printed alike, but some errors tell what kind of value it is. */
  static Value evaluated(Value v) { if (Shape.long_(v)) throw ask("a long interval"); return v instanceof IntervalValue ? v.toSetEnum() : v instanceof TupleValue || v instanceof RecordValue ? v.toFcnRcd() : v; }
  private V evaluated(V v, OpValue m) {
    if (v instanceof V.Held) throw ask("a value that TLC does not list"); if (v instanceof V.Lam) return all((V.Lam) v); if (v instanceof V.Known) return known(evaluated(((V.Known) v).v));
    if (open(v)) return of(q.ask(this, "evaluated", Questions.LIST, l -> l[0] instanceof IntervalValue ? evaluated(l[0]) : l[0], v), Questions.ANY);
    if (v instanceof V.Place) { Value[] l = ((V.Place) v).list, r = new Value[l.length]; for (int i = 0; i < r.length; i++) r[i] = evaluated(l[i]); return column(r, ((V.Place) v).r); }
    if (v instanceof V.Fcn && ((V.Fcn) v).vals.length > 0) { V.Fcn f = (V.Fcn) v; return f.kind == V.TUPLE ? new V.Fcn(V.INTERVAL, f.dom, f.vals) : f.kind == V.RECORD ? new V.Fcn(V.FUNCTION, f.dom, f.vals) : f; }
    if (v instanceof V.Range) { V.Set s = set(v); if (s != null) return s; } return v instanceof V.Any || v instanceof V.Seq || v instanceof V.Fcn || v instanceof V.Range ? made("evaluated", Questions.ANY, l -> quiet.called(m, l), v) : v;
  }
  /** Operators in Java that apply an operator to one value after the other. The steps are the same, in the same order. */
  private V steps(String name, ExprOrOpArgNode[] args, V[] a, Scope c, V[] s0, V[] s1) {
    int i = name.lastIndexOf('.'); if (!name.startsWith("tlc2.overrides.") && !name.equals("tlc2.module.Sequences.SelectSeq")) throw ask("an operator as an argument");
    // An operator whose whole text is a number or a string is that value for TLC, `LAMBDA a, b : 1` too. The methods of these modules want an operator, so Java fails before it calls them, also where there is nothing to apply it to. SelectSeq takes any value, and only looks at it if the sequence has an element.
    if (!name.equals("tlc2.module.Sequences.SelectSeq")) for (ExprOrOpArgNode x : args) if (x instanceof OpArgNode) { Object f = lookup(((OpArgNode) x).getOp(), c); if (f instanceof Value && !(f instanceof OpValue)) throw ask("an operator that is a number or a string"); }
    switch (name.substring(i + 1)) {
      case "SelectSeq": { Bound b = row(a[0]); int x = code.cell(code.constant(Questions.NIL)); go(b, false, (in, v) -> code.when(in, () -> code.when(bool(applied(args[1], c, s0, s1, v)), () -> code.set(x, code.pair(code.get(x), box(v)))))); return new V.Any(q.tuple(code, code.get(x))); }
      case "foldSet": return fold(members(a[2]), false, a[1], (v, x) -> applied(args[0], c, s0, s1, v, x));
      case "foldFunction": case "foldSeq": return fold(members(domain(a[2], true)), false, a[1], (v, x) -> applied(args[0], c, s0, s1, at(a[2], v), x));
      case "foldFunctionOnSet": return fold(members(a[3]), false, a[1], (v, x) -> applied(args[0], c, s0, s1, at(a[2], v), x));
      case "foldLeft": return fold(row(a[2]), false, a[1], (v, x) -> applied(args[0], c, s0, s1, x, v));
      case "foldRight": return fold(row(a[1]), true, a[2], (v, x) -> applied(args[0], c, s0, s1, v, x));
      case "foldLeftDomain": return fold(places(row(a[2])), false, a[1], (v, x) -> applied(args[0], c, s0, s1, x, v));
      case "foldRightDomain": return fold(places(row(a[1])), true, a[2], (v, x) -> applied(args[0], c, s0, s1, v, x));
      case "quantify": { int x = code.cell(code.constant(0)); go(members(a[0]), false, (in, v) -> code.when(in, () -> { int k = bool(applied(args[1], c, s0, s1, v)); code.set(x, code.op(Code.ADD, code.get(x), k)); })); int r = code.get(x); code.span(r, 0, Integer.MAX_VALUE); return new V.Int(r); }
      case "selectInSeq": return place(row(a[0]), false, v -> bool(applied(args[1], c, s0, s1, v)));
      case "selectLastInSeq": return place(row(a[0]), true, v -> bool(applied(args[1], c, s0, s1, v)));
      default: throw ask("an operator as an argument");
    }
  }
  /** What an argument that is an operator makes of these values. */
  private V applied(ExprOrOpArgNode a, Scope c, V[] s0, V[] s1, V... v) {
    boolean k = keep; keep = false;
    try {
      Object f = lookup(((OpArgNode) a).getOp(), c); if (f instanceof MethodValue && QuietTool.pure(f)) return method((MethodValue) f, v, Questions.ANY); if (!(f instanceof OpDefNode)) throw ask("an operator as an argument");
      OpDefNode d = (OpDefNode) f; int op = BuiltInOPs.getOpCode(d.getName()); FormalParamNode[] p = d.getParams(); if (op != 0 || p.length != v.length) throw ask("an operator as an argument");
      Scope t = c; for (int i = 0; i < p.length; i++) t = t.cons(p[i], v[i]); Scope in = t; return loops(d) ? again(d, () -> eval(d.getBody(), in, s0, s1)) : eval(d.getBody(), in, s0, s1);
    } finally { keep = k; }
  }
  /** The members of a set that TLC has listed. */
  private Bound members(V s) { if (open(s)) throw ask("a set in an order that can change"); return through(s); }
  /** The values of a sequence. */
  private Bound row(V v0) {
    V v = opened(v0);
    if (v instanceof V.Lam) throw ask("a function that TLC keeps without its values"); if (v instanceof V.Seq || tuple(v) != null) { V.Seq s = seq(v); return new Bound() {
      @Override int size() { return s.vals.length; } @Override V value(int i) { return s.vals[i]; } @Override int there(int i) { return code.op(Code.LT, code.constant(i), s.len); } @Override int count() { return s.len; } @Override V at(int i) { return Compiler.this.at(v, new V.Int(code.op(Code.ADD, i, code.constant(1)))); } }; }
    V n = made("length", Questions.INT, l -> { Value t = l[0].toTuple(); return t == null ? null : IntValue.gen(((TupleValue) t).elems.length); }, v); int k = num(n); if (code.known(k) == null) code.span(k, 0, Integer.MAX_VALUE);
    return new Bound() { @Override int count() { return k; } @Override V at(int i) { return made("entry", Questions.ANY, l -> ((TupleValue) l[0].toTuple()).elems[((IntValue) l[1]).val - 1], v, new V.Int(code.op(Code.ADD, i, code.constant(1)))); } };
  }
  /** The numbers of its places instead of the values. */
  private Bound places(Bound b) { return new Bound() { @Override int size() { return b.size(); } @Override V value(int i) { return known(IntValue.gen(i + 1)); } @Override int there(int i) { return b.there(i); } @Override int count() { return b.count(); } @Override V at(int i) { int x = code.op(Code.ADD, i, code.constant(1)); if (code.known(x) == null) code.span(x, 1, Integer.MAX_VALUE); return new V.Int(x); } }; }
  private interface Visit { void at(int in, V v); }
  /** Goes through all values, from the last one on if `back`; that is only for sequences. */
  private void go(Bound b, boolean back, Visit f) {
    Runnable loop = () -> { int n = b.count(); b.start(); code.loop(n, i -> { int j = back ? code.op(Code.SUB, code.op(Code.SUB, n, code.constant(1)), i) : i; int in = b.here(j); f.at(in, b.at(j)); }); };
    if (b.loops()) loop.run(); else for (int j = 0; j < b.size(); j++) { int i = back ? b.size() - 1 - j : j; f.at(b.there(i), b.value(i)); }
  }
  private interface Step { V of(V v, V last); }
  private V fold(Bound b, boolean back, V base, Step f) {
    V[] r = {null}; if (!b.loops() && code.attempt(() -> { V x = base; for (int j = 0; j < b.size(); j++) { int i = back ? b.size() - 1 - j : j; V last = x; x = choose(b.there(i), () -> f.of(b.value(i), last), () -> last); } r[0] = x; })) return r[0];
    int[] x = {0}; if (kind(base) == 1 && code.attempt(() -> { x[0] = code.cell(num(base)); go(b, back, (in, v) -> code.when(in, () -> { int w = code.get(x[0]); code.span(w, Integer.MIN_VALUE, Integer.MAX_VALUE); V y = f.of(v, new V.Int(w)); if (kind(y) != 1) throw ask("another kind of value"); code.set(x[0], num(y)); })); })) { int w = code.get(x[0]); code.span(w, Integer.MIN_VALUE, Integer.MAX_VALUE); return new V.Int(w); }
    x[0] = code.cell(box(base)); go(b, back, (in, v) -> code.when(in, () -> code.set(x[0], box(f.of(v, new V.Any(code.get(x[0]))))))); return new V.Any(code.get(x[0]));
  }
  /** The first place where something holds, 0 if there is none. */
  private V place(Bound b, boolean back, java.util.function.ToIntFunction<V> f) {
    int x = code.cell(code.constant(0)), n = b.count(), k = code.cell(back ? n : code.constant(1)); go(b, back, (in, v) -> code.when(code.and(in, code.op(Code.EQ, code.get(x), code.constant(0))), () -> { code.when(f.applyAsInt(v), () -> code.set(x, code.get(k))); code.set(k, code.op(back ? Code.SUB : Code.ADD, code.get(k), code.constant(1))); }));
    int r = code.get(x); code.span(r, 0, Integer.MAX_VALUE); return new V.Int(r);
  }
  V method(MethodValue m, V[] a, int want) {
    boolean end = intoForm; intoForm = false; String n = QuietTool.method(m); V[] r = {null}; boolean any = false; if (!inside() && want != Questions.BOOL || QuietTool.folds(m) || QuietTool.finite(m)) for (V x : a) if (x instanceof V.Lam && (QuietTool.folds(m) || QuietTool.finite(m) || !listed((V.Lam) x))) throw ask("a function that TLC keeps without its values"); for (int i = 0; i < a.length; i++) { a[i] = opened(listed(a[i])); any |= a[i] instanceof V.Any || opens(a[i]); }
    boolean std = n.startsWith("tlc2.module.") && !n.startsWith("tlc2.module.Bags."), number = !any || std && (n.startsWith("tlc2.module.Naturals.") || n.startsWith("tlc2.module.Integers.")) || n.equals("tlc2.module.FiniteSets.Cardinality") && open(a[0]);
    if (std && number && code.attempt(() -> r[0] = method(n.substring(n.lastIndexOf('.') + 1), n, a))) return r[0];
    // A sequence that has all places that there can be: only a full one gets too long. If a variable gets what comes out, it needs another form then, and TLC does this one state. Anywhere else that is one question, and the code does all others.
    if (std && number && n.equals("tlc2.module.Sequences.Append") && a[0] instanceof V.Seq && ((V.Seq) a[0]).vals.length == PLACES) {
      int full = code.not(code.op(Code.LT, ((V.Seq) a[0]).len, code.constant(PLACES))); if (end && code.attempt(() -> { code.need(code.not(full), "a long sequence"); r[0] = append(seq(a[0]), a[1]); })) return r[0];
      if (!end && code.attempt(() -> r[0] = new V.Any(lazily(full, () -> box(made("java " + n, Questions.ANY, v -> quiet.called(m, v), a)), () -> box(append(seq(a[0]), a[1])))))) return r[0];
    }
    if (n.equals("tlc2.module.Sequences.Seq")) return new V.Lots(V.Lots.SEQUENCES, a, null);
    if (n.equals("tlc2.module.TLC.Assert")) { code.need(bool(a[0]), "an assertion that fails"); return known(BoolValue.ValTrue); }
    java.util.function.Supplier<V> ask = () -> n.equals("tlc2.module.FiniteSets.Cardinality") && sieved(a[0]) ? of(q.sieve(this, "java " + n, Questions.INT, v -> quiet.called(m, v), (V.Filter) a[0]), Questions.INT) : made("java " + n, want == Questions.BOOL ? want : n.equals("tlc2.module.FiniteSets.Cardinality") || n.equals("tlc2.module.Sequences.Len") ? Questions.INT : Questions.ANY, v -> quiet.called(m, v), a);
    // Most sequences are tuples, but TLC takes any function over 1..n for one, and a string, too: these are asked for as before.
    if (Terms.READS && a.length == 1 && a[0] instanceof V.Any) { int w = ((V.Any) a[0]).r; switch (n) {
      case "tlc2.module.FiniteSets.Cardinality": return new V.Int(q.count(code, q.listed(code, w)));
      case "tlc2.module.Sequences.Len": { int k = lazily(code.op(Code.EQ, code.kind(w), code.constant(Terms.TUPLE)), () -> code.parts(w), () -> num(ask.get())); if (code.known(k) == null) code.span(k, 0, Integer.MAX_VALUE); return new V.Int(k); }
      case "tlc2.module.Sequences.Head": return new V.Any(lazily(code.op(Code.LT, code.constant(0), code.op(Code.MUL, code.op(Code.EQ, code.kind(w), code.constant(Terms.TUPLE)), code.parts(w))), () -> code.read(w, code.constant(0), 3), () -> box(ask.get())));
      default: } }
    return ask.get();
  }
  /** A function over 1..n as the tuple that TLC's operators for sequences make of it before anything else. */
  private static V sequence(V v) {
    V.Fcn f = v instanceof V.Fcn ? (V.Fcn) v : v instanceof V.Known && ((V.Known) v).v instanceof FcnRcdValue ? V2.open(((V.Known) v).v) : null;
    return f == null || f.kind != V.INTERVAL && f.kind != V.FUNCTION || !V2.same(f.dom, V2.numbers(1, f.vals.length)) ? v : new V.Fcn(V.TUPLE, V2.numbers(1, f.vals.length), f.vals);
  }
  private static final Set<String> SEQUENCES = Set.of("Concat", "Len", "Head", "Tail", "Append", "SubSeq");
  /** `Append(s, x)`; nothing if it has all places that there can be, and all of them are taken. */
  private V append(V.Seq s, V x) {
    V[] w = Arrays.copyOf(s.vals, Math.min(PLACES, s.vals.length + 1)); if (!zeros(x)) throw ask("a sequence of such values"); for (V y : s.vals) if (!alike(y, x)) throw ask("a sequence of such values");
    for (int i = 0; i < w.length; i++) { int k = code.op(Code.EQ, s.len, code.constant(i)); w[i] = merge(x, i < s.vals.length ? s.vals[i] : zero(x), (p, q) -> code.pick(k, p, q), null, before(s, i)); }
    return seq(code.op(Code.ADD, s.len, code.constant(1)), w);
  }
  private V method(String op, String name, V[] given) {
    V[] a = given; if (SEQUENCES.contains(op)) { a = given.clone(); a[0] = sequence(a[0]); if (op.equals("Concat")) a[1] = sequence(a[1]); }
    boolean all = true; for (V v : a) all &= v instanceof V.Known; if (all) throw ask("a constant that can't be worked out");
    switch (op) {
      case "Plus": return tested(code.regs, code.op(Code.ADD, num(a[0]), num(a[1])));
      case "Minus": return tested(code.regs, code.op(Code.SUB, num(a[0]), num(a[1])));
      case "Times": return tested(code.regs, code.op(Code.MUL, num(a[0]), num(a[1])));
      case "Neg": return tested(code.regs, code.op(Code.SUB, code.constant(0), num(a[0])));
      case "LT": return new V.Bool(code.op(Code.LT, num(a[0]), num(a[1])));
      case "GT": return new V.Bool(code.op(Code.LT, num(a[1]), num(a[0])));
      case "LE": return new V.Bool(code.not(code.op(Code.LT, num(a[1]), num(a[0]))));
      case "GEQ": return new V.Bool(code.not(code.op(Code.LT, num(a[0]), num(a[1]))));
      case "Mod": case "Divide": return divided(name, num(a[0]), num(a[1]));
      case "Concat": if (a[0] instanceof V.Seq || a[1] instanceof V.Seq) {
        V.Seq s = seq(a[0]), t = seq(a[1]); V[] w = new V[s.vals.length + t.vals.length];
        if (w.length > 16) throw ask("a long sequence"); for (V x : s.vals) for (V y : t.vals) if (!alike(x, y) || !zeros(x) || !zeros(y)) throw ask("a sequence of such values");
        int whole = code.op(Code.ADD, s.len, t.len);
        for (int i = 0; i < w.length; i++) {
          V r = null; int j = i; Reg there = () -> code.op(Code.LT, code.constant(j), whole);
          for (int n = s.vals.length; n >= 0; n--) { V x = i < n ? s.vals[i] : i - n < t.vals.length ? t.vals[i - n] : null; if (x == null) x = zero(t.vals.length > 0 ? t.vals[0] : s.vals[0]); if (r == null) { r = x; continue; } int k = code.op(Code.EQ, s.len, code.constant(n)); r = merge(x, r, (p, q) -> code.pick(k, p, q), there, there); }
          w[i] = r;
        }
        return seq(whole, w);
      } { V.Fcn f = fcn(a[0]), g = fcn(a[1]); if (f.kind != V.TUPLE || g.kind != V.TUPLE) throw ask("a sequence"); V[] v = Arrays.copyOf(f.vals, f.vals.length + g.vals.length); System.arraycopy(g.vals, 0, v, f.vals.length, g.vals.length); return pack(new V.Fcn(V.TUPLE, V2.numbers(1, v.length), v)); }
      case "Cardinality": { if (a[0] instanceof V.Range) { V.Range r = (V.Range) a[0]; return tested(code.regs, code.pick(code.op(Code.LT, r.hi, r.lo), code.constant(0), code.op(Code.ADD, code.op(Code.SUB, r.hi, r.lo), code.constant(1)))); } if (a[0] instanceof V.One) return known(IntValue.gen(1)); if (a[0] instanceof V.Few) return new V.Int(size(inOrder((V.Few) a[0]))); V.Set s = open(a[0]) ? bits(a[0], true) : set(a[0]); if (s == null) throw ask("a set that is not known"); int n = code.constant(0); for (int w : s.w) n = code.op(Code.ADD, n, code.op(Code.COUNT, w, w)); if (code.known(n) == null) code.span(n, 0, s.list.length); return new V.Int(n); }
      case "Len": if (a[0] instanceof V.Seq) return new V.Int(seq(a[0]).len); { V.Fcn f = fcn(a[0]); if (f.kind != V.TUPLE) throw ask("a sequence"); return known(IntValue.gen(f.vals.length)); }
      case "Head": if (a[0] instanceof V.Seq) { V.Seq s = seq(a[0]); if (s.vals.length == 0) throw ask("an empty sequence", true); code.need(code.op(Code.LT, code.constant(0), s.len), "an empty sequence"); return s.vals[0]; } { V.Fcn f = fcn(a[0]); if (f.kind != V.TUPLE || f.vals.length == 0) throw ask("a sequence"); return f.vals[0]; }
      case "Tail": if (a[0] instanceof V.Seq) { V.Seq s = seq(a[0]); int n = s.vals.length; if (n == 0) throw ask("an empty sequence", true); code.need(code.op(Code.LT, code.constant(0), s.len), "an empty sequence"); V[] w = Arrays.copyOfRange(s.vals, 1, n); int l = code.op(Code.SUB, s.len, code.constant(1)); return seq(l, w); } { V.Fcn f = fcn(a[0]); if (f.kind != V.TUPLE || f.vals.length == 0) throw ask("a sequence"); return pack(new V.Fcn(V.TUPLE, V2.numbers(1, f.vals.length - 1), Arrays.copyOfRange(f.vals, 1, f.vals.length))); }
      case "Append": if (a[0] instanceof V.Seq) { V.Seq s = seq(a[0]); if (s.vals.length == PLACES) throw ask("a long sequence"); return append(s, a[1]);
      } { V.Fcn f = fcn(a[0]); if (f.kind != V.TUPLE) throw ask("a sequence"); V[] v = Arrays.copyOf(f.vals, f.vals.length + 1); v[v.length - 1] = a[1]; return pack(new V.Fcn(V.TUPLE, V2.numbers(1, v.length), v)); }
      case "DotDot": return new V.Range(num(a[0]), num(a[1]));
      case "SubSeq": {
        V.Seq s = seq(a[0]); int m = num(a[1]), n = num(a[2]), none = code.op(Code.LT, n, m);
        for (V x : s.vals) for (V y : s.vals) if (!alike(x, y) || !zeros(x)) throw ask("a sequence of such values");
        code.need(code.or(none, code.and(code.op(Code.LT, code.constant(0), m), code.not(code.op(Code.LT, s.len, n)))), "a part outside of the sequence");
        int len = code.pick(none, code.constant(0), code.op(Code.ADD, code.op(Code.SUB, n, m), code.constant(1))); V[] w = new V[s.vals.length];
        // It is not longer than the sequence only because of the test in front. `Cardinality(m..n)` is the same number, and stands where nobody has made that test. So the length has a register that nobody else gets.
        len = code.own(len); int size = len;
        for (int i = 0; i < w.length; i++) {
          V r = zero(s.vals[i]); int used = code.op(Code.LT, code.constant(i), size);
          for (int j = 0; i + j < w.length; j++) { int k = code.and(used, code.op(Code.EQ, m, code.constant(j + 1))); r = merge(s.vals[i + j], r, (p, q) -> code.pick(k, p, q), null, () -> used); }
          w[i] = r;
        }
        return seq(len, w);
      }
      default: throw ask("the method " + name);
    }
  }
  /**
   * `%` and `\div`: for a known divisor by a few instructions, for few numbers by a table of all results, as TLC's operator gives them, else by a division. A pair for which TLC fails asks. The two modules do not round alike: (0 - 1) \div 3 is 0 in Naturals and -1 in Integers.
   *
   * Ported from blood-tla (https://github.com/BeLazy167/blood-tla), Copyright (c) 2026 BeLazy167, MIT license, see spec/LICENSE-blood-tla: `divided` and `tabled`, from src/code.blood.
   */
  private V divided(String name, int a, int b) {
    boolean rest = name.endsWith(".Mod"), zero = name.equals("tlc2.module.Naturals.Divide"); long[] s = code.span(a), t = code.span(b); int none = code.constant(0); if (t == null || t[1] < 1) throw ask("a divisor");
    if (t[0] == t[1]) {
      long k = t[0], low = s == null ? Integer.MIN_VALUE : Math.max(s[0], Integer.MIN_VALUE), high = s == null ? Integer.MAX_VALUE : Math.min(s[1], Integer.MAX_VALUE); if (low >= 0 && high < k) return rest ? new V.Int(a) : new V.Int(none); int by = code.constant(k), r;
      if (rest && (k & k - 1) == 0) return new V.Int(code.op(Code.AND, a, code.constant(k - 1))); if (rest && low >= 0 && high < 2 * k) { r = code.pick(code.op(Code.LT, a, by), a, code.op(Code.SUB, a, by)); if (code.known(r) == null) code.span(r, 0, k - 1); return new V.Int(r); }
      // A number from 0 to 2^31 times this one, without its lower bits, is the quotient. For one below 0 the same is done with -1 - a, and -1 - q is then the quotient rounded down.
      int far = 95 - Long.numberOfLeadingZeros(k), below = low < 0 ? code.op(Code.SUB, none, code.op(Code.LT, a, none)) : none, q = code.op(Code.XOR, code.op(Code.SHR, code.op(Code.MUL, code.op(Code.XOR, a, below), code.constant((1L << far) / k + 1)), code.constant(far)), below);
      if (code.known(q) == null) code.span(q, Math.floorDiv(low, k), Math.floorDiv(high, k)); if (rest) { r = code.op(Code.SUB, a, code.op(Code.MUL, q, by)); if (code.known(r) == null) code.span(r, 0, k - 1); return new V.Int(r); }
      if (zero && low < 0) q = code.pick(code.and(code.op(Code.LT, a, none), code.op(Code.LT, code.constant(-k), a)), none, q); return new V.Int(q);
    }
    if (s == null || s[1] - s[0] >= PAIRS || t[1] - t[0] >= PAIRS || (s[1] - s[0] + 1) * (t[1] - t[0] + 1) > PAIRS) return quotient(rest, zero, a, b);
    int columns = (int) (t[1] - t[0] + 1), n = (int) (s[1] - s[0] + 1) * columns; long[] results = new long[n], good = new long[n]; long some = 0; boolean any = false, all = true;
    for (int i = 0; i < n; i++) try { results[i] = quotient(name, (int) (s[0] + i / columns), (int) (t[0] + i % columns)); good[i] = 1; some = results[i]; any = true; } catch (EvalException e) { all = false; }
    if (!any) throw ask("a divisor", true); for (int i = 0; i < n; i++) if (good[i] == 0) results[i] = some; // nobody looks at that
    int at = code.op(Code.ADD, code.op(Code.MUL, code.op(Code.SUB, a, code.constant(s[0])), code.constant(columns)), code.op(Code.SUB, b, code.constant(t[0]))); if (!all) code.need(code.table(good, at), "a divisor"); return new V.Int(code.table(results, at));
  }
  /**
   * The same with an instruction of the processor. That one ends the program if it divides by 0, so the code asks first if the divisor can be below 1: for `%` that is an error in TLC, and `\div` rounds in another way. Behind that test the divisor has a register
   * of its own, because what is known there about it is not true in other places (`Code.own`).
   */
  private V quotient(boolean rest, boolean zero, int a, int b) {
    int none = code.constant(0); long[] t = code.span(b); if (t[0] < 1) { code.need(code.op(Code.LT, none, b), "a divisor below 1"); b = code.own(b); code.span(b, 1, t[1]); t = code.span(b); }
    long[] s = code.span(a); long low = s == null ? Integer.MIN_VALUE : Math.max(s[0], Integer.MIN_VALUE), high = s == null ? Integer.MAX_VALUE : Math.min(s[1], Integer.MAX_VALUE); int r;
    if (rest && low >= 0) { r = code.op(Code.REM, a, b); if (code.known(r) == null) code.span(r, 0, Math.min(high, t[1] - 1)); return new V.Int(r); }
    // For a number below 0 the same is done with -1 - a, and -1 - q is then the quotient rounded down.
    int below = low < 0 ? code.op(Code.SUB, none, code.op(Code.LT, a, none)) : none, q = code.op(Code.XOR, code.op(Code.DIV, code.op(Code.XOR, a, below), b), below);
    if (code.known(q) == null) code.span(q, low < 0 ? Math.floorDiv(low, t[0]) : low / t[1], high < 0 ? Math.floorDiv(high, t[1]) : high / t[0]);
    if (rest) { r = code.op(Code.SUB, a, code.op(Code.MUL, q, b)); if (code.known(r) == null) code.span(r, 0, t[1] - 1); return new V.Int(r); }
    if (zero && low < 0) q = code.pick(code.and(code.op(Code.LT, a, none), code.op(Code.LT, code.op(Code.SUB, none, b), a)), none, q); return new V.Int(q);
  }
  /** Numbers that both together may have, for a table. */ private static final int PAIRS = 512;
  /** What TLC's operator says. */
  private static int quotient(String name, int x, int y) {
    IntValue a = IntValue.gen(x), b = IntValue.gen(y); switch (name) { case "tlc2.module.Naturals.Divide": return tlc2.module.Naturals.Divide(a, b).val; case "tlc2.module.Integers.Divide": return tlc2.module.Integers.Divide(a, b).val; case "tlc2.module.Naturals.Mod": return tlc2.module.Naturals.Mod(a, b).val; case "tlc2.module.Integers.Mod": return tlc2.module.Integers.Mod(a, b).val; default: throw ask("another division"); }
  }
  /** A number of 32 bits; a larger one is an error in TLC. `had`: how many registers there were before it was worked out. */
  V tested(int had, int r) {
    Long k = code.known(r); if (k != null) { if (k != (int) (long) k) throw ask("an overflow", true); return new V.Int(r); } long[] s = code.span(r); if (s != null && s[0] >= Integer.MIN_VALUE && s[1] <= Integer.MAX_VALUE) return new V.Int(r);
    int ok = code.op(Code.EQ, code.op(Code.SHR, code.op(Code.ADD, r, code.constant(1L << 31)), code.constant(32)), code.constant(0)); code.need(ok, "an overflow");
    // If it was only worked out now, the test stands directly behind it, and nobody finds the register again without having passed it. Else it can stand further out, where nobody has made the test.
    if (r >= had) code.tested(r); else r = code.own(r); return new V.Int(r);
  }
}
