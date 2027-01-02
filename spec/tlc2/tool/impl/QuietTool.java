package tlc2.tool.impl;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;
import tla2sany.semantic.ExprNode;
import tla2sany.semantic.ExprOrOpArgNode;
import tla2sany.semantic.FormalParamNode;
import tla2sany.semantic.LevelConstants;
import tla2sany.semantic.OpApplNode;
import tla2sany.semantic.OpArgNode;
import tla2sany.semantic.OpDefNode;
import tla2sany.semantic.SemanticNode;
import tla2sany.semantic.SymbolNode;
import tlc2.tool.Action;
import tlc2.tool.BuiltInOPs;
import tlc2.tool.EvalControl;
import tlc2.tool.IActionItemList;
import tlc2.tool.INextStateFunctor;
import tlc2.tool.TLCState;
import tlc2.tool.coverage.CostModel;
import tlc2.util.Context;
import tlc2.value.impl.Enumerable;
import tlc2.value.impl.EvaluatingValue;
import tlc2.value.impl.FunctionValue;
import tlc2.value.impl.LazyValue;
import tlc2.value.impl.MethodValue;
import tlc2.value.impl.OpLambdaValue;
import tlc2.value.impl.OpRcdValue;
import tlc2.value.impl.OpValue;
import tlc2.value.impl.SetEnumValue;
import tlc2.value.impl.StringValue;
import tlc2.value.impl.UserValue;
import tlc2.value.impl.Value;
import tlc2.value.impl.ValueExcept;

/**
 * TLC's evaluator for the compiler of specifications, which works expressions out that nobody may notice: ahead of time, or once for many states. So it stops where something could be
 * printed, stored or drawn by chance, where the level, the time or a file counts, and after a number of steps.
 */
public final class QuietTool extends Tool {
  /** The end of an evaluation that did not get a value. */
  public static class Stop extends RuntimeException { public Stop(String why) { super(why, null, false, false); } }
  /** TLC has not made this string yet. As soon as it has, there is an answer. */
  public static final class NewString extends Stop { NewString() { super("a new string"); } }
  private int left, depth;
  /** An evaluation that is deeper than this is left to TLC: one without an end takes a second until the stack is full, and that again and again. */
  private static final int DEEP = 5000;
  /** Sets that are worked out when somebody goes through them may take so many steps. */
  public void allow(int steps) { left = steps; }
  /** What is left of them. */
  public int left() { return left; }
  /** Hands on the next states by an action. */
  public void walk(Action a, TLCState s, INextStateFunctor to) { walking = true; depth = 0; int q = tlc2.value.impl.Filled.begin(); try { getNextStates(to, s, a); } finally { walking = false; tlc2.value.impl.Filled.end(q); } tlc2.value.impl.Filled.sure(q); }
  private boolean walking;
  public QuietTool(Tool other) { super(other); }
  /** `nodes`: parts that have a value already. Each of them is looked at once, before anything else of the expression. */
  public Value value(SemanticNode expr, Context c, TLCState s0, TLCState s1, int steps, int control, SemanticNode[] nodes, Value[] values) {
    try { return value1(expr, c, s0, s1, steps, control, nodes, values); } catch (tlc2.value.impl.Filled.Late e) { return value1(expr, c, s0, s1, steps, control, nodes, values); }
  }
  private Value value1(SemanticNode expr, Context c, TLCState s0, TLCState s1, int steps, int control, SemanticNode[] nodes, Value[] values) {
    SemanticNode[] n = this.nodes; Value[] v = this.values; int d = depth; left = steps; depth = 0; this.nodes = nodes; this.values = values; first = 0;
    int q = tlc2.value.impl.Filled.begin(); Value r; try { r = eval(expr, c, s0, s1, control, CostModel.DO_NOT_RECORD); } finally { this.nodes = n; this.values = v; first = 0; depth = d; tlc2.value.impl.Filled.end(q); } tlc2.value.impl.Filled.sure(q); return r;
  }
  private SemanticNode[] nodes; private Value[] values; private int first;
  /** Another way to work out the body of a loop for one member. The names of the member are the first ones of the context. Null if there is none, or not yet; then `was` hears of the result. */
  public interface Body { Value of(Context c, int control); void was(Value v); }
  public interface Bodies { Body body(SemanticNode e, int names); }
  public Bodies bodies; private static final boolean TWICE = Integer.getInteger("stla.compile.machine", 1) == 2;
  /**
   * The bodies of the loops that this tool has come to. They stand in a list of its own, and not at the node as TLC's own values do (`setToolObject`): all workers have the same nodes, and a new mark at one of them says that everybody has to look at it once more. This comes up in the middle of the search, while others work that very body out,
   * see `found/BodyLookedAtAnew`. An `IdentityHashMap` won't do: this is asked for each expression, and hardly any of them is one of these.
   */
  private final Map<SemanticNode, Body> marked = new IdentityHashMap<>(); private static final int FILTER = 1 << 12; private final boolean[] some = new boolean[FILTER]; private static int place(SemanticNode e) { return e.getUid() & FILTER - 1; }
  private Body marked(SemanticNode e) { return some[place(e)] ? marked.get(e) : null; }
  private void loop(OpApplNode e, int op) {
    if (bodies == null || e.getArgs().length != 1 || marked(e.getArgs()[0]) != null || op != OPCODE_be && op != OPCODE_bf && op != OPCODE_sso && op != OPCODE_soa && op != OPCODE_bc && op != OPCODE_fc && op != OPCODE_nrfs) return;
    int n = 0; if (e.getBdedQuantSymbolLists() == null) return; for (FormalParamNode[] l : e.getBdedQuantSymbolLists()) n += l.length; some[place(e.getArgs()[0])] = true; marked.put(e.getArgs()[0], bodies.body(e.getArgs()[0], n));
  }

  // What an operator in Java does: PURE only looks at its arguments. STRINGS: it can make a new string from one. FOLD: it can go through a set as TLC holds it, see `folds`. FINITE: it sees whether TLC has listed a function. LOOPS: it goes through the arguments of a function with a loop of its own, see `Filled.loops`. FIRST: it ends at the first value that decides, and could fail at one of the others, see there. MADE: it goes through a function as TLC holds it, see `made`. TEXT: it makes a text of a value, and that can show how the value was written, but for numbers, booleans, strings and model values: these always have the same one.
  private static final int PURE = 1, STRINGS = 2, FOLD = 4, FINITE = 8, EVAL = 16, LOOPS = 32, TEXT = 64, FIRST = 128, MADE = 256;
  private static final String[] CLASSES = {"tlc2.module.Naturals", "tlc2.module.Integers", "tlc2.module.Sequences", "tlc2.module.FiniteSets", "tlc2.module.Bags", "tlc2.overrides.FiniteSetsExt", "tlc2.overrides.Functions", "tlc2.overrides.SequencesExt",
      "tlc2.overrides.BagsExt", "tlc2.overrides.Bitwise", "tlc2.overrides.Combinatorics", "tlc2.overrides.DyadicRationals", "tlc2.overrides.Graphs", "tlc2.overrides.UndirectedGraphs", "tlc2.overrides.VectorClocks"};
  private static final String[] METHODS = {"tlc2.module.Strings.STRING", "tlc2.module.TLC.Assert", "tlc2.module.TLC.MakeFcn", "tlc2.module.TLC.CombineFcn", "tlc2.module.TLC.SortSeq", "tlc2.module.TLC.Permutations", "tlc2.module.TLC.Any", "tlc2.module.TLCExt.tlcNoOp"};
  /**
   * The operators in Java that find the same in a set or in a function whether TLC has listed it already or keeps it as it was written: in another order then, and with a member that stands in both sides of a union twice. Each of them has been read for that, in every release that counts, see `Ours`. They ask for its size or for one member, or list and sort it first, or
   * go through it without a difference in what comes out: `IsInjective` and `\sqsubseteq` only if nothing in it can make them fail, see `Filled.loops`. All others count as ones that go through it as it is, as `FoldSet` does, and so does each one that is new.
   */
  private static final Set<String> SAME = new HashSet<>();
  private static void same(String c, String... l) { for (String s : l) SAME.add(c + "." + s); }
  static {
    same("tlc2.module.FiniteSets", "Cardinality", "IsFiniteSet"); same("tlc2.module.Strings", "STRING"); same("tlc2.module.TLCGetSet", "TLCGetEval", "TLCSet"); same("tlc2.module.TLCEval", "tlcEval"); same("tlc2.module.TLCExt", "tlcNoOp");
    same("tlc2.module.TLC", "Any", "Assert", "CombineFcn", "JavaTime", "MakeFcn", "Permutations", "Print", "PrintT", "SortSeq", "ToString");
    same("tlc2.module.Bags", "BagCardinality", "BagCup", "BagDiff", "BagIn", "BagToSet", "BagUnion", "CopiesIn", "EmptyBag", "IsABag", "SetToBag", "SqSubseteq");
    same("tlc2.overrides.FiniteSetsExt", "kSubset", "quantify"); same("tlc2.overrides.Functions", "IsInjective", "antiFunction"); same("tlc2.overrides.DyadicRationals", "reduce"); same("tlc2.overrides.VectorClocks", "causalOrder");
    same("tlc2.overrides.Graphs", "areConnectedIn", "isStronglyConnected", "simplePath"); same("tlc2.overrides.UndirectedGraphs", "areConnectedIn", "connectedComponents", "simplePath");
    same("tlc2.overrides.SequencesExt", "AllSubSeqs", "Contains", "SelectInSubSeq", "SelectLastInSubSeq", "SetToSeq", "SetToSeqs", "Suffixes", "foldLeft", "foldLeftDomain", "foldRight", "foldRightDomain", "isPrefix", "longestCommonPrefix", "removeFirst", "removeFirstMatch", "replaceAllSubSeq", "replaceFirstSubSeq", "selectInSeq", "selectLastInSeq");
  }
  /** Whose operators get numbers and sequences. `Seq(S)` keeps a set, but only ever asks it whether something is in it. */ private static final Set<String> NO_SETS = new HashSet<>(Arrays.asList("tlc2.module.Naturals", "tlc2.module.Integers", "tlc2.module.Sequences", "tlc2.overrides.Bitwise", "tlc2.overrides.Combinatorics"));
  /**
   * `FoldBag` and `BagOfAll` go through the arguments of a function as they stand in its list, and of equal results `BagOfAll` keeps the first one. TLC sorts that list only when somebody needs it in order, for the fingerprint at the latest, and nobody knows here whether it has: `2 :> 1 @@ 1 :> 1` and `1 :> 1 @@ 2 :> 1` have the same number. So TLC does
   * these itself, with its own values. Nobody can notice that otherwise.
   */
  private static final Set<String> AS_MADE = new HashSet<>(Arrays.asList("tlc2.overrides.BagsExt.foldBag", "tlc2.module.Bags.BagOfAll"));
  public static boolean made(Object v) { return v instanceof MethodValue && (kind(v) & MADE) != 0; }
  /** Those that end at the first value that decides. */ private static final Set<String> ENDS = new HashSet<>(Arrays.asList("tlc2.overrides.Functions.IsInjective", "tlc2.module.Bags.SqSubseteq"));
  private static boolean in(String[] l, String s) { for (String x : l) if (x.equals(s)) return true; return false; }
  /** The class and name of the method behind an operator, if the class is known here, see `Ours`. For all others something that stands in no list and is no beginning and no end of anything in one: everybody who wants to know what a method does asks here, and nobody compares names of classes that he has from somewhere else. */
  public static String method(Object v) { String s = methods.get(v); if (s != null) return s; if (v instanceof MethodValue) s = ((MethodValue) v).named(); else { s = v.toString(); int j = s.indexOf('('); s = j < 0 ? "" : s.substring(s.lastIndexOf(' ', j) + 1, j); } if (v instanceof MethodValue || v instanceof EvaluatingValue) { if (!Ours.has(v)) s = "the user's " + s + "()"; methods.put(v, s); } return s; }
  // There is one for each operator, and the compiler asks for it wherever one is used.
  private static final Map<Object, String> methods = Collections.synchronizedMap(new IdentityHashMap<>()); private static final Map<Object, Integer> all = Collections.synchronizedMap(new IdentityHashMap<>());
  private static int kind(Object v) {
    if (v instanceof OpRcdValue) return PURE; if (!(v instanceof MethodValue || v instanceof EvaluatingValue)) return 0;
    Integer k = all.get(v); if (k == null) all.put(v, k = kind1(v)); return k;
  }
  private static int kind1(Object v) {
    if (v instanceof EvaluatingValue) return method(v).equals("tlc2.module.TLCEval.tlcEval") ? EVAL : 0;
    String s = method(v), c = s.substring(0, Math.max(0, s.lastIndexOf('.')));
    if (s.equals("tlc2.module.TLC.ToString")) return PURE | STRINGS | TEXT; if (!in(CLASSES, c) && !in(METHODS, s)) return 0;
    return PURE | (c.equals("tlc2.module.Sequences") && !s.endsWith(".Len") && !s.endsWith(".Seq") || s.equals("tlc2.overrides.SequencesExt.longestCommonPrefix") ? STRINGS : 0) | (folds(s) ? FOLD : 0) | (s.equals("tlc2.module.FiniteSets.IsFiniteSet") || s.equals("tlc2.overrides.Functions.IsInjective") ? FINITE : 0) | (c.equals("tlc2.module.Bags") || c.equals("tlc2.overrides.Functions") && !folds(s) || s.equals("tlc2.module.TLC.CombineFcn") ? LOOPS : 0) | (ENDS.contains(s) ? FIRST : 0) | (AS_MADE.contains(s) ? MADE : 0);
  }
  private final Map<Object, Integer> kinds = new IdentityHashMap<>();
  private int known(Object v) { Integer k = kinds.get(v); if (k == null) kinds.put(v, k = kind(v)); return k; }
  /** Whether nobody has to look before an operator in Java is called. */
  private boolean free(Object v) { int k = known(v); return k == PURE || k == (PURE | LOOPS) && !tlc2.value.impl.Filled.mixed(); }
  /** The operators in Java that print, and do nothing else that somebody can notice. */
  public static boolean prints(Object v) { if (!(v instanceof MethodValue)) return false; String s = method(v); return s.equals("tlc2.module.TLC.PrintT") || s.equals("tlc2.module.TLC.Print"); }
  /** `ToString`: it makes a string that TLC may not have had before, and does nothing else that somebody can notice. */
  public static boolean writes(Object v) { return v instanceof MethodValue && method(v).equals("tlc2.module.TLC.ToString"); }
  /** `Assert` of the module TLC. */
  public static boolean asserts(Object v) { return v instanceof MethodValue && method(v).equals("tlc2.module.TLC.Assert"); }
  /** `TLCGet` of the module TLC. */
  public static boolean gets(Object v) { return v != null && v.getClass() == EvaluatingValue.class && method(v).equals("tlc2.module.TLCGetSet.TLCGetEval"); }
  /** The operators in Java that only look at their arguments. `ToString` is none: only its caller knows whether the value has always the same text, see `one`. */
  public static boolean pure(Object v) { if (v instanceof OpLambdaValue) return true; int k = kind(v); return k != 0 && (k & TEXT) == 0; }
  /** Whether a value has the same text however it was written. */
  private static boolean one(Value v) { return v instanceof tlc2.value.impl.IntValue || v instanceof tlc2.value.impl.BoolValue || v instanceof StringValue || v instanceof tlc2.value.impl.ModelValue; }
  /** Whether an operator in Java can find something else in a set that TLC keeps as it was written than in its list: each one that isn't known. */
  public static boolean folds(Object v) { return v instanceof OpValue && !(v instanceof OpLambdaValue || v instanceof OpRcdValue) && folds(method(v)); }
  private static boolean folds(String s) { return !SAME.contains(s) && !NO_SETS.contains(s.substring(0, Math.max(0, s.lastIndexOf('.')))); }
  /**
   * Whether an operator in Java can tell if somebody has listed or sorted a value already: it can find something else then, or fail. TLC says itself which ones do, see `tests/spec/Tells.java`. All others give equal values for equal ones, however they are written. So as long as none of these stands in an expression, and what comes out is listed and sorted, it doesn't matter who has sorted something in between;
   * with one, whoever keeps the value has to know that everything was sorted before it was worked out, and not only afterwards: the expression itself can have done it.
   */
  public static boolean tells(Object v) { return folds(v) || writes(v) || (kind(v) & (MADE | FIRST)) != 0; }
  /** Whether it can make a string that TLC may not have had before. */
  public static boolean strings(Object v) { return (kind(v) & STRINGS) != 0; }
  public static boolean finite(Object v) { return v instanceof MethodValue && (kind(v) & FINITE) != 0; }
  // Classes that do the same with a function whether TLC keeps it as it was written or as a list of its values, as long as it has that list. All of TLC's own and all of the CommunityModules do, but for `IsFiniteSet` and `IsInjective`: the one fails for the first kind, and the other one sorts the values of the first kind, and so it also compares those behind two equal ones.
  private static final String[] OTHERS = {"tlc2.overrides.CBOR", "tlc2.overrides.CSV", "tlc2.overrides.GraphViz", "tlc2.overrides.IOUtils", "tlc2.overrides.Json", "tlc2.overrides.SVG", "tlc2.overrides.Statistics", "tlc2.overrides.TLCExt"};
  /** Whether it is an operator in Java that could tell the two apart: one that the user has brought. */
  public static boolean strange(Object v) {
    if (!(v instanceof OpValue) || v instanceof OpLambdaValue || v instanceof OpRcdValue) return false; String s = method(v), c = s.substring(0, Math.max(0, s.lastIndexOf('.'))); return !c.startsWith("tlc2.module.") && !in(CLASSES, c) && !in(OTHERS, c);
  }
  public static boolean evaluates(Object v) { return v instanceof EvaluatingValue && kind(v) == EVAL; }
  /** TLC has strings in the order in which they were made. So who works something out ahead of time must not make a new one. */
  public static boolean makes(Object v, Value[] args) { return args.length > 0 && (kind(v) & STRINGS) != 0 && ((kind(v) & TEXT) != 0 || strings(args[0])); }
  /**
   * TLC has strings in the order in which they were made, so nobody else may make a new one. A string that is there already is nothing new: then the operator gives that one. Stops if TLC has not made it yet.
   *
   * Ported from blood-tla (https://github.com/BeLazy167/blood-tla), Copyright (c) 2026 BeLazy167, MIT license, see spec/LICENSE-blood-tla: `answer` in src/tables.blood, which leaves a state to the evaluator if a string got a place in the order.
   */
  private void made(String m, Value[] a) {
    String s = a[0] instanceof StringValue ? ((StringValue) a[0]).val.toString() : null, r;
    switch (m) {
      case "tlc2.module.Sequences.Concat": if (s == null || !(a[1] instanceof StringValue)) return; r = s + ((StringValue) a[1]).val; break;
      case "tlc2.module.Sequences.Tail": if (s == null || s.isEmpty()) return; r = s.substring(1); break;
      case "tlc2.module.Sequences.SubSeq": { if (s == null || !(a[1] instanceof tlc2.value.impl.IntValue) || !(a[2] instanceof tlc2.value.impl.IntValue)) return; int i = ((tlc2.value.impl.IntValue) a[1]).val, j = ((tlc2.value.impl.IntValue) a[2]).val; if (i <= j && (i < 1 || j > s.length())) return; r = i > j ? "" : s.substring(i - 1, j); break; }
      case "tlc2.module.Sequences.Append": case "tlc2.module.Sequences.Head": case "tlc2.module.Sequences.SelectSeq": case "tlc2.module.Sequences.Len": return; // they fail for a string
      case "tlc2.module.TLC.ToString": if (!one(a[0])) throw new Stop("the method " + m); r = a[0].toStringUnchecked(); break;
      default: throw new Stop("a new string");
    }
    if (util.UniqueString.internTbl.find(r) == null) throw new NewString();
  }
  private static boolean strings(Value v) { if (v instanceof SetEnumValue) { for (Value x : ((SetEnumValue) v).elems.toArray()) if (x instanceof StringValue) return true; } return v instanceof StringValue; }

  @Override public Value eval(SemanticNode expr, Context c, TLCState s0, TLCState s1, int control, CostModel cm) {
    if (nodes != null && nodes[first] == expr) { Value v = values[first++]; if (first == nodes.length) nodes = null; return v; }
    if (--left < 0) throw new Stop("too many steps"); if (depth > DEEP) { left = -1; throw new Stop("too many steps"); }
    Body b = marked(expr); Value w = null; if (b != null) { inner++; try { w = b.of(c, control); } finally { inner--; } if (w != null && !TWICE) return w; }
    int d = depth++; Value v = evalImpl(expr, c, s0, s1, control, cm); depth = d; if (b != null) { b.was(v); if (w != null && !(w.equals(v) && w.toString().equals(v.toString()))) throw new IllegalStateException("code for " + expr.getLocation() + " gives " + w + ", TLC " + v); }
    if (expr instanceof OpArgNode && v instanceof OpValue && !(v instanceof OpLambdaValue) && !free(v)) throw new Stop("an operator in Java as an argument"); // who gets it calls it without asking here
    return v;
  }
  @Override protected Value evalAppl(OpApplNode expr, Context c, TLCState s0, TLCState s1, int control, CostModel cm) {
    Value v = evalAppl1(expr, c, s0, s1, control, cm);
    if (stla.spec.Shape.long_(v)) throw new Stop("a long interval"); // whoever gets it may list it
    return v;
  }
  private Value evalAppl1(OpApplNode expr, Context c, TLCState s0, TLCState s1, int control, CostModel cm) {
    SymbolNode n = expr.getOperator();
    int op = BuiltInOPs.getOpCode(n.getName());
    if (op == 0) {
      Object v = lookup(n, c, s0, EvalControl.isPrimed(control));
      if (v instanceof OpValue && !(v instanceof OpLambdaValue)) return java((OpValue) v, expr.getArgs(), c, s0, s1, control, cm);
      if (v instanceof Value && !(v instanceof OpValue) && !(v instanceof LazyValue)) return n.getKind() == VariableDeclKind || c.lookup(n) != null || stla.spec.Engine.listed((Value) v) ? (Value) v : own(n); // to see whether it is listed takes as long as to read all of it
      if (v instanceof OpDefNode) op = BuiltInOPs.getOpCode(((OpDefNode) v).getName());
    }
    if (op == OPCODE_cdot) throw new Stop("something that TLC has to do");
    if (op == OPCODE_in || op == OPCODE_notin) { Value a = eval(expr.getArgs()[0], c, s0, s1, control, cm), b = eval(expr.getArgs()[1], c, s0, s1, control, cm); return tlc2.value.impl.Filled.member(b, a) == (op == OPCODE_in) ? tlc2.value.impl.BoolValue.ValTrue : tlc2.value.impl.BoolValue.ValFalse; }
    if (op == OPCODE_subseteq) { Value a = eval(expr.getArgs()[0], c, s0, s1, control, cm), b = eval(expr.getArgs()[1], c, s0, s1, control, cm); if (!(a instanceof Enumerable)) throw new Stop("no set"); return tlc2.value.impl.Filled.subset(a, b); }
    if (op == OPCODE_exc) return except(expr, c, s0, s1, control, cm);
    if (expr.getBdedQuantBounds() != null) loop(expr, op); return evalApplImpl(expr, c, s0, s1, control, cm);
  }
  private Value java(OpValue v, ExprOrOpArgNode[] args, Context c, TLCState s0, TLCState s1, int control, CostModel cm) {
    int k = known(v); if (k == 0) throw new Stop("the method " + method(v)); if (k == EVAL && text(args[0])) { c = Context.Empty; s0 = s1 = TLCState.Empty; control = EvalControl.Clear; }
    Value[] a = new Value[args.length]; for (int i = 0; i < a.length; i++) a[i] = eval(args[i], c, s0, s1, control, cm);
    return called(v, k, a, control);
  }
  /**
   * Whether the argument of TLCEval is a constant by its text, and has no names of whoever stands around it. TLC works that out without a state and keeps it, whatever the configuration has put in place of a definition that is used there. So it is done in the same way here: if it needs a state after all, it fails, and then TLC does it. With any name around it TLC takes
   * the state, also if nobody asks for that name. Who that is isn't known here, but if it needs no state, both ways give the same.
   */
  public static boolean text(ExprOrOpArgNode e) { if (!(e instanceof ExprNode) || e.getLevel() != LevelConstants.ConstantLevel) return false; for (Object n : e.getAllParams()) if (n instanceof FormalParamNode) return false; return true; }
  /** What an operator in Java makes of these values. */
  public Value called(OpValue v, Value[] a) { try { return called1(v, a); } catch (tlc2.value.impl.Filled.Late e) { return called1(v, a); } }
  private Value called1(OpValue v, Value[] a) { left = Integer.MAX_VALUE; int k = known(v); if (k == 0) throw new Stop("the method " + method(v)); int q = tlc2.value.impl.Filled.begin(); Value r; try { r = called(v, k, a, EvalControl.Clear); } finally { tlc2.value.impl.Filled.end(q); } tlc2.value.impl.Filled.sure(q); return r; }
  private Value called(OpValue v, int k, Value[] a, int control) {
    if ((k & MADE) != 0) throw new Stop("a function in the order in which it was made");
    if (k == EVAL) { Value x = a[0].toSetEnum(); if (x == null) x = a[0].toFcnRcd(); return x == null ? a[0] : x; }
    if ((k & LOOPS) != 0) tlc2.value.impl.Filled.loops(method(v), a); if ((k & STRINGS) != 0 && a.length > 0 && ((k & TEXT) != 0 || strings(a[0]))) made(method(v), a);
    if ((k & FOLD) != 0) for (Value x : a) if (x instanceof Enumerable && !stla.spec.Engine.steady(x) || x instanceof FunctionValue && !stla.spec.Engine.steady(((FunctionValue) x).getDomain())) throw new Stop("a set in an order that can change");
    Value r = v.eval(a, control); if (rough && a.length == 1 && r instanceof UserValue && ((UserValue) r).userObj instanceof tlc2.module.Sequences) of.put(r, a[0]); return r;
  }
  /** For each Seq(S) that was made here while `rough` is set: the set S. TLC's own object keeps it to itself. */
  private final Map<Value, Value> of = new IdentityHashMap<>(); public Value of(Value s) { return of.get(s); }
  /** What TLC has for a name of the specification, made again: its own object must stay as it is. */
  public Value own(SymbolNode n) {
    used = true; Value v = made.get(n); if (v != null) return v;
    if (!(n instanceof OpDefNode) || ((OpDefNode) n).getArity() != 0) throw new Stop("something that TLC has to do");
    try { v = own1((OpDefNode) n); } catch (tlc2.value.impl.Filled.Late e) { v = own1((OpDefNode) n); } made.put(n, v); if (following && lookup(n, Context.Empty, false) instanceof Value) follow(); return v;
  }
  private Value own1(OpDefNode n) {
    Value v; int q = tlc2.value.impl.Filled.begin(); try { v = evalImpl(n.getBody(), Context.Empty, TLCState.Empty, TLCState.Empty, EvalControl.Clear, CostModel.DO_NOT_RECORD); if (!rough) v.deepNormalize(); } finally { tlc2.value.impl.Filled.end(q); } tlc2.value.impl.Filled.sure(q); return v;
  }
  /** Sets that are made again stay as they were written: for someone who only wants to know what can be in them. To sort a set of sets of functions, TLC lists all of these functions. */
  public boolean rough;
  private final Map<SymbolNode, Value> made = new IdentityHashMap<>(); private boolean used;
  /** The name of the specification that has this copy, or null. */
  public SymbolNode name(Value v) { for (Map.Entry<SymbolNode, Value> m : made.entrySet()) if (m.getValue() == v) return m.getKey(); return null; }
  /** Whether a copy has a list that TLC's own object does not have yet. The copy forgets it: whoever holds a part of the copy asks again later, and then the two are compared again. */
  private static boolean undone(Value mine, Value own) { if (!tlc2.value.impl.Filled.in(mine) || !tlc2.value.impl.Filled.more(mine, own)) return false; tlc2.value.impl.Filled.forget(mine, own); return true; }
  /** The copies of values that TLC keeps without a name of the specification, for example what \E Q \in {R} has put into the context of an action. By TLC's own object, and always the same copy. */
  private final Map<Value, Value> copies = new IdentityHashMap<>();
  public Value copy(Value own, java.util.function.UnaryOperator<Value> fresh) { Value v = copies.get(own); if (v == null) copies.put(own, v = fresh.apply(own)); return v; }
  /** Before someone goes through all next states as TLC would: the copies get the lists that TLC's own objects have by now. */
  public void follow() {
    for (Map.Entry<SymbolNode, Value> m : made.entrySet()) { Object v = lookup(m.getKey(), Context.Empty, false); if (v instanceof Value && !(v instanceof LazyValue)) tlc2.value.impl.Filled.follow(m.getValue(), (Value) v); }
    for (Map.Entry<Value, Value> m : copies.entrySet()) tlc2.value.impl.Filled.follow(m.getValue(), m.getKey()); following = true;
  }
  private boolean following;
  /** Somebody uses a value that can be such a copy, or a part of one. */
  public void uses() { used = true; }
  /** Whether the last thing that was worked out has filled something into one of these values which is not there yet in TLC's own. TLC has to do that itself, since it changes what comes later. */
  public boolean filled() {
    boolean r = false; if (inner == 0) { r = found; found = false; } if (!used) return r; used = inner > 0;
    for (java.util.Iterator<Map.Entry<SymbolNode, Value>> i = made.entrySet().iterator(); i.hasNext(); ) { Map.Entry<SymbolNode, Value> m = i.next(); if (!tlc2.value.impl.Filled.in(m.getValue())) continue; Object v = lookup(m.getKey(), Context.Empty, false); if (!(v instanceof Value) || v instanceof LazyValue) { i.remove(); r = true; } else r |= undone(m.getValue(), (Value) v); }
    for (Map.Entry<Value, Value> m : copies.entrySet()) r |= undone(m.getValue(), m.getKey());
    if (inner > 0) found |= r; return r;
  }
  /** The code for the body of a loop can ask this evaluator while it is still at work on something else. That one has to hear afterwards what was filled in before or meanwhile. */
  private int inner; private boolean found;
  /** Before such a question: what was filled in until now is not its doing. */
  public void begin() { if (inner > 0) filled(); }
  /**
   * TLC looks for a value in a filter by its predicate, but as soon as it has a list of the members, it compares the value with them, and that can fail. When it makes the list depends on everything that came before.
   * So this evaluator answers only if TLC can compare the value with whatever may be a member: then both ways come to the same.
   */
  public void meets(Value set, Value x) { if (!stla.spec.Engine.meets(set, x)) throw new Stop("a value that TLC may have to compare with the members of a filter"); }
  /** The same from outside of an evaluation. */
  public Value own(SymbolNode n, int steps) { left = steps; return own(n); }
  /** As in `Tool`, but it stops where TLC writes a warning: the place is not in the domain. */
  private Value except(OpApplNode expr, Context c, TLCState s0, TLCState s1, int control, CostModel cm) {
    ExprOrOpArgNode[] args = expr.getArgs();
    Value r = eval(args[0], c, s0, s1, control, cm);
    for (int i = 1; i < args.length; i++) {
      ExprOrOpArgNode[] p = ((OpApplNode) args[i]).getArgs(); SemanticNode[] path = ((OpApplNode) p[0]).getArgs();
      Value[] l = new Value[path.length];
      for (int j = 0; j < l.length; j++) l[j] = eval(path[j], c, s0, s1, control, cm);
      Value at = r.select(l); if (at == null) throw new Stop("EXCEPT outside of the domain");
      r = r.takeExcept(new ValueExcept(l, eval(p[1], c.let(EXCEPT_AT, at), s0, s1, control, cm)));
    }
    return r;
  }

  @Override protected Value setSource(SemanticNode expr, Value value) { return value; }
  @Override protected TLCState getNextStates(Action action, SemanticNode pred, ActionItemList acts, Context c, TLCState s0, TLCState s1, INextStateFunctor nss, CostModel cm) { if (!walking) throw new Stop("something that TLC has to do"); if (--left < 0) throw new Stop("too many steps"); return getNextStatesImpl(action, pred, acts, c, s0, s1, nss, cm); }
  @Override protected TLCState getNextStatesAppl(Action action, OpApplNode pred, ActionItemList acts, Context c, TLCState s0, TLCState s1, INextStateFunctor nss, CostModel cm) { known(pred, c, s0); return getNextStatesApplImpl(action, pred, acts, c, s0, s1, nss, cm); }
  @Override protected TLCState processUnchanged(Action action, SemanticNode expr, ActionItemList acts, Context c, TLCState s0, TLCState s1, INextStateFunctor nss, CostModel cm) { warned(getVar(expr, c, false, toolId), s0, s1); return processUnchangedImpl(action, expr, acts, c, s0, s1, nss, cm); }
  private static void warned(SymbolNode v, TLCState s0, TLCState s1) { if (v == null) return; tlc2.value.IValue x = s0.lookup(v.getName()), y = s1.lookup(v.getName()); if (y != null && !y.equals(x)) throw new Stop("a warning of TLC"); }
  /** Stops at an operator in Java that does more than to look at its arguments, and at an action of two steps. */
  private void known(OpApplNode pred, Context c, TLCState s0) {
    int op = BuiltInOPs.getOpCode(pred.getOperator().getName()); if (op == 0) { Object v = lookup(pred.getOperator(), c, s0, false); if (v instanceof OpValue && !(v instanceof OpLambdaValue) && !free(v)) throw new Stop("something that TLC has to do"); }
    if (op == OPCODE_cdot) throw new Stop("something that TLC has to do");
  }
  @Override public TLCState enabled(SemanticNode pred, IActionItemList acts, Context c, TLCState s0, TLCState s1, CostModel cm) { if (--left < 0) throw new Stop("too many steps"); return enabledImpl(pred, (ActionItemList) acts, c, s0, s1, cm); }
  @Override protected TLCState enabledAppl(OpApplNode pred, ActionItemList acts, Context c, TLCState s0, TLCState s1, CostModel cm) {
    known(pred, c, s0);
    // The first member of S for which there is a next state decides, so the ones before it must be the same with a list of S and without one.
    if (BuiltInOPs.getOpCode(pred.getOperator().getName()) == OPCODE_in) { SymbolNode v = getPrimedVar(pred.getArgs()[0], c, true); if (v != null && s1.lookup(v.getName()) == null) { Value s = eval(pred.getArgs()[1], c, s0, s1, EvalControl.Enabled, cm); if (s instanceof Enumerable && !stla.spec.Engine.listed(s) && !stla.spec.Engine.steady(s)) throw new Stop("a set in an order that can change"); } }
    return enabledApplImpl(pred, acts, c, s0, s1, cm);
  }
  @Override protected TLCState enabledUnchanged(SemanticNode expr, ActionItemList acts, Context c, TLCState s0, TLCState s1, CostModel cm) {
    // An instance can put something in place of the variable: then its value in this state is not that of a variable with the same name. TLC compares what the expression says with the next state's own one.
    SymbolNode v = getVar(expr, c, true, toolId); if (v != null) { tlc2.value.IValue y = s1.lookup(v.getName()); if (y != null && !y.equals(eval(expr, c, s0, s1, EvalControl.Enabled, cm))) throw new Stop("a warning of TLC"); }
    return enabledUnchangedImpl(expr, acts, c, s0, s1, cm);
  }
}
