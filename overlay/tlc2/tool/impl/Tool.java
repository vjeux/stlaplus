// Copyright (c) 2003 Compaq Corporation.  All rights reserved.
// Portions Copyright (c) 2003 Microsoft Corporation.  All rights reserved.
// Copyright (c) 2022, 2023, Oracle and/or its affiliates.
// Last modified on Wed 12 Jul 2017 at 16:10:00 PST by ian morris nieves
//      modified on Thu  2 Aug 2007 at 10:25:48 PST by lamport
//      modified on Fri Jan  4 22:46:57 PST 2002 by yuanyu

package tlc2.tool.impl;

import java.io.File;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

import tla2sany.parser.SyntaxTreeNode;
import tla2sany.semantic.APSubstInNode;
import tla2sany.semantic.ExprNode;
import tla2sany.semantic.ExprOrOpArgNode;
import tla2sany.semantic.FormalParamNode;
import tla2sany.semantic.LabelNode;
import tla2sany.semantic.LevelNode;
import tla2sany.semantic.LetInNode;
import tla2sany.semantic.ModuleNode;
import tla2sany.semantic.NumeralNode;
import tla2sany.semantic.OpApplNode;
import tla2sany.semantic.OpArgNode;
import tla2sany.semantic.OpDeclNode;
import tla2sany.semantic.OpDefNode;
import tla2sany.semantic.OpDefOrDeclNode;
import tla2sany.semantic.SemanticNode;
import tla2sany.semantic.StringNode;
import tla2sany.semantic.Subst;
import tla2sany.semantic.SubstInNode;
import tla2sany.semantic.SymbolNode;
import tla2sany.semantic.ThmOrAssumpDefNode;
import tlc2.TLCGlobals;
import tlc2.output.EC;
import tlc2.output.MP;
import tlc2.tool.Action;
import tlc2.tool.BuiltInOPs;
import tlc2.tool.EvalControl;
import tlc2.tool.EvalException;
import tlc2.tool.IActionItemList;
import tlc2.tool.IContextEnumerator;
import tlc2.tool.INextStateFunctor;
import tlc2.tool.IStateFunctor;
import tlc2.tool.ITool;
import tlc2.tool.PossibleAction;
import tlc2.tool.Specs;
import tlc2.tool.StateVec;
import tlc2.tool.TLCState;
import tlc2.tool.TLCStateFun;
import tlc2.tool.TLCStateInfo;
import tlc2.tool.TLCStateMut;
import tlc2.tool.TLCStateMutExt;
import tlc2.tool.ToolGlobals;
import tlc2.tool.coverage.CostModel;
import tlc2.util.Context;
import tlc2.util.ExpectInlined;
import tlc2.util.IdThread;
import tlc2.util.RandomGenerator;
import tlc2.util.Vect;
import tlc2.value.IFcnLambdaValue;
import tlc2.value.IMVPerm;
import tlc2.value.IValue;
import tlc2.value.ValueConstants;
import tlc2.value.Values;
import tlc2.value.impl.Among;
import tlc2.value.impl.BoolValue;
import tlc2.value.impl.Enumerable;
import tlc2.value.impl.Enumerable.Ordering;
import tlc2.value.impl.FcnLambdaValue;
import tlc2.value.impl.FcnParams;
import tlc2.value.impl.FcnRcdValue;
import tlc2.value.impl.FunctionValue;
import tlc2.value.impl.IntValue;
import tlc2.value.impl.Itself; // sTLA+
import tlc2.value.impl.LazyValue;
import tlc2.value.impl.MVPerm;
import tlc2.value.impl.MVPerms;
import tlc2.value.impl.ModelValue;
import tlc2.value.impl.OpLambdaValue;
import tlc2.value.impl.OpValue;
import tlc2.value.impl.RecordValue;
import tlc2.value.impl.Reducible;
import tlc2.value.impl.SetCapValue;
import tlc2.value.impl.SetCupValue;
import tlc2.value.impl.SetDiffValue;
import tlc2.value.impl.SetEnumValue;
import tlc2.value.impl.SetOfFcnsValue;
import tlc2.value.impl.SetOfRcdsValue;
import tlc2.value.impl.SetOfTuplesValue;
import tlc2.value.impl.SetPredValue;
import tlc2.value.impl.StringValue;
import tlc2.value.impl.SubsetValue;
import tlc2.value.impl.TupleValue;
import tlc2.value.impl.UnionValue;
import tlc2.value.impl.Value;
import tlc2.value.impl.ValueEnumeration;
import tlc2.value.impl.ValueExcept;
import tlc2.value.impl.ValueVec;
import util.Assert;
import util.Assert.TLCRuntimeException;
import util.FilenameToStream;
import util.TLAConstants;
import util.UniqueString;

/**
 * This class provides useful methods for tools like model checker
 * and simulator.
 *
 * It's instance serves as a spec handle
 * This is one of two places in TLC, where not all messages are retrieved from the message printer,
 * but constructed just here in the code.
 */
public abstract class Tool
    extends Spec
    implements ValueConstants, ToolGlobals, ITool
{

	
  	public static final String TLCSTATEMUTEXT_KEY = Tool.class.getName() + "." + TLCStateMutExt.class.getSimpleName();

	/*
	 * LL: It's probably a good thing that TLC doesn't implement [\cdot] because it
	 * describes the semicolon in programming languages, and it might encourage
	 * users to write actions as if they were writing pieces of a program rather
	 * than formulas. \cdot is weird for the same reason that ENABLED is, because in
	 * A \cdot B, the primed variables of A and the unprimed variables of B are
	 * actually (the same) bound variables. This means that substitution doesn't
	 * distribute over it. Semicolon of programming languages has the same problem,
	 * and it would complicate showing that one program implements another except
	 * TLA is the only formalism in which you can say that one program implements
	 * another.
	 * 
	 * Reduction in TLA (with Ernie Cohen) CONCUR'98 Concurrency Theory, David
	 * Sangiorgi and Robert de Simone editors. Lecture Notes in Computer Science,
	 * number 1466, (1998), 317-331.
	 */
	public static final String CDOT_KEY = Tool.class.getName() + ".cdot";
	
  	public static final String PROBABILISTIC_KEY = Tool.class.getName() + ".probabilistic";
    /*
	 * Prototype, do *not* activate when checking safety or liveness!!!:
	 * For simulation that is not meant as a substitute of exhaustive checking for too
	 * large models, it can be useful to generate behaviors as quickly as possible,
	 * i.e. without checking all successor states along the states of the behavior.
	 * This flag activates the code path that efficiently generate only a single 
	 * successor state during simulation.  It does not let the user parameterize
	 * the code with a particular distribution, but instead draws from the uniform
	 * distribution.  
	 * 
	 * In its current form, it only handles non-determinism expressed with opcode
	 * OPCODE_be (bounded exist), i.e. (which simply happened to be the primary
	 * expression that we encountered in the SWIM spec during this work):
	 * 
	 * VARIABLE x
	 * \E n \in S: x' = n
	 * 
	 * Activate with: -Dtlc2.tool.impl.Tool.probabilistic=true
	 */
  private static final boolean PROBABILISTIC = Boolean.getBoolean(PROBABILISTIC_KEY);

  public enum Mode {
	  Simulation, MC, MC_DEBUG, Executor;
  }
	
  public static final Value[] EmptyArgs = new Value[0];

  protected final Action[] actions;     // the list of TLA actions.
  private Vect<Action> actionVec = new Vect<>(10);
  protected final Mode toolMode;

  /**
   * Creates a new tool handle
   */
  public Tool(String specFile, String configFile) {
	  this(new File(specFile), specFile, configFile, null);
  }
  
  public Tool(String specFile, String configFile, FilenameToStream resolver) {
	  this(new File(specFile), specFile, configFile, resolver);
  }
  
  public Tool(String specFile, String configFile, FilenameToStream resolver, final Map<String, Object> params) {
	  this(new File(specFile), specFile, configFile, resolver, params);
  }

  public Tool(String specFile, String configFile, FilenameToStream resolver, Mode mode, final Map<String, Object> params) {
	  this(new File(specFile), specFile, configFile, resolver, mode, params);
  }
  
  private Tool(File specDir, String specFile, String configFile, FilenameToStream resolver)
  {
	  this(specDir.isAbsolute() ? specDir.getParent() : "", specFile, configFile, resolver, new HashMap<>());
  }
  
  private Tool(File specDir, String specFile, String configFile, FilenameToStream resolver, final Map<String, Object> params)
  {
	  this(specDir.isAbsolute() ? specDir.getParent() : "", specFile, configFile, resolver, params);
  }
  
  private Tool(File specDir, String specFile, String configFile, FilenameToStream resolver, Mode mode, final Map<String, Object> params)
  {
	  this(specDir.isAbsolute() ? specDir.getParent() : "", specFile, configFile, resolver, mode, params);
  }
  
  public Tool(String specDir, String specFile, String configFile, FilenameToStream resolver, final Map<String, Object> params)
  {
	  this(specDir, specFile, configFile, resolver, Mode.MC, params);
  }
  
  public Tool(String specDir, String specFile, String configFile, FilenameToStream resolver, Mode mode, final Map<String, Object> params)
  {
      super(specDir, specFile, configFile, resolver, mode, params);
      this.steadies = this.getSpecProcessor().steadies.isEmpty() ? null : this.getSpecProcessor().steadies; this.early = null;

      this.toolMode = mode; this.valued(); // sTLA+: to be sure. No case is known where that matters: nothing has got a value since the last time, and each call is looked at once more
      if (mode != Mode.MC_DEBUG) this.close(); else { this.settled = false; this.calm = false; } if (this.stirs != null && this.settled) this.stirs.solids(); this.stirs = null; // sTLA+: the debugger shows all names
      this.only = alone(); this.swift = this instanceof FastTool && !coverage && mode != Mode.MC_DEBUG; this.young = false; if (this.swift) Forms.ready(); // sTLA+
		// set variables to the static filed in the state
		if (mode == Mode.Simulation || mode == Mode.Executor || mode == Mode.MC_DEBUG || Boolean.getBoolean(TLCSTATEMUTEXT_KEY)) {
			assert TLCState.Empty instanceof TLCStateMutExt;
			TLCStateMutExt.setTool(this);
		} else {
			// Initialize state.
			assert TLCState.Empty instanceof TLCStateMut;
			TLCStateMut.setTool(this);
		}
      
		Action next = this.getNextStateSpec();
		if (next == null) {
			this.actions = new Action[0];
		} else {
			this.getActions(next);
			int sz = this.actionVec.size();
			this.actions = new Action[sz];
			for (int i = 0; i < sz; i++) {
				this.actions[i] = (Action) this.actionVec.elementAt(i);
			}
		}
		
		// Tag the initial predicates and next-state actions.
		final Vect<Action> initAndNext = getInitStateSpec().concat(actionVec);
		for (int i = 0; i < initAndNext.size(); i++) {
			initAndNext.elementAt(i).setId(i);
		}
  }

  /**
   * sTLA+: the names for the body of a definition. TLC puts its arguments in front of all names that there are where it is used, although a definition of a module can only see its own: each call makes the chain longer, and whoever looks for a name that is not in it goes through all of it.
   * So it gets a chain of its own. That holds if no argument is an operator, since that one looks for its names in the chain of whoever applies it, and if no constant, variable or definition has a value in the chain, as in an instance and in ENABLED.
   */
  private final Context scope(final OpDefNode d, final OpApplNode e, final Context c, final Moment m) {
    final ExprOrOpArgNode[] args = e.args();
    if (d.closed == 0 || tlc2.value.impl.Foreign.any) return this.getOpContext(d, args, c, true, m.cm, toolId);
    if (d.still && this.calm && this.once(c, m)) return args.length == 0 ? base(c) : this.call(d, e, c, m); if (c.isOpen()) return this.getOpContext(d, args, c, true, m.cm, toolId);
    final FormalParamNode[] formals = d.getParams(); Context c1 = c.shut(); for (int i = 0; i < args.length; i++) c1 = c1.cons(formals[i], this.getVal(args[i], c, true, m.cm, toolId)); return c1;
  }
  /** sTLA+: the same if everybody who can ask for an argument asks in the same states and in the same way, see `Calls`. */
  /**
   * sTLA+: whether an argument may be worked out once for all who ask for it. TLC keeps its value, but not where it works something out for the next state, as for D(x)' or for a property with the names of another module: there each one who asks gets it worked out again, and if that stands in more calls, each of these doubles it. The value is the same each time,
   * because in a definition that is `still` all of them ask in the same state. So nobody can notice it unless something prints, counts or draws. In an ENABLED of an instance it can be another value for somebody who asks in another way, see `Context.isCut`: there everything is as in TLC.
   */
  private final boolean once(final Context c, final Moment m) { return (m.s1 != null || this.hushed) && !c.isCut(); }
  /** sTLA+: what a definition sees of the names at its call: none of them, or in an instance what that has put in place of constants and variables, see `Context.seen`. */
  private static Context base(final Context c) { return c.isOpen() ? c.seen() : c.shut(); }
  private final Context call(final OpDefNode d, final OpApplNode e, final Context c, final Moment m) {
    final int[] first = Calls.first(this, d); if (this.loud) return this.loudly(d, first, e, c, m); final ExprOrOpArgNode[] args = e.args(); final FormalParamNode[] formals = d.getParams(); final boolean open = c.isOpen(); Context c1 = base(c);
    for (int i = 0; i < args.length; i++) { final int h = first[i]; Object v = null; if (h != Calls.LATER) v = this.ready(Expr.of(args[i]), this.part(args[i], c, h == Calls.LISTLESS ? m.lazy() : m), c, m); if (v == null) v = Calls.given(this, Expr.of(args[i]), c, m); c1 = open ? c1.with(formals[i], v) : c1.arg(formals[i], v); }
    return c1;
  }
  /** sTLA+: the same where somebody could notice that an argument is worked out once more. TLC does that if the value is asked for in ENABLED later: by a function that it keeps as it was written, and that has these names. So each one is there as in TLC. */
  private final Context loudly(final OpDefNode d, final int[] first, final OpApplNode e, final Context c, final Moment m) {
    final ExprOrOpArgNode[] args = e.args(); final FormalParamNode[] formals = d.getParams(); final Object[] l = new Object[args.length]; final boolean open = c.isOpen(); Context c1 = base(c); for (int i = 0; i < l.length; i++) l[i] = Calls.given(this, Expr.of(args[i]), c, m);
    for (int i = 0; i < l.length; i++) if (first[i] != Calls.LATER && l[i] instanceof LazyValue) ((LazyValue) l[i]).getValue(this, first[i] == Calls.LISTLESS ? m.lazy() : m);
    for (int i = 0; i < l.length; i++) c1 = open ? c1.with(formals[i], l[i]) : c1.arg(formals[i], l[i]); return c1;
  }
  /** sTLA+: whether the user has brought an operator in Java. */
  boolean guests;
  /** sTLA+: whether somebody could notice that there are no names around an expression: there is a TLCEval, which then keeps the value, and something that prints, counts or draws. */
  boolean bare;
  /** sTLA+: whether calls with operators as arguments can go the short way: none of these operators asks for something in another state (`Stirs.tame`), and nobody needs TLC's whole chain. */
  boolean hands;
  /** sTLA+: whether `Stirs` has looked at all definitions; and whether the constants have their values, so that what a name stands for doesn't change any more. They have no first value here, like `direct`. */
  private boolean settled; boolean calm, swift, loud; /** Whether nothing in the specification can be noticed when it is worked out once more. */ private boolean hushed; /** Whether there is only one worker, and no operator of the user's, see `alone`. */ boolean only;
  /** sTLA+: an expression of a fairness condition, see `Once`. */
  final Value once(final Once o, final OpDefNode d, final OpApplNode e, final Context c, final Moment m) {
    final Value k = o.value(m.s0); if (k != null && !Once.CHECK) return k; final int w = tlc2.output.MP.warned; final IValue[] x = Once.still(m.s0);
    final Value v = this.part(d.getBody(), this.scope(d, e, c, m), m);
    if (k != null && !Once.same(k, v, new java.util.IdentityHashMap<>(), new java.util.IdentityHashMap<>())) throw new IllegalStateException("another value was kept for " + d.getName() + ": " + k + " and not " + v); // for tests
    o.keep(x, v, w); return v;
  }
  /**
   * sTLA+: how many expressions were worked out, if there is one worker, see `stla.spec.Few`; and how many there may be until all initial states are there. For each expression only `left` goes down, until somebody has to look: the number of all of them is `sum - left`.
   * With several workers nobody counts here until `Turns` wants it, see `tells`. They may have the same tool, so `left` never gets above 0 then: each expression of each of them comes to `over`, whoever has written what in between.
   */
  private long sum, most = Long.MAX_VALUE; private int left; private boolean counts = TLCGlobals.alone();
  public final long work() { return this.sum - this.left; }
  /** sTLA+: for `Answers`: whether expressions are counted now, and here: with `tells`, each thread has its own number, and this one stands still. And counts so many for an answer that is there already, as if it had been worked out. False if somebody has to look at the number on the way. */
  final boolean counted() { return this.counts && this.most >= 0; }
  final boolean costs(final int n) { return !this.counts || n >= 0 && this.passed(n); }
  /** sTLA+: whether definitions may keep their last answers: somebody has looked at all of them. While the constants get their values, that only goes for one value to the next, see `Stirs.early`. For each single one, `SymbolNode.solid` says whether something in it can be noticed. */
  final boolean keeps() { return this.settled && this.swift && !this.guests && KEEPS; }
  static final boolean KEEPS = !"false".equals(System.getProperty("stla.answers")); Answers answers;
  public final long most() { return this.most; }
  /** `n`: how many there were until now, and `most`: after how many somebody has to stop. */
  public final void count(final long n, final long most) { this.most = most; this.left = (int) Math.max(0, Math.min(most - n, 1 << 30)); this.sum = n + this.left; }
  /** The one that has just come was one too many, or 1,073,741,824 have come. `stops`: whether the evaluation can end here because there were enough of them. */
  @Apart private final void over(final boolean stops) {
    if (this.most < 0) { this.left = 0; stla.spec.Few.stop(this); return; }
    final long n = this.work(); this.count(n, this.most); if (n > this.most && stops) stla.spec.Few.stop(this);
  }
  /** sTLA+: with several workers: one of them works alone, and counts like a single one; or not any more. */
  public final void alone(final boolean on) { if (on) this.counts = true; else if (TLCGlobals.getNumWorkers() != 1 && this.most >= 0) this.counts = false; }
  /** sTLA+: with several workers, after an error of one of them: each thread counts what it works out (`stla.spec.Few.stop`), see `stla.spec.Turns`. */
  public final void tells(final boolean on) { if (on == this.counts) return; this.count(0, on ? -1 : Long.MAX_VALUE); this.counts = on; }
  /** sTLA+: the value of `e`, whose operator is `v`. */
  private final Value java(final OpValue v, final OpApplNode e, final Context c, final TLCState s0, final TLCState s1, final int control, final CostModel cm) {
    final SymbolNode o = e.getOperator(); if (o.java != 0 && this.direct && !tlc2.value.impl.Foreign.any && !o.bound) { final Expr x = Expr.of(e); if (Forms.java(this, x)) return Operators.worked(this, x, c, new Moment(s0, s1, control, cm)); } return v.eval(this, e.getArgs(), c, s0, s1, control, cm);
  }
  /** sTLA+: one more, and so many more. */
  final void tick() { if (this.counts && --this.left < 0) this.over(true); } // in this order: several workers can have the same tool, and none of them may write into it all the time
  /**
   * sTLA+: counts `n` expressions if nobody has to look at the number for that; else nothing happens. Whoever finds out what an expression is only by looking at values that are there already asks this at the end. If the answer is no, the expression is worked out from its beginning, in TLC's way.
   */
  @Here final boolean passed(final int n) { if (!this.counts) return true; if (this.left < n) return false; this.left -= n; return true; }
  final void ticks(final int n) { if (this.counts) { if (this.left >= n) this.left -= n; else for (int i = n; i > 0; i--) this.tick(); } }
  /**
   * sTLA+: `eval` for a part of an expression. In `FastTool` without -coverage, `eval`, `evalImpl` and `evalAppl` only hand it on, and each of them is a call with nine arguments. So the evaluator calls itself, and a number or a string stands in its node.
   */
  @Here public final Value part(final SemanticNode e, final Context c, final Moment m) { return this.swift() ? this.go(Expr.of(e), c, m) : this.eval(e, c, m.s0, m.s1, m.control, m.cm); }
  /** sTLA+: whether expressions are worked out by their forms: not with -coverage, and not any more as soon as the user has a class of his own that extends a value, see `Foreign`. */
  @Here final boolean swift() { return this.swift && !tlc2.value.impl.Foreign.any; }
  /**
   * sTLA+: the same for `FastTool` without -coverage. Numbers, strings and constants stand in their nodes, and the value of a name is mostly one of the last two in the chain. `form` does the others.
   */
  @Here final Value go(final Expr e, final Context c, final Moment m) {
    final int k = e.form; if (k == Forms.NAME) { this.tick(); final Value v = c.near(e.held); return v != null ? v : this.name(e, c, m); } if (k == Forms.FIELD) return this.field(e, c, m); if (k == Forms.VALUE || k == Forms.NUMBER) return e.value; return this.form(e, c, m);
  }
  /** sTLA+: the same for the first and the second part of `e`, which knows their names if they are ones. */
  @Here final Value one(final Expr e, final Context c, final Moment m) { final Object n = e.held; return n == null ? this.go(e.one, c, m) : this.named(e.one, n, c, m); }
  @Here final Value two(final Expr e, final Context c, final Moment m) { final Object n = e.also; return n == null ? this.go(e.two, c, m) : this.named(e.two, n, c, m); }
  /** sTLA+: the value of the name `n`, whose node is `e`. It counts before anybody has its value: so no method has to tell the collector about that. */
  @Here private final Value named(final Expr e, final Object n, final Context c, final Moment m) { this.tick(); final Value v = c.near(n); return v != null ? v : this.name(e, c, m); }
  /** sTLA+: the value of an expression that only has to be looked up, see `Forms.straight`; null if something isn't there, or isn't what it has to be. Then nothing has happened. */
  @Jump private final Value there(final Expr p, final Context c) { switch (p.way) { case Forms.SIMPLE: return this.simple(p, c); case Forms.ENTRY: return this.entry(p, c); case Forms.ENTRY2: return this.entry2(p, c); case Forms.PART: return this.partOf(p, c); default: return null; } }
  /** sTLA+: the same for the first and the second part of `e`. If they are names, `e` knows which, and then nobody has to look at the part itself: it lies somewhere else in the memory. */
  @Here private final Value there1(final Expr e, final Context c) { final Object n = e.held; return n != null ? c.near(n) : this.there(e.one, c); }
  @Here private final Value there2(final Expr e, final Context c) { final Object n = e.also; return n != null ? c.near(n) : this.there(e.two, c); }
  @Here final Value simple1(final Expr e, final Context c) { final Object n = e.held; return n != null ? c.near(n) : this.simple(e.one, c); }
  @Here final Value simple2(final Expr e, final Context c) { final Object n = e.also; return n != null ? c.near(n) : this.simple(e.two, c); }
  @Here final Value simple(final Expr p, final Context c) { final int k = p.form; return k == Forms.NAME || k == Forms.AT ? c.near(p.held) : k == Forms.FIELD ? this.path(p, c) : k >= Forms.VALUE && k <= Forms.CONSTANT || k == Forms.FIRM ? p.value : null; } // 0 if a context has got the name of a constant since then: its value doesn't count any more
  /** a.b for a name a: all that this needs stands in the node itself. And a.b.c, a.b.c.d, and the same for f[x].b.c. */
  @Jump private final Value path(final Expr e, final Context c) { final Object n = e.also; if (n != null) return this.field(e, c.near(n)); final Forms.Path p = (Forms.Path) e.known; return p == null ? null : this.fields(p, c.near(p.name)); }
  /** A function of its own, so that `there` only jumps: everybody who looks at a name goes through it. In 1.56.0 Clang had built this one into it. */
  @Apart private final Value partOf(final Expr e, final Context c) { final Forms.Path p = (Forms.Path) e.known; return p == null ? null : this.fields(p, p.base.way == Forms.ENTRY ? this.entry(p.base, c) : this.entry2(p.base, c)); }
  /** Whether the nodes write down where a field was in the last record, and whether a record that isn't sorted can be read without a lock. With an operator of the user's nobody does: it can give a record that has a field twice, and TLC takes the first one. That is known before anything is worked out, so nobody asks for it at each r.f, see `Expr.NOWHERE`. */
  private static boolean alone() { return TLCGlobals.alone() && !tlc2.value.impl.Claims.brings; }
  private final Value field(final Expr e, final Value v) {
    if (!(v instanceof RecordValue)) return null; final RecordValue r = (RecordValue) v; if (!this.only && !r.stays()) return null; final int had = e.place, k = r.place(e.field, had); if (k < 0) return null; if (k != had && (this.only || had == 0)) e.place = k; return r.values[k];
  }
  private final Value fields(final Forms.Path p, final Value from) {
    if (!(from instanceof RecordValue)) return null; final RecordValue r = (RecordValue) from; if (!this.only && !r.stays()) return null; int had = p.k1, k = r.place(p.f1, had); if (k < 0) return null; if (k != had && (this.only || had == 0)) p.k1 = k; final Value v = r.values[k];
    final int n = p.length; if (n == 1) return v; if (!(v instanceof RecordValue)) return null; final RecordValue s = (RecordValue) v; if (!this.only && !s.stays()) return null; had = p.k2; k = s.place(p.f2, had); if (k < 0) return null; if (k != had && (this.only || had == 0)) p.k2 = k; final Value w = s.values[k];
    if (n == 2) return w; if (!(w instanceof RecordValue)) return null; final RecordValue t = (RecordValue) w; if (!this.only && !t.stays()) return null; had = p.k3; k = t.place(p.f3, had); if (k < 0) return null; if (k != had && (this.only || had == 0)) p.k3 = k; return t.values[k];
  }
  /** f[x], and f[x][y]. */
  @Jump private final Value entry(final Expr e, final Context c) {
    final Value f = this.simple1(e, c); if (f == null) return null; Value x = e.value; if (x == null) { if (e.also != null) x = c.near(e.also); else if (e.two.way == Forms.SUM) { final long i = Operators.sum(this, e.two, c); return i == Operators.NONE ? null : Operators.entry(f, (int) i); } else x = this.simple(e.two, c); }
    if (x instanceof IntValue) { final Value v = Operators.entry(f, ((IntValue) x).val); if (v != null) return v; } return x == null ? null : Operators.listed(f, x);
  }
  @Jump private final Value entry2(final Expr e, final Context c) { final Value f = this.entry(e.one, c); if (f == null) return null; final long i = this.index2(e, c); return i == Operators.NONE ? null : Operators.entry(f, (int) i); }
  /** The number that comes out, or `NONE`: for x in f[x], which is simple or a sum, and for all others. */
  @Here private final long index(final Expr p, final Context c) { if (p.form == Forms.NUMBER) return p.place; if (p.way == Forms.SUM) return Operators.sum(this, p, c); final Value v = this.simple(p, c); return v instanceof IntValue ? ((IntValue) v).val : Operators.NONE; }
  @Here private final long index2(final Expr e, final Context c) { if (e.value != null) return e.value instanceof IntValue ? e.place : Operators.NONE; final Object n = e.also; if (n == null) return this.index(e.two, c); final Value v = c.near(n); return v instanceof IntValue ? ((IntValue) v).val : Operators.NONE; }
  @Here private final long numeral1(final Expr e, final Context c) { final Object n = e.held; if (n == null) return this.numeral(e.one, c); final Value v = c.near(n); return v instanceof IntValue ? ((IntValue) v).val : Operators.NONE; }
  @Here private final long numeral2(final Expr e, final Context c) { final Object n = e.also; if (n == null) return this.numeral(e.two, c); final Value v = c.near(n); return v instanceof IntValue ? ((IntValue) v).val : Operators.NONE; }
  @Here private final long numeral(final Expr p, final Context c) { if (p.form == Forms.NUMBER) return p.place; if (p.way == Forms.SUM) return Operators.sum(this, p, c); final Value v = this.there(p, c); return v instanceof IntValue ? ((IntValue) v).val : Operators.NONE; }
  /**
   * Whether a comparison of two values that are there holds, for the forms with `Forms.TEST`: 1 or 0; -1 if one of them isn't there, or if they are of kinds that TLC compares in another way. Then nothing has happened. If it is known, these were `e.count` expressions, and nobody has counted them yet.
   */
  @Jump private final int known(final Expr e, final int k, final Context c) {
    if (e.sort == Forms.WORD && (k == Forms.SAME || k == Forms.DIFFERENT)) { final Value a = this.there1(e, c); if (!(a instanceof StringValue)) return -1; final UniqueString s = ((StringValue) a).val, t = e.field; return (s == t || s.equals(t)) == (k == Forms.SAME) ? 1 : 0; }
    if (k == Forms.ORDER) { final long x = this.numeral1(e, c), y = e.value != null ? e.place : this.numeral2(e, c); return x != Operators.NONE && y != Operators.NONE ? Operators.ordered(e.sort, (int) x, (int) y) : -1; }
    if (k == Forms.IN || k == Forms.NOTIN) { final int is = this.among(e, c); return is < 0 ? -1 : k == Forms.IN ? is : 1 - is; }
    final boolean yes = k == Forms.EQUAL || k == Forms.SAME, there = k == Forms.SAME || k == Forms.DIFFERENT; // in x = y, `value` can be there from the time when nobody had y in a context
    if (e.held == null && e.one.way == Forms.SUM || !there && e.also == null && e.two.way == Forms.SUM) { final long x = this.numeral1(e, c), y = there ? e.value instanceof IntValue ? e.place : Operators.NONE : this.numeral2(e, c); return x != Operators.NONE && y != Operators.NONE ? x == y == yes ? 1 : 0 : -1; }
    if (e.sort == Forms.NOTHING && !there) { final Value a = this.there1(e, c); if (a instanceof FcnRcdValue && (((FcnRcdValue) a).intv != null || ((FcnRcdValue) a).isNormalized())) return ((FcnRcdValue) a).values.length == 0 == yes ? 1 : 0; return a instanceof TupleValue ? ((TupleValue) a).elems.length == 0 == yes ? 1 : 0 : -1; }
    if (e.sort == Forms.EMPTY && !there) return Loops.empty(this.there1(e, c), yes);
    final Value a = this.there1(e, c), b = a == null ? null : there ? e.value : this.there2(e, c);
    if (b instanceof StringValue) { if (!(a instanceof StringValue)) return -1; final UniqueString s = ((StringValue) a).val, t = ((StringValue) b).val; return (s == t || s.equals(t)) == yes ? 1 : 0; }
    if (b instanceof IntValue) return a instanceof IntValue ? ((IntValue) a).val == ((IntValue) b).val == yes ? 1 : 0 : -1;
    if (b instanceof BoolValue) return a instanceof BoolValue ? ((BoolValue) a).val == ((BoolValue) b).val == yes ? 1 : 0 : -1;
    return b instanceof ModelValue && ((ModelValue) b).type == 0 ? (a instanceof ModelValue && ((ModelValue) a).val.equals(((ModelValue) b).val)) == yes ? 1 : 0 : a != null && a == b && Itself.whole(a) ? yes ? 1 : 0 : -1; // the very same record or sequence, in which nobody has to sort anything, see `Itself`
  }
  /** x \in {"a", "b"} and x \in DOMAIN f, if x and f are there, and x is a string, or for a sequence f a number. DOMAIN of a record is a list of its names, that of a sequence an interval, see `Loops.has`. */
  @Jump private final int among(final Expr e, final Context c) {
    final Value x = this.there1(e, c); if (x == null) return -1;
    if (e.sort == Loops.WORDS) { final Loops.Words w = (Loops.Words) e.known; if (!w.plain || !(x instanceof StringValue)) return w.models && (x instanceof RecordValue || x instanceof IntValue || x instanceof TupleValue || x instanceof FcnRcdValue || x instanceof BoolValue) ? 0 : -1; /* TLC asks each model value whether x is the same, and it says no */ final UniqueString s = ((StringValue) x).val; final Value[] l = w.values; for (int i = 0; i < l.length; i++) { final Value v = l[i]; if (v instanceof StringValue) { final UniqueString t = ((StringValue) v).val; if (t == s || t.equals(s)) return 1; } } return 0; }
    final Value f = this.there1(e.two, c); if (f instanceof RecordValue && x instanceof StringValue && (this.only || ((RecordValue) f).stays())) return ((RecordValue) f).place(((StringValue) x).val, 0) >= 0 ? 1 : 0;
    if (f instanceof TupleValue && x instanceof IntValue) { final int i = ((IntValue) x).val; return i > 0 && i <= ((TupleValue) f).elems.length ? 1 : 0; }
    if (f instanceof FcnRcdValue && x instanceof IntValue) { final tlc2.value.impl.IntervalValue d = ((FcnRcdValue) f).intv; if (d != null) { final int i = ((IntValue) x).val; return i >= d.low && i <= d.high ? 1 : 0; } return Operators.listed(f, x) != null ? 1 : -1; } return -1;
  }
  /** What `holds` says; -1 if there is no way to look it up. */
  @Here private final int tried(final Expr p, final Context c) { return p.way == 0 ? -1 : this.holds(p, c); }
  /**
   * Whether it is TRUE, for all that only has to be looked up: 1 or 0, and twice the number of expressions that TLC has counted then. Nobody has counted these yet. If it isn't known, also for what is neither TRUE nor FALSE, below 0, and for a chain it says from which part on: see `along`. A node that has to be looked at once more has no form at this moment.
   */
  @Jump private final int holds(final Expr p, final Context c) {
    final int w = p.way; if (w == Forms.CHAIN) return p.form != 0 ? this.along(p, c) : -1; final int is = this.sure(p, w, c); return is >= 0 ? is + 2 * p.count : -1;
  }
  @Here private final int sure(final Expr p, final int w, final Context c) {
    if (w == Forms.TEST) { final int k = p.form; return k != 0 && p.far < FAR ? this.known(p, k, c) : -1; } final Value v = this.there(p, c); return v instanceof BoolValue ? ((BoolValue) v).val ? 1 : 0 : -1;
  }
  /** The parts of a chain, one after the other. If one of them isn't known: -2 - (n * 32 + i) for part `i`, with `n` expressions in front of it. All of these were known, and nobody has to look at them again, see `chained`. */
  @Jump private final int along(final Expr e, final Context c) {
    final Forms.Chain h = (Forms.Chain) e.known; int i = 0, n = 0;
    do { final Expr p = h.parts[i]; final int is = this.sure(p, p.way, c); if (is < 0) return -2 - (32 * n + i); n += p.count + h.more[i]; i = is > 0 ? h.yes[i] : h.no[i]; } while (i >= 0);
    return 2 * n + (i == Forms.Chain.YES ? 1 : 0);
  }
  /** sTLA+: for `LazyValue`. */
  public final Value worked(final Expr e, final Context c, final Moment m) { return this.swift() ? this.go(e, c, m) : this.eval(e.node, c, m.s0, m.s1, m.control, m.cm); }
  /** sTLA+: whether the value of an expression with this form is TRUE or FALSE, or an error. */
  @Here private final boolean asks(final int k) { return k >= Forms.EQUAL && k <= Forms.IMPLIES; }
  /**
   * sTLA+: what `evalImpl` and `evalApplImpl` do for the most frequent expressions, by the form that the node has, see `Forms`. Everything else goes there. Each line has to do what the case there does, in the same order and with the same errors: if a value isn't of the kind that is expected, the methods at the end say what TLC says. The variables have the names that they have in TLC: if there is no value at all, Java's text names the one that has none.
   */
  @Jump final Value form(final Expr e, final Context c, final Moment m) {
    switch (e.form) { // all of these have the same arguments, so this is only a jump
      case 0: case Forms.ONCE: return this.learn(e, c, m);
      case Forms.VALUE: case Forms.NUMBER: return this.stands(e, c, m);
      case Forms.CONSTANT: return this.constant(e, c, m);
      case Forms.NAME: case Forms.VARIABLE: return this.far(e, c, m);
      case Forms.FIELD: return this.field(e, c, m);
      case Forms.CALL: return this.call(e, c, m);
      case Forms.CALL1: return this.call1(e, c, m);
      case Forms.CALL2: return this.call2(e, c, m);
      case Forms.CALL3: return this.call3(e, c, m);
      case Forms.JAVA: return Operators.value(this, e, c, m);
      case Forms.EQUAL: case Forms.UNEQUAL: case Forms.SAME: case Forms.DIFFERENT: case Forms.NOT: case Forms.IN: case Forms.NOTIN: case Forms.ORDER: case Forms.ALL: case Forms.ANY: case Forms.AND: case Forms.OR: case Forms.IMPLIES: return this.truth(e, c, m);
      case Forms.IF: return this.either(e, c, m);
      case Forms.APPLY: return this.apply(e, c, m);
      case Forms.LET: return this.lets(e, c, m);
      case Forms.LABEL: return this.label(e, c, m);
      case Forms.AT: return this.at(e, c, m);
      case Forms.TUPLE: return this.tuple(e, c, m); case Forms.FIRM: return this.firm(e, c, m);
      case Forms.SET: return this.set(e, c, m);
      case Forms.RECORD: return this.record(e, c, m);
      case Forms.CASE: return this.cases(e, c, m);
      case Forms.EXCEPT: return this.except(e, c, m);
      case Forms.DOMAIN: return this.domain(e, c, m);
      case Forms.EACH: return Loops.each(this, e, c, m);
      case Forms.COPY: return this.copy(e, c, m);
      case Forms.OPERATOR: return this.operator(e, c, m); case Forms.HANDS: return this.hands(e, c, m); case Forms.METHOD: return this.method(e, c, m); case Forms.TABLE: return this.table(e, c, m);
      case Forms.FUNCTION: return Loops.function(this, e, c, m); case Forms.SETS: return Loops.sets(this, e, c, m); case Forms.CHOOSE: return Loops.choose(this, e, c, m);
      default: return this.other(e, c, m);
    }
  }
  /** sTLA+: a long row of functions. `Merge` reads an option when it begins, so whoever calls it first asks whether it has begun. That is a call, and with it `form` would need a frame for every expression there is: so it stands here. */
  @Apart private final Value table(final Expr e, final Context c, final Moment m) { return Merge.of(this, e, c, m); }
  @Apart private final void look(final Expr e) { Forms.look(this, e); }
  /** sTLA+: nobody has looked at this node yet. `Operators` also works while the constants get their values, and then nobody may count on them. */
  @Apart private final Value learn(final Expr e, final Context c, final Moment m) { if (!this.swift()) return this.eval(e.node, c, m.s0, m.s1, m.control, m.cm); if (e.form == 0 && Forms.first(e)) return this.fresh(e, c, m); Forms.look(this, e); return this.form(e, c, m); }
  /** sTLA+: somebody comes here for the first time. The value of a piece of plain data comes from its text, see `Pieces`. */
  @Apart private final Value fresh(final Expr e, final Context c, final Moment m) {
    if (!(e.node instanceof OpApplNode) || ((OpApplNode) e.node).plain() == null) return this.other(e, c, m); final OpApplNode a = (OpApplNode) e.node; this.tick(); final Value v = Pieces.value(this, a, m.cm); if (v != null) return v; a.getArgs(); return this.applied(a, c, m);
  }
  @Jump private final Value stands(final Expr e, final Context c, final Moment m) { return e.value; }
  @Jump private final Value constant(final Expr e, final Context c, final Moment m) { this.tick(); return e.value; }
  @Jump private final Value firm(final Expr e, final Context c, final Moment m) { this.ticks(e.count); return e.value; }
  @Jump private final Value far(final Expr e, final Context c, final Moment m) { this.tick(); return this.name(e, c, m); }
  @Jump private final Value at(final Expr e, final Context c, final Moment m) { final Value v = c.near(EXCEPT_AT); return v != null ? v : (Value) c.lookup(EXCEPT_AT); }
  /** sTLA+: whoever jumps here has seen one of these forms. By now it can be another one, or 0: `SymbolNode.bind` makes nodes new. Then it begins once more. */
  @Jump private final Value truth(final Expr e, final Context c, final Moment m) { final int k = e.form; return !this.asks(k) ? this.form(e, c, m) : this.test(e, k, c, m) ? BoolValue.ValTrue : BoolValue.ValFalse; }
  /** sTLA+: the call of a small definition, whose body stands here with the arguments in it, see `Small`. */
  @Apart private final Value copy(final Expr e, final Context c, final Moment m) { this.tick(); return this.go(e.one, c, m); }
  @Apart private final Value other(final Expr e, final Context c, final Moment m) { return e.node instanceof OpApplNode ? this.appl((OpApplNode) e.node, c, m) : this.evalImpl(e.node, c, m.s0, m.s1, m.control, m.cm); }
  @Apart private final Value label(final Expr e, final Context c, final Moment m) { return this.go(e.one, c, m); }
  /** sTLA+: IF. It has a frame, and so does every other one of these that goes on with `go` or `form`: then `form` itself needs none, although an expression can stand in itself as deep as it wants. */
  @Apart private final Value either(final Expr e, final Context c, final Moment m) {
    final Expr p = e.one; final int r = this.tried(p, c); if (r >= 0 && this.passed(1 + (r >> 1))) return this.go((r & 1) != 0 ? e.two : e.three, c, m);
    this.tick(); final int k = p.form; boolean b;
    if (this.asks(k)) b = this.rest(p, k, r, c, m); else { final Value bval = this.go(p, c, m); if (!(bval instanceof BoolValue)) this.condition(e, bval, c); b = ((BoolValue) bval).val; }
    return this.go(b ? e.two : e.three, c, m);
  }
  /**
   * sTLA+: [f EXCEPT ![a].b = x, ...]. TLC makes a new value for each part, with everything that is in the one before, and nobody but the next part sees it. Here a record or a sequence is copied once, and the parts with one field or one place write into that copy: `mine` is its list.
   * A record is only copied when the first new value is there: whatever that compares can sort the record, and then the copy is sorted, too. With several workers another one could be moving its fields now, so nobody may do that any more.
   */
  @Apart private final Value except(final Expr e, final Context c, final Moment m) {
    this.tick(); final Forms.Updates u = (Forms.Updates) e.known; Value result = this.go(e.one, c, m); Value[] mine = null;
    for (int i = 0; i < u.to.length; i++) {
      final Expr[] cmpts = u.paths[i]; final UniqueString f = u.fields[i];
      if (f != null && result instanceof RecordValue && (this.only || ((RecordValue) result).stays() || mine == ((RecordValue) result).values)) {
        final RecordValue q = (RecordValue) result; int k = q.place(f, u.places[i]);
        if (k >= 0 && q.values[k] != null) { // a null is no field for TLC: it warns, and changes nothing
          final Value x = this.go(u.to[i], c.with(EXCEPT_AT, q.values[k]), m);
          if (mine != q.values) { k = q.place(f, k); if (this.only) u.places[i] = k; mine = q.values.clone(); result = q.with(mine); }
          mine[k] = x; continue;
        }
      }
      final Value[] lhs = new Value[cmpts.length]; for (int j = 0; j < lhs.length; j++) lhs[j] = this.go(cmpts[j], c, m);
      if (lhs.length == 1 && result instanceof TupleValue && lhs[0] instanceof IntValue) {
        final TupleValue q = (TupleValue) result; final int k = ((IntValue) lhs[0]).val - 1;
        if (k >= 0 && k < q.elems.length && q.elems[k] != null) { if (mine != q.elems) { mine = q.elems.clone(); result = new TupleValue(mine); } final Value x = this.go(u.to[i], c.with(EXCEPT_AT, mine[k]), m); mine[k] = x; continue; }
      }
      final Value atVal = result.select(lhs);
      if (atVal == null) MP.printWarning(EC.TLC_EXCEPT_APPLIED_TO_UNKNOWN_FIELD, new String[] {Small.part((OpApplNode) e.node, 0).toString()});
      else { result = (Value) result.takeExcept(new ValueExcept(lhs, this.go(u.to[i], c.with(EXCEPT_AT, atVal), m))); mine = null; }
    }
    return result;
  }
  @Apart private final Value domain(final Expr e, final Context c, final Moment m) { this.tick(); final Value arg = this.one(e, c, m); if (!(arg instanceof FunctionValue)) Assert.fail("Attempted to apply the operator DOMAIN to a non-function\n(" + arg.getKindString() + ")\n" + e, e.node, c); return ((FunctionValue) arg).getDomain(); }
  @Apart private final Value tuple(final Expr e, final Context c, final Moment m) { this.tick(); return new TupleValue(this.all(e, c, m), m.cm); }
  @Apart private final Value set(final Expr e, final Context c, final Moment m) { this.tick(); return new SetEnumValue(new ValueVec(this.all(e, c, m)), false, m.cm); }
  /** sTLA+: a record (`sort`: see `Names`). Its values are worked out in the order of the text, as in TLC, and each one comes where its name stands in TLC's order. Without that it gets a list of names of its own, because TLC sorts it where it is. */
  @Apart private final Value record(final Expr e, final Context c, final Moment m) {
    this.tick(); if (e.sort != 0) return this.written(e, c, m); final Value[] v = this.all(e, c, m); final UniqueString[] n = (UniqueString[]) e.held; final UniqueString[] names = new UniqueString[n.length]; System.arraycopy(n, 0, names, 0, names.length); return new RecordValue(names, v, false, m.cm);
  }
  @Here private final Value written(final Expr e, final Context c, final Moment m) {
    final tlc2.value.impl.Names n = (tlc2.value.impl.Names) e.held; final Expr[] l = e.all; final int[] to = n.to; final Forms.Fixed f = (Forms.Fixed) e.known; final Value[] v; if (f == null) { v = new Value[l.length]; for (int i = 0; i < l.length; i++) v[to[i]] = this.go(l[i], c, m); return RecordValue.written(n, v, m.cm); }
    final Value[] w = f.values; v = w.clone(); for (int i = 0; i < l.length; i++) { final int k = to[i]; if (w[k] == null) v[k] = this.go(l[i], c, m); } return RecordValue.written(n, v, m.cm);
  }
  /** sTLA+: the values of all parts, one after the other. */
  private final Value[] all(final Expr e, final Context c, final Moment m) {
    final Expr[] l = e.all; final Forms.Fixed f = (Forms.Fixed) e.known; final Value[] v; int i = 0; if (f == null) { v = new Value[l.length]; for (; i < v.length; i++) v[i] = this.go(l[i], c, m); return v; }
    final Value[] w = f.values; v = w.clone(); for (; i < v.length; i++) if (w[i] == null) v[i] = this.go(l[i], c, m); return v;
  }
  /**
   * sTLA+: the same for the forms from `Forms.EQUAL` to `Forms.IMPLIES`, whose value is TRUE or FALSE, or else an error: whoever asks only wants to know which. So nobody makes a value of the answer and looks into it again.
   */
  @Jump final boolean test(final Expr e, final int k, final Context c, final Moment m) {
    // Whatever only has to be looked up is done here, and everything else below.
    final int r = this.tried(e, c); return r >= 0 && this.passed(r >> 1) ? (r & 1) != 0 : this.rest(e, k, r, c, m);
  }
  /** sTLA+: the same for whoever has tried it already: `r` is what `tried` has said. */
  @Here private final boolean rest(final Expr e, final int k, final int r, final Context c, final Moment m) { return e.way == Forms.CHAIN ? this.chained(e, r, c, m) : k >= Forms.AND || k == Forms.NOT ? this.linked(e, k, c, m) : this.testFar(e, k, c, m); }
  /**
   * sTLA+: a chain that isn't known as a whole. It goes on with the part that wasn't: that is worked out here, and then the next ones are looked up again, as far as possible. Each of them comes once, in TLC's order.
   */
  @Apart private final boolean chained(final Expr e, final int r, final Context c, final Moment m) {
    final Forms.Chain h = (Forms.Chain) e.known; int i = 0; if (r < -1) { final int at = -2 - r; if (this.passed(at >> 5)) i = at & 31; } // if they have to be counted one by one, it begins at the first one
    for (;;) {
      this.ticks(h.more[i]); final Expr p = h.parts[i]; final int k = p.form; final boolean b;
      if (this.asks(k)) b = p.way == Forms.CHAIN ? this.test(p, k, c, m) : this.rest(p, k, -1, c, m); else { final Value v = this.go(p, c, m); if (!(v instanceof BoolValue)) this.wrong(h.of[i], h.at[i], v, c); b = ((BoolValue) v).val; }
      i = b ? h.yes[i] : h.no[i];
      while (i >= 0) { final Expr q = h.parts[i]; final int is = this.sure(q, q.way, c); if (is < 0 || !this.passed(q.count + h.more[i])) break; i = is > 0 ? h.yes[i] : h.no[i]; }
      if (i < 0) return i == Forms.Chain.YES;
    }
  }
  /** sTLA+: part `i` of a list, of P /\ Q, P \/ Q, P => Q or of ~P is neither TRUE nor FALSE. */
  @Apart private final void wrong(final Expr e, final int i, final Value v, final Context c) {
    final int op = Calls.code(((OpApplNode) e.node).getOperator()); if (op == OPCODE_cl || op == OPCODE_dl) this.formula(Small.part((OpApplNode) e.node, i), v, op == OPCODE_cl ? "conjunction" : "disjunction", c); // the text names the part as it was written, and not what stands for it
    else if (op == OPCODE_lnot) this.not(e, v, c); else { final String s = op == OPCODE_land ? "/\\" : op == OPCODE_lor ? "\\/" : "=>"; if (i == 0) this.first(e, v, s, c); else this.second(e, v, s, c); }
  }
  /** sTLA+: P /\ Q, P \/ Q, P => Q and ~P if they are no chain: one of the two has to be worked out in any case. */
  @Apart private final boolean linked(final Expr e, final int k, final Context c, final Moment m) {
    final Expr p = e.one; final int r = this.tried(p, c); final boolean b;
    if (r >= 0 && this.passed(1 + (r >> 1))) b = (r & 1) != 0; else { this.tick(); final int k1 = p.form; if (this.asks(k1)) b = this.rest(p, k1, r, c, m); else { final Value v = this.go(p, c, m); if (!(v instanceof BoolValue)) this.wrong(e, 0, v, c); b = ((BoolValue) v).val; } }
    if (k == Forms.NOT) return !b; if (b == (k == Forms.OR)) return k != Forms.AND; // TRUE \/ Q, FALSE => Q, and FALSE /\ Q
    final Expr q = e.two; final int k2 = q.form; if (this.asks(k2)) return this.test(q, k2, c, m); final Value v = this.go(q, c, m); if (!(v instanceof BoolValue)) this.wrong(e, 1, v, c); return ((BoolValue) v).val;
  }
  /** After so many times `x = y` compares two records, sequences or the like: from then on nobody tries to look it up first. */
  private static final int FAR = 4;
  @Apart private final boolean testFar(final Expr e, final int k, final Context c, final Moment m) {
    if (e.way == Forms.TEST && (k == Forms.EQUAL || k == Forms.UNEQUAL) && e.sort == 0) { final Value a = this.there1(e, c), b = a == null ? null : this.there2(e, c); if (b != null) { if (e.far < FAR) e.far++; if (this.passed(e.count)) return Among.equal(a, b) == (k == Forms.EQUAL); } }
    this.tick();
    switch (k) {
      case Forms.EQUAL: { final Value arg1 = this.one(e, c, m), arg2 = this.two(e, c, m); return arg1 != null ? Among.equal(arg1, arg2) : arg1.equals(arg2); }
      case Forms.SAME: { final Value arg1 = this.one(e, c, m), arg2 = e.value; return arg1 instanceof IntValue && arg2 instanceof IntValue ? ((IntValue) arg1).val == e.place : arg1 != null ? Among.equal(arg1, arg2) : arg1.equals(arg2); }
      case Forms.DIFFERENT: { final Value arg1 = this.one(e, c, m), arg2 = e.value; return !(arg1 instanceof IntValue && arg2 instanceof IntValue ? ((IntValue) arg1).val == e.place : arg1 != null ? Among.equal(arg1, arg2) : arg1.equals(arg2)); }
      case Forms.ORDER: return Operators.order(this, e, e.sort, c, m);
      case Forms.UNEQUAL: { final Value arg1 = this.one(e, c, m), arg2 = this.two(e, c, m); return !(arg1 != null ? Among.equal(arg1, arg2) : arg1.equals(arg2)); }
      case Forms.ALL: { final Expr[] l = e.all; for (int i = 0; i < l.length; i++) if (!this.item(e, i, l[i], c, m)) return false; return true; }
      case Forms.ANY: { final Expr[] l = e.all; for (int i = 0; i < l.length; i++) if (this.item(e, i, l[i], c, m)) return true; return false; }
      case Forms.IN: case Forms.NOTIN: { final Value a = this.one(e, c, m); final int w = e.sort; return (w == Loops.WORDS ? Loops.among(this, e, a, c, m) : w > Loops.NONE ? Loops.has(this, e, a, c, m) : Loops.member(this.two(e, c, m), a)) == (k == Forms.IN); }
      default: throw new IllegalStateException("no comparison: " + k); // nobody comes here with another one: whoever has asked has looked at it himself
    }
  }
  /** sTLA+: whether one part of a list holds. */
  @Here private final boolean item(final Expr e, final int i, final Expr p, final Context c, final Moment m) {
    final int k = p.form; if (this.asks(k)) return this.test(p, k, c, m); final Value v = this.go(p, c, m); if (!(v instanceof BoolValue)) this.wrong(e, i, v, c); return ((BoolValue) v).val;
  }
  @Apart private final void condition(final SemanticNode p, final Value bval, final Context c, final int i) { Assert.fail("A non-boolean expression (" + bval.getKindString() + ") was used as a condition of a CASE. " + p, p, c); }
  /** sTLA+: CASE. `Loops` has a shorter way for some. */
  @Apart private final Value cases(final Expr e, final Context c, final Moment m) {
    if (e.sort != 0) return Loops.chosen(this, e, c, m); this.tick(); final Forms.Cases h = (Forms.Cases) e.known; final Expr[] l = h.when; Expr other = null;
    for (int i = 0; i < l.length; i++) {
      final Expr p = l[i]; if (p == null) { other = h.then[i]; continue; } final int r = this.tried(p, c); int is = r & 1;
      if (r < 0 || !this.passed(r >> 1)) { final int k = p.form; if (this.asks(k)) is = this.rest(p, k, r, c, m) ? 1 : 0; else { final Value bval = this.go(p, c, m); if (!(bval instanceof BoolValue)) this.condition(Small.part((OpApplNode) ((OpApplNode) e.node).getArgs()[i], 0), bval, c, i); is = ((BoolValue) bval).val ? 1 : 0; } }
      if (is > 0) return this.go(h.then[i], c, m);
    }
    if (other == null) Assert.fail("Attempted to evaluate a CASE with no conditions true.\n" + e, e.node, c); return this.go(other, c, m);
  }
  /** sTLA+: the call of a definition, see `Forms.CALL`: its body gets a chain with nothing but the arguments. Those that it asks for first are worked out before, see `Calls.first`. */
  @Apart private final Value call(final Expr e, final Context c, final Moment m) {
    final Calls.Site s = (Calls.Site) e.known; if (!this.once(c, m)) return this.appl((OpApplNode) e.node, c, m); this.tick();
    final Expr[] l = s.args; if (l.length == 0) return this.go(s.body, base(c), m); if (this.loud) return this.go(s.body, this.call(s.d, (OpApplNode) e.node, c, m), m);
    if (c.isOpen()) { final Context seen = c.seen(); Context c1 = seen; for (int i = 0; i < l.length; i++) c1 = c1.with(s.formals[i], this.argument(l[i], s.first[i], c, m)); return s.asked != 0 ? Answers.within(this, s, c1, seen, m) : this.go(s.body, c1, m); } // in an instance, the body also sees what that has put in place of constants and variables
    Context c1 = this.first(s.formals[0], l[0], s.first[0], c, m); for (int i = 1; i < l.length; i++) c1 = this.next(c1, s.formals[i], l[i], s.first[i], c, m); return this.go(s.body, c1, m);
  }
  /** sTLA+: an operator in Java, see `Forms.METHOD`: what `OpValue.eval` does. An operator that is an argument looks for its names in this chain. */
  @Apart private final Value method(final Expr e, final Context c, final Moment m) {
    this.tick(); final Expr[] l = e.all; final Value[] a = new Value[l.length]; for (int i = 0; i < a.length; i++) a[i] = this.go(l[i], c, m); return ((tlc2.value.impl.OpValue) e.value).eval(a, m.control);
  }
  /** sTLA+: the call of a definition that gets an operator, see `Forms.HANDS`: as `call`, but all names stay. The operator looks for its own ones in the chain of whoever applies it. */
  @Apart private final Value hands(final Expr e, final Context c, final Moment m) {
    if (this.loud || !this.once(c, m)) return this.appl((OpApplNode) e.node, c, m); final Calls.Site s = (Calls.Site) e.known; this.tick(); return this.go(s.body, this.with(c, s.formals, s.args, s.first, c, m), m);
  }
  private final Context with(Context c1, final FormalParamNode[] p, final Expr[] l, final int[] first, final Context c, final Moment m) {
    for (int i = 0; i < l.length; i++) c1 = c1.with(p[i], this.argument(l[i], first[i], c, m)); return c1;
  }
  /** sTLA+: F(x) for an operator F that the definition gets, see `Forms.OPERATOR`. If that is a LAMBDA or an operator of a LET, its body sees all names that there are here, as in TLC; a definition of a module only what each call of it sees. */
  @Apart private final Value operator(final Expr e, final Context c, final Moment m) {
    final Object v = c.found((SymbolNode) e.held); final Expr[] l = e.all; if (!(v instanceof OpDefNode) || this.loud || !this.once(c, m)) return this.appl((OpApplNode) e.node, c, m);
    final OpDefNode d = (OpDefNode) v; final FormalParamNode[] p = d.getParams(); if (!d.still || p.length != l.length || Calls.code(d) != 0) return this.appl((OpApplNode) e.node, c, m);
    final int[] first = Calls.first(this, d); this.tick(); return this.go(Expr.of(d.getBody()), this.with(d.closed != 0 ? base(c) : c, p, l, first, c, m), m);
  }
  /** sTLA+: the same for one, two and three arguments. */
  @Jump private final Value call1(final Expr e, final Context c, final Moment m) {
    final Calls.Site s = (Calls.Site) e.known; final Value v = this.given(s.n1, s.a1, c); if (v == null || this.careful(s, c, m) || !this.passed(s.k1)) return this.call1Far(e, c, m);
    if (s.asked != 0) return Answers.of(this, s, Context.first(s.p1, v), m); return this.go(s.body, Context.first(s.p1, v), m);
  }
  /** sTLA+: the value of an argument that only has to be looked up, also if the body asks for it later or never: that can't fail, and nobody can notice it. Else null. */
  @Here private final Value given(final Object n, final Expr a, final Context c) { return n != null ? c.near(n) : this.there(a, c); }
  /**
   * sTLA+: the value of an argument that the body asks for later, or maybe never, if that costs no more than to put it off: whatever only has to be looked up, a number or a truth value that comes out of such parts, and a sequence or a record of them. None of these can fail here, and nobody can notice when it happens: if a part isn't there, or if TLC would fail,
   * it is put off. TLC works out an argument once for all who ask for it, so it is one object here, too.
   */
  private final Value early(final Expr a, final Context c, final Moment m) {
    switch (a.way) {
      case 0: return null; case Forms.SUM: { final long n = Operators.sum(this, a, c); return n == Operators.NONE ? null : IntValue.gen((int) n); }
      case Forms.TEST: case Forms.CHAIN: { final int is = this.holds(a, c); return is < 0 ? null : (is & 1) != 0 ? BoolValue.ValTrue : BoolValue.ValFalse; }
      case Forms.ROW: { final int k = a.form; if (k != Forms.TUPLE && k != Forms.RECORD) return null; final Value v = this.row(a, k, c, m); return v == null || LazyValue.keeps(m.s1, v) ? v : null; } default: return this.there(a, c);
    }
  }
  @Apart private final Value row(final Expr a, final int k, final Context c, final Moment m) {
    final Expr[] l = a.all; final Value[] v = new Value[l.length]; final tlc2.value.impl.Names n = k == Forms.RECORD && a.sort != 0 ? (tlc2.value.impl.Names) a.held : null; for (int i = 0; i < v.length; i++) { final Value x = this.there(l[i], c); if (x == null) return null; v[n != null ? n.to[i] : i] = x; }
    return k == Forms.TUPLE ? new TupleValue(v, m.cm) : n != null ? RecordValue.written(n, v, m.cm) : new RecordValue(((UniqueString[]) a.held).clone(), v, false, m.cm);
  }
  @Apart private final Value call1Far(final Expr e, final Context c, final Moment m) {
    final Calls.Site s = (Calls.Site) e.known; if (this.careful(s, c, m)) return this.call(e, c, m); this.tick(); final Context c1 = this.first(s.p1, s.a1, s.h1, c, m); return s.asked != 0 ? Answers.of(this, s, c1, m) : this.go(s.body, c1, m);
  }
  @Jump private final Value call2(final Expr e, final Context c, final Moment m) {
    final Calls.Site s = (Calls.Site) e.known; final Value v = this.given(s.n1, s.a1, c), w = v == null ? null : this.given(s.n2, s.a2, c); if (w == null || this.careful(s, c, m) || !this.passed(s.k1 + s.k2)) return this.call2Far(e, c, m);
    if (s.asked != 0) return Answers.of(this, s, Context.first(s.p1, v).arg(s.p2, w), m); return this.go(s.body, Context.first(s.p1, v).arg(s.p2, w), m);
  }
  @Apart private final Value call2Far(final Expr e, final Context c, final Moment m) {
    final Calls.Site s = (Calls.Site) e.known; if (this.careful(s, c, m)) return this.call(e, c, m); this.tick(); final Context c1 = this.next(this.first(s.p1, s.a1, s.h1, c, m), s.p2, s.a2, s.h2, c, m); return s.asked != 0 ? Answers.of(this, s, c1, m) : this.go(s.body, c1, m);
  }
  @Jump private final Value call3(final Expr e, final Context c, final Moment m) {
    final Calls.Site s = (Calls.Site) e.known; final Value v = this.given(s.n1, s.a1, c), w = v == null ? null : this.given(s.n2, s.a2, c), x = w == null ? null : this.given(s.n3, s.a3, c);
    if (x == null || this.careful(s, c, m) || !this.passed(s.k1 + s.k2 + s.k3)) return this.call3Far(e, c, m); if (s.asked != 0) return Answers.of(this, s, Context.first(s.p1, v).arg(s.p2, w).arg(s.p3, x), m); return this.go(s.body, Context.first(s.p1, v).arg(s.p2, w).arg(s.p3, x), m);
  }
  @Apart private final Value call3Far(final Expr e, final Context c, final Moment m) {
    final Calls.Site s = (Calls.Site) e.known; if (this.careful(s, c, m)) return this.call(e, c, m); this.tick(); final Context c1 = this.next(this.first(s.p1, s.a1, s.h1, c, m), s.p2, s.a2, s.h2, c, m); final Context c2 = this.next(c1, s.p3, s.a3, s.h3, c, m); return s.asked != 0 ? Answers.of(this, s, c2, m) : this.go(s.body, c2, m);
  }
  @Here private final boolean careful(final Calls.Site s, final Context c, final Moment m) { return m.s1 == null && !this.hushed || c.isOpen() || this.loud; }
  /**
   * sTLA+: the value of an argument that is there or is asked for first anyway; null if somebody has to work it out later. What comes out of an expression is never put off itself, and no operator: only a method of a user's class could give that, and then the specification is `loud`. So nobody has to look at the value, which can lie anywhere in the memory.
   */
  @Here private final Value first(final Expr a, final int h, final Context c, final Moment m) { return h == Calls.LATER ? this.early(a, c, m) : this.go(a, c, h == Calls.NOW ? m : m.lazy()); }
  /**
   * sTLA+: what goes into the chain for an argument. Where there is no next state, TLC works it out again for each one who asks, see `LazyValue.keeps`: so a value that can still change is only for the first one who asks.
   */
  @Here private final Object argument(final Expr a, final int h, final Context c, final Moment m) { final Value v = this.first(a, h, c, m); return v == null ? Calls.given(this, a, c, m) : h == Calls.LATER || m.s1 != null ? v : this.ready(a, v, c, m); }
  @Here private final Object ready(final Expr a, final Value v, final Context c, final Moment m) { return LazyValue.keeps(m.s1, v) ? v : LazyValue.ready(a, c, m.control, m.cm, v); }
  /** The first link of a chain, and one more, for an argument of a definition. */
  @Here private final Context first(final FormalParamNode p, final Expr a, final int h, final Context c, final Moment m) { return Context.first(p, this.argument(a, h, c, m)); }
  @Here private final Context next(final Context c1, final FormalParamNode p, final Expr a, final int h, final Context c, final Moment m) { return c1.arg(p, this.argument(a, h, c, m)); }
  /** sTLA+: LET, see `Forms.LET`. */
  @Jump private final Value lets(final Expr e, final Context c, final Moment m) {
    final Calls.Names n = (Calls.Names) e.known; if (!n.simple || m.s1 == null && !this.hushed || c.isOpen() || this.loud) return this.letsFar(e, c, m);
    final Expr p = n.texts[0]; final Value v = this.there(p, c); if (v == null || !this.passed(p.count)) return this.letsFar(e, c, m); return this.go(n.body, c.with(n.names[0], v), m);
  }
  @Apart private final Value letsFar(final Expr e, final Context c, final Moment m) {
    if (!this.once(c, m)) return this.evalImplLetInKind((LetInNode) e.node, c, m); final Calls.Names n = (Calls.Names) e.known; final Expr[] l = n.texts; Context c1 = c;
    for (int i = 0; i < l.length; i++) { final int h = this.loud ? Calls.LATER : n.first[i]; c1 = c1.with(n.names[i], this.argument(l[i], h, c1, m)); }
    return this.go(n.body, c1, m);
  }
  /** sTLA+: f[x], with one argument. */
  @Jump private final Value apply(final Expr e, final Context c, final Moment m) {
    if (e.way != 0) { final Value v = e.way == Forms.ENTRY ? this.entry(e, c) : this.entry2(e, c); if (v != null && this.passed(e.count)) return v; }
    return this.applyFar(e, c, m);
  }
  @Apart private final Value applyFar(final Expr e, final Context c, final Moment m) {
    this.tick(); final Value fval = this.one(e, c, m.lazy()); final Expr x = e.two;
    if (!(fval instanceof FcnRcdValue || fval instanceof FcnLambdaValue || fval instanceof TupleValue || fval instanceof RecordValue)) Assert.fail("A non-function (" + fval.getKindString() + ") was applied" + " as a function.\n" + e, e.node, c);
    final int k = Operators.of(x); if (k != 0) { this.tick(); final int n = Operators.number(this, x, k, c, m); final Value v = Operators.entry(fval, n); return v != null ? v : ((FunctionValue) fval).apply(IntValue.gen(n), m.control); }
    final Value argVal = this.two(e, c, m); if (argVal instanceof IntValue) { final Value v = Operators.entry(fval, ((IntValue) argVal).val); if (v != null) return v; } if (argVal != null) { final Value v = Operators.listed(fval, argVal); if (v != null) return v; } return ((FunctionValue) fval).apply(argVal, m.control);
  }
  private final void condition(final Expr e, final Value bval, final Context c) { Assert.fail("A non-boolean expression (" + bval.getKindString() + ") was used as the condition of an IF.\n" + e, e.node, c); }
  private final void first(final Expr e, final Value arg1, final String op, final Context c) { Assert.fail("Attempted to evaluate an expression of form P " + op + " Q when P was\n" + arg1.getKindString() + ".\n" + e, e.node, c); }
  private final void second(final Expr e, final Value arg2, final String op, final Context c) { Assert.fail("Attempted to evaluate an expression of form P " + op + " Q when Q was\n" + arg2.getKindString() + ".\n" + e, e.node, c); }
  private final void not(final Expr e, final Value arg, final Context c) { Assert.fail("Attempted to apply the operator ~ to a non-boolean\n(" + arg.getKindString() + ")\n" + e, ((OpApplNode) e.node).getArgs()[0], c); }
  private final void formula(final SemanticNode p, final Value bval, final String what, final Context c) { Assert.fail("A non-boolean expression (" + bval.getKindString() + ") was used as a formula in a " + what + ".\n" + p, p, c); }
  /** sTLA+: a name without arguments that isn't one of the last two in the chain, or whose value somebody has to work out first; and a variable. It has been counted already. If it is something else, `applied` says what. */
  @Apart private final Value name(final Expr e, final Context c, final Moment m) {
    final Object v = Calls.found((SymbolNode) e.held, c, m);
    if (v instanceof LazyValue) { if (m.s1 != null || this.hushed && ((LazyValue) v).isCalm(m.control)) { final Value w = ((LazyValue) v).getValue(this, m); if (!this.loud && ((LazyValue) v).isCalm() && LazyValue.keeps(m.s1, w)) c.settle(e.held, v, w); return w; } } else if (v instanceof Value && !(v instanceof OpValue)) return (Value) v;
    return this.applied((OpApplNode) e.node, c, m);
  }
  /** sTLA+: r.field. The node knows the field as soon as it was there once in a record, and the name of r, if it is one. */
  @Jump private final Value field(final Expr e, final Context c, final Moment m) {
    if (e.way != 0) { final Value v = e.way == Forms.SIMPLE ? this.path(e, c) : this.partOf(e, c); if (v != null && this.passed(e.count)) return v; }
    return this.fieldFar(e, c, m);
  }
  @Apart private final Value fieldFar(final Expr e, final Context c, final Moment m) {
    this.tick(); final Value r = this.one(e, c, m), v = this.there(e, r); return v != null ? v : this.select((OpApplNode) e.node, ((OpApplNode) e.node).args(), r, c, m.control);
  }
  /** sTLA+: r.field for the value of r, if that is a record and has it; else null. */
  @Here final Value there(final Expr e, final Value r) { final UniqueString f = e.field; return r instanceof RecordValue && f != null ? ((RecordValue) r).select(f, e) : null; }
  /** r.field, when the value of r is there. */
  @Apart private final Value select(final OpApplNode expr, final ExprOrOpArgNode[] args, final Value rval, final Context c, final int control) {
            Value sval = (Value) args[1].getToolObject(toolId);
            if (rval instanceof RecordValue) {
              Value result = (Value) ((RecordValue)rval).select(sval);
              if (sval instanceof StringValue) Expr.of(expr).selects(((StringValue) sval).val); // sTLA+
              if (result == null) {
                Assert.fail("Attempted to select nonexistent field " + sval + " from the" +
                            " record\n" + Values.ppr(rval.toString()) + "\n" + expr, expr, c);
              }
              return result;
            }
            else {
              FcnRcdValue fcn = (FcnRcdValue) rval.toFcnRcd();
              if (fcn == null) {
                Assert.fail("Attempted to select field " + sval + " from a non-record" +
                            " value " + Values.ppr(rval.toString()) + "\n" + expr, expr, c);
              }
              return fcn.apply(sval, control);
            }
  }
  /** sTLA+: whether the well-known operators in Java are worked out without a call, see `Operators`. It has no first value here: `SpecProcessor` works out the constants before Java comes to the fields of this class. */
  boolean direct;
  /** sTLA+: what a definition, or the name of a theorem or an assumption, stands for. */
  static SemanticNode text(final SymbolNode d) { return d instanceof OpDefNode ? ((OpDefNode) d).getBody() : d instanceof ThmOrAssumpDefNode ? ((ThmOrAssumpDefNode) d).getBody() : null; }
  private static FormalParamNode[] params(final SymbolNode d) { return d instanceof OpDefNode ? ((OpDefNode) d).getParams() : d instanceof ThmOrAssumpDefNode ? ((ThmOrAssumpDefNode) d).getParams() : null; }
  /**
   * sTLA+: `SpecProcessor` begins with the constants. From here until the tool is ready (`young`), one definition after the other gets its value. An expression has its form in this time, too, but whoever counts on a definition that has no value yet hears of it when it gets one (`SymbolNode.valued`), and in the end all of them are looked at once more.
   */
  final void constants(final ModuleNode[] all, final tla2sany.modanalyzer.SpecObj spec) { if (this instanceof FastTool && !coverage) { this.close(all, spec); this.only = alone(); this.young = this.swift = true; } }
  /** sTLA+: while the constants get their values. It has no first value here, and neither has `swift`: `SpecProcessor` works out the constants before Java comes to the fields of this class. */
  boolean young;
  /** sTLA+: the value of a constant that a definition stands in place of, if nobody can notice that it is not worked out again. While the definitions get their values, that only holds until the next one has its value. */
  final Value steady(final SymbolNode n) { return this.steadies != null ? this.steadies.get(n) : this.early != null ? this.early.early(n) : null; }
  private final void close() { if (this.getSpecProcessor().getSpecObj() != null) this.close(this.getSpecProcessor().getSpecObj().getExternalModuleTable().getModuleNodes(), this.getSpecProcessor().getSpecObj()); }
  /** All modules, also those that are written inside of another one. */
  static ModuleNode[] modules(final ModuleNode[] all) { final java.util.LinkedHashSet<ModuleNode> l = new java.util.LinkedHashSet<>(); for (final ModuleNode m : all) with(m, l); return l.toArray(new ModuleNode[0]); }
  private static void with(final ModuleNode m, final java.util.Set<ModuleNode> l) { if (l.add(m)) for (final ModuleNode i : m.getInnerModules()) with(i, l); }
  /** sTLA+: see `Later`. */
  public final Object glance(final SymbolNode n) { return Later.glance(this, n, toolId); }
  /** sTLA+: what is known since the constants began; null afterwards. No first value: see `young`. */
  private Stirs stirs;
  /** sTLA+: another definition has its value now, or the tool is ready: whatever somebody has kept since the last one may not hold any more. */
  final void valued() { if (this.stirs != null) this.stirs.valued(); }
  /** sTLA+: while the constants get their values: whether `x` can keep the answers for this call until the next one has its value. */
  final boolean early(final Calls.Site s, final Answers x) { return this.stirs != null && this.stirs.early(s, x); }
  private final void close(final ModuleNode[] files, final tla2sany.modanalyzer.SpecObj spec) {
    final ModuleNode[] all = modules(Stirs.own(files, spec)); // nobody comes to the other ones before the search is over. While the constants get their values, that only saves time: everything is looked at once more when the tool is ready
    // On purpose, this one asks for all modules: a class of the user's can have an operator for TLC or TLCExt. No case is known where that matters for those that TLC has only brought along.
    this.hands = false; this.guests = false; for (final ModuleNode m : modules(files)) for (final OpDefNode d : m.getOpDefs()) if (QuietTool.strange(this.glance(d))) this.guests = true;
    this.settled = false; if (this instanceof FastTool && !coverage && !LazyValue.LAZYEVAL_OFF) { this.stirs = Stirs.mark(this, all, this.stirs); this.settled = this.stirs.settled; } this.calm = this.settled; this.loud = Stirs.loud(); this.hushed = this.settled && !this.stirs.heard; this.bare = this.stirs == null || this.stirs.heard && this.stirs.keeps;
    if (this instanceof FastTool && !coverage) { for (final ModuleNode m : all) for (final OpDefNode d : m.getOpDefs()) d.java = Operators.kind(d, this.glance(d)); this.direct = true; }
    // An operator in Java that a user has brought gets the chain, and can do with it what it likes.
    for (final ModuleNode m : all) for (final OpDefNode d : m.getOpDefs()) if (d.getBody() != null) { final Object v = this.glance(d); if (v instanceof tlc2.value.impl.EvaluatingValue && QuietTool.strange(v)) return; }
    // A name of a LET that is declared RECURSIVE and has no arguments finds the one of the call before in TLC's chain, also through other definitions. So what a definition gives can depend on whoever has called it, and nobody can leave names out or keep a value. Also with `-coverage`, where nobody asks `Stirs`.
    for (final ModuleNode m : all) if (SymbolNode.odd(m)) return;
    for (final ModuleNode m : all) for (final SymbolNode[] l : new SymbolNode[][] {m.getOpDefs(), m.getThmOrAssDefs()}) defs: for (final SymbolNode d : l) { if (text(d) == null || params(d) == null) continue; for (final FormalParamNode p : params(d)) if (p.getArity() > 0) continue defs; d.closed = 1; }
    this.hands = this.settled && this.stirs.tame;
  }

  // sTLA+: see `SpecProcessor.steadies`; null if there are none
  private Map<SymbolNode, Value> steadies;
  // sTLA+: whoever works out the constants now; null afterwards, and if there are none of these
  private SpecProcessor early;
  final void begins(final SpecProcessor p) { if (this instanceof FastTool) this.early = p; }

  Tool(Tool other) {
	  super(other);
	  this.steadies = this instanceof CallStackTool ? null : other.steadies;
	  this.actions = other.actions;
	  this.actionVec = other.actionVec;
	  this.toolMode = other.toolMode;
	  this.direct = this instanceof FastTool && !coverage; this.settled = other.settled; this.loud = other.loud; this.hushed = other.hushed; this.guests = other.guests; this.bare = other.bare; this.hands = other.hands; this.calm = this.direct && this.settled; this.only = alone(); this.swift = this.direct && other.toolMode != Mode.MC_DEBUG; // sTLA+
	  if (this instanceof DebugTool) this.open(); // sTLA+
  }

  /** sTLA+: the debugger shows all names of whoever has called a definition, also with `-simulate`, where the mode doesn't say that there is one. */
  private final void open() {
    if (this.getSpecProcessor().getSpecObj() == null) return;
    for (final ModuleNode m : modules(this.getSpecProcessor().getSpecObj().getExternalModuleTable().getModuleNodes())) { for (final OpDefNode d : m.getOpDefs()) { d.closed = 0; d.again(); } for (final ThmOrAssumpDefNode d : m.getThmOrAssDefs()) { d.closed = 0; d.again(); } } // whoever has found out about a call has to look again, see `Calls.Site`
  }

  @Override
  public Mode getMode() {
	  return this.toolMode;
  }
  
	/**
   * This method returns the set of all possible actions of the
   * spec, and sets the actions field of this object. In fact, we
   * could simply treat the next predicate as one "giant" action.
   * But for efficiency, we preprocess the next state predicate by
   * splitting it into a set of actions for the maximum prefix
   * of disjunction and existential quantification.
   */
  @Override
  public final Action[] getActions() {
    return this.actions;
  }

	private final void getActions(final Action next) {
		this.getActions(next.pred, next.con, next.getOpDef(), next.cm);
	}

  private final void getActions(SemanticNode next, Context con, final OpDefNode opDefNode, CostModel cm) {
    switch (next.getKind()) {
    case OpApplKind:
      {
        OpApplNode next1 = (OpApplNode)next;
        this.getActionsAppl(next1, con, opDefNode, cm);
        return;
      }
    case LetInKind:
      {
        LetInNode next1 = (LetInNode)next;
        this.getActions(next1.getBody(), con, opDefNode, cm);
        return;
      }
    case SubstInKind:
      {
        SubstInNode next1 = (SubstInNode)next;
        Subst[] substs = next1.getSubsts();
        if (substs.length == 0) {
          this.getActions(next1.getBody(), con, opDefNode, cm);
        }
        else {
          Action action = new Action(this, next1, con, opDefNode);
          this.actionVec.addElement(action);
        }
        return;
      }

      // Added by LL on 13 Nov 2009 to handle theorem and assumption names.
      case APSubstInKind:
        {
          APSubstInNode next1 = (APSubstInNode)next;
          Subst[] substs = next1.getSubsts();
          if (substs.length == 0) {
            this.getActions(next1.getBody(), con, opDefNode, cm);
          }
          else {
            Action action = new Action(this, next1, con, opDefNode);
            this.actionVec.addElement(action);
          }
          return;
        }

    /***********************************************************************
    * LabelKind class added by LL on 13 Jun 2007.                          *
    ***********************************************************************/
    case LabelKind:
      {
        LabelNode next1 = (LabelNode)next;
        this.getActions(next1.getBody(), con, opDefNode, cm);
        return;
      }
    default:
      {
        Assert.fail("The next state relation is not a boolean expression.\n" + next, next, con);
      }
    }
  }

  private final void getActionsAppl(OpApplNode next, Context con, final OpDefNode actionName, CostModel cm) {
    ExprOrOpArgNode[] args = next.getArgs();
    SymbolNode opNode = next.getOperator();
    int opcode = BuiltInOPs.getOpCode(opNode.getName());

    if (opcode == 0) {
      Object val = this.lookup(opNode, con, false);

      if (val instanceof OpDefNode) {
        OpDefNode opDef = (OpDefNode)val;
        opcode = BuiltInOPs.getOpCode(opDef.getName());
        if (opcode == 0) {
          try {
            FormalParamNode[] formals = opDef.getParams();
            int alen = args.length;
            int argLevel = 0;
            for (int i = 0; i < alen; i++) {
              argLevel = args[i].getLevel();
              if (argLevel != 0) break;
            }
            if (argLevel == 0) {
              Context con1 = con;
              for (int i = 0; i < alen; i++) {
                IValue aval = this.eval(args[i], con, TLCState.Empty, cm);
                con1 = con1.cons(formals[i], aval);
              }
              // Recurse/go deeper if none of the (formal) parameters are of state-level or
              // higher. In other words, only recurse if the params are constant level.
              this.getActions(opDef.getBody(), con1, opDef, cm);
              return;
            }
          }
          catch (Throwable e) { /*SKIP*/ }
        }
      }
      if (opcode == 0) {
        Action action = new Action(this, next, con, (OpDefNode) opNode);
        this.actionVec.addElement(action);
        return;
      }
    }

    switch (opcode) {
    case OPCODE_be:     // BoundedExists
      {
        final int cnt = this.actionVec.size();
        try {
          ContextEnumerator Enum =
            this.contexts(next, con, TLCState.Empty, TLCState.Empty, EvalControl.Clear, cm);
          if (Enum.isDone()) {
        	  // No exception and no actions created implies Enum was empty:
        	  // \E i \in {} : ...
        	  // \E i \in Nat: FALSE
        	  // ...
        	  this.actionVec.addElement(new Action(this, next, con, actionName));
        	  return;
          }
          Context econ;
          while ((econ = Enum.nextElement()) != null) {
            this.getActions(args[0], econ, actionName, cm);
          }
			assert (cnt < this.actionVec.size())
					: "AssertionError when creating Actions. This case should have been handled by Enum.isDone conditional above!";
        }
        catch (Throwable e) {
          Action action = new Action(this, next, con, actionName);
          this.actionVec.removeAll(cnt);
          this.actionVec.addElement(action);
        }
        return;
      }
    case OPCODE_dl:     // DisjList
    case OPCODE_lor:
      {
        for (int i = 0; i < args.length; i++) {
          this.getActions(args[i], con, actionName, cm);
        }
        return;
      }
    default:
      {
        // We handle all the other builtin operators here.
        Action action = new Action(this, next, con, actionName);
        this.actionVec.addElement(action);
        return;
      }
    }
  }

  /*
   * This method returns the set of possible initial states that
   * satisfies the initial state predicate. Initial state predicate
   * can be under-specified.  Too many possible initial states will
   * probably make tools like TLC useless.
   */
  @Override
  public final StateVec getInitStates() {
	  final StateVec initStates = new StateVec(0);
	  getInitStates(initStates);
	  return initStates;
  }

  @Override
  public void getInitStates(IStateFunctor functor) {
	  Vect<Action> init = this.getInitStateSpec();
	  ActionItemList acts = ActionItemListExt.Empty;
      // MAK 09/11/2018: Tail to head iteration order cause the first elem added with
      // acts.cons to be acts tail. This fixes the bug/funny behavior that the init
      // predicate Init == A /\ B /\ C /\ D was evaluated in the order A, D, C, B (A
      // doesn't get added to acts at all).
	  for (int i = (init.size() - 1); i > 0; i--) {
		  Action elem = (Action)init.elementAt(i);
		  acts = (ActionItemList) acts.cons(elem, IActionItemList.PRED);
	  }
	  if (init.size() != 0) {
		  Action elem = (Action)init.elementAt(0);
		  TLCState ps = TLCState.Empty.createEmpty();
		  if (acts.isEmpty()) {
			  acts.setAction(elem);
		  }
		  this.getInitStates(elem.pred, acts, elem.con, ps, functor, elem.cm);
	  }
  }

  /* Create the state specified by pred.  */
  @Override
  public final TLCState makeState(SemanticNode pred) {
    ActionItemList acts = ActionItemList.Empty;
    TLCState ps = TLCState.Empty.createEmpty();
    StateVec states = new StateVec(0);
    this.getInitStates(pred, acts, Context.Empty, ps, states, acts.cm);
    if (states.size() != 1) {
      Assert.fail("The predicate does not specify a unique state." + pred, pred);
    }
    TLCState state = states.elementAt(0);
    if (!this.isGoodState(state)) {
      Assert.fail("The state specified by the predicate is not complete." + pred, pred);
    }
    return state;
  }

  protected void getInitStates(SemanticNode init, ActionItemList acts,
                                   Context c, TLCState ps, IStateFunctor states, CostModel cm) {
        switch (init.getKind()) {
        case OpApplKind:
          {
            OpApplNode init1 = (OpApplNode)init;
            this.getInitStatesAppl(init1, acts, c, ps, states, cm);
            return;
          }
        case LetInKind:
          {
            LetInNode init1 = (LetInNode)init;
            this.getInitStates(init1.getBody(), acts, c, ps, states, cm);
            return;
          }
        case SubstInKind:
          {
            SubstInNode init1 = (SubstInNode)init;
            Subst[] subs = init1.getSubsts();
            Context c1 = c;
            for (int i = 0; i < subs.length; i++) {
              Subst sub = subs[i];
              c1 = c1.cons(sub.getOp(), this.getVal(sub.getExpr(), c, false, coverage ? cm.getSubst(sub) : cm, toolId));
            }
            this.getInitStates(init1.getBody(), acts, c1, ps, states, cm);
            return;
          }
        // Added by LL on 13 Nov 2009 to handle theorem and assumption names.
        case APSubstInKind:
          {
            APSubstInNode init1 = (APSubstInNode)init;
            Subst[] subs = init1.getSubsts();
            Context c1 = c;
            for (int i = 0; i < subs.length; i++) {
              Subst sub = subs[i];
              c1 = c1.cons(sub.getOp(), this.getVal(sub.getExpr(), c, false, cm, toolId));
            }
            this.getInitStates(init1.getBody(), acts, c1, ps, states, cm);
            return;
          }
        // LabelKind class added by LL on 13 Jun 2007
        case LabelKind:
          {
            LabelNode init1 = (LabelNode)init;
            this.getInitStates(init1.getBody(), acts, c, ps, states, cm);
            return;
          }
        default:
          {
            Assert.fail("The init state relation is not a boolean expression.\n" + init, init, c);
          }
        }
  }

  protected void getInitStates(ActionItemList acts, TLCState ps, IStateFunctor states, CostModel cm) {
		if (acts.isEmpty()) {
			if (coverage) {
				cm.incInvocations();
			}
			if (TLCGlobals.Coverage.isActionEnabled()) {
				cm.getRoot().incInvocations();
			}
			states.addElement(ps.copy().setAction(acts.getAction()));
			return;
		} else if (ps.allAssigned()) {
			// MAK 05/25/2018: If all values of the initial state have already been
			// assigned, there is no point in further trying to assign values. Instead, all
			// remaining statements (ActionItemList) can just be evaluated for their boolean
			// value.
			// This optimization is especially useful to check inductive invariants which
			// require TLC to generate a very large set of initial states.
			while (!acts.isEmpty()) {
				final Value bval = this.eval(acts.carPred(), acts.carContext(), ps, TLCState.Empty, EvalControl.Init, acts.cm);
				if (!(bval instanceof BoolValue)) {
					//TODO Choose more fitting error message.
					Assert.fail(EC.TLC_EXPECTED_EXPRESSION_IN_COMPUTING,
							new String[] { "initial states", "boolean", bval.toString(), acts.pred.toString() }, acts.carPred(), acts.carContext());
				}
				if (!((BoolValue) bval).val) {
					if (coverage) {
						// Increase "states found".
						cm.getRoot().incSecondary();
					}
					this.processUnsatisfied(ps, acts.carPred(), acts.carContext(), states, cm);
					return;
				}
				// Move on to the next action in the ActionItemList.
				acts = acts.cdr();
			}
			if (coverage) {
				cm.incInvocations();
				cm.getRoot().incInvocations();
			}
			states.addElement(ps.copy().setAction(acts.getAction()));
			return;
		}
		// Assert.check(act.kind > 0 || act.kind == -1);
		ActionItemList acts1 = acts.cdr();
		this.getInitStates(acts.carPred(), acts1, acts.carContext(), ps, states, acts.cm);
	  }

  protected void getInitStatesAppl(OpApplNode init, ActionItemList acts,
                                       Context c, TLCState ps, IStateFunctor states, CostModel cm) {
    if (this.work() > this.most) stla.spec.Few.stop(this); // sTLA+: the same
    if (coverage) {cm = cm.get(init);}
        ExprOrOpArgNode[] args = init.getArgs();
        int alen = args.length;
        SymbolNode opNode = init.getOperator();
        int opcode = BuiltInOPs.getOpCode(opNode.getName());

        if (opcode == 0) {
          // This is a user-defined operator with one exception: it may
          // be substed by a builtin operator. This special case occurs
          // when the lookup returns an OpDef with opcode # 0.
          Object val = this.lookup(opNode, c, ps, false);

          if (val instanceof OpDefNode) {
            OpDefNode opDef = (OpDefNode)val;
            opcode = BuiltInOPs.getOpCode(opDef.getName());
            if (opcode == 0) {
              // Context c1 = this.getOpContext(opDef, args, c, false);
              Context c1 = this.getOpContext(opDef, args, c, true, cm, toolId);
              this.getInitStates(opDef.getBody(), acts, c1, ps, states, cm);
              return;
            }
          }
          // Added 13 Nov 2009 by LL to fix Yuan's fix.
          /*********************************************************************
          * Modified on 23 October 2012 by LL to work if ThmOrAssumpDefNode    *
          * imported with parameterized instantiation.                         *
          *********************************************************************/
          if (val instanceof ThmOrAssumpDefNode) {
            ThmOrAssumpDefNode opDef = (ThmOrAssumpDefNode)val;
            opcode = BuiltInOPs.getOpCode(opDef.getName());
            Context c1 = this.getOpContext(opDef, args, c, true);
            this.getInitStates(opDef.getBody(), acts, c1, ps, states, cm);
            return;
          }

          if (val instanceof LazyValue) {
            LazyValue lv = (LazyValue)val;
            val = lv.getCachedValue(this, ps, null, EvalControl.Clear);
            if (val == null) {
              this.getInitStates(lv.expr, acts, lv.con, ps, states, cm);
              return;
            }
          }

          Object bval = val;
          if (val instanceof OpValue) {
            bval = this.java((OpValue) val, init, c, ps, TLCState.Empty, EvalControl.Init, cm); // sTLA+
          }

          if (opcode == 0)
          {
            if (!(bval instanceof BoolValue))
            {
              Assert.fail(EC.TLC_EXPECTED_EXPRESSION_IN_COMPUTING, new String[] { "initial states", "boolean",
                        bval.toString(), init.toString() }, init, c);
            }
            if (((BoolValue) bval).val)
            {
              this.getInitStates(acts, ps, states, cm);
            }
            return;
          }
        }

        switch (opcode) {
        case OPCODE_dl:     // DisjList
        case OPCODE_lor:
          {
            for (int i = 0; i < alen; i++) {
              this.getInitStates(args[i], acts, c, ps, states, cm);
            }
            return;
          }
        case OPCODE_cl:     // ConjList
        case OPCODE_land:
          {
            for (int i = alen-1; i > 0; i--) {
              acts = (ActionItemList) acts.cons(args[i], c, cm, i);
            }
            this.getInitStates(args[0], acts, c, ps, states, cm);
            return;
          }
        case OPCODE_be:     // BoundedExists
          {
            SemanticNode body = args[0];
            ContextEnumerator Enum = this.contexts(init, c, ps, TLCState.Empty, EvalControl.Init, cm);
            Context c1;
            while ((c1 = Enum.nextElement()) != null) {
              this.getInitStates(body, acts, c1, ps, states, cm);
            }
            return;
          }
        case OPCODE_bf:     // BoundedForall
          {
            SemanticNode body = args[0];
            ContextEnumerator Enum = this.contexts(init, c, ps, TLCState.Empty, EvalControl.Init, cm);
            Context c1 = Enum.nextElement();
            if (c1 == null) {
              this.getInitStates(acts, ps, states, cm);
            }
            else {
              ActionItemList acts1 = acts;
              Context c2;
              while ((c2 = Enum.nextElement()) != null) {
                acts1 = (ActionItemList) acts1.cons(body, c2, cm, IActionItemList.PRED);
              }
              this.getInitStates(body, acts1, c1, ps, states, cm);
            }
            return;
          }
        case OPCODE_ite:    // IfThenElse
          {
            Value guard = this.eval(args[0], c, ps, TLCState.Empty, EvalControl.Init, cm);
            if (!(guard instanceof BoolValue)) {
              Assert.fail("In computing initial states, a non-boolean expression (" +
                          guard.getKindString() + ") was used as the condition " +
                          "of an IF.\n" + init, init, c);
            }
            int idx = (((BoolValue)guard).val) ? 1 : 2;
            this.getInitStates(args[idx], acts, c, ps, states, cm);
            return;
          }
        case OPCODE_case:   // Case
          {
            SemanticNode other = null;
            for (int i = 0; i < alen; i++) {
              OpApplNode pair = (OpApplNode)args[i];
              ExprOrOpArgNode[] pairArgs = pair.getArgs();
              if (pairArgs[0] == null) {
                other = pairArgs[1];
              }
              else {
                Value bval = this.eval(pairArgs[0], c, ps, TLCState.Empty, EvalControl.Init, cm);
                if (!(bval instanceof BoolValue)) {
                  Assert.fail("In computing initial states, a non-boolean expression (" +
                              bval.getKindString() + ") was used as a guard condition" +
                              " of a CASE.\n" + pairArgs[1], pairArgs[1], c);
                }
                if (((BoolValue)bval).val) {
                  this.getInitStates(pairArgs[1], acts, c, ps, states, cm);
                  return;
                }
              }
            }
            if (other == null) {
              Assert.fail("In computing initial states, TLC encountered a CASE with no" +
                          " conditions true.\n" + init, init, c);
            }
            this.getInitStates(other, acts, c, ps, states, cm);
            return;
          }
        case OPCODE_fa:     // FcnApply
          {
            Value fval = this.eval(args[0], c, ps, TLCState.Empty, EvalControl.Init, cm);
            final Value bval;
            if (fval instanceof FcnLambdaValue) {
              FcnLambdaValue fcn = (FcnLambdaValue) fval;
              FcnRcdValue rcd = fcn.fcnRcd;
              if (rcd == null) {
                Value argVal = this.eval(args[1], c, ps, TLCState.Empty, EvalControl.Init, cm);
                FcnLambdaValue.ExceptMatch match = fcn.matchExcepts(argVal);
                if (match.isEmpty()) {
                  Context c1 = this.getFcnContext(fcn, args, argVal, c);
                  this.getInitStates(fcn.body, acts, c1, ps, states, cm);
                  return;
                }
                bval = this.evalLazyFcnExcept(fcn, match, args, argVal, c, ps, TLCState.Empty, EvalControl.Init, cm);
              }
              else {
                Value argVal = this.eval(args[1], c, ps, TLCState.Empty, EvalControl.Init, cm);
                bval = rcd.apply(argVal, EvalControl.Init);
              }
            }
            else if (fval instanceof FunctionValue) {
              FunctionValue fcn = (FunctionValue) fval;
              Value argVal = this.eval(args[1], c, ps, TLCState.Empty, EvalControl.Init, cm);
              bval = fcn.apply(argVal, EvalControl.Init);
            }
            else {
              Assert.fail("In computing initial states, a non-function (" +
                          fval.getKindString() + ") was applied as a function.\n" + init, init, c);
              return;
            }
            if (!(bval instanceof BoolValue))
            {
              Assert.fail(EC.TLC_EXPECTED_EXPRESSION_IN_COMPUTING2, new String[] { "initial states", "boolean",
                      init.toString() }, args[1], c);
            }
            if (((BoolValue)bval).val) {
              this.getInitStates(acts, ps, states, cm);
            }
            return;
          }
        case OPCODE_eq:
          {
            SymbolNode var = this.getVar(args[0], c, false, toolId);
            if (var == null || var.getName().getVarLoc() < 0) {
              Value bval = this.eval(init, c, ps, TLCState.Empty, EvalControl.Init, cm);
              if (!((BoolValue)bval).val) {
                return;
              }
            }
            else {
              UniqueString varName = var.getName();
              IValue lval = ps.lookup(varName);
              Value rval = this.eval(args[1], c, ps, TLCState.Empty, EvalControl.Init, cm);
              if (lval == null) {
                ps = ps.bind(varName, rval);
                this.getInitStates(acts, ps, states, cm);
                ps.unbind(varName);
                return;
              }
              else {
                if (!lval.equals(rval)) {
                  return;
                }
              }
            }
            this.getInitStates(acts, ps, states, cm);
            return;
          }
        case OPCODE_subseteq: // x' \subseteq S; code largely adapted from OPCODE_in
          {
            SymbolNode var = this.getVar(args[0], c, false, toolId);
            if (var == null || var.getName().getVarLoc() < 0) {
              Value bval = this.eval(init, c, ps, TLCState.Empty, EvalControl.Init, cm);
              if (!((BoolValue)bval).val) {
                return;
              }
            }
            else {
              UniqueString varName = var.getName();
              Value lval = (Value) ps.lookup(varName);
              Value rset = this.eval(args[1], c, ps, TLCState.Empty, EvalControl.Init, cm);
              SubsetValue rval = (SubsetValue)setSource(args[1], new SubsetValue(rset, cm));
              rval = (SubsetValue)setSource(args[1], rval);
              if (lval == null) {
                ValueEnumeration Enum = rval.elements();
                Value elem;
                while ((elem = Enum.nextElement()) != null) {
                  ps.bind(varName, elem);
                  this.getInitStates(acts, ps, states, cm);
                  ps.unbind(varName);
                }
                return;
              }
              else {
                if (!rval.member(lval)) {
                  return;
                }
              }
            }
            this.getInitStates(acts, ps, states, cm);
            return;
          }
        case OPCODE_in:
          {
            SymbolNode var = this.getVar(args[0], c, false, toolId);
            if (var == null || var.getName().getVarLoc() < 0) {
              Value bval = this.eval(init, c, ps, TLCState.Empty, EvalControl.Init, cm);
              if (!((BoolValue)bval).val) {
                return;
              }
            }
            else {
              UniqueString varName = var.getName();
              Value lval = (Value) ps.lookup(varName);
              Value rval = this.eval(args[1], c, ps, TLCState.Empty, EvalControl.Init, cm);
              if (lval == null) {
                if (!(rval instanceof Enumerable)) {
                  Assert.fail("In computing initial states, the right side of \\IN" +
                              " is not enumerable.\n" + init, init, c);
                }
                ValueEnumeration Enum = ((Enumerable)rval).elements();
                Value elem;
                while ((elem = Enum.nextElement()) != null) {
                  ps.bind(varName, elem);
                  this.getInitStates(acts, ps, states, cm);
                  ps.unbind(varName);
                }
                return;
              }
              else {
                if (!rval.member(lval)) {
                  return;
                }
              }
            }
            this.getInitStates(acts, ps, states, cm);
            return;
          }
        case OPCODE_implies:
          {
            Value lval = this.eval(args[0], c, ps, TLCState.Empty, EvalControl.Init, cm);
            if (!(lval instanceof BoolValue)) {
              Assert.fail("In computing initial states of a predicate of form" +
                          " P => Q, P was " + lval.getKindString() + "\n." + init, init, c);
            }
            if (((BoolValue)lval).val) {
              this.getInitStates(args[1], acts, c, ps, states, cm);
            }
            else {
              this.getInitStates(acts, ps, states, cm);
            }
            return;
          }
        // The following case added by LL on 13 Nov 2009 to handle subexpression names.
        case OPCODE_nop:
        {
           this.getInitStates(args[0], acts, c, ps, states, cm);
           return;
        }
        default:
          {
            // For all the other builtin operators, simply evaluate:
            Value bval = this.eval(init, c, ps, TLCState.Empty, EvalControl.Init, cm);
            if (!(bval instanceof BoolValue)) {

              Assert.fail("In computing initial states, TLC expected a boolean expression," +
                          "\nbut instead found " + bval + ".\n" + init, init, c);
            }
            if (((BoolValue)bval).val) {
              this.getInitStates(acts, ps, states, cm);
            }
            return;
          }
        }
  }
  
  /**
   * This method returns the set of next states when taking the action
   * in the given state.
   */
  @Override
  public final StateVec getNextStates(Action action, TLCState state) {
	  return getNextStates(action, action.con, state);
  }
  
  public final StateVec getNextStates(final Action action, final Context ctx, final TLCState state) {
    ActionItemList acts = ActionItemList.Empty;
    TLCState s1 = TLCState.Empty.createEmpty();
    StateVec nss = new StateVec(0);
    this.getNextStates(action, action.pred, acts, ctx, state, s1.setPredecessor(state).setAction(action), nss, action.cm);
    if (coverage) { action.cm.incInvocations(nss.size()); }
    if (PROBABILISTIC && nss.size() > 1) {System.err.println("Simulator generated more than one next state");}
    return nss;
  }
  
  @Override
  public boolean getNextStates(final INextStateFunctor functor, final TLCState state) {
	  for (int i = 0; i < actions.length; i++) {
			this.getNextStates(functor, state, actions[i]);
		}
		return false;
  }

  public boolean getNextStates(final INextStateFunctor functor, final TLCState state, final Action action) {
		this.getNextStates(action, action.pred, ActionItemList.Empty, action.con, state,
				TLCState.Empty.createEmpty().setPredecessor(state).setAction(action), functor, action.cm);
		return false;
  }
  
  protected abstract TLCState getNextStates(final Action action, SemanticNode pred, ActionItemList acts, Context c,
                                       TLCState s0, TLCState s1, INextStateFunctor nss, CostModel cm);
  
  protected final TLCState getNextStatesImpl(final Action action, SemanticNode pred, ActionItemList acts, Context c,
              TLCState s0, TLCState s1, INextStateFunctor nss, CostModel cm) {
        switch (pred.getKind()) {
        case OpApplKind:
          {
            OpApplNode pred1 = (OpApplNode)pred;
            if (coverage) {cm = cm.get(pred);}
            return this.getNextStatesAppl(action, pred1, acts, c, s0, s1, nss, cm);
          }
        case LetInKind:
          {
            LetInNode pred1 = (LetInNode)pred;
            return this.getNextStates(action, pred1.getBody(), acts, c, s0, s1, nss, cm);
          }
        case SubstInKind:
          {
            return getNextStatesImplSubstInKind(action, (SubstInNode) pred, acts, c, s0, s1, nss, cm);
          }
        // Added by LL on 13 Nov 2009 to handle theorem and assumption names.
        case APSubstInKind:
          {
            return getNextStatesImplApSubstInKind(action, (APSubstInNode) pred, acts, c, s0, s1, nss, cm);
          }
        // LabelKind class added by LL on 13 Jun 2007
        case LabelKind:
          {
            LabelNode pred1 = (LabelNode)pred;
            return this.getNextStates(action, pred1.getBody(), acts, c, s0, s1, nss, cm);
          }
        default:
          {
            Assert.fail("The next state relation is not a boolean expression.\n" + pred, pred, c);
          }
        }
    	return s1;
  }

  @ExpectInlined
  private final TLCState getNextStatesImplSubstInKind(final Action action, SubstInNode pred1, ActionItemList acts, Context c, TLCState s0, TLCState s1, INextStateFunctor nss, final CostModel cm) {
  	Subst[] subs = pred1.getSubsts();
  	int slen = subs.length;
  	Context c1 = c;
  	for (int i = 0; i < slen; i++) {
  	  Subst sub = subs[i];
  	  c1 = c1.cons(sub.getOp(), this.getVal(sub.getExpr(), c, false, coverage ? cm.getSubst(sub) : cm, toolId));
  	}
  	return this.getNextStates(action, pred1.getBody(), acts, c1, s0, s1, nss, cm);
  }
  
  @ExpectInlined
  private final TLCState getNextStatesImplApSubstInKind(final Action action, APSubstInNode pred1, ActionItemList acts, Context c, TLCState s0, TLCState s1, INextStateFunctor nss, final CostModel cm) {
  	Subst[] subs = pred1.getSubsts();
  	int slen = subs.length;
  	Context c1 = c;
  	for (int i = 0; i < slen; i++) {
  	  Subst sub = subs[i];
  	  c1 = c1.cons(sub.getOp(), this.getVal(sub.getExpr(), c, false, cm, toolId));
  	}
  	return this.getNextStates(action, pred1.getBody(), acts, c1, s0, s1, nss, cm);
  }
  
  @ExpectInlined
  private final TLCState getNextStates(final Action action, ActionItemList acts, final TLCState s0, final TLCState s1,
          final INextStateFunctor nss, CostModel cm) {
	  final TLCState copy = getNextStates0(action, acts, s0, s1, nss, cm);
	  if (coverage && copy != s1) {
		  cm.incInvocations();
	  }
	  return copy;
  }

  
  @ExpectInlined
  private final TLCState getNextStates0(final Action action, ActionItemList acts, final TLCState s0, final TLCState s1,
                                       final INextStateFunctor nss, CostModel cm) {
    if (acts.isEmpty()) {
      nss.addElement(s0, action, s1);
      return s1.copy();
    } else if (TLCGlobals.warn && s1.allAssigned()) {
		// If all variables have been assigned and warnings are turned off, Tool can
		// execute the fast-path that avoids generating known successor states, but
		// doesn't trigger a warning in cases like:
    	//  ---- MODULE F ----
    	//  VARIABLES x
    	//  Init == x = 0
    	//  Next == x' = 42 /\ UNCHANGED x \* UNCHANGED and changed!
    	//  ====
    	// => "Warning: The variable x was changed while it is specified as UNCHANGED"
    	return getNextStatesAllAssigned(action, acts, s0, s1, nss, cm);
    }

    final int kind = acts.carKind();
    SemanticNode pred = acts.carPred();
    Context c = acts.carContext();
    ActionItemList acts1 = acts.cdr();
    cm = acts.cm;
    if (kind > 0) {
      return this.getNextStates(action, pred, acts1, c, s0, s1, nss, cm);
    }
    else if (kind == -1) {
      return this.getNextStates(action, pred, acts1, c, s0, s1, nss, cm);
    }
    else if (kind == -2) {
      return this.processUnchanged(action, pred, acts1, c, s0, s1, nss, cm);
    }
    else {
      IValue v1 = this.eval(pred, c, s0, cm);
      IValue v2 = this.eval(pred, c, s1, cm);
      if (!v1.equals(v2)) {
    	  if (coverage) {
    		  return this.getNextStates(action, acts1, s0, s1, nss, cm);
    	  } else {
    		  return this.getNextStates0(action, acts1, s0, s1, nss, cm);
    	  }
      }
    }
    return s1;
  }
  
  private final TLCState getNextStatesAllAssigned(final Action action, ActionItemList acts, final TLCState s0, final TLCState s1,
		  								final INextStateFunctor nss, final CostModel cm) {
	  int kind = acts.carKind();
	  SemanticNode pred = acts.carPred();
	  Context c = acts.carContext();
      CostModel cm2 = acts.cm;
	  while (!acts.isEmpty()) {
		  if (kind > 0 || kind == -1) {
			  final Value bval = this.eval(pred, c, s0, s1, EvalControl.Clear, cm2);
			  if (!(bval instanceof BoolValue)) {
				  // TODO Choose more fitting error message.
				  Assert.fail(EC.TLC_EXPECTED_EXPRESSION_IN_COMPUTING,
						  new String[] { "next states", "boolean", bval.toString(), acts.pred.toString() }, pred, c);
			  }
			  if (!((BoolValue) bval).val) {
				  return this.processUnsatisfied(s0, action, s1, pred, c, nss, cm);
			  }
		  } else if (kind == -2) {
			  // Identical to default handling below (line 876). Ignored during this optimization.
			  return this.processUnchanged(action, pred, acts.cdr(), c, s0, s1, nss, cm2);
		  } else {
			  final IValue v1 = this.eval(pred, c, s0, cm2);
			  final IValue v2 = this.eval(pred, c, s1, cm2);
			  if (v1.equals(v2)) {
				  return s1;
			  }
		  }
		  // Move on to the next action in the ActionItemList.
		  acts = acts.cdr();
		  pred = acts.carPred();
		  c = acts.carContext();
		  kind = acts.carKind();
          cm2 = acts.cm;
	  }
	  nss.addElement(s0, action, s1);
	  return s1.copy();
  }

  @ExpectInlined
  protected TLCState processUnsatisfied(final TLCState ps, final SemanticNode pred, final Context c, IStateFunctor states, CostModel cm) {
	  return states.addUnsatisfiedState(ps, pred, c);
  }

  @ExpectInlined
  protected TLCState processUnsatisfied(final TLCState s0, final Action action, final TLCState s1,
			final SemanticNode pred, final Context c, final INextStateFunctor nss, final CostModel cm) {
	return nss.addUnsatisfiedState(s0, action, s1, pred, c);
  }
  
  /* getNextStatesAppl */

  @ExpectInlined
  protected abstract TLCState getNextStatesAppl(final Action action, OpApplNode pred, ActionItemList acts, Context c,
          TLCState s0, TLCState s1, INextStateFunctor nss, final CostModel cm);
  
  protected final TLCState getNextStatesApplImpl(final Action action, final OpApplNode pred, final ActionItemList acts, final Context c,
                                           final TLCState s0, final TLCState s1, final INextStateFunctor nss, final CostModel cm) {
        if (this.counts && --this.left < 0) this.over(false); // sTLA+
        final ExprOrOpArgNode[] args = pred.getArgs();
        final int alen = args.length;
        final SymbolNode opNode = pred.getOperator();

        int opcode = BuiltInOPs.getOpCode(opNode.getName());

        if (opcode == 0) {
          // This is a user-defined operator with one exception: it may
          // be substed by a builtin operator. This special case occurs
          // when the lookup returns an OpDef with opcode # 0.
          Object val = this.lookup(opNode, c, s0, false);

          if (val instanceof OpDefNode) {
				final OpDefNode opDef = (OpDefNode) val;
				opcode = BuiltInOPs.getOpCode(opDef.getName());
				if (opcode == 0) {
					return this.getNextStates(action, opDef.getBody(), acts, this.getOpContext(opDef, args, c, true, cm, toolId), s0, s1, nss, cm);
	            }
          }

          // Added by LL 13 Nov 2009 to fix Yuan's fix
          /*********************************************************************
           * Modified on 23 October 2012 by LL to work if ThmOrAssumpDefNode    *
           * imported with parameterized instantiation.                         *
           *********************************************************************/
          if (val instanceof ThmOrAssumpDefNode) {
            final ThmOrAssumpDefNode opDef = (ThmOrAssumpDefNode)val;
            return this.getNextStates(action, opDef.getBody(), acts, this.getOpContext(opDef, args, c, true), s0, s1, nss, cm);
          }

          if (val instanceof LazyValue) {
            final LazyValue lv = (LazyValue)val;
            val = lv.getCachedValue(this, s0, s1, EvalControl.Clear);
            if (val == null) {
              return this.getNextStates(action, lv.expr, acts, lv.con, s0, s1, nss, lv.cm);
            }
          }

          //TODO If all eval/apply in getNextStatesApplEvalAppl would be side-effect free (ie. not mutate args, c, s0,...), 
          // this call could be moved into the if(opcode==0) branch below. However, opcode!=0 will only be the case if
          // OpDefNode above has been substed with a built-in operator. In other words, a user defines an operator Op1,
          // and re-defines Op1 with a TLA+ built-in one in a TLC model (not assumed to be common). => No point in trying
          // to move this call into if(opcode==0) because this will be the case most of the time anyway.
          final Object bval = getNextStatesApplEvalAppl(pred, c, s0, s1, cm, val); // sTLA+

	      // opcode == 0 is a user-defined operator.
          if (opcode == 0)
          {
            return getNextStatesApplUsrDefOp(action, pred, acts, s0, s1, nss, cm, bval);
          }
        }

        return getNextStatesApplSwitch(action, pred, acts, c, s0, s1, nss, cm, args, alen, opcode);
  }
  
  private final Object getNextStatesApplEvalAppl(final OpApplNode pred, final Context c,
			final TLCState s0, final TLCState s1, final CostModel cm, final Object val) {
      if (val instanceof OpValue) { // EvaluatingValue sub-class of OpValue!
        return this.java((OpValue) val, pred, c, s0, s1, EvalControl.Clear, cm); // sTLA+
      }
      return val;
  }

  private final TLCState getNextStatesApplUsrDefOp(final Action action, final OpApplNode pred, final ActionItemList acts, final TLCState s0,
		final TLCState s1, final INextStateFunctor nss, final CostModel cm, final Object bval) {
	if (!(bval instanceof BoolValue))
	{
	  Assert.fail(EC.TLC_EXPECTED_EXPRESSION_IN_COMPUTING, new String[] { "next states", "boolean",
	          bval.toString(), pred.toString() }, pred);
	}
	if (((BoolValue) bval).val)
	{
	  if (coverage) {
		  return this.getNextStates(action, acts, s0, s1, nss, cm);
	  } else {
		  return this.getNextStates0(action, acts, s0, s1, nss, cm);
	  }
	}
	return s1;
  }

  private final TLCState getNextStatesApplSwitch(final Action action, final OpApplNode pred, final ActionItemList acts, final Context c, final TLCState s0,
		final TLCState s1, final INextStateFunctor nss, final CostModel cm, final ExprOrOpArgNode[] args, final int alen, final int opcode) {
	TLCState resState = s1;
	switch (opcode) {
	case OPCODE_cl:     // ConjList
	case OPCODE_land:
	  {
	    ActionItemList acts1 = acts;
	    for (int i = alen - 1; i > 0; i--) {
	      acts1 = (ActionItemList) acts1.cons(args[i], c, cm, i);
	    }
	    return this.getNextStates(action, args[0], acts1, c, s0, s1, nss, cm);
	  }
	case OPCODE_dl:     // DisjList
	case OPCODE_lor:
	  {
		if (PROBABILISTIC) {
			// probabilistic (return after a state has been generated, ordered is randomized)
			final RandomGenerator rng = TLCGlobals.simulator.getRNG();
			int index = (int) Math.floor(rng.nextDouble() * alen);
			final int p = rng.nextPrime();
		    for (int i = 0; i < alen; i++) {
			      resState = this.getNextStates(action, args[index], acts, c, s0, resState, nss, cm);
				  if (nss.hasStates()) {
						return resState;
				  }
				  index = (index + p) % alen;
			}
		} else {
		    for (int i = 0; i < alen; i++) {
		      resState = this.getNextStates(action, args[i], acts, c, s0, resState, nss, cm);
		    }
		}
	    return resState;
	  }
	case OPCODE_be:     // BoundedExists
	  {
	    SemanticNode body = args[0];
	    
	    if (PROBABILISTIC) {
		    // probabilistic (return after a state has been generated, ordered is randomized)
			final ContextEnumerator Enum = this.contexts(Ordering.RANDOMIZED, pred, c, s0, s1, EvalControl.Clear, cm);
			Context c1;
		    while ((c1 = Enum.nextElement()) != null) {
				resState = this.getNextStates(action, body, acts, c1, s0, resState, nss, cm);
				if (nss.hasStates()) {
					return resState;
				}
		    }
	    } else {
	    	// non-deterministically generate successor states (potentially many)
	    	ContextEnumerator Enum = this.contexts(pred, c, s0, s1, EvalControl.Clear, cm);
	    	Context c1;
	    	while ((c1 = Enum.nextElement()) != null) {
	    		resState = this.getNextStates(action, body, acts, c1, s0, resState, nss, cm);
	    	}
	    }

	    return resState;
	  }
	case OPCODE_bf:     // BoundedForall
	  {
	    SemanticNode body = args[0];
	    ContextEnumerator Enum = this.contexts(pred, c, s0, s1, EvalControl.Clear, cm);
	    Context c1 = Enum.nextElement();
	    if (c1 == null) {
	      resState = this.getNextStates(action, acts, s0, s1, nss, cm);
	    }
	    else {
	      ActionItemList acts1 = acts;
	      Context c2;
	      while ((c2 = Enum.nextElement()) != null) {
	        acts1 = (ActionItemList) acts1.cons(body, c2, cm, IActionItemList.PRED);
	      }
	      resState = this.getNextStates(action, body, acts1, c1, s0, s1, nss, cm);
	    }
	    return resState;
	  }
	case OPCODE_fa:     // FcnApply
	  {
	    Value fval = this.eval(args[0], c, s0, s1, EvalControl.KeepLazy, cm);
	    final Value bval;
	    if (fval instanceof FcnLambdaValue) {
	      FcnLambdaValue fcn = (FcnLambdaValue) fval;
	      FcnRcdValue rcd = fcn.fcnRcd;
	      if (rcd == null) {
	        Value argVal = this.eval(args[1], c, s0, s1, EvalControl.Clear, cm);
	        if (!(fcn.body instanceof LevelNode)
	            || Specs.getLevel((LevelNode) fcn.body, fcn.getCon(), false) < LevelNode.ActionLevel) {
	          bval = fcn.apply(argVal, EvalControl.Clear);
	        } else {
	          FcnLambdaValue.ExceptMatch match = fcn.matchExcepts(argVal);
	          if (match.isEmpty()) {
	            Context c1 = this.getFcnContext(fcn, args, argVal, c);
	            return this.getNextStates(action, fcn.body, acts, c1, s0, s1, nss, fcn.cm);
	          }
	          bval = this.evalLazyFcnExcept(fcn, match, args, argVal, c, s0, s1, EvalControl.Clear, fcn.cm);
	        }
	      }
	      else {
	        Value argVal = this.eval(args[1], c, s0, s1, EvalControl.Clear, cm);
	        bval = rcd.apply(argVal, EvalControl.Clear);
	      }
	    }
	    else if (fval instanceof FunctionValue) {
	      FunctionValue fcn = (FunctionValue) fval;
	      Value argVal = this.eval(args[1], c, s0, s1, EvalControl.Clear, cm);
	      bval = fcn.apply(argVal, EvalControl.Clear);
	    }
	    else {
	      Assert.fail("In computing next states, a non-function (" +
	                  fval.getKindString() + ") was applied as a function.\n" + pred, pred, c);
	      return resState;
	    }
	    if (!(bval instanceof BoolValue)) {
	      Assert.fail(EC.TLC_EXPECTED_EXPRESSION_IN_COMPUTING2, new String[] { "next states", "boolean",
	              pred.toString() }, args[1], c);
	    }
	    if (((BoolValue)bval).val) {
	      return this.getNextStates(action, acts, s0, s1, nss, cm);
	    }
	    return resState;
	  }
	case OPCODE_aa:     // AngleAct <A>_e
	  {
	    ActionItemList acts1 = (ActionItemList) acts.cons(args[1], c, cm, IActionItemList.CHANGED);
	    return this.getNextStates(action, args[0], acts1, c, s0, s1, nss, cm);
	  }
	case OPCODE_sa:     // [A]_e
	  {
	    /* The following two lines of code did not work, and were changed by
	     * YuanYu to mimic the way \/ works.  Change made
	     *  11 Mar 2009, with LL sitting next to him.
	     */
	      //    this.getNextStates(action, args[0], acts, c, s0, s1, nss);
	      //    return this.processUnchanged(args[1], acts, c, s0, s1, nss);
	    resState = this.getNextStates(action, args[0], acts, c, s0, resState, nss, cm);
	    return this.processUnchanged(action, args[1], acts, c, s0, resState, nss, cm);
	  }
	case OPCODE_ite:    // IfThenElse
	  {
	    Value guard = this.eval(args[0], c, s0, s1, EvalControl.Clear, cm);
	    if (!(guard instanceof BoolValue)) {
	      Assert.fail("In computing next states, a non-boolean expression (" +
	                  guard.getKindString() + ") was used as the condition of" +
	                  " an IF." + pred, pred, c);
	    }
	    if (((BoolValue)guard).val) {
	      return this.getNextStates(action, args[1], acts, c, s0, s1, nss, cm);
	    }
	    else {
	      return this.getNextStates(action, args[2], acts, c, s0, s1, nss, cm);
	    }
	  }
	case OPCODE_case:   // Case
	  {
	    SemanticNode other = null;
		if (PROBABILISTIC) {
			// See Bounded exists above!
			throw new UnsupportedOperationException(
							"Probabilistic evaluation of next-state relation not implemented for CASE yet.");
		}
	    for (int i = 0; i < alen; i++) {
	      OpApplNode pair = (OpApplNode)args[i];
	      ExprOrOpArgNode[] pairArgs = pair.getArgs();
	      if (pairArgs[0] == null) {
	        other = pairArgs[1];
	      }
	      else {
	        Value bval = this.eval(pairArgs[0], c, s0, s1, EvalControl.Clear, coverage ? cm.get(args[i]) : cm);
	        if (!(bval instanceof BoolValue)) {
	          Assert.fail("In computing next states, a non-boolean expression (" +
	                      bval.getKindString() + ") was used as a guard condition" +
	                      " of a CASE.\n" + pairArgs[1], pairArgs[1], c);
	        }
	        if (((BoolValue)bval).val) {
	          return this.getNextStates(action, pairArgs[1], acts, c, s0, s1, nss, coverage ? cm.get(args[i]) : cm);
	        }
	      }
	    }
	    if (other == null) {
	      Assert.fail("In computing next states, TLC encountered a CASE with no" +
	                  " conditions true.\n" + pred, pred, c);
	    }
	    return this.getNextStates(action, other, acts, c, s0, s1, nss, coverage ? cm.get(args[alen - 1]) : cm);
	  }
	case OPCODE_eq:
	  {
	    SymbolNode var = this.getPrimedVar(args[0], c, false);
	    // Assert.check(var.getName().getVarLoc() >= 0);
	    if (var == null) {
	      Value bval = this.eval(pred, c, s0, s1, EvalControl.Clear, cm);
	      if (!((BoolValue)bval).val) {
	        return resState;
	      }
	    }
	    else {
	      UniqueString varName = var.getName();
	      IValue lval = s1.lookup(varName);
	      Value rval = this.eval(args[1], c, s0, s1, EvalControl.Clear, cm);
	      if (lval == null) {
	        resState.bind(varName, rval);
	        resState = this.getNextStates(action, acts, s0, resState, nss, cm);
	        resState.unbind(varName);
	        return resState;
	      }
	      else if (!lval.equals(rval)) {
	        return resState;
	      }
	    }
	    return this.getNextStates(action, acts, s0, s1, nss, cm);
	  }
	case OPCODE_subseteq: // x' \subseteq S; code largely adapted from OPCODE_in
	  {
	    SymbolNode var = this.getPrimedVar(args[0], c, false);
	    if (var == null) {
	      Value bval = this.eval(pred, c, s0, s1, EvalControl.Clear, cm);
	      if (!((BoolValue)bval).val) {
	        return resState;
	      }
	    }
	    else {
	      UniqueString varName = var.getName();
	      Value lval = (Value) s1.lookup(varName);
	      Value rset = this.eval(args[1], c, s0, s1, EvalControl.Clear, cm);
	      SubsetValue rval = (SubsetValue)setSource(args[1], new SubsetValue(rset, cm));
	      if (lval == null) {
	        if (PROBABILISTIC) {
	          final ValueEnumeration Enum = rval.elements(Ordering.RANDOMIZED);
	          Value elem;
	          while ((elem = Enum.nextElement()) != null) {
	            resState.bind(varName, elem);
	            resState = this.getNextStates(action, acts, s0, resState, nss, cm);
	            resState.unbind(varName);
	            if (nss.hasStates()) {
	              return resState;
	            }
	          }
	        }

	        ValueEnumeration Enum = rval.elements();
	        Value elem;
	        while ((elem = Enum.nextElement()) != null) {
	          resState.bind(varName, elem);
	          resState = this.getNextStates(action, acts, s0, resState, nss, cm);
	          resState.unbind(varName);
	        }
	        return resState;
	      }
	      else if (!rval.member(lval)) {
	        return resState;
	      }
	    }
	    return this.getNextStates(action, acts, s0, s1, nss, cm);
	  }
	case OPCODE_in:
	  {
	    SymbolNode var = this.getPrimedVar(args[0], c, false);
	    // Assert.check(var.getName().getVarLoc() >= 0);
	    if (var == null) {
	      Value bval = this.eval(pred, c, s0, s1, EvalControl.Clear, cm);
	      if (!((BoolValue)bval).val) {
	        return resState;
	      }
	    }
	    else {
	      UniqueString varName = var.getName();
	      Value lval = (Value) s1.lookup(varName);
	      Value rval = this.eval(args[1], c, s0, s1, EvalControl.Clear, cm);
	      if (lval == null) {
	        if (!(rval instanceof Enumerable)) {
	          Assert.fail("In computing next states, the right side of \\IN" +
	                      " is not enumerable.\n" + pred, pred, c);
	        }
	        
			if (PROBABILISTIC) {
				final ValueEnumeration Enum = ((Enumerable)rval).elements(Ordering.RANDOMIZED);
				Value elem;
			    while ((elem = Enum.nextElement()) != null) {
			        resState.bind(varName, elem);
			        resState = this.getNextStates(action, acts, s0, resState, nss, cm);
			        resState.unbind(varName);
					if (nss.hasStates()) {
						return resState;
					}
			    }
			}

	        ValueEnumeration Enum = ((Enumerable)rval).elements();
	        Value elem;
	        while ((elem = Enum.nextElement()) != null) {
	          resState.bind(varName, elem);
	          resState = this.getNextStates(action, acts, s0, resState, nss, cm);
	          resState.unbind(varName);
	        }
	        return resState;
	      }
	      else if (!rval.member(lval)) {
	        return resState;
	      }
	    }
	    return this.getNextStates(action, acts, s0, s1, nss, cm);
	  }
	case OPCODE_implies:
	  {
	    Value bval = this.eval(args[0], c, s0, s1, EvalControl.Clear, cm);
	    if (!(bval instanceof BoolValue)) {
	      Assert.fail("In computing next states of a predicate of the form" +
	                  " P => Q, P was\n" + bval.getKindString() + ".\n" + pred, pred, c);
	    }
	    if (((BoolValue)bval).val) {
	      return this.getNextStates(action, args[1], acts, c, s0, s1, nss, cm);
	    }
	    else {
	      return this.getNextStates(action, acts, s0, s1, nss, cm);
	    }
	  }
	case OPCODE_unchanged:
	  {
	    return this.processUnchanged(action, args[0], acts, c, s0, s1, nss, cm);
	  }
	case OPCODE_cdot:
	  {
			if (Boolean.getBoolean(CDOT_KEY)) {
// This assertion test is insufficient to prevent the inadvertent activation of the experimental cdot feature within substitution,
// such as refinement mapping, as the context could be an ordinary context like quantification.
//				Assert.check(c.isEmpty(),
//						"The current version of TLC only supports basic action composition involving no substitution/instantiation.",
//						pred, c);
				
				// next-state relation:
				// s -(A \cdot B)-> u  <=>  s -A-> t -B-> u
				TLCState t = s0.copyWith(s1);
				
				// s -A-> t
				final StateVec iss = new StateVec(0);
				this.getNextStates(action, args[0], acts, c, s0, t, iss, cm);
				
				// t -B-> u
				int sz = iss.size();
				nss.incrementStatesGenerated(sz);
				for (int i = 0; i < sz; i++) {
					final TLCState u = s1.copy();
					t = iss.elementAt(i);

					// iss2 does not call the unsatisfied next feature 
					this.getNextStates(action, args[1], acts, c, t, u, new INextStateFunctor() {
						@Override
						public TLCState addUnsatisfiedState(final TLCState t, final Action action, final TLCState u,
								final SemanticNode pred, final Context c) {
							return nss.addUnsatisfiedState(s0, action, u.setPredecessor(s0), pred, c);
						}
						@Override
						public Object addElement(final TLCState t, final Action a, final TLCState u) {
							// s -(A \cdot B)-> u 
							return nss.addElement(s0, action, u.setPredecessor(s0));
						}}, cm);
				}
				return resState;
			} else {
				Assert.fail(
						"The current version of TLC does not support action composition.  An incomplete implementation can be enabled via the tlc2.tool.impl.Tool.cdot=true java property.",
						pred, c);
				return s1;
			}
	  }
	// The following case added by LL on 13 Nov 2009 to handle subexpression names.
	case OPCODE_nop:
	{
	    return this.getNextStates(action, args[0], acts, c, s0, s1, nss, cm);
	}
	default:
	  {
	    // We handle all the other builtin operators here.
	    Value bval = this.eval(pred, c, s0, s1, EvalControl.Clear, cm);
	    if (!(bval instanceof BoolValue)) {
	      Assert.fail(EC.TLC_EXPECTED_EXPRESSION_IN_COMPUTING, new String[] { "next states", "boolean",
	              bval.toString(), pred.toString() }, pred, c);
	    }
	    if (((BoolValue)bval).val) {
	      resState = this.getNextStates(action, acts, s0, s1, nss, cm);
	    }
	    return resState;
	  }
	}
  }
  
  /* processUnchanged */

  @ExpectInlined
  protected abstract TLCState processUnchanged(final Action action, SemanticNode expr, ActionItemList acts, Context c,
                                          TLCState s0, TLCState s1, INextStateFunctor nss, CostModel cm);
  
  protected final TLCState processUnchangedImpl(final Action action, SemanticNode expr, ActionItemList acts, Context c,
          TLCState s0, TLCState s1, INextStateFunctor nss, CostModel cm) {
    if (coverage){cm = cm.get(expr);}
        SymbolNode var = this.getVar(expr, c, false, toolId);
        TLCState resState = s1;
        if (var != null) {
            return processUnchangedImplVar(action, expr, acts, s0, s1, nss, var, cm);
        }

        if (expr instanceof OpApplNode) {
          OpApplNode expr1 = (OpApplNode)expr;
          ExprOrOpArgNode[] args = expr1.getArgs();
          int alen = args.length;
          SymbolNode opNode = expr1.getOperator();
          UniqueString opName = opNode.getName();
          int opcode = BuiltInOPs.getOpCode(opName);

          if (opcode == OPCODE_tup) {
            return processUnchangedImplTuple(action, acts, c, s0, s1, nss, args, alen, cm, coverage ? cm.get(expr1) : cm);
          }

          if (opcode == 0 && alen == 0) {
            // a 0-arity operator:
            return processUnchangedImpl0Arity(action, expr, acts, c, s0, s1, nss, cm, opNode, opName);
          }
        }

        return verifyUnchanged(action, expr, acts, c, s0, s1, nss, cm);
  }

  @ExpectInlined
  private final TLCState processUnchangedImpl0Arity(final Action action, final SemanticNode expr, final ActionItemList acts,
			final Context c, final TLCState s0, final TLCState s1, final INextStateFunctor nss, final CostModel cm,
			final SymbolNode opNode, final UniqueString opName) {
		final Object val = this.lookup(opNode, c, false);
	
		if (val instanceof OpDefNode) {
		  return this.processUnchanged(action, ((OpDefNode)val).getBody(), acts, c, s0, s1, nss, cm);
		}
		else if (val instanceof LazyValue) {
		  final LazyValue lv = (LazyValue)val;
		  return this.processUnchanged(action, lv.expr, acts, lv.con, s0, s1, nss, cm);
		}
        return verifyUnchanged(action, expr, acts, c, s0, s1, nss, cm);
  }

  /**
   * Check that <code>expr</code> is unchanged without attempting to synthesize values for variables in the
   * successor state.
   */
  private TLCState verifyUnchanged(final Action action, final SemanticNode expr, final ActionItemList acts,
                                   final Context c, final TLCState s0, final TLCState s1, final INextStateFunctor nss,
                                   final CostModel cm) {
      TLCState resState = s1;
      IValue v0 = this.eval(expr, c, s0, cm);
      IValue v1 = this.eval(expr, c, s1, TLCState.Null, EvalControl.Clear, cm);
      if (v0.equals(v1)) {
          resState = this.getNextStates(action, acts, s0, s1, nss, cm);
      }
      return resState;
  }

  @Override
  public IValue eval(SemanticNode expr, Context c, TLCState s0) {
	    return this.eval(expr, c, s0, TLCState.Empty, EvalControl.Clear, CostModel.DO_NOT_RECORD);
	  }

  @Override
  public IValue eval(SemanticNode expr, Context c) {
	    return this.eval(expr, c, TLCState.Empty);
	  }

  @Override
  public IValue eval(SemanticNode expr) {
	    return this.eval(expr, Context.Empty);
	  }

  @ExpectInlined
  private final TLCState processUnchangedImplTuple(final Action action, ActionItemList acts, Context c, TLCState s0, TLCState s1, INextStateFunctor nss,
  		ExprOrOpArgNode[] args, int alen, CostModel cm, CostModel cmNested) {
  	// a tuple:
  	if (alen != 0) {
  	  ActionItemList acts1 = acts;
  	  for (int i = alen-1; i > 0; i--) {
  	    acts1 = (ActionItemList) acts1.cons(args[i], c, cmNested, IActionItemList.UNCHANGED);
  	  }
  	  return this.processUnchanged(action, args[0], acts1, c, s0, s1, nss, cmNested);
  	}
  	return this.getNextStates(action, acts, s0, s1, nss, cm);
  }
  
  @ExpectInlined
  private final TLCState processUnchangedImplVar(final Action action, SemanticNode expr, ActionItemList acts, TLCState s0, TLCState s1, INextStateFunctor nss,
  		SymbolNode var, final CostModel cm) {
          TLCState resState = s1;
          // expr is a state variable:
          final UniqueString varName = var.getName();
          final IValue val0 = s0.lookup(varName);
          final IValue val1 = s1.lookup(varName);
          if (val1 == null) {
		  	resState.bind(varName, val0);
            if (coverage) {
            	resState = this.getNextStates(action, acts, s0, resState, nss, cm);
            } else {
            	resState = this.getNextStates0(action, acts, s0, resState, nss, cm);
            }
		  	resState.unbind(varName);
          }
          else if (val0.equals(val1)) {
              if (coverage) {
                  resState = this.getNextStates(action, acts, s0, s1, nss, cm);
              } else {
                  resState = this.getNextStates0(action, acts, s0, s1, nss, cm);
              }
          }
          else {
        	  MP.printWarning(EC.TLC_UNCHANGED_VARIABLE_CHANGED, new String[]{varName.toString(), expr.toString()});
          }
          return resState;
  }
    
  /* eval */
  public TLCState evalAlias(TLCState current, TLCState successor) {
		if ("".equals(this.config.getAlias())) {
			return current;
		}
		// see getState(..)
		IdThread.setCurrentState(current);

		try {
			final TLCState alias = eval(getAliasSpec(), Context.Empty, current, successor, EvalControl.Clear).toState();
			if (alias != null) {
				return alias;
			}
		} catch (EvalException | TLCRuntimeException e) {
			// Compare evalAlias(TLCStateInfo current, TLCState successor, Context ctxt) below.
			return new RecordValue(new RecordValue(current), RecordValue.PrintTLCState._ALIAS_EVAL_ERROR,
					new StringValue(e.getMessage())).toState();
		}
		
		return current;
  }

  	@Override
	public TLCStateInfo evalAlias(TLCStateInfo current, TLCState successor) {
		if (!hasAlias()) {
			return current;
		}
		return evalAlias(current, successor, Context.Empty);
	}

  	@Override
	public TLCStateInfo evalAlias(TLCStateInfo current, TLCState successor, Supplier<List<TLCStateInfo>> prefix) {
		return evalAlias(current, successor);
	}

  private TLCStateInfo evalAlias(TLCStateInfo current, TLCState successor, Context ctxt) {

		// see getState(..)
		IdThread.setCurrentState(current.state);

		try {
			final TLCState alias = eval(getAliasSpec(), ctxt, current.state, successor, EvalControl.Clear).toState();
			if (alias != null) {
				return new AliasTLCStateInfo(alias, current);
			}
		} catch (EvalException | TLCRuntimeException e) {
			// Attach the exception as an auxiliary variable to the TLCStateInfo, allowing
			// it to be displayed as part of the error trace.
			//
			// Previously, there was no clean way to communicate alias evaluation exceptions
			// back to the user. Throwing the exception directly was undesirable, as it could
			// prevent TLC from printing an error trace after long model-checking runs. Printing
			// the exception to stdout or stderr was also not an option, since it would interfere
			// with the Toolbox’s parsing of output and clutter the console—especially when
			// alias evaluation fails repeatedly.
			//
			// By attaching the exception to TLCStateInfo, we defer its reporting until after
			// the error trace is generated. This lets users inspect which alias evaluations
			// failed directly from the trace. The Tool itself does not need to maintain
			// additional state or group failed evaluations. While the resulting trace may look
			// somewhat unusual, this approach provides the best balance between clarity,
			// usability, and robustness.
			//
			// see https://github.com/tlaplus/tlaplus/issues/543
			return new AliasTLCStateInfo(new RecordValue((RecordValue) current.toRecordValue(),
					RecordValue.PrintTLCState._ALIAS_EVAL_ERROR, new StringValue(e.getMessage())).toState(), current);
		}
		
		return current;
  }
  
  /* Special version of eval for state expressions. */
  @Override
  public IValue eval(SemanticNode expr, Context c, TLCState s0, CostModel cm) {
    return this.eval(expr, c, s0, TLCState.Empty, EvalControl.Clear, cm);
  }
  
	  @Override
	public final IValue eval(SemanticNode expr, Context c, TLCState s0,
              TLCState s1, final int control) {
		  return eval(expr, c, s0, s1, control, CostModel.DO_NOT_RECORD);
	  }
	  
	public Value evalPure(final OpDefNode opDef, final ExprOrOpArgNode[] args, final Context c, final TLCState s0,
				final TLCState s1, final int control, final CostModel cm) {
	    final Context c1 = this.getOpContext(opDef, args, c, true, cm, toolId);
		return this.eval(opDef.getBody(), c1, s0, s1, control, cm);
	}

  /*
   * This method evaluates the expression expr in the given context,
   * current state, and partial next state.
   */
  public abstract Value eval(SemanticNode expr, Context c, TLCState s0,
                          TLCState s1, final int control, final CostModel cm);
  
  @ExpectInlined
  protected Value evalImpl(final SemanticNode expr, final Context c, final TLCState s0,
          final TLCState s1, final int control, CostModel cm) {
        switch (expr.getKind()) {
        /***********************************************************************
        * LabelKind class added by LL on 13 Jun 2007.                          *
        ***********************************************************************/
        case LabelKind:
          {
            LabelNode expr1 = (LabelNode) expr;
            return this.eval(expr1.getBody(), c, s0, s1, control, cm);
          }
        case OpApplKind:
          {
            OpApplNode expr1 = (OpApplNode)expr;
            if (coverage) {cm = cm.get(expr);}
            return this.evalAppl(expr1, c, s0, s1, control, cm);
          }
        case LetInKind:
          {
            return evalImplLetInKind((LetInNode) expr, c, new Moment(s0, s1, control, cm)); // sTLA+
          }
        case SubstInKind:
          {
            return evalImplSubstInKind((SubstInNode) expr, c, s0, s1, control, cm);
          }
        // Added by LL on 13 Nov 2009 to handle theorem and assumption names.
        case APSubstInKind:
          {
            return evalImplApSubstInKind((APSubstInNode) expr, c, s0, s1, control, cm);
          }
        case NumeralKind:
        case DecimalKind:
        case StringKind:
          {
            return (Value) expr.getToolObject(toolId);
          }
        case AtNodeKind:
          {
            return (Value)c.lookup(EXCEPT_AT);
          }
        case OpArgKind:
          {
            return evalImplOpArgKind((OpArgNode) expr, c, s0, s1, control, cm);
          }
        default:
          {
            Assert.fail("Attempted to evaluate an expression that cannot be evaluated.\n" +
                        expr, expr, c);
            return null;     // make compiler happy
          }
        }
  }

  @ExpectInlined
  private final Value evalImplLetInKind(LetInNode expr1, Context c, final Moment m) { // sTLA+: `Moment`
	OpDefNode[] letDefs = expr1.getLets();
	int letLen = letDefs.length;
	Context c1 = c;
	for (int i = 0; i < letLen; i++) {
	  OpDefNode opDef = letDefs[i];
	  if (opDef.getArity() == 0) {
	    Value rhs = new LazyValue(opDef.getBody(), c1, m.cm);
	    c1 = c1.let(opDef, rhs); // sTLA+: see `Context.isOpen`
	  }
	}
	return this.part(expr1.getBody(), c1, m);
  }

  @ExpectInlined
  private final Value evalImplSubstInKind(SubstInNode expr1, Context c, TLCState s0, TLCState s1, final int control, final CostModel cm) {
  	Subst[] subs = expr1.getSubsts();
  	int slen = subs.length;
  	Context c1 = c;
  	for (int i = 0; i < slen; i++) {
  	  Subst sub = subs[i];
  	  final Value there = this.swift() && sub.getOp().getKind() == ConstantDeclKind ? Calls.constant(this, sub.getExpr(), c) : null; // sTLA+
  	  c1 = c1.cons(sub.getOp(), there != null ? there : this.getVal(sub.getExpr(), c, true, coverage ? cm.getSubst(sub) : cm, toolId));
  	}
  	return this.eval(expr1.getBody(), c1, s0, s1, control, cm);
  }
    
  @ExpectInlined
  private final Value evalImplApSubstInKind(APSubstInNode expr1, Context c, TLCState s0, TLCState s1, final int control, final CostModel cm) {
  	Subst[] subs = expr1.getSubsts();
  	int slen = subs.length;
  	Context c1 = c;
  	for (int i = 0; i < slen; i++) {
  	  Subst sub = subs[i];
  	  final Value there = this.swift() && sub.getOp().getKind() == ConstantDeclKind ? Calls.constant(this, sub.getExpr(), c) : null; // sTLA+
  	  c1 = c1.cons(sub.getOp(), there != null ? there : this.getVal(sub.getExpr(), c, true, cm, toolId));
  	}
  	return this.eval(expr1.getBody(), c1, s0, s1, control, cm);
  }
  
  /** sTLA+: `getOpContext` for the name of a theorem: `P(Succ)!Lemma` with `P(Succ) == INSTANCE M`. An argument whose value is there already goes along as that, as for an instance, see `Calls.constant`. Without it, nobody could say with which graph the definitions of M are asked, see `Answers.Frame`. */
  private final Context named(final ThmOrAssumpDefNode d, final ExprOrOpArgNode[] args, final Context c) {
    final FormalParamNode[] formals = d.getParams(); Context c1 = c; for (int i = 0; i < args.length; i++) { final Value there = Calls.constant(this, args[i], c); c1 = c1.cons(formals[i], there != null ? there : this.getVal(args[i], c, true, toolId)); } return c1;
  }

  @ExpectInlined
  private final Value evalImplOpArgKind(OpArgNode expr1, Context c, TLCState s0, TLCState s1, final int control, final CostModel cm) {
  	SymbolNode opNode = expr1.getOp();
  	Object val = this.lookup(opNode, c, false);
  	if (val instanceof OpDefNode) {
  	  return setSource(expr1, new OpLambdaValue((OpDefNode)val, this, c, s0, s1, control, cm));
  	}
  	return (Value)val;
  }
  
  /* evalAppl */
  
  @ExpectInlined
  protected abstract Value evalAppl(final OpApplNode expr, Context c, TLCState s0,
          TLCState s1, final int control, final CostModel cm);

  protected final Value evalApplImpl(final OpApplNode expr, Context c, TLCState s0,
                              TLCState s1, final int control, CostModel cm) { expr.getArgs(); return this.appl(expr, c, new Moment(s0, s1, control, cm)); } // sTLA+: a piece of plain data gets its parts first
  /** sTLA+: this is TLC's `evalApplImpl`. Its four last arguments are one here, and its parts get that one, see `Moment`. */
  private final Value appl(final OpApplNode expr, final Context c, final Moment m) { if (this.counts && --this.left < 0) this.over(true); return this.applied(expr, c, m); }
  /** The same for one that has been counted. */
  private final Value applied(final OpApplNode expr, final Context c, Moment m) {
    final TLCState s0 = m.s0, s1 = m.s1; final int control = m.control; CostModel cm = m.cm;
    if (coverage){
    	cm = cm.getAndIncrement(expr); m = m.with(cm);
    }
        ExprOrOpArgNode[] args = expr.args();
        SymbolNode opNode = expr.getOperator();
        if (opNode.java != 0 && this.direct && !tlc2.value.impl.Foreign.any && !opNode.bound) { final Expr x = Expr.of(expr); if (Forms.java(this, x)) return Operators.worked(this, x, c, m); } // sTLA+
        int opcode = Calls.code(opNode); // sTLA+

        if (opcode == 0) {
          // This is a user-defined operator with one exception: it may
          // be substed by a builtin operator. This special case occurs
          // when the lookup returns an OpDef with opcode # 0.
          Object val;
          if (this.swift()) { // sTLA+: the same, see `Calls.stands`
            val = opNode.bound ? c.lookup(opNode, opNode.getKind() == VariableDeclKind && EvalControl.isPrimed(control)) : null;
            if (val == null) { val = opNode.stands; if (val == null) val = Calls.stands(this, opNode); if (val == opNode && opNode.getKind() != UserDefinedOpKind) { final Object v = Calls.variable(opNode, s0); if (v != null) val = v; } }
          } else val = this.lookup(opNode, c, s0, EvalControl.isPrimed(control));

          // sTLA+: a constant that the configuration replaces by an operator is not worked out each time if nobody can notice that. After an error TLC lists what it was working
          // out, and there the definition has to be, so not in that evaluation.
          if (this.swift && !this.young || tlc2.value.impl.Foreign.any) { } else if (steadies != null && val instanceof OpDefNode && args.length == 0) {
            final Value kept = steadies.get(opNode);
            if (kept != null) return kept;
          } else if (early != null && val instanceof OpDefNode && args.length == 0) {
            final Value kept = early.early(opNode);
            if (kept != null) return kept;
          }

//          if (val instanceof Supplier) {
//        	  val = ((Supplier) val).get();
//          }

          // First, unlazy if it is a lazy value. We cannot use the cached
          // value when s1 == null or isEnabled(control).
          if (val instanceof LazyValue) {
              final LazyValue lv = (LazyValue) val;
              if (s1 == null) {
                  // NOTE 2023/4/7: Strictly speaking, this branch is not necessary.  TLC could return
                  // `lv.getValue(...)` here as it does in the else-branch below.  Today I considered
                  // removing it since it prevents LazyValue's caching benefits in some cases.
                  // However, I retained it for two reasons:
                  //   (1) There are some debugger-related tests that make assertions about when certain
                  //       LazyValues are evaluated and cached.  Those tests fail if TLC skips this branch.
                  //       I suspect those tests need some additional thought; if it is really important
                  //       that TLC not cache LazyValues during certain debugger actions, it might need a
                  //       stronger prevention mechanism.
                  //   (2) I am worried that this branch serves some subtle purpose I do not yet understand.
                  //       I do not want to remove it unless I am sure that I understand why it was here to
                  //       begin with.
                  val = this.part(lv.expr, lv.con, new Moment(s0, TLCState.Null, control, lv.getCostModel()));
              } else {
                  final Value there = lv.there(control); if (there != null) return there; // sTLA+
                  // NOTE 2023/6/15: TLC has historically had a few critical bugs due to mishandling of cached
                  // LazyValues.  With a little refactoring we think we have finally squashed them by moving
                  // the safety responsibility out of this method and into the LazyValue class itself.  So,
                  // this branch can be simply:
                  return lv.getValue(this, m); // sTLA+: the same
                  // However, I am retaining the big comment that used to live here about LazyValues.  It contains
                  // some out-of-date notes about the code, but also some useful insights that are still relevant.
                  //
                  // ------------------------------------------------------------------------------------------------
                  // Never use cached LazyValues in an ENABLED expression. This is why all
                  // this.enabled* methods pass EvalControl.Enabled (the only exception being the
                  // call on line line 2799 which passes EvalControl.Primed). This is why we can
                  // be sure that ENABLED expressions are not affected by the caching bug tracked
                  // in Github issue 113 (see below).
                  //
                  // This check has been suggested by Yuan Yu on 01/15/2018:
                  //
                  // If init-states are being generated, level has to be <= ConstantLevel for
                  // caching/LazyValue to be allowed. If next-states are being generated, level
                  // has to be <= VariableLevel. The level indicates if the expression to be
                  // evaluated contains only constants, constants & variables, constants &
                  // variables and primed variables (thus action) or is a temporal formula.
                  //
                  // This restriction is in place to fix Github issue 113
                  // (https://github.com/tlaplus/tlaplus/issues/113) -
                  // TLC can generate invalid sets of init or next-states caused by broken
                  // LazyValue evaluation. The related tests are AssignmentInit* and
                  // AssignmentNext*. Without this fix, TLC essentially reuses a stale lv.val when
                  // it needs to re-evaluate res because the actual operands to eval changed.
                  // Below is Leslie's formal description of the bug:
                  //
                  // The possible initial values of some variable  var  are specified by a subformula
                  //
                  // F(..., var, ...)
                  //
                  // in the initial predicate, for some operator F such that expanding the
                  // definition of F results in a formula containing more than one occurrence of
                  // var , not all occurring in separate disjuncts of that formula.
                  //
                  // The possible next values of some variable  var  are specified by a subformula
                  //
                  // F(..., var', ...)
                  //
                  // in the next-state relation, for some operator F such that expanding the
                  // definition of F results in a formula containing more than one occurrence of
                  // var' , not all occurring in separate disjuncts of that formula.
                  //
                  // An example of the first case is an initial predicate  Init  defined as follows:
                  //
                  // VARIABLES x, ...
                  // F(var) == \/ var \in 0..99 /\ var % 2 = 0
                  //           \/ var = -1
                  // Init == /\ F(x)
                  //         /\ ...
                  //
                  // The error would not appear if  F  were defined by:
                  //
                  // F(var) == \/ var \in {i \in 0..99 : i % 2 = 0}
                  //           \/ var = -1
                  //
                  // or if the definition of  F(x)  were expanded in  Init :
                  //
                  // Init == /\ \/ x \in 0..99 /\ x % 2 = 0
                  //            \/ x = -1
                  //         /\ ...
                  //
                  // A similar example holds for case 2 with the same operator F and the
                  // next-state formula
                  //
                  // Next == /\ F(x')
                  //         /\ ...
                  //
                  // The workaround is to rewrite the initial predicate or next-state relation so
                  // it is not in the form that can cause the bug. The simplest way to do that is
                  // to expand (in-line) the definition of F in the definition of the initial
                  // predicate or next-state relation.
                  //
                  // Note that EvalControl.Init is only set in the scope of this.getInitStates*,
                  // but not in the scope of methods such as this.isInModel, this.isGoodState...
                  // which are invoked by DFIDChecker and ModelChecker#doInit and doNext. These
                  // invocation however don't pose a problem with regards to issue 113 because
                  // they don't generate the set of initial or next states but get passed fully
                  // generated/final states.
                  //
                  // !EvalControl.isInit(control) means Tool is either processing the spec in
                  // this.process* as part of initialization or that next-states are being
                  // generated. The latter case has to restrict usage of cached LazyValue as
                  // discussed above.
                  // ------------------------------------------------------------------------------------------------
              }
          }

			Value res = null;
          if (val instanceof OpDefNode) {
            OpDefNode opDef = (OpDefNode)val;
            opcode = Calls.code(opDef); // sTLA+
            if (opcode == 0) {
              if (this.direct && !tlc2.value.impl.Foreign.any && s1 != null && !c.isOpen()) { // sTLA+: and not for `CallStackTool`, which lists what it works out
                final Once o = (Once) expr.getToolObject(Once.ID); if (o != null && o.tool == toolId && !EvalControl.isKeepLazy(control)) return this.once(o, opDef, expr, c, m);
              }
              Context c1 = this.scope(opDef, expr, c, m); // sTLA+
              res = this.part(opDef.getBody(), c1, m);
            }
          }
          else if (val instanceof Value) {
            res = (Value)val;
            if (val instanceof OpValue) {
           	  res = this.direct && args.length == 2 && Merge.is(expr, val) ? Merge.of(this, expr, (OpValue) val, c, m) : ((OpValue) val).eval(this, args, c, s0, s1, control, cm); // sTLA+: a long row of functions in one go
            }
          }
          /*********************************************************************
          * The following added by Yuan Yu on 13 Nov 2009 to allow theorem an  *
          * assumption names to be used as expressions.                        *
          *                                                                    *
          * Modified on 23 October 2012 by LL to work if ThmOrAssumpDefNode    *
          * imported with parameterized instantiation.                         *
          *********************************************************************/
          else if (val instanceof ThmOrAssumpDefNode) {
//            Assert.fail("Trying to evaluate the theorem or assumption name `"
//                         + opNode.getName() + "'. \nUse `" + opNode.getName()
//                         + "!:' instead.\n" +expr);
            ThmOrAssumpDefNode opDef = (ThmOrAssumpDefNode) val ;
            return this.part(opDef.getBody(), this.swift() && args.length > 0 ? this.named(opDef, args, c) : this.getOpContext(opDef, args, c, true), m); // sTLA+
          }
          else {
				if (!EvalControl.isEnabled(control) && EvalControl.isPrimed(control) && opNode instanceof OpDeclNode) {
					// We end up here if fairness is declared on a sub-action that doesn't define
					// the value of all variables given in the subscript vars (state pred) part of
					// the (weak or strong) fairness operator:
					// 
					// VARIABLES a,b            \* opNode is b up here.
					// vars == <<a,b>>
					// A == a' = 42
					// Next == A /\ b = b' \* Do something with b.
					// Spec == ... /\ WF_vars(A)
					//
					// Variants:
					//        /\ WF_b(TRUE)
					//        /\ WF_vars(TRUE)
					//
					// This variant is debatable. It triggers the "generic" exception below:
					//        /\ WF_vars(a' = b')
					//
					// For larger specs, this is obviously difficult to debug. Especially, 
					// because opNode usually points to b on the vars == <<...>> line.
					//
					// The following issues confirm that even seasoned users run into this:
					// https://github.com/tlaplus/tlaplus/issues/317
					// https://github.com/tlaplus/tlaplus/issues/618
					// http://discuss.tlapl.us/msg03840.html
					Assert.fail(EC.TLC_STATE_NOT_COMPLETELY_SPECIFIED_LIVE,
							new String[] { opNode.getName().toString(), expr.toString() }, expr, c);
					// Assert#fail throws exception, thus, no need for an else.
				}
				// EV#Enabled /\ EV#Prime /\ OpDeclNode is the case when A is an action (a boolean
				// valued transition function (see page 312 in Specifying Systems) appearing in an
				// invariant that TLC cannot evaluate. E.g.:
        	  	// 
	      	    // Spec == Init /\ [][a' = a + 1]_a
        	    // Inv == ENABLED a' > a
        	    // 
				// -----------
				// EV#Clear /\ OpDeclNode is the case when A is an action that TLC
				// cannot evaluate. E.g.:
	      	  	// 
	      	    // Spec == Init /\ [][a' > a]_a
	      	    // 
	            Assert.fail(EC.TLC_CONFIG_UNDEFINED_OR_NO_OPERATOR,
                new String[] { opNode.getName().toString(), expr.toString() }, expr, c);
          }
          if (opcode == 0) {
            return res;
          }
        }

        switch (opcode) {
        case OPCODE_bc:     // BoundedChoose
          {
            SemanticNode pred = args[0];
            SemanticNode inExpr = expr.getBdedQuantBounds()[0];
            Value inVal = this.part(inExpr, c, m);
            if (!(inVal instanceof Enumerable)) {
              Assert.fail("Attempted to compute the value of an expression of\n" +
                          "form CHOOSE x \\in S: P, but S was not enumerable.\n" + expr, expr, c);
            }

            // To fix Bugzilla Bug 279 : TLC bug caused by TLC's not preserving the semantics of CHOOSE
            // (@see tlc2.tool.BugzillaBug279Test),
            // the statement
            //
            //    inVal.normalize();
            //
            // was replaced by the following by LL on 7 Mar 2012.  This fix has not yet received
            // the blessing of Yuan Yu, so it should be considered to be provisional.
            // 
            //     Value convertedVal = inVal.ToSetEnum();
            //       if (convertedVal != null) {
            //         inVal = convertedVal;
            //       } else {
            //         inVal.normalize();
            //     }
            // end of fix.
            
            // MAK 09/22/2018:
			// The old fix above has the undesired side effect of enumerating inVal. In
			// other words, e.g. a SUBSET 1..8 would be enumerated and normalized into a
			// SetEnumValue. This is expensive and especially overkill, if the CHOOSE
			// predicate holds for most if not all elements of inVal. In this case, we
            // don't want to fully enumerate inVal but instead return the first element
			// obtained from Enumerable#elements for which the predicate holds. Thus,
			// Enumerable#elements(Ordering) has been added by which we make the requirement
			// for elements to be normalized explicit. Implementor of Enumerable, such as
			// SubsetValue are then free to implement elements that returns elements in
			// normalized order without converting SubsetValue into SetEnumValue first.
            
            inVal.normalize();

            ValueEnumeration enumSet = ((Enumerable)inVal).elements(Enumerable.Ordering.NORMALIZED);
            FormalParamNode[] bvars = expr.getBdedQuantSymbolLists()[0];
            boolean isTuple = expr.isBdedQuantATuple()[0];
            if (isTuple) {
              // Identifier tuple case:
              int cnt = bvars.length;
              Value val;
              while ((val = enumSet.nextElement()) != null) {
                TupleValue tv = (TupleValue) val.toTuple();
                if (tv == null || tv.size() != cnt) {
                  Assert.fail("Attempted to compute the value of an expression of form\n" +
                              "CHOOSE <<x1, ... , xN>> \\in S: P, but S was not a set\n" +
                              "of N-tuples.\n" + expr, expr, c);
                }
                Context c1 = c;
                for (int i = 0; i < cnt; i++) {
                  c1 = c1.cons(bvars[i], tv.elems[i]);
                }
                Value bval = this.part(pred, c1, m);
                if (!(bval instanceof BoolValue)) {
                  Assert.fail(EC.TLC_EXPECTED_VALUE, new String[]{"boolean", expr.toString()}, pred, c1);
                }
                if (((BoolValue)bval).val) {
                  return (Value) val;
                }
              }
            }
            else {
              // Simple identifier case:
              SymbolNode name = bvars[0];
              Value val;
              while ((val = enumSet.nextElement()) != null) {
                Context c1 = c.cons(name, val);
                Value bval = this.part(pred, c1, m);
                if (!(bval instanceof BoolValue)) {
                  Assert.fail(EC.TLC_EXPECTED_VALUE, new String[]{"boolean", expr.toString()}, pred, c1);
                }
                if (((BoolValue)bval).val) {
                  return (Value) val;
                }
              }
            }
            Assert.fail("Attempted to compute the value of an expression of form\n" +
                        "CHOOSE x \\in S: P, but no element of S satisfied P.\n" + expr, expr, c);
            return null;    // make compiler happy
          }
        case OPCODE_be:     // BoundedExists
          {
            if (this.swift() && Loops.of(expr, opcode) >= Loops.PLACES) { final Expr x = Expr.of(expr); this.look(x); return Loops.each(this, x, c, m); } // sTLA+: only if somebody has just looked at the node once more
            ContextEnumerator Enum = this.contexts(expr, c, s0, s1, control, cm);
            SemanticNode body = args[0];
            Context c1;
            while ((c1 = Enum.nextElement()) != null) {
              Value bval = this.part(body, c1, m);
              if (!(bval instanceof BoolValue)) {
                Assert.fail(EC.TLC_EXPECTED_VALUE, new String[]{"boolean", expr.toString()}, body, c1);
              }
              if (((BoolValue)bval).val) {
                return BoolValue.ValTrue;
              }
            }
            return BoolValue.ValFalse;
          }
        case OPCODE_bf:     // BoundedForall
          {
            if (this.swift() && Loops.of(expr, opcode) >= Loops.PLACES) { final Expr x = Expr.of(expr); this.look(x); return Loops.each(this, x, c, m); } // sTLA+: only if somebody has just looked at the node once more
            ContextEnumerator Enum = this.contexts(expr, c, s0, s1, control, cm);
            SemanticNode body = args[0];
            Context c1;
            while ((c1 = Enum.nextElement()) != null) {
              Value bval = this.part(body, c1, m);
              if (!(bval instanceof BoolValue)) {
                Assert.fail(EC.TLC_EXPECTED_VALUE, new String[]{"boolean", expr.toString()}, body, c1);
              }
              if (!((BoolValue)bval).val) {
                return BoolValue.ValFalse;
              }
            }
            return BoolValue.ValTrue;
          }
        case OPCODE_case:   // Case
          {
            int alen = args.length;
            SemanticNode other = null;
            for (int i = 0; i < alen; i++) {
              OpApplNode pairNode = (OpApplNode)args[i];
              ExprOrOpArgNode[] pairArgs = pairNode.getArgs();
              if (pairArgs[0] == null) {
                other = pairArgs[1];
                if (coverage) { cm = cm.get(pairNode); m = m.with(cm); }
               }
              else {
                Value bval = this.part(pairArgs[0], c, coverage ? m.with(cm.get(pairNode)) : m);
                if (!(bval instanceof BoolValue)) {
                  Assert.fail("A non-boolean expression (" + bval.getKindString() +
                              ") was used as a condition of a CASE. " + Small.part(pairNode, 0), Small.part(pairNode, 0), c); // sTLA+: as it is written
                }
                if (((BoolValue)bval).val) {
                  return this.part(pairArgs[1], c, coverage ? m.with(cm.get(pairNode)) : m);
                }
              }
            }
            if (other == null) {
              Assert.fail("Attempted to evaluate a CASE with no conditions true.\n" + expr, expr, c);
            }
            return this.part(other, c, m);
          }
        case OPCODE_cp:     // CartesianProd
          {
            int alen = args.length;
            Value[] sets = new Value[alen];
            for (int i = 0; i < alen; i++) {
              sets[i] = this.part(args[i], c, m);
            }
            return setSource(expr, new SetOfTuplesValue(sets, cm));
          }
        case OPCODE_cl:     // ConjList
          {
            int alen = args.length;
            for (int i = 0; i < alen; i++) {
              Value bval = this.part(args[i], c, m);
              if (!(bval instanceof BoolValue)) {
                Assert.fail("A non-boolean expression (" + bval.getKindString() +
                            ") was used as a formula in a conjunction.\n" + Small.part(expr, i), Small.part(expr, i), c); // sTLA+: as it is written
              }
              if (!((BoolValue)bval).val) {
                return BoolValue.ValFalse;
              }
            }
            return BoolValue.ValTrue;
          }
        case OPCODE_dl:     // DisjList
          {
            int alen = args.length;
            for (int i = 0; i < alen; i++) {
              Value bval = this.part(args[i], c, m);
              if (!(bval instanceof BoolValue)) {
                Assert.fail("A non-boolean expression (" + bval.getKindString() +
                            ") was used as a formula in a disjunction.\n" + Small.part(expr, i), Small.part(expr, i), c); // sTLA+: as it is written
              }
              if (((BoolValue)bval).val) {
                return BoolValue.ValTrue;
              }
            }
            return BoolValue.ValFalse;
          }
        case OPCODE_exc:    // Except
          {
            int alen = args.length;
            Value result = this.part(args[0], c, m);
            // SZ: variable not used ValueExcept[] expts = new ValueExcept[alen-1];
            for (int i = 1; i < alen; i++) {
              OpApplNode pairNode = (OpApplNode)args[i];
              ExprOrOpArgNode[] pairArgs = pairNode.getArgs();
              SemanticNode[] cmpts = ((OpApplNode)pairArgs[0]).getArgs();

              Value[] lhs = new Value[cmpts.length];
              for (int j = 0; j < lhs.length; j++) {
                lhs[j] = this.part(cmpts[j], c, coverage ? m.with(cm.get(pairNode).get(pairArgs[0])) : m);
              }
              Value atVal = result.select(lhs);
              if (atVal == null) {
                // Do nothing but warn:
                  MP.printWarning(EC.TLC_EXCEPT_APPLIED_TO_UNKNOWN_FIELD, new String[]{Small.part(expr, 0).toString()}); // sTLA+: as it is written
              }
              else {
                Context c1 = c.let(EXCEPT_AT, atVal); // sTLA+: the same
                Value rhs = this.part(pairArgs[1], c1, coverage ? m.with(cm.get(pairNode)) : m);
                ValueExcept vex = new ValueExcept(lhs, rhs);
                result = (Value) result.takeExcept(vex);
              }
            }
            return result;
          }
        case OPCODE_fa:     // FcnApply
          {
            Value result = null;
            Value fval = this.part(args[0], c, m.lazy());
            if ((fval instanceof FcnRcdValue) ||
                (fval instanceof FcnLambdaValue)) {
              FunctionValue fcn = (FunctionValue)fval;
              if (this.direct && !tlc2.value.impl.Foreign.any && args.length == 2) { final Expr x = Expr.of(args[1]); final int k = Operators.of(x); if (k != 0) return Operators.at(this, fcn, x, k, c, m); } // sTLA+
              Value argVal = this.part(args[1], c, m);
              result = fcn.apply(argVal, control);
            }
            else if ((fval instanceof TupleValue) ||
                     (fval instanceof RecordValue)) {
              FunctionValue fcn = (FunctionValue)fval;
              if (args.length != 2) {
                Assert.fail("Attempted to evaluate an expression of form f[e1, ... , eN]" +
                            "\nwith f a tuple or record and N > 1.\n" + expr, expr, c);
              }
              if (this.direct && !tlc2.value.impl.Foreign.any) { final Expr x = Expr.of(args[1]); final int k = Operators.of(x); if (k != 0) return Operators.at(this, fcn, x, k, c, m); } // sTLA+
              Value aval = this.part(args[1], c, m);
              result = fcn.apply(aval, control);
            }
            else {
              Assert.fail("A non-function (" + fval.getKindString() + ") was applied" +
                          " as a function.\n" + expr, expr, c);
            }
            return result;
          }
        case OPCODE_fc:     // FcnConstructor
        case OPCODE_nrfs:   // NonRecursiveFcnSpec
        case OPCODE_rfs:    // RecursiveFcnSpec
          {
            FormalParamNode[][] formals = expr.getBdedQuantSymbolLists();
            boolean[] isTuples = expr.isBdedQuantATuple();
            ExprNode[] domains = expr.getBdedQuantBounds();

            Value[] dvals = new Value[domains.length];
            boolean isFcnRcd = true;
            for (int i = 0; i < dvals.length; i++) {
              dvals[i] = this.part(domains[i], c, m);
              isFcnRcd = isFcnRcd && (dvals[i] instanceof Reducible);
            }
            FcnParams params = new FcnParams(formals, isTuples, dvals);

            SemanticNode fbody = args[0];
            FcnLambdaValue fval = (FcnLambdaValue) setSource(expr, new FcnLambdaValue(params, fbody, this, c, s0, s1, control, cm));
            if (opcode == OPCODE_rfs) {
              SymbolNode fname = expr.getUnbdedQuantSymbols()[0];
              fval.makeRecursive(fname);
              isFcnRcd = false;
            }
            if (isFcnRcd && !EvalControl.isKeepLazy(control)) {
              return (Value) fval.toFcnRcd();
            }
            return fval;
          }
        case OPCODE_ite:    // IfThenElse
          {
            Value bval = this.part(args[0], c, m);
            if (!(bval instanceof BoolValue)) {
              Assert.fail("A non-boolean expression (" + bval.getKindString() +
                          ") was used as the condition of an IF.\n" + expr, expr, c);
            }
            if (((BoolValue)bval).val) {
              return this.part(args[1], c, m);
            }
            return this.part(args[2], c, m);
          }
        case OPCODE_rc:     // RcdConstructor
          {
            int alen = args.length;
            UniqueString[] names = new UniqueString[alen];
            Value[] vals = new Value[alen];
            for (int i = 0; i < alen; i++) {
              OpApplNode pairNode = (OpApplNode)args[i];
              ExprOrOpArgNode[] pair = pairNode.getArgs();
              names[i] = ((StringValue)pair[0].getToolObject(toolId)).getVal();
              vals[i] = this.part(pair[1], c, coverage ? m.with(cm.get(pairNode)) : m);
            }
            return setSource(expr, new RecordValue(names, vals, false, cm));
          }
        case OPCODE_rs:     // RcdSelect
          {
            Value rval = this.part(args[0], c, m);
            final Expr known = expr.expr; if (rval instanceof RecordValue && known != null && known.field != null) { final Value v = ((RecordValue) rval).select(known.field, known); if (v != null) return v; } // sTLA+
            return this.select(expr, args, rval, c, control); // sTLA+: what follows is there
          }
        case OPCODE_se:     // SetEnumerate
          {
            int alen = args.length;
            ValueVec vals = new ValueVec(alen);
            for (int i = 0; i < alen; i++) {
              vals.addElement(this.part(args[i], c, m));
            }
            return setSource(expr, new SetEnumValue(vals, false, cm));
          }
        case OPCODE_soa:    // SetOfAll: {e(x) : x \in S}
          {
            if (this.swift() && Loops.of(expr, opcode) >= Loops.PLACES) { final Expr x = Expr.of(expr); this.look(x); return Loops.each(this, x, c, m); } // sTLA+: only if somebody has just looked at the node once more
            ValueVec vals = new ValueVec();
            ContextEnumerator Enum = this.contexts(expr, c, s0, s1, control, cm);
            SemanticNode body = args[0];
            Context c1;
            while ((c1 = Enum.nextElement()) != null) {
              Value val = this.part(body, c1, m);
              vals.addElement(val);
              // vals.addElement1(val);
            }
            return setSource(expr, new SetEnumValue(vals, false, cm));
          }
        case OPCODE_sor:    // SetOfRcds
          {
            int alen = args.length;
            UniqueString names[] = new UniqueString[alen];
            Value vals[] = new Value[alen];
            for (int i = 0; i < alen; i++) {
              OpApplNode pairNode = (OpApplNode)args[i];
              ExprOrOpArgNode[] pair = pairNode.getArgs();
              names[i] = ((StringValue)pair[0].getToolObject(toolId)).getVal();
              vals[i] = this.part(pair[1], c, coverage ? m.with(cm.get(pairNode)) : m);
            }
            return setSource(expr, new SetOfRcdsValue(names, vals, false, cm));
          }
        case OPCODE_sof:    // SetOfFcns
          {
            Value lhs = this.part(args[0], c, m);
            Value rhs = this.part(args[1], c, m);
            return setSource(expr, new SetOfFcnsValue(lhs, rhs, cm));
          }
        case OPCODE_sso:    // SubsetOf: {x \in S : P(x)}
          {
            if (this.swift() && Loops.of(expr, opcode) >= Loops.PLACES) { final Expr x = Expr.of(expr); this.look(x); return Loops.each(this, x, c, m); } // sTLA+: only if somebody has just looked at the node once more
            SemanticNode pred = args[0];
            SemanticNode inExpr = expr.getBdedQuantBounds()[0];
            Value inVal = this.part(inExpr, c, m);
            boolean isTuple = expr.isBdedQuantATuple()[0];
            FormalParamNode[] bvars = expr.getBdedQuantSymbolLists()[0];
            if (inVal instanceof Reducible) {
              ValueVec vals = new ValueVec();
              ValueEnumeration enumSet = ((Enumerable)inVal).elements();
              Value elem;
              if (isTuple) {
                while ((elem = enumSet.nextElement()) != null) {
                  TupleValue tv = (TupleValue) elem.toTuple();
                  if (tv == null) {
                    Assert.fail("Attempted to check if the value:\n" + Values.ppr(elem.toString()) +
                                "\nis an element of a set of " + bvars.length + "-tuples.\n" +
                                expr, expr, c);
                  }
                  if (tv.size() != bvars.length) {
                    continue;
                  }
                  Context c1 = c;
                  Value[] tuple = tv.elems;
                  for (int i = 0; i < bvars.length; i++) {
                    c1 = c1.cons(bvars[i], tuple[i]);
                  }
                  Value bval = this.part(pred, c1, m);
                  if (!(bval instanceof BoolValue)) {
                    Assert.fail("Attempted to evaluate an expression of form {x \\in S : P(x)}" +
                                " when P was " + bval.getKindString() + ".\n" + pred, pred, c1);
                  }
                  if (((BoolValue)bval).val) {
                    vals.addElement(elem);
                  }
                }
              }
              else {
                SymbolNode idName = bvars[0];
                while ((elem = enumSet.nextElement()) != null) {
                  Context c1 = c.cons(idName, elem);
                  Value bval = this.part(pred, c1, m);
                  if (!(bval instanceof BoolValue)) {
                    Assert.fail("Attempted to evaluate an expression of form {x \\in S : P(x)}" +
                                " when P was " + bval.getKindString() + ".\n" + pred, pred, c1);
                  }
                  if (((BoolValue)bval).val) {
                    vals.addElement(elem);
                  }
                }
              }
              return setSource(expr, new SetEnumValue(vals, inVal.isNormalized(), cm));
            }
            else if (isTuple) {
              return setSource(expr, new SetPredValue(bvars, inVal, pred, this, c, s0, s1, control, cm));
            }
            else {
              return setSource(expr, new SetPredValue(bvars[0], inVal, pred, this, c, s0, s1, control, cm));
            }
          }
        case OPCODE_tup:    // Tuple
          {
            int alen = args.length;
            Value[] vals = new Value[alen];
            for (int i = 0; i < alen; i++) {
              vals[i] = this.part(args[i], c, m);
            }
            return setSource(expr, new TupleValue(vals, cm));
          }
        case OPCODE_uc:     // UnboundedChoose
          {
            Assert.fail("TLC attempted to evaluate an unbounded CHOOSE.\n" +
                        "Make sure that the expression is of form CHOOSE x \\in S: P(x).\n" +
                        expr, expr, c);
            return null;    // make compiler happy
          }
        case OPCODE_ue:     // UnboundedExists
          {
            Assert.fail("TLC attempted to evaluate an unbounded \\E.\n" +
                        "Make sure that the expression is of form \\E x \\in S: P(x).\n" +
                        expr, expr, c);
            return null;    // make compiler happy
          }
        case OPCODE_uf:     // UnboundedForall
          {
            Assert.fail("TLC attempted to evaluate an unbounded \\A.\n" +
                        "Make sure that the expression is of form \\A x \\in S: P(x).\n" +
                        expr, expr, c);
            return null;    // make compiler happy
          }
        case OPCODE_lnot:
          {
            Value arg = this.part(args[0], c, m);
            if (!(arg instanceof BoolValue)) {
              Assert.fail("Attempted to apply the operator ~ to a non-boolean\n(" +
                          arg.getKindString() + ")\n" + expr, args[0], c);
            }
            return (((BoolValue)arg).val) ? BoolValue.ValFalse : BoolValue.ValTrue;
          }
        case OPCODE_subset:  // SUBSET prefix operator (aka powerset)
          {
            Value arg = this.part(args[0], c, m);
			return setSource(expr, new SubsetValue(arg, cm));
          }
        case OPCODE_union:
          {
            Value arg = this.part(args[0], c, m);
            return setSource(expr, UnionValue.union(arg));
          }
        case OPCODE_domain:
          {
            Value arg = this.part(args[0], c, m);
            if (!(arg instanceof FunctionValue)) {
              Assert.fail("Attempted to apply the operator DOMAIN to a non-function\n(" +
                          arg.getKindString() + ")\n" + expr, expr, c);
            }
            return setSource(expr, ((FunctionValue)arg).getDomain());
          }
        case OPCODE_enabled:
          {
            TLCState sfun = TLCStateFun.Empty;
            Context c1 = Context.branch(c);
            sfun = this.enabled(args[0], ActionItemList.Empty, c1, s0, sfun, cm);
            return (sfun != null) ? BoolValue.ValTrue : BoolValue.ValFalse;
          }
        case OPCODE_eq:
          {
            Value arg1 = this.part(args[0], c, m);
            Value arg2 = this.part(args[1], c, m);
            return (arg1 != null ? Among.equal(arg1, arg2) : arg1.equals(arg2)) ? BoolValue.ValTrue : BoolValue.ValFalse; // sTLA+: the same, also what Java says about null
          }
        case OPCODE_land:
          {
            Value arg1 = this.part(args[0], c, m);
            if (!(arg1 instanceof BoolValue)) {
              Assert.fail("Attempted to evaluate an expression of form P /\\ Q" +
                          " when P was\n" + arg1.getKindString() + ".\n" + expr, expr, c);
            }
            if (((BoolValue)arg1).val) {
              Value arg2 = this.part(args[1], c, m);
              if (!(arg2 instanceof BoolValue)) {
                Assert.fail("Attempted to evaluate an expression of form P /\\ Q" +
                            " when Q was\n" + arg2.getKindString() + ".\n" + expr, expr, c);
              }
              return arg2;
            }
            return BoolValue.ValFalse;
          }
        case OPCODE_lor:
          {
            Value arg1 = this.part(args[0], c, m);
            if (!(arg1 instanceof BoolValue)) {
              Assert.fail("Attempted to evaluate an expression of form P \\/ Q" +
                          " when P was\n" + arg1.getKindString() + ".\n" + expr, expr, c);
            }
            if (((BoolValue)arg1).val) {
              return BoolValue.ValTrue;
            }
            Value arg2 = this.part(args[1], c, m);
            if (!(arg2 instanceof BoolValue)) {
              Assert.fail("Attempted to evaluate an expression of form P \\/ Q" +
                          " when Q was\n" + arg2.getKindString() + ".\n" + expr, expr, c);
            }
            return arg2;
          }
        case OPCODE_implies:
          {
            Value arg1 = this.part(args[0], c, m);
            if (!(arg1 instanceof BoolValue)) {
              Assert.fail("Attempted to evaluate an expression of form P => Q" +
                          " when P was\n" + arg1.getKindString() + ".\n" + expr, expr, c);
            }
            if (((BoolValue)arg1).val) {
              Value arg2 = this.part(args[1], c, m);
              if (!(arg2 instanceof BoolValue)) {
                Assert.fail("Attempted to evaluate an expression of form P => Q" +
                            " when Q was\n" + arg2.getKindString() + ".\n" + expr, expr, c);
              }
              return arg2;
            }
            return BoolValue.ValTrue;
          }
        case OPCODE_equiv:
          {
            Value arg1 = this.part(args[0], c, m);
            Value arg2 = this.part(args[1], c, m);
            if (!(arg1 instanceof BoolValue) || !(arg2 instanceof BoolValue)) {
              Assert.fail("Attempted to evaluate an expression of form P <=> Q" +
                          " when P or Q was not a boolean.\n" + expr, expr, c);
            }
            BoolValue bval1 = (BoolValue)arg1;
            BoolValue bval2 = (BoolValue)arg2;
            return (bval1.val == bval2.val) ? BoolValue.ValTrue : BoolValue.ValFalse;
          }
        case OPCODE_noteq:
          {
            Value arg1 = this.part(args[0], c, m);
            Value arg2 = this.part(args[1], c, m);
            return (arg1 != null ? Among.equal(arg1, arg2) : arg1.equals(arg2)) ? BoolValue.ValFalse : BoolValue.ValTrue; // sTLA+: the same
          }
        case OPCODE_subseteq:   // P \subseteq Q
          {
            Value arg1 = this.part(args[0], c, m);
            Value arg2 = this.part(args[1], c, m);
            if (!(arg1 instanceof Enumerable)) {
              Assert.fail("Attempted to evaluate an expression of form S \\subseteq T," +
                          " but S was not enumerable.\n" + expr, expr, c);
            }
            return ((Enumerable) arg1).isSubsetEq(arg2);
          }
        case OPCODE_in:  // e \in S
          {
            Value arg1 = this.part(args[0], c, m);
            Value arg2 = this.part(args[1], c, m);
            return (arg2.member(arg1)) ? BoolValue.ValTrue : BoolValue.ValFalse;
          }
        case OPCODE_notin:
          {
            Value arg1 = this.part(args[0], c, m);
            Value arg2 = this.part(args[1], c, m);
            return (arg2.member(arg1)) ? BoolValue.ValFalse : BoolValue.ValTrue;
          }
        case OPCODE_setdiff:
          {
            Value arg1 = this.part(args[0], c, m);
            Value arg2 = this.part(args[1], c, m);
            if (arg1 instanceof Reducible) {
              return setSource(expr, ((Reducible)arg1).diff(arg2));
            }
            return setSource(expr, new SetDiffValue(arg1, arg2));
          }
        case OPCODE_cap:
          {
            Value arg1 = this.part(args[0], c, m);
            Value arg2 = this.part(args[1], c, m);
            if (arg1 instanceof Reducible) {
              return setSource(expr, ((Reducible)arg1).cap(arg2));
            }
            else if (arg2 instanceof Reducible) {
              return setSource(expr, ((Reducible)arg2).cap(arg1));
            }
            return setSource(expr, new SetCapValue(arg1, arg2));
          }
        case OPCODE_nop:
          // Added by LL on 2 Aug 2007
          {
            return eval(args[0], c, s0, s1, control, cm);
          }
        case OPCODE_cup:
          {
            Value arg1 = this.part(args[0], c, m);
            Value arg2 = this.part(args[1], c, m);
            if (arg1 instanceof Reducible) {
              return setSource(expr, ((Reducible)arg1).cup(arg2));
            }
            else if (arg2 instanceof Reducible) {
              return setSource(expr, ((Reducible)arg2).cup(arg1));
            }
            return setSource(expr, new SetCupValue(arg1, arg2, cm));
          }
        case OPCODE_prime:
          {
        	  // MAK 03/2019:  Cannot reproduce this but without this check the nested evaluation
        	  // fails with a NullPointerException which subsequently is swallowed. This makes it 
        	  // impossible for a user to diagnose what is going on.  Since I cannot reproduce the
        	  // actual expression, I leave this commented for posterity.  I recall an expression
        	  // along the lines of:
        	  //    ...
        	  //    TLCSet(23, CHOOSE p \in pc: pc[p] # pc[p]')
        	  //    ...
        	  // The fail statement below is obviously too generic to be useful and needs to be
        	  // clarified if the actual cause has been identified.
//        	  if (s1 == null) {
//                  Assert.fail("Attempted to evaluate the following expression," +
//                          " but expression failed to evaluate.\n" + expr);
//        	  }
            return this.part(args[0], c, new Moment(s1, TLCState.Null, EvalControl.setPrimedIfEnabled(control), cm));
          }
        case OPCODE_unchanged:
          {
            Value v0 = this.part(args[0], c, new Moment(s0, TLCState.Empty, control, cm));
            Value v1 = this.part(args[0], c, new Moment(s1, TLCState.Null, EvalControl.setPrimedIfEnabled(control), cm));
            return (v0.equals(v1)) ? BoolValue.ValTrue : BoolValue.ValFalse;
          }
        case OPCODE_aa:     // <A>_e
          {
            Value res = this.part(args[0], c, m);
            if (!(res instanceof BoolValue)) {
              Assert.fail("Attempted to evaluate an expression of form <A>_e," +
                          " but A was not a boolean.\n" + expr, expr, c);
            }
            if (!((BoolValue)res).val) {
              return BoolValue.ValFalse;
            }
            Value v0 = this.part(args[1], c, new Moment(s0, TLCState.Empty, control, cm));
            Value v1 = this.part(args[1], c, new Moment(s1, TLCState.Null, EvalControl.setPrimedIfEnabled(control), cm));
            return v0.equals(v1) ? BoolValue.ValFalse : BoolValue.ValTrue;
          }
        case OPCODE_sa:     // [A]_e
          {
            Value res = this.part(args[0], c, m);
            if (!(res instanceof BoolValue)) {
              Assert.fail("Attempted to evaluate an expression of form [A]_e," +
                          " but A was not a boolean.\n" + expr, expr, c);
            }
            if (((BoolValue)res).val) {
              return BoolValue.ValTrue;
            }
            Value v0 = this.part(args[1], c, new Moment(s0, TLCState.Empty, control, cm));
            Value v1 = this.part(args[1], c, new Moment(s1, TLCState.Null, EvalControl.setPrimedIfEnabled(control), cm));
            return (v0.equals(v1)) ? BoolValue.ValTrue : BoolValue.ValFalse;
          }
        case OPCODE_cdot:
          {
				if (Boolean.getBoolean(CDOT_KEY)) {
					// Properties:
					// s -(A \cdot B)-> u  <=>  s -A-> t -B-> u

					// Let A and B be two sub-actions of the next-state relation, and let v and c be
					// two variables such that c appears in either A or B, while v does not appear
					// in both A and B. We cannot infer the value of variable v at state t from the
					// initial state s0 and the *partial* state s1, unlike the handling of \cdot in
					// the evaluation of the next-state relation as previously discussed, because s1
					// is no longer partial. However, this is not a concern because the variable v
					// will be addressed elsewhere, given that it does not appear in both A and B,
					// and therefore, in the composed A \cdot B.
					TLCState t = TLCState.Empty.createEmpty();  // not t = s0.copyWith(s1); !
					
					// s -A-> t
					final StateVec iss = new StateVec(0);
					this.getNextStates(Action.UNKNOWN, args[0], ActionItemList.Empty, c, s0, t, iss, cm);
					
					// t -B-> u
					int sz = iss.size();
					for (int i = 0; i < sz; i++) {
						t = iss.elementAt(i);
						
						final Value res = this.part(args[1], c, new Moment(t, s1, control, cm));
						if (((BoolValue) res).val) {
							return BoolValue.ValTrue;
						}
					}
					return BoolValue.ValFalse;
				} else {
					Assert.fail(
							"The current version of TLC does not support action composition.  An incomplete implementation can be enabled via the tlc2.tool.impl.Tool.cdot=true java property.",
							expr, c);
					return null; // make compiler happy
				}
	          }
        case OPCODE_sf:     // SF
          {
            Assert.fail(EC.TLC_ENCOUNTERED_FORMULA_IN_PREDICATE, new String[]{"SF", expr.toString()}, expr, c);
            return null;    // make compiler happy
          }
        case OPCODE_wf:     // WF
          {
            Assert.fail(EC.TLC_ENCOUNTERED_FORMULA_IN_PREDICATE, new String[]{"WF", expr.toString()}, expr, c);
            return null;    // make compiler happy
          }
        case OPCODE_te:     // TemporalExists
          {
            Assert.fail(EC.TLC_ENCOUNTERED_FORMULA_IN_PREDICATE, new String[]{"\\EE", expr.toString()}, expr, c);
            return null;    // make compiler happy
          }
        case OPCODE_tf:     // TemporalForAll
          {
            Assert.fail(EC.TLC_ENCOUNTERED_FORMULA_IN_PREDICATE, new String[]{"\\AA", expr.toString()}, expr, c);
            return null;    // make compiler happy
          }
        case OPCODE_leadto:
          {
            Assert.fail(EC.TLC_ENCOUNTERED_FORMULA_IN_PREDICATE, new String[]{"a ~> b", expr.toString()}, expr, c);
            return null;    // make compiler happy
          }
        case OPCODE_arrow:
          {
            Assert.fail(EC.TLC_ENCOUNTERED_FORMULA_IN_PREDICATE, new String[]{"a -+-> formula", expr.toString()}, expr, c);
            return null;    // make compiler happy
          }
        case OPCODE_box:
          {
            Assert.fail(EC.TLC_ENCOUNTERED_FORMULA_IN_PREDICATE, new String[]{"[]A", expr.toString()}, expr, c);
            return null;    // make compiler happy
          }
        case OPCODE_diamond:
          {
            Assert.fail(EC.TLC_ENCOUNTERED_FORMULA_IN_PREDICATE, new String[]{"<>A", expr.toString()}, expr, c);
            return null;    // make compiler happy
          }

        default:
          {
            Assert.fail("TLC BUG: could not evaluate this expression.\n" + expr, expr, c);
            return null;
          }
        }
  }

  protected abstract Value setSource(final SemanticNode expr, final Value value);

  /**
   * This method determines if the argument is a valid state.  A state
   * is good iff it assigns legal explicit values to all the global
   * state variables.
   */
  @Override
  public final boolean isGoodState(TLCState state) {
    return state.allAssigned();
  }

  /* This method determines if a state satisfies the model constraints. */
  @Override
  public final boolean isInModel(TLCState state) throws EvalException {
	    ExprNode[] constrs = this.getModelConstraints();
	    for (int i = 0; i < constrs.length; i++) {
	    	if (!isInModel(constrs[i], state)) {
	    		return false;
	    	}
	    }
	    return true;
  }

  @Override
  public final boolean isInModel(final ExprNode constraint, final TLCState state) throws EvalException {
      final CostModel cm = coverage ? ((Action) constraint.getToolObject(toolId)).cm : CostModel.DO_NOT_RECORD;
      IValue bval = this.eval(constraint, Context.Empty, state, cm);
      if (!(bval instanceof BoolValue)) {
        Assert.fail(EC.TLC_EXPECTED_VALUE, new String[]{"boolean", constraint.toString()}, constraint);
      }
      if (!((BoolValue)bval).val) {
  		  if (coverage) {
  			  cm.incInvocations();
		  }
    	  return false;
      } else {
  		  if (coverage) {
  			  cm.incSecondary();
		  }
  		  return true;
      }
  }

  /* This method determines if a pair of states satisfy the action constraints. */
  @Override
  public final boolean isInActions(TLCState s1, TLCState s2) throws EvalException {
	    final ExprNode[] constrs = this.getActionConstraints();
	    for (int i = 0; i < constrs.length; i++) {
	    	if (!isInActions(constrs[i], s1, s2)) {
	    		return false;
	    	}
	    }
	    return true;
  }
  
  public final boolean isInActions(final ExprNode constraint, TLCState s1, TLCState s2) throws EvalException {
      final CostModel cm = coverage ? ((Action) constraint.getToolObject(toolId)).cm : CostModel.DO_NOT_RECORD;
      Value bval = this.eval(constraint, Context.Empty, s1, s2, EvalControl.Clear, cm);
      if (!(bval instanceof BoolValue)) {
        Assert.fail(EC.TLC_EXPECTED_VALUE, new String[]{"boolean", constraint.toString()}, constraint);
      }
      if (!((BoolValue)bval).val) {
  		  if (coverage) {
			  cm.incInvocations();
		  }
    	  return false;
      } else {
  		  if (coverage) {
  			  cm.incSecondary();
		  }
  		  return true;
      }
  }
  
  @Override
  public final double evalReward(TLCState s1, TLCState s2, final double fallback) throws EvalException {
	    final ExprNode constrs = this.getRLReward();
	    if (constrs != null) {
	    	Value bval = this.eval(constrs, Context.Empty, s1, s2, EvalControl.Clear, CostModel.DO_NOT_RECORD);
	    	if (!(bval instanceof IntValue)) {
	    		Assert.fail(EC.TLC_EXPECTED_VALUE, new String[]{"integer", constrs.toString()}, constrs);
	    	}
	    	return ((IntValue) bval).val * 1d;
	    }
	    return fallback;
	  }

  @Override
  public final boolean hasStateOrActionConstraints() {
	  return this.getModelConstraints().length > 0 || this.getActionConstraints().length > 0;
  }
  
  @Override
  public final TLCState enabled(SemanticNode pred, Context c, TLCState s0, TLCState s1) {
		  return enabled(pred, ActionItemList.Empty, c, s0, s1, CostModel.DO_NOT_RECORD);
  }
  
  @Override
  public final TLCState enabled(SemanticNode pred, Context c, TLCState s0, TLCState s1, ExprNode subscript, final int ail) {
      ActionItemList acts = (ActionItemList) ActionItemList.Empty.cons(subscript, c, CostModel.DO_NOT_RECORD, ail);
	  return enabled(pred, acts, c, s0, s1, CostModel.DO_NOT_RECORD);
  }
  
  @Override
  public final TLCState enabled(SemanticNode pred, IActionItemList acts, Context c, TLCState s0, TLCState s1) {
		  return enabled(pred, acts, c, s0, s1, CostModel.DO_NOT_RECORD);
  }

  /**
   * This method determines if an action is enabled in the given state.
   * More precisely, it determines if (act.pred /\ (sub' # sub)) is
   * enabled in the state s and context act.con.
   */
  @Override
  public abstract TLCState enabled(SemanticNode pred, IActionItemList acts,
                                Context c, TLCState s0, TLCState s1, CostModel cm);

  protected final TLCState enabledImpl(SemanticNode pred, ActionItemList acts,
          Context c, TLCState s0, TLCState s1, CostModel cm) {
        switch (pred.getKind()) {
        case OpApplKind:
          {
            OpApplNode pred1 = (OpApplNode)pred;
            return this.enabledAppl(pred1, acts, c, s0, s1, cm);
          }
        case LetInKind:
          {
            LetInNode pred1 = (LetInNode)pred;
            OpDefNode[] letDefs = pred1.getLets();
            Context c1 = c;
            for (int i = 0; i < letDefs.length; i++) {
              OpDefNode opDef = letDefs[i];
              if (opDef.getArity() == 0) {
                Value rhs = new LazyValue(opDef.getBody(), c1, cm);
                c1 = c1.let(opDef, rhs); // sTLA+: the same
              }
            }
            return this.enabled(pred1.getBody(), acts, c1, s0, s1, cm);
          }
        case SubstInKind:
          {
            SubstInNode pred1 = (SubstInNode)pred;
            Subst[] subs = pred1.getSubsts();
            int slen = subs.length;
            Context c1 = c;
            for (int i = 0; i < slen; i++) {
              Subst sub = subs[i];
              c1 = c1.cons(sub.getOp(), this.getVal(sub.getExpr(), c, false, coverage ? cm.getSubst(sub) : cm, toolId));
            }
            return this.enabled(pred1.getBody(), acts, c1, s0, s1, cm);
          }
        // Added by LL on 13 Nov 2009 to handle theorem and assumption names.
        case APSubstInKind:
          {
            APSubstInNode pred1 = (APSubstInNode)pred;
            Subst[] subs = pred1.getSubsts();
            int slen = subs.length;
            Context c1 = c;
            for (int i = 0; i < slen; i++) {
              Subst sub = subs[i];
              c1 = c1.cons(sub.getOp(), this.getVal(sub.getExpr(), c, false, cm, toolId));
            }
            return this.enabled(pred1.getBody(), acts, c1, s0, s1, cm);
          }
        // LabelKind class added by LL on 13 Jun 2007
        case LabelKind:
          {
            LabelNode pred1 = (LabelNode)pred;
            return this.enabled(pred1.getBody(), acts, c, s0, s1, cm);
          }
        default:
          {
            // We should not compute enabled on anything else.
            Assert.fail("Attempted to compute ENABLED on a non-boolean expression.\n" + pred, pred, c);
            return null;    // make compiler happy
          }
        }
  }

  private final TLCState enabled(ActionItemList acts, TLCState s0, TLCState s1, CostModel cm) {
    if (acts.isEmpty()) return s1;

    final int kind = acts.carKind();
    SemanticNode pred = acts.carPred();
    Context c = acts.carContext();
    cm = acts.cm;
    ActionItemList acts1 = acts.cdr();
    if (kind > IActionItemList.CONJUNCT) {
      TLCState res = this.enabled(pred, acts1, c, s0, s1, cm);
      return res;
    }
    else if (kind == IActionItemList.PRED) {
      TLCState res = this.enabled(pred, acts1, c, s0, s1, cm);
      return res;
    }
    if (kind == IActionItemList.UNCHANGED) {
      TLCState res = this.enabledUnchanged(pred, acts1, c, s0, s1, cm);
      return res;
    }

    Value v1 = this.eval(pred, c, s0, TLCState.Empty, EvalControl.Enabled, cm);
	// We are now in ENABLED and primed state. Second TLCState parameter being null
	// effectively disables LazyValue in evalAppl (same effect as
	// EvalControl.setPrimed(EvalControl.Enabled)).
    Value v2 = this.eval(pred, c, s1, TLCState.Null, EvalControl.Primed, cm);

    if (v1.equals(v2)) return null;
    TLCState res = this.enabled(acts1, s0, s1, cm);
    return res;
  }

  protected abstract TLCState enabledAppl(OpApplNode pred, ActionItemList acts, Context c, TLCState s0, TLCState s1, CostModel cm);

  protected final TLCState enabledApplImpl(OpApplNode pred, ActionItemList acts, Context c, TLCState s0, TLCState s1, CostModel cm)
  {
        if (this.counts && --this.left < 0) this.over(false); // sTLA+
    if (coverage) {cm = cm.get(pred);}
        ExprOrOpArgNode[] args = pred.getArgs();
        int alen = args.length;
        SymbolNode opNode = pred.getOperator();
        int opcode = BuiltInOPs.getOpCode(opNode.getName());

        if (opcode == 0)
        {
          // This is a user-defined operator with one exception: it may
          // be substed by a builtin operator. This special case occurs
          // when the lookup returns an OpDef with opcode # 0.
          Object val = this.lookup(opNode, c, s0, false);

          if (val instanceof OpDefNode)
          {
            OpDefNode opDef = (OpDefNode) val;
            opcode = BuiltInOPs.getOpCode(opDef.getName());
            if (opcode == 0)
            {
              // Context c1 = this.getOpContext(opDef, args, c, false);
              Context c1 = this.getOpContext(opDef, args, c, true, cm, toolId);
              return this.enabled(opDef.getBody(), acts, c1, s0, s1, cm);
            }
          }


          // Added 13 Nov 2009 by LL to handle theorem or assumption names
          /*********************************************************************
          * Modified on 23 October 2012 by LL to work if ThmOrAssumpDefNode    *
          * imported with parameterized instantiation.                         *
          *********************************************************************/
          if (val instanceof ThmOrAssumpDefNode)
          {
            ThmOrAssumpDefNode opDef = (ThmOrAssumpDefNode) val;
            Context c1 = this.getOpContext(opDef, args, c, true);
            return this.enabled(opDef.getBody(), acts, c1, s0, s1, cm);
          }


          if (val instanceof LazyValue)
          {
            LazyValue lv = (LazyValue) val;
            return this.enabled(lv.expr, acts, lv.con, s0, s1, lv.cm);
          }

          Object bval = val;
          if (val instanceof OpValue)
          {
          	bval = this.java((OpValue) val, pred, c, s0, s1, EvalControl.Enabled, cm); // sTLA+
          }

          if (opcode == 0)
          {
            if (!(bval instanceof BoolValue))
            {
              Assert.fail(EC.TLC_EXPECTED_EXPRESSION_IN_COMPUTING, new String[] { "ENABLED", "boolean",
                      bval.toString(), pred.toString() }, pred, c);
            }
            if (((BoolValue) bval).val)
            {
              return this.enabled(acts, s0, s1, cm);
            }
            return null;
          }
        }

        switch (opcode) {
        case OPCODE_aa: // AngleAct <A>_e
          {
        	  ActionItemList acts1 = (ActionItemList) acts.cons(args[1], c, cm, IActionItemList.CHANGED);
            return this.enabled(args[0], acts1, c, s0, s1, cm);
          }
        case OPCODE_be: // BoundedExists
          {
            SemanticNode body = args[0];
            ContextEnumerator Enum = this.contexts(pred, c, s0, s1, EvalControl.Enabled, cm);
            Context c1;
            while ((c1 = Enum.nextElement()) != null)
            {
              TLCState s2 = this.enabled(body, acts, c1, s0, s1, cm);
              if (s2 != null) {
                return s2;
              }
            }
            return null;
          }
        case OPCODE_bf: // BoundedForall
          {
            SemanticNode body = args[0];
            ContextEnumerator Enum = this.contexts(pred, c, s0, s1, EvalControl.Enabled, cm);
            Context c1 = Enum.nextElement();
            if (c1 == null)
            {
              return this.enabled(acts, s0, s1, cm);
            }
            ActionItemList acts1 = acts;
            Context c2;
            while ((c2 = Enum.nextElement()) != null)
            {
              acts1 = (ActionItemList) acts1.cons(body, c2, cm, IActionItemList.PRED);
            }
            return this.enabled(body, acts1, c1, s0, s1, cm);
          }
        case OPCODE_case: // Case
          {
            SemanticNode other = null;
            for (int i = 0; i < alen; i++)
            {
              OpApplNode pair = (OpApplNode) args[i];
              ExprOrOpArgNode[] pairArgs = pair.getArgs();
              if (pairArgs[0] == null)
              {
                other = pairArgs[1];
              } else
              {
                Value bval = this.eval(pairArgs[0], c, s0, s1, EvalControl.Enabled, cm);
                if (!(bval instanceof BoolValue))
                {
                  Assert.fail("In computing ENABLED, a non-boolean expression(" + bval.getKindString()
                          + ") was used as a guard condition" + " of a CASE.\n" + pairArgs[1], pairArgs[1], c);
                }
                if (((BoolValue) bval).val)
                {
                  return this.enabled(pairArgs[1], acts, c, s0, s1, cm);
                }
              }
            }
            if (other == null)
            {
              Assert.fail("In computing ENABLED, TLC encountered a CASE with no" + " conditions true.\n" + pred, pred, c);
            }
            return this.enabled(other, acts, c, s0, s1, cm);
          }
        case OPCODE_cl: // ConjList
        case OPCODE_land:
          {
            ActionItemList acts1 = acts;
            for (int i = alen - 1; i > 0; i--)
            {
              acts1 = (ActionItemList) acts1.cons(args[i], c, cm, i);
            }
            return this.enabled(args[0], acts1, c, s0, s1, cm);
          }
        case OPCODE_dl: // DisjList
        case OPCODE_lor:
          {
            for (int i = 0; i < alen; i++)
            {
              TLCState s2 = this.enabled(args[i], acts, c, s0, s1, cm);
              if (s2 != null) {
                return s2;
              }
            }
            return null;
          }
        case OPCODE_fa: // FcnApply
          {
            Value fval = this.eval(args[0], c, s0, s1, EvalControl.setKeepLazy(EvalControl.Enabled), cm); // KeepLazy does not interfere with EvalControl.Enabled in this.evalAppl
            final Value bval;
            if (fval instanceof FcnLambdaValue)
            {
              FcnLambdaValue fcn = (FcnLambdaValue) fval;
              FcnRcdValue rcd = fcn.fcnRcd;
              if (rcd == null)
              {
                Value argVal = this.eval(args[1], c, s0, s1, EvalControl.Enabled, cm); // EvalControl.Enabled passed on to nested this.evalAppl
                if (!(fcn.body instanceof LevelNode)
                    || Specs.getLevel((LevelNode) fcn.body, fcn.getCon(), false) < LevelNode.ActionLevel) {
                  bval = fcn.apply(argVal, EvalControl.Enabled);
                } else {
                  FcnLambdaValue.ExceptMatch match = fcn.matchExcepts(argVal);
                  if (match.isEmpty())
                  {
                    Context c1 = this.getFcnContext(fcn, args, argVal, c);
                    return this.enabled(fcn.body, acts, c1, s0, s1, cm);
                  }
                  bval = this.evalLazyFcnExcept(fcn, match, args, argVal, c, s0, s1, EvalControl.Enabled, cm);
                }
              }
              else
              {
                Value argVal = this.eval(args[1], c, s0, s1, EvalControl.Enabled, cm);
                bval = rcd.apply(argVal, EvalControl.Enabled); // EvalControl.Enabled not taken into account by any subclass of Applicable
              }
            }
            else if (fval instanceof FunctionValue)
            {
              FunctionValue fcn = (FunctionValue) fval;
              Value argVal = this.eval(args[1], c, s0, s1, EvalControl.Enabled, cm);
              bval = fcn.apply(argVal, EvalControl.Enabled); // EvalControl.Enabled not taken into account by any subclass of Applicable
            }
            else
            {
              Assert.fail("In computing ENABLED, a non-function (" + fval.getKindString()
                      + ") was applied as a function.\n" + pred, pred, c);
              return null;
            }
            if (!(bval instanceof BoolValue))
            {
              Assert.fail(EC.TLC_EXPECTED_EXPRESSION_IN_COMPUTING2, new String[] { "ENABLED", "boolean",
                      pred.toString() }, args[1], c);
            }
            if (!((BoolValue) bval).val) {
              return null;
            }
            return this.enabled(acts, s0, s1, cm);
          }
        case OPCODE_ite: // IfThenElse
          {
            Value guard = this.eval(args[0], c, s0, s1, EvalControl.Enabled, cm);
            if (!(guard instanceof BoolValue))
            {
              Assert.fail("In computing ENABLED, a non-boolean expression(" + guard.getKindString()
                      + ") was used as the guard condition" + " of an IF.\n" + pred, pred, c);
            }
            int idx = (((BoolValue) guard).val) ? 1 : 2;
            return this.enabled(args[idx], acts, c, s0, s1, cm);
          }
        case OPCODE_sa: // SquareAct [A]_e
          {
            TLCState s2 = this.enabled(args[0], acts, c, s0, s1, cm);
            if (s2 != null) {
              return s2;
            }
            return this.enabledUnchanged(args[1], acts, c, s0, s1, cm);
          }
        case OPCODE_te: // TemporalExists
        case OPCODE_tf: // TemporalForAll
          {
            Assert.fail("In computing ENABLED, TLC encountered temporal quantifier.\n" + pred, pred, c);
            return null; // make compiler happy
          }
        case OPCODE_uc: // UnboundedChoose
          {
            Assert.fail("In computing ENABLED, TLC encountered unbounded CHOOSE. "
                    + "Make sure that the expression is of form CHOOSE x \\in S: P(x).\n" + pred, pred, c);
            return null; // make compiler happy
          }
        case OPCODE_ue: // UnboundedExists
          {
            Assert.fail("In computing ENABLED, TLC encountered unbounded quantifier. "
                    + "Make sure that the expression is of form \\E x \\in S: P(x).\n" + pred, pred, c);
            return null; // make compiler happy
          }
        case OPCODE_uf: // UnboundedForall
          {
            Assert.fail("In computing ENABLED, TLC encountered unbounded quantifier. "
                    + "Make sure that the expression is of form \\A x \\in S: P(x).\n" + pred, pred, c);
            return null; // make compiler happy
          }
        case OPCODE_sf: // SF
          {
            Assert.fail(EC.TLC_ENABLED_WRONG_FORMULA, new String[]{ "SF", pred.toString()}, pred, c);
            return null; // make compiler happy
          }
        case OPCODE_wf: // WF
          {
            Assert.fail(EC.TLC_ENABLED_WRONG_FORMULA, new String[] { "WF", pred.toString() }, pred, c);
            return null; // make compiler happy
          }
        case OPCODE_box:
          {
            Assert.fail(EC.TLC_ENABLED_WRONG_FORMULA, new String[] { "[]", pred.toString() }, pred, c);
            return null; // make compiler happy
          }
        case OPCODE_diamond:
          {
            Assert.fail(EC.TLC_ENABLED_WRONG_FORMULA, new String[] { "<>", pred.toString() }, pred, c);
            return null; // make compiler happy
          }
        case OPCODE_unchanged:
          {
            return this.enabledUnchanged(args[0], acts, c, s0, s1, cm);
          }
        case OPCODE_eq:
          {
            SymbolNode var = this.getPrimedVar(args[0], c, true);
            if (var == null)
            {
              Value bval = this.eval(pred, c, s0, s1, EvalControl.Enabled, cm);
              if (!((BoolValue) bval).val) {
                return null;
              }
            } else
            {
              UniqueString varName = var.getName();
              IValue lval = s1.lookup(varName);
              Value rval = this.eval(args[1], c, s0, s1, EvalControl.Enabled, cm);
              if (lval == null)
              {
                TLCState s2 = s1.bind(var, rval);
                return this.enabled(acts, s0, s2, cm);
              } else
              {
                if (!lval.equals(rval)) {
                  return null;
                }
              }
            }
            return this.enabled(acts, s0, s1, cm);
          }
        case OPCODE_implies:
          {
            Value bval = this.eval(args[0], c, s0, s1, EvalControl.Enabled, cm);
            if (!(bval instanceof BoolValue))
            {
              Assert.fail("While computing ENABLED of an expression of the form" + " P => Q, P was "
                      + bval.getKindString() + ".\n" + pred, pred, c);
            }
            if (((BoolValue) bval).val)
            {
              return this.enabled(args[1], acts, c, s0, s1, cm);
            }
            return this.enabled(acts, s0, s1, cm);
          }
        case OPCODE_cdot:
          {
				if (Boolean.getBoolean(CDOT_KEY)) {
					// ENABLED:
					// s -(A \cdot B)-> u  <=>  s -A-> t -B-> u
					TLCState t = s0.copyWith(s1);
					final StateVec iss = new StateVec(0);
					this.getNextStates(Action.UNKNOWN, args[0], ActionItemList.Empty, c, s0, t, iss, cm);
					final int sz = iss.size();
					for (int i = 0; i < sz; i++) {
						t = iss.elementAt(i);
						final TLCState s2 = this.enabled(args[1], acts, c, t, s1, cm);
						if (s2 != null) {
							return s2;
						}
					}
					return null;
				} else {
					Assert.fail(
							"The current version of TLC does not support action composition.  An incomplete implementation can be enabled via the tlc2.tool.impl.Tool.cdot=true java property.",
							pred, c);
					return null; // make compiler happy
				}
	          }
        case OPCODE_leadto:
          {
            Assert.fail("In computing ENABLED, TLC encountered a temporal formula" + " (a ~> b).\n" + pred, pred, c);
            return null; // make compiler happy
          }
        case OPCODE_arrow:
          {
            Assert.fail("In computing ENABLED, TLC encountered a temporal formula" + " (a -+-> formula).\n" + pred, pred, c);
            return null; // make compiler happy
          }
        case OPCODE_subseteq: // x' \subseteq S; code largely adapted from OPCODE_in
          {
            SymbolNode var = this.getPrimedVar(args[0], c, true);
            if (var == null)
            {
                Value bval = this.eval(pred, c, s0, s1, EvalControl.Enabled, cm);
                if (!((BoolValue) bval).val) {
                  return null;
                }
            } else
            {
              UniqueString varName = var.getName();
              Value lval = (Value) s1.lookup(varName);
              Value rset = this.eval(args[1], c, s0, s1, EvalControl.Enabled, cm);
              SubsetValue rval = (SubsetValue)setSource(args[1], new SubsetValue(rset, cm));
              if (lval == null)
              {
                ValueEnumeration Enum = rval.elements();
                Value val;
                while ((val = Enum.nextElement()) != null)
                {
                  TLCState s2 = s1.bind(var, val);
                  s2 = this.enabled(acts, s0, s2, cm);
                  if (s2 != null) {
                    return s2;
                  }
                }
                return null;
              } else
              {
                if (!rval.member(lval)) {
                  return null;
                }
              }
            }
            return this.enabled(acts, s0, s1, cm);
          }
        case OPCODE_in:
          {
            SymbolNode var = this.getPrimedVar(args[0], c, true);
            if (var == null)
            {
                Value bval = this.eval(pred, c, s0, s1, EvalControl.Enabled, cm);
                if (!((BoolValue) bval).val) {
                  return null;
                }
            } else
            {
              UniqueString varName = var.getName();
              Value lval = (Value) s1.lookup(varName);
              Value rval = this.eval(args[1], c, s0, s1, EvalControl.Enabled, cm);
              if (lval == null)
              {
                if (!(rval instanceof Enumerable))
                {
                  Assert.fail("The right side of \\IN is not enumerable.\n" + pred, pred, c);
                }
                ValueEnumeration Enum = ((Enumerable) rval).elements();
                Value val;
                while ((val = Enum.nextElement()) != null)
                {
                  TLCState s2 = s1.bind(var, val);
                  s2 = this.enabled(acts, s0, s2, cm);
                  if (s2 != null) {
                    return s2;
                  }
                }
                return null;
              } else
              {
                if (!rval.member(lval)) {
                  return null;
                }
              }
            }
            return this.enabled(acts, s0, s1, cm);
          }
        // The following case added by LL on 13 Nov 2009 to handle subexpression names.
        case OPCODE_nop:
          {
            return this.enabled(args[0], acts, c, s0, s1, cm);
          }

        default:
          {
            // We handle all the other builtin operators here.
            Value bval = this.eval(pred, c, s0, s1, EvalControl.Enabled, cm);
            if (!(bval instanceof BoolValue))
            {
              Assert.fail(EC.TLC_EXPECTED_EXPRESSION_IN_COMPUTING, new String[] { "ENABLED", "boolean",
                      bval.toString(), pred.toString() }, pred, c);
            }
            if (((BoolValue) bval).val)
            {
              return this.enabled(acts, s0, s1, cm);
            }
            return null;
          }
        }
  }

  protected abstract TLCState enabledUnchanged(SemanticNode expr, ActionItemList acts,
                                          Context c, TLCState s0, TLCState s1, CostModel cm);
  
  protected final TLCState enabledUnchangedImpl(SemanticNode expr, ActionItemList acts,
            Context c, TLCState s0, TLCState s1, CostModel cm) {
	    if (coverage) {cm = cm.get(expr);}
        SymbolNode var = this.getVar(expr, c, true, toolId);
        if (var != null) {
          // a state variable, e.g. UNCHANGED var1
          UniqueString varName = var.getName();
          Value v0 = this.eval(expr, c, s0, s1, EvalControl.Enabled, cm);
          IValue v1 = s1.lookup(varName);
          if (v1 == null) {
            s1 = s1.bind(var, v0);
            return this.enabled(acts, s0, s1, cm);
          }
          if (v1.equals(v0)) {
            return this.enabled(acts, s0, s1, cm);
          }
          MP.printWarning(EC.TLC_UNCHANGED_VARIABLE_CHANGED, new String[]{varName.toString() , expr.toString()});
          return null;
        }

        if (expr instanceof OpApplNode) {
          OpApplNode expr1 = (OpApplNode)expr;
          ExprOrOpArgNode[] args = expr1.getArgs();
          int alen = args.length;
          SymbolNode opNode = expr1.getOperator();
          UniqueString opName = opNode.getName();
          int opcode = BuiltInOPs.getOpCode(opName);

          if (opcode == OPCODE_tup) {
            // a tuple, e.g. UNCHANGED <<var1, var2>>
            if (alen != 0) {
              ActionItemList acts1 = acts;
              for (int i = 1; i < alen; i++) {
                acts1 = (ActionItemList) acts1.cons(args[i], c, cm, IActionItemList.UNCHANGED);
              }
              return this.enabledUnchanged(args[0], acts1, c, s0, s1, cm);
            }
            return this.enabled(acts, s0, s1, cm);
          }

          if (opcode == 0 && alen == 0) {
            // a 0-arity operator:
            Object val = this.lookup(opNode, c, false);

            if (val instanceof LazyValue) {
              LazyValue lv = (LazyValue)val;
              return this.enabledUnchanged(lv.expr, acts, lv.con, s0, s1, cm);
            }
            else if (val instanceof OpDefNode) {
              return this.enabledUnchanged(((OpDefNode)val).getBody(), acts, c, s0, s1, cm);
            }
            else if (val == null) {
              Assert.fail("In computing ENABLED, TLC found the undefined identifier\n" +
                          opName + " in an UNCHANGED expression at\n" + expr, expr ,c);
            }
            return this.enabled(acts, s0, s1, cm);
          }
        }

        final Value v0 = this.eval(expr, c, s0, TLCState.Empty, EvalControl.Enabled, cm);
        // We are in ENABLED and primed but why pass only primed? This appears to
        // be the only place where we call eval from the ENABLED scope without
        // additionally passing EvalControl.Enabled. Not passing Enabled allows a 
        // cached LazyValue could be used (see comments above on line 1384).
        // 
        // The current scope is a nested UNCHANGED in an ENABLED and evaluation is set
        // to primed. However, UNCHANGED e equals e' = e , so anything primed in e
        // becomes double-primed in ENABLED UNCHANGED e. This makes it illegal TLA+
        // which is rejected by SANY's level checking. A perfectly valid spec - where
        // e is not primed - but that also causes this code path to be taken is 23 below:
        // 
        // -------- MODULE 23 ---------
        // VARIABLE t
        // op(var) == var
        // Next == /\ (ENABLED (UNCHANGED op(t)))
        //         /\ (t'= t)
        // Spec == (t = 0) /\ [][Next]_t
        // ============================
        // 
        // However, spec 23 causes the call to this.eval(...) below to throw an
        // EvalException either with EvalControl.Primed. The exception's message is
        // "In evaluation, the identifier t is either undefined or not an operator."
        // indicating that this code path is buggy.
        // 
        // If this bug is ever fixed to make TLC accept spec 23, EvalControl.Primed
        // should likely be rewritten to EvalControl.setPrimed(EvalControl.Enabled)
        // to disable reusage of LazyValues on line ~1384 above.
		final Value v1 = this.eval(expr, c, s1, TLCState.Empty, EvalControl.Primed, cm);
        if (!v0.equals(v1)) {
          return null;
        }
        return this.enabled(acts, s0, s1, cm);
  }

  /* This method determines if the action predicate is valid in (s0, s1). */
  @Override
  public final boolean isValid(Action act, TLCState s0, TLCState s1) {
    Value val = this.eval(act.pred, act.con, s0, s1, EvalControl.Clear, act.cm);
    if (!(val instanceof BoolValue)) {
      Assert.fail(EC.TLC_EXPECTED_VALUE, new String[]{"boolean", act.pred.toString()}, act.pred, act.con);
    }
    return ((BoolValue)val).val;
  }

  /* Returns true iff the predicate is valid in the state. */
  @Override
  public boolean isValid(Action act, TLCState state) {
    return this.isValid(act, state, TLCState.Empty);
  }

  /* Returns true iff the predicate is valid in the state. */
  @Override
  public final boolean isValid(Action act) {
    return this.isValid(act, TLCState.Empty, TLCState.Empty);
  }

    @Override
	public boolean isValid(ExprNode expr, Context ctxt) {
	    IValue val = this.eval(expr, ctxt, TLCState.Empty, TLCState.Empty, // sTLA+
	    		EvalControl.Const, CostModel.DO_NOT_RECORD);
	    if (!(val instanceof BoolValue)) {
	      Assert.fail(EC.TLC_EXPECTED_VALUE, new String[]{"boolean", expr.toString()}, expr);
	    }
	    return ((BoolValue)val).val;
	}

  @Override
  public final boolean isValid(ExprNode expr) {
	  return isValid(expr, Context.Empty);
  }

  public boolean isValidAssumption(ExprNode assumption) {
	  return isValid(assumption);
  }
  
  @Override
  public final int checkAssumptions() {
      final ExprNode[] assumps = getAssumptions();
      final boolean[] isAxiom = getAssumptionIsAxiom();
      for (int i = 0; i < assumps.length; i++)
      {
          try
          {
              if ((!isAxiom[i]) && !isValidAssumption(assumps[i]))
              {
                  return MP.printError(EC.TLC_ASSUMPTION_FALSE, assumps[i].toString());
              }
          } catch (final Exception e)
          {
              // Assert.printStack(e);
              return MP.printError(EC.TLC_ASSUMPTION_EVALUATION_ERROR,
                      new String[] { assumps[i].toString(), e.getMessage() });
          }
      }
      return EC.NO_ERROR;
  }

	@Override
	public final int checkPostCondition() {
		return checkPostConditionWithContext(Context.Empty);
	}

	@Override
	public final int checkPostConditionWithCounterExample(final IValue value) {
		final SymbolNode def = getCounterExampleDef();
		if (def == null) {
			// TLCExt!CounterExample does not appear anywhere in the spec.
			return checkPostCondition();
		}
		final Context ctxt = Context.Empty.cons(def, value);
		return checkPostConditionWithContext(ctxt);
	}

	private final int checkPostConditionWithContext(final Context ctxt) {
		// User request: http://discuss.tlapl.us/msg03658.html
		final Action[] postConditions = getPostConditionSpecs();
		for (int i = 0; i < postConditions.length; i++) {
			final Action pc = postConditions[i];
			try {
				// Cast is safe: postconditions are constant-level operator bodies (OpDefNode.getBody()),
			    // which are always ExprNode instances.
			    if (!isValid((ExprNode) pc.pred, ctxt)) {
					// A PossibleAction checks a single predicate and reports the user's name
					// and location for it, so this names an unwitnessed predicate even when
					// the record of counts that _CheckName printed omits it entirely.  Since
					// the loop returns here, only the first unwitnessed predicate is named.
					final int errorCode = pc instanceof PossibleAction ? EC.TLC_POSSIBLE_UNWITNESSED
							: EC.TLC_POSTCONDITION_FALSE;
					return MP.printError(errorCode,
							new String[] { pc.getNameOfDefault(), pc.getPred().toString() });
				}
			} catch (Exception e) {
				return MP.printError(EC.TLC_POSTCONDITION_EVALUATION_ERROR,
						new String[] { pc.getNameOfDefault(), pc.getPred().toString(), e.getMessage() });
			}
		}
		// The PostCheckAssumption/PostCondition cannot be stated as an ordinary
		// invariant
		// with the help of TLCSet/Get because the invariant will only be evaluated for
		// distinct states, but we want it to be evaluated after state-space exploration
		// finished. Hacking away with TLCGet("queue") = 0 doesn't work because the
		// queue
		// can be empty during the evaluation of the next-state relation when a worker
		// dequeues
		// the last state S, that has more successor states.
		return EC.NO_ERROR;
	}
  
    /* Reconstruct the initial state whose fingerprint is fp. */
	@Override
	public final TLCStateInfo getState(final long fp) {
		// sTLA+: if code has made the initial states, the first one of a trace is known, and nobody can notice that not all of them are made again
		// (An ALIAS or a POSTCONDITION can show whether a function in it has been listed. TLC has not listed it here.)
		final TLCState first = this.hasAlias() || !this.getModelConfig().getPostConditions().isEmpty() ? null : stla.spec.Run.first(this, fp);
		if (first != null) {
			final TLCStateInfo known = new TLCStateInfo(first);
			known.fp = fp;
			return known;
		}
		class InitStateSelectorFunctor implements IStateFunctor {
			private final long fp;
			public TLCState state;
			public InitStateSelectorFunctor(long fp) {
				this.fp = fp;
			}
			@Override
			public Object addElement(TLCState state) {
				if (state == null) {
					return null;
				} else if (this.state != null) {
					// Always return the first match found. Do not let later matches override
					// this.state. This is in line with the original implementation that called
					// getInitStates().
					return null;
				} else if (fp == state.fingerPrint()) {
					this.state = state;
					// TODO Stop generation of initial states preemptively. E.g. make the caller of
					// addElement check for a special return value such as this (the functor).
				}
				return null;
			}
		}
		// Registry a selector that extract out of the (possibly) large set of initial
		// states the one identified by fp. The functor pattern has the advantage
		// compared to this.getInitStates(), that it kind of streams the initial states
		// to the functor whereas getInitStates() stores _all_ init states in a set
		// which is traversed afterwards. This is also consistent with
		// ModelChecker#DoInitFunctor. Using the functor pattern for the processing of
		// init states in ModelChecker#doInit but calling getInitStates() here results
		// in a bug during error trace generation when the set of initial states is too
		// large for getInitStates(). Earlier TLC would have refused to run the model
		// during ModelChecker#doInit.
		final InitStateSelectorFunctor functor = new InitStateSelectorFunctor(fp);
		this.getInitStates(functor);
		final TLCState state = functor.state;
		if (state != null) {
			assert state.isInitial();
			final TLCStateInfo info = new TLCStateInfo(state);
			info.fp = fp;
			return info;
		}
		return null;
	}

  /**
	 * Reconstruct the next state of state s whose fingerprint is fp.
	 *
	 * @return Returns the TLCState wrapped in TLCStateInfo. TLCStateInfo stores
	 *         the stateNumber (relative to the given sinfo) and a pointer to
	 *         the predecessor.
	 */
  @Override
  public final TLCStateInfo getState(long fp, TLCStateInfo sinfo) {
    final TLCStateInfo tlcStateInfo = getState(fp, sinfo.state);
    if (tlcStateInfo == null) {
      throw new EvalException(EC.TLC_FAILED_TO_RECOVER_NEXT);
    }
    tlcStateInfo.stateNumber = sinfo.stateNumber + 1;
    tlcStateInfo.fp = fp;
    return tlcStateInfo;
  }

  /* Reconstruct the next state of state s whose fingerprint is fp. */
  @Override
  public final TLCStateInfo getState(long fp, TLCState s) {
	  IdThread.setCurrentState(s);
    for (int i = 0; i < this.actions.length; i++) {
      Action curAction = this.actions[i];
      StateVec nextStates = this.getNextStates(curAction, s);
      for (int j = 0; j < nextStates.size(); j++) {
        TLCState state = nextStates.elementAt(j);
        long nfp = state.fingerPrint();
        if (fp == nfp) {
        	state.setPredecessor(s);
        	assert !state.isInitial();
          return new TLCStateInfo(state, curAction);
        }
      }
    }
    return null;
  }

  /* Reconstruct the info for s1.   */
  @Override
  public final TLCStateInfo getState(TLCState s1, TLCState s) {
	  IdThread.setCurrentState(s);
    for (int i = 0; i < this.actions.length; i++) {
      Action curAction = this.actions[i];
      StateVec nextStates = this.getNextStates(curAction, s);
      for (int j = 0; j < nextStates.size(); j++) {
        TLCState state = nextStates.elementAt(j);
        try {
        	if (s1.equals(state)) {
        		state.setPredecessor(s);
        		assert !state.isInitial();
        		return new TLCStateInfo(state, curAction);
        	}
        } catch (TLCRuntimeException e) {
          // s might have two or more successors, whose values are incomparable to the
          // values of s1 (https://github.com/tlaplus/tlaplus/issues/743). Assume s
          // to equal <<"foo", 3>> and its two successor states t1 to equal <<"foo", 4>>
          // and t2 to equal <<TRUE, 5>>. t1 and s1 equal to <<TRUE, 5>> are incomparable. 
          // and t2 to equal <<TRUE, 5>>. t1 and s1 equal to <<TRUE, 5>> are incomparable. 
          // Next ==
          // \/ /\ x' = "foo"
          //    /\ y' = y + 1
          // \/ /\ x' = TRUE
          //    /\ y' = y + 2
        	continue;
        }
      }
    }
    return null;
  }

  /* Return the set of all permutations under the symmetry assumption. */
  @Override
  public final IMVPerm[] getSymmetryPerms() {
    final String name = this.config.getSymmetry();
    if (name.length() == 0) { return null; }
    final Object symm = this.unprocessedDefns.get(name);
    if (symm == null) {
      Assert.fail(EC.TLC_CONFIG_SPECIFIED_NOT_DEFINED, new String[] { "symmetry function", name});
    }
    if (!(symm instanceof OpDefNode)) {
      Assert.fail("The symmetry function " + name + " must specify a set of permutations.");
    }
    final OpDefNode opDef = (OpDefNode)symm;
    // This calls tlc2.module.TLC.Permutations(Value) and returns a Value of |fcns|
    // = n! where n is the capacity of the symmetry set.
    final IValue fcns = this.eval(opDef.getBody(), Context.Empty, TLCState.Empty, CostModel.DO_NOT_RECORD);
    if (!(fcns instanceof Enumerable) || !(fcns instanceof SetEnumValue)) {
      Assert.fail("The symmetry operator must specify a set of functions.", opDef.getBody());
    }
    final List<Value> values = ((SetEnumValue)fcns).elements().all();
    for (final Value v : values) {
    	if (!(v instanceof FcnRcdValue)) {
    		Assert.fail("The symmetry values must be function records.", opDef.getBody());
    	}
    }
    final ExprOrOpArgNode[] argNodes = ((OpApplNode)opDef.getBody()).getArgs();
    // In the case where the config defines more than one set which is symmetric, they will pass through the
    //		enumerable size() check even if they are single element sets
    final StringBuilder cardinalityOneSetList = new StringBuilder();
    int offenderCount = 0;
    if (argNodes.length >= values.size()) {
    	// If equal, we have as many values as we have permuted sets => we have all 1-element sets;
    	//		if greater than, then we have a heterogenous cardinality of sets, including 0 element sets.
    	for (final ExprOrOpArgNode node : argNodes) {
			addToSubTwoSizedSymmetrySetList(node, cardinalityOneSetList);
			offenderCount++;
    	}
    }
    
    final IMVPerm[] subgroup;
    if (offenderCount == 0) {
        subgroup = MVPerms.permutationSubgroup((Enumerable)fcns);
        final HashSet<ModelValue> subgroupMembers = new HashSet<>();
        for (final IMVPerm imvp : subgroup) {
        	if (imvp instanceof MVPerm) { // should always be the case
        		subgroupMembers.addAll(((MVPerm)imvp).getAllModelValues());
        	}
        }
        for (final ExprOrOpArgNode node : argNodes) {
        	final SetEnumValue enumValue = getSetEnumValueFromArgumentNode(node);
        	
        	if (enumValue != null) {
        		final ValueEnumeration ve = enumValue.elements();
        		
        		boolean found = false;
        		Value v;
        		while ((v = ve.nextElement()) != null) {
        			if ((v instanceof ModelValue) && subgroupMembers.contains(v)) {
        				found = true;
        				break;
        			}
        		}
        		
        		if (!found) {
    				addToSubTwoSizedSymmetrySetList(node, cardinalityOneSetList);
    				offenderCount++;
        		}
        	}
        }
    } else {
    	subgroup = null;
    }
    
    if (offenderCount > 0) {
      final String plurality = (offenderCount > 1) ? "s" : "";
      final String antiPlurality = (offenderCount > 1) ? "" : "s";
      final String toHaveConjugation = (offenderCount > 1) ? "have" : "has";
      
      MP.printWarning(EC.TLC_SYMMETRY_SET_TOO_SMALL,
    		  	  	  new String[] { plurality, cardinalityOneSetList.toString(), toHaveConjugation, antiPlurality });
    }
    
    return subgroup;
  }
  
  /**
   * Teases the original spec name for the set out of node and appends it to the {@code StringBuilder} instance.
   */
  private void addToSubTwoSizedSymmetrySetList(final ExprOrOpArgNode node, final StringBuilder cardinalityOneSetList) {
		final SyntaxTreeNode tn = (SyntaxTreeNode)node.getTreeNode();
		final String image = tn.getHumanReadableImage();
		final String alias;
	    if (image.startsWith(TLAConstants.BuiltInOperators.PERMUTATIONS)) {
		  final int imageLength = image.length();
		  alias = image.substring((TLAConstants.BuiltInOperators.PERMUTATIONS.length() + 1),
				  						  (imageLength - 1));
	    } else {
	    	alias = image;
	    }
		final String specDefinitionName = this.config.getOverridenSpecNameForConfigName(alias);
		final String displayDefinition = (specDefinitionName != null) ? specDefinitionName : alias;
		
		if (cardinalityOneSetList.length() > 0) {
			cardinalityOneSetList.append(", and ");
		}

		cardinalityOneSetList.append(displayDefinition);
  }
  
  /**
   * @param node
   * @return if the node represents a permutation, this will return the {@link SetEnumValue} instance contains its
   * 					model values
   */
  private SetEnumValue getSetEnumValueFromArgumentNode(final ExprOrOpArgNode node) {
	  if (node instanceof OpApplNode) {
		  final OpApplNode permutationNode = (OpApplNode)node;
		  if (permutationNode.getOperator() instanceof OpDefNode) {
			  final OpDefNode operator = (OpDefNode)permutationNode.getOperator();
			  if (TLAConstants.BuiltInOperators.PERMUTATIONS.equals(operator.getName().toString())) {
				  final ExprOrOpArgNode[] operands = permutationNode.getArgs();
				  if ((operands.length == 1)
						  && (operands[0] instanceof OpApplNode)
						  && (((OpApplNode)operands[0]).getOperator() instanceof OpDefOrDeclNode)) {
					  final Object o = ((OpDefOrDeclNode)((OpApplNode)operands[0]).getOperator()).getToolObject(toolId);
					  
					  if (o instanceof SetEnumValue) {
						  return (SetEnumValue)o;
					  }
				  }
			  }
		  }
	  }

	  return null;
  }

  @Override
  public final boolean hasSymmetry() {
    if (this.config == null) {
      return false;
    }
    final String name = this.config.getSymmetry();
    return name.length() > 0;
  }
  @Override
  public final Context getFcnContext(IFcnLambdaValue fcn, ExprOrOpArgNode[] args,
          Context c, TLCState s0, TLCState s1,
          final int control) {
	  return getFcnContext(fcn, args, c, s0, s1, control, CostModel.DO_NOT_RECORD);
  }

  @Override
  public final Context getFcnContext(IFcnLambdaValue fcn, ExprOrOpArgNode[] args,
                                     Context c, TLCState s0, TLCState s1,
                                     final int control, CostModel cm) {
    Value argVal = this.eval(args[1], c, s0, s1, control, cm);
    return this.getFcnContext(fcn, args, argVal, c);
  }

  @Override
  public final Context getFcnContext(IFcnLambdaValue fcn, ExprOrOpArgNode[] args,
                                     IValue argVal, Context c) {
    return this.getFcnContext(fcn, args, (Value) argVal, c);
  }

  private final Value evalLazyFcnExcept(FcnLambdaValue fcn, FcnLambdaValue.ExceptMatch match,
                                        ExprOrOpArgNode[] args, Value argVal, Context c,
                                        TLCState s0, TLCState s1, final int control, CostModel cm) {
    if (match.replacement != null) {
      return match.applyTo(null);
    }
    Context c1 = this.getFcnContext(fcn, args, argVal, c);
    Value base = this.eval(fcn.body, c1, s0, s1, control, cm);
    return match.applyTo(base);
  }

  private final Context getFcnContext(IFcnLambdaValue fcn, ExprOrOpArgNode[] args,
                                      Value argVal, Context c) {
    Context fcon = fcn.getCon();
    int plen = fcn.getParams().length();
    FormalParamNode[][] formals = fcn.getParams().getFormals();
    Value[] domains = (Value[]) fcn.getParams().getDomains();
    boolean[] isTuples = fcn.getParams().isTuples();

    if (plen == 1) {
      if (!domains[0].member(argVal)) {
        Assert.fail("In applying the function\n" + Values.ppr(fcn.toString()) +
                    ",\nthe first argument is:\n" + Values.ppr(argVal.toString()) +
                    "which is not in its domain.\n" + args[0], args[0], c);
      }
      if (isTuples[0]) {
        FormalParamNode[] ids = formals[0];
        TupleValue tv = (TupleValue) argVal.toTuple();
        if (tv == null || argVal.size() != ids.length) {
          Assert.fail("In applying the function\n" + Values.ppr(this.toString()) +
                      ",\nthe argument is:\n" + Values.ppr(argVal.toString()) +
                      "which does not match its formal parameter.\n" + args[0], args[0], c);
        }
        Value[] elems = tv.elems;
        for (int i = 0; i < ids.length; i++) {
          fcon = fcon.cons(ids[i], elems[i]);
        }
      }
      else {
        fcon = fcon.cons(formals[0][0], argVal);
      }
    }
    else {
      TupleValue tv = (TupleValue) argVal.toTuple();
      if (tv == null) {
        Assert.fail("Attempted to apply a function to an argument not in its" +
                    " domain.\n" + args[0], args[0], c);
      }
      int argn = 0;
      Value[] elems = tv.elems;
      for (int i = 0; i < formals.length; i++) {
        FormalParamNode[] ids = formals[i];
        Value domain = domains[i];
        if (isTuples[i]) {
          if (!domain.member(elems[argn])) {
            Assert.fail("In applying the function\n" + Values.ppr(fcn.toString()) +
                        ",\nthe argument number " + (argn+1) + " is:\n" +
                        Values.ppr(elems[argn].toString()) +
                        "\nwhich is not in its domain.\n" + args[0], args[0], c);
          }
          TupleValue tv1 = (TupleValue) elems[argn++].toTuple();
          if (tv1 == null || tv1.size() != ids.length) {
            Assert.fail("In applying the function\n" + Values.ppr(fcn.toString()) +
                        ",\nthe argument number " + argn + " is:\n" +
                        Values.ppr(elems[argn-1].toString()) +
                        "which does not match its formal parameter.\n" + args[0], args[0], c);
          }
          Value[] avals = tv1.elems;
          for (int j = 0; j < ids.length; j++) {
            fcon = fcon.cons(ids[j], avals[j]);
          }
        }
        else {
          for (int j = 0; j < ids.length; j++) {
            if (!domain.member(elems[argn])) {
              Assert.fail("In applying the function\n" + Values.ppr(fcn.toString()) +
                          ",\nthe argument number " + (argn+1) + " is:\n" +
                          Values.ppr(elems[argn].toString()) +
                          "which is not in its domain.\n" + args[0], args[0], c);
            }
            fcon = fcon.cons(ids[j], elems[argn++]);
          }
        }
      }
    }
    return fcon;
  }

  @Override
  public final IContextEnumerator contexts(OpApplNode appl, Context c, TLCState s0,
          TLCState s1, final int control) {
	  return contexts(appl, c, s0, s1, control, CostModel.DO_NOT_RECORD);
  }

  /* A context enumerator for an operator application. */
  public final ContextEnumerator contexts(OpApplNode appl, Context c, TLCState s0,
                                          TLCState s1, final int control, CostModel cm) {
    return contexts(Ordering.NORMALIZED, appl, c, s0, s1, control, cm);
  }

	public final ContextEnumerator contexts(Ordering ordering, OpApplNode appl, Context c, TLCState s0, TLCState s1, final int control,
			CostModel cm) {
		FormalParamNode[][] formals = appl.getBdedQuantSymbolLists();
	    boolean[] isTuples = appl.isBdedQuantATuple();
	    ExprNode[] domains = appl.getBdedQuantBounds();
	
	    int flen = formals.length;
	    int alen = 0;
	    for (int i = 0; i < flen; i++) {
	      alen += (isTuples[i]) ? 1 : formals[i].length;
	    }
	    Object[] vars = new Object[alen];
	    ValueEnumeration[] enums = new ValueEnumeration[alen];
	    int idx = 0;
	    for (int i = 0; i < flen; i++) {
	      Value boundSet = this.eval(domains[i], c, s0, s1, control, cm);
	      if (!(boundSet instanceof Enumerable)) {
	        Assert.fail(boundSet.getNonEnumerableErrorMsg(domains[i]), domains[i], c);
	      }
	      FormalParamNode[] farg = formals[i];
	      if (isTuples[i]) {
	        vars[idx] = farg;
	        enums[idx++] = ((Enumerable)boundSet).elements(ordering);
	      }
	      else {
	        for (int j = 0; j < farg.length; j++) {
	          vars[idx] = farg[j];
	          enums[idx++] = ((Enumerable)boundSet).elements(ordering);
	        }
	      }
	    }
	    return new ContextEnumerator(vars, enums, c);
	}

    // These three are expected by implementing the {@link ITool} interface; they used
    //		to mirror exactly methods that our parent class ({@link Spec}) implemented
    //		however those methods have changed signature with refactoring done for 
    //		Issue #393
	@Override
	public Context getOpContext(OpDefNode odn, ExprOrOpArgNode[] args, Context ctx, boolean b) {
		return getOpContext(odn, args, ctx, b, toolId);
	}
	
	@Override
	public Object lookup(SymbolNode opNode, Context con, boolean b) {
		return lookup(opNode, con, b, toolId);
	}
	
	@Override
	public Object getVal(ExprOrOpArgNode expr, Context con, boolean b) {
		return getVal(expr, con, b, toolId);
	}

	public static boolean isProbabilistic() {
		return PROBABILISTIC;
	}
}
