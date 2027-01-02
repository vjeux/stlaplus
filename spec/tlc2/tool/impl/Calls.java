package tlc2.tool.impl;

import java.util.*;
import tla2sany.semantic.*;
import tlc2.tool.*;
import tlc2.tool.coverage.CostModel;
import tlc2.util.Context;
import tlc2.value.impl.*;
import util.UniqueString;

/**
 * What TLC's evaluator does for the use of a name and for the call of a definition, without the parts that come to the same each time. `spec/WHY.md`, "Names and calls", says why nobody can notice any of it.
 *
 * TLC looks for a name in the context, then for a value of its symbol, then for one of its body. The last two don't change any more once the tool is there ({@link #stands}). And it makes a {@link LazyValue} for each argument, which works it out when somebody asks. For a definition that only asks for values in the state that it is
 * worked out in (`Stirs`), an argument that has its value already can go along as a value ({@link #given}), and one that the body asks for before it does anything else can be worked out at the call ({@link #first}).
 */
final class Calls implements ToolGlobals {

  /** The value of a variable. If there is no state, Java names what is null in its text, and in TLC (`Spec.lookup`) that is `s`. */
  static Object variable(final SymbolNode n, final TLCState s) { return s.lookup(n.getName()); }

  /** What TLC has for a name without arguments: a value, one that somebody has to work out first, or something else. */
  @Here static Object found(final SymbolNode n, final Context c, final Moment m) {
    if (n instanceof FormalParamNode) return c.lookup(n); Object v = n.bound ? c.lookup(n, n.getKind() == VariableDeclKind && EvalControl.isPrimed(m.control)) : null; if (v == null) { v = n.stands; if (v == n && n.getKind() == VariableDeclKind) v = variable(n, m.s0); } return v;
  }
  /** The value of a name without arguments, if it is there already: then nothing happens when somebody asks for it. Else null. */
  static Value now(final SymbolNode n, final Context c, final Moment m) {
    final Object v = found(n, c, m); return v instanceof LazyValue ? m.s1 != null ? ((LazyValue) v).there(m.control) : null : v instanceof Value && !(v instanceof OpValue) ? (Value) v : null;
  }

  /** A place where a definition is called, see `Forms.CALL`. */
  static final class Site extends Known {
    final Expr body, a1, a2, a3; final FormalParamNode p1, p2, p3; final int h1, h2, h3; /** The symbols of those that are only names: then nobody has to look at the argument itself. */ final Object n1, n2, n3; /** How many expressions TLC counts before the body begins, for those that only have to be looked up: these three together with the call. */ final int k1, k2, k3; final OpDefNode d; final FormalParamNode[] formals; final Expr[] args; final int[] first;
    Site(final Tool t, final OpDefNode d, final Expr[] args) { this.d = d; this.formals = d.getParams(); this.args = args; this.first = Calls.first(t, d); this.body = Expr.of(d.getBody()); final int n = args.length; a1 = n > 0 ? args[0] : null; a2 = n > 1 ? args[1] : null; a3 = n > 2 ? args[2] : null; p1 = n > 0 ? formals[0] : null; p2 = n > 1 ? formals[1] : null; p3 = n > 2 ? formals[2] : null; h1 = n > 0 ? first[0] : 0; h2 = n > 1 ? first[1] : 0; h3 = n > 2 ? first[2] : 0; n1 = name(a1); n2 = name(a2); n3 = name(a3); k1 = 1 + costs(a1, h1); k2 = costs(a2, h2); k3 = costs(a3, h3); this.asked = Answers.number(t, d); }
    /** 0, or the number of the definition if its last answers are kept, see `Answers`. It only changes while the constants get their values, see `Stirs.early`. */ int asked;
    private static Object name(final Expr a) { return a != null && a.form == Forms.NAME ? a.held : null; }
    private static int costs(final Expr a, final int h) { return a != null && h != LATER ? a.count : 0; }
  }
  /** The names of a LET without arguments, see `Forms.LET`; `first` as for a call. */
  static final class Names extends Known { final OpDefNode[] names; final Expr[] texts; final int[] first; final Expr body; /** Whether there is only one name, and the body asks for it first, and it only has to be looked up. */ final boolean simple; Names(final OpDefNode[] n, final Expr[] x, final int[] f, final Expr b) { names = n; texts = x; first = f; body = b; simple = n.length == 1 && f[0] != LATER && x[0].way != 0; } }
  /** Null if somebody could ask for one of them in another state: then TLC does it. All names of a LET have the same mark, see `Stirs`. */
  static Names names(final Tool t, final Expr e, final LetInNode a) {
    final OpDefNode[] d = a.getLets(); if (d.length == 0 || !d[0].still || !t.calm) return null; final int[] f = first(t, a, d); int n = 0; for (final OpDefNode x : d) if (x.getArity() == 0) n++;
    final OpDefNode[] names = new OpDefNode[n]; final Expr[] texts = new Expr[n]; final int[] first = new int[n]; n = 0; for (int i = 0; i < d.length; i++) if (d[i].getArity() == 0) { if (!d[i].bound) d[i].bind(); names[n] = d[i]; texts[n] = Forms.in(t, e, d[i].getBody()); first[n++] = f[i]; }
    return new Names(names, texts, first, Forms.in(t, e, a.getBody()));
  }

  /** The number of the built-in operator with this name; 0 if there is none. */
  static int code(final SymbolNode n) { final int k = n.code; return k > 0 ? k : k < 0 ? 0 : learn(n); }
  private static int learn(final SymbolNode n) { final int k = BuiltInOPs.getOpCode(n.getName()); n.code = k == 0 ? -1 : k; return k; }

  /** What TLC finds for a name that no context has: the symbol itself if there is nothing else. A constant with a definition in its place stands for the value, if nobody can notice that. Only for a tool that is ready. */
  static Object stands(final Tool t, final SymbolNode n) {
    Object v = t.lookup(n, Context.Empty, false); if (t.young) { Forms.young(n); n.stands = v; return v; } // the value of a steady constant only counts until the next definition has its own
    if (v instanceof OpDefNode && n.getArity() == 0) { final Value k = t.steady(n); if (k != null) v = k; }
    n.stands = v; return v;
  }

  /**
   * What goes into the context for an argument, if everybody who can ask for it asks in the state `s0`: its value if it is there already, or if it is a field of a record that is there; else what works it out later. `c`: the names at the call.
   */
  @Apart static Object given(final Tool t, final Expr e, final Context c, final Moment m) {
    int k = e.form; if (k == 0 && t.swift) { Forms.look(t, e); k = e.form; }
    switch (k) {
      case Forms.VALUE: case Forms.NUMBER: case Forms.CONSTANT: case Forms.FIRM: return e.value;
      case Forms.NAME: { final Value v = c.near(e.held); if (v != null) return v; break; }
      case Forms.FIELD: { final Value v = t.there(e, c.near(e.held)); if (v != null) return v; final Value w = field(t, (OpApplNode) e.node, c, m); if (w != null) return w; break; }
      default: break;
    }
    final SemanticNode n = e.node; if (n instanceof OpApplNode) {
      final OpApplNode a = (OpApplNode) n; final ExprOrOpArgNode[] l = a.args(); if (l != null && l.length == 0 && code(a.getOperator()) == 0) { // null: plain data, never a name
        final Object v = there(t, a.getOperator(), c, m); if (v != null) return v; }
    } else if (n instanceof NumeralNode || n instanceof StringNode) { final Object v = n.getToolObject(Tool.toolId); if (v != null) return v; }
    else if (n instanceof AtNode) { final Object v = c.lookup(EXCEPT_AT); if (v instanceof Value) return v; }
    else if (!(n instanceof ExprNode)) return t.getVal((ExprOrOpArgNode) n, c, true, m.cm, Tool.toolId);
    return LazyValue.calm(e, c, m.control, m.cm);
  }
  /** What an instance puts in place of a constant, if it is a number, a string, a constant or a name that has its value already: that is the same in each state, so nobody has to work it out for one of them. Else null. */
  static Value constant(final Tool t, final SemanticNode n, final Context c) {
    if (!(n instanceof ExprNode)) return null; final Expr e = Expr.of(n); if (e.form == 0 || e.form == Forms.ONCE) Forms.look(t, e); switch (e.form) { case Forms.VALUE: case Forms.NUMBER: case Forms.CONSTANT: return e.value; case Forms.NAME: return c.near(e.held); default: return null; }
  }
  /** The value of a name if it is there, or what TLC has put off for it, if all who ask that do so in the same state. Null if somebody has to work something out. */
  private static Object there(final Tool t, final SymbolNode n, final Context c, final Moment m) {
    Object v = n.bound ? c.lookup(n, n.getKind() == VariableDeclKind && EvalControl.isPrimed(m.control)) : null;
    if (v == null) {
      v = t.swift ? n.stands : t.lookup(n, Context.Empty, false); if (v == null) v = stands(t, n);
      if (v == n) return n.getKind() == VariableDeclKind ? variable(n, m.s0) : null;
    } else if (v instanceof LazyValue) { final LazyValue l = (LazyValue) v; if (t.loud || !l.isCalm()) return null; final Value w = l.there(m.control); return w != null ? w : l; }
    return v instanceof Value && !(v instanceof OpValue) && !(v instanceof LazyValue) ? v : null;
  }
  /** r.f and r.f.g, where the value of r is there and has that field. Nothing can fail then, and nothing is printed. */
  private static Value field(final Tool t, final OpApplNode a, final Context c, final Moment m) {
    final ExprOrOpArgNode[] l = a.args(); if (!(l[0] instanceof OpApplNode)) return null; final OpApplNode b = (OpApplNode) l[0]; final int k = code(b.getOperator());
    final Object r = k == OPCODE_rs ? field(t, b, c, m) : k == 0 && b.args().length == 0 ? there(t, b.getOperator(), c, m) : null; if (!(r instanceof RecordValue)) return null; final Expr e = Expr.of(a); final UniqueString f = e.field; return f == null ? null : ((RecordValue) r).select(f, e);
  }

  /** How a call treats an argument: it is worked out when somebody asks for it, before the call, or before the call and as a function that is only applied (`EvalControl.KeepLazy`). */
  static final int LATER = 0, NOW = 1, LISTLESS = 2;
  /**
   * One of these for each argument of `d`. Those that its body asks for before anything else can be worked out before the call, in the order in which it asks. That is only done as long as this is also the order in which they stand: the first one that would come before another one that has been there already ends the list.
   */
  static int[] first(final Tool t, final OpDefNode d) {
    int[] l = d.first; if (l != null) return l; final FormalParamNode[] p = d.getParams(); for (final FormalParamNode n : p) if (!n.bound) n.bind(); final int[] none = new int[p.length]; d.first = none; // for one that calls itself
    final Asks a = new Asks(t, p, null); a.go(d.getBody(), false); l = new int[p.length]; int last = -1; boolean any = false;
    for (final int x : a.first) { final int i = x >> 1; if (i <= last) break; last = i; l[i] = (x & 1) != 0 ? LISTLESS : NOW; any = true; } if (!any) return none; d.first = l; return l;
  }
  /**
   * The same for the names of a LET: those that its body asks for before anything else. They are worked out where the LET begins, one after the other, and each one only sees those in front of it. So the list ends where somebody asks for one that stands further up. An operator that is one of them counts as a number, but is never asked for here.
   */
  static int[] first(final Tool t, final LetInNode e, final OpDefNode[] d) {
    int[] l = d[0].names; if (l != null) return l; l = new int[d.length]; final SemanticNode[] x = new SemanticNode[d.length]; for (int i = 0; i < x.length; i++) { x[i] = d[i].getBody(); if (d[i].getInRecursive()) { d[0].names = l; return l; } }
    final Asks a = new Asks(t, d, x); a.go(e.getBody(), false); int last = -1; for (final int y : a.first) { final int i = y >> 1; if (i <= last || d[i].getArity() != 0) break; last = i; l[i] = (y & 1) != 0 ? LISTLESS : NOW; } d[0].names = l; return l;
  }
  /**
   * If the first thing that a body does is to ask for x, nothing has happened between the call and that, so x can be worked out at the call. The same for y, if it comes directly behind x. As soon as something comes that can fail, print, or be left out, everything behind it stays put off.
   */
  private static final class Asks {
    /** Whose names these are; and for the names of a LET: what each one stands for. */
    private final Tool tool; private final SymbolNode[] formals; private final SemanticNode[] texts; private final List<Integer> first = new ArrayList<>(); private final Set<SymbolNode> had = new HashSet<>(); private final Map<SymbolNode, SemanticNode> lets = new IdentityHashMap<>(); private boolean open = true; private int left = 2000;
    Asks(final Tool t, final SymbolNode[] l, final SemanticNode[] d) { tool = t; formals = l; texts = d; }
    /** Somebody asks for a name of the LET. It is worked out as a whole then, and the first thing in that is what its own text asks for. So these come before it, and what the body asks for next comes behind it. */
    private void mine(final int i, final boolean keep) { if (texts != null) { go(texts[i], keep); open = left > 0; } first.add(2 * i + (keep ? 1 : 0)); }
    private void all(final SemanticNode[] l, final boolean keep) { for (final SemanticNode e : l) go(e, keep); }
    /** What is worked out in any case if somebody asks for this, in its order. */
    private void go(final SemanticNode e, final boolean keep) {
      if (!open || e instanceof NumeralNode || e instanceof StringNode) return; if (--left < 0) { open = false; return; }
      if (e instanceof LabelNode) { go(((LabelNode) e).getBody(), keep); return; }
      if (e instanceof LetInNode) { for (final OpDefNode d : ((LetInNode) e).getLets()) if (d.getArity() == 0) lets.put(d, d.getBody()); go(((LetInNode) e).getBody(), keep); return; }
      if (!(e instanceof OpApplNode)) { open = false; return; }
      final OpApplNode a = (OpApplNode) e; final SymbolNode n = a.getOperator(); final ExprOrOpArgNode[] l = a.getArgs(); final int k = code(n);
      if (k == 0) {
        if (l.length == 0) {
          for (int i = 0; i < formals.length; i++) if (formals[i] == n) { if (had.add(n)) mine(i, keep); return; }
          final SemanticNode d = lets.get(n); if (d != null) { if (had.add(n)) go(d, keep); return; }
        }
        final Object v = n.bound && !(n instanceof OpDefNode) ? null : tool.lookup(n, Context.Empty, false);
        if (v instanceof MethodValue) { for (final ExprOrOpArgNode x : l) if (!(x instanceof ExprNode)) { open = false; return; } all(l, keep); }
        else if (v instanceof Value && !(v instanceof OpValue) && !(v instanceof LazyValue) && l.length == 0) return;
        else if (v instanceof OpDefNode && ((OpDefNode) v).still && ((OpDefNode) v).closed != 0 && code((OpDefNode) v) == 0 && l.length > 0 && v == n) { final int[] h = first(tool, (OpDefNode) v); for (int i = 0; i < l.length && i < h.length; i++) if (h[i] != LATER) go(l[i], keep || h[i] == LISTLESS); }
        open = false; return;
      }
      switch (k) {
        case OPCODE_tup: case OPCODE_se: case OPCODE_cp: case OPCODE_sof: all(l, keep); return;
        case OPCODE_rc: for (final ExprOrOpArgNode x : l) go(((OpApplNode) x).getArgs()[1], keep); return;
        // From here on, something can fail as soon as the parts have their values, or decides what comes next.
        case OPCODE_sor: for (final ExprOrOpArgNode x : l) go(((OpApplNode) x).getArgs()[1], keep); break;
        case OPCODE_eq: case OPCODE_noteq: case OPCODE_in: case OPCODE_notin: case OPCODE_cup: case OPCODE_cap: case OPCODE_setdiff: case OPCODE_subseteq: all(l, keep); break;
        case OPCODE_rs: case OPCODE_ite: case OPCODE_land: case OPCODE_lor: case OPCODE_implies: case OPCODE_lnot: case OPCODE_domain: case OPCODE_union: case OPCODE_subset: case OPCODE_exc: go(l[0], keep); break;
        case OPCODE_cl: case OPCODE_dl: if (l.length > 0) go(l[0], keep); break;
        case OPCODE_fa: go(l[0], true); break; // and not the argument: before that, TLC looks whether it is a function
        case OPCODE_case: { final ExprOrOpArgNode x = ((OpApplNode) l[0]).getArgs()[0]; if (x != null) go(x, keep); break; }
        case OPCODE_be: case OPCODE_bf: case OPCODE_bc: case OPCODE_soa: case OPCODE_sso: case OPCODE_fc: case OPCODE_nrfs: go(a.getBdedQuantBounds()[0], keep); break;
        default: break;
      }
      open = false;
    }
  }
}
