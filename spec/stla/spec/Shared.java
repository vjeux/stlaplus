package stla.spec;

import java.util.*;
import tla2sany.semantic.*;
import tlc2.tool.*;
import tlc2.tool.impl.*;
import tlc2.util.Context;
import tlc2.value.impl.*;

/**
 * With several workers: whether TLC can list one of its own objects during the search, and somebody can notice that. All workers have the same objects of the constants, so whoever comes first lists one, and what the others find then depends on the timing. The code has another timing:
 * one worker does nearly everything while the others stand still, or each of them takes many states at a time. So a result could come out that TLC never shows with this number of workers. In these specifications TLC does everything.
 *
 * TLC lists a set to compare it, to count its members, to take its fingerprint, to print it, or to sort another set that it is a member of. It does not for `x \in S` and `T \subseteq S`, nor to go through S, but for SUBSET S it lists S then. Most specifications with such constants only have them on the right of
 * `\in` and `\subseteq`, so they stay with the code. The initial states count for nothing: one thread makes them before the workers begin.
 */
final class Shared {
  private final Tool tool; private final Map<Object, Integer> seen = new IdentityHashMap<>(); private boolean found;
  private Shared(Tool t) { tool = t; }
  private static Tool last; private static boolean said;
  static synchronized boolean in(Tool t) {
    if (t == last) return said; Shared s = new Shared(t); try { s.all(); } catch (IllegalStateException e) { Run.slip(e, "while constants were looked at"); s.found = true; } catch (RuntimeException | StackOverflowError e) { s.found = true; } if (s.found) { Run.count("no code: a set that one of several workers lists for the others"); if (Deopt.ON) Deopt.once("no code", s.what, "", "a set that one of several workers lists for the others"); } last = t; return said = s.found;
  }
  /** For any number of workers, and with the initial states: whether TLC can list or sort the S of a Seq(S) in one of its constants, and somebody can notice it. `Seq(S)` itself has no list, but whoever compares or prints it does that with S. */
  static boolean sequences(Tool t) {
    Shared s = new Shared(t); s.only = true;
    try { for (int i = 0; i < t.getInitStateSpec().size(); i++) { Action a = t.getInitStateSpec().elementAt(i); s.look(a.pred, OUT); s.context(a.con); } for (Action a : t.getImpliedInits()) { s.look(a.pred, OUT); s.context(a.con); } s.all(); }
    catch (IllegalStateException e) { Run.slip(e, "while constants were looked at"); s.found = true; } catch (RuntimeException | StackOverflowError e) { s.found = true; } return s.found;
  }
  /** Whether only constants with a Seq(S) count. */
  private boolean only;
  private void all() {
    for (Action[] l : new Action[][] {tool.getActions(), tool.getInvariants(), tool.getImpliedActions(), tool.getTemporals(), tool.getImpliedTemporals()}) for (Action a : l) { look(a.pred, OUT); context(a.con); }
    for (ExprNode[] l : new ExprNode[][] {tool.getModelConstraints(), tool.getActionConstraints()}) for (ExprNode e : l) look(e, OUT); look(tool.getViewSpec(), ANY);
  }

  /** What happens to the value of an expression. `IN`: somebody looks for a value in it, or applies it. `OUT`: somebody goes through it, or it is true or false. `ANY`: anything, for example a comparison. */
  private static final int IN = 0, OUT = 1, ANY = 2;
  /** What stands in a context: it is looked at where its name is used. */
  private void context(Context c) {
    for (; c != null && !c.isEmpty(); c = c.next()) {
      Object v = c.getValue(); SymbolNode n = c.getName(); if (v instanceof OpLambdaValue || n == null) found = true; if (v instanceof LazyValue && !lazy.add(v)) { if (n != null) give(n, ((LazyValue) v).expr); continue; }
      if (v instanceof LazyValue) { give(n, ((LazyValue) v).expr); context(((LazyValue) v).con); } else if (v instanceof Value && !(v instanceof OpValue)) hold(n, v);
    }
  }
  private final Set<Object> lazy = Collections.newSetFromMap(new IdentityHashMap<>()), met = Collections.newSetFromMap(new IdentityHashMap<>()); private final Map<SymbolNode, List<Object>> held = new IdentityHashMap<>();
  private void hold(SymbolNode n, Object v) { if (v instanceof LazyValue || v instanceof OpValue) return; List<Object> l = held.computeIfAbsent(n, k -> new ArrayList<>()); for (Object y : l) if (y == v) return; l.add(v); Integer u = used.get(n); if (u != null) value((Value) v, u); }
  private boolean once(Object o, int use) { Integer u = seen.get(o); if (u != null && u >= use) return false; seen.put(o, use); return true; }

  // ---------------------------------------------------------------- values that TLC has

  /** Which one it is, for a report: its name, what happens to it, and what it is made of. Its text would list it. */ private String what = ""; private SymbolNode at;
  private static String made(Value v, int deep) { StringBuilder b = new StringBuilder(v.getClass().getSimpleName()); if (deep > 0 && !Compiler.plain(v)) { Value[] l = members(v); if (l == null) l = Filled.parts(v); b.append('('); for (int i = 0; i < l.length && i < 6; i++) b.append(i > 0 ? ", " : "").append(made(l[i], deep - 1)); b.append(')'); } return b.toString(); }
  private void value(Value v, int use) { if (Compiler.plain(v) || !once(v, use)) return; if (!only || Unsorted.sequences(v)) { boolean r = !(use == ANY ? still(v) : use == OUT ? out(v) : in(v)); if (r && what.isEmpty() && Deopt.ON) what = (at == null ? "no name" : at.getName() + " at " + at.getLocation()) + (use == ANY ? ", anything" : use == OUT ? ", gone through" : ", looked into") + ": " + made(v, 3); found |= r; } inside(v); } // a filter or a function can compare another constant
  /**
   * Whether TLC can never have a list of a set, whoever asks for it: a set of records or a product with a part that has no end and that TLC can't go through, such as `[term : Nat]`. TLC goes through each part before it keeps anything, so it fails, and the set and its parts are as before. Before that it can
   * list a part itself, so nothing may be there that somebody could notice: all other parts have a list, or none that ever comes. If one of them is empty, TLC never gets to the one without an end.
   */
  private static boolean never(Value v) {
    Value[] l = v instanceof SetOfRcdsValue ? ((SetOfRcdsValue) v).values : v instanceof SetOfTuplesValue ? ((SetOfTuplesValue) v).sets : null;
    if (l == null) { if (!(v instanceof SetCupValue)) return false; Value a = ((SetCupValue) v).set1, b = ((SetCupValue) v).set2; return (never(a) || endless(a)) && (never(b) || endless(b) || Compiler.plain(b)) || Compiler.plain(a) && (never(b) || endless(b)); }
    boolean r = false; for (Value x : l) if (endless(x) || never(x)) r = true; else if (!Compiler.plain(x) || x instanceof SetEnumValue && x.size() == 0 || x instanceof IntervalValue && x.size() == 0) return false; return r;
  }
  /** Nat, Int, Real and STRING: nobody can go through them, and there is nothing in them. The same for a Seq(S) if S has a list. */
  private static boolean endless(Value v) { return v instanceof UserValue && (Filled.range(v) == null || Compiler.plain(Filled.range(v))); }
  /** Whether nobody notices if TLC lists something in a value: it is listed, or it comes in the same order and each member once, and is no filter. See `Filled.still`. */
  private static boolean still(Value v) {
    if (never(v)) return true;
    if (Compiler.plain(v) || v instanceof UserValue && !(((UserValue) v).userObj instanceof tlc2.module.Sequences)) return true; Value[] l = members(v); if (l != null) { for (Value x : l) if (!still(x)) return false; return true; }
    return v instanceof Enumerable && !(v instanceof SetPredValue) && Filled.still(v);
  }
  /** The same if somebody goes through a set and does anything with its members. */
  private static boolean out(Value v) {
    if (v instanceof SetPredValue) return out(((SetPredValue) v).inVal); if (members(v) != null || !(v instanceof Enumerable)) return still(v); if (!Filled.quiet(v)) return false; for (Value x : Filled.parts(v)) if (!out(x)) return false; return true;
  }
  /** The same if somebody looks for a value in it, or applies it: a function without a list of its values works out the one that is needed. It is compared with the members of a list, and the domain of a function with that of a set of functions. */
  private static boolean in(Value v) {
    if (Filled.range(v) != null) return in(Filled.range(v));
    if (v instanceof FcnLambdaValue && !((FcnLambdaValue) v).hasRcd()) return in(((FcnLambdaValue) v).getDomain()); if (members(v) != null || !(v instanceof Enumerable)) return still(v); if (v instanceof UnionValue) { Value[] l = members(((UnionValue) v).set); if (l == null) return out(((UnionValue) v).set); for (Value x : l) if (!in(x)) return false; return true; }
    if (v instanceof SetPredValue) return in(((SetPredValue) v).inVal); if (v instanceof SetOfFcnsValue) return still(((SetOfFcnsValue) v).domain) && in(((SetOfFcnsValue) v).range); for (Value x : Filled.parts(v)) if (!in(x)) return false; return true;
  }
  /** What a listed value is made of, null for all others. */
  private static Value[] members(Value v) {
    if (v instanceof SetEnumValue) return ((SetEnumValue) v).elems.toArray(); if (v instanceof TupleValue) return ((TupleValue) v).elems; if (v instanceof RecordValue) return ((RecordValue) v).values; if (!(v instanceof FcnRcdValue)) return null;
    FcnRcdValue f = (FcnRcdValue) v; if (f.domain == null) return f.values; Value[] r = Arrays.copyOf(f.values, f.values.length + f.domain.length); System.arraycopy(f.domain, 0, r, f.values.length, f.domain.length); return r;
  }
  /** The conditions of filters and the bodies of functions are worked out later, and can list something themselves. */
  private void inside(Value v) {
    if (Compiler.plain(v) || !met.add(v)) return; if (v instanceof SetPredValue) { context(((SetPredValue) v).con); if (once(((SetPredValue) v).pred, OUT)) look(((SetPredValue) v).pred, OUT); }
    if (v instanceof FcnLambdaValue && !((FcnLambdaValue) v).hasRcd()) { context(((FcnLambdaValue) v).getCon()); if (once(((FcnLambdaValue) v).getBody(), ANY)) look(((FcnLambdaValue) v).getBody(), ANY); for (Value y : ((FcnLambdaValue) v).held()) value(y, ANY); }
    if (Filled.range(v) != null) inside(Filled.range(v)); Value[] l = members(v); for (Value x : l != null ? l : Filled.parts(v)) inside(x);
  }

  // ---------------------------------------------------------------- expressions

  /** What has been put in for a name, by a call or by an INSTANCE, wherever that was, and what happens to the value of the name. */
  private final Map<SymbolNode, List<SemanticNode>> given = new IdentityHashMap<>(); private final Map<SymbolNode, Integer> used = new IdentityHashMap<>();
  private void give(SymbolNode n, SemanticNode e) { List<SemanticNode> l = given.computeIfAbsent(n, k -> new ArrayList<>()); for (SemanticNode x : l) if (x == e) return; l.add(e); Integer u = used.get(n); if (u != null) look(e, u); List<Goes> g = left.get(n); if (g != null) for (Goes x : g.toArray(new Goes[0])) goes(e, x.set, x.use); }
  /** A set on the right of `\in` or `\subseteq`, and what happens to it if a variable with a prime stands on the left. */
  private static final class Goes { final SemanticNode set; final int use; Goes(SemanticNode s, int u) { set = s; use = u; } }
  /** For each name on the left of one of these: the sets on the right. */ private final Map<SymbolNode, List<Goes>> left = new IdentityHashMap<>(); /** The names of operators that are passed on: nobody here knows what they get. */ private final Set<SymbolNode> handed = Collections.newSetFromMap(new IdentityHashMap<>());
  /**
   * x' \in S goes through S, and y \in S doesn't. TLC finds the variable with a prime in `getVar`, which follows each name to whatever stands for it. So SANY's level of the left side isn't enough: in `Is(p, T) == p \in T` it is that of a constant, also for Is(x', S), and a definition can be one that the configuration has put there. Up to 1.57.0 only the level counted.
   */
  private void goes(SemanticNode e, SemanticNode set, int use) {
    for (int i = 0; i < 20; i++) {
      if (found) return; if (primed(e)) { look(set, use); return; } if (e instanceof LabelNode) { e = ((LabelNode) e).getBody(); continue; } if (e instanceof LetInNode) { e = ((LetInNode) e).getBody(); continue; } if (e instanceof SubstInNode) { e = ((SubstInNode) e).getBody(); continue; }
      if (!(e instanceof OpApplNode)) return; SymbolNode n = ((OpApplNode) e).getOperator(); if (BuiltInOPs.getOpCode(n.getName()) != 0) return; if (handed.contains(n)) { look(set, use); return; }
      Object v = tool.lookup(n, Context.Empty, false); if (v instanceof OpDefNode && v != n || n instanceof OpDefNode) { if (!(v instanceof OpDefNode)) return; if (BuiltInOPs.getOpCode(((OpDefNode) v).getName()) != 0) return; e = ((OpDefNode) v).getBody(); continue; }
      List<Goes> g = left.computeIfAbsent(n, k -> new ArrayList<>()); for (Goes x : g) if (x.set == set && x.use >= use) return; g.add(new Goes(set, use)); List<SemanticNode> l = given.get(n); if (l != null) for (SemanticNode x : l.toArray(new SemanticNode[0])) goes(x, set, use); return;
    }
    look(set, use);
  }
  private void name(SymbolNode n, int use) {
    if (found) return; at = n; Object v = tool.lookup(n, Context.Empty, false);
    if (v instanceof OpDefNode && BuiltInOPs.getOpCode(((OpDefNode) v).getName()) == 0) { if (once(v, use)) look(((OpDefNode) v).getBody(), use); }
    else if (v instanceof LazyValue || v instanceof OpLambdaValue) found = true; else if (v instanceof Value && !(v instanceof OpValue)) value((Value) v, use); else if (!(v instanceof Value || v instanceof OpDefNode || v instanceof OpDeclNode || v instanceof FormalParamNode)) found = true; // the name of a theorem: nobody has looked at its formula
    at = n; Integer u = used.get(n); if (u != null && u >= use) return; used.put(n, use); List<Object> h = held.get(n); if (h != null) for (Object y : h.toArray()) value((Value) y, use); List<SemanticNode> l = given.get(n); if (l != null) for (SemanticNode e : l.toArray(new SemanticNode[0])) look(e, use);
  }
  private void look(SemanticNode e, int use) {
    if (found || e == null) return;
    switch (e.getKind()) {
      case ASTConstants.OpApplKind: look((OpApplNode) e, use); return;
      case ASTConstants.LetInKind: look(((LetInNode) e).getBody(), use); return; // the definitions are found by their names
      case ASTConstants.SubstInKind: for (Subst s : ((SubstInNode) e).getSubsts()) give(s.getOp(), s.getExpr()); look(((SubstInNode) e).getBody(), use); return;
      case ASTConstants.LabelKind: look(((LabelNode) e).getBody(), use); return;
      case ASTConstants.OpArgKind: { SymbolNode n = ((OpArgNode) e).getOp(); name(n, ANY); Object v = tool.lookup(n, Context.Empty, false); if (v instanceof OpDefNode && ((OpDefNode) v).getParams() != null) for (FormalParamNode p : ((OpDefNode) v).getParams()) if (handed.add(p)) { List<Goes> g = left.get(p); if (g != null) for (Goes x : g.toArray(new Goes[0])) look(x.set, x.use); } return; }
      case ASTConstants.NumeralKind: case ASTConstants.DecimalKind: case ASTConstants.StringKind: case ASTConstants.AtNodeKind: return;
      default: found = true;
    }
  }
  /** Whether there is a prime in it, as it is written. */
  private static boolean primed(SemanticNode e) { return !(e instanceof ExprNode) || ((ExprNode) e).getLevel() >= LevelConstants.ActionLevel; }
  private void look(OpApplNode e, int use) {
    ExprOrOpArgNode[] a = e.getArgs(); int op = BuiltInOPs.getOpCode(e.getOperator().getName());
    if (op == 0) {
      SymbolNode n = e.getOperator(); Object v = tool.lookup(n, Context.Empty, false); FormalParamNode[] p = v instanceof OpDefNode && BuiltInOPs.getOpCode(((OpDefNode) v).getName()) == 0 ? ((OpDefNode) v).getParams() : null;
      for (int i = 0; i < a.length; i++) if (p != null && p.length == a.length && p[i].getArity() == 0) give(p[i], a[i]); else look(a[i], use == IN && v instanceof MethodValue && QuietTool.method(v).equals("tlc2.module.Sequences.Seq") ? IN : ANY); name(n, use); return; // to look for a sequence in Seq(S), TLC looks for its members in S
    }
    // A filter keeps the set, but only goes through it. A function hands it out as its domain.
    if (e.getBdedQuantBounds() != null) for (ExprNode x : e.getBdedQuantBounds()) look(x, op == ToolGlobals.OPCODE_fc || op == ToolGlobals.OPCODE_nrfs || op == ToolGlobals.OPCODE_rfs ? ANY : op == ToolGlobals.OPCODE_sso && use == IN ? IN : OUT);
    switch (op) {
      case ToolGlobals.OPCODE_in: look(a[0], ANY); look(a[1], IN); goes(a[0], a[1], OUT); return;
      case ToolGlobals.OPCODE_notin: look(a[0], ANY); look(a[1], primed(a[0]) ? OUT : IN); return;
      case ToolGlobals.OPCODE_fa: look(a[0], IN); look(a[1], ANY); return;
      case ToolGlobals.OPCODE_subseteq: look(a[0], OUT); look(a[1], IN); goes(a[0], a[1], ANY); return;
      // To go through SUBSET S, TLC counts the members of S.
      case ToolGlobals.OPCODE_subset: look(a[0], use == IN ? IN : ANY); return;
      case ToolGlobals.OPCODE_cp: case ToolGlobals.OPCODE_sof: for (int i = 0; i < a.length; i++) look(a[i], op == ToolGlobals.OPCODE_sof && i == 0 ? ANY : use); return;
      case ToolGlobals.OPCODE_sor: for (ExprOrOpArgNode x : a) look(((OpApplNode) x).getArgs()[1], use); return;
      // The first set is gone through, the other one asked for each member. TLC makes a new object, so whoever compares that does not list these two. But {} \cup S is S itself.
      case ToolGlobals.OPCODE_setdiff: look(a[0], Math.min(use, OUT)); look(a[1], IN); return;
      case ToolGlobals.OPCODE_cap: look(a[0], Math.min(use, OUT)); look(a[1], Math.min(use, OUT)); return;
      case ToolGlobals.OPCODE_cup: look(a[0], use); look(a[1], use); return;
      case ToolGlobals.OPCODE_union: look(a[0], OUT); return;
      case ToolGlobals.OPCODE_ite: look(a[0], OUT); look(a[1], use); look(a[2], use); return;
      case ToolGlobals.OPCODE_case: for (ExprOrOpArgNode x : a) { ExprOrOpArgNode[] p = ((OpApplNode) x).getArgs(); look(p[0], OUT); look(p[1], use); } return;
      case ToolGlobals.OPCODE_land: case ToolGlobals.OPCODE_lor: case ToolGlobals.OPCODE_cl: case ToolGlobals.OPCODE_dl: case ToolGlobals.OPCODE_implies: case ToolGlobals.OPCODE_equiv: case ToolGlobals.OPCODE_lnot: case ToolGlobals.OPCODE_enabled: case ToolGlobals.OPCODE_be: case ToolGlobals.OPCODE_bf:
      case ToolGlobals.OPCODE_sso: for (ExprOrOpArgNode x : a) look(x, OUT); return;
      default: for (ExprOrOpArgNode x : a) look(x, ANY);
    }
  }
}
