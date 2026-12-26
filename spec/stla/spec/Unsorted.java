package stla.spec;

import java.util.*;
import tla2sany.semantic.*;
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
 * - One has a VIEW or SYMMETRY, and makes a text of something in a state. For its fingerprint TLC sorts all of a state, but there it takes the fingerprint of something else, and the domains of the functions in the state stay as they were written.
 *   That only matters if something is written in another order than TLC has it: the fields of a record, or the parts of `f @@ g`.
 *
 * What is left is the text of an error with a VIEW or SYMMETRY: if it shows a function in a state whose arguments are records, their fields can stand in another order there. How TLC writes them depends on all that it has compared before.
 */
final class Unsorted {
  private final Tool tool; private final int id; private final boolean keyed; private final Set<Object> seen = Collections.newSetFromMap(new IdentityHashMap<>()); private boolean found, shown, mixed; private QuietTool quiet;
  private Unsorted(Tool t) { tool = t; id = t.getId(); keyed = t.getViewSpec() != null || t.hasSymmetry(); }
  private static Tool last; private static boolean said;
  /** Whether there is one in what the code would work out. */
  static synchronized boolean in(Tool t) {
    if (t == last) return said; Unsorted u = new Unsorted(t);
    try { u.all(); } catch (StackOverflowError e) { u.found = true; } u.found |= u.keyed && u.shown && u.mixed;
    if (u.found) Run.count("no code: a value that TLC sorts later"); last = t; return said = u.found;
  }
  private void all() {
    for (int i = 0; i < tool.getInitStateSpec().size(); i++) look(tool.getInitStateSpec().elementAt(i));
    for (Action[] l : new Action[][] {tool.getActions(), tool.getInvariants(), tool.getImpliedInits(), tool.getImpliedActions(), tool.getTemporals(), tool.getImpliedTemporals()}) for (Action a : l) look(a);
    for (ExprNode[] l : new ExprNode[][] {tool.getModelConstraints(), tool.getActionConstraints()}) for (ExprNode e : l) look(e);
    look(tool.getViewSpec());
  }
  private void look(Action a) { look(a.pred); look(a.con); }
  private void look(Context c) { for (; c != null && !c.isEmpty(); c = c.next()) value(c.getValue(), null); }
  /** What a name stands for. */
  private void value(Object v, SymbolNode n) {
    if (found || v == null) return;
    if (v instanceof LazyValue) { if (seen.add(v)) { look(((LazyValue) v).expr); look(((LazyValue) v).con); } }
    else if (v instanceof OpDefNode) { OpDefNode d = (OpDefNode) v; if (BuiltInOPs.getOpCode(d.getName()) == 0 && seen.add(d)) look(d.getBody()); }
    else if (v instanceof Value && !(v instanceof OpValue) && seen.add(v)) found |= Questions.loose((Value) v) || sequences((Value) v) && ranges(n);
  }
  private Object name(SymbolNode n) { if (BuiltInOPs.getOpCode(n.getName()) != 0) return null; Object v = tool.lookup(n, Context.Empty, false); value(v, n); return v; }
  private void look(SemanticNode e) {
    if (found || e == null) return;
    switch (e.getKind()) {
      case ASTConstants.OpApplKind: {
        OpApplNode a = (OpApplNode) e; int op = BuiltInOPs.getOpCode(a.getOperator().getName()); if (op == ToolGlobals.OPCODE_rc || op == ToolGlobals.OPCODE_sor) mixed |= turned(a.getArgs());
        Object v = name(a.getOperator()); if (v instanceof OpValue) operator((OpValue) v, a.getArgs());
        for (ExprOrOpArgNode x : a.getArgs()) look(x); if (a.getBdedQuantBounds() != null) for (ExprNode x : a.getBdedQuantBounds()) look(x); return;
      }
      case ASTConstants.LetInKind: for (OpDefNode d : ((LetInNode) e).getLets()) value(d, null); look(((LetInNode) e).getBody()); return;
      case ASTConstants.SubstInKind: for (Subst s : ((SubstInNode) e).getSubsts()) look(s.getExpr()); look(((SubstInNode) e).getBody()); return;
      case ASTConstants.LabelKind: look(((LabelNode) e).getBody()); return;
      case ASTConstants.OpArgKind: { Object v = name(((OpArgNode) e).getOp()); if (v instanceof OpValue) { shown |= !QuietTool.pure(v); mixed |= combines((OpValue) v); } return; }
      default:
    }
  }
  /** An operator in Java: whether it shows something of a state, puts functions together, or keeps something constant that is not sorted. */
  private void operator(OpValue v, ExprOrOpArgNode[] args) {
    if (QuietTool.evaluates(v)) { found |= args[0] instanceof ExprNode && args[0].getLevel() == LevelConstants.ConstantLevel && open(args[0]); return; }
    mixed |= combines(v); int from = QuietTool.pure(v) ? QuietTool.method(v).equals("tlc2.module.TLC.Assert") ? 1 : args.length : 0;
    for (int i = from; i < args.length; i++) shown |= args[i].getLevel() > LevelConstants.ConstantLevel;
  }
  private static boolean combines(OpValue v) { String m = QuietTool.pure(v) ? QuietTool.method(v) : ""; return m.equals("tlc2.module.TLC.CombineFcn") || m.startsWith("tlc2.module.Bags."); }
  /** Whether the fields of a record stand in another order than TLC has them. */
  private boolean turned(ExprOrOpArgNode[] args) {
    UniqueString o = null; for (ExprOrOpArgNode x : args) { UniqueString n = ((StringValue) ((OpApplNode) x).getArgs()[0].getToolObject(id)).getVal(); if (o != null && o.compareTo(n) > 0) return true; o = n; } return false;
  }
  private QuietTool quiet() { if (quiet == null) { quiet = new QuietTool(tool); quiet.rough = true; } return quiet; }
  /** Whether something in the value of `TLCEval(e)` is not sorted after TLC has worked it out. With names from outside, TLC does that again each time. */
  private boolean open(SemanticNode e) {
    if (!makes(e, Collections.newSetFromMap(new IdentityHashMap<>()))) return false;
    Value v; try { v = quiet().value(e, Context.Empty, TLCState.Empty, TLCState.Empty, 1 << 20, EvalControl.Clear, null, null); if (v instanceof TupleValue || v instanceof RecordValue) v = v.toFcnRcd(); v.deepNormalize(); } catch (RuntimeException x) { return true; } finally { quiet().filled(); }
    return Questions.loose(v) || sequences(v) && range(v);
  }
  /** Whether a function or a record is made in an expression, or in what it uses: only the domain of a function has parts that are not sorted. */
  private boolean makes(SemanticNode e, Set<Object> seen) {
    if (e == null) return false;
    switch (e.getKind()) {
      case ASTConstants.OpApplKind: {
        OpApplNode a = (OpApplNode) e; SymbolNode n = a.getOperator(); int op = BuiltInOPs.getOpCode(n.getName()); if (op == ToolGlobals.OPCODE_fc || op == ToolGlobals.OPCODE_nrfs || op == ToolGlobals.OPCODE_rfs || op == ToolGlobals.OPCODE_rc || op == ToolGlobals.OPCODE_sof || op == ToolGlobals.OPCODE_sor) return true;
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
    if (v instanceof OpValue) return !QuietTool.pure(v) || combines((OpValue) v) || QuietTool.method(v).equals("tlc2.module.TLC.MakeFcn"); return v instanceof Value && !plain((Value) v);
  }
  /** Whether there is no function in a constant. */
  private static boolean plain(Value v) { if (v instanceof SetEnumValue) { for (Value x : ((SetEnumValue) v).elems.toArray()) if (!plain(x)) return false; return true; } return atom(v) || v instanceof IntervalValue; }
  /** Whether there is a Seq(S) in a value. */
  private static boolean sequences(Value v) {
    if (v instanceof UserValue) return ((UserValue) v).userObj instanceof tlc2.module.Sequences; if (Compiler.plain(v)) return false; boolean[] r = {false}; parts(v, x -> r[0] |= sequences(x)); return r[0];
  }
  /** Whether what stands in one of these is not sorted. TLC keeps the S to itself, so the constant is made again. A set of numbers or strings is no matter: it is sorted before it is written. */
  private boolean ranges(SymbolNode n) {
    if (!(n instanceof OpDefNode) || ((OpDefNode) n).getArity() != 0) return true;
    try { return range(quiet().value(((OpDefNode) n).getBody(), Context.Empty, TLCState.Empty, TLCState.Empty, 1 << 20, EvalControl.Clear, null, null)); } catch (RuntimeException x) { return true; } finally { quiet().filled(); }
  }
  private boolean range(Value v) {
    if (v instanceof UserValue) { Value s = quiet().of(v); if (s == null) return ((UserValue) v).userObj instanceof tlc2.module.Sequences; if (s instanceof SetEnumValue) { for (Value x : ((SetEnumValue) s).elems.toArray()) if (!atom(x)) return Questions.loose(s); return false; } return Questions.loose(s) || range(s); }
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
