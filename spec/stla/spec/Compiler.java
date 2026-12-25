package stla.spec;

import java.util.*;
import tla2sany.semantic.*;
import tlc2.tool.*;
import tlc2.tool.impl.QuietTool;
import tlc2.tool.impl.Tool;
import tlc2.util.Context;
import tlc2.value.*;
import tlc2.value.impl.*;
import util.UniqueString;

/**
 * Turns the actions of a specification into {@link Code}. Each method follows the one of `Tool` with the same task, in the same order.
 * Where TLC would report an error, or where this class does not know what it would do, the code asks.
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
  /** `kept`: TLC has applied a function that is made here, and keeps it without a list of its values. */
  static final class Lazy { final SemanticNode expr; final Scope scope; boolean kept; Lazy(SemanticNode e, Scope s) { expr = e; scope = s; } }
  /** What is left of the conjunction: TLC's list of actions. */
  static final class Rest { final SemanticNode pred; final Scope scope; final Rest next; final int kind; Rest(SemanticNode p, Scope s, Rest n, int k) { pred = p; scope = s; next = n; kind = k; } }
  static final int PRED = 0, UNCHANGED = 1, CHANGED = 2;

  final Tool tool;
  final QuietTool quiet;
  final int id;
  /** Steps that constants may take in all. */
  int steps = 4000000; private static final int STEPS = (int) Math.min(300000, Runtime.getRuntime().maxMemory() / 500);
  Code code;
  V[] old;
  int deep;
  /** Names that the code compares with. */
  private final Kept kept;
  private final Map<LazyValue, Lazy> lazies = new IdentityHashMap<>();
  /** TLC's EvalControl.KeepLazy: 1 while the function of f[x] is worked out, 2 inside of another value there. A function that is made then is not listed, and a
   *  state that gets it answers some questions in another way. `outer`: what it was around f[x]. `made`: how many functions were made that way. */
  private int keep, outer, made;
  /** Whether this is a constraint, an implied action or an invariant. Their only result is true or false, and no state gets one of their values. A function without a list of its
   *  values gives the same answers there: TLC makes the list as soon as it compares it, looks for it in a set, or takes it for a sequence. */
  boolean test;
  private V lazy(Lazy z, V[] s0, V[] s1) { if (test) return eval(z.expr, z.scope, s0, s1); if (keep != 1 && z.kept) throw ask("a function that TLC keeps without its values"); int m = made; V r = eval(z.expr, z.scope, s0, s1); if (keep == 1 && made != m) z.kept = true; return r; }
  Compiler(Tool tool, Kept kept) { this.tool = tool; this.kept = kept; this.quiet = new QuietTool(tool); this.id = tool.getId(); }

  static Code.Ask ask(String why) { return new Code.Ask(why); }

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
    if (v instanceof LazyValue || v instanceof OpDefNode && v != n && ((OpDefNode) v).getArity() != n.getArity()) throw ask("a value that is lazy");
    return v;
  }
  Scope scope(Context c) {
    List<Context> l = new ArrayList<>();
    for (; !c.isEmpty(); c = c.next()) l.add(c);
    Scope s = Scope.Empty;
    for (int i = l.size() - 1; i >= 0; i--) {
      SymbolNode n = l.get(i).getName(); Object v = l.get(i).getValue();
      if (n == null) throw ask("a branch of a context");
      if (v instanceof LazyValue) { LazyValue z = (LazyValue) v; Lazy y = lazies.get(z); if (y == null) lazies.put(z, y = new Lazy(z.expr, scope(z.con))); s = s.cons(n, y); }
      else if (v instanceof Value) s = s.cons(n, known((Value) v));
      else s = s.cons(n, v);
    }
    return s;
  }
  Object argument(ExprOrOpArgNode e, Scope c) { return e instanceof ExprNode ? new Lazy(e, c) : lookup(((OpArgNode) e).getOp(), c); }
  Scope call(OpDefNode d, ExprOrOpArgNode[] args, Scope c) {
    FormalParamNode[] f = d.getParams();
    Scope r = c;
    for (int i = 0; i < args.length; i++) r = r.cons(f[i], argument(args[i], c));
    return r;
  }
  Scope subst(Subst[] l, Scope c) { Scope r = c; for (Subst s : l) r = r.cons(s.getOp(), argument(s.getExpr(), c)); return r; }
  Scope lets(LetInNode e, Scope c) { Scope r = c; for (OpDefNode d : e.getLets()) if (d.getArity() == 0) r = r.cons(d, new Lazy(d.getBody(), r)); return r; }

  // ---------------------------------------------------------------- next states

  void next(SemanticNode pred, Rest rest, Scope c, V[] now) {
    if (++deep > 400) throw ask("too deep");
    try {
      switch (pred.getKind()) {
        case ASTConstants.OpApplKind: appl((OpApplNode) pred, rest, c, now); return;
        case ASTConstants.LetInKind: next(((LetInNode) pred).getBody(), rest, lets((LetInNode) pred, c), now); return;
        case ASTConstants.SubstInKind: next(((SubstInNode) pred).getBody(), rest, subst(((SubstInNode) pred).getSubsts(), c), now); return;
        case ASTConstants.LabelKind: next(((LabelNode) pred).getBody(), rest, c, now); return;
        default: throw ask("a next state of kind " + pred.getKind());
      }
    } finally { deep--; }
  }
  void go(Rest rest, V[] now) {
    if (rest == null) { for (V v : now) if (v == null) throw ask("a variable without a value"); for (V v : now) if (!plain(v)) throw ask("a set that TLC does not list"); Code.Ins i = new Code.Ins(Code.EMIT, 0, 0, 0, 0, 0); i.state = now.clone(); code.add(i); return; }
    boolean all = true;
    for (V v : now) all &= v != null;
    if (rest.kind == UNCHANGED) { unchanged(rest.pred, rest.next, rest.scope, now); return; }
    if (rest.kind == CHANGED) { V a = eval(rest.pred, rest.scope, old, now), b = eval(rest.pred, rest.scope, now, null); code.when(code.not(equal(a, b)), () -> go(rest.next, now)); return; }
    if (all && TLCGlobals_warn()) { int k = bool(eval(rest.pred, rest.scope, old, now)); code.when(k, () -> go(rest.next, now)); return; }
    next(rest.pred, rest.next, rest.scope, now);
  }
  static boolean plain(V v) {
    if (v instanceof V.Known) return plain(((V.Known) v).v) && !Shape.wide(((V.Known) v).v);
    if (v instanceof V.Fcn) { for (V x : ((V.Fcn) v).vals) if (!plain(x)) return false; return plain(((V.Fcn) v).dom); }
    if (v instanceof V.Seq) { for (V x : ((V.Seq) v).vals) if (!plain(x)) return false; return true; }
    return v instanceof V.Set ? plain(((V.Set) v).list) : !(v instanceof V.SeqOf || v instanceof V.Lots || v instanceof V.Other);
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
  void test(Action a) { int k = bool(eval(a.pred, scope(a.con), old, null)); code.add(new Code.Ins(Code.RESULT, 0, k, 0, 0, 0)); }
  /** Whether all of these are true, in TLC's order: on the next state alone, or on both states. */
  int all(int k, ExprNode[] l, V[] s0, V[] s1) { for (ExprNode x : l) k = lazily(k, () -> bool(eval(x, Scope.Empty, s0, s1)), 0); return k; }
  int all(int k, Action[] l, V[] s0, V[] s1) { for (Action a : l) k = lazily(k, () -> bool(eval(a.pred, scope(a.con), s0, s1)), 0); return k; }
  void result(int k) { code.add(new Code.Ins(Code.RESULT, 0, k, 0, 0, 0)); }
  static boolean TLCGlobals_warn() { return tlc2.TLCGlobals.warn; }

  void appl(OpApplNode e, Rest rest, Scope c, V[] now) {
    ExprOrOpArgNode[] args = e.getArgs();
    int op = BuiltInOPs.getOpCode(e.getOperator().getName());
    if (op == 0) {
      Object v = lookup(e.getOperator(), c);
      if (v instanceof OpDefNode) {
        OpDefNode d = (OpDefNode) v;
        op = BuiltInOPs.getOpCode(d.getName());
        if (op == 0) { next(d.getBody(), rest, call(d, args, c), now); return; }
      } else if (v instanceof Lazy) { Lazy z = (Lazy) v; next(z.expr, rest, z.scope, now); return; }
      else { int k = bool(eval(e, c, old, now)); code.when(k, () -> go(rest, now)); return; }
    }
    switch (op) {
      case OPCODE_cl: case OPCODE_land: {
        Rest r = rest;
        for (int i = args.length - 1; i > 0; i--) r = new Rest(args[i], c, r, PRED);
        next(args[0], r, c, now);
        return;
      }
      case OPCODE_dl: case OPCODE_lor: for (ExprOrOpArgNode a : args) alone(() -> next(a, rest, c, now)); return;
      case OPCODE_be: each(e, c, old, now, s -> next(args[0], rest, s, now)); return;
      case OPCODE_bf: {
        List<Scope> l = new ArrayList<>();
        known(e, c, old, now, l::add);
        if (l.isEmpty()) { go(rest, now); return; }
        Rest r = rest;
        for (int i = 1; i < l.size(); i++) r = new Rest(args[0], l.get(i), r, PRED);
        next(args[0], r, l.get(0), now);
        return;
      }
      case OPCODE_ite: { int k = bool(eval(args[0], c, old, now)); either(k, () -> next(args[1], rest, c, now), () -> next(args[2], rest, c, now)); return; }
      case OPCODE_case: cases(args, 0, null, c, old, now, a -> next(a, rest, c, now)); return;
      case OPCODE_eq: case OPCODE_in: {
        int x = primed(args[0], c);
        if (x < 0 || now[x] != null) { int k; if (x < 0) k = bool(eval(e, c, old, now)); else { V v = eval(args[1], c, old, now); k = op == OPCODE_eq ? equal(now[x], v) : member(now[x], v); } code.when(k, () -> go(rest, now)); return; }
        V v = eval(args[1], c, old, now);
        if (op == OPCODE_eq) { V[] n = now.clone(); n[x] = v; go(rest, n); return; }
        elements(v, false, y -> { V[] n = now.clone(); n[x] = y; go(rest, n); });
        return;
      }
      case OPCODE_implies: { int k = bool(eval(args[0], c, old, now)); either(k, () -> next(args[1], rest, c, now), () -> go(rest, now)); return; }
      case OPCODE_unchanged: unchanged(args[0], rest, c, now); return;
      case OPCODE_aa: next(args[0], new Rest(args[1], c, rest, CHANGED), c, now); return;
      case OPCODE_sa: alone(() -> next(args[0], rest, c, now)); alone(() -> unchanged(args[1], rest, c, now)); return;
      case OPCODE_nop: next(args[0], rest, c, now); return;
      case OPCODE_fa: { if (level(args[0], c, 0) >= LevelConstants.ActionLevel) throw ask("a function with an action in it"); int k = bool(eval(e, c, old, now)); code.when(k, () -> go(rest, now)); return; }
      case OPCODE_subseteq: {
        int x = primed(args[0], c);
        if (x < 0) { int k = bool(eval(e, c, old, now)); code.when(k, () -> go(rest, now)); return; }
        V v = eval(args[1], c, old, now);
        if (now[x] != null) { int k = subset(now[x], v); code.when(k, () -> go(rest, now)); return; }
        if (!(v instanceof V.Known)) throw ask("the subsets of a set that is not known");
        elements(known(new SubsetValue(((V.Known) v).v)), false, y -> { V[] n = now.clone(); n[x] = y; go(rest, n); });
        return;
      }
      case OPCODE_cdot: throw ask("operator " + op + " as an action");
      default: { int k = bool(eval(e, c, old, now)); code.when(k, () -> go(rest, now)); }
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
  void cases(ExprOrOpArgNode[] args, int i, ExprOrOpArgNode other, Scope c, V[] s0, V[] s1, java.util.function.Consumer<SemanticNode> then) {
    if (i == args.length) { if (other == null) throw ask("CASE without a true condition"); then.accept(other); return; }
    ExprOrOpArgNode[] p = ((OpApplNode) args[i]).getArgs();
    if (p[0] == null) { cases(args, i + 1, p[1], c, s0, s1, then); return; }
    int k = bool(eval(p[0], c, s0, s1));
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
      either(k, () -> go(rest, now), () -> { throw ask("a changed variable that is UNCHANGED"); });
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

  /** The state in which ENABLED is asked for. */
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
    boolean t = test; V[] h = here; test = true; here = s0;
    try { Scope b = new Scope(null, null, c); return can(pred, sub == null ? null : new Rest(sub, b, null, CHANGED), b, new V[old.length + MORE]); } finally { test = t; here = h; }
  }
  private int can(SemanticNode e, Rest rest, Scope c, V[] now) {
    if (++deep > 400) throw ask("too deep");
    try {
      switch (e.getKind()) {
        case ASTConstants.OpApplKind: return can((OpApplNode) e, rest, c, now);
        case ASTConstants.LetInKind: return can(((LetInNode) e).getBody(), rest, lets((LetInNode) e, c), now);
        case ASTConstants.SubstInKind: return can(((SubstInNode) e).getBody(), rest, subst(((SubstInNode) e).getSubsts(), c), now);
        case ASTConstants.LabelKind: return can(((LabelNode) e).getBody(), rest, c, now);
        default: throw ask("ENABLED of kind " + e.getKind());
      }
    } finally { deep--; }
  }
  private int can(Rest rest, V[] now) {
    if (rest == null) return code.constant(1);
    if (rest.kind == UNCHANGED) return keeps(rest.pred, rest.next, rest.scope, now);
    if (rest.kind == CHANGED) { V a = eval(rest.pred, rest.scope, here, null), b = eval(rest.pred, rest.scope, now, null); return lazily(code.not(equal(a, b)), () -> can(rest.next, now), 0); }
    return can(rest.pred, rest.next, rest.scope, now);
  }
  /** The first way that leads to a next state decides, so an error behind it does not come. */
  private int ways(int n, java.util.function.IntFunction<Reg> way) { int r = code.constant(0); for (int i = 0; i < n; i++) r = lazily(code.not(r), way.apply(i), 1); return r; }
  private int fork(int k, Reg yes, Reg no) { int a = lazily(k, yes, 0); return code.or(a, lazily(code.not(k), no, 0)); }
  private V[] with(V[] now, int slot, V v) { V[] n = now.clone(); n[slot] = v; return n; }
  private int can(OpApplNode e, Rest rest, Scope c, V[] now) {
    ExprOrOpArgNode[] args = e.getArgs(); int op = BuiltInOPs.getOpCode(e.getOperator().getName());
    if (op == 0) {
      Object v = lookup(e.getOperator(), c);
      if (v instanceof OpDefNode) {
        OpDefNode d = (OpDefNode) v; op = BuiltInOPs.getOpCode(d.getName());
        if (op == 0) { if (d.getInRecursive()) throw ask("a recursive operator"); return can(d.getBody(), rest, call(d, args, c), now); }
      } else if (v instanceof Lazy) return can(((Lazy) v).expr, rest, ((Lazy) v).scope, now);
      else return lazily(bool(eval(e, c, here, now)), () -> can(rest, now), 0);
    }
    switch (op) {
      case OPCODE_cl: case OPCODE_land: { Rest r = rest; for (int i = args.length - 1; i > 0; i--) r = new Rest(args[i], c, r, PRED); return can(args[0], r, c, now); }
      case OPCODE_dl: case OPCODE_lor: return ways(args.length, i -> () -> can(args[i], rest, c, now));
      case OPCODE_be: { List<Scope> l = new ArrayList<>(); List<Integer> t = new ArrayList<>(); bounds(e, c, here, now, l, t); return ways(l.size(), i -> () -> lazily(t.get(i), () -> can(args[0], rest, l.get(i), now), 0)); }
      case OPCODE_bf: { List<Scope> l = new ArrayList<>(); known(e, c, here, now, l::add); if (l.isEmpty()) return can(rest, now); Rest r = rest; for (int i = 1; i < l.size(); i++) r = new Rest(args[0], l.get(i), r, PRED); return can(args[0], r, l.get(0), now); }
      case OPCODE_ite: return fork(bool(eval(args[0], c, here, now)), () -> can(args[1], rest, c, now), () -> can(args[2], rest, c, now));
      case OPCODE_case: return canCase(args, 0, null, rest, c, now);
      case OPCODE_implies: return fork(bool(eval(args[0], c, here, now)), () -> can(args[1], rest, c, now), () -> can(rest, now));
      case OPCODE_aa: return can(args[0], new Rest(args[1], c, rest, CHANGED), c, now);
      case OPCODE_sa: return ways(2, i -> () -> i == 0 ? can(args[0], rest, c, now) : keeps(args[1], rest, c, now));
      case OPCODE_unchanged: return keeps(args[0], rest, c, now);
      case OPCODE_nop: return can(args[0], rest, c, now);
      case OPCODE_fa: if (level(args[0], c, 0) >= LevelConstants.ActionLevel) throw ask("a function with an action in it"); return lazily(bool(eval(e, c, here, now)), () -> can(rest, now), 0);
      case OPCODE_eq: case OPCODE_in: case OPCODE_subseteq: {
        int x = next(args[0], c);
        if (x < 0) return lazily(bool(eval(e, c, here, now)), () -> can(rest, now), 0);
        V v = eval(args[1], c, here, now);
        if (now[x] != null) return lazily(op == OPCODE_eq ? equal(now[x], v) : op == OPCODE_in ? member(now[x], v) : subset(now[x], v), () -> can(rest, now), 0);
        if (op == OPCODE_eq) return can(rest, with(now, x, v));
        if (op == OPCODE_subseteq) { if (!(v instanceof V.Known)) throw ask("the subsets of a set that is not known"); v = known(new SubsetValue(((V.Known) v).v)); }
        if (v instanceof V.Known || v instanceof V.Other) { if (!(value(v) instanceof Enumerable)) throw ask("a set that can't be listed"); List<Value> l = list(value(v), false); return ways(l.size(), i -> () -> can(rest, with(now, x, known(l.get(i))))); }
        V.Set t = set(v); if (t == null) throw ask("a set that is not known");
        return ways(t.list.length, i -> () -> lazily(code.op(Code.AND, code.op(Code.SHR, t.r, code.constant(i)), code.constant(1)), () -> can(rest, with(now, x, known(t.list[i]))), 0));
      }
      case OPCODE_cdot: case OPCODE_te: case OPCODE_tf: case OPCODE_uc: case OPCODE_ue: case OPCODE_uf: case OPCODE_sf: case OPCODE_wf: case OPCODE_box: case OPCODE_diamond: case OPCODE_leadto: case OPCODE_arrow: throw ask("operator " + op + " inside of ENABLED");
      default: return lazily(bool(eval(e, c, here, now)), () -> can(rest, now), 0);
    }
  }
  private int canCase(ExprOrOpArgNode[] args, int i, ExprOrOpArgNode other, Rest rest, Scope c, V[] now) {
    if (i == args.length) { if (other == null) throw ask("CASE without a true condition"); return can(other, rest, c, now); }
    ExprOrOpArgNode[] p = ((OpApplNode) args[i]).getArgs(); if (p[0] == null) return canCase(args, i + 1, p[1], rest, c, now);
    return fork(bool(eval(p[0], c, here, now)), () -> can(p[1], rest, c, now), () -> canCase(args, i + 1, other, rest, c, now));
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

  V eval(SemanticNode e, Scope c, V[] s0, V[] s1) {
    if (++deep > 400) throw ask("too deep");
    try {
      switch (e.getKind()) {
        case ASTConstants.OpApplKind: return apply((OpApplNode) e, c, s0, s1);
        case ASTConstants.LabelKind: return eval(((LabelNode) e).getBody(), c, s0, s1);
        case ASTConstants.LetInKind: return eval(((LetInNode) e).getBody(), lets((LetInNode) e, c), s0, s1);
        case ASTConstants.SubstInKind: return eval(((SubstInNode) e).getBody(), subst(((SubstInNode) e).getSubsts(), c), s0, s1);
        case ASTConstants.NumeralKind: case ASTConstants.DecimalKind: case ASTConstants.StringKind: return new V.Known((Value) e.getToolObject(id));
        case ASTConstants.AtNodeKind: { Object v = c.lookup(EXCEPT_AT); if (v == null) throw ask("@"); return (V) v; }
        default: throw ask("a value of kind " + e.getKind());
      }
    } finally { deep--; }
  }
  V apply(OpApplNode e, Scope c, V[] s0, V[] s1) {
    ExprOrOpArgNode[] args = e.getArgs();
    SymbolNode n = e.getOperator();
    int op = BuiltInOPs.getOpCode(n.getName());
    if (op == 0) {
      if (s0 != null && s0.length > old.length && n.getKind() == ASTConstants.VariableDeclKind && c.near(n) == null) return chosen(n, s0); // a variable with a prime inside of ENABLED
      Object v = lookup(n, c);
      if (v instanceof V) return (V) v;
      if (v instanceof Lazy) return lazy((Lazy) v, s0, s1);
      if (v == n && n.getKind() == ASTConstants.VariableDeclKind) { V x = s0 == null ? null : s0[n.getName().getVarLoc()]; if (x == null) throw ask("a variable without a value"); return x; }
      if (v instanceof OpDefNode) {
        OpDefNode d = (OpDefNode) v;
        op = BuiltInOPs.getOpCode(d.getName());
        if (op == 0) { if (d.getInRecursive()) throw ask("a recursive operator"); return eval(d.getBody(), call(d, args, c), s0, s1); }
      } else if (v instanceof MethodValue) { V[] a = new V[args.length]; int k = keep; if (k == 1) keep = 2; try { for (int i = 0; i < a.length; i++) a[i] = eval(args[i], c, s0, s1); } finally { keep = k; } return method((MethodValue) v, a); }
      else if (v instanceof OpValue) throw ask("an operator in Java: " + n.getName());
      else if (v instanceof Value && args.length == 0 && n instanceof OpDefNode && sequences((Value) v)) return eval(((OpDefNode) n).getBody(), Scope.Empty, s0, s1);
      else if (v instanceof Value) { if (args.length != 0) throw ask("a constant with arguments"); return known((Value) v); }
      else throw ask("the name " + n.getName());
    }
    int k = keep; if (k == 1 && op != OPCODE_ite && op != OPCODE_case && op != OPCODE_nop && op != OPCODE_fc && op != OPCODE_nrfs && op != OPCODE_fa && op != OPCODE_exc) keep = 2;
    try { return builtin(op, e, args, c, s0, s1); } finally { keep = k; }
  }
  private V builtin(int op, OpApplNode e, ExprOrOpArgNode[] args, Scope c, V[] s0, V[] s1) {
    switch (op) {
      case OPCODE_cl: case OPCODE_land: return new V.Bool(both(args, 0, c, s0, s1, true));
      case OPCODE_dl: case OPCODE_lor: return new V.Bool(both(args, 0, c, s0, s1, false));
      case OPCODE_implies: { int a = bool(eval(args[0], c, s0, s1)); return new V.Bool(lazily(a, () -> bool(eval(args[1], c, s0, s1)), 1)); }
      case OPCODE_equiv: { int a = bool(eval(args[0], c, s0, s1)), b = bool(eval(args[1], c, s0, s1)); return new V.Bool(code.op(Code.EQ, a, b)); }
      case OPCODE_lnot: return new V.Bool(code.not(bool(eval(args[0], c, s0, s1))));
      case OPCODE_eq: case OPCODE_noteq: { V a = eval(args[0], c, s0, s1), b = eval(args[1], c, s0, s1); int k = equal(a, b); return new V.Bool(op == OPCODE_eq ? k : code.not(k)); }
      case OPCODE_in: case OPCODE_notin: { V a = eval(args[0], c, s0, s1), b = eval(args[1], c, s0, s1); int k = member(a, b); return new V.Bool(op == OPCODE_in ? k : code.not(k)); }
      case OPCODE_ite: { int k = bool(eval(args[0], c, s0, s1)); return choose(k, () -> eval(args[1], c, s0, s1), () -> eval(args[2], c, s0, s1)); }
      case OPCODE_case: return caseOf(args, 0, null, c, s0, s1);
      case OPCODE_prime: { if (s1 == null) throw ask("a prime"); return eval(args[0], c, s1, null); }
      case OPCODE_nop: return eval(args[0], c, s0, s1);
      case OPCODE_tup: { V[] v = new V[args.length]; for (int i = 0; i < v.length; i++) v[i] = eval(args[i], c, s0, s1); return pack(new V.Fcn(V.TUPLE, V2.numbers(1, v.length), v)); }
      case OPCODE_rc: return record(args, c, s0, s1);
      case OPCODE_fc: case OPCODE_nrfs: return function(e, c, s0, s1);
      case OPCODE_fa: { if (args.length != 2) throw ask("an application"); int k = keep, o = outer; V f; try { if (!test) { keep = 1; outer = k; } f = eval(args[0], c, s0, s1); } finally { keep = k; outer = o; } V a = eval(args[1], c, s0, s1); return at(f, a); }
      case OPCODE_rs: { V r = eval(args[0], c, s0, s1); return at(r, new V.Known((Value) args[1].getToolObject(id))); }
      case OPCODE_exc: return except(args, c, s0, s1);
      case OPCODE_be: case OPCODE_bf: { List<Scope> l = new ArrayList<>(); List<Integer> there = new ArrayList<>(); bounds(e, c, s0, s1, l, there); return new V.Bool(any(l, there, 0, args[0], s0, s1, op == OPCODE_bf)); }
      case OPCODE_se: { V[] v = new V[args.length]; for (int i = 0; i < v.length; i++) v[i] = eval(args[i], c, s0, s1); return enumerated(v); }
      case OPCODE_cup: case OPCODE_cap: case OPCODE_setdiff: { V a = eval(args[0], c, s0, s1), b = eval(args[1], c, s0, s1); return sets(op, a, b); }
      case OPCODE_subseteq: { V a = eval(args[0], c, s0, s1), b = eval(args[1], c, s0, s1); return new V.Bool(subset(a, b)); }
      case OPCODE_sso: return filter(e, c, s0, s1);
      case OPCODE_domain: { V f = eval(args[0], c, s0, s1); if (f instanceof V.Seq) return new V.Range(code.constant(1), seq(f).len); V.Fcn g = fcn(f); if (f instanceof V.Known) return known(((FunctionValue) ((V.Known) f).v).getDomain()); return known(((FunctionValue) sample(g)).getDomain()); }
      case OPCODE_union: return constant(e, c, s0, s1);
      case OPCODE_subset: case OPCODE_cp: case OPCODE_sof: case OPCODE_sor: { V k = tried(e, c, s0, s1); return k != null && !sequences(value(k)) ? k : lots(op, e, c, s0, s1); }
      case OPCODE_soa: return map(e, c, s0, s1);
      case OPCODE_bc: return first(e, c, s0, s1);
      // [A]_v, <A>_v and UNCHANGED v in a property or a constraint of a step. TLC works v out in both states, and only if A leaves it open.
      case OPCODE_sa: { int a = bool(eval(args[0], c, s0, s1)); return new V.Bool(lazily(code.not(a), () -> same(args[1], c, s0, s1), 1)); }
      case OPCODE_aa: { int a = bool(eval(args[0], c, s0, s1)); return new V.Bool(lazily(a, () -> code.not(same(args[1], c, s0, s1)), 0)); }
      case OPCODE_unchanged: return new V.Bool(same(args[0], c, s0, s1));
      case OPCODE_enabled: return new V.Bool(enabled(args[0], null, c, s0));
      default: throw ask("operator " + op);
    }
  }
  private int same(SemanticNode e, Scope c, V[] s0, V[] s1) { if (s1 == null) throw ask("a step without a next state"); V a = eval(e, c, s0, null), b = eval(e, c, s1, null); return equal(a, b); }
  /** Whether Seq(S) is a part of a set that TLC does not list. */
  static boolean sequences(Value v) {
    if (v instanceof UserValue) return v.toString().startsWith("Seq(");
    if (v instanceof SetOfFcnsValue) return sequences(((SetOfFcnsValue) v).domain) || sequences(((SetOfFcnsValue) v).range);
    if (v instanceof SetOfRcdsValue) { for (Value x : ((SetOfRcdsValue) v).values) if (sequences(x)) return true; return false; }
    if (v instanceof SetOfTuplesValue) { for (Value x : ((SetOfTuplesValue) v).sets) if (sequences(x)) return true; return false; }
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
      for (int i = 0; i < o.length; i++) { q[i] = p[o[i]]; w[i] = n[o[i]]; if (i > 0 && w[i].equals(w[i - 1])) throw ask("a field that comes twice"); }
      p = q; n = w;
    } else for (int i = 0; i < p.length; i++) p[i] = eval(args[i], c, s0, s1);
    for (V x : p) if (kind(x) != 5 && !(x instanceof V.Lots) && !(x instanceof V.SeqOf) && !(x instanceof V.Known) && !(x instanceof V.Other)) throw ask("a set of values that are not known");
    return new V.Lots(op == OPCODE_cp ? V.Lots.PRODUCT : op == OPCODE_sof ? V.Lots.FUNCTIONS : op == OPCODE_sor ? V.Lots.RECORDS : V.Lots.SUBSETS, p, n);
  }
  static V known(Value v) { return plain(v) ? new V.Known(v) : new V.Other(v); }
  static Value value(V v) { return v instanceof V.Known ? ((V.Known) v).v : ((V.Other) v).v; }
  /** A function with the same domain. */
  static Value sample(V.Fcn f) { Value[] z = new Value[f.vals.length]; Arrays.fill(z, BoolValue.ValFalse); V[] k = V2.known(z); return V2.build(new V.Fcn(f.kind, f.dom, k), null, null); }

  /** An operator that is only worked out when all of its operands are known. TLC does it. */
  V constant(OpApplNode e, Scope c, V[] s0, V[] s1) {
    Context t = context(c);
    if (t == null || tool.getLevelBound(e, t, id) != 0) throw ask("operator " + BuiltInOPs.getOpCode(e.getOperator().getName()) + " with a value that is not known");
    if (steps <= 0) throw ask("too many constants");
    try { Value v = quiet.value(e, t, STEPS, EvalControl.Clear); v.deepNormalize(); steps -= 1000; return known(v); } catch (QuietTool.Stop x) { steps -= 300000; throw ask("a constant that is worked out later"); } catch (RuntimeException | StackOverflowError x) { throw ask("a constant that can't be worked out"); }
  }
  Context context(Scope c) {
    if (c == Scope.Empty) return Context.Empty;
    Context n = context(c.next);
    if (n == null) return null;
    if (c.value instanceof V.Known) return n.cons(c.name, ((V.Known) c.value).v);
    if (c.value instanceof Lazy && ((Lazy) c.value).kept) return null;
    if (c.value instanceof Lazy) { Context k = context(((Lazy) c.value).scope); return k == null ? null : n.cons(c.name, new LazyValue(((Lazy) c.value).expr, k, false, tlc2.tool.coverage.CostModel.DO_NOT_RECORD)); }
    if (c.value instanceof V) return null;
    return n.cons(c.name, c.value);
  }

  int both(ExprOrOpArgNode[] args, int i, Scope c, V[] s0, V[] s1, boolean and) {
    int a = bool(eval(args[i], c, s0, s1));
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
    int to = code.regs++;
    code.add(new Code.Ins(Code.MOVE, 0, code.constant(other), 0, 0, to));
    l.add(new Code.Ins(Code.MOVE, 0, r[0], 0, 0, to));
    code.branch(k, l, null);
    return to;
  }
  V choose(int k, java.util.function.Supplier<V> yes, java.util.function.Supplier<V> no) {
    if (code.is(k, 1)) return yes.get();
    if (code.is(k, 0)) return no.get();
    V[] r = new V[2];
    List<Code.Ins> a = code.block(() -> r[0] = yes.get()), b = code.block(() -> r[1] = no.get());
    if (Code.ends(a)) { code.need(code.not(k), code.reason(a)); code.cur.addAll(b); if (r[1] == null) throw ask(code.reason(b)); return r[1]; }
    if (Code.ends(b)) { code.need(k, code.reason(b)); code.cur.addAll(a); return r[0]; }
    if (Code.simple(a) && Code.simple(b)) { code.cur.addAll(a); code.cur.addAll(b); return merge(r[0], r[1], (x, y) -> code.pick(k, x, y)); }
    List<int[]> moves = new ArrayList<>();
    V m = merge(r[0], r[1], new Two() {
      public int of(int x, int y) { int to = code.regs++; moves.add(new int[] {to, x, y}); return to; }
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
  V.Seq seq(V v) { if (v instanceof V.Seq) { V.Seq s = (V.Seq) v; code.most.merge(s.len, s.vals.length, Math::min); return s; } V.Fcn f = tuple(v); if (f == null) throw ask("a sequence"); return seq(code.constant(f.vals.length), f.vals); }
  /** What stands behind the end of a sequence with elements of this form. */
  V zero(V v) {
    int k = kind(v);
    if (k == 1) return new V.Int(code.constant(0));
    if (k == 2) return new V.Str(code.constant(0));
    if (k == 3) return new V.Mod(code.constant(0));
    if (k == 4) return new V.Bool(code.constant(0));
    if (v instanceof V.Seq) { V[] l = new V[((V.Seq) v).vals.length]; for (int i = 0; i < l.length; i++) l[i] = zero(((V.Seq) v).vals[i]); return new V.Seq(code.constant(0), l); }
    if (k == 5 && !interval(v)) { V.Set s = set(v); if (s != null) return new V.Set(s.list, code.constant(0)); }
    if (k == 6) { V.Fcn f = fcn(v); V[] l = new V[f.vals.length]; for (int i = 0; i < l.length; i++) l[i] = zero(f.vals[i]); return new V.Fcn(f.kind, f.dom, l); }
    throw ask("a sequence of such values");
  }
  V nth(V.Seq s, int i, V like) { return i < s.vals.length ? s.vals[i] : zero(like); }
  int within(List<Code.Ins> l, Reg r) { List<Code.Ins> o = code.cur; code.cur = l; try { return r.get(); } finally { code.cur = o; } }
  /** One description for two values. Constants stand outside of the branches, so they have been written before. */
  V merge(V a, V b, Two f) {
    if (a instanceof V.Known && b instanceof V.Known) { Value x = ((V.Known) a).v, y = ((V.Known) b).v; if (x == y || Shape.atom(x) != 0 && Shape.atom(x) == Shape.atom(y) && x.equals(y)) return a; }
    if (isInt(a) && isInt(b)) return new V.Int(f.of(num(a), num(b)));
    if (isBool(a) && isBool(b)) return new V.Bool(f.of(bool(a), bool(b)));
    if (str(a) >= 0 && str(b) >= 0) return new V.Str(f.of(str(a), str(b)));
    if (mod(a) >= 0 && mod(b) >= 0) return new V.Mod(f.of(mod(a), mod(b)));
    if (interval(a) && interval(b)) { V.Range[] r = new V.Range[2]; f.first(() -> { r[0] = range(a); return 0; }); f.second(() -> { r[1] = range(b); return 0; }); return new V.Range(f.of(r[0].lo, r[1].lo), f.of(r[0].hi, r[1].hi)); }
    if (interval(a) || interval(b)) throw ask("an interval or another set");
    if (a instanceof V.Seq || b instanceof V.Seq || tuple(a) != null && tuple(b) != null && tuple(a).vals.length != tuple(b).vals.length) {
      V.Seq[] q = new V.Seq[2];
      f.first(() -> { q[0] = seq(a); return 0; }); f.second(() -> { q[1] = seq(b); return 0; });
      V[] l = new V[Math.max(q[0].vals.length, q[1].vals.length)];
      for (int i = 0; i < l.length; i++) { int j = i; V[] p = new V[2]; f.first(() -> { p[0] = nth(q[0], j, q[1].vals.length > j ? q[1].vals[j] : null); return 0; }); f.second(() -> { p[1] = nth(q[1], j, q[0].vals.length > j ? q[0].vals[j] : null); return 0; }); l[i] = merge(p[0], p[1], f); }
      return seq(f.of(q[0].len, q[1].len), l);
    }
    V.Set s = set(a), t = set(b);
    if (s != null && t != null) { Value[] l = Shape.join(s.list, t.list); if (l == null) throw ask("sets that don't fit"); return new V.Set(l, f.of(f.first(() -> move(s, l)), f.second(() -> move(t, l)))); }
    V.Fcn g = a instanceof V.Known ? V2.open(((V.Known) a).v) : a instanceof V.Fcn ? (V.Fcn) a : null, h = b instanceof V.Known ? V2.open(((V.Known) b).v) : b instanceof V.Fcn ? (V.Fcn) b : null;
    if (g != null && h != null && g.kind == h.kind && V2.same(g.dom, h.dom)) { V[] v = new V[g.vals.length]; for (int i = 0; i < v.length; i++) v[i] = merge(g.vals[i], h.vals[i], f); return new V.Fcn(g.kind, g.dom, v); }
    throw ask("values of two forms");
  }
  V.Range range(V v) { if (v instanceof V.Range) return (V.Range) v; IntervalValue i = (IntervalValue) ((V.Known) v).v; return new V.Range(code.constant(i.low), code.constant(i.high)); }
  static boolean interval(V v) { return v instanceof V.Range || v instanceof V.Known && ((V.Known) v).v instanceof IntervalValue; }
  V caseOf(ExprOrOpArgNode[] args, int i, ExprOrOpArgNode other, Scope c, V[] s0, V[] s1) {
    if (i == args.length) { if (other == null) throw ask("CASE without a true condition"); return eval(other, c, s0, s1); }
    ExprOrOpArgNode[] p = ((OpApplNode) args[i]).getArgs();
    if (p[0] == null) return caseOf(args, i + 1, p[1], c, s0, s1);
    int k = bool(eval(p[0], c, s0, s1));
    return choose(k, () -> eval(p[1], c, s0, s1), () -> caseOf(args, i + 1, other, c, s0, s1));
  }

  // ---------------------------------------------------------------- atoms

  static boolean isInt(V v) { return v instanceof V.Int || v instanceof V.Known && ((V.Known) v).v instanceof IntValue; }
  static boolean isBool(V v) { return v instanceof V.Bool || v instanceof V.Known && ((V.Known) v).v instanceof BoolValue; }
  int num(V v) { if (v instanceof V.Int) return ((V.Int) v).r; if (isInt(v)) return code.constant(((IntValue) ((V.Known) v).v).val); throw ask("not a number"); }
  int bool(V v) { if (v instanceof V.Bool) return ((V.Bool) v).r; if (isBool(v)) return code.constant(((BoolValue) ((V.Known) v).v).val ? 1 : 0); throw ask("not a boolean"); }
  int str(V v) { return v instanceof V.Str ? ((V.Str) v).r : v instanceof V.Known && ((V.Known) v).v instanceof StringValue ? code.constant(kept.add(((StringValue) ((V.Known) v).v).val)) : -1; }
  int mod(V v) { return v instanceof V.Mod ? ((V.Mod) v).r : v instanceof V.Known && Shape.atom(((V.Known) v).v) == 3 ? code.constant(((ModelValue) ((V.Known) v).v).index) : -1; }
  /** 1 number, 2 string, 3 model value, 4 boolean, 5 set, 6 function, 0 not known. */
  static int kind(V v) {
    if (v instanceof V.Known) { Value x = ((V.Known) v).v; int a = Shape.atom(x); return a != 0 ? a : x instanceof BoolValue ? 4 : x instanceof TupleValue || x instanceof RecordValue || x instanceof FcnRcdValue ? 6 : x instanceof SetEnumValue || x instanceof IntervalValue ? 5 : 0; }
    return v instanceof V.Int ? 1 : v instanceof V.Str ? 2 : v instanceof V.Mod ? 3 : v instanceof V.Bool ? 4 : v instanceof V.Set || v instanceof V.Range ? 5 : v instanceof V.Fcn || v instanceof V.Seq ? 6 : 0;
  }
  /** Whether two values are equal. Asks where TLC can't compare them. */
  int equal(V a, V b) {
    if (a instanceof V.Known && b instanceof V.Known) { Value x = ((V.Known) a).v, y = ((V.Known) b).v; if (interval(a) != interval(b) && (Shape.long_(x) || Shape.long_(y))) throw ask("a long interval"); try { return code.constant(x.equals(y) ? 1 : 0); } catch (RuntimeException e) { throw ask("values that can't be compared"); } }
    int k = kind(a), l = kind(b);
    if (k == 0 || l == 0) throw ask("values that can't be compared");
    if (k != l) { if (k == 3 || l == 3) { few(a); few(b); return code.constant(0); } throw ask("values that can't be compared"); }
    if (k == 1) return code.op(Code.EQ, num(a), num(b));
    if (k == 2) return code.op(Code.EQ, str(a), str(b));
    if (k == 3) return code.op(Code.EQ, mod(a), mod(b));
    if (k == 4) return code.op(Code.EQ, bool(a), bool(b));
    if (k == 5 && interval(a) && interval(b)) { V.Range x = range(a), y = range(b); countable(x); countable(y); int none = code.op(Code.LT, x.hi, x.lo); return code.pick(none, code.op(Code.LT, y.hi, y.lo), code.and(code.op(Code.EQ, x.lo, y.lo), code.op(Code.EQ, x.hi, y.hi))); }
    if (k == 5) { V.Set s = set(a), t = set(b); if (s == null || t == null) throw ask("sets that don't fit"); Value[] j = Shape.join(s.list, t.list); if (j == null) throw ask("sets that don't fit"); return code.op(Code.EQ, move(s, j), move(t, j)); }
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

  private static Value[] members(Value v) { if (v instanceof IntervalValue) return ((IntervalValue) v).low > ((IntervalValue) v).high ? new Value[0] : new Value[] {IntValue.gen(((IntervalValue) v).low)}; if (v instanceof SetEnumValue) return Shape.elements((SetEnumValue) v); throw ask("no set that is listed"); }
  static void comparable(Value[] a, Value[] b) { if ((long) a.length * b.length > 1000000) throw ask("large sets"); for (Value x : a) for (Value y : b) if (!Shape.fits(x, y)) throw ask("members that can't be compared"); }
  /** TLC lists an interval when it compares it with something else. */
  void few(V v) { if (interval(v)) { V.Range r = range(v); code.need(code.op(Code.LT, code.op(Code.SUB, r.hi, r.lo), code.constant(1 << 20)), "a long interval"); } }
  static Value listed(Value v) { return v instanceof IntervalValue && !many((IntervalValue) v, 63) ? ((IntervalValue) v).toSetEnum() : v; }
  /** Whether it has more than `n` members. TLC's `size` fails if there are too many for 32 bits. */
  static boolean many(IntervalValue i, int n) { return (long) i.high - i.low >= n; }
  V.Set set(V v) {
    if (v instanceof V.Set) return (V.Set) v;
    if (v instanceof V.Range) {
      V.Range r = (V.Range) v; Long l = code.known(r.lo); int low = l == null ? -1 : (int) (long) l; Integer m = code.most.get(r.hi); int n = l != null && m != null ? Math.max(0, Math.min(40, m - low + 1)) : 16;
      int none = code.op(Code.LT, r.hi, r.lo), fits = code.op(Code.LT, r.hi, code.constant((long) low + n));
      if (l == null) fits = code.and(fits, code.not(code.op(Code.LT, r.lo, code.constant(low))));
      code.need(code.or(none, fits), "a long interval");
      int all = code.constant(n == 0 ? 0 : -1L >>> 64 - n), up = code.op(Code.SUB, code.op(Code.SHL, code.constant(1), code.op(Code.ADD, code.op(Code.SUB, r.hi, code.constant(low)), code.constant(1))), code.constant(1));
      int bits = code.op(Code.AND, up, all);
      if (l == null) bits = code.op(Code.AND, bits, code.op(Code.XOR, code.op(Code.SUB, code.op(Code.SHL, code.constant(1), code.op(Code.SUB, r.lo, code.constant(low))), code.constant(1)), code.constant(-1)));
      return new V.Set(V2.numbers(low, n), code.pick(none, code.constant(0), bits));
    }
    if (!(v instanceof V.Known)) return null;
    Value x = listed(((V.Known) v).v);
    if (!(x instanceof SetEnumValue)) return null;
    Value[] l = Shape.elements((SetEnumValue) x);
    return l.length > 63 || !Shape.all(l) ? null : new V.Set(l, code.constant(l.length == 0 ? 0 : -1L >>> 64 - l.length));
  }
  /** The bits of a set for a longer list. */
  int move(V.Set s, Value[] l) {
    if (V2.same(s.list, l)) return s.r;
    int r = code.constant(0);
    for (int i = 0; i < s.list.length; ) {
      int j = 0;
      while (!l[j].equals(s.list[i])) j++;
      int n = 1;
      while (i + n < s.list.length && l[j + n].equals(s.list[i + n])) n++;
      int part = code.op(Code.AND, s.r, code.constant((-1L >>> 64 - n) << i));
      r = code.op(Code.OR, r, j > i ? code.op(Code.SHL, part, code.constant(j - i)) : j < i ? code.op(Code.SHR, part, code.constant(i - j)) : part);
      i += n;
    }
    return r;
  }
  static int place(Value[] l, Value v) { for (Value x : l) if (!Shape.fits(x, v)) throw ask("a member that can't be compared"); for (int i = 0; i < l.length; i++) if (l[i].equals(v)) return i; return -1; }

  int member(V x, V s) {
    if (s instanceof V.SeqOf) {
      if (kind(x) != 6) throw ask("a member of a set of sequences");
      V.Seq q = seq(x); int r = code.constant(1);
      for (int i = 0; i < q.vals.length; i++) { int j = i, p = r; r = code.and(p, lazily(code.and(p, code.op(Code.LT, code.constant(i), q.len)), () -> member(q.vals[j], ((V.SeqOf) s).of), 1)); }
      return r;
    }
    if (s instanceof V.Lots) {
      V.Lots w = (V.Lots) s;
      if (w.kind == V.Lots.SUBSETS) { if (kind(x) != 5) throw ask("a member of a set of sets"); return subset(x, w.parts[0]); }
      if (kind(x) != 6 || x instanceof V.Seq) throw ask("a member of a set that is not listed");
      V.Fcn f = fcn(x);
      if (w.kind == V.Lots.PRODUCT) { if (f.kind != V.TUPLE) throw ask("a member of a set of tuples"); return f.vals.length != w.parts.length ? code.constant(0) : each(f.vals, i -> w.parts[i], 0); }
      if (w.kind == V.Lots.RECORDS) {
        if (f.kind != V.RECORD) throw ask("a member of a set of records");
        if (f.dom.length != w.names.length) return code.constant(0);
        return field(f, w, 0);
      }
      Value d = null; try { d = ((FunctionValue) sample(f)).getDomain(); } catch (RuntimeException e) { throw ask("a domain"); }
      if (f.dom.length > 0 && !Shape.all(f.dom)) throw ask("a domain");
      return lazily(equal(known(d), w.parts[0]), () -> each(f.vals, i -> w.parts[1], 0), 0);
    }
    if (s instanceof V.Range && kind(x) == 1) { V.Range r = (V.Range) s; int n = num(x); return code.and(code.not(code.op(Code.LT, n, r.lo)), code.not(code.op(Code.LT, r.hi, n))); }
    if (s instanceof V.Range) throw ask("a member of an interval");
    if (s instanceof V.Known || s instanceof V.Other) {
      Value v = value(s);
      if (s instanceof V.Known && x instanceof V.Known) { if (v instanceof SetEnumValue) comparable(new Value[] {((V.Known) x).v}, members(v)); try { return code.constant(v.member(((V.Known) x).v) ? 1 : 0); } catch (RuntimeException e) { throw ask("a member that can't be decided"); } }
      int k = kind(x);
      if (v instanceof IntervalValue) { IntervalValue i = (IntervalValue) v; if (k == 3) return code.constant(0); if (k != 1) { if (i.low > i.high) return code.constant(0); throw ask("not a number in an interval"); } int n = num(x); return code.and(code.not(code.op(Code.LT, n, code.constant(i.low))), code.not(code.op(Code.LT, code.constant(i.high), n))); }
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
    if (k == 6 && x instanceof V.Known || k == 5 && x instanceof V.Known) { int i = place(t.list, ((V.Known) x).v); return i < 0 ? code.constant(0) : code.op(Code.AND, code.op(Code.SHR, t.r, code.constant(i)), code.constant(1)); }
    if (k == 6 && Shape.atom(t.list[0]) == 0) {
      int r = code.constant(0);
      for (int i = 0; i < t.list.length; i++) { int e = equal(x, known(t.list[i])); r = code.or(r, code.and(e, code.op(Code.AND, code.op(Code.SHR, t.r, code.constant(i)), code.constant(1)))); }
      return r;
    }
    if (k == 4 && t.list[0] instanceof BoolValue) {
      int b = bool(x), r = code.constant(0);
      for (int i = 0; i < t.list.length; i++) { int in = code.op(Code.AND, code.op(Code.SHR, t.r, code.constant(i)), code.constant(1)); r = code.or(r, code.and(((BoolValue) t.list[i]).val ? b : code.not(b), in)); }
      return r;
    }
    if (k == 5 && t.list[0] instanceof SetEnumValue && set(x) != null) {
      for (Value y : t.list) if (!(y instanceof SetEnumValue)) throw ask("a member that can't be compared");
      int r = code.constant(0);
      for (int i = 0; i < t.list.length; i++) { int e = equal(x, known(t.list[i])); r = code.or(r, code.and(e, code.op(Code.AND, code.op(Code.SHR, t.r, code.constant(i)), code.constant(1)))); }
      return r;
    }
    if (k == 0 || k > 3 || k != Shape.atom(t.list[0])) { if (k == 3 || k != 0 && Shape.atom(t.list[0]) == 3) { few(x); return code.constant(0); } int e = code.op(Code.EQ, t.r, code.constant(0)); code.need(e, "a member that can't be compared"); return code.constant(0); }
    if (x instanceof V.Known) { int i = place(t.list, ((V.Known) x).v); return i < 0 ? code.constant(0) : code.op(Code.AND, code.op(Code.SHR, t.r, code.constant(i)), code.constant(1)); }
    int r = code.constant(0);
    for (int i = 0; i < t.list.length; i++) r = code.or(r, code.and(equal(x, known(t.list[i])), code.op(Code.AND, code.op(Code.SHR, t.r, code.constant(i)), code.constant(1))));
    return r;
  }
  interface Of { V get(int i); }
  int each(V[] l, Of s, int i) { if (i == l.length) return code.constant(1); int k = member(l[i], s.get(i)); return i == l.length - 1 ? k : lazily(k, () -> each(l, s, i + 1), 0); }
  int field(V.Fcn f, V.Lots w, int i) { if (i == f.vals.length) return code.constant(1); if (!((StringValue) f.dom[i]).val.equals(w.names[i])) return code.constant(0); int k = member(f.vals[i], w.parts[i]); return i == f.vals.length - 1 ? k : lazily(k, () -> field(f, w, i + 1), 0); }
  interface At { Value get(int i); }
  int all(V[] l, At s, int i) { if (i == l.length) return code.constant(1); int k = member(l[i], known(s.get(i))); return i == l.length - 1 ? k : lazily(k, () -> all(l, s, i + 1), 0); }
  int names(V.Fcn f, SetOfRcdsValue w, int i) { if (i == f.vals.length) return code.constant(1); if (!((StringValue) f.dom[i]).val.equals(w.names[i])) return code.constant(0); int k = member(f.vals[i], known(w.values[i])); return i == f.vals.length - 1 ? k : lazily(k, () -> names(f, w, i + 1), 0); }

  int subset(V a, V b) {
    if (a instanceof V.Known && b instanceof V.Known) { comparable(members(((V.Known) a).v), members(((V.Known) b).v)); try { return code.constant(((BoolValue) ((Enumerable) ((V.Known) a).v).isSubsetEq(((V.Known) b).v)).val ? 1 : 0); } catch (RuntimeException e) { throw ask("sets that can't be compared"); } }
    V.Set s = set(a);
    if (s == null) throw ask("a subset of a set that is not known");
    int r = code.constant(1);
    for (int i = 0; i < s.list.length; i++) { int j = i, q = r; r = lazily(q, () -> { int in = code.op(Code.AND, code.op(Code.SHR, s.r, code.constant(j)), code.constant(1)); return lazily(in, () -> member(known(s.list[j]), b), 1); }, 0); }
    return r;
  }
  V sets(int op, V a, V b) {
    if (a instanceof V.Known && b instanceof V.Known) {
      try {
        Value x = ((V.Known) a).v, y = ((V.Known) b).v;
        comparable(members(x), members(y));
        if (x instanceof Reducible && y instanceof Reducible) { Value r = op == OPCODE_cup ? ((Reducible) x).cup(y) : op == OPCODE_cap ? ((Reducible) x).cap(y) : ((Reducible) x).diff(y); r.normalize(); return known(r); }
      } catch (RuntimeException e) { }
      throw ask("sets that can't be joined");
    }
    V.Set s = set(a), t = set(b);
    if (s == null || t == null) throw ask("sets that are not known");
    Value[] l = Shape.join(s.list, t.list);
    if (l == null) throw ask("sets that don't fit");
    int x = move(s, l), y = move(t, l);
    if (op == OPCODE_cup && interval(b)) code.need(code.not(code.op(Code.EQ, x, code.constant(0))), "an interval or another set"); // {} \cup S is S itself
    return new V.Set(l, op == OPCODE_cup ? code.op(Code.OR, x, y) : op == OPCODE_cap ? code.op(Code.AND, x, y) : code.op(Code.AND, x, code.op(Code.XOR, y, code.constant(-1))));
  }
  V enumerated(V[] v) {
    boolean all = true;
    for (V x : v) all &= x instanceof V.Known;
    if (all) { Value[] l = new Value[v.length]; for (int i = 0; i < l.length; i++) l[i] = ((V.Known) v[i]).v; comparable(l, l); try { return known(new SetEnumValue(l, false).normalize()); } catch (RuntimeException e) { throw ask("a set that can't be put in order"); } }
    Value[] l = new Value[0];
    for (V x : v) for (Value y : may(x)) if ((l = Shape.join(l, new Value[] {y})) == null) throw ask("a set of values that are not known");
    int r = code.constant(0);
    for (V x : v) { int one = code.constant(0), any = code.constant(0); for (int i = 0; i < l.length; i++) { int k = equal(x, known(l[i])); any = code.or(any, k); one = code.op(Code.OR, one, code.op(Code.SHL, k, code.constant(i))); } code.need(any, "a member that is not in the list"); r = code.op(Code.OR, r, one); }
    return new V.Set(l, r);
  }
  /** Values that a description may stand for; a guess, so the code looks whether it is one of them. */
  List<Value> may(V x) {
    if (x instanceof V.Known) { if (!Shape.fits(((V.Known) x).v, ((V.Known) x).v)) throw ask("a set of values that are not known"); return Arrays.asList(((V.Known) x).v); }
    if (x instanceof V.Bool) return Arrays.asList(BoolValue.ValFalse, BoolValue.ValTrue);
    if (x instanceof V.Int) { List<Value> l = new ArrayList<>(); for (int i = -1; i < 15; i++) l.add(IntValue.gen(i)); return l; }
    if (x instanceof V.Fcn && ((V.Fcn) x).kind != V.INTERVAL && ((V.Fcn) x).kind != V.FUNCTION) { V.Fcn f = (V.Fcn) x; List<V[]> l = new ArrayList<>(); l.add(new V[0]); for (V y : f.vals) { List<V[]> n = new ArrayList<>(); for (V[] a : l) for (Value w : may(y)) { V[] b = Arrays.copyOf(a, a.length + 1); b[a.length] = known(w); n.add(b); if (n.size() > 63) throw ask("a set of values that are not known"); } l = n; } List<Value> r = new ArrayList<>(); for (V[] a : l) r.add(V2.build(new V.Fcn(f.kind, f.dom, a), null, null)); return r; }
    throw ask("a set of values that are not known");
  }
  V filter(OpApplNode e, Scope c, V[] s0, V[] s1) {
    if (e.isBdedQuantATuple()[0]) throw ask("a filter with a tuple");
    V.Set s = set(eval(e.getBdedQuantBounds()[0], c, s0, s1));
    if (s == null) throw ask("a filter of a set that is not known");
    int r = code.constant(0);
    for (int i = 0; i < s.list.length; i++) { Scope t = c.cons(e.getBdedQuantSymbolLists()[0][0], known(s.list[i])); int in = code.op(Code.AND, code.op(Code.SHR, s.r, code.constant(i)), code.constant(1)); int k = lazily(in, () -> bool(eval(e.getArgs()[0], t, s0, s1)), 0); r = code.op(Code.OR, r, code.op(Code.SHL, k, code.constant(i))); }
    return new V.Set(s.list, r);
  }

  /** Whether something works for constants alone; then TLC does it. */
  V tried(OpApplNode e, Scope c, V[] s0, V[] s1) { try { return constant(e, c, s0, s1); } catch (Code.Ask x) { return null; } }
  /** {e : x \in S} */
  V map(OpApplNode e, Scope c, V[] s0, V[] s1) {
    V k = tried(e, c, s0, s1);
    if (k != null) return k;
    List<Scope> l = new ArrayList<>(); List<Integer> there = new ArrayList<>();
    bounds(e, c, s0, s1, l, there);
    List<Value> v = new ArrayList<>(); Value[] all = new Value[0];
    for (int i = 0; i < l.size(); i++) {
      int j = i; V[] r = new V[1];
      if (code.is(there.get(i), 0)) { v.add(null); continue; }
      List<Code.Ins> b = code.block(() -> r[0] = eval(e.getArgs()[0], l.get(j), s0, s1));
      if (!Code.simple(b) || !(r[0] instanceof V.Known) || !Shape.fits(((V.Known) r[0]).v, ((V.Known) r[0]).v)) throw ask("a set of values that are not known");
      code.cur.addAll(b); v.add(((V.Known) r[0]).v); all = Shape.join(all, new Value[] {v.get(i)});
      if (all == null) throw ask("a set that can't be put in order");
    }
    int r = code.constant(0);
    for (int i = 0; i < v.size(); i++) if (v.get(i) != null) r = code.op(Code.OR, r, code.op(Code.SHL, there.get(i), code.constant(place(all, v.get(i)))));
    return new V.Set(all, r);
  }
  /** CHOOSE x \in S : p, the first one in TLC's order. */
  V first(OpApplNode e, Scope c, V[] s0, V[] s1) {
    V k = tried(e, c, s0, s1);
    if (k != null) return k;
    List<Scope> l = new ArrayList<>(); List<Integer> there = new ArrayList<>();
    bounds(e, c, s0, s1, l, there);
    if (l.size() > 64) throw ask("CHOOSE from a large set");
    return first(e, l, there, 0, s0, s1);
  }
  V first(OpApplNode e, List<Scope> l, List<Integer> there, int i, V[] s0, V[] s1) {
    if (i == l.size()) throw ask("CHOOSE without a value");
    Scope t = l.get(i);
    if (e.isBdedQuantATuple()[0]) throw ask("CHOOSE with a tuple");
    int k = lazily(there.get(i), () -> bool(eval(e.getArgs()[0], t, s0, s1)), 0);
    return choose(k, () -> (V) t.value, () -> first(e, l, there, i + 1, s0, s1));
  }

  /** The members of a set in TLC's order: sorted for bounds, as they come for `x' \in S`. */
  void elements(V s, boolean sorted, java.util.function.Consumer<V> then) {
    if (s instanceof V.Known || s instanceof V.Other) {
      if (!(value(s) instanceof Enumerable)) throw ask("a set that can't be listed");
      List<Value> l = list(value(s), sorted);
      for (Value v : l) { if (l.size() == 1) then.accept(known(v)); else alone(() -> then.accept(known(v))); }
      return;
    }
    V.Set t = set(s);
    if (t == null) throw ask("a set that is not known");
    for (int i = 0; i < t.list.length; i++) { int j = i; code.when(code.op(Code.AND, code.op(Code.SHR, t.r, code.constant(i)), code.constant(1)), () -> then.accept(known(t.list[j]))); }
  }
  /** A new object for the same set, without anything that TLC may have filled in or not. */
  private static Value fresh(Value v) {
    if (plain(v)) return v;
    if (v instanceof SubsetValue && !(v instanceof KSubsetValue)) return new SubsetValue(fresh(((SubsetValue) v).set));
    if (v instanceof UnionValue) return new UnionValue(fresh(((UnionValue) v).set));
    if (v instanceof SetCupValue) return new SetCupValue(fresh(((SetCupValue) v).set1), fresh(((SetCupValue) v).set2));
    if (v instanceof SetCapValue) return new SetCapValue(fresh(((SetCapValue) v).set1), fresh(((SetCapValue) v).set2));
    if (v instanceof SetDiffValue) return new SetDiffValue(fresh(((SetDiffValue) v).set1), fresh(((SetDiffValue) v).set2));
    if (v instanceof SetOfFcnsValue) return new SetOfFcnsValue(fresh(((SetOfFcnsValue) v).domain), fresh(((SetOfFcnsValue) v).range));
    if (v instanceof SetOfRcdsValue) return new SetOfRcdsValue(((SetOfRcdsValue) v).names.clone(), fresh(((SetOfRcdsValue) v).values), true);
    if (v instanceof SetOfTuplesValue) return new SetOfTuplesValue(fresh(((SetOfTuplesValue) v).sets));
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
    if (v instanceof IntervalValue && many((IntervalValue) v, 2000) || v instanceof SubsetValue && Shape.long_(((SubsetValue) v).set)) throw ask("a large set");
    try { ValueEnumeration n = sorted ? ((Enumerable) v).elements(Enumerable.Ordering.NORMALIZED) : ((Enumerable) v).elements(); Value x; while ((x = n.nextElement()) != null) { if (l.size() == 2000) throw ask("a large set"); x.deepNormalize(); l.add(x); } } catch (Code.Ask e) { throw e; } catch (RuntimeException e) { throw ask("a set that can't be listed"); }
    return l;
  }
  /** All bindings of a quantifier, with the register that says whether it is there. TLC goes through the first name fastest. */
  void bounds(OpApplNode e, Scope c, V[] s0, V[] s1, List<Scope> out, List<Integer> there) {
    FormalParamNode[][] f = e.getBdedQuantSymbolLists(); boolean[] tuple = e.isBdedQuantATuple(); ExprNode[] d = e.getBdedQuantBounds();
    List<FormalParamNode[]> names = new ArrayList<>(); List<Boolean> split = new ArrayList<>(); List<Value[]> values = new ArrayList<>(); List<V.Set> sets = new ArrayList<>();
    for (int i = 0; i < f.length; i++) {
      V s = eval(d[i], c, s0, s1); Value[] l; V.Set t = null;
      if (s instanceof V.Known || s instanceof V.Other) { if (!(value(s) instanceof Enumerable)) throw ask("a set that can't be listed"); l = list(value(s), true).toArray(new Value[0]); } else { t = set(s); if (t == null) throw ask("a set that is not known"); l = t.list; }
      for (int j = 0; j < (tuple[i] ? 1 : f[i].length); j++) { names.add(tuple[i] ? f[i] : new FormalParamNode[] {f[i][j]}); split.add(tuple[i]); values.add(l); sets.add(t); }
    }
    long n = 1;
    for (Value[] l : values) n *= l.length;
    if (n > 5000) throw ask("many bindings");
    int[] at = new int[values.size()];
    for (long k = 0; k < n; k++) {
      Scope t = c; int in = code.constant(1);
      for (int i = 0; i < at.length; i++) {
        Value v = values.get(i)[at[i]];
        if (split.get(i)) { if (!(v instanceof TupleValue) || ((TupleValue) v).elems.length != names.get(i).length) throw ask("a tuple of names"); for (int j = 0; j < names.get(i).length; j++) t = t.cons(names.get(i)[j], known(((TupleValue) v).elems[j])); }
        else t = t.cons(names.get(i)[0], known(v));
        if (sets.get(i) != null) in = code.and(in, code.op(Code.AND, code.op(Code.SHR, sets.get(i).r, code.constant(at[i])), code.constant(1)));
      }
      out.add(t); there.add(in);
      for (int i = 0; i < at.length; i++) { if (++at[i] < values.get(i).length) break; at[i] = 0; }
    }
  }
  void known(OpApplNode e, Scope c, V[] s0, V[] s1, java.util.function.Consumer<Scope> then) { List<Scope> l = new ArrayList<>(); List<Integer> t = new ArrayList<>(); bounds(e, c, s0, s1, l, t); for (int i = 0; i < l.size(); i++) { if (!code.is(t.get(i), 1)) throw ask("a set that is not known"); then.accept(l.get(i)); } }
  void each(OpApplNode e, Scope c, V[] s0, V[] s1, java.util.function.Consumer<Scope> then) { List<Scope> l = new ArrayList<>(); List<Integer> t = new ArrayList<>(); bounds(e, c, s0, s1, l, t); for (int i = 0; i < l.size(); i++) { Scope s = l.get(i); if (code.is(t.get(i), 1)) alone(() -> then.accept(s)); else code.when(t.get(i), () -> then.accept(s)); } }
  /** \E or \A: TLC stops at the first member that decides, so what comes later can't fail. */
  int any(List<Scope> l, List<Integer> there, int i, SemanticNode body, V[] s0, V[] s1, boolean all) {
    if (i == l.size()) return code.constant(all ? 1 : 0);
    int k = lazily(there.get(i), () -> bool(eval(body, l.get(i), s0, s1)), all ? 1 : 0);
    if (i == l.size() - 1) return k;
    int r = k;
    for (int j = i + 1; j < l.size(); j++) { int m = j, q = r; r = lazily(all ? q : code.not(q), () -> lazily(there.get(m), () -> bool(eval(body, l.get(m), s0, s1)), all ? 1 : 0), all ? 0 : 1); }
    return r;
  }

  // ---------------------------------------------------------------- functions

  V record(ExprOrOpArgNode[] args, Scope c, V[] s0, V[] s1) {
    UniqueString[] n = new UniqueString[args.length]; V[] v = new V[args.length];
    for (int i = 0; i < n.length; i++) { ExprOrOpArgNode[] p = ((OpApplNode) args[i]).getArgs(); n[i] = ((StringValue) p[0].getToolObject(id)).getVal(); v[i] = eval(p[1], c, s0, s1); }
    Integer[] o = new Integer[n.length]; for (int i = 0; i < o.length; i++) o[i] = i;
    Arrays.sort(o, (a, b) -> n[a].compareTo(n[b]));
    Value[] d = new Value[n.length]; V[] w = new V[n.length];
    for (int i = 0; i < o.length; i++) { if (i > 0 && n[o[i]].equals(n[o[i - 1]])) throw ask("a field that comes twice"); d[i] = new StringValue(n[o[i]]); w[i] = v[o[i]]; }
    return pack(new V.Fcn(V.RECORD, d, w));
  }
  V function(OpApplNode e, Scope c, V[] s0, V[] s1) {
    if (keep == 2) throw ask("a function inside of a value that is applied");
    if (keep == 0) return function1(e, c, s0, s1);
    made++; int k = keep; keep = outer; try { return function1(e, c, s0, s1); } finally { keep = k; }
  }
  private V function1(OpApplNode e, Scope c, V[] s0, V[] s1) {
    FormalParamNode[][] f = e.getBdedQuantSymbolLists();
    if (f.length != 1 || f[0].length != 1 || e.isBdedQuantATuple()[0]) {
      for (boolean b : e.isBdedQuantATuple()) if (b) throw ask("a function of tuples");
      List<Scope> l = new ArrayList<>(); List<Integer> there = new ArrayList<>(); bounds(e, c, s0, s1, l, there);
      int n = 0; for (FormalParamNode[] g : f) n += g.length;
      if (l.isEmpty() || l.size() > 200 || n == 1) throw ask("a function of several arguments");
      TreeMap<Value, V> m = new TreeMap<>((x, y) -> x.compareTo(y));
      for (int i = 0; i < l.size(); i++) { if (!code.is(there.get(i), 1)) throw ask("a domain that is not known"); Value[] t = new Value[n]; Scope s = l.get(i); for (int j = n - 1; j >= 0; j--) { t[j] = ((V.Known) s.value).v; s = s.next; } m.put(new TupleValue(t), eval(e.getArgs()[0], l.get(i), s0, s1)); }
      Value[] d = m.keySet().toArray(new Value[0]);
      if (!Shape.all(d)) throw ask("a domain");
      return pack(new V.Fcn(V.FUNCTION, d, m.values().toArray(new V[0])));
    }
    V d = eval(e.getBdedQuantBounds()[0], c, s0, s1);
    if (!(d instanceof V.Known)) throw ask("a domain that is not known");
    Value s = ((V.Known) d).v; Value[] l; int form = V.FUNCTION;
    if (s instanceof IntervalValue) { IntervalValue i = (IntervalValue) s; if (many(i, 200)) throw ask("a large domain"); l = V2.numbers(i.low, i.size()); form = V.INTERVAL; if (l.length == 0) throw ask("an empty domain"); }
    else if (s instanceof SetEnumValue) { l = Shape.elements((SetEnumValue) s); if (l.length == 0 || l.length > 200 || !Shape.all(l)) throw ask("a domain"); }
    else throw ask("a domain");
    V[] v = new V[l.length];
    for (int i = 0; i < v.length; i++) v[i] = eval(e.getArgs()[0], c.cons(f[0][0], known(l[i])), s0, s1);
    return pack(new V.Fcn(form, l, v));
  }
  V at(V f, V a) {
    if (f instanceof V.Seq) {
      V.Seq s = seq(f); int n = num(a);
      if (s.vals.length == 0) throw ask("an argument outside of the domain");
      code.need(code.and(code.op(Code.LT, code.constant(0), n), code.not(code.op(Code.LT, s.len, n))), "an argument outside of the domain");
      if (code.known(n) != null) { long i = code.known(n); if (i < 1 || i > s.vals.length) throw ask("an argument outside of the domain"); return s.vals[(int) i - 1]; }
      V r = s.vals[s.vals.length - 1];
      for (int i = s.vals.length - 2; i >= 0; i--) { int q = code.op(Code.EQ, n, code.constant(i + 1)); r = merge(s.vals[i], r, (x, y) -> code.pick(q, x, y)); }
      return r;
    }
    V.Fcn g = fcn(f);
    if (g.dom.length == 0) throw ask("an empty function");
    int k = kind(a);
    if (k == 0 || Shape.atom(g.dom[0]) != 0 && k != Shape.atom(g.dom[0]) || Shape.atom(g.dom[0]) == 0 && k != kind(known(g.dom[0]))) throw ask("an argument of another kind");
    if (a instanceof V.Known) { int i = place(g.dom, ((V.Known) a).v); if (i < 0) throw ask("an argument outside of the domain"); return g.vals[i]; }
    int[] is = new int[g.dom.length]; int any = code.constant(0);
    for (int i = 0; i < is.length; i++) { is[i] = equal(a, known(g.dom[i])); any = code.or(any, is[i]); }
    code.need(any, "an argument outside of the domain");
    V r = g.vals[is.length - 1];
    for (int i = is.length - 2; i >= 0; i--) { int q = is[i]; r = merge(g.vals[i], r, (x, y) -> code.pick(q, x, y)); }
    return r;
  }
  V except(ExprOrOpArgNode[] args, Scope c, V[] s0, V[] s1) {
    V r = eval(args[0], c, s0, s1); if (keep == 1) keep = 2; // `apply` puts it back
    for (int i = 1; i < args.length; i++) {
      ExprOrOpArgNode[] p = ((OpApplNode) args[i]).getArgs(); SemanticNode[] path = ((OpApplNode) p[0]).getArgs();
      V[] l = new V[path.length];
      for (int j = 0; j < l.length; j++) l[j] = eval(path[j], c, s0, s1);
      V at = r;
      for (V x : l) at = at(at, x);
      V v = eval(p[1], c.cons(EXCEPT_AT, at), s0, s1);
      r = put(r, l, 0, v);
    }
    return r;
  }
  V put(V f, V[] path, int i, V v) {
    if (i == path.length) return v;
    if (f instanceof V.Seq) { // `at` has looked whether the place is there
      V.Seq s = (V.Seq) f; int n = num(path[i]); V[] w = s.vals.clone();
      for (int j = 0; j < w.length; j++) { int k = code.op(Code.EQ, n, code.constant(j + 1)); if (!code.is(k, 0)) w[j] = merge(put(w[j], path, i + 1, v), w[j], (x, y) -> code.pick(k, x, y)); }
      return seq(s.len, w);
    }
    V.Fcn g = fcn(f); V[] w = g.vals.clone();
    if (path[i] instanceof V.Known) { int j = place(g.dom, ((V.Known) path[i]).v); w[j] = put(w[j], path, i + 1, v); }
    else for (int j = 0; j < w.length; j++) { int k = equal(path[i], known(g.dom[j])); w[j] = merge(put(w[j], path, i + 1, v), w[j], (x, y) -> code.pick(k, x, y)); }
    return pack(new V.Fcn(g.kind, g.dom, w));
  }

  // ---------------------------------------------------------------- the standard modules

  V method(MethodValue m, V[] a) {
    String n = m.toString();
    boolean all = true;
    for (V v : a) all &= v instanceof V.Known;
    int i = n.indexOf("tlc2.module."), j = n.indexOf('(', i);
    String name = i < 0 || j < 0 ? "" : n.substring(n.lastIndexOf(' ', j) + 1, j).substring("tlc2.module.".length());
    boolean pure = name.startsWith("Naturals.") || name.startsWith("Integers.") || name.startsWith("Sequences.") || name.equals("FiniteSets.Cardinality") || name.equals("TLC.Assert") || name.equals("TLC.MakeFcn") || name.equals("TLC.CombineFcn");
    if (!pure) throw ask("the method " + (name.isEmpty() ? "of a user" : name));
    if (all && !name.equals("Sequences.Seq")) { Value[] v = new Value[a.length]; for (int k = 0; k < v.length; k++) v[k] = ((V.Known) a[k]).v; if (QuietTool.makes(m, v)) throw ask("a new string"); try { Value r = m.eval(v, EvalControl.Clear); r.deepNormalize(); return known(r); } catch (RuntimeException e) { throw ask("a constant that can't be worked out"); } }
    return method(name.substring(name.indexOf('.') + 1), name, a);
  }
  private V method(String op, String name, V[] a) {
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
      case "Assert": code.need(bool(a[0]), "an assertion that fails"); return known(BoolValue.ValTrue);
      case "Concat": if (a[0] instanceof V.Seq || a[1] instanceof V.Seq) {
        V.Seq s = seq(a[0]), t = seq(a[1]); V[] w = new V[s.vals.length + t.vals.length];
        if (w.length > 16) throw ask("a long sequence");
        for (int i = 0; i < w.length; i++) {
          V r = null;
          for (int n = s.vals.length; n >= 0; n--) { V x = i < n ? s.vals[i] : i - n < t.vals.length ? t.vals[i - n] : null; if (x == null) x = zero(t.vals.length > 0 ? t.vals[0] : s.vals[0]); if (r == null) { r = x; continue; } int k = code.op(Code.EQ, s.len, code.constant(n)); r = merge(x, r, (p, q) -> code.pick(k, p, q)); }
          w[i] = r;
        }
        return seq(code.op(Code.ADD, s.len, t.len), w);
      } { V.Fcn f = fcn(a[0]), g = fcn(a[1]); if (f.kind != V.TUPLE || g.kind != V.TUPLE) throw ask("a sequence"); V[] v = Arrays.copyOf(f.vals, f.vals.length + g.vals.length); System.arraycopy(g.vals, 0, v, f.vals.length, g.vals.length); return pack(new V.Fcn(V.TUPLE, V2.numbers(1, v.length), v)); }
      case "Seq": return new V.SeqOf(a[0]);
      case "Cardinality": { if (a[0] instanceof V.Range) { V.Range r = (V.Range) a[0]; return in(code.pick(code.op(Code.LT, r.hi, r.lo), code.constant(0), code.op(Code.ADD, code.op(Code.SUB, r.hi, r.lo), code.constant(1)))); } V.Set s = set(a[0]); if (s == null) throw ask("a set that is not known"); return new V.Int(code.put(Code.COUNT, s.r, s.r, 0, 0)); }
      case "Len": if (a[0] instanceof V.Seq) return new V.Int(seq(a[0]).len); { V.Fcn f = fcn(a[0]); if (f.kind != V.TUPLE) throw ask("a sequence"); return known(IntValue.gen(f.vals.length)); }
      case "Head": if (a[0] instanceof V.Seq) { V.Seq s = seq(a[0]); if (s.vals.length == 0) throw ask("an empty sequence"); code.need(code.op(Code.LT, code.constant(0), s.len), "an empty sequence"); return s.vals[0]; } { V.Fcn f = fcn(a[0]); if (f.kind != V.TUPLE || f.vals.length == 0) throw ask("a sequence"); return f.vals[0]; }
      case "Tail": if (a[0] instanceof V.Seq) { V.Seq s = seq(a[0]); int n = s.vals.length; if (n == 0) throw ask("an empty sequence"); code.need(code.op(Code.LT, code.constant(0), s.len), "an empty sequence"); V[] w = Arrays.copyOfRange(s.vals, 1, n); int l = code.op(Code.SUB, s.len, code.constant(1)); return seq(l, w); } { V.Fcn f = fcn(a[0]); if (f.kind != V.TUPLE || f.vals.length == 0) throw ask("a sequence"); return pack(new V.Fcn(V.TUPLE, V2.numbers(1, f.vals.length - 1), Arrays.copyOfRange(f.vals, 1, f.vals.length))); }
      case "Append": if (a[0] instanceof V.Seq) {
        V.Seq s = seq(a[0]); V[] w = Arrays.copyOf(s.vals, s.vals.length + 1);
        for (int i = 0; i < w.length; i++) { int k = code.op(Code.EQ, s.len, code.constant(i)); w[i] = merge(a[1], i < s.vals.length ? s.vals[i] : zero(a[1]), (x, y) -> code.pick(k, x, y)); }
        return seq(code.op(Code.ADD, s.len, code.constant(1)), w);
      } { V.Fcn f = fcn(a[0]); if (f.kind != V.TUPLE) throw ask("a sequence"); V[] v = Arrays.copyOf(f.vals, f.vals.length + 1); v[v.length - 1] = a[1]; return pack(new V.Fcn(V.TUPLE, V2.numbers(1, v.length), v)); }
      case "DotDot": return new V.Range(num(a[0]), num(a[1]));
      case "SubSeq": {
        V.Seq s = seq(a[0]); int m = num(a[1]), n = num(a[2]), none = code.op(Code.LT, n, m);
        code.need(code.or(none, code.and(code.op(Code.LT, code.constant(0), m), code.not(code.op(Code.LT, s.len, n)))), "a part outside of the sequence");
        int len = code.pick(none, code.constant(0), code.op(Code.ADD, code.op(Code.SUB, n, m), code.constant(1))); V[] w = new V[s.vals.length];
        for (int i = 0; i < w.length; i++) {
          V r = zero(s.vals[i]); int used = code.op(Code.LT, code.constant(i), len);
          for (int j = 0; i + j < w.length; j++) { int k = code.and(used, code.op(Code.EQ, m, code.constant(j + 1))); r = merge(s.vals[i + j], r, (p, q) -> code.pick(k, p, q)); }
          w[i] = r;
        }
        return seq(len, w);
      }
      default: throw ask("the method " + name);
    }
  }
  /** A number of 32 bits; a larger one is an error in TLC. */
  V in(int r) { Long k = code.known(r); if (k != null) { if (k != (int) (long) k) throw ask("an overflow"); return new V.Int(r); } int ok = code.op(Code.EQ, code.op(Code.SHR, code.op(Code.ADD, r, code.constant(1L << 31)), code.constant(32)), code.constant(0)); code.need(ok, "an overflow"); return new V.Int(r); }
}
