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
    Scope(SymbolNode name, Object value, Scope next) { this.name = name; this.value = value; this.next = next; }
    Scope cons(SymbolNode n, Object v) { return new Scope(n, v, this); }
    Object lookup(SymbolNode n) { for (Scope s = this; s != Empty; s = s.next) if (s.name == n) return s.value; return null; }
    /** The same, but not beyond the innermost ENABLED, which stands in the list without a name. */
    Object near(SymbolNode n) { for (Scope s = this; s != Empty && s.name != null; s = s.next) if (s.name == n) return s.value; return null; }
  }
  /** An argument or definition that TLC works out when it is needed. */
  static final class Lazy {
    final SemanticNode expr; final Scope scope; Lazy(SemanticNode e, Scope s, boolean keeps) { expr = e; scope = s; this.keeps = keeps; }
    /** Whether TLC keeps its value for the next one who asks: that of an argument of an operator. A name of a LET has no `LazyValue` in an action, and what an instance puts in place of a name is not kept. See `use`. */
    final boolean keeps; private boolean asked, walked; private byte several;
    /** The value that it had last, and where that is there: in the code `in`, in what is written into `list`, for the states `s0` and `s1`. */
    private V value; private Code in; private int list; private V[] s0, s1;
    /** Whether it looks at the next state, if somebody has asked already. `kept`: TLC has applied a function that is made here, and keeps it without a list of its values. */
    private Boolean steps; boolean kept;
    /** What it needs, and whether all of that was known when somebody asked last, for these states. */
    private Needs needs; private byte makes; private boolean fixed; private V[] f0, f1; private int fat;
  }
  /** The names that an expression needs: those that are bound where it stands, and variables; and in which states. */
  static final class Needs { Scope[] bound; int[] at; SymbolNode[] vars; int[] in; }
  /** What is left of the conjunction: TLC's list of actions. */
  static final class Rest { final SemanticNode pred; final Scope scope; final Rest next; final int kind; Rest(SemanticNode p, Scope s, Rest n, int k) { pred = p; scope = s; next = n; kind = k; } }
  static final int PRED = 0, UNCHANGED = 1, CHANGED = 2;

  final Tool tool; final QuietTool quiet; final int id; final Terms terms; final Forms forms; final Questions q;
  /** Steps that constants may take for one piece of code, and one of them. More is left for the time when it is needed. */
  int steps; static final int STEPS = (int) Math.min(300000, Runtime.getRuntime().maxMemory() / 500);
  Code code;
  V[] old;
  /** The forms of the variables in a row. */
  Shape[] shapes;
  int deep;
  /** How many expressions may be looked at for one piece of code: something that uses itself can go on for ever without writing anything. */
  int work; private static final int WORK = 300000;
  /** Names that the code compares with. */
  private final Kept kept;
  private final Map<LazyValue, Lazy> lazies = new IdentityHashMap<>();
  /**
   * TLC's EvalControl.KeepLazy: while the function of f[x] is worked out, a function that is made anywhere in there is not listed, so what fails for other arguments does not come. It stays like that
   * also in a state, where some errors tell what kind of value it is. `made`: how many functions were made that way.
   */
  private boolean keep; private int made;
  /** What is known from the last time. */
  Notes notes = new Notes();
  /** Whether this is a constraint, an implied action or an invariant: its only result is true or false. */
  boolean test;
  /** How far the code writes things out: 0 as usual, and less with each try that got too long. */
  static final int HARD = 2; private int hard; /** What the code of one action may take then. */ static final int ROOM = 60000;
  /** Instructions that all cases of a quantifier may take; else it becomes a loop. */
  private int most(boolean action) { return hard == 0 ? action ? 20000 : 4000 : hard == 1 ? action ? 2000 : 400 : 40; }
  Compiler(Tool tool, Kept kept, Terms terms, Forms forms) {
    this.tool = tool; this.kept = kept; this.terms = terms; this.forms = forms; this.quiet = new QuietTool(tool); this.id = tool.getId(); q = new Questions(terms, quiet, kept);
    // Whether operators in Java go through sets as TLC holds them has to be known before the first question.
    try {
      for (Action a : tool.getActions()) reaches(a); for (Action a : tool.getInvariants()) reaches(a); for (Action a : tool.getImpliedActions()) reaches(a);
      for (ExprNode e : tool.getModelConstraints()) uses(e); for (ExprNode e : tool.getActionConstraints()) uses(e);
    } catch (RuntimeException | StackOverflowError e) { Run.mine(e); q.folds = true; }
  }
  private void reaches(Action a) { uses(a.pred); for (Context c = a.con; !c.isEmpty(); c = c.next()) if (c.getValue() instanceof LazyValue) uses(((LazyValue) c.getValue()).expr); else if (QuietTool.folds(c.getValue())) q.folds = true; }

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
    use(z, false);
    if (s1 != null && !steps(z)) s1 = null;
    if (z.value != null && z.in == code && z.s0 == s0 && z.s1 == s1 && code.there(z.list)) return z.value;
    boolean k = keep; keep |= z.kept; int m = made; V r; try { r = eval(z.expr, z.scope, s0, s1, want); if (keep && made != m) z.kept = true; } finally { keep = k; }
    // Also a value that is known only counts from here on. What it was made of can have been worked out here for the first time, with a test that TLC fails at: elsewhere, somebody has to make that test, too.
    z.value = r; z.in = code; z.s0 = s0; z.s1 = s1; z.list = code.list; return r;
  }

  /** The value of a name if it has been worked out before this place, and TLC would list it; else null. */
  V have(Lazy z, V[] s0, V[] s1) { if (s1 != null && !steps(z)) s1 = null; return z.value != null && !z.kept && z.in == code && z.s0 == s0 && z.s1 == s1 && code.there(z.list) && plain(z.value) ? z.value : null; }

  // ---------------------------------------------------------------- what an expression reads

  /** In which state a name is looked at: the one in which the expression stands, the next one, or none that is known here. */
  static final int NOW = 1, THEN = 2, NONE = 4;
  /** The names that an expression needs from outside, with all that they stand for in TLC, and in which states. */
  static final class Uses {
    final Map<SymbolNode, Integer> names = new LinkedHashMap<>(); boolean strange; /** Whether a function is made in it. */ boolean makes;
    boolean put(SymbolNode n, int at) { Integer o = names.get(n); if (o != null && (o | at) == o) return false; names.put(n, o == null ? at : o | at); return true; }
    void add(Uses u, int at) { strange |= u.strange; makes |= u.makes; for (Map.Entry<SymbolNode, Integer> x : u.names.entrySet()) put(x.getKey(), in(at, x.getValue())); }
    boolean same(Uses u) { return strange == u.strange && makes == u.makes && names.equals(u.names); }
  }
  /** Where something is looked at that stands in an expression which is looked at in `at`. */
  static int in(int at, int b) { return ((at & NOW) != 0 ? b : 0) | ((at & THEN) != 0 ? ((b & NOW) != 0 ? THEN : 0) | ((b & ~NOW) != 0 ? NONE : 0) : 0) | ((at & NONE) != 0 ? NONE : 0); }
  static boolean add(Map<SymbolNode, Integer> need, Uses u, int at) {
    if (u.strange) throw ask("something that TLC has to do", true); boolean more = false;
    for (Map.Entry<SymbolNode, Integer> x : u.names.entrySet()) { int b = in(at, x.getValue()); Integer o = need.get(x.getKey()); if (o == null || (o | b) != o) { need.put(x.getKey(), o == null ? b : o | b); more = true; } }
    return more;
  }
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
  private void argument(ExprOrOpArgNode a, int at, Uses u) { if (at == 0) return; if (a instanceof OpArgNode) name(((OpArgNode) a).getOp(), null, at, u); else { Uses n = new Uses(); look(a, NOW, n); u.add(n, at); } }
  /** A name with its arguments; null if it is only passed on. Answers which operator of TLA+ it is, or 0. */
  private int name(SymbolNode n, ExprOrOpArgNode[] args, int at, Uses u) {
    u.put(n, at); if (n.getKind() == ASTConstants.VariableDeclKind) return 0;
    Object v = tool.lookup(n, Context.Empty, false);
    if (v instanceof LazyValue) { u.strange = true; return 0; }
    if (v instanceof OpDefNode) {
      OpDefNode d = (OpDefNode) v; int op = BuiltInOPs.getOpCode(d.getName()); if (op != 0) return op;
      Uses b = body(d.getBody()); u.strange |= b.strange; u.makes |= b.makes; FormalParamNode[] p = d.getParams();
      for (Map.Entry<SymbolNode, Integer> x : new ArrayList<>(b.names.entrySet())) { int i = 0; while (i < p.length && p[i] != x.getKey()) i++; if (i == p.length) u.put(x.getKey(), in(at, x.getValue())); else if (args != null) argument(args[i], in(at, x.getValue()), u); }
      return 0;
    }
    if (QuietTool.folds(v)) q.folds = true;
    // An operator that is bound to a name can look at its arguments in both states.
    if (args != null) for (ExprOrOpArgNode a : args) argument(a, v == n ? in(at, NOW | THEN) : at, u);
    return 0;
  }
  private void look(OpApplNode a, int at, Uses u) {
    ExprOrOpArgNode[] args = a.getArgs(); int op = BuiltInOPs.getOpCode(a.getOperator().getName()); if (op == 0) { op = name(a.getOperator(), args, at, u); if (op == 0) return; }
    switch (op) {
      case OPCODE_prime: look(args[0], in(at, THEN), u); return;
      case OPCODE_unchanged: look(args[0], in(at, NOW | THEN), u); return;
      case OPCODE_sa: case OPCODE_aa: look(args[0], at, u); look(args[1], in(at, NOW | THEN), u); return;
      case OPCODE_enabled: { Uses n = new Uses(); look(args[0], NOW, n); u.strange |= n.strange; u.makes |= n.makes; for (Map.Entry<SymbolNode, Integer> x : n.names.entrySet()) u.put(x.getKey(), ((x.getValue() & NOW) != 0 ? at : 0) | ((x.getValue() & ~NOW) != 0 ? NONE : 0)); return; }
      case OPCODE_exc: {
        look(args[0], at, u);
        for (int i = 1; i < args.length; i++) { ExprOrOpArgNode[] p = ((OpApplNode) args[i]).getArgs(); look(p[0], at, u); Uses n = new Uses(); look(p[1], NOW, n); n.names.remove(EXCEPT_AT); u.add(n, at); }
        return;
      }
      case OPCODE_cdot: u.strange = true; return;
      default: {
        if (op > OPCODE_cdot) { u.strange = true; return; } u.makes |= op == OPCODE_fc || op == OPCODE_nrfs || op == OPCODE_rfs;
        ExprNode[] b = a.getBdedQuantBounds(); if (b == null && a.getUnbdedQuantSymbols() == null) { for (ExprOrOpArgNode x : args) look(x, at, u); return; }
        if (b != null) for (ExprNode x : b) look(x, at, u);
        Uses n = new Uses(); for (ExprOrOpArgNode x : args) look(x, NOW, n);
        if (a.getBdedQuantSymbolLists() != null) for (FormalParamNode[] l : a.getBdedQuantSymbolLists()) for (FormalParamNode x : l) n.names.remove(x);
        if (a.getUnbdedQuantSymbols() != null) for (FormalParamNode x : a.getUnbdedQuantSymbols()) n.names.remove(x);
        u.add(n, at);
      }
    }
  }
  Needs needs(Uses u, Scope c) {
    Map<SymbolNode, Integer> need = new LinkedHashMap<>(); add(need, u, NOW); List<Scope> l = new ArrayList<>();
    // What an operator that is bound to a name needs, comes from the same place.
    for (boolean more = true; more; ) {
      more = false; l.clear();
      scope: for (Scope s = c; s != Scope.Empty; s = s.next) { Integer m = need.get(s.name); if (m == null) continue; for (Scope x : l) if (x.name == s.name) continue scope; l.add(s); if (s.value instanceof OpDefNode && s.value != s.name) more |= add(need, uses((OpDefNode) s.value), m); }
    }
    Needs n = new Needs(); n.bound = l.toArray(new Scope[0]); n.at = new int[n.bound.length]; for (int i = 0; i < n.at.length; i++) n.at[i] = need.get(n.bound[i].name);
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
  boolean fixed(SemanticNode e, Scope c, V[] s0, V[] s1) { return fixed(uses(e), c, s0, s1, NOW); }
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
    if (v instanceof V.Known || v instanceof V.Other) return true; if (v instanceof V.Any) return fixed(((V.Any) v).r); if (v instanceof V.Int) return fixed(((V.Int) v).r); if (v instanceof V.Bool) return fixed(((V.Bool) v).r); if (v instanceof V.Str) return fixed(((V.Str) v).r); if (v instanceof V.Mod) return fixed(((V.Mod) v).r);
    if (v instanceof V.Fcn) return fixed(((V.Fcn) v).vals); if (v instanceof V.Seq) return fixed(((V.Seq) v).len) && fixed(((V.Seq) v).vals); if (v instanceof V.Range) return fixed(((V.Range) v).lo) && fixed(((V.Range) v).hi); if (v instanceof V.One) return fixed(((V.One) v).of); if (v instanceof V.Lots) return fixed(((V.Lots) v).parts);
    if (v instanceof V.Set) { for (int r : ((V.Set) v).w) if (!fixed(r)) return false; return true; }
    if (v instanceof V.Lam) return fixed(((V.Lam) v).expr, ((V.Lam) v).scope, ((V.Lam) v).s0, ((V.Lam) v).s1); if (v instanceof V.Filter) return fixed(((V.Filter) v).expr, ((V.Filter) v).scope, ((V.Filter) v).s0, ((V.Filter) v).s1); if (v instanceof V.Open) return fixed(((V.Open) v).expr, ((V.Open) v).scope, ((V.Open) v).s0, ((V.Open) v).s1);
    return false;
  }
  /** Whether something can look at the next state. */
  private boolean steps(Lazy z) { if (z.steps == null) { z.steps = true; z.steps = steps(z.expr, z.scope); } return z.steps; }
  private boolean steps(SemanticNode e, Scope c) {
    Uses u = uses(e); if (u.strange) return true;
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
    for (Context k = all[i].con; !k.isEmpty(); k = k.next()) if (k.getValue() instanceof LazyValue && single((LazyValue) k.getValue(), s0)) {
      for (int j = 0; j < all.length; j++) if (j != i) for (Context m = all[j].con; !m.isEmpty(); m = m.next()) if (m.getValue() == k.getValue()) return true;
    }
    return false;
  }
  private final Map<LazyValue, Boolean> singles = new IdentityHashMap<>();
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
  Scope scope(Context c) {
    List<Context> l = new ArrayList<>();
    for (; !c.isEmpty(); c = c.next()) l.add(c);
    Scope s = Scope.Empty;
    for (int i = l.size() - 1; i >= 0; i--) {
      SymbolNode n = l.get(i).getName(); Object v = l.get(i).getValue();
      if (n == null) throw ask("a branch of a context", true);
      if (v instanceof LazyValue) { LazyValue z = (LazyValue) v; Lazy y = lazies.get(z); if (y == null) lazies.put(z, y = new Lazy(z.expr, scope(z.con), true)); s = s.cons(n, y); }
      else if (v instanceof Value && !(v instanceof OpValue)) s = s.cons(n, plain((Value) v) ? new V.Known((Value) v) : new V.Other(fresh((Value) v), null));
      else s = s.cons(n, v);
    }
    return s;
  }
  Object argument(ExprOrOpArgNode e, Scope c, boolean keeps) { return e instanceof ExprNode ? new Lazy(e, c, keeps) : lookup(((OpArgNode) e).getOp(), c); }
  Scope call(OpDefNode d, ExprOrOpArgNode[] args, Scope c) {
    FormalParamNode[] f = d.getParams();
    Scope r = c;
    for (int i = 0; i < args.length; i++) r = r.cons(f[i], argument(args[i], c, true));
    return r;
  }
  Scope subst(Subst[] l, Scope c) { Scope r = c; for (Subst s : l) r = r.cons(s.getOp(), argument(s.getExpr(), c, false)); return r; }
  Scope lets(LetInNode e, Scope c) { Scope r = c; for (OpDefNode d : e.getLets()) if (d.getArity() == 0) r = r.cons(d, new Lazy(d.getBody(), r, false)); return r; }

  // ---------------------------------------------------------------- next states

  void next(SemanticNode pred, Rest rest, Scope c, V[] now) {
    if (++deep > 400) throw ask("too deep");
    try {
      switch (pred.getKind()) {
        case ASTConstants.OpApplKind: appl((OpApplNode) pred, rest, c, now); return;
        case ASTConstants.LetInKind: next(((LetInNode) pred).getBody(), rest, lets((LetInNode) pred, c), now); return;
        case ASTConstants.SubstInKind: next(((SubstInNode) pred).getBody(), rest, subst(((SubstInNode) pred).getSubsts(), c), now); return;
        case ASTConstants.LabelKind: next(((LabelNode) pred).getBody(), rest, c, now); return;
        default: throw ask("a next state of kind " + pred.getKind(), true);
      }
    } finally { deep--; }
  }
  /** The rest if this condition holds. */
  private void given(SemanticNode e, Rest rest, Scope c, V[] now) { int k = truth(e, c, old, now); code.when(k, () -> go(rest, now)); }
  void go(Rest rest, V[] now) {
    if (rest == null) { emit(now); return; }
    boolean all = true;
    for (V v : now) all &= v != null;
    if (rest.kind == UNCHANGED) { unchanged(rest.pred, rest.next, rest.scope, now); return; }
    if (rest.kind == CHANGED) { V a = eval(rest.pred, rest.scope, old, now), b = eval(rest.pred, rest.scope, now, null); code.when(code.not(equal(a, b)), () -> go(rest.next, now)); return; }
    if (all && TLCGlobals_warn()) { given(rest.pred, rest.next, rest.scope, now); return; }
    next(rest.pred, rest.next, rest.scope, now);
  }
  private void emit(V[] now) {
    for (V v : now) if (v == null) throw ask("a variable without a value", true);
    V[] s = now.clone(); for (int i = 0; i < s.length; i++) { if (!plain(s[i])) throw ask("a value that TLC does not list", true); if (s[i] != old[i] && shapes != null) s[i] = fit(s[i], shapes[i]); }
    Code.Ins i = new Code.Ins(Code.EMIT, 0, 0, 0, 0, 0); i.state = s; if (keys != null) i.key = keys.of(this, s); code.add(i);
  }
  /** What TLC takes the fingerprint of, where that is not the state; null if it is. */
  Keys keys;
  /** The word of the view of a state. TLC has sorted all values by then. */
  int view(SemanticNode e, V[] s) { return box(eval(e, Scope.Empty, s, null)); }
  /** A value in the form that the state has for it, if that has numbers for some values or if this has any. */
  V fit(V v, Shape s) {
    if (v instanceof V.One && s.kind == Shape.SET) { int p = q.index(code, s.list, box(((V.One) v).of)); code.need(code.not(code.op(Code.LT, p, code.constant(0))), NEW); return with(new V.Set(s.list, none(s.list.length)), p, true); }
    if (v instanceof V.One && s.kind != Shape.ANY) v = new V.Any(box(v));
    if (s.kind == Shape.HELD || v instanceof V.Held) return one(v) ? new V.Any(box(v)) : v;
    if (v instanceof V.Set && s.kind == Shape.SET) return ((V.Set) v).w.length == 1 && s.words() == 1 ? v : spread((V.Set) v, s.list);
    if (suits(v, s)) return v;
    if (s.kind == Shape.ANY) return new V.Any(box(v));
    if (v instanceof V.Fcn && s.kind == Shape.FCN && ((V.Fcn) v).kind == s.form && V2.same(((V.Fcn) v).dom, s.list)) { V.Fcn f = (V.Fcn) v; V[] l = f.vals.clone(); for (int i = 0; i < l.length; i++) l[i] = fit(l[i], s.parts[i]); return new V.Fcn(f.kind, f.dom, l); }
    if (s.kind == Shape.SET) return over(new V.Any(box(v)), s.list, true);
    return forms.open(code, box(v), s);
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
    if (v instanceof V.One) return false; if (v instanceof V.Any || s.kind == Shape.ANY) return v instanceof V.Any && s.kind == Shape.ANY;
    if (!plain(v)) return false; if (v instanceof V.Known) return !s.numbered();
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
    if (v instanceof V.One) return plain(((V.One) v).of);
    return v instanceof V.Set ? plain(((V.Set) v).list) : !open(v);
  }
  static boolean plain(Value[] l) { for (Value v : l) if (!plain(v) || Shape.wide(v)) return false; return true; }
  static boolean plain(Value v) {
    if (v instanceof TupleValue) return plain(((TupleValue) v).elems);
    if (v instanceof RecordValue) return v.isNormalized() && plain(((RecordValue) v).values);
    if (v instanceof FcnRcdValue) return v.isNormalized() && plain(((FcnRcdValue) v).values) && (((FcnRcdValue) v).domain == null || plain(((FcnRcdValue) v).domain));
    if (v instanceof SetEnumValue) return v.isNormalized() && plain(((SetEnumValue) v).elems.toArray());
    return v instanceof IntValue || v instanceof BoolValue || v instanceof StringValue || v instanceof ModelValue || v instanceof IntervalValue;
  }
  /** An invariant, constraint or other test of one state. */
  void test(Action a) { result(truth(a.pred, scope(a.con), old, null)); }
  /** Whether all of these are true, in TLC's order: on the next state alone, or on both states. */
  int all(int k, ExprNode[] l, V[] s0, V[] s1) { for (ExprNode x : l) k = lazily(k, () -> truth(x, Scope.Empty, s0, s1), 0); return k; }
  int all(int k, Action[] l, V[] s0, V[] s1) { for (Action a : l) k = lazily(k, () -> truth(a.pred, scope(a.con), s0, s1), 0); return k; }
  void result(int k) { code.add(new Code.Ins(Code.RESULT, 0, k, 0, 0, 0)); }

  // ---------------------------------------------------------------- the invariants in parts

  /** One condition of several that all have to hold: how it is written, its text, and what was written for it; null if that asks, or if something before it does. */
  static final class Piece { final Reg of; final SemanticNode text; final Scope scope; int bit, result; boolean always; List<Code.Ins> code; Piece(Reg o, SemanticNode e, Scope c) { of = o; text = e; scope = c; } }
  private static final int PIECES = 252, BITS = 63;
  /**
   * The invariants, taken apart. A step leaves most of a state as it was, and that state has passed the same conditions. So a condition about what has not changed still holds. Each of them has a bit in the word `mask`, which stands behind
   * the words of the state, and is only looked at if that is 1. `reads` says what each of them is about.
   */
  int hold(Action[] l, V[] s, int mask) {
    if (hard > 0) return all(code.constant(1), l, s, null);
    List<Piece> p = new ArrayList<>(); Pure pure = new Pure(tool);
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
  private int write(Piece p) { List<Code.Ins> l = code.cur; int from = l.size(), r = p.of.get(); p.code = new ArrayList<>(l.subList(from, l.size())); p.result = r; return r; }
  /** The value of `then` if `k` is 1, else 1. Always with a branch, so that nothing is worked out for nothing. */
  private int unless(int k, Reg then) {
    int[] r = {0}; List<Code.Ins> l = code.block(() -> r[0] = then.get()); if (Code.ends(l)) { code.need(code.not(k), code.reason(l)); return code.constant(1); } int one = code.constant(1); if (l.isEmpty() && r[0] == one) return one;
    int to = code.regs++; code.either(to, r[0], one); code.add(new Code.Ins(Code.MOVE, 0, one, 0, 0, to)); l.add(new Code.Ins(Code.MOVE, 0, r[0], 0, 0, to)); code.branch(k, l, null); return to;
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
      if (op == 0) { if (f.getInRecursive()) return false; split(f.getBody(), call(f, args, c), s, l, d); return true; }
    }
    switch (op) {
      case OPCODE_cl: case OPCODE_land: for (ExprOrOpArgNode x : args) split(x, c, s, l, d); return true;
      case OPCODE_bf: { List<Scope> b = new ArrayList<>(); if (!idle(() -> b.addAll(bindings(a, c, s))) || b.size() > PIECES - l.size()) return false; for (Scope x : b) split(args[0], x, s, l, d); return true; }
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
      BitSet v = new BitSet(); if (!variables(p.text, p.scope, v, Collections.newSetFromMap(new IdentityHashMap<>()))) x.set(0); else for (int i = v.nextSetBit(0); i >= 0; i = v.nextSetBit(i + 1)) for (int q : V2.registers(s[i], new ArrayList<>())) x.set(q);
    }
    return r;
  }
  /** Whether a piece of code can leave something to TLC. */
  private static boolean leaves(List<Code.Ins> l) { if (l != null) for (Code.Ins i : l) if (i.op == Code.ASK || leaves(i.yes) || leaves(i.no)) return true; return false; }
  /** A register that a condition reads: a word of the state, or a number, or something that was made for conditions with the same bit. For anything else nobody knows what it is about. */
  private static void read(int r, Code c, BitSet x, BitSet made) { if (r < c.inputs - 1) x.set(r); else if (!made.get(r) && !c.consts.containsKey(r)) x.set(0); }
  private static void reads(List<Code.Ins> l, Code c, BitSet x, BitSet made) {
    if (l != null) for (Code.Ins i : l) switch (i.op) {
      case Code.CONST: made.set(i.to); break;
      case Code.ASK: break;
      case Code.EMIT: case Code.TRY: case Code.RESULT: case Code.RETURN: x.set(0); break; // there are none in a condition
      case Code.IF: read(i.a, c, x, made); reads(i.yes, c, x, made); reads(i.no, c, x, made); break;
      case Code.LOOP: read(i.a, c, x, made); made.set(i.to); reads(i.yes, c, x, made); break;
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
          if (!d.getInRecursive()) { next(d.getBody(), rest, call(d, args, c), now); return; }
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
      case OPCODE_dl: case OPCODE_lor: for (ExprOrOpArgNode a : args) alone(() -> next(a, rest, c, now)); return;
      case OPCODE_be: {
        each(e, c, old, now, s -> next(args[0], rest, s, now)); return;
      }
      case OPCODE_bf: {
        List<Name> b = bounds(e, domains(e, c, old, now)); List<Scope> l = new ArrayList<>(); boolean known = size(b) <= 5000;
        if (known) for (Name x : b) for (int i = 0; i < x.bound.size(); i++) known &= code.is(x.bound.there(i), 1);
        if (!known) {
          if (level(e, c, 0) >= LevelConstants.ActionLevel) throw ask("a set that is not known"); boolean one = once(e, c, 0); int w = ways(e, c, now);
          if (one) code.when(w, () -> go(rest, now)); else code.loop(w, i -> go(rest, now)); return;
        }
        walk(b, b.size() - 1, c, code.constant(1), new Integer[b.size()], (s, in) -> l.add(s));
        if (l.isEmpty()) { go(rest, now); return; }
        Rest r = rest;
        for (int i = 1; i < l.size(); i++) r = new Rest(args[0], l.get(i), r, PRED);
        next(args[0], r, l.get(0), now);
        return;
      }
      case OPCODE_ite: { int k = truth(args[0], c, old, now); either(k, () -> next(args[1], rest, c, now), () -> next(args[2], rest, c, now)); return; }
      case OPCODE_case: cases(args, 0, null, c, old, now, a -> next(a, rest, c, now)); return;
      case OPCODE_eq: case OPCODE_in: case OPCODE_subseteq: {
        int x = primed(args[0], c);
        if (x < 0) { given(e, rest, c, now); return; }
        if (now[x] != null) { V v = eval(args[1], c, old, now); int k = op == OPCODE_eq ? equal(now[x], v) : op == OPCODE_in ? member(now[x], v) : subset(now[x], v); code.when(k, () -> go(rest, now)); return; }
        if (op == OPCODE_eq) { V v = toward(shapes == null ? null : shapes[x], () -> eval(args[1], c, old, now)); V[] n = now.clone(); n[x] = v; go(rest, n); return; }
        V v = op == OPCODE_in ? ordered(args[1], c, old, now) : subsets(eval(args[1], c, old, now));
        elements(v, y -> { V[] n = now.clone(); n[x] = y; go(rest, n); });
        return;
      }
      case OPCODE_implies: { int k = truth(args[0], c, old, now); either(k, () -> next(args[1], rest, c, now), () -> go(rest, now)); return; }
      case OPCODE_unchanged: unchanged(args[0], rest, c, now); return;
      case OPCODE_aa: next(args[0], new Rest(args[1], c, rest, CHANGED), c, now); return;
      case OPCODE_sa: alone(() -> next(args[0], rest, c, now)); alone(() -> unchanged(args[1], rest, c, now)); return;
      case OPCODE_nop: next(args[0], rest, c, now); return;
      case OPCODE_fa: { if (level(args[0], c, 0) >= LevelConstants.ActionLevel) throw ask("a function with an action in it"); given(e, rest, c, now); return; }
      case OPCODE_cdot: throw ask("operator " + op + " as an action", true);
      default: given(e, rest, c, now);
    }
  }
  /**
   * How often TLC comes through a condition in an action, one without primes: once for each part of a disjunction that holds, and each time it does again what is left of the action. The order is that
   * of `getNextStates`, and it ends where nothing holds, so what fails behind that does not come.
   */
  private int ways(SemanticNode e, Scope c, V[] now) {
    if (e instanceof LabelNode) return ways(((LabelNode) e).getBody(), c, now);
    if (e instanceof LetInNode) return ways(((LetInNode) e).getBody(), lets((LetInNode) e, c), now);
    if (e instanceof SubstInNode) return ways(((SubstInNode) e).getBody(), subst(((SubstInNode) e).getSubsts(), c), now);
    if (!(e instanceof OpApplNode)) return truth(e, c, old, now);
    OpApplNode a = (OpApplNode) e; ExprOrOpArgNode[] args = a.getArgs(); int op = BuiltInOPs.getOpCode(a.getOperator().getName());
    if (op == 0) { Object v = lookup(a.getOperator(), c); if (v instanceof Lazy) { use((Lazy) v, true); return ways(((Lazy) v).expr, ((Lazy) v).scope, now); } if (!(v instanceof OpDefNode)) return truth(e, c, old, now); OpDefNode d = (OpDefNode) v; op = BuiltInOPs.getOpCode(d.getName()); if (op == 0) { if (d.getInRecursive()) { if (once(e, c, 0) && !turned) return truth(e, c, old, now); throw ask("a recursive operator"); } return ways(d.getBody(), call(d, args, c), now); } }
    switch (op) {
      case OPCODE_cl: case OPCODE_land: { int r = ways(args[0], c, now); for (int i = 1; i < args.length; i++) { int j = i, k = r; r = lazily(some(k), () -> few(code.op(Code.MUL, k, ways(args[j], c, now))), 0); } return r; }
      case OPCODE_dl: case OPCODE_lor: { int r = code.constant(0); for (ExprOrOpArgNode x : args) r = few(code.op(Code.ADD, r, ways(x, c, now))); return r; }
      case OPCODE_be: { List<Name> b = bounds(a, domains(a, c, old, now)); int x = code.cell(code.constant(0)); walk(a, b, c, false, (s, in) -> code.when(in, () -> { int w = ways(args[0], s, now); code.set(x, few(code.op(Code.ADD, code.get(x), w))); })); return code.get(x); }
      case OPCODE_bf: {
        // The first binding, and then the others from the last one to the second. A bound can have places for more than what is there now, but its first place is always there: that of the empty set.
        V[] d = domains(a, c, old, now); List<Name> b = bounds(a, d); if (b.size() != 1) throw ask("sets that are not known"); Name x = b.get(0); Bound y = d[0] instanceof V.Set ? new Places(box(d[0])) : x.bound;
        int n = y.count(), r = code.cell(code.constant(1)), zero = code.constant(0);
        code.loop(n, i -> { int at = code.pick(code.op(Code.EQ, i, zero), zero, code.op(Code.SUB, n, i)); code.when(code.and(y.here(at), some(code.get(r))), () -> { int w = ways(args[0], bind(c, x, y.at(at)), now); code.set(r, few(code.op(Code.MUL, code.get(r), w))); }); });
        return code.get(r);
      }
      case OPCODE_ite: return num(choose(truth(args[0], c, old, now), () -> new V.Int(ways(args[1], c, now)), () -> new V.Int(ways(args[2], c, now))));
      case OPCODE_implies: return num(choose(truth(args[0], c, old, now), () -> new V.Int(ways(args[1], c, now)), () -> new V.Int(code.constant(1))));
      case OPCODE_case: { int[] r = {code.cell(code.constant(0))}; cases(args, 0, null, c, old, now, x -> code.set(r[0], ways(x, c, now))); return code.get(r[0]); }
      case OPCODE_nop: return ways(args[0], c, now);
      case OPCODE_sa: case OPCODE_aa: case OPCODE_unchanged: case OPCODE_cdot: throw ask("a step inside of a condition");
      default: return truth(e, c, old, now);
    }
  }
  private int some(int n) { return code.not(code.op(Code.EQ, n, code.constant(0))); }
  /** A number of ways. Two of them always have room in one register, multiplied or added. Nobody waits for more than that. */
  private int few(int n) { long[] s = code.span(n); if (s == null || s[1] > Integer.MAX_VALUE) code.need(code.op(Code.LT, n, code.constant(1L << 31)), "more ways than anybody can wait for"); return n; }
  private final Set<Object> met = Collections.newSetFromMap(new IdentityHashMap<>());
  /**
   * Whether something in an action is only a condition: no variable gets a value in it, and there are not several ways to do it. Afterwards, `turned` says whether there is a \A in it: TLC goes through that in the order of `ways`, and not in the
   * one of `truth`, which ends at the first member that is FALSE. An error or a print of another member would be missing.
   */
  private boolean turned;
  private boolean once(SemanticNode e, Scope c, int d) {
    if (d > 40) return false; if (d == 0) { met.clear(); turned = false; if (level(e, c, 0) >= LevelConstants.ActionLevel) return false; }
    if (e instanceof LabelNode) return once(((LabelNode) e).getBody(), c, d + 1);
    if (e instanceof LetInNode) return once(((LetInNode) e).getBody(), lets((LetInNode) e, c), d + 1);
    if (e instanceof SubstInNode) return once(((SubstInNode) e).getBody(), subst(((SubstInNode) e).getSubsts(), c), d + 1);
    if (!(e instanceof OpApplNode)) return true; OpApplNode a = (OpApplNode) e; ExprOrOpArgNode[] args = a.getArgs(); int op = BuiltInOPs.getOpCode(a.getOperator().getName());
    if (op == 0) { Object v = lookup(a.getOperator(), c); if (v instanceof Lazy) return once(((Lazy) v).expr, ((Lazy) v).scope, d + 1); if (!(v instanceof OpDefNode)) return true; op = BuiltInOPs.getOpCode(((OpDefNode) v).getName()); if (op == 0) {
      OpDefNode f = (OpDefNode) v; if (!f.getInRecursive()) return once(f.getBody(), call(f, args, c), d + 1);
      // Inside of itself it has one way if all that it passes on has one: the next round gets that in place of its arguments, and what an argument is differs from call to call.
      if (!met.add(f)) { for (ExprOrOpArgNode x : args) if (x instanceof OpArgNode || !once(x, c, d + 1)) return false; return true; }
      try { return once(f.getBody(), call(f, args, c), d + 1); } finally { met.remove(f); }
    } }
    switch (op) {
      case OPCODE_dl: case OPCODE_lor: case OPCODE_be: case OPCODE_sa: case OPCODE_aa: case OPCODE_unchanged: case OPCODE_cdot: return false;
      case OPCODE_cl: case OPCODE_land: case OPCODE_bf: case OPCODE_nop: turned |= op == OPCODE_bf; for (ExprOrOpArgNode x : args) if (!once(x, c, d + 1)) return false; return true;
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
    List<Code.Ins> a = code.block(yes), b = code.block(no);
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
    V[] h = here; here = s0;
    try { Scope b = new Scope(null, null, c); return can(pred, sub == null ? null : new Rest(sub, b, null, CHANGED), b, new V[old.length + MORE]); } catch (Whole x) { throw ask("ENABLED"); } finally { here = h; }
  }
  private int can(SemanticNode e, Rest rest, Scope c, V[] now) {
    if (++deep > 400) throw ask("too deep");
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
  private int can(OpApplNode e, Rest rest, Scope c, V[] now) {
    ExprOrOpArgNode[] args = e.getArgs(); int op = BuiltInOPs.getOpCode(e.getOperator().getName());
    if (op == 0) {
      Object v = lookup(e.getOperator(), c);
      if (v instanceof OpDefNode) {
        OpDefNode d = (OpDefNode) v; op = BuiltInOPs.getOpCode(d.getName());
        if (op == 0) { if (d.getInRecursive()) throw new Whole(); return can(d.getBody(), rest, call(d, args, c), now); }
      } else if (v instanceof Lazy) return can(((Lazy) v).expr, rest, ((Lazy) v).scope, now);
      else return lazily(truth(e, c, here, now), () -> can(rest, now), 0);
    }
    switch (op) {
      case OPCODE_cl: case OPCODE_land: { Rest r = rest; for (int i = args.length - 1; i > 0; i--) r = new Rest(args[i], c, r, PRED); return can(args[0], r, c, now); }
      case OPCODE_dl: case OPCODE_lor: return ways(args.length, i -> () -> can(args[i], rest, c, now));
      case OPCODE_be: {
        List<Name> b = bounds(e, domains(e, c, here, now)); int[] r = {0};
        if (size(b) <= 5000 && code.attempt(most(false), () -> { r[0] = code.constant(0); walk(b, b.size() - 1, c, code.constant(1), new Integer[b.size()], (s, in) -> r[0] = lazily(code.not(r[0]), () -> lazily(in, () -> can(args[0], rest, s, now), 0), 1)); })) return r[0];
        int x = code.cell(code.constant(0)); walk((OpApplNode) e, b, c, false, (s, in) -> code.when(code.and(in, open(x, false)), () -> code.set(x, can(args[0], rest, s, now)))); return flag(x);
      }
      case OPCODE_bf: {
        List<Name> b = bounds(e, domains(e, c, here, now)); if (size(b) > 5000) throw new Whole(); for (Name x : b) for (int i = 0; i < x.bound.size(); i++) if (!code.is(x.bound.there(i), 1)) throw new Whole();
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
        // Which way is taken first makes no difference, only whether one before it fails.
        V v = op == OPCODE_in ? ordered(args[1], c, here, now) : subsets(eval(args[1], c, here, now)); Bound b = through(v);
        int[] w = {0}; if (b.size() >= 0 && b.size() <= 5000 && code.attempt(most(false), () -> w[0] = ways(b.size(), i -> () -> lazily(b.there(i), () -> can(rest, with(now, x, b.value(i))), 0)))) return w[0];
        int r = code.cell(code.constant(0)), n = b.count(); b.start(); code.loop(n, i -> code.when(code.and(b.here(i), open(r, false)), () -> code.set(r, can(rest, with(now, x, b.at(i)))))); return flag(r);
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
  V eval(SemanticNode e, Scope c, V[] s0, V[] s1, int want) {
    Shape g = goal; goal = null; if (++deep > 400) throw ask("too deep"); if (--work < 0) throw new Code.TooLong();
    try {
      switch (e.getKind()) {
        case ASTConstants.OpApplKind: {
          // Only functions stay unlisted: where none is made, there is nothing to keep.
          V[] r = {null}; boolean k = keep, now = k && makes(e, c); int had = code.size, u = e.getUid(); keep = now;
          try {
          if (notes.only(Notes.QUESTION, u, Notes.INLINE, Notes.QUESTION)) return recalled((OpApplNode) e, c, s0, s1, want, SHORT);
          if (code.attempt(() -> { aim = g; r[0] = apply((OpApplNode) e, c, s0, s1, want); if (code.size - had > (top == null ? LONG[hard] : 4 * LONG[hard]) && !opens(r[0]) && !(r[0] instanceof V.Known) && q.reads(this, (OpApplNode) e, c, s0, s1) <= 4) throw SHORT; })) { notes.add(Notes.INLINE, u); return r[0]; }
          Code.Ask why = code.why; if (why.never) throw why; if (why == SHORT) notes.add(Notes.QUESTION, u); keep = now; return recalled((OpApplNode) e, c, s0, s1, want, why);
          } finally { keep = k; }
        }
        case ASTConstants.LabelKind: return toward(g, () -> eval(((LabelNode) e).getBody(), c, s0, s1, want));
        case ASTConstants.LetInKind: return toward(g, () -> eval(((LetInNode) e).getBody(), lets((LetInNode) e, c), s0, s1, want));
        case ASTConstants.SubstInKind: return toward(g, () -> eval(((SubstInNode) e).getBody(), subst(((SubstInNode) e).getSubsts(), c), s0, s1, want));
        case ASTConstants.NumeralKind: case ASTConstants.DecimalKind: case ASTConstants.StringKind: return new V.Known((Value) e.getToolObject(id));
        case ASTConstants.AtNodeKind: { Object v = c.lookup(EXCEPT_AT); if (v == null) throw ask("@", true); return (V) v; }
        default: throw ask("a value of kind " + e.getKind(), true);
      }
    } finally { deep--; }
  }
  /**
   * The answer to a question of its own, with all that the expression reads in registers. `given`: the sets of its quantifier, if these are there already.
   */
  int alone(OpApplNode e, Scope c, V[] s0, V[] s1, int want, int control, V[] given) {
    top = e; topIn = c; first = null; this.given = given; keep = control != EvalControl.Clear;
    try { V r = apply(e, c, s0, s1, want); return want == Questions.INT ? num(r) : want == Questions.BOOL ? bool(r) : box(r); } finally { top = null; topIn = null; this.given = null; }
  }
  /** The same for the body of a loop, with the member in registers. */
  int body(SemanticNode e, Scope c, V[] s0, boolean truth, int control) { keep = control != EvalControl.Clear; V r = eval(e, c, s0, null, truth ? Questions.BOOL : Questions.ANY); return truth ? bool(r) : box(r); }
  private OpApplNode top; private Scope topIn; private V[] given; /** What uses itself in it first. */ private Object first;
  /** Code that is longer than this, for something that reads only a few words, becomes one question. */
  private static final int[] LONG = {1500, 300, 60}; private static final Code.Ask SHORT = ask("a question that is shorter");
  /** The way out: TLC works all of it out, once for everything that it reads. */
  private V recalled(OpApplNode e, Scope c, V[] s0, V[] s1, int want, Code.Ask why) { return recalled(e, c, s0, s1, want, why, null, null); }
  private V recalled(OpApplNode e, Scope c, V[] s0, V[] s1, int want, Code.Ask why, SemanticNode[] nodes, V[] given) {
    if (e == top && c == topIn) throw why; if (want == Questions.ANY && logical(e, c)) want = Questions.BOOL; // the question itself is no way to answer it
    try { V k = nodes == null ? constant(e, c, s0, s1) : null; if (k == null && (why.open || keep && want == Questions.ANY && here == null)) return later(e, c, s0, s1); return k != null ? k : of(q.recall(this, e, c, s0, s1, want, control(), nodes, given), want); }
    catch (Code.Ask x) { if (x.never) throw x; if (here != null) throw new Whole(); throw why; }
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
    return k != null ? new V.Known(terms.value(k)) : new V.Any(r);
  }
  /** What TLC makes of an operator with these operands. */
  private V made(String name, int want, Questions.Does does, V... v) { return of(q.ask(this, name, want, does, v), want); }
  /** What the code asks for when a state gets a member that no state had so far. */
  private static final String NEW = "a member that no state had so far";
  /** A set or function that TLC keeps as it was written. */
  static boolean open(V v) { return v instanceof V.Lots || v instanceof V.Filter || v instanceof V.Open || v instanceof V.Other || v instanceof V.Lam; }
  /** Whether TLC has a list or an interval as soon as it has worked out a set (`Reducible`): 1 yes, 0 no, -1 not known. If so, it does `\cup`, `\cap`, `\`, filters and functions over it at once, else only when somebody asks. */
  static int reduced(V v) {
    if (v instanceof V.Other) return ((V.Other) v).v instanceof Reducible ? 1 : 0; if (!open(v)) return 1; if (v instanceof V.Filter) return reduced(((V.Filter) v).set); if (!(v instanceof V.Lots)) return -1; V[] p = ((V.Lots) v).parts;
    switch (((V.Lots) v).kind) {
      case V.Lots.SET: return 1;
      case V.Lots.CUP: return Math.min(reduced(p[0]), reduced(p[1])) > 0 ? 1 : reduced(p[0]) == 0 || reduced(p[1]) == 0 ? 0 : -1;
      case V.Lots.CAP: return Math.max(reduced(p[0]), reduced(p[1])) > 0 ? 1 : reduced(p[0]) == 0 && reduced(p[1]) == 0 ? 0 : -1;
      case V.Lots.DIFF: return reduced(p[0]);
      case V.Lots.UNION: { if (interval(p[0]) || reduced(p[0]) == 0) return 0; if (!(p[0] instanceof V.Lots) || ((V.Lots) p[0]).kind != V.Lots.SET) return -1; int r = 1; for (V x : ((V.Lots) p[0]).parts) { if (interval(x) || reduced(x) == 0) return 0; if (!(x instanceof V.Set || x instanceof V.One || x instanceof V.Known || x instanceof V.Lots && ((V.Lots) x).kind == V.Lots.SET)) r = -1; } return r; }
      default: return 0;
    }
  }
  /** What TLC works out at once can fail, also if nobody asks for it afterwards. */
  private V soon(V v) { if (reduced(v) != 0) fine(v); return v; }
  private void fine(V v) { q.ask(this, "fine", Questions.BOOL, l -> BoolValue.ValTrue, v); }
  private static boolean opens(V v) { if (open(v)) return true; if (v instanceof V.One) return opens(((V.One) v).of); V[] l = v instanceof V.Fcn ? ((V.Fcn) v).vals : v instanceof V.Seq ? ((V.Seq) v).vals : null; if (l != null) for (V x : l) if (opens(x)) return true; return false; }

  private Map<V, int[]> boxes = new IdentityHashMap<>();
  /** The word of a value, whatever its form is. */
  int box(V v) {
    if (v instanceof V.Any) return ((V.Any) v).r;
    if (v instanceof V.Known) return code.constant(terms.of(((V.Known) v).v));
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
      if (v instanceof V) return (V) v;
      if (v instanceof Lazy) return toward(g, () -> lazy((Lazy) v, s0, s1, want));
      if (v == n && n.getKind() == ASTConstants.VariableDeclKind) { V x = s0 == null ? null : s0[n.getName().getVarLoc()]; if (x == null) throw ask("a variable without a value", here == null); return x; }
      if (v instanceof OpDefNode) {
        OpDefNode d = (OpDefNode) v;
        op = BuiltInOPs.getOpCode(d.getName());
        if (op == 0) { if (!d.getInRecursive()) return toward(g, () -> eval(d.getBody(), call(d, args, c), s0, s1, want)); V k = tried(e, c, s0, s1); return k != null ? k : self(d, e, c, s0, s1, want, () -> toward(g, () -> eval(d.getBody(), call(d, args, c), s0, s1, want))); }
      }
      else if (v instanceof OpValue) return java((OpValue) v, e, c, s0, s1, want);
      else if (v instanceof Value) return constant((Value) v, n, s0, s1); // also with arguments: TLC does not look at them
      else throw ask("the name " + n.getName(), true);
    }
    return builtin(op, e, args, c, s0, s1, want, g);
  }
  /** What TLC has for a name of the specification. */
  private V constant(Value v, SymbolNode n, V[] s0, V[] s1) {
    Value w = Questions.sorted(v); if (w != null) return new V.Known(w);
    boolean d = n instanceof OpDefNode && ((OpDefNode) n).getArity() == 0; if (d && sequences(v)) return eval(((OpDefNode) n).getBody(), Scope.Empty, s0, s1);
    return new V.Other(v, d ? n : null);
  }
  /**
   * Something that uses itself. As long as nothing depends on a condition that is only known later, it is written out: it comes to its end while the code is written, or it never does, and then it
   * is TLC's. Else a few rounds are written out if there is room for them, and TLC does what is left.
   */
  private V again(Object name, Supplier<V> r) {
    int[] n = depth.computeIfAbsent(name, k -> new int[3]); int count = n[0], list = n[1], far = n[2];
    // In the code of a question about something that uses itself, the next round is a question again.
    boolean mine = topIn != null && (count == 0 ? n[2] == 0 && first == null : first == name); if (mine) first = name;
    if (count > 0 && list != code.branch && strict == name) throw new Whole();
    if (count > 0 && list != code.branch && ++n[2] > (mine ? 0 : FAR[hard])) { n[2] = far; if (here != null) throw new Whole(); throw ask("something that uses itself"); }
    n[0]++; n[1] = code.branch;
    try { if (count > 0) return r.get(); V[] v = {null}; if (code.attempt(mine ? Integer.MAX_VALUE : 2 * most(false), () -> v[0] = r.get())) return v[0]; throw code.why == Code.LONG ? ask("something that uses itself") : code.why; }
    catch (Whole x) { if (count > 0) throw x; throw ask("something that uses itself"); } finally { n[0] = count; n[1] = list; n[2] = far; }
  }
  /** How often something that uses itself is written out behind conditions that are only known later. What goes further than that is up to TLC. */
  private static final int[] FAR = {3, 1, 0};
  private Map<Object, int[]> depth = new IdentityHashMap<>();
  /** Operators that use themselves, as functions. */
  final Calls calls = new Calls(this); private static final boolean CALLS = !"false".equals(System.getProperty("stla.compile.calls"));
  int hard() { return hard; }
  /** Writes another piece of code in the middle of this one. All that belongs to the present one is put aside. */
  void apart(Code k, Runnable r) {
    Code code0 = code; boolean keep0 = keep; int made0 = made; V[] here0 = here, given0 = given; Shape goal0 = goal, aim0 = aim; OpApplNode top0 = top; Scope in0 = topIn; Object first0 = first, strict0 = strict; Map<V, int[]> boxes0 = boxes; Map<Object, int[]> depth0 = depth; Notes notes0 = notes;
    code = k; keep = false; here = given = null; goal = aim = null; top = null; topIn = null; first = strict = null; boxes = new IdentityHashMap<>(); depth = new IdentityHashMap<>(); notes = new Notes(); for (Lazy z : lazies.values()) z.fat = 0;
    try { r.run(); } catch (Code.TooLong x) { throw ask("a function that gets too long"); } catch (Whole x) { throw ask("something that uses itself"); }
    finally { code = code0; keep = keep0; made = made0; here = here0; given = given0; goal = goal0; aim = aim0; top = top0; topIn = in0; first = first0; strict = strict0; boxes = boxes0; depth = depth0; notes = notes0; for (Lazy z : lazies.values()) z.fat = 0; }
  }
  /** What must not go on behind a condition that is only known later: then a function is shorter. */
  private Object strict;
  /** An operator that uses itself: written out if that comes to an end, else a function. */
  private V self(OpDefNode d, OpApplNode e, Scope c, V[] s0, V[] s1, int want, Supplier<V> r) {
    if (!CALLS || here != null || keep || !calls.can(d)) return again(d, r); if (calls.open(d)) return calls.call(d, e, c, s0, s1, want); int[] n = depth.get(d); if (n != null && n[0] > 0) return again(d, r);
    V[] v = {null}; Object o = strict; strict = d; try { if (code.attempt(() -> v[0] = again(d, r))) return v[0]; } finally { strict = o; }
    if (!code.attempt(() -> v[0] = calls.call(d, e, c, s0, s1, want))) { calls.no(d, code.why); return again(d, r); }
    if (top == null && !calls.open() && q.reads(this, e, c, s0, s1) <= 4) throw SHORT; return v[0];
  }
  /** Before each piece of code. The last one may have ended anywhere. */
  void begin(int hard) { deep = 0; work = hard == 0 ? WORK : WORK / 3; this.hard = hard; for (Lazy z : lazies.values()) z.fat = 0; keep = false; goal = aim = null; made = 0; steps = 1000000; here = null; depth.clear(); boxes.clear(); }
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
      case OPCODE_fa: { if (args.length != 2) throw ask("an application"); boolean k = keep; keep = true; V f; try { f = eval(args[0], c, s0, s1); } finally { keep = k; } V a = eval(args[1], c, s0, s1); return at(f, a); }
      case OPCODE_rs: { V r = eval(args[0], c, s0, s1); return at(r, new V.Known((Value) args[1].getToolObject(id))); }
      case OPCODE_exc: return except(args, c, s0, s1, g);
      case OPCODE_be: case OPCODE_bf: return any(e, c, s0, s1, op == OPCODE_bf);
      case OPCODE_se: return enumerated(evals(args, c, s0, s1));
      case OPCODE_cup: case OPCODE_cap: case OPCODE_setdiff: { V a = eval(args[0], c, s0, s1), b = eval(args[1], c, s0, s1); V.Set r = op == OPCODE_cup && g != null && g.kind == Shape.SET ? both(a, b, g.list) : null; return r != null ? r : sets(op, a, b); }
      case OPCODE_subseteq: { V a = eval(args[0], c, s0, s1), b = eval(args[1], c, s0, s1); return new V.Bool(subset(a, b)); }
      case OPCODE_sso: return filter(e, c, s0, s1);
      case OPCODE_domain: return domain(eval(args[0], c, s0, s1));
      case OPCODE_union: return union(eval(args[0], c, s0, s1));
      case OPCODE_subset: return subsets(eval(args[0], c, s0, s1));
      case OPCODE_cp: case OPCODE_sof: case OPCODE_sor: { V k = tried(e, c, s0, s1); return k != null && !sequences(value(k)) ? k : lots(op, e, c, s0, s1); }
      case OPCODE_soa: return map(e, c, s0, s1);
      case OPCODE_bc: return first(e, c, s0, s1);
      // [A]_v, <A>_v and UNCHANGED v in a property or a constraint of a step. TLC works v out in both states, and only if A leaves it open.
      case OPCODE_sa: { int a = truth(args[0], c, s0, s1); return new V.Bool(lazily(code.not(a), () -> same(args[1], c, s0, s1), 1)); }
      case OPCODE_aa: { int a = truth(args[0], c, s0, s1); return new V.Bool(lazily(a, () -> code.not(same(args[1], c, s0, s1)), 0)); }
      case OPCODE_unchanged: return new V.Bool(same(args[0], c, s0, s1));
      case OPCODE_enabled: return new V.Bool(enabled(args[0], null, c, s0));
      default: throw ask("operator " + op, true);
    }
  }
  private V[] evals(ExprOrOpArgNode[] args, Scope c, V[] s0, V[] s1) { V[] v = new V[args.length]; for (int i = 0; i < v.length; i++) v[i] = eval(args[i], c, s0, s1); return v; }
  private int same(SemanticNode e, Scope c, V[] s0, V[] s1) { if (s1 == null) throw ask("a step without a next state"); V a = eval(e, c, s0, null), b = eval(e, c, s1, null); return equal(a, b); }
  /** Whether Seq(S) is a part of a set that TLC does not list. */
  static boolean sequences(Value v) {
    if (v instanceof UserValue) return v.toString().startsWith("Seq(");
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
  V subsets(V s) { return s instanceof V.Known && !(((V.Known) s).v instanceof IntervalValue && Shape.long_(((V.Known) s).v)) ? new V.Other(new SubsetValue(((V.Known) s).v), null) : new V.Lots(V.Lots.SUBSETS, new V[] {s}, null); }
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
  int lazily(int k, Reg then, int other) {
    if (code.is(k, 1)) return then.get();
    if (code.is(k, 0)) return code.constant(other);
    int[] r = new int[1];
    List<Code.Ins> l = code.block(() -> r[0] = then.get());
    if (Code.ends(l)) { code.need(code.not(k), code.reason(l)); return code.constant(other); }
    if (Code.simple(l)) { code.cur.addAll(l); int o = code.constant(other); return code.pick(k, r[0], o); }
    int to = code.regs++, with = code.constant(other); code.either(to, r[0], with);
    code.add(new Code.Ins(Code.MOVE, 0, with, 0, 0, to));
    l.add(new Code.Ins(Code.MOVE, 0, r[0], 0, 0, to));
    code.branch(k, l, null);
    return to;
  }
  V choose(int k, Supplier<V> yes, Supplier<V> no) {
    if (code.is(k, 1)) return yes.get();
    if (code.is(k, 0)) return no.get();
    V[] r = new V[2];
    List<Code.Ins> a = code.block(() -> r[0] = yes.get()), b = code.block(() -> r[1] = no.get());
    if (Code.ends(a)) { code.need(code.not(k), code.reason(a)); code.cur.addAll(b); if (r[1] == null) throw ask(code.reason(b)); return r[1]; }
    if (Code.ends(b)) { code.need(k, code.reason(b)); code.cur.addAll(a); return r[0]; }
    if (Code.simple(a) && Code.simple(b) && merges(r[0], r[1])) { code.cur.addAll(a); code.cur.addAll(b); return merge(r[0], r[1], (x, y) -> code.pick(k, x, y)); }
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
  V.Seq seq(int len, V[] vals) { if (vals.length > 16) throw ask("a long sequence"); if (code.known(len) == null) code.most.merge(len, vals.length, Math::min); return new V.Seq(len, vals); }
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
  private int box(V v, Reg there) { return there == null || v instanceof V.Any ? box(v) : lazily(there.get(), () -> box(v), 0); }
  /** What stands behind the end of a sequence with elements of this form. */
  V zero(V v) {
    int k = kind(v);
    if (v instanceof V.Any) return new V.Any(code.constant(0));
    if (k == 1) return new V.Int(code.constant(0));
    if (k == 2) return new V.Str(code.constant(0));
    if (k == 3) return new V.Mod(code.constant(0));
    if (k == 4) return new V.Bool(code.constant(0));
    if (v instanceof V.Seq) { V[] l = new V[((V.Seq) v).vals.length]; for (int i = 0; i < l.length; i++) l[i] = zero(((V.Seq) v).vals[i]); return new V.Seq(code.constant(0), l); }
    if (k == 5 && !interval(v)) { V.Set s = set(v); if (s != null) return new V.Set(s.list, none(s.list.length)); }
    if (k == 6) { V.Fcn f = fcn(v); V[] l = new V[f.vals.length]; for (int i = 0; i < l.length; i++) l[i] = zero(f.vals[i]); return new V.Fcn(f.kind, f.dom, l); }
    throw ask("a sequence of such values");
  }
  V nth(V.Seq s, int i, V like) { return i < s.vals.length ? s.vals[i] : zero(like); }
  int within(List<Code.Ins> l, Reg r) { int[] k = new int[1]; code.more(l, () -> k[0] = r.get()); return k[0]; }
  /** Whether it is a string with a character that TLC's fingerprint takes only a part of. In a register nobody would see that any more, and such a value must not get into a state, see `Shape.wide`. */
  private static boolean far(V v) { return v instanceof V.Known && ((V.Known) v).v instanceof StringValue && Shape.wide(((V.Known) v).v); }
  /** Whether one description of a fast form fits both. It writes nothing. */
  private boolean merges(V a, V b) {
    if (a == b) return true; if (far(a) || far(b)) return false; if (a instanceof V.Any || b instanceof V.Any) return a instanceof V.Any && b instanceof V.Any;
    int k = kind(a), l = kind(b); if (k != l || k == 0) return false; if (k < 5) return true;
    if (k == 5) { if (interval(a) || interval(b)) return interval(a) && interval(b); V.Set s = set(a), t = set(b); return s != null && t != null && terms.lists.join(s.list, t.list) != null; }
    if (a instanceof V.Seq || b instanceof V.Seq || tuple(a) != null && tuple(b) != null && tuple(a).vals.length != tuple(b).vals.length) {
      V[] x = elements(a), y = elements(b); if (x == null || y == null || Math.max(x.length, y.length) > 16) return false; V e = null;
      for (V[] z : new V[][] {x, y}) for (V v : z) { if (!zeros(v)) return false; if (e == null) e = v; else if (!alike(e, v)) return false; } return true;
    }
    V.Fcn g = functions(a), h = functions(b); return g != null && h != null && g.kind == h.kind && V2.same(g.dom, h.dom);
  }
  /** The same for elements of a sequence: all parts have to fit, too. */
  private boolean alike(V a, V b) {
    if (!merges(a, b)) return false; if (kind(a) != 6 || a instanceof V.Any) return true; if (a instanceof V.Seq || b instanceof V.Seq) return true;
    V.Fcn g = functions(a), h = functions(b); if (g.vals.length != h.vals.length) return true; for (int i = 0; i < g.vals.length; i++) if (!alike(g.vals[i], h.vals[i])) return false; return true;
  }
  static V.Fcn functions(V v) { return v instanceof V.Known ? V2.open(((V.Known) v).v) : v instanceof V.Fcn ? (V.Fcn) v : null; }
  private static V[] elements(V v) { if (v instanceof V.Seq) return ((V.Seq) v).vals; V.Fcn f = tuple(v); return f == null ? null : f.vals; }
  /** Whether a sequence can have such elements: all zeros are possible, and mean nothing. */
  private boolean zeros(V v) {
    if (v instanceof V.Any) return true; int k = kind(v); if (k == 0) return false; if (k < 5) return true; if (k == 5) return !interval(v) && set(v) != null;
    V[] l = v instanceof V.Seq ? ((V.Seq) v).vals : functions(v) == null ? null : functions(v).vals; if (l == null) return false; for (V x : l) if (!zeros(x)) return false; return true;
  }
  /** One description for two values. Constants stand outside of the branches, so they have been written before. */
  V merge(V a, V b, Two f) { return merge(a, b, f, null, null); }
  /** `x` and `y`: whether `a` and `b` are there, see `seq`. */
  private V merge(V a, V b, Two f, Reg x, Reg y) {
    if (a == b) return a;
    if (a instanceof V.Known && b instanceof V.Known) { Value c = ((V.Known) a).v, d = ((V.Known) b).v; if (c == d || Shape.atom(c) != 0 && Shape.atom(c) == Shape.atom(d) && c.equals(d)) return a; }
    if (!merges(a, b) || a instanceof V.Any) { int c = f.first(() -> box(a, x)), d = f.second(() -> box(b, y)); return new V.Any(f.of(c, d)); }
    if (isInt(a)) return new V.Int(f.of(num(a), num(b)));
    if (isBool(a)) return new V.Bool(f.of(bool(a), bool(b)));
    if (str(a) >= 0) return new V.Str(f.of(str(a), str(b)));
    if (mod(a) >= 0) return new V.Mod(f.of(mod(a), mod(b)));
    if (interval(a)) { V.Range[] r = new V.Range[2]; f.first(() -> { r[0] = range(a); return 0; }); f.second(() -> { r[1] = range(b); return 0; }); return new V.Range(f.of(r[0].lo, r[1].lo), f.of(r[0].hi, r[1].hi)); }
    if (a instanceof V.Seq || b instanceof V.Seq || tuple(a) != null && tuple(b) != null && tuple(a).vals.length != tuple(b).vals.length) {
      V.Seq[] q = new V.Seq[2];
      f.first(() -> { q[0] = seq(a, x); return 0; }); f.second(() -> { q[1] = seq(b, y); return 0; });
      V[] l = new V[Math.max(q[0].vals.length, q[1].vals.length)];
      for (int i = 0; i < l.length; i++) { int j = i; V[] p = new V[2]; f.first(() -> { p[0] = nth(q[0], j, q[1].vals.length > j ? q[1].vals[j] : null); return 0; }); f.second(() -> { p[1] = nth(q[1], j, q[0].vals.length > j ? q[0].vals[j] : null); return 0; }); l[i] = merge(p[0], p[1], f, before(q[0], j), before(q[1], j)); }
      return seq(f.of(q[0].len, q[1].len), l);
    }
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

  // ---------------------------------------------------------------- atoms

  static boolean isInt(V v) { return v instanceof V.Int || v instanceof V.Known && ((V.Known) v).v instanceof IntValue; }
  static boolean isBool(V v) { return v instanceof V.Bool || v instanceof V.Known && ((V.Known) v).v instanceof BoolValue; }
  int num(V v) {
    if (v instanceof V.Any) { int r = code.look(forms.atom, ((V.Any) v).r, code.constant(Terms.INT)); if (code.span(r) == null) code.span(r, Integer.MIN_VALUE, Integer.MAX_VALUE); return r; }
    if (v instanceof V.Int) { int r = ((V.Int) v).r; if (code.span(r) == null) code.span(r, Integer.MIN_VALUE, Integer.MAX_VALUE); return r; } if (isInt(v)) return code.constant(((IntValue) ((V.Known) v).v).val); throw ask("not a number", !open(v));
  }
  int bool(V v) {
    if (v instanceof V.Any) { int r = ((V.Any) v).r, t = code.op(Code.EQ, r, code.constant(terms.of(BoolValue.ValTrue))); code.need(code.or(t, code.op(Code.EQ, r, code.constant(terms.of(BoolValue.ValFalse)))), "not a boolean"); return t; }
    if (v instanceof V.Bool) { int r = ((V.Bool) v).r; if (code.span(r) == null) code.span(r, 0, 1); return r; } if (isBool(v)) return code.constant(((BoolValue) ((V.Known) v).v).val ? 1 : 0); throw ask("not a boolean", true);
  }
  /** The register of a string, or -1. In it nobody sees any more what characters it has, so one that must not get into a state has none, see `far`. */
  int str(V v) { if (far(v)) throw ask("a string that TLC takes only a part of for its fingerprint"); return name(v); }
  /** The same for a comparison: there, TLC takes all of it. */
  private int name(V v) { return v instanceof V.Str ? ((V.Str) v).r : v instanceof V.Known && ((V.Known) v).v instanceof StringValue ? code.constant(kept.add(((StringValue) ((V.Known) v).v).val)) : -1; }
  int mod(V v) { return v instanceof V.Mod ? ((V.Mod) v).r : v instanceof V.Known && Shape.atom(((V.Known) v).v) == 3 ? code.constant(((ModelValue) ((V.Known) v).v).index) : -1; }
  /** 1 number, 2 string, 3 model value, 4 boolean, 5 set, 6 function, 0 not known. */
  static int kind(V v) {
    if (v instanceof V.Known) { Value x = ((V.Known) v).v; int a = Shape.atom(x); return a != 0 ? a : x instanceof BoolValue ? 4 : x instanceof TupleValue || x instanceof RecordValue || x instanceof FcnRcdValue ? 6 : x instanceof SetEnumValue || x instanceof IntervalValue ? 5 : 0; }
    return v instanceof V.Int ? 1 : v instanceof V.Str ? 2 : v instanceof V.Mod ? 3 : v instanceof V.Bool ? 4 : v instanceof V.Set || v instanceof V.One || v instanceof V.Range ? 5 : v instanceof V.Fcn || v instanceof V.Seq ? 6 : 0;
  }
  private static final Questions.Does EQUAL = v -> v[0].equals(v[1]) ? BoolValue.ValTrue : BoolValue.ValFalse, MEMBER = v -> v[1].member(v[0]) ? BoolValue.ValTrue : BoolValue.ValFalse,
      SUBSET = v -> v[0] instanceof Enumerable ? ((Enumerable) v[0]).isSubsetEq(v[1]) : null;
  private V listed(V v) { return v instanceof V.Lam ? all((V.Lam) v) : v; }
  /** Whether two values are equal. Asks where TLC can't compare them. */
  int equal(V a, V b) {
    V x = listed(a), y = listed(b); int[] r = {0};
    if (!(x instanceof V.Any || y instanceof V.Any || open(x) || open(y)) && code.attempt(() -> r[0] = equals(x, y))) return r[0];
    if (opens(x) || opens(y)) return q.ask(this, "=", Questions.BOOL, EQUAL, x, y);
    if (x instanceof V.Any && y instanceof V.Set || x instanceof V.Set && y instanceof V.Any) {
      V.Any u = (V.Any) (x instanceof V.Any ? x : y); V.Set v = (V.Set) (x instanceof V.Any ? y : x);
      return lazily(q.inside(code, v.list, u.r, 1), () -> { V.Set w = over(u, v.list, false); int k = code.constant(1); for (int i = 0; i < w.w.length; i++) k = code.and(k, code.op(Code.EQ, w.w[i], v.w[i])); return k; }, 0);
    }
    // Values with the same class are equal. For two others TLC says that they are not, or it can't compare them.
    int i = box(x), j = box(y), low = code.constant(0xFFFFFFFFL), k = code.op(Code.EQ, code.op(Code.AND, i, low), code.op(Code.AND, j, low));
    return lazily(code.not(k), () -> q.ask(this, "=", Questions.BOOL, EQUAL, new V.Any(i), new V.Any(j)), 1);
  }
  private int equals(V a, V b) {
    if (a instanceof V.Known && b instanceof V.Known) { Value x = ((V.Known) a).v, y = ((V.Known) b).v; if (interval(a) != interval(b) && (Shape.long_(x) || Shape.long_(y))) throw ask("a long interval"); try { return code.constant(x.equals(y) ? 1 : 0); } catch (RuntimeException e) { throw ask("values that can't be compared", true); } }
    int k = kind(a), l = kind(b);
    if (k == 0 || l == 0) throw ask("values that can't be compared");
    if (k != l) { if (k == 3 || l == 3) { few(a); few(b); return code.constant(0); } throw ask("values that can't be compared", true); }
    if (k == 1) return code.op(Code.EQ, num(a), num(b));
    if (k == 2) return code.op(Code.EQ, name(a), name(b));
    if (k == 3) return code.op(Code.EQ, mod(a), mod(b));
    if (k == 4) return code.op(Code.EQ, bool(a), bool(b));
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
    for (int i = 0; i < f.vals.length; i++) { int j = i; int q = r; r = lazily(q, () -> equal(f.vals[j], g.vals[j]), 0); }
    return r;
  }
  /** TLC counts the members of an interval in 32 bits, and fails if there are more. */
  void countable(V.Range r) { code.need(code.op(Code.LT, code.op(Code.SUB, r.hi, r.lo), code.constant(Integer.MAX_VALUE)), "an interval that TLC finds too long"); }
  V pack(V.Fcn f) { for (V v : f.vals) if (!(v instanceof V.Known)) return f; return known(V2.build(f, null, null)); }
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
  private int bit(int bits, int i) { return code.op(Code.AND, code.op(Code.SHR, bits, i), code.constant(1)); }
  /** Whether member number i of the list is there. */
  private int bit(V.Set s, int i) { return bit(s.w[i / V.EACH], code.constant(i % V.EACH)); }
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
    int[] r = new int[l.length]; if (a instanceof V.Known) { int p = place(l, ((V.Known) a).v); for (int i = 0; i < r.length; i++) r[i] = code.constant(i == p ? 1 : 0); return r; }
    if (a instanceof V.Any) { int p = q.index(code, l, ((V.Any) a).r); for (int i = 0; i < r.length; i++) r[i] = code.op(Code.EQ, p, code.constant(V.place(i))); return r; }
    for (int i = 0; i < r.length; i++) r[i] = equal(a, known(l[i])); return r;
  }

  int member(V a, V s) {
    V x = listed(a); int[] r = {0};
    if (!(x instanceof V.Any || s instanceof V.Any) && code.attempt(() -> r[0] = contains(x, s))) return r[0];
    if (x instanceof V.Any && s instanceof V.Filter) return within(x, (V.Filter) s);
    if (x instanceof V.Any && !open(s) && !(s instanceof V.Any) && !interval(s)) { V.Set t = set(s); if (t != null) { int p = q.index(code, t.list, ((V.Any) x).r); return lazily(code.not(code.op(Code.LT, p, code.constant(0))), () -> at(t, p), 0); } }
    return q.ask(this, "in", Questions.BOOL, MEMBER, x, s);
  }
  /** A filter of a set that is not listed: first the set, then the condition. */
  private int within(V x, V.Filter f) { return lazily(member(x, f.set), () -> truth(f.expr.getArgs()[0], bind(f.expr, 0, f.scope, x), f.s0, f.s1), 0); }
  private int contains(V x, V s) {
    if (s instanceof V.Filter) return within(x, (V.Filter) s);
    if (s instanceof V.One) return equal(x, ((V.One) s).of);
    if (s instanceof V.Lots) {
      V.Lots w = (V.Lots) s; V[] p = w.parts;
      switch (w.kind) {
        case V.Lots.SEQUENCES: {
          if (kind(x) != 6) throw ask("a member of a set of sequences");
          V.Seq q = seq(x); int r = code.constant(1);
          for (int i = 0; i < q.vals.length; i++) { int j = i, k = r; r = code.and(k, lazily(code.and(k, code.op(Code.LT, code.constant(i), q.len)), () -> member(q.vals[j], p[0]), 1)); }
          return r;
        }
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
      if (f.dom.length > 0 && !Shape.all(f.dom)) throw ask("a domain");
      return lazily(equal(known(d), p[0]), () -> each(f.vals, i -> p[1], 0), 0);
    }
    if (s instanceof V.Range && kind(x) == 1) { V.Range r = (V.Range) s; int n = num(x); return code.and(code.not(code.op(Code.LT, n, r.lo)), code.not(code.op(Code.LT, r.hi, n))); }
    if (s instanceof V.Range) throw ask("a member of an interval");
    if (s instanceof V.Known || s instanceof V.Other) {
      Value v = value(s);
      if (s instanceof V.Known && x instanceof V.Known) { if (v instanceof SetEnumValue) comparable(new Value[] {((V.Known) x).v}, members(v)); try { return code.constant(v.member(((V.Known) x).v) ? 1 : 0); } catch (RuntimeException e) { throw ask("a member that can't be decided", true); } }
      int k = kind(x);
      if (v instanceof IntervalValue) { IntervalValue i = (IntervalValue) v; if (k == 3) return code.constant(0); if (k != 1) { if (i.low > i.high) return code.constant(0); throw ask("not a number in an interval", true); } int n = num(x); return code.and(code.not(code.op(Code.LT, n, code.constant(i.low))), code.not(code.op(Code.LT, code.constant(i.high), n))); }
      if (v instanceof UserValue) {
        String n = v.toString();
        if (k == 1 && n.equals("Nat")) return code.not(code.op(Code.LT, num(x), code.constant(0)));
        if (k == 1 && n.equals("Int") || k == 2 && n.equals("STRING")) return code.constant(1);
        throw ask("a member of " + n);
      }
      if (v instanceof SubsetValue && !(v instanceof KSubsetValue)) return subset(x, known(((SubsetValue) v).set));
      if (v instanceof SetOfFcnsValue && k == 6) {
        V.Fcn f = fcn(x); Value d = ((SetOfFcnsValue) v).domain; int r; if (!plain(d)) throw ask("a domain");
        if (f.dom.length > 0 && !Shape.all(f.dom)) throw ask("a domain");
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

  int subset(V a, V b) {
    int[] r = {0}; if (a instanceof V.One) return member(((V.One) a).of, b);
    if (!(a instanceof V.Any || b instanceof V.Any || open(a)) && code.attempt(most(false), () -> r[0] = inside(a, b))) return r[0];
    if (a instanceof V.Set && b instanceof V.Any) return empty(less((V.Set) a, over((V.Any) b, ((V.Set) a).list, false)));
    if (a instanceof V.Any && b instanceof V.Set) { V.Set y = (V.Set) b; return lazily(q.inside(code, y.list, ((V.Any) a).r, 0), () -> empty(less(over((V.Any) a, y.list, false), y)), 0); }
    return q.ask(this, "sub", Questions.BOOL, SUBSET, a, b);
  }
  private int empty(V.Set s) { int r = code.constant(1); for (int w : s.w) r = code.and(r, code.op(Code.EQ, w, code.constant(0))); return r; }
  private int inside(V a, V b) {
    if (a instanceof V.Known && b instanceof V.Known) { comparable(members(((V.Known) a).v), members(((V.Known) b).v)); try { return code.constant(((BoolValue) ((Enumerable) ((V.Known) a).v).isSubsetEq(((V.Known) b).v)).val ? 1 : 0); } catch (RuntimeException e) { throw ask("sets that can't be compared"); } }
    V.Set s = set(a);
    if (s == null) throw ask("a subset of a set that is not known");
    if (b instanceof V.Set) { V.Set t = (V.Set) b; Value[] j = terms.lists.join(s.list, t.list); if (j != null) { int[] x = move(s, j), y = move(t, j); int r = code.constant(1); for (int i = 0; i < x.length; i++) r = code.and(r, code.op(Code.EQ, code.op(Code.AND, x[i], code.op(Code.XOR, y[i], code.constant(-1))), code.constant(0))); return r; } }
    int r = code.constant(1);
    for (int i = 0; i < s.list.length; i++) { int j = i, q = r; r = lazily(q, () -> { int in = bit(s, j); return lazily(in, () -> member(known(s.list[j]), b), 1); }, 0); }
    return r;
  }
  static Value reduce(int op, Value a, Value b) {
    if (op == OPCODE_setdiff) return a instanceof Reducible ? ((Reducible) a).diff(b) : new SetDiffValue(a, b);
    if (op == OPCODE_cap) return a instanceof Reducible ? ((Reducible) a).cap(b) : b instanceof Reducible ? ((Reducible) b).cap(a) : new SetCapValue(a, b);
    return a instanceof Reducible ? ((Reducible) a).cup(b) : b instanceof Reducible ? ((Reducible) b).cup(a) : new SetCupValue(a, b);
  }
  V sets(int op, V a, V b) {
    if (kind(a) != 5 && !(a instanceof V.Any) && !open(a) || a instanceof V.Lam) throw ask("no set", true);
    // TLC keeps it as it was written if one of them is not listed, but takes the members out of a list one by one: for \cap out of the second one if only that is a list.
    if (open(a) ? op != OPCODE_cap || open(b) || reduced(a) != 0 : open(b) && op == OPCODE_cup) return soon(new V.Lots(op == OPCODE_cup ? V.Lots.CUP : op == OPCODE_cap ? V.Lots.CAP : V.Lots.DIFF, new V[] {a, b}, null));
    // One member more or less. If there is no place for it, the state that gets it has to be made by TLC first.
    if (b instanceof V.One && a instanceof V.Set) { int p = q.index(code, ((V.Set) a).list, box(((V.One) b).of)), in = code.not(code.op(Code.LT, p, code.constant(0))); if (op == OPCODE_cup) { code.need(in, NEW); return with((V.Set) a, p, true); } return choose(in, () -> op == OPCODE_setdiff ? with((V.Set) a, p, false) : and((V.Set) a, with(new V.Set(((V.Set) a).list, none(((V.Set) a).list.length)), p, true)), () -> op == OPCODE_setdiff ? a : new V.Set(((V.Set) a).list, none(((V.Set) a).list.length))); }
    if (a instanceof V.One && b instanceof V.Set && op == OPCODE_cup) return sets(op, b, a);
    V[] r = {null}; if (!(a instanceof V.Any || b instanceof V.Any) && code.attempt(() -> r[0] = joined(op, a, b))) return r[0];
    // The members of the result are those of the first set, or equal and written in the same way.
    if (op != OPCODE_cup && a instanceof V.Set && b instanceof V.Any) { V.Set x = (V.Set) a, y = over((V.Any) b, x.list, false); return op == OPCODE_cap ? and(x, y) : less(x, y); }
    if (op == OPCODE_cap && a instanceof V.Any && b instanceof V.Set) return and((V.Set) b, over((V.Any) a, ((V.Set) b).list, false));
    return made("s" + op, Questions.ANY, v -> reduce(op, v[0], v[1]), a, b);
  }
  private V.Set less(V.Set a, V.Set b) { int[] w = new int[a.w.length]; for (int i = 0; i < w.length; i++) w[i] = code.op(Code.AND, a.w[i], code.op(Code.XOR, b.w[i], code.constant(-1))); return new V.Set(a.list, w); }
  /** The bits of a set of which only the number is known. `all`: all of its members must have a place, and it must be no interval, because it goes on as this list. */
  private V.Set over(V.Any b, Value[] l, boolean all) { if (all) code.need(q.inside(code, l, b.r, 2), NEW); int[] w = new int[V.words(l.length)]; for (int j = 0; j < w.length; j++) w[j] = q.bits(code, l, b.r, j); return new V.Set(l, w); }
  /** The union of two sets, for a variable whose sets have this list. Null if there is no such way. */
  private V.Set both(V a, V b, Value[] l) {
    if (!(a instanceof V.Any || b instanceof V.Any)) return null; V.Set[] r = {null}; if (code.attempt(() -> { V.Set x = on(a, l), y = on(b, l); int[] w = new int[x.w.length]; for (int i = 0; i < w.length; i++) w[i] = code.op(Code.OR, x.w[i], y.w[i]); r[0] = new V.Set(l, w); })) return r[0]; return null;
  }
  private V.Set on(V v, Value[] l) { if (v instanceof V.Any) return over((V.Any) v, l, true); if (v instanceof V.One) return (V.Set) fit(v, sets(l)); V.Set s = v instanceof V.Set || v instanceof V.Known || v instanceof V.Range ? set(v) : null; if (s == null || interval(v) && s.list.length > 0) throw ask("a set that is not known"); return spread(s, l); }
  private static Shape sets(Value[] l) { Shape s = new Shape(Shape.SET); s.list = l; return s; }
  private V.Set and(V.Set a, V.Set b) { int[] w = new int[a.w.length]; for (int i = 0; i < w.length; i++) w[i] = code.op(Code.AND, a.w[i], b.w[i]); return new V.Set(a.list, w); }
  private V joined(int op, V a, V b) {
    if (a instanceof V.Known && b instanceof V.Known) {
      try {
        Value x = ((V.Known) a).v, y = ((V.Known) b).v;
        comparable(members(x), members(y));
        if (x instanceof Reducible && y instanceof Reducible) { Value r = op == OPCODE_cup ? ((Reducible) x).cup(y) : op == OPCODE_cap ? ((Reducible) x).cap(y) : ((Reducible) x).diff(y); r.normalize(); return known(r); }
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
  V enumerated(V[] v) {
    V[] r = {null}; boolean any = false; for (V x : v) { any |= x instanceof V.Any; if (opens(x)) return new V.Lots(V.Lots.SET, v, null); }
    if (!any && code.attempt(() -> r[0] = listed(v))) return r[0] != null ? r[0] : new V.Lots(V.Lots.SET, v, null); if (v.length == 1) return new V.One(listed(v[0]));
    return made("set", Questions.ANY, l -> new SetEnumValue(l.clone(), false), v);
  }
  /** Null if TLC would lose something by sorting it: then it stays as it was written, see `Questions.hides`. */
  private V listed(V[] v) {
    boolean all = true;
    for (V x : v) all &= x instanceof V.Known;
    if (all) { Value[] l = new Value[v.length]; for (int i = 0; i < l.length; i++) l[i] = ((V.Known) v[i]).v; comparable(l, l); try { SetEnumValue s = (SetEnumValue) new SetEnumValue(l, false).normalize(); return Questions.hides(l, s) ? null : known(s); } catch (RuntimeException e) { throw ask("a set that can't be put in order"); } }
    List<Value> m = new ArrayList<>(); for (V x : v) m.addAll(may(x)); Value[] l = terms.lists.from(m); if (l == null || l.length > 63) throw ask("a set of values that are not known");
    if (Questions.hides(m.toArray(new Value[0]), new SetEnumValue(l, true))) return null;
    int[] r = none(l.length); for (V x : v) { int[] w = which(x, l); for (int i = 0; i < l.length; i++) put(r, i, w[i]); }
    return new V.Set(l, r);
  }
  /** All values that a description may stand for. */
  List<Value> may(V x) {
    if (x instanceof V.Known) { if (!Shape.fits(((V.Known) x).v, ((V.Known) x).v)) throw ask("a set of values that are not known"); return Arrays.asList(((V.Known) x).v); }
    if (x instanceof V.Bool) return Arrays.asList(BoolValue.ValFalse, BoolValue.ValTrue);
    if (x instanceof V.Int) { long[] s = code.span(((V.Int) x).r); if (s == null || s[1] - s[0] > 24) throw ask("a set of values that are not known"); List<Value> l = new ArrayList<>(); for (long i = s[0]; i <= s[1]; i++) l.add(IntValue.gen((int) i)); return l; }
    if (x instanceof V.Fcn && ((V.Fcn) x).kind != V.INTERVAL && ((V.Fcn) x).kind != V.FUNCTION) { V.Fcn f = (V.Fcn) x; List<V[]> l = new ArrayList<>(); l.add(new V[0]); for (V y : f.vals) { List<V[]> n = new ArrayList<>(); for (V[] a : l) for (Value w : may(y)) { V[] b = Arrays.copyOf(a, a.length + 1); b[a.length] = known(w); n.add(b); if (n.size() > 63) throw ask("a set of values that are not known"); } l = n; } List<Value> r = new ArrayList<>(); for (V[] a : l) r.add(V2.build(new V.Fcn(f.kind, f.dom, a), null, null)); return r; }
    throw ask("a set of values that are not known");
  }
  V union(V s) {
    V[] r = {null}; if (s instanceof V.Lam || kind(s) != 0 && kind(s) != 5) throw ask("no set", true);
    if (kind(s) == 5 && !interval(s) && code.attempt(() -> r[0] = joined(s))) return r[0];
    return soon(new V.Lots(V.Lots.UNION, new V[] {s}, null)); // TLC lists it at once if all sets in it are listed, and none of them is an interval; and never the union of an interval, not even of an empty one
  }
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
      return super.at(m == 1 ? bit : code.op(Code.ADD, code.op(Code.MUL, word, code.constant(V.EACH)), bit));
    }
  }
  private final class Single extends Bound { final V v; Single(V v) { this.v = v; } @Override int size() { return 1; } @Override V value(int i) { return v; } @Override int count() { return code.constant(1); } @Override V at(int i) { return v; } }
  private final class Numbers extends Bound {
    final V.Range r; final int n; Numbers(V.Range r) { this.r = r; int k = span(r); n = k > 200 ? -1 : k; }
    @Override int size() { return n; }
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
  /** How TLC goes through a set in its own order. */
  private Bound through(V s) {
    if (s instanceof V.Lam || kind(s) != 0 && kind(s) != 5) throw ask("a set that can't be listed", true);
    if (s instanceof V.Any) return new Places(((V.Any) s).r);
    if (s instanceof V.Set) return new Members((V.Set) s); if (s instanceof V.One) return new Single(((V.One) s).of);
    if (s instanceof V.Range) return new Numbers((V.Range) s);
    if (s instanceof V.Known) { Value v = ((V.Known) s).v; if (v instanceof IntervalValue) return new Numbers(range(s)); return new Listed(((SetEnumValue) v).elems.toArray()); }
    if (s instanceof V.Lots && ((V.Lots) s).kind == V.Lots.SUBSETS) { V p = ((V.Lots) s).parts[0]; V.Set t = p instanceof V.Set || p instanceof V.Range ? set(p) : null; if (t != null && t.list.length <= 5) return new Subsets(t); }
    if (s instanceof V.Other && value(s) instanceof UserValue) throw ask("a set that can't be listed", true);
    V l = of(q.ask(this, "list", Questions.LIST, v -> v[0], s), Questions.ANY); if (l instanceof V.Any) return new Places(((V.Any) l).r);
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
  private Terms.Question bits(long[] l) { return masks.computeIfAbsent(Arrays.toString(l), k -> forms.sure((a, b) -> l[(int) a])); }
  private final Map<String, Terms.Question> masks = new HashMap<>();
  /** One name, or the names for the parts of a tuple, with what they go through. */
  private static final class Name { final FormalParamNode[] names; final boolean split; final Bound bound; Name(FormalParamNode[] n, boolean s, Bound b) { names = n; split = s; bound = b == null ? null : b.own(); } }
  /** The sets of a quantifier. TLC works all of them out before it goes through the first one. */
  private V[] domains(OpApplNode e, Scope c, V[] s0, V[] s1) { if (e == top && c == topIn && given != null) return given; ExprNode[] d = e.getBdedQuantBounds(); V[] r = new V[d.length]; for (int i = 0; i < r.length; i++) r[i] = eval(d[i], c, s0, s1); return r; }
  private List<Name> bounds(OpApplNode e, V[] d) {
    FormalParamNode[][] f = e.getBdedQuantSymbolLists(); boolean[] tuple = e.isBdedQuantATuple(); List<Name> l = new ArrayList<>();
    for (int i = 0; i < f.length; i++) { Bound b = through(d[i]); if (tuple[i]) l.add(new Name(f[i], true, b)); else for (FormalParamNode x : f[i]) l.add(new Name(new FormalParamNode[] {x}, false, b)); }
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
  private V[] tupled(V a, int n) {
    if (a instanceof V.Any) { V[] l = new V[n]; for (int i = 0; i < n; i++) l[i] = new V.Any(q.part(code, ((V.Any) a).r, n, i)); return l; }
    V.Fcn t = tuple(a); if (t == null || t.vals.length != n) throw ask("a tuple of names"); return t.vals;
  }
  /** How many bindings there are if all sets are lists that are known; else a large number. */
  private static long size(List<Name> l) { long n = 1; for (Name x : l) { int k = x.bound.size(); if (k < 0) return Long.MAX_VALUE; n *= k; if (n > 1 << 20) return Long.MAX_VALUE; } return n; }
  private interface To { void at(Scope s, int in); }
  /**
   * Goes through all bindings as TLC does: the first name fastest. Where `count` has no register for a name, each value gets code of its own; else there is a loop. `in`: whether a binding is
   * there.
   */
  private void walk(List<Name> b, int k, Scope c, int in, Integer[] count, To then) {
    if (k < 0) { then.at(c, in); return; }
    Name x = b.get(k);
    if (count[k] == null) { int from = code.size; for (int i = 0; i < x.bound.size(); i++) { code.room(from, i, x.bound.size()); int t = code.and(in, x.bound.there(i)); if (!code.is(t, 0)) walk(b, k - 1, bind(c, x, x.bound.value(i)), t, count, then); } return; }
    x.bound.start(); code.loop(count[k], i -> code.when(code.and(in, x.bound.here(i)), () -> walk(b, k - 1, bind(c, x, x.bound.at(i)), code.constant(1), count, then)));
  }
  /** The same with as much written out as there is room for. */
  private void walk(OpApplNode e, List<Name> b, Scope c, boolean action, To then) {
    int n = b.size(); long all = 1; boolean less = false; for (Name x : b) if (x.bound.size() >= 0) { all = Math.min(1 << 20, all * x.bound.size()); less |= x.bound.size() > 1; }
    Runnable loop = () -> { Integer[] k = new Integer[n]; for (int i = 0; i < n; i++) if (b.get(i).bound.size() < 0 || b.get(i).bound.size() > 1) k[i] = b.get(i).bound.count(); walk(b, n - 1, c, code.constant(1), k, then); };
    if (less && all <= 5000) out(2 * e.getUid() + 1, action, () -> { Integer[] k = new Integer[n]; for (int i = 0; i < n; i++) if (b.get(i).bound.size() < 0) k[i] = b.get(i).bound.count(); walk(b, n - 1, c, code.constant(1), k, then); }, loop); else loop.run();
  }
  private void way(int in, Runnable r) { if (code.is(in, 1)) alone(r); else code.when(in, r); }
  /** \E x \in S : A as an action. */
  void each(OpApplNode e, Scope c, V[] s0, V[] s1, Consumer<Scope> then) { walk(e, bounds(e, domains(e, c, s0, s1)), c, true, (s, in) -> way(in, () -> then.accept(s))); }

  /** `e`: a number for the expression, see `Notes`. Writes each case out if there is room for that, else a loop. But a loop in which TLC works something out for many words takes longer than long code. Answers whether each case is written out. */
  private boolean out(int e, boolean action, Runnable cases, Runnable loop) {
    if (notes.only(Notes.LATE, e, Notes.CASES, Notes.LATE)) { loop.run(); notes.add(Notes.LATE, e); return false; } if (notes.only(Notes.LARGE, e, Notes.CASES, Notes.LATE) && code.attempt(10 * most(action), cases)) { notes.add(Notes.LARGE, e); return true; }
    if (!notes.only(Notes.LOOP, e, Notes.CASES, Notes.LATE) && code.attempt(most(action), cases)) { notes.add(Notes.CASES, e); return true; }
    boolean room = hard == 0 && (code.why == Code.LONG || notes.only(Notes.LOOP, e, Notes.CASES, Notes.LATE)); int h = code.heavy; if (code.attempt(() -> { loop.run(); if (room && code.heavy > h) throw HEAVY; })) { notes.add(Notes.LOOP, e); return false; }
    if (code.why != HEAVY) throw code.why; if (code.attempt(10 * most(action), cases)) { notes.add(Notes.LARGE, e); return true; } loop.run(); notes.add(Notes.LATE, e); return false;
  }
  private static final Code.Ask HEAVY = ask("a loop with long questions");
  /** What TLC makes of the whole expression, if it reads so little that this is less work than to go through the sets here. */
  private V few(OpApplNode e, Scope c, V[] s0, V[] s1, int want, V[] d) { return e != top && q.few(this, e, c, s0, s1, e.getBdedQuantBounds(), d) ? recalled(e, c, s0, s1, want, ask("something that TLC has to do"), e.getBdedQuantBounds(), d) : null; }
  /** \E or \A: TLC stops at the first member that decides, so what comes later can't fail. */
  private V any(OpApplNode e, Scope c, V[] s0, V[] s1, boolean all) {
    V k = tried(e, c, s0, s1); if (k != null) return k; V[] d = domains(e, c, s0, s1); k = few(e, c, s0, s1, Questions.BOOL, d); if (k != null) return k;
    List<Name> b = bounds(e, d); SemanticNode body = e.getArgs()[0]; int[] r = {0}; int first = all ? 1 : 0;
    Runnable loop = () -> { int x = code.cell(code.constant(first)); walk(e, b, c, false, (s, in) -> code.when(code.and(in, open(x, all)), () -> code.set(x, truth(body, s, s0, s1)))); r[0] = flag(x); };
    if (size(b) > 5000) loop.run(); else out(2 * e.getUid(), false, () -> {
      r[0] = code.constant(first); boolean[] any = {false};
      walk(b, b.size() - 1, c, code.constant(1), new Integer[b.size()], (s, in) -> {
        Reg one = () -> lazily(in, () -> truth(body, s, s0, s1), first);
        if (!any[0]) { any[0] = true; r[0] = one.get(); return; } int q = r[0]; r[0] = lazily(all ? q : code.not(q), one, 1 - first);
      });
    }, loop);
    return new V.Bool(r[0]);
  }
  private int flag(int cell) { int r = code.get(cell); code.span(r, 0, 1); return r; }
  private int open(int cell, boolean all) { return all ? flag(cell) : code.not(flag(cell)); }
  V filter(OpApplNode e, Scope c, V[] s0, V[] s1) {
    V k = tried(e, c, s0, s1); if (k != null) return k;
    V[] d = domains(e, c, s0, s1); V s = d[0]; if (open(s)) return soon(new V.Filter(e, c, s0, s1, s));
    k = few(e, c, s0, s1, Questions.ANY, d); if (k != null) return k;
    SemanticNode p = e.getArgs()[0]; V.Set t = s instanceof V.Set || s instanceof V.Known || s instanceof V.Range ? set(s) : null; if (t != null) return filter(e, c, s0, s1, t);
    Bound b = through(s); int[] r = {0};
    int[] x = {0}; Runnable loop = () -> { int n = b.count(); x[0] = code.cell(code.constant(0)); b.start(); code.loop(n, i -> code.when(b.here(i), () -> code.set(x[0], code.op(Code.OR, code.get(x[0]), code.op(Code.SHL, truth(p, bind(e, 0, c, b.at(i)), s0, s1), i))))); r[0] = code.get(x[0]); };
    return choose(code.op(Code.LT, b.count(), code.constant(64)), () -> { loop.run(); return new V.Any(q.some(code, box(s), r[0])); }, () -> {
      int l = code.cell(code.constant(Questions.NIL)), n = b.count(); b.start(); code.loop(n, i -> code.when(b.here(i), () -> { V v = b.at(i); code.when(truth(p, bind(e, 0, c, v), s0, s1), () -> code.set(l, code.pair(code.get(l), box(v)))); })); return new V.Any(q.ordered(code, code.get(l)));
    });
  }
  private V filter(OpApplNode e, Scope c, V[] s0, V[] s1, V.Set t) {
    SemanticNode p = e.getArgs()[0]; int m = t.w.length; int[][] r = {null};
    out(2 * e.getUid(), false, () -> { r[0] = none(t.list.length); int from = code.size; for (int i = 0; i < t.list.length; i++) { code.room(from, i, t.list.length); int in = bit(t, i); if (code.is(in, 0)) continue; Scope n = bind(e, 0, c, known(t.list[i])); put(r[0], i, lazily(in, () -> truth(p, n, s0, s1), 0)); } }, () -> {
      Members b = new Members(t); int n = b.count(); int[] x = new int[m]; for (int j = 0; j < m; j++) x[j] = code.cell(code.constant(0)); b.start();
      code.loop(n, i -> { V v = b.at(i); int w = b.word, one = b.bit, k = code.op(Code.SHL, truth(p, bind(e, 0, c, v), s0, s1), one); for (int j = 0; j < m; j++) code.set(x[j], code.op(Code.OR, code.get(x[j]), m == 1 ? k : code.pick(code.op(Code.EQ, w, code.constant(j)), k, code.constant(0)))); });
      r[0] = new int[m]; for (int j = 0; j < m; j++) r[0][j] = code.get(x[j]);
    });
    return new V.Set(t.list, r[0]);
  }
  /** {e : x \in S} */
  V map(OpApplNode e, Scope c, V[] s0, V[] s1) {
    V k = tried(e, c, s0, s1); if (k != null) return k; V[] d = domains(e, c, s0, s1); k = few(e, c, s0, s1, Questions.ANY, d); if (k != null) return k;
    List<Name> b = bounds(e, d); SemanticNode body = e.getArgs()[0]; V[] r = {null};
    if (size(b) <= 600 && code.attempt(most(false), () -> r[0] = image(b, c, body, s0, s1))) return r[0];
    boolean[] open = {false}; int[] x = {0};
    if (code.attempt(() -> {
      x[0] = code.cell(code.constant(Questions.NIL)); walk(e, b, c, false, (s, in) -> code.when(in, () -> { V v = eval(body, s, s0, s1); if (opens(v)) { open[0] = true; return; } int w = box(v); code.set(x[0], code.pair(code.get(x[0]), w)); }));
      if (open[0]) throw ask("values that TLC does not list"); x[0] = q.set(code, code.get(x[0]));
    })) return new V.Any(x[0]);
    if (open[0]) return later(e, c, s0, s1); throw code.why;
  }
  /** Something that TLC works out here, but not all that is in it: so that is done each time that somebody looks at it. */
  private V later(OpApplNode e, Scope c, V[] s0, V[] s1) { V v = new V.Open(e, c, s0, s1, control()); fine(v); return v; }
  /** The same if each value is known. */
  private V image(List<Name> b, Scope c, SemanticNode body, V[] s0, V[] s1) {
    List<Value> v = new ArrayList<>(); List<Integer> there = new ArrayList<>();
    walk(b, b.size() - 1, c, code.constant(1), new Integer[b.size()], (s, in) -> {
      V[] r = {null}; List<Code.Ins> l = code.block(() -> r[0] = eval(body, s, s0, s1));
      if (!Code.simple(l) || !(r[0] instanceof V.Known) || !Shape.fits(((V.Known) r[0]).v, ((V.Known) r[0]).v)) throw ask("a set of values that are not known");
      code.cur.addAll(l); v.add(((V.Known) r[0]).v); there.add(in);
    });
    Value[] all = terms.lists.from(v); if (all == null) throw ask("a set that can't be put in order");
    int[] r = none(all.length); for (int i = 0; i < v.size(); i++) put(r, place(all, v.get(i)), there.get(i));
    return new V.Set(all, r);
  }
  /** CHOOSE x \in S : p, the first one in TLC's order. */
  V first(OpApplNode e, Scope c, V[] s0, V[] s1) {
    V k = tried(e, c, s0, s1); if (k != null) return k; V[] d = domains(e, c, s0, s1); k = few(e, c, s0, s1, Questions.ANY, d); if (k != null) return k;
    Bound b = through(d[0]); V[] r = {null}; Runnable loop = () -> r[0] = search(e, c, b, s0, s1); if (b.size() >= 0 && b.size() <= 64) out(2 * e.getUid(), false, () -> r[0] = first(e, c, b, 0, s0, s1), loop); else loop.run(); return r[0];
  }
  private V search(OpApplNode e, Scope c, Bound b, V[] s0, V[] s1) {
    int n = b.count(), found = code.cell(code.constant(0)), x = code.cell(code.constant(0)); V[] like = {null}; b.start();
    code.loop(n, i -> code.when(code.and(b.here(i), open(found, false)), () -> { V m = b.at(i); like[0] = m; int w = V2.registers(m, new ArrayList<>()).get(0); code.when(truth(e.getArgs()[0], bind(e, 0, c, m), s0, s1), () -> { code.set(x, w); code.set(found, code.constant(1)); }); }));
    code.need(flag(found), "CHOOSE without a value"); if (like[0] == null) throw ask("CHOOSE from an empty set", true); return V2.renumber(like[0], new int[] {code.get(x)});
  }
  private V first(OpApplNode e, Scope c, Bound b, int i, V[] s0, V[] s1) {
    if (i == b.size()) throw ask("CHOOSE without a value", true);
    V m = b.value(i); Scope t = bind(e, 0, c, m); int in = b.there(i); if (code.is(in, 0)) return first(e, c, b, i + 1, s0, s1);
    int k = lazily(in, () -> truth(e.getArgs()[0], t, s0, s1), 0);
    return choose(k, () -> m, () -> first(e, c, b, i + 1, s0, s1));
  }

  /** The set on the right of x' \in S. TLC takes its members as they come, so it has to be listed already, or TLC finds them in the same order. */
  private V ordered(SemanticNode e, Scope c, V[] s0, V[] s1) {
    V s = eval(e, c, s0, s1); if (!open(s) || s instanceof V.Other || s instanceof V.Lots && ((V.Lots) s).kind == V.Lots.SUBSETS && !open(((V.Lots) s).parts[0])) return s;
    return of(q.ask(this, "order", Questions.ORDER, v -> v[0], s), Questions.ANY);
  }
  /** The members of a set for x' \in S, one next state for each. */
  void elements(V s, Consumer<V> then) {
    if (s instanceof V.Other && !(value(s) instanceof Enumerable)) throw ask("a set that can't be listed", true);
    Bound b; if (s instanceof V.Other) { List<Value> l = list(value(s), false); b = new Listed(l.toArray(new Value[0])); } else b = through(s);
    if (b.size() == 1 && code.is(b.there(0), 1)) { then.accept(b.value(0)); return; }
    if (b.size() >= 0 && b.size() <= 5000 && code.attempt(most(true), () -> { for (int i = 0; i < b.size(); i++) { V v = b.value(i); way(b.there(i), () -> then.accept(v)); } })) return;
    int n = b.count(); b.start(); code.loop(n, i -> code.when(b.here(i), () -> alone(() -> then.accept(b.at(i)))));
  }
  /** A new object for the same set, without anything that TLC may have filled in or not. */
  static Value fresh(Value v) {
    if (plain(v)) return v;
    if (v instanceof SubsetValue && !(v instanceof KSubsetValue)) return new SubsetValue(fresh(((SubsetValue) v).set));
    if (v instanceof UnionValue) return new UnionValue(fresh(((UnionValue) v).set));
    if (v instanceof SetCupValue) return new SetCupValue(fresh(((SetCupValue) v).set1), fresh(((SetCupValue) v).set2));
    if (v instanceof SetCapValue) return new SetCapValue(fresh(((SetCapValue) v).set1), fresh(((SetCapValue) v).set2));
    if (v instanceof SetDiffValue) return new SetDiffValue(fresh(((SetDiffValue) v).set1), fresh(((SetDiffValue) v).set2));
    if (v instanceof SetOfFcnsValue) return new SetOfFcnsValue(fresh(((SetOfFcnsValue) v).domain), fresh(((SetOfFcnsValue) v).range));
    if (v instanceof SetOfRcdsValue) return new SetOfRcdsValue(((SetOfRcdsValue) v).names.clone(), fresh(((SetOfRcdsValue) v).values), true);
    if (v instanceof SetOfTuplesValue) return new SetOfTuplesValue(fresh(((SetOfTuplesValue) v).sets));
    if (v instanceof UserValue) return v;
    throw ask("a set that TLC may have listed or not");
  }
  private static Value[] fresh(Value[] l) { Value[] r = new Value[l.length]; for (int i = 0; i < r.length; i++) r[i] = fresh(l[i]); return r; }
  static List<Value> list(Value v, boolean sorted) {
    if (!plain(v)) {
      List<Value> l = take(fresh(v), sorted);
      // As TLC finds them now or after it has listed the set: that is only the same without duplicates, and in order.
      if (!sorted) for (int i = 1; i < l.size(); i++) if (!Shape.fits(l.get(i - 1), l.get(i)) || l.get(i - 1).compareTo(l.get(i)) >= 0) throw ask("a set in an order that can change");
      for (Value x : l) if (!plain(x)) throw ask("a member that is not listed");
      return l;
    }
    return take(v, sorted);
  }
  private static List<Value> take(Value v, boolean sorted) {
    List<Value> l = new ArrayList<>();
    if (v instanceof IntervalValue && many((IntervalValue) v, 1 << 16) || v instanceof SubsetValue && Shape.long_(((SubsetValue) v).set)) throw ask("a large set");
    try { ValueEnumeration n = sorted ? ((Enumerable) v).elements(Enumerable.Ordering.NORMALIZED) : ((Enumerable) v).elements(); Value x; while ((x = n.nextElement()) != null) { if (l.size() == 1 << 16) throw ask("a large set"); x.deepNormalize(); l.add(x); } } catch (Code.Ask e) { throw e; } catch (RuntimeException e) { throw ask("a set that can't be listed"); }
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
    if (keep) { made++; f.kept = true; } if (listed(f)) return all(f); if (!f.kept && !self) { boolean some = true; for (V d : f.doms) some &= reduced(d) != 0; if (some) fine(f); } return f;
  }
  /** Whether TLC makes a list of the values at once. */
  private static boolean listed(V.Lam f) { if (f.kept || f.self != null) return false; for (V d : f.doms) if (open(d) && !(d instanceof V.Other && ((V.Other) d).v instanceof Reducible)) return false; return true; }
  /** The names inside of a function: with itself, if it uses itself. */
  private static Scope inside(V.Lam f) { return f.self == null ? f.scope : f.scope.cons(f.self, f); }
  /** The same function with a list of its values. If one of them fails the code asks, also where TLC would not notice that. */
  private V all(V.Lam f) {
    if (f.list != null && f.in == code && code.there(f.at)) return f.list; boolean k = keep; keep = false; V v; try { v = list(f); } finally { keep = k; }
    f.list = v; f.in = code; f.at = code.list; return v;
  }
  private V list(V.Lam l) {
    for (V x : l.doms) if (open(x)) return new V.Any(q.ask(this, "list", Questions.ANY, v -> v[0].toFcnRcd(), l)); if (l.self != null) return new V.Any(q.ask(this, "list", Questions.ANY, v -> v[0].toFcnRcd(), l));
    V[] r = {null}; out(2 * l.expr.getUid(), false, () -> r[0] = written(l), () -> r[0] = chained(l)); return r[0];
  }
  private V chained(V.Lam l) {
    V k = few(l.expr, l.scope, l.s0, l.s1, Questions.ANY, l.doms); if (k != null) return k;
    List<Name> b = bounds(l.expr, l.doms); if (b.size() != 1) return recalled(l.expr, l.scope, l.s0, l.s1, Questions.ANY, ask("a function of several arguments"), l.expr.getBdedQuantBounds(), l.doms);
    // The members of a list come in the order of the domain. If some of them may not be there, their set is another one each time.
    Bound d = b.get(0).bound; int[] x = {0}; boolean[] open = {false}; SemanticNode body = l.expr.getArgs()[0];
    if (code.attempt(() -> {
      int n = d.count(); x[0] = code.cell(code.constant(Questions.NIL)); d.start(); code.loop(n, i -> code.when(d.here(i), () -> { V v = eval(body, bind(l.scope, b.get(0), d.at(i)), l.s0, l.s1); if (opens(v)) { open[0] = true; return; } int w = box(v); code.set(x[0], code.pair(code.get(x[0]), w)); }));
      if (open[0]) throw ask("values that TLC does not list"); x[0] = q.function(code, box(l.doms[0]), code.get(x[0]));
    })) return new V.Any(x[0]);
    if (open[0]) return later(l.expr, l.scope, l.s0, l.s1); throw code.why;
  }
  /** The same with code for each value, if the domain is known and small. */
  private V written(V.Lam l) {
    OpApplNode e = l.expr; Scope c = l.scope; V[] s0 = l.s0, s1 = l.s1; FormalParamNode[][] f = e.getBdedQuantSymbolLists(); boolean[] tuple = e.isBdedQuantATuple();
    if (f.length != 1 || f[0].length != 1 || tuple[0]) {
      List<Value[]> values = new ArrayList<>(); long size = 1;
      for (int i = 0; i < f.length; i++) { if (!(l.doms[i] instanceof V.Known || l.doms[i] instanceof V.Other) || !(value(l.doms[i]) instanceof Enumerable)) throw ask("a domain that is not known"); Value[] x = list(value(l.doms[i]), true).toArray(new Value[0]); for (int j = 0; j < (tuple[i] ? 1 : f[i].length); j++) { values.add(x); size *= x.length; } }
      if (size == 0 || size > 200) throw ask("a function of several arguments");
      int n = values.size(); int[] at = new int[n]; TreeMap<Value, V> m = new TreeMap<>((x, y) -> x.compareTo(y));
      int from = code.size; for (long k = 0; k < size; k++) {
        code.room(from, (int) k, (int) size);
        Value[] t = new Value[n]; for (int i = 0; i < n; i++) t[i] = values.get(i)[at[i]];
        Value a = n == 1 ? t[0] : new TupleValue(t); Shape g = l.goal != null && l.goal.kind == Shape.FCN && l.goal.parts.length > 0 ? l.goal.parts[0] : null; m.put(a, toward(g, () -> eval(e.getArgs()[0], bind(l, c, known(a)), s0, s1)));
        for (int i = 0; i < n; i++) { if (++at[i] < values.get(i).length) break; at[i] = 0; }
      }
      Value[] d = m.keySet().toArray(new Value[0]);
      if (!Shape.all(d)) throw ask("a domain");
      return pack(new V.Fcn(V.FUNCTION, d, m.values().toArray(new V[0])));
    }
    if (!(l.doms[0] instanceof V.Known)) throw ask("a domain that is not known");
    Value s = ((V.Known) l.doms[0]).v; Value[] d; int form = V.FUNCTION;
    if (s instanceof IntervalValue) { IntervalValue i = (IntervalValue) s; if (many(i, 200)) throw ask("a large domain"); d = V2.numbers(i.low, i.size()); form = V.INTERVAL; if (d.length == 0) throw ask("an empty domain"); }
    else if (s instanceof SetEnumValue) { d = Shape.elements((SetEnumValue) s); if (d.length == 0 || d.length > 200 || !Shape.all(d)) throw ask("a domain"); }
    else throw ask("a domain");
    V[] v = new V[d.length];
    int from = code.size; for (int i = 0; i < v.length; i++) { code.room(from, i, v.length); int j = i; v[i] = toward(l.goal != null && l.goal.kind == Shape.FCN && l.goal.parts.length == v.length ? l.goal.parts[i] : null, () -> eval(e.getArgs()[0], c.cons(f[0][0], known(d[j])), s0, s1)); }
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
  V domain(V f) {
    if (f instanceof V.Seq) return new V.Range(code.constant(1), seq(f).len); if (f instanceof V.Lam) return domain((V.Lam) f);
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
  V at(V f, V a) {
    if (f instanceof V.Lam) return apply((V.Lam) f, a);
    V x = listed(a); V[] r = {null}; if (kind(f) != 6 && !(f instanceof V.Any || f instanceof V.Open)) throw ask("not a function", kind(f) != 0);
    if (!(f instanceof V.Any || f instanceof V.Open) && code.attempt(() -> r[0] = value(f, x))) return r[0];
    return made("at", Questions.ANY, APPLY, f, x);
  }
  private V value(V f, V a) {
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
    if (!(a instanceof V.Any) && (k == 0 || Shape.atom(g.dom[0]) != 0 && k != Shape.atom(g.dom[0]) || Shape.atom(g.dom[0]) == 0 && k != kind(known(g.dom[0])))) throw ask("an argument of another kind");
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
  V except(ExprOrOpArgNode[] args, Scope c, V[] s0, V[] s1, Shape g) {
    V r = eval(args[0], c, s0, s1);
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
  /** The form of one value of a function, if that is known. */
  private Shape part(Shape g, V x) {
    if (g == null || g.kind != Shape.FCN && g.kind != Shape.SEQ || g.parts.length == 0) return null; if (g.kind == Shape.FCN && x instanceof V.Known) { int i = place(g.list, ((V.Known) x).v); if (i >= 0) return g.parts[i]; }
    for (Shape y : g.parts) if (y != g.parts[0]) return null; return g.parts[0];
  }
  /** What stands there now. TLC only warns if there is nothing, and leaves the function as it is. */
  private V select(V f, V x) { return f instanceof V.Any ? made("select", Questions.ANY, v -> v[0].select(new Value[] {v[1]}), f, x) : at(f, x); }
  V put(V f, V[] path, int i, V v) {
    if (i == path.length) return v;
    if (!(f instanceof V.Any)) { V[] r = {null}; if (code.attempt(() -> r[0] = change(f, path, i, v))) return r[0]; }
    V g = i == path.length - 1 ? v : put(select(f, path[i]), path, i + 1, v);
    return made("except", Questions.ANY, l -> l[0].takeExcept(new ValueExcept(new Value[] {l[1]}, l[2])), f, path[i], g);
  }
  private V change(V f, V[] path, int i, V v) {
    if (f instanceof V.Seq) { // `at` has looked whether the place is there
      V.Seq s = (V.Seq) f; int n = num(path[i]); V[] w = s.vals.clone();
      for (int j = 0; j < w.length; j++) { int k = code.op(Code.EQ, n, code.constant(j + 1)); if (!code.is(k, 0)) { V x = put(w[j], path, i + 1, v), y = w[j]; if (!merges(x, y) || !zeros(x)) throw ask("a sequence of such values"); w[j] = merge(x, y, (a, b) -> code.pick(k, a, b), null, before(s, j)); } }
      return seq(s.len, w);
    }
    V.Fcn g = fcn(f); V[] w = g.vals.clone(); int[] is = which(path[i], g.dom);
    for (int j = 0; j < w.length; j++) { int k = is[j]; if (!code.is(k, 0)) w[j] = code.is(k, 1) ? put(w[j], path, i + 1, v) : merge(put(w[j], path, i + 1, v), w[j], (x, y) -> code.pick(k, x, y)); }
    return pack(new V.Fcn(g.kind, g.dom, w));
  }

  // ---------------------------------------------------------------- the standard modules

  private V java(OpValue m, OpApplNode e, Scope c, V[] s0, V[] s1, int want) {
    if (!QuietTool.pure(m)) throw ask("the method " + QuietTool.method(m), true);
    ExprOrOpArgNode[] args = e.getArgs(); boolean ops = false; for (ExprOrOpArgNode x : args) ops |= x instanceof OpArgNode;
    if (!(m instanceof MethodValue)) { if (!QuietTool.evaluates(m) || args.length != 1) throw ask("an operator in Java"); }
    {
      V t = tried(e, c, s0, s1); if (t != null) return t;
      V[] a = new V[args.length]; for (int i = 0; i < a.length; i++) if (!(args[i] instanceof OpArgNode)) a[i] = eval(args[i], c, s0, s1);
      if (ops) {
        V[] r = {null}; if (m instanceof MethodValue && !quiet.early && code.attempt(() -> r[0] = steps(QuietTool.method(m), args, a, c, s0, s1))) return r[0];
        List<SemanticNode> n = new ArrayList<>(); List<V> v = new ArrayList<>(); for (int i = 0; i < a.length; i++) if (a[i] != null) { n.add(args[i]); v.add(a[i]); } return recalled(e, c, s0, s1, want, ask("an operator as an argument"), n.toArray(new SemanticNode[0]), v.toArray(new V[0]));
      }
      if (!(m instanceof MethodValue)) return open(a[0]) ? of(q.ask(this, "list", Questions.LIST, v -> v[0], a[0]), Questions.ANY) : a[0];
      return method((MethodValue) m, a, want);
    }
  }
  /** Operators in Java that apply an operator to one value after the other. The steps are the same, in the same order. */
  private V steps(String name, ExprOrOpArgNode[] args, V[] a, Scope c, V[] s0, V[] s1) {
    int i = name.lastIndexOf('.'); if (!name.startsWith("tlc2.overrides.") && !name.equals("tlc2.module.Sequences.SelectSeq")) throw ask("an operator as an argument");
    switch (name.substring(i + 1)) {
      case "SelectSeq": { Bound b = row(a[0]); int x = code.cell(code.constant(Questions.NIL)); go(b, false, (in, v) -> code.when(in, () -> code.when(bool(applied(args[1], c, s0, s1, v)), () -> code.set(x, code.pair(code.get(x), box(v)))))); return new V.Any(q.tuple(code, code.get(x))); }
      case "foldSet": return fold(members(a[2]), false, a[1], (v, x) -> applied(args[0], c, s0, s1, v, x));
      case "foldFunction": case "foldSeq": return fold(members(domain(a[2])), false, a[1], (v, x) -> applied(args[0], c, s0, s1, at(a[2], v), x));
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
      Scope t = c; for (int i = 0; i < p.length; i++) t = t.cons(p[i], v[i]); Scope in = t; return d.getInRecursive() ? again(d, () -> eval(d.getBody(), in, s0, s1)) : eval(d.getBody(), in, s0, s1);
    } finally { keep = k; }
  }
  /** The members of a set that TLC has listed. */
  private Bound members(V s) { if (open(s)) throw ask("a set in an order that can change"); return through(s); }
  /** The values of a sequence. */
  private Bound row(V v) {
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
    if (b.size() < 0) loop.run(); else out(0, false, () -> { int from = code.size; for (int j = 0; j < b.size(); j++) { code.room(from, j, b.size()); int i = back ? b.size() - 1 - j : j; f.at(b.there(i), b.value(i)); } }, loop);
  }
  private interface Step { V of(V v, V last); }
  private V fold(Bound b, boolean back, V base, Step f) {
    V[] r = {null}; if (b.size() >= 0 && b.size() <= 1000 && code.attempt(most(false), () -> { V x = base; int from = code.size; for (int j = 0; j < b.size(); j++) { code.room(from, j, b.size()); int i = back ? b.size() - 1 - j : j; V last = x; x = choose(b.there(i), () -> f.of(b.value(i), last), () -> last); } r[0] = x; })) return r[0];
    int[] x = {0}; if (kind(base) == 1 && code.attempt(() -> { x[0] = code.cell(num(base)); go(b, back, (in, v) -> code.when(in, () -> { int w = code.get(x[0]); code.span(w, Integer.MIN_VALUE, Integer.MAX_VALUE); V y = f.of(v, new V.Int(w)); if (kind(y) != 1) throw ask("another kind of value"); code.set(x[0], num(y)); })); })) { int w = code.get(x[0]); code.span(w, Integer.MIN_VALUE, Integer.MAX_VALUE); return new V.Int(w); }
    x[0] = code.cell(box(base)); go(b, back, (in, v) -> code.when(in, () -> code.set(x[0], box(f.of(v, new V.Any(code.get(x[0]))))))); return new V.Any(code.get(x[0]));
  }
  /** The first place where something holds, 0 if there is none. */
  private V place(Bound b, boolean back, java.util.function.ToIntFunction<V> f) {
    int x = code.cell(code.constant(0)), n = b.count(), k = code.cell(back ? n : code.constant(1)); go(b, back, (in, v) -> code.when(code.and(in, code.op(Code.EQ, code.get(x), code.constant(0))), () -> { code.when(f.applyAsInt(v), () -> code.set(x, code.get(k))); code.set(k, code.op(back ? Code.SUB : Code.ADD, code.get(k), code.constant(1))); }));
    int r = code.get(x); code.span(r, 0, Integer.MAX_VALUE); return new V.Int(r);
  }
  V method(MethodValue m, V[] a, int want) {
    String n = QuietTool.method(m); V[] r = {null}; boolean any = false; if (QuietTool.folds(m) || QuietTool.finite(m)) for (V x : a) if (x instanceof V.Lam) throw ask("a function that TLC keeps without its values"); for (int i = 0; i < a.length; i++) { a[i] = listed(a[i]); any |= a[i] instanceof V.Any || opens(a[i]); }
    boolean std = n.startsWith("tlc2.module.") && !n.startsWith("tlc2.module.Bags."), number = !any || std && (n.startsWith("tlc2.module.Naturals.") || n.startsWith("tlc2.module.Integers."));
    if (std && number && code.attempt(() -> r[0] = method(n.substring(n.lastIndexOf('.') + 1), n, a))) return r[0];
    if (n.equals("tlc2.module.Sequences.Seq")) return new V.Lots(V.Lots.SEQUENCES, a, null);
    if (n.equals("tlc2.module.TLC.Assert")) { code.need(bool(a[0]), "an assertion that fails"); return known(BoolValue.ValTrue); }
    return made("java " + n, want == Questions.BOOL ? want : n.equals("tlc2.module.FiniteSets.Cardinality") || n.equals("tlc2.module.Sequences.Len") ? Questions.INT : Questions.ANY, v -> quiet.called(m, v), a);
  }
  /** A function over 1..n as the tuple that TLC's operators for sequences make of it before anything else. */
  private static V sequence(V v) {
    V.Fcn f = v instanceof V.Fcn ? (V.Fcn) v : v instanceof V.Known && ((V.Known) v).v instanceof FcnRcdValue ? V2.open(((V.Known) v).v) : null;
    return f == null || f.kind != V.INTERVAL && f.kind != V.FUNCTION || !V2.same(f.dom, V2.numbers(1, f.vals.length)) ? v : new V.Fcn(V.TUPLE, V2.numbers(1, f.vals.length), f.vals);
  }
  private static final Set<String> SEQUENCES = Set.of("Concat", "Len", "Head", "Tail", "Append", "SubSeq");
  private V method(String op, String name, V[] given) {
    V[] a = given; if (SEQUENCES.contains(op)) { a = given.clone(); a[0] = sequence(a[0]); if (op.equals("Concat")) a[1] = sequence(a[1]); }
    boolean all = true; for (V v : a) all &= v instanceof V.Known; if (all) throw ask("a constant that can't be worked out");
    switch (op) {
      case "Plus": return in(code.op(Code.ADD, num(a[0]), num(a[1])));
      case "Minus": return in(code.op(Code.SUB, num(a[0]), num(a[1])));
      case "Times": return in(code.op(Code.MUL, num(a[0]), num(a[1])));
      case "Neg": return in(code.op(Code.SUB, code.constant(0), num(a[0])));
      case "LT": return new V.Bool(code.op(Code.LT, num(a[0]), num(a[1])));
      case "GT": return new V.Bool(code.op(Code.LT, num(a[1]), num(a[0])));
      case "LE": return new V.Bool(code.not(code.op(Code.LT, num(a[1]), num(a[0]))));
      case "GEQ": return new V.Bool(code.not(code.op(Code.LT, num(a[0]), num(a[1]))));
      case "Mod": if (a[1] instanceof V.Known && isInt(a[1])) { int k = ((IntValue) ((V.Known) a[1]).v).val; if (k > 0) { int x = num(a[0]); if ((k & k - 1) == 0) return new V.Int(code.op(Code.AND, x, code.constant(k - 1))); int y = code.constant(k), r = code.op(Code.REM, x, y); return new V.Int(code.pick(code.op(Code.LT, r, code.constant(0)), code.op(Code.ADD, r, y), r)); } } throw ask("a remainder");
      case "Divide": if (a[1] instanceof V.Known && isInt(a[1])) { int k = ((IntValue) ((V.Known) a[1]).v).val; if (k > 0) { int x = num(a[0]), y = code.constant(k), q = code.op(Code.DIV, x, y), r = code.op(Code.REM, x, y); return new V.Int(code.op(Code.SUB, q, code.op(Code.LT, r, code.constant(0)))); } } throw ask("a quotient");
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
      case "Cardinality": { if (a[0] instanceof V.Range) { V.Range r = (V.Range) a[0]; return in(code.pick(code.op(Code.LT, r.hi, r.lo), code.constant(0), code.op(Code.ADD, code.op(Code.SUB, r.hi, r.lo), code.constant(1)))); } if (a[0] instanceof V.One) return known(IntValue.gen(1)); V.Set s = set(a[0]); if (s == null) throw ask("a set that is not known"); int n = code.constant(0); for (int w : s.w) n = code.op(Code.ADD, n, code.op(Code.COUNT, w, w)); if (code.known(n) == null) code.span(n, 0, s.list.length); return new V.Int(n); }
      case "Len": if (a[0] instanceof V.Seq) return new V.Int(seq(a[0]).len); { V.Fcn f = fcn(a[0]); if (f.kind != V.TUPLE) throw ask("a sequence"); return known(IntValue.gen(f.vals.length)); }
      case "Head": if (a[0] instanceof V.Seq) { V.Seq s = seq(a[0]); if (s.vals.length == 0) throw ask("an empty sequence", true); code.need(code.op(Code.LT, code.constant(0), s.len), "an empty sequence"); return s.vals[0]; } { V.Fcn f = fcn(a[0]); if (f.kind != V.TUPLE || f.vals.length == 0) throw ask("a sequence"); return f.vals[0]; }
      case "Tail": if (a[0] instanceof V.Seq) { V.Seq s = seq(a[0]); int n = s.vals.length; if (n == 0) throw ask("an empty sequence", true); code.need(code.op(Code.LT, code.constant(0), s.len), "an empty sequence"); V[] w = Arrays.copyOfRange(s.vals, 1, n); int l = code.op(Code.SUB, s.len, code.constant(1)); return seq(l, w); } { V.Fcn f = fcn(a[0]); if (f.kind != V.TUPLE || f.vals.length == 0) throw ask("a sequence"); return pack(new V.Fcn(V.TUPLE, V2.numbers(1, f.vals.length - 1), Arrays.copyOfRange(f.vals, 1, f.vals.length))); }
      case "Append": if (a[0] instanceof V.Seq) {
        V.Seq s = seq(a[0]); V[] w = Arrays.copyOf(s.vals, s.vals.length + 1); if (!zeros(a[1])) throw ask("a sequence of such values"); for (V x : s.vals) if (!alike(x, a[1])) throw ask("a sequence of such values");
        for (int i = 0; i < w.length; i++) { int k = code.op(Code.EQ, s.len, code.constant(i)); w[i] = merge(a[1], i < s.vals.length ? s.vals[i] : zero(a[1]), (x, y) -> code.pick(k, x, y), null, before(s, i)); }
        return seq(code.op(Code.ADD, s.len, code.constant(1)), w);
      } { V.Fcn f = fcn(a[0]); if (f.kind != V.TUPLE) throw ask("a sequence"); V[] v = Arrays.copyOf(f.vals, f.vals.length + 1); v[v.length - 1] = a[1]; return pack(new V.Fcn(V.TUPLE, V2.numbers(1, v.length), v)); }
      case "DotDot": return new V.Range(num(a[0]), num(a[1]));
      case "SubSeq": {
        V.Seq s = seq(a[0]); int m = num(a[1]), n = num(a[2]), none = code.op(Code.LT, n, m);
        for (V x : s.vals) for (V y : s.vals) if (!alike(x, y) || !zeros(x)) throw ask("a sequence of such values");
        code.need(code.or(none, code.and(code.op(Code.LT, code.constant(0), m), code.not(code.op(Code.LT, s.len, n)))), "a part outside of the sequence");
        int len = code.pick(none, code.constant(0), code.op(Code.ADD, code.op(Code.SUB, n, m), code.constant(1))); V[] w = new V[s.vals.length];
        // It is not longer than the sequence only because of the test in front. `Cardinality(m..n)` is the same number, and stands where nobody has made that test. So the length has a register that nobody else gets.
        if (code.known(len) == null) { int r = code.regs++; code.add(new Code.Ins(Code.ADD, r, len, code.constant(0), 0, 0)); len = r; } int size = len;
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
  /** A number of 32 bits; a larger one is an error in TLC. */
  V in(int r) { Long k = code.known(r); if (k != null) { if (k != (int) (long) k) throw ask("an overflow", true); return new V.Int(r); } int ok = code.op(Code.EQ, code.op(Code.SHR, code.op(Code.ADD, r, code.constant(1L << 31)), code.constant(32)), code.constant(0)); code.need(ok, "an overflow"); return new V.Int(r); }
}
