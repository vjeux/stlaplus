package tlc2.tool.impl;

import tla2sany.semantic.ExprOrOpArgNode;
import tla2sany.semantic.OpApplNode;
import tla2sany.semantic.OpDefNode;
import tla2sany.semantic.SemanticNode;
import tla2sany.semantic.SymbolNode;
import tlc2.tool.Action;
import tlc2.tool.BuiltInOPs;
import tlc2.tool.IActionItemList;
import tlc2.tool.INextStateFunctor;
import tlc2.tool.TLCState;
import tlc2.tool.coverage.CostModel;
import tlc2.util.Context;
import tlc2.value.impl.MethodValue;
import tlc2.value.impl.OpLambdaValue;
import tlc2.value.impl.Value;

/**
 * TLC's evaluator for the compiler of specifications, which works constants out ahead of time: nobody may notice that. So it stops where
 * something could be printed, stored or drawn by chance, and after a number of steps.
 */
public final class QuietTool extends Tool {
  /** The end of an evaluation that did not get a value. */
  public static final class Stop extends RuntimeException { Stop() { super("stopped", null, false, false); } }
  private int left;
  public QuietTool(Tool other) { super(other); }
  public Value value(SemanticNode expr, Context c, int steps, int control) { left = steps; return eval(expr, c, TLCState.Empty, TLCState.Empty, control, CostModel.DO_NOT_RECORD); }

  /** The operators in Java that only look at their arguments. */
  public static boolean pure(Object v) {
    if (!(v instanceof MethodValue)) return v instanceof OpLambdaValue;
    String s = v.toString();
    int i = s.indexOf("tlc2.module."), j = s.indexOf('(', i);
    if (i < 0 || j < 0) return false;
    s = s.substring(s.lastIndexOf(' ', j) + 1, j);
    return s.startsWith("tlc2.module.Naturals.") || s.startsWith("tlc2.module.Integers.") || s.startsWith("tlc2.module.Sequences.") || s.startsWith("tlc2.module.FiniteSets.")
        || s.equals("tlc2.module.TLC.Assert") || s.equals("tlc2.module.TLC.MakeFcn") || s.equals("tlc2.module.TLC.CombineFcn") || s.equals("tlc2.module.TLC.SortSeq") || s.equals("tlc2.module.TLC.Permutations");
  }
  /** TLC has strings in the order in which they were made. So who works something out ahead of time must not make a new one. */
  public static boolean makes(Object v, Value[] args) { if (args.length > 0 && args[0] instanceof tlc2.value.impl.StringValue) { String s = v.toString(); return s.contains("tlc2.module.Sequences.") && !s.contains("tlc2.module.Sequences.Len("); } return false; }

  @Override public Value eval(SemanticNode expr, Context c, TLCState s0, TLCState s1, int control, CostModel cm) {
    if (--left < 0) throw new Stop();
    return evalImpl(expr, c, s0, s1, control, cm);
  }
  @Override protected Value evalAppl(OpApplNode expr, Context c, TLCState s0, TLCState s1, int control, CostModel cm) {
    Value v = evalAppl1(expr, c, s0, s1, control, cm);
    if (stla.spec.Shape.long_(v)) throw new Stop(); // whoever gets it may list it
    return v;
  }
  private Value evalAppl1(OpApplNode expr, Context c, TLCState s0, TLCState s1, int control, CostModel cm) {
    SymbolNode n = expr.getOperator();
    int op = BuiltInOPs.getOpCode(n.getName());
    if (op == 0) {
      Object v = lookup(n, c, s0, false);
      if (v instanceof tlc2.value.impl.OpValue && !pure(v)) throw new Stop();
      if (v instanceof Value && !(v instanceof tlc2.value.impl.OpValue) && !(v instanceof tlc2.value.impl.LazyValue) && !stla.spec.Engine.listed((Value) v)) throw new Stop(); // TLC's own object must stay as it is
      if (v instanceof MethodValue && v.toString().contains("tlc2.module.Sequences.")) { ExprOrOpArgNode[] a = expr.getArgs(); if (a.length > 0) { Value x = eval(a[0], c, s0, s1, control, cm); if (makes(v, new Value[] {x})) throw new Stop(); } }
      if (v instanceof OpDefNode) op = BuiltInOPs.getOpCode(((OpDefNode) v).getName());
    }
    if (op == OPCODE_enabled || op == OPCODE_cdot || op == OPCODE_prime) throw new Stop();
    if (op == OPCODE_exc) return except(expr, c, s0, s1, control, cm);
    return evalApplImpl(expr, c, s0, s1, control, cm);
  }
  /** As in `Tool`, but it stops where TLC writes a warning: the place is not in the domain. */
  private Value except(OpApplNode expr, Context c, TLCState s0, TLCState s1, int control, CostModel cm) {
    ExprOrOpArgNode[] args = expr.getArgs();
    Value f = eval(args[0], c, s0, s1, control, cm);
    for (int i = 1; i < args.length; i++) {
      SemanticNode[] path = ((OpApplNode) ((OpApplNode) args[i]).getArgs()[0]).getArgs();
      Value[] l = new Value[path.length];
      for (int j = 0; j < l.length; j++) l[j] = eval(path[j], c, s0, s1, control, cm);
      if (f.select(l) == null) throw new Stop();
      if (args.length > 2) break; // the others are looked at one by one below
    }
    if (args.length > 2) throw new Stop();
    return evalApplImpl(expr, c, s0, s1, control, cm);
  }

  @Override protected Value setSource(SemanticNode expr, Value value) { return value; }
  @Override protected TLCState getNextStates(Action action, SemanticNode pred, ActionItemList acts, Context c, TLCState s0, TLCState s1, INextStateFunctor nss, CostModel cm) { throw new Stop(); }
  @Override protected TLCState getNextStatesAppl(Action action, OpApplNode pred, ActionItemList acts, Context c, TLCState s0, TLCState s1, INextStateFunctor nss, CostModel cm) { throw new Stop(); }
  @Override protected TLCState processUnchanged(Action action, SemanticNode expr, ActionItemList acts, Context c, TLCState s0, TLCState s1, INextStateFunctor nss, CostModel cm) { throw new Stop(); }
  @Override public TLCState enabled(SemanticNode pred, IActionItemList acts, Context c, TLCState s0, TLCState s1, CostModel cm) { throw new Stop(); }
  @Override protected TLCState enabledAppl(OpApplNode pred, ActionItemList acts, Context c, TLCState s0, TLCState s1, CostModel cm) { throw new Stop(); }
  @Override protected TLCState enabledUnchanged(SemanticNode expr, ActionItemList acts, Context c, TLCState s0, TLCState s1, CostModel cm) { throw new Stop(); }
}
