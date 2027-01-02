package stla.spec;

import java.util.*;
import tla2sany.semantic.*;
import tlc2.TLCGlobals;
import tlc2.tool.*;
import tlc2.tool.impl.*;
import tlc2.util.Context;
import tlc2.value.impl.*;
import util.UniqueString;

/**
 * Values that TLC has not sorted to the last part, and that somebody can see. TLC sorts a value when somebody compares it, and from then on it is written in another way: by `ToString`, `Print` and `Assert`, and in errors. The code has values of
 * its own, which are always sorted. So what the specification makes of such a text could differ, and with it even the states. In these specifications TLC does everything:
 * - One uses a constant like `[b |-> 2, a |-> 1] :> 7`. When TLC works out its constants, it sorts them, but not what stands in the domain of a function, nor the S of a `Seq(S)`. It has one object for each constant, and sorts these parts as soon as
 *   somebody compares it, in whatever state that is. The same holds for `TLCEval` of something constant.
 * - One has a VIEW or SYMMETRY, and makes a text of something in a state, or there is a `-dump`, for which TLC writes all states. (With SYMMETRY and `-dump` nobody has found a case where it shows: it is treated alike to be careful.) For its fingerprint TLC sorts all of a state, but there it takes the fingerprint of something else, and the domains of the functions in the state stay as they were written.
 *   That only matters if something is written in another order than TLC has it: the fields of a record, or the parts of `f @@ g`.
 * - One has a constant that keeps something which TLC can list later, where nobody finds it who looks at the parts of the constant: what the condition of a filter or the body of a function gets from a LET, an argument or a bound name; what an EXCEPT
 *   has put into a function without a list; the S of a `Seq(S)`. TLC keeps that in its one object, and from the list on some errors do not come any more, see `QuietTool.own`. If it is the value of a name of the specification, it is no matter.
 * - An action has a LAMBDA or an operator of the specification as an argument. TLC keeps it in the context of the action, with an evaluator of its own that prints, and lists what it finds.
 *
 * Whether something is a value of a state is asked of all that stands there, and not of SANY's level, see `always`. Up to 1.57.0 the level decided, and for SANY the v of F(v) == ToString(v) is a constant: so F(f) was no text of a state, and a violated invariant could be missed.
 *
 * The text of an error with a VIEW or SYMMETRY can show such a function, too. How TLC writes it depends on all that it has compared before, so the states on the way to an error are made again with all of these questions, see `Exact`.
 */
final class Unsorted {
  private final Tool tool; private final int id; private final boolean keyed; private final Set<Object> seen = Collections.newSetFromMap(new IdentityHashMap<>()); private boolean found, shown, mixed; private QuietTool quiet;
  private Unsorted(Tool t) { tool = t; id = t.getId(); keyed = t.getViewSpec() != null || Keys.symmetric(t); }
  /** Which one it is, for a report. */ private String what = "";
  private static Tool last; private static boolean said, dumped;
  /** Whether there is one in what the code would work out. `dump`: TLC writes each new state to a file. */
  static synchronized boolean in(Tool t, boolean dump) {
    if (t == last && dump == dumped) return said; dumped = dump; Unsorted u = new Unsorted(t); u.shown = dump; if (TLCGlobals.getNumWorkers() > 1 && Shared.in(t)) { last = t; return said = true; }
    try { u.all(); } catch (StackOverflowError e) { u.found = true; } u.found |= u.keyed && u.shown && u.mixed;
    if (u.found) { Run.count("no code: a value that TLC sorts later"); if (Deopt.ON) Deopt.once("no code", u.what, "", "a value that TLC lists or sorts later"); } last = t; return said = u.found;
  }
  private void all() {
    for (int i = 0; i < tool.getInitStateSpec().size(); i++) look(tool.getInitStateSpec().elementAt(i));
    for (Action[] l : new Action[][] {tool.getInvariants(), tool.getImpliedInits(), tool.getImpliedActions(), tool.getTemporals(), tool.getImpliedTemporals()}) for (Action a : l) look(a);
    for (Action a : tool.getActions()) { look(a.pred); acts(a.con); }
    for (ExprNode[] l : new ExprNode[][] {tool.getModelConstraints(), tool.getActionConstraints()}) for (ExprNode e : l) look(e);
    look(tool.getViewSpec()); if (asks || !late.isEmpty() && (tool.hasAlias() || !tool.getModelConfig().getPostConditions().isEmpty())) for (Value v : late) value(v, null); // nobody has looked at what these two do
  }
  private void look(Action a) { look(a.pred); look(a.con); }
  private void look(Context c) { for (; c != null && !c.isEmpty(); c = c.next()) { found |= c.getValue() instanceof OpLambdaValue; value(c.getValue(), null); } }
  /** The same for an action. The code waits until TLC has sorted what stands there, see `Compiler.waits`. With several workers it depends on the timing who sorts it when, so there TLC does everything, unless nobody can tell: see `ordered` and `asks`. */
  private void acts(Context c) { for (; c != null && !c.isEmpty(); c = c.next()) { Object v = c.getValue(); found |= v instanceof OpLambdaValue; if (!(v instanceof Value && Compiler.late((Value) v) && (TLCGlobals.getNumWorkers() == 1 || ordered((Value) v) && late.add((Value) v)))) value(v, null); } }
  /** Arguments that are as good as sorted, if nothing asks a record for its fields: what the specification does is only known at the end. */ private final List<Value> late = new ArrayList<>(); private boolean asks;
  /**
   * Whether nothing changes when TLC sorts an argument: it is a record whose fields stand in TLC's order already, or a tuple, and so is all that is in it. Then only a mark says that nobody has sorted it yet. If the fields stand in another order, everybody can see who sorted it when: the trace has the
   * arguments of an action in the line above a state, and TLC with four workers always showed them sorted there, where the code, with its other timing, showed them as they were written. A set does not count either: TLC looks for a value in another way once it is sorted, and says something else if it can't compare the two.
   * The set of the fields has the mark of its record, so the same holds for `1 \in DOMAIN r`: the error had another text than any of 300 runs of TLC. So nothing may ask for that set, neither DOMAIN nor an operator in Java that could, see `domains`.
   */
  private static boolean ordered(Value v) {
    if (Compiler.plain(v)) return true; Value[] l = v instanceof TupleValue ? ((TupleValue) v).elems : v instanceof RecordValue ? ((RecordValue) v).values : null; if (l == null) return false;
    if (v instanceof RecordValue) { UniqueString[] n = ((RecordValue) v).snapshot().names; for (int i = 1; i < n.length; i++) if (n[i - 1].compareTo(n[i]) >= 0) return false; } for (Value x : l) if (!ordered(x)) return false; return true;
  }
  /** What a name stands for. */
  private void value(Object v, SymbolNode n) {
    if (found || v == null) return;
    if (v instanceof LazyValue) { if (seen.add(v)) { look(((LazyValue) v).expr); look(((LazyValue) v).con); } }
    else if (v instanceof OpDefNode) { OpDefNode d = (OpDefNode) v; if (BuiltInOPs.getOpCode(d.getName()) == 0 && seen.add(d)) look(d.getBody()); }
    else if (v instanceof Value && !(v instanceof OpValue) && seen.add(v)) { boolean r = Questions.loose((Value) v) || range((Value) v) && noticed((Value) v) || keeps((Value) v, n); found |= r; if (r && what.isEmpty()) what = (n == null ? "a value without a name" : n.getName() + " at " + n.getLocation()) + ", " + v.getClass().getSimpleName(); } // `keeps` can find something behind another name
    else if (!(v instanceof Value || v instanceof OpDeclNode || v instanceof FormalParamNode)) { found = true; what = n == null ? "a name" : n.getName() + " at " + n.getLocation(); } // the name of a theorem or an assumption: nobody has looked at its formula
  }
  /**
   * Whether somebody compares, counts or prints a constant with a Seq(S) in it. If all of them are only looked into, nobody lists or sorts the S: TLC keeps it as it was written until the end. An S always counts if
   * already the look into it changes something: see `stirs`, and the condition of a filter can list what the filter has in its context.
   */
  private boolean noticed(Value v) { if (deep(v, true) || stirred(v)) return true; if (notice == null) notice = Shared.sequences(tool); return notice; } private Boolean notice;
  /** Whether TLC sorts or lists something in the S of a Seq(S) when somebody looks for a value in it. */
  private static boolean stirred(Value v) { if (v instanceof UserValue) { Value s = Filled.range(v); return s != null && stirs(s); } if (Compiler.plain(v)) return false; boolean[] r = {false}; parts(v, x -> r[0] |= stirred(x)); return r[0]; }
  /** The same for a set. TLC compares the value with the members of a list, and sorts these for it, but not the list. It compares the domain of a function with that of a set of functions, and it sorts what it goes through for a UNION. */
  private static boolean stirs(Value v) {
    if (Compiler.plain(v)) return false; if (v instanceof UserValue) { Value s = Filled.range(v); return s != null && stirs(s); }
    if (v instanceof SetEnumValue) { for (Value x : ((SetEnumValue) v).elems.toArray()) if (!Compiler.plain(x)) return true; return false; }
    if (v instanceof SetOfFcnsValue) return !Compiler.plain(((SetOfFcnsValue) v).domain) || stirs(((SetOfFcnsValue) v).range); if (v instanceof UnionValue && !Compiler.plain(((UnionValue) v).set)) return true;
    if (!(v instanceof SetOfRcdsValue || v instanceof SetOfTuplesValue || v instanceof SubsetValue || v instanceof SetCupValue || v instanceof SetCapValue || v instanceof SetDiffValue || v instanceof SetPredValue || v instanceof UnionValue)) return true;
    boolean[] r = {false}; parts(v, x -> r[0] |= stirs(x)); return r[0];
  }
  /** Whether there is something hidden in a constant that TLC can list later. It is made again for that: then what has a name can be told from what is only there. */
  private boolean keeps(Value v, SymbolNode n) {
    if (!deep(v)) return false; Set<Object> once = Collections.newSetFromMap(new IdentityHashMap<>());
    if (n instanceof OpDefNode && ((OpDefNode) n).getArity() == 0) try { return hidden(quiet().value(((OpDefNode) n).getBody(), Context.Empty, TLCState.Empty, TLCState.Empty, 1 << 20, EvalControl.Clear, null, null), once); } catch (RuntimeException | StackOverflowError x) { } finally { quiet().filled(); }
    return true;
  }
  /** Whether there is a filter or a function in a value that has a context with something else in it than itself, or an EXCEPT; or a Seq(S). */
  private static boolean deep(Value v) { return deep(v, false); }
  /** `within`: a Seq(S) only counts if there is such a filter or function in the S. */
  private static boolean deep(Value v, boolean within) {
    if (Compiler.plain(v)) return false; if (v instanceof UserValue) { Value s = Filled.range(v); return s != null && (!within || deep(s, true)); }
    if (v instanceof SetPredValue && !((SetPredValue) v).con.isEmpty()) return true;
    if (v instanceof FcnLambdaValue) { FcnLambdaValue f = (FcnLambdaValue) v; if (f.hasRcd()) return deep(f.getRcd(), within); if (f.held().length > 0) return true; for (Context c = f.getCon(); !c.isEmpty(); c = c.next()) if (c.getValue() != v) return true; return deep(f.getDomain(), within); }
    boolean[] r = {false}; parts(v, x -> r[0] |= deep(x, within)); return r[0];
  }
  private boolean hidden(Value v, Set<Object> once) {
    if (Compiler.plain(v) || !once.add(v) || named(v)) return false; if (v instanceof UserValue) return lists(v, Collections.emptySet()) && noticed(v); boolean[] r = {false};
    if (v instanceof SetPredValue) r[0] = holds(((SetPredValue) v).con, once); else if (v instanceof FcnLambdaValue) { FcnLambdaValue f = (FcnLambdaValue) v; r[0] = holds(f.getCon(), once) || hidden(f.getDomain(), once); for (Value x : f.held()) r[0] |= lists(x, once); }
    parts(v, x -> r[0] |= hidden(x, once)); return r[0];
  }
  /** Whether there is something in a context that TLC can list later. What is worked out there when it is needed can come with the values of a function or without them. */
  private boolean holds(Context c, Set<Object> once) {
    for (; !c.isEmpty(); c = c.next()) {
      Object v = c.getValue();
      if (v instanceof OpLambdaValue) { if (once.add(v) && holds(((OpLambdaValue) v).con, once)) return true; }
      else if (v instanceof LazyValue) {
        LazyValue z = (LazyValue) v; if (!once.add(z)) continue; if (holds(z.con, once)) return true;
        for (int k : new int[] {EvalControl.Clear, EvalControl.KeepLazy}) try { if (lists(quiet().value(z.expr, z.con, TLCState.Empty, TLCState.Empty, 1 << 20, k, null, null), once)) return true; } catch (RuntimeException | StackOverflowError x) { return true; } finally { quiet().filled(); }
      } else if (v instanceof Value && !(v instanceof OpValue) && lists((Value) v, once)) return true;
    }
    return false;
  }
  /** Whether TLC can list or sort something in a value later, and somebody can notice it. */
  private boolean lists(Value v, Set<Object> once) {
    if (Compiler.plain(v) || once.contains(v) || named(v)) return false; if (v instanceof UserValue) { Value s = quiet().of(v); return s == null ? sequences(v) : lists(s, once); }
    if (v instanceof SetEnumValue && !v.isNormalized()) { Value[] l = ((SetEnumValue) v).elems.toArray(); for (Value x : l) if (!Compiler.plain(x)) return true; try { return Questions.hides(l, (SetEnumValue) new SetEnumValue(l.clone(), false).normalize()); } catch (RuntimeException x) { return true; } }
    if (!(v instanceof SetEnumValue || v instanceof TupleValue || (v instanceof RecordValue || v instanceof FcnRcdValue) && v.isNormalized() || v instanceof SubsetValue || v instanceof SetOfFcnsValue || v instanceof SetOfRcdsValue || v instanceof SetOfTuplesValue)) return true;
    boolean[] r = {false}; parts(v, x -> r[0] |= lists(x, once)); return r[0];
  }
  /** The value of a name is looked at with that name, and compared with TLC's own by it. */
  private boolean named(Value v) { SymbolNode n = quiet().name(v); if (n != null) value(tool.lookup(n, Context.Empty, false), n); return n != null; }
  private Object name(SymbolNode n) { if (BuiltInOPs.getOpCode(n.getName()) != 0) return null; Object v = tool.lookup(n, Context.Empty, false); value(v, n); return v; }
  private void look(SemanticNode e) {
    if (found || e == null) return;
    switch (e.getKind()) {
      case ASTConstants.OpApplKind: {
        OpApplNode a = (OpApplNode) e; int op = BuiltInOPs.getOpCode(a.getOperator().getName()); if (op == ToolGlobals.OPCODE_rc || op == ToolGlobals.OPCODE_sor) mixed |= turned(a.getArgs()); asks |= op == ToolGlobals.OPCODE_domain;
        Object v = name(a.getOperator()); if (v instanceof OpValue) operator((OpValue) v, a.getArgs());
        for (ExprOrOpArgNode x : a.getArgs()) look(x); if (a.getBdedQuantBounds() != null) for (ExprNode x : a.getBdedQuantBounds()) look(x); return;
      }
      case ASTConstants.LetInKind: for (OpDefNode d : ((LetInNode) e).getLets()) value(d, null); look(((LetInNode) e).getBody()); return;
      case ASTConstants.SubstInKind: for (Subst s : ((SubstInNode) e).getSubsts()) look(s.getExpr()); look(((SubstInNode) e).getBody()); return;
      case ASTConstants.LabelKind: look(((LabelNode) e).getBody()); return;
      case ASTConstants.OpArgKind: { Object v = name(((OpArgNode) e).getOp()); if (v instanceof OpValue) { shown |= !QuietTool.pure(v); mixed |= combines((OpValue) v); asks |= domains((OpValue) v); } return; }
      case ASTConstants.NumeralKind: case ASTConstants.DecimalKind: case ASTConstants.StringKind: case ASTConstants.AtNodeKind: return;
      default: found = true; what = "an expression at " + e.getLocation();
    }
  }
  /** An operator in Java: whether it shows something of a state, puts functions together, or keeps something constant that is not sorted. */
  private void operator(OpValue v, ExprOrOpArgNode[] args) {
    asks |= domains(v);
    if (QuietTool.evaluates(v)) { found |= args[0] instanceof ExprNode && args[0].getLevel() == LevelConstants.ConstantLevel && open(args[0]); return; }
    mixed |= combines(v); int from = QuietTool.pure(v) ? QuietTool.method(v).equals("tlc2.module.TLC.Assert") ? 1 : args.length : 0;
    for (int i = from; i < args.length; i++) shown |= !always(args[i], 40);
  }
  /**
   * Whether an expression has the same value in every state, whoever asks for it. SANY's level doesn't say that: in F(v) == ToString(v) it is constant for v, in a module with CONSTANT c, too, although an instance can put a variable there, and for a definition it counts what stands in the module and not what the
   * configuration puts in its place. So only what is written out counts here, numbers, strings and operators of them, and names for which TLC has a value or a definition like that. The name of an argument, of a bound or of a constant without a value is none of these.
   */
  private boolean always(SemanticNode e, int deep) {
    if (e == null || deep == 0) return false;
    switch (e.getKind()) {
      case ASTConstants.NumeralKind: case ASTConstants.DecimalKind: case ASTConstants.StringKind: return true;
      case ASTConstants.LabelKind: return always(((LabelNode) e).getBody(), deep - 1);
      case ASTConstants.OpApplKind: {
        OpApplNode a = (OpApplNode) e; SymbolNode n = a.getOperator(); if (a.getBdedQuantBounds() != null && a.getBdedQuantBounds().length > 0 || a.getUnbdedQuantSymbols() != null && a.getUnbdedQuantSymbols().length > 0) return false; for (ExprOrOpArgNode x : a.getArgs()) if (!always(x, deep - 1)) return false;
        int op = BuiltInOPs.getOpCode(n.getName()); if (op != 0) return op < ToolGlobals.OPCODE_prime && op != ToolGlobals.OPCODE_enabled; Object v = tool.lookup(n, Context.Empty, false);
        return v instanceof Value ? !(v instanceof LazyValue) && (!(v instanceof OpValue) || QuietTool.pure(v)) : v instanceof OpDefNode && a.getArgs().length == 0 && always(((OpDefNode) v).getBody(), deep - 1);
      }
      default: return false;
    }
  }
  /** Whether an operator in Java can ask a record for its fields. Those of these modules don't: they take numbers, sets and sequences, and a record is none of them. */
  private static boolean domains(OpValue v) { if (!QuietTool.pure(v)) return true; String m = QuietTool.method(v); for (String k : new String[] {"Naturals.", "Integers.", "FiniteSets.", "Sequences."}) if (m.startsWith("tlc2.module." + k)) return false; return true; }
  private static boolean combines(OpValue v) { String m = QuietTool.pure(v) ? QuietTool.method(v) : ""; return m.equals("tlc2.module.TLC.CombineFcn") || m.startsWith("tlc2.module.Bags."); }
  /** Whether the fields of a record stand in another order than TLC has them. */
  private boolean turned(ExprOrOpArgNode[] args) {
    UniqueString o = null; for (ExprOrOpArgNode x : args) { UniqueString n = ((StringValue) ((OpApplNode) x).getArgs()[0].getToolObject(id)).getVal(); if (o != null && o.compareTo(n) > 0) return true; o = n; } return false;
  }
  private QuietTool quiet() { if (quiet == null) { quiet = new QuietTool(tool); quiet.rough = true; } return quiet; }
  /** Whether something in the value of `TLCEval(e)` is not sorted after TLC has worked it out, or can be listed later. TLC keeps that value at this place of the text. With names from outside, it works it out again each time. */
  private boolean open(SemanticNode e) {
    for (Object n : ((ExprNode) e).getAllParams()) if (n instanceof FormalParamNode) return false; if (!makes(e, Collections.newSetFromMap(new IdentityHashMap<>()))) return false;
    Value v; try { v = quiet().value(e, Context.Empty, TLCState.Empty, TLCState.Empty, 1 << 20, EvalControl.Clear, null, null); Value w = v.toSetEnum(); if (w == null) w = v.toFcnRcd(); if (w != null) v = w; v.deepNormalize(); } catch (RuntimeException x) { return true; } finally { quiet().filled(); }
    return Questions.loose(v) || range(v) || lists(v, Collections.emptySet());
  }
  /** Whether a function, a record, or a set that TLC does not list is made in an expression, or in what it uses. In nothing else is there a part that is not sorted or not listed. */
  private boolean makes(SemanticNode e, Set<Object> seen) {
    if (e == null) return false;
    switch (e.getKind()) {
      case ASTConstants.OpApplKind: {
        OpApplNode a = (OpApplNode) e; SymbolNode n = a.getOperator(); int op = BuiltInOPs.getOpCode(n.getName()); if (op == ToolGlobals.OPCODE_fc || op == ToolGlobals.OPCODE_nrfs || op == ToolGlobals.OPCODE_rfs || op == ToolGlobals.OPCODE_rc || op == ToolGlobals.OPCODE_sof || op == ToolGlobals.OPCODE_sor || op == ToolGlobals.OPCODE_subset || op == ToolGlobals.OPCODE_cp) return true;
        if (op == 0 && made(n, seen)) return true; for (ExprOrOpArgNode x : a.getArgs()) if (makes(x, seen)) return true; if (a.getBdedQuantBounds() != null) for (ExprNode x : a.getBdedQuantBounds()) if (makes(x, seen)) return true; return false;
      }
      case ASTConstants.LetInKind: for (OpDefNode d : ((LetInNode) e).getLets()) if (makes(d.getBody(), seen)) return true; return makes(((LetInNode) e).getBody(), seen);
      case ASTConstants.LabelKind: return makes(((LabelNode) e).getBody(), seen);
      case ASTConstants.NumeralKind: case ASTConstants.DecimalKind: case ASTConstants.StringKind: return false;
      default: return true;
    }
  }
  private boolean made(SymbolNode n, Set<Object> seen) {
    Object v = tool.lookup(n, Context.Empty, false); if (v instanceof OpDefNode) return BuiltInOPs.getOpCode(((OpDefNode) v).getName()) == 0 && seen.add(v) && makes(((OpDefNode) v).getBody(), seen);
    if (v instanceof OpValue) return !QuietTool.pure(v) || combines((OpValue) v) || QuietTool.method(v).equals("tlc2.module.TLC.MakeFcn"); return v instanceof Value ? !plain((Value) v) : !(v instanceof OpDeclNode || v instanceof FormalParamNode); // nobody here knows what the formula of a theorem makes
  }
  /** Whether there is no function in a constant. */
  private static boolean plain(Value v) { if (v instanceof SetEnumValue) { for (Value x : ((SetEnumValue) v).elems.toArray()) if (!plain(x)) return false; return true; } return atom(v) || v instanceof IntervalValue; }
  /** Whether there is a Seq(S) in a value. */
  static boolean sequences(Value v) {
    if (v instanceof UserValue) return ((UserValue) v).userObj instanceof tlc2.module.Sequences; if (Compiler.plain(v)) return false; boolean[] r = {false}; parts(v, x -> r[0] |= sequences(x)); return r[0];
  }
  /** Whether the S of a Seq(S) that TLC has is not sorted. TLC doesn't sort it with the constant, unless it is the value of another one. */
  private static boolean range(Value v) {
    if (v instanceof UserValue) { Value s = Filled.range(v); return s != null && (Questions.loose(s) || range(s)); }
    if (Compiler.plain(v)) return false; boolean[] r = {false}; parts(v, x -> r[0] |= range(x)); return r[0];
  }
  private static boolean atom(Value v) { return v instanceof IntValue || v instanceof StringValue || v instanceof BoolValue || v instanceof ModelValue; }
  private static void parts(Value v, java.util.function.Consumer<Value> to) {
    if (v instanceof SetEnumValue) for (Value x : ((SetEnumValue) v).elems.toArray()) to.accept(x); else if (v instanceof TupleValue) for (Value x : ((TupleValue) v).elems) to.accept(x); else if (v instanceof RecordValue) for (Value x : ((RecordValue) v).values) to.accept(x);
    else if (v instanceof FcnRcdValue) { for (Value x : ((FcnRcdValue) v).values) to.accept(x); if (((FcnRcdValue) v).domain != null) for (Value x : ((FcnRcdValue) v).domain) to.accept(x); }
    else if (v instanceof SubsetValue) to.accept(((SubsetValue) v).set); else if (v instanceof UnionValue) to.accept(((UnionValue) v).set); else if (v instanceof SetPredValue) to.accept(((SetPredValue) v).inVal);
    else if (v instanceof SetCupValue) { to.accept(((SetCupValue) v).set1); to.accept(((SetCupValue) v).set2); } else if (v instanceof SetCapValue) { to.accept(((SetCapValue) v).set1); to.accept(((SetCapValue) v).set2); } else if (v instanceof SetDiffValue) { to.accept(((SetDiffValue) v).set1); to.accept(((SetDiffValue) v).set2); }
    else if (v instanceof SetOfFcnsValue) { to.accept(((SetOfFcnsValue) v).domain); to.accept(((SetOfFcnsValue) v).range); } else if (v instanceof SetOfTuplesValue) for (Value x : ((SetOfTuplesValue) v).sets) to.accept(x); else if (v instanceof SetOfRcdsValue) for (Value x : ((SetOfRcdsValue) v).values) to.accept(x);
  }
}
