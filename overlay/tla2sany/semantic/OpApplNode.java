// Copyright (c) 2003 Compaq Corporation.  All rights reserved.
// Portions Copyright (c) 2003 Microsoft Corporation.  All rights reserved.
package tla2sany.semantic;

// last modified on Wed  4 March 2009 at 18:58:31 PST by lamport

/***************************************************************************
* Modified on 4 Jul 2007 to change the introduced bound symbols from       *
* OpDeclNodes to FormalParamNodes.                                         *
*                                                                          *
* Note: Level checking uses the fact that the only TLA+ operators that     *
* introduce bound symbols are built-ins, and that the only ones that       *
* introduce bound symbols with non-constant level are \AA and \EE, which   *
* always produce a node of level TemporalLevel.  Hence the levels of       *
* the bound symbols are irrelevant in computing the node's level.          *
***************************************************************************/

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.List;
import java.util.TreeSet;
import java.util.function.BiPredicate;

import org.w3c.dom.Document;
import org.w3c.dom.Element;

import tla2sany.explorer.ExploreNode;
import tla2sany.explorer.ExplorerVisitor;
import tla2sany.parser.Plain;
import tla2sany.parser.SyntaxTreeNode;
import tla2sany.st.TreeNode;
import tla2sany.utilities.Strings;
import tla2sany.xml.SymbolContext;
import tlc2.tool.BuiltInOPs;
import tlc2.value.ITupleValue;
import tlc2.value.IValue;
import tlc2.value.Values;
import util.UniqueString;

/**
 * OpApplNodes represent all kinds of operator applications in TLA+,
 * including the application of builtin
 * ors and user-defined
 * operators, operators with a variable number of arguments or a fixed
 * number (including, of course, 0), and including quantifiers and
 * choose, which involve bound variables with or without bounding sets.
 *
 * We distinguish three different uses of OpApplNode:
 *  o Basic case: getOperator, getArgs, setArgs
 *  o unbounded parameters: getOperator, getArgs, setArgs,
 *                          getUnbdedQuantSymbols, isUnbdedQuantATuple
 *  o messy kind: getOperator, getArgs, setArgs, getBdedQuantSymbolLists,
 *                isBdedQuantATuple, getBdedQuantBounds
 */
public class OpApplNode extends ExprNode implements ExploreNode {

  protected SymbolNode        operator;
     // operator being applied to the operands
  protected ExprOrOpArgNode[] operands; // sTLA+: null for a piece of plain data as long as nobody has asked for its parts, see `parts`
     // the operands. For an op with no operands
     //   this is a zero-length array

  /** sTLA+: whether TLC would make a set for it that nobody else sees, see `tlc2.tool.impl.Loops`. */ public byte loop;
  /** sTLA+: for a piece of plain data 1, and as soon as the numbers and strings in it have their values for a tool, the number of that tool and 2 more. */ private byte piece;
  private static final ExprNode[] NO_RANGES = new ExprNode[0];

  /** sTLA+: a tuple, a set or a record in which nothing but plain values stands, see `Plain`. It takes the numbers of all nodes in it: its own one is the last. */
  OpApplNode(final SymbolNode op, final Plain p) { super(OpApplKind, p, take(p.nodes) + p.nodes - 1); this.operator = op; this.piece = 1; this.ranges = NO_RANGES; if (Plain.OPEN) this.parts(); }
  private OpApplNode(final SymbolNode op, final ExprOrOpArgNode[] l, final TreeNode stn, final int number) { super(OpApplKind, stn, number); this.operator = op; this.ranges = NO_RANGES; this.operands = l; }

  /** sTLA+: the text of a piece of plain data, as long as nobody has asked for its parts; else null. */
  public final Plain plain() { return this.closed() ? (Plain) this.stn : null; }
  /** sTLA+: whether this is a piece of plain data, and nobody has asked for its parts yet. */
  public final boolean closed() { return this.operands == null && this.piece != 0; }
  /** sTLA+: `getArgs` for whoever knows that this is no piece of plain data without its parts, because of its operator or because somebody in front of it has asked. So the center of the evaluator stays as it was. Whoever is wrong about it gets null, and not a set without elements. */
  public final ExprOrOpArgNode[] args() { return this.operands; }
  /** sTLA+: whether this node stands for all records in it, see `ModuleNode.records`. */
  public final boolean piece() { return this.piece != 0; }
  /** sTLA+: whether the numbers and strings in it have their values for this tool. */
  public final boolean valued(final int tool) { return this.piece == tool + 2; }
  /** sTLA+: all numbers and strings in it have their values for this tool from now on. False if there are parts already: then whoever asks has to go through them. */
  public final synchronized boolean value(final int tool) { if (!this.closed() || tool > 100) return false; this.piece = (byte) (tool + 2); return true; }

  /** sTLA+: makes the parts of a piece of plain data, with the numbers, levels and values that they would have if they had always been there. Another thread can ask for them at any time without a lock. It either sees none and comes here, or all that is in them: the program puts such an array into its field with a compare-and-swap, after everything else (`replace` in `runtime/natives.blood`), and nobody gets to the parts but through it. */
  private ExprOrOpArgNode[] parts() {
    synchronized (this) {
      if (this.operands != null) return this.operands; final Maker m = new Maker(this.myUID - ((Plain) this.stn).nodes + 1, this.piece - 2, ((Plain) this.stn).symbols, Math.max(this.levelChecked, this.quick != 0 ? 1 : 0)); return this.operands = m.below(this.stn);
    }
  }
  private static final class Maker implements tla2sany.st.SyntaxTreeConstants {
    private int next; private final int tool, checked; private final Context symbols; Maker(final int first, final int tool, final Context c, final int checked) { this.next = first; this.tool = tool; this.symbols = c; this.checked = checked; }
    /** All that level checking would find out about a part is what each node has from the beginning: the level 0, and nothing in its sets. So it counts as checked, also by SANY's own check if that hasn't come here yet: another thread can be on the way with it. */
    private <T extends LevelNode> T made(final T x) { x.levelChecked = this.checked; return x; }
    ExprNode[] below(final TreeNode n) {
      final TreeNode[] h = n.heirs(); final ExprNode[] l = new ExprNode[(h.length - 1) / 2]; final boolean record = n.isKind(N_RcdConstructor);
      for (int i = 0; i < l.length; i++) {
        final TreeNode x = h[2 * i + 1]; if (!record) { l[i] = this.part(x); continue; } final TreeNode[] f = x.heirs(); final StringNode name = this.string(f[0], f[0].getUS()); final ExprNode v = this.part(f[2]); l[i] = this.made(new OpApplNode(symbol(OP_pair), new ExprNode[] {name, v}, x, this.next++));
      } return l;
    }
    private StringNode string(final TreeNode n, final UniqueString s) { final StringNode x = this.made(new StringNode(n, s, this.next++)); if (this.tool >= 0) x.setToolObject(this.tool, new tlc2.value.impl.StringValue(s)); return x; }
    private ExprNode part(final TreeNode n) {
      switch (n.getKind()) {
        case N_Number: { final NumeralNode x = this.made(new NumeralNode(n.heirs()[0].getImage(), n, this.next++)); if (this.tool >= 0) x.setToolObject(this.tool, tlc2.value.impl.IntValue.gen(x.val())); return x; }
        case N_String: { final String s = n.getUS().toString(); return this.string(n, UniqueString.uniqueStringOf(s.substring(1, s.length() - 1))); }
        case N_GeneralId: return this.made(new OpApplNode(symbol(n.heirs()[1].getUS()), new ExprOrOpArgNode[0], n, this.next++));
        default: { final ExprNode[] l = this.below(n); return this.made(new OpApplNode(symbol(n.isKind(N_Tuple) ? OP_tup : n.isKind(N_SetEnumerate) ? OP_se : OP_rc), l, n, this.next++)); }
      }
    }
    private SymbolNode symbol(final UniqueString s) { return this.symbols.getSymbol(s); }
  }
  /** sTLA+: all records in it, in the order in which the Generator makes them: first those inside, then the one around them. */
  public final void records(final List<OpApplNode> l) { for (final ExprOrOpArgNode x : this.getArgs()) if (x instanceof OpApplNode) ((OpApplNode) x).records(l); if (this.stn.isKind(tla2sany.st.SyntaxTreeConstants.N_RcdConstructor)) l.add(this); }
  /** sTLA+: in how many copies this one stands, see `tlc2.tool.impl.Small`. */ public byte deep;
  /** sTLA+: a copy with other arguments, for TLC's evaluator. It stands at the same place of the specification. */
  public OpApplNode(final OpApplNode of, final ExprOrOpArgNode[] args) {
    super(OpApplKind, of.stn); this.operator = of.operator; this.operands = args; this.unboundedBoundSymbols = of.unboundedBoundSymbols; this.boundedBoundSymbols = of.boundedBoundSymbols; this.ranges = of.ranges; this.tupleOrs = of.tupleOrs; this.subExpressionOf = of.subExpressionOf;
  }


//  protected boolean           isATuple;
     // indicates whether bound vars are in form of a tuple,
     //   e.g. surrounded by << >>
     /**********************************************************************
     * Field eliminated by LL on 3 Aug 2007.                               *
     *                                                                     *
     * It apparently served only to distinguish "CHOOSE x " from "CHOOSE   *
     * <<x>>".  It should also have distinguished "\A x \in S" from "\A    *
     * <<x>> \in S", but it didn't--which looked like a bug.  However,     *
     * the field seems to be useless because the tupleOrs field            *
     * apparently contains the correct information.  Neither the parser    *
     * nor tlc uses the public method that returns the field's value.      *
     **********************************************************************/

  protected FormalParamNode[]      unboundedBoundSymbols;
     // bound symbols introduced without restricted range
  protected FormalParamNode[][]    boundedBoundSymbols;
     // bound symbols introduced with a restricted range
  protected ExprNode[]        ranges;
     // ranges of bounded bound symbols
     /**********************************************************************
     * I believe that this is never null.  It is set to an array of        *
     * length 0 by all but one of the constructors, which sets it equal    *
     * to an argument.  That constructor is called in several places       *
     * within semantic/Generator.java, I believe always with a non-null    *
     * argument.                                                           *
     *                                                                     *
     * I don't know if ranges[i] can ever be null.  I suspect not, since   *
     * some places it's dereferenced without first checking for null.      *
     * However, there is one place in the code where it is checked to see  *
     * if it equals null.                                                  *
     **********************************************************************/
  protected boolean[]         tupleOrs;
     // true if bound variable is in a tuple
     // T.L. it is not clear to me if this array ranges over either of the
     // sets or over both of them. There can be a mixed set of bound variables.

  public SymbolNode subExpressionOf = null ;
    /***********************************************************************
    * For an expression that is constructed as a subexpression of a        *
    * UserDefinedOpNode or ThmOrAssumpDefNode, this field equals that      *
    * node.                                                                *
    ***********************************************************************/

/***************************************************************************
* For now, the boundSymbolLevel field is not needed.  To see why it might  *
* be needed, search for the comment beginning:                             *
*                                                                          *
*    Because of the change of bound identifiers from OpDeclNodes           *
***************************************************************************/
//  protected int boundSymbolLevel = ConstantLevel;
    /***********************************************************************
    * The bounded symbols are now represented as FormalParamNode rather    *
    * than as OpDeclNodes.  Hence, the objects do not indicate the level   *
    * of the bounded symbols.  This field is the level of all the bounded  *
    * symbols, which is ConstantLevel except if the operator is a          *
    * temporal existential or universal quantifier (\EE or \AA).           *
    ***********************************************************************/

  /**  constructor 1
   * Used only for creating "null" OpApplNode, nullOAN in Generator class.
   */
  public OpApplNode(SymbolNode sn) {
    super(OpApplKind, SyntaxTreeNode.nullSTN);
      /*********************************************************************
      * The original implementation had an argument -1 instead of          *
      * OpApplKind.  I don't understand this, since a main purpose of      *
      * creating nullOAN is to allow processing to continue after an       *
      * error is discovered.  This causes code that checks for an          *
      * unexpected node kind to bomb.  Apparently, the SANY1 code didn't   *
      * check for such things.                                             *
      *********************************************************************/
    this.operator = sn;
    this.operands = new ExprNode[0];
    this.unboundedBoundSymbols = null;
//    this.isATuple = false;
    this.boundedBoundSymbols = null;
    this.ranges = NO_RANGES; // sTLA+: one for all
    this.tupleOrs = null;
  }

  /** constructor 2
   * Constructor for base case; used in SubstInNode and many cases in
   * Generator.
   */
  public OpApplNode(SymbolNode op, ExprOrOpArgNode[] oprands, TreeNode stn,
                    ModuleNode mn, Errors errors) throws AbortException {
    super(OpApplKind, stn);
    this.operator = op;
    this.operands = oprands;
    this.unboundedBoundSymbols = null;
//    this.isATuple = false;
    this.boundedBoundSymbols= null;
    this.tupleOrs = null;
    this.ranges = NO_RANGES; // sTLA+: one for all

    // Call the match method for the operator in this op application,
    // with this OpApplNode as argument
    op.match( this, mn, errors );
  }

  /* constructor 3
   * Constructor for builtins --- matching is very specific in this case.
   * This is also used for the "@" construct, which somehow gets treated
   * as an OpApplNode for now
   */
  public OpApplNode(UniqueString us, ExprOrOpArgNode[] ops, TreeNode stn,
                    ModuleNode mn) {
    super(OpApplKind, stn);
    this.operands = ops;
    this.unboundedBoundSymbols = null;
//    this.isATuple = false;
    this.boundedBoundSymbols= null;
    this.tupleOrs = null;
    this.ranges = NO_RANGES; // sTLA+: one for all
    this.operator = Context.getGlobalContext().getSymbol(us);
    // operator.match( this, mn );
  }

  /** constructor 4
   * Constructor used in the case of unbounded quantifiers, and the
   * first arg, "us", indicates which quantifier it is.  constructor
   * for unbounded builtins --- matching is very syntax-specific, and
   * we skip it.
   */
  /*************************************************************************
  * Argument for setting isATuple eliminated 3 Aug 2007.                   *
  *************************************************************************/
  public OpApplNode(UniqueString us, ExprOrOpArgNode[] ops,
                    FormalParamNode[] odns,
                    TreeNode stn, ModuleNode mn) {
    super(OpApplKind, stn);
    this.operands = ops;
    this.unboundedBoundSymbols = odns;
//    this.isATuple = t;
    this.boundedBoundSymbols= null;
    this.tupleOrs = null;
    this.ranges = NO_RANGES; // sTLA+: one for all
    this.operator = Context.getGlobalContext().getSymbol(us);
    // operator.match( this, mn );
  }


  /** constructor 5
   * constructor for builtins & bounded quantifiers, including fcn defs--
   * matching is very syntax-specific in this case and we skip it.
   */
  public OpApplNode(UniqueString us, FormalParamNode[] funcName,
                    ExprOrOpArgNode[] ops, FormalParamNode[][] pars,
                    boolean[] isT, ExprNode[] rs, TreeNode stn,
                    ModuleNode mn) {
    super(OpApplKind, stn);
    this.operands = ops;
    this.unboundedBoundSymbols = funcName;
      // Will be null except for function defs.
      // In that case it will be non-null initially
      // and will be changed to null if the function
      // turns out to be non-recursive.
//    this.isATuple = false;
    this.boundedBoundSymbols= pars;
    this.tupleOrs = isT;
    this.ranges = rs;
    this.operator = Context.getGlobalContext().getSymbol(us);
     // operator.match( this, mn );
  }

  /**
   *  Returns the node identifying the operator of the operator
   *  application.  For example, for the expression A \cup B, this
   *  points to the OpDefOrDeclNode for \cup.
   */
  public final SymbolNode getOperator() { return this.operator; }

  public void resetOperator(final OpDefNode odn) {
	Contents.changed(); this.operator = odn;
  }

  /**
   * Changes the operator field of this OpApplNode; used only to
   * change nonrecursive function definition operator to recursive
   * when occurrence of operator being defined is encountered on the
   * RHS of the def.
   */
  /*************************************************************************
  * Called only by Function.recursionCheck() in semantic/Generator.java.   *
  *************************************************************************/
  final void resetOperator( UniqueString us ) {
    this.operator = Context.getGlobalContext().getSymbol(us);
  }

  /**
   * Sets the unBoundedBound symbols vector for THIS OpApplNode to null,
   * once it is discoved that a function def is in fact nonrecursive.
   */
  final void makeNonRecursive() { this.unboundedBoundSymbols = null; }

  /**
   * Returns the array of arguments (including operator arguments, but
   * not bound symbols or bounding sets) in the expression.  For
   * example, for the OpApplNode representing the expression
   *
   *    \E x \in S : P
   *
   * it returns a one-element array whose single element is a ref to
   * the ExprNode representing the expression P. The setArgs method
   * sets the value.
   */
  public final ExprOrOpArgNode[] getArgs() { final ExprOrOpArgNode[] l = this.operands; return l == null && this.piece != 0 ? this.parts() : l; } // sTLA+

  /**
   * Sets the operands array that is returned by getArgs()
   */
  public final void setArgs(ExprOrOpArgNode[] args) { this.operands = args; final tlc2.tool.impl.Expr e = this.expr; if (e != null) e.renew(); }

	public final boolean argsContainOpArgNodes() {
		for (ExprOrOpArgNode o : getArgs()) {
			if (o instanceof OpArgNode) {
				return true;
			}
		}
		return false;
	}
  
  /*************************************************************************
  * Despite what you might gather from its 79 character name, this does    *
  * not return the number of bounded bound symbols.  It returns a weird    *
  * count of symbols in which "\A x, y, z \in ..." has 3 symbols but       *
  * "\A <<x, y, z>> \in ..." has only 1.                                   *
  *************************************************************************/
  final int getNumberOfBoundedBoundSymbols() {
    if (this.boundedBoundSymbols == null) return 0;

    int num = 0;
    for (int i = 0; i < this.boundedBoundSymbols.length; i++) {
      if (this.tupleOrs[i]) {
        num++;
      }
      else {
        num += this.boundedBoundSymbols[i].length;
      }
    }
    return num;
  }

  /**
   * These methods identify the OpApplNode's unbounded quantifier
   * symbols. For example, the x, y, and z in
   *
   *     \E x, y, z : P    or   \E <<x, y, z>> : P
   *
   * The method getUnbdedQuantSymbols() returns an array of refs to
   * the FormalParamNodes for x, y, z; and isUnbdedQuantATuple() indicates
   * whether or not there is a << >> around them.
   */
  /*************************************************************************
  * Warning: This seems to return null if there are no unbounded           *
  * quantifier symbols.                                                    *
  *************************************************************************/
  public final FormalParamNode[] getUnbdedQuantSymbols() {
    return this.unboundedBoundSymbols;
  }

  /**
   * For the OpApplNode representing
   *
   *    \E u \in V,  x, y \in S,  <<z, w>> \in R  :  P
   *
   *  - getBdedQuantSymbolLists returns the array of arrays of nodes
   *       [ [u], [x, y], [z, w] ]
   *
   *  - isBdedQuantATuple() returns the array of booleans
   *       [ false, false, true ]
   *
   *  - getBdedQuantBounds() returns the array of nodes
   *       [ V, S, R ]
   */
  public final FormalParamNode[][] getBdedQuantSymbolLists() {
    return boundedBoundSymbols;
  }

  /**
   * @return Union of getBdedQuantSymbolLists (flattened) and getUnbdedQuantSymbols.
   */
  public final List<FormalParamNode> getQuantSymbolLists() {
	  final List<FormalParamNode> l = new ArrayList<>();
		final FormalParamNode[] unbdedQuantSymbols = getUnbdedQuantSymbols();
		if (unbdedQuantSymbols != null) {
			for (final FormalParamNode s : unbdedQuantSymbols) {
				l.add(s);
			}
		}
		final FormalParamNode[][] bdedQuantSymbolLists = getBdedQuantSymbolLists();
		if (bdedQuantSymbolLists != null) {
			for (final FormalParamNode[] outer : bdedQuantSymbolLists) {
				for (final FormalParamNode inner : outer) {
					l.add(inner);
				}
			}
		}
	  return l;
  }

  /**
   * See documentation for getUnbdedQuantSymbols and getBdedQuantSymbolLists()
   */
  public final boolean[] isBdedQuantATuple() { return this.tupleOrs; }

  /**
   * See documentation for getUnbdedQuantSymbols and getBdedQuantSymbolLists()
   */

  /*************************************************************************
  * Eliminated by LL on 3 Aug 2007.  See comments for eliminated isATuple  *
  * field.                                                                 *
  *************************************************************************/
//  public final boolean isUnbdedQuantATuple() { return this.isATuple; }

  /**
   * Returns array of the bound expressions for quantified variables that
   * are bounded in this operator application.
   */
  public final ExprNode[] getBdedQuantBounds() { return this.ranges; }

  private final ExprOrOpArgNode getArg(SymbolNode param) {
    /***********************************************************************
    * If param is a formal parameter of this node's operator, then return  *
    * the operand being substituted for that parameter, else return null.  *
    ***********************************************************************/
    AnyDefNode opDef = (AnyDefNode)this.operator;
    FormalParamNode[] formals = opDef.getParams();
    for (int i = 0; i < this.operands.length; i++) {
      if (formals[i] == param) {
        return this.operands[i];
      }
    }
    return null;
  }

  /* Level Checking */
// These nodes are now part of all LevelNode subclasses.
//  private boolean levelCorrect;
//  private int level;
//  private HashSet levelParams;
//  private SetOfLevelConstraints levelConstraints;
//  private SetOfArgLevelConstraints argLevelConstraints;
//  private HashSet argLevelParams;


/***************************************************************************
* The following was used for debugging.  It might be useful again, so I'm  *
* keeping it here in as a comment.                                         *
***************************************************************************/
// public static void PrintDebugNode(String str) {
//    System.out.print(str + " ");
//    if (debugNode == null) {
//       System.out.println("null node");
//     }
//    else{
//       int savedlevel = debugNode.levelChecked;
//       debugNode.levelChecked = 1;
//       if (debugNode.getAllParams()==null) {
//          System.out.println("allParams null");
//          }
//       else {
//          System.out.println(HashSetToString(debugNode.getAllParams()));
//          };
//    if (debugNode.getAllParams() != debugParams) {
//       System.out.print("allParams changed, old value: ");
//       if (debugParams == null) {
//         System.out.println("null");
//         }
//       else {
//         System.out.println(HashSetToString(debugParams));
//        };
//       debugParams = debugNode.getAllParams();
//        };
//    debugNode.levelChecked = savedlevel;
//    }
// }

  // sTLA+: the same as addAll and putAll, but nothing is done for an empty set. Nearly all of them are empty, and there are twenty for each expression.
  private static <T> void add(HashSet<T> to, HashSet<? extends T> from) { if (!from.isEmpty()) to.addAll(from); }
  private static void put(SetOfLevelConstraints to, SetOfLevelConstraints from) { if (!from.isEmpty()) to.putAll(from); }
  private static void put(SetOfArgLevelConstraints to, SetOfArgLevelConstraints from) { if (!from.isEmpty()) to.putAll(from); }

  /** sTLA+: whether nothing in it binds a symbol, or hands an operator on. That is so for nearly all of them. */
  private boolean few(final AnyDefNode opDef) {
    if (this.ranges.length > 0 || this.unboundedBoundSymbols != null || this.boundedBoundSymbols != null || !this.argLevelConstraints.isEmpty() || !opDef.getArgLevelParams().isEmpty() || !opDef.getArgLevelConstraints().isEmpty()) return false;
    // After an error an operand can be missing. TLC's own way fails there in the middle if the operator isn't Leibniz in it, with some parameters in the sets already, and so do we.
    for (int i = 0; i < this.operands.length; i++) { final ExprOrOpArgNode opd = this.operands[i]; if (opd == null ? !opDef.getIsLeibnizArg()[opDef.getArity() == -1 ? 0 : i] : opd instanceof OpArgNode || !opd.getArgLevelConstraints().isEmpty() || !opd.getArgLevelParams().isEmpty()) return false; }
    return true;
  }
  /** sTLA+: the last round in which nothing has changed: all that this node knows about its levels is as after the round before. */
  private int stays;
  private static boolean stays(final ExprOrOpArgNode[] l, final int itr) {
    for (ExprOrOpArgNode n : l) if (!(n instanceof OpApplNode ? ((OpApplNode) n).stays == itr : n instanceof NumeralNode || n instanceof StringNode || n instanceof DecimalNode)) return false; return true;
  }
  /** sTLA+: what `levelCheck` does below, for these. Often a set is that of one operand, and then it is the same object. */
  private void few1(final AnyDefNode opDef) {
    this.level = opDef.getLevel();
    final boolean[] leibniz = opDef.getIsLeibnizArg(); final boolean one = opDef.getArity() == -1; final int n = this.operands.length;
    // Mostly all parameters count for the level, too. Then the two sets are one.
    boolean alike = this.levelParams == this.allParams && opDef.getLevelParams().isEmpty() && opDef.getAllParams().isEmpty();
    for (int i = 0; alike && i < n; i++) { final ExprOrOpArgNode opd = this.operands[i]; if (opd != null) { final HashSet<SymbolNode> p = opd.getLevelParams(); alike = p == opd.getAllParams() && (p.isEmpty() || opDef.getWeight(i) == 1); } }
    Params params = Params.with(shut(this.levelParams), this.operator.params(opDef.getLevelParams())), all = alike ? null : Params.with(shut(this.allParams), this.operator.all(opDef.getAllParams())), non = Params.with(shut(this.nonLeibnizParams), shut(opDef.getNonLeibnizParams()));
    SetOfLevelConstraints cons = shut(this.levelConstraints).with(this.operator.cons(opDef.getLevelConstraints()));
    for (int i = 0; i < n; i++) {
      final ExprOrOpArgNode opd = this.operands[i];
      if (opd != null) {
        if (opDef.getWeight(i) == 1) { this.level = Math.max(this.level, opd.getLevel()); params = Params.with(params, shut(opd.getLevelParams())); }
        if (!alike) all = Params.with(all, shut(opd.getAllParams())); non = Params.with(non, shut(opd.getNonLeibnizParams())); cons = cons.with(shut(opd.getLevelConstraints()));
      }
      if (!leibniz[one ? 0 : i]) non = Params.with(non, shut(opd.getAllParams()));
    }
    for (int i = 0; i < n; i++) if (this.operands[i] != null) cons = cons.with(shut(this.operands[i].getLevelParams()), opDef.getMaxLevel(i));
    this.levelParams = params; this.allParams = alike ? params : all; this.nonLeibnizParams = non; this.levelConstraints = cons; this.argLevelParams = NO_ARGUMENTS;
  }
  private static Params shut(final HashSet<SymbolNode> s) { return Params.of(s); }
  private static SetOfLevelConstraints shut(final SetOfLevelConstraints s) { return SetOfLevelConstraints.of(s); }
  /** sTLA+: sets of its own, with what is in them now. */
  private void own() {
    if (this.levelParams instanceof Params) this.levelParams = own(this.levelParams); if (this.allParams instanceof Params) this.allParams = own(this.allParams); if (this.nonLeibnizParams instanceof Params) this.nonLeibnizParams = own(this.nonLeibnizParams);
    if (this.levelConstraints.shut()) { final SetOfLevelConstraints s = new SetOfLevelConstraints(); s.putAll(this.levelConstraints); this.levelConstraints = s; }
    if (this.argLevelConstraints == SetOfArgLevelConstraints.NONE) this.argLevelConstraints = new SetOfArgLevelConstraints();
  }
  private static HashSet<SymbolNode> own(final HashSet<SymbolNode> s) { final HashSet<SymbolNode> r = new HashSet<>(); for (SymbolNode n : s) r.add(n); return r; }

  @Override
  public final boolean levelCheck(int itr, Errors errors) {
    if (this.levelChecked >= itr) return this.levelCorrect;
    final boolean again = itr > 1 && this.levelChecked == itr - 1 && this.levelCorrect; // sTLA+
    this.levelChecked = itr ;
    if (this.closed()) { if (again) this.stays = itr; return true; } // sTLA+: plain data has level 0 and nothing else to say. Its parts hear of it when they are made


    /***********************************************************************
    * Level check all operands[i] and ranges[i]                            *
    ***********************************************************************/
    this.levelCorrect = true;
    for (int i = 0; i < this.operands.length; i++) {
      if (this.operands[i] != null &&
        /*******************************************************************
        * Below, this.operands[i] is dereferenced without first checking   *
        * it for null, so I presume it can't be null.                      *
        *******************************************************************/
          !this.operands[i].levelCheck(itr, errors)) {
        this.levelCorrect = false;
      }
    }
    for (int i = 0; i < this.ranges.length; i++) {
      if (this.ranges[i] != null &&
        /*******************************************************************
        * It appears that this.ranges[i] is never null, because there are  *
        * several places below where this.ranges[i] is dereferenced        *
        * without first checking if it's null.                             *
        *******************************************************************/
          !this.ranges[i].levelCheck(itr, errors)) {

        this.levelCorrect = false;
      }
    }

    // On 24 Oct 2012, LL Changed OpDefNode -> AnyDefNode so this
    // handles ThmnOrAssumpDefNodes as well as OpDefNodes.  See the
    // comments in AnyDefNode.java for an explanation.
    if (this.operator instanceof AnyDefNode) {
      // Application of a builtin or user defined operator
      // Level correctness conditions
      /*********************************************************************
      * Because of the change of bound identifiers from OpDeclNodes to     *
      * FormalParamNodes, the following changes had to be made to the      *
      * level information.                                                 *
      *                                                                    *
      *  - Remove the bound identifier nodes from this.levelParams.        *
      *    In theory, we should set this.level to the maximum of its       *
      *    currently computed value and boundSymbolLevel if such a node    *
      *    is found in this.levelParams.  However, this isn't necessary    *
      *    because boundSymbolLevel > ConstantLevel only for the           *
      *    operators \AA and \EE, which always produce a node of           *
      *    TemporalLevel.                                                  *
      *                                                                    *
      *  - Remove the elements of this.levelConstraints corresponding      *
      *    to the bound identifier nodes.  One should check that the       *
      *    constraint for a bound identifier node does not require its     *
      *    level to be less than boundSymbolLevel, but that's impossible   *
      *    because there are no operators that constrain an argument to    *
      *    have level less than VariableLevel                              *
      *                                                                    *
      *  - Remove from this.argLevelParams all elements alp such that      *
      *    alp.param is a bounded identifier node.  For any such alp,      *
      *    we should also add to this.argLevelConstraints an element       *
      *    alc with alc.param = alp.op, alc.position = alp.i, and value    *
      *    boundSymbolLevel.  However, it's not clear that there's any     *
      *    point to this because an ArgLevelConstraint with a level <=     *
      *    VariableLevel seems to have no practical effect.                *
      *********************************************************************/
      AnyDefNode opDef = (AnyDefNode)this.operator;
      boolean opDefLevelCheck = opDef.levelCheck(itr, errors) ;
      // sTLA+: definitions that call each other are checked twice. In the second round nothing changes for an operator of SANY's own if nothing has changed below it.
      if (again && this.levelCorrect && this.operator.getKind() == BuiltInKind && stays(this.operands, itr) && stays(this.ranges, itr)) { this.stays = itr; return true; }
        /*******************************************************************
        * Need to call levelCheck before obtaining its level params.       *
        *******************************************************************/
      for (int i = 0; i < this.operands.length; i++) {
        ExprOrOpArgNode opd = this.operands[i];
          /*****************************************************************
          * Note: levelCheck already called on opd.                        *
          *****************************************************************/
        if (opd != null) {
          if (opd.getLevel() > opDef.getMaxLevel(i)) {
            if (opDefLevelCheck && opd.levelCheck(itr, errors)) {
              errors.addMessage(
                 ErrorCode.OPERATOR_LEVEL_CONSTRAINTS_EXCEEDED,
                 this.stn.getLocation(),
                 "Level error in applying operator %s:\n"
                     + "The level of argument %s exceeds the maximum level allowed by the "
                     + "operator.",
                 opDef.getName(),
                 (i+1));
            }
            this.levelCorrect = false;
          }
          // LL changed OpDefNode -> AnyDefNode in the following.
          // See comments in AnyDefNode.java.  (It is only in the
          // most bizarre cases that opd.getOp() would be a
          // ThmOrAssumpDefNode.
          if (opd instanceof OpArgNode &&
              ((OpArgNode)opd).getOp() instanceof AnyDefNode) {
            AnyDefNode opdDef = (AnyDefNode)((OpArgNode)opd).getOp();
            @SuppressWarnings("unused")  // See below comment block
            boolean opdDefLevelCheck = opdDef.levelCheck(itr, errors) ;
              /*************************************************************
              * Need to call opdDef.levelCheck before using its level      *
              * parameters.                                                *
              *************************************************************/
            int alen = opdDef.getArity();
            for (int j = 0; j < alen; j++) {
              if (opdDef.getMaxLevel(j) < opDef.getMinMaxLevel(i, j)) {
                if (opDefLevelCheck && opd.levelCheck(itr, errors)) {
                  errors.addMessage(
                    ErrorCode.HIGHER_ORDER_OPERATOR_PARAMETER_LEVEL_CONSTRAINT_NOT_MET,
                    this.stn.getLocation(),
                    "Level error in applying operator %s:\n"
                        + "The permitted level of argument %s of the operator argument %s \n"
                        + "must be at least %s.",
                    opDef.getName(),
                    (j+1),
                    (i+1),
                    opDef.getMinMaxLevel(i, j)
                  );
                }
                this.levelCorrect = false;
              }
            }
            for (int j = 0; j < this.operands.length; j++) {
              for (int k = 0; k < alen; k++) {
                if (opDef.getOpLevelCond(i, j, k) &&
                    this.operands[j].getLevel() > opdDef.getMaxLevel(k)) {
                  if (opd.levelCheck(itr, errors) &&
                      this.operands[j].levelCheck(itr, errors)) {
                    errors.addMessage(
                       ErrorCode.HIGHER_ORDER_OPERATOR_COPARAMETER_LEVEL_CONSTRAINTS_EXCEEDED,
                       this.stn.getLocation(),
                       "Level error in applying operator %s:\n"
                           + "The level of argument %s exceeds the maximum level allowed by "
                           + "the operator.",
                       opDef.getName(),
                       (j+1));
                  }
                  this.levelCorrect = false;
                }
              } // for k
            } // for j
          } // if (opd instanceof OpArgNode && ...)
        } // (opd != null)
      } // for i

      for (int i = 0; i < this.ranges.length; i++) {
        ExprNode range = this.ranges[i];
        if (range != null) {
          boolean rangeLevelCheck = range.levelCheck(itr, errors) ;
          if (range.getLevel() > ActionLevel) {
            if (rangeLevelCheck) {
              errors.addMessage(
                ErrorCode.QUANTIFICATION_WITH_TEMPORAL_LEVEL_BOUND,
                this.stn.getLocation(),
                "Level error in applying operator %s:\n"
                    + "The level of the range for the bounded variable %s \n"
                    + "exceeds the maximum level allowed by the operator.",
                opDef.getName(),
                boundedBoundSymbols[i][0]);
            }
            this.levelCorrect = false;
          }
        }
      } // for i

      if (few(opDef)) { // sTLA+
        final int level = this.level; final HashSet<SymbolNode> params = this.levelParams, all = this.allParams, non = this.nonLeibnizParams; final SetOfLevelConstraints cons = this.levelConstraints;
        few1(opDef); if (again && level == this.level && params == this.levelParams && all == this.allParams && non == this.nonLeibnizParams && cons == this.levelConstraints) this.stays = itr;
      } else { own(); // sTLA+
      // Calculate level information
      this.level = opDef.getLevel();
      for (int i = 0; i < this.operands.length; i++) {
        if (this.operands[i] != null &&
            opDef.getWeight(i) == 1) {
          this.level = Math.max(this.level, this.operands[i].getLevel());
        }
      }
      for (int i = 0; i < this.ranges.length; i++) {
        this.level = Math.max(this.level, this.ranges[i].getLevel());
      }

      /*********************************************************************
      * Compute this.levelParams, this.allParams, and                      *
      * this.nonLeibnizParams                                              *
      *********************************************************************/
      add(this.levelParams, opDef.getLevelParams());
      add(this.allParams, opDef.getAllParams());
      add(this.nonLeibnizParams, opDef.getNonLeibnizParams());
      int ar = opDef.getArity() ;
      for (int i = 0; i < this.operands.length; i++) {
        if (this.operands[i] != null &&
            opDef.getWeight(i) == 1) {
          add(this.levelParams, this.operands[i].getLevelParams());
        } ;
        if (this.operands[i] != null) {
          /*****************************************************************
          * I'm copying this test from the one for levelParams.  I expect  *
          * it's there in case a null operand was created by an error.     *
          *****************************************************************/
          add(this.allParams, this.operands[i].getAllParams());
          add(this.nonLeibnizParams, this.operands[i].getNonLeibnizParams());
         };
        int ii = i ;
        if (ar == -1) {ii = 0;} ;
        if (! opDef.getIsLeibnizArg()[ii]) {
          add(this.nonLeibnizParams, this.operands[i].getAllParams());
         }
      }
      for (int i = 0; i < this.ranges.length; i++) {
        add(this.levelParams, this.ranges[i].getLevelParams());
        add(this.allParams, this.ranges[i].getAllParams());
        add(this.nonLeibnizParams, this.ranges[i].getNonLeibnizParams());
      }

      /*********************************************************************
      * Set allBoundSymbols to a hashset containing all the                *
      * FormalParamNodes of the bound symbols.                             *
      *********************************************************************/
      HashSet<FormalParamNode> allBoundSymbols = new HashSet<>() ;
      if (this.unboundedBoundSymbols != null) {
        for (int i = 0 ; i < this.unboundedBoundSymbols.length; i++){
          allBoundSymbols.add(this.unboundedBoundSymbols[i]);
         }
       } ;
      if (this.boundedBoundSymbols != null) {
        for (int i = 0 ; i < this.boundedBoundSymbols.length; i++){
          if (this.boundedBoundSymbols[i] != null) {
            for (int j = 0 ; j < this.boundedBoundSymbols[i].length; j++){
              allBoundSymbols.add(this.boundedBoundSymbols[i][j]);
             }
           }
         }
       } ;

      /*********************************************************************
      * Remove bound identifiers from levelParams, allParams, and          *
      * nonLeibnizParams.                                                  *
      *********************************************************************/
      Iterator<FormalParamNode> absIter = allBoundSymbols.iterator() ;
      while (absIter.hasNext()) {
    	  	FormalParamNode nextBoundSymbol = absIter.next() ;
        this.levelParams.remove(nextBoundSymbol) ;
        this.allParams.remove(nextBoundSymbol) ;
        this.nonLeibnizParams.remove(nextBoundSymbol) ;
       } ;


      /*********************************************************************
      * Compute this.levelConstraints.                                     *
      *********************************************************************/
      put(this.levelConstraints, opDef.getLevelConstraints());
      for (int i = 0; i < this.operands.length; i++) {
        if (this.operands[i] != null) {
          if (allBoundSymbols.size() == 0) {
              put(this.levelConstraints, 
                 this.operands[i].getLevelConstraints());
           }
          else {
            /***************************************************************
            * There are bound identifiers, so we add a levelConstraint of  *
            * the operand to this.levelConstraints iff it is not a         *
            * constraint on a bound symbol.                                *
            *                                                              *
            * Note: this method of iterating over the elements of a        *
            * SetOfLevelConstraints copied from the toString() method in   *
            * SetOfLevelConstraints.java.                                  *
            ***************************************************************/
            SetOfLevelConstraints lcons =
               this.operands[i].getLevelConstraints() ;
            Iterator<SymbolNode> iter = lcons.keySet().iterator();
            while (iter.hasNext()) {
              SymbolNode param = iter.next() ;
              if (! allBoundSymbols.contains(param)) {
                this.levelConstraints.put(param, lcons.get(param)) ;
                }
             } // while
           } // else
        } // if (this.operands[i] != null)
      } // for i
      for (int i = 0; i < this.ranges.length; i++) {
        put(this.levelConstraints, this.ranges[i].getLevelConstraints());
      }
      for (int i = 0; i < this.operands.length; i++) {
        Integer mlevel = Integer.valueOf(opDef.getMaxLevel(i));
        if (this.operands[i] != null) {
          Iterator<SymbolNode> iter = this.operands[i].getLevelParams().iterator();
          while (iter.hasNext()) {
            this.levelConstraints.put(iter.next(), mlevel);
          }
        }
      }

      /*********************************************************************
      * Add to levelConstraints the ones introduced by this OpAppl to an   *
      * operator Op that appears as an operator argument.                  *
      *********************************************************************/
      for (int i = 0; i < this.operands.length; i++) {
        ExprOrOpArgNode opdi = this.operands[i];
        // LL changed OpDefNode -> AnyDefNode in the following.
        // See comments in AnyDefNode.java.  (It is only in the
        // most bizarre cases that opdi.getOp() would be a
        // ThmOrAssumpDefNode.
        if (opdi != null &&
            opdi instanceof OpArgNode &&
            ((OpArgNode)opdi).getOp() instanceof AnyDefNode) {
          AnyDefNode argDef = (AnyDefNode)((OpArgNode)opdi).getOp();
          argDef.levelCheck(itr, errors) ;
            /***************************************************************
            * Need to invoke levelCheck before invoking getMaxLevel.       *
            ***************************************************************/
          int alen = argDef.getArity();
          for (int j = 0; j < this.operands.length; j++) {
            for (int k = 0; k < alen; k++) {
              if (opDef.getOpLevelCond(i, j, k)) {
                Integer mlevel = Integer.valueOf(argDef.getMaxLevel(k));
                Iterator<SymbolNode> iter = this.operands[j].getLevelParams().iterator();
                while (iter.hasNext()) {
                  this.levelConstraints.put(iter.next(), mlevel);
                }
              }
            }
          }; // forj
          /*****************************************************************
          * If argDef (the i-th operand, which is an OpDefNode) is not     *
          * Leibniz, then for each j and k for which opLevelCond[i][j][k]  *
          * = true, if argDef is not Leibniz in its k-th argument, then    *
          * every parameter in operands[j].allParams must be added to      *
          * this.nonLeibnizParams.  (See leibniz-checking.txt, appended    *
          * to LevelNode.java.)                                            *
          *****************************************************************/
          if (! argDef.getIsLeibniz()) {
            for (int j = 0; j < this.operands.length; j++) {
              for (int k = 0; k < alen; k++) {
                if (   opDef.getOpLevelCond(i, j, k)
                    && ! argDef.getIsLeibnizArg()[k]) {
                  add(this.nonLeibnizParams, this.operands[j].getAllParams()) ;
                } // if (opDef.getOpLevelCond(i, j, k))
               } // for k
             }; // forj
           } ; // if (! argDef.isLeibniz)
        } // if (opdi != null && ...)
      } // for i
      HashSet<ArgLevelParam> alpSet = opDef.getArgLevelParams();
      Iterator<ArgLevelParam> iter = alpSet.iterator();
      while (iter.hasNext()) {
        ArgLevelParam alp = iter.next();
        ExprOrOpArgNode arg = this.getArg(alp.op);
        // LL changed OpDefNode -> AnyDefNode in the following.
        // See comments in AnyDefNode.java.  (It is only in the
        // most bizarre cases that arg.getOp() would be a
        // ThmOrAssumpDefNode.
        if (arg != null &&
            arg instanceof OpArgNode &&
            ((OpArgNode)arg).getOp() instanceof AnyDefNode) {
          AnyDefNode argDef = (AnyDefNode)((OpArgNode)arg).getOp();
          argDef.levelCheck(itr, errors) ;
            /***************************************************************
            * Need to invoke levelCheck before invoking getMaxLevel.       *
            ***************************************************************/
          Integer mlevel = Integer.valueOf(argDef.getMaxLevel(alp.i));
          this.levelConstraints.put(alp.param, mlevel);
        }
      } // while

//      this.argLevelConstraints = new SetOfArgLevelConstraints();
      /*********************************************************************
      * Compute this.argLevelConstraints.                                  *
      *********************************************************************/
      put(this.argLevelConstraints, opDef.getArgLevelConstraints());
      for (int i = 0; i < this.operands.length; i++) {
        if (this.operands[i] != null) {
          put(this.argLevelConstraints, 
                         this.operands[i].getArgLevelConstraints());
        }
      }
      for (int i = 0; i < this.ranges.length; i++) {
        put(this.argLevelConstraints, this.ranges[i].getArgLevelConstraints());
      }
      for (int i = 0; i < this.operands.length; i++) {
        ExprOrOpArgNode opdi = this.operands[i];
        if (opdi != null &&
            opdi instanceof OpArgNode &&
            ((OpArgNode)opdi).getOp().isParam()) {
          SymbolNode opArg = ((OpArgNode)opdi).getOp();
          int alen = opArg.getArity();
          for (int j = 0; j < alen; j++) {
            ParamAndPosition pap = new ParamAndPosition(opArg, j);
            Integer mlevel = Integer.valueOf(opDef.getMinMaxLevel(i, j));
            this.argLevelConstraints.put(pap, mlevel);
          }
          for (int j = 0; j < this.operands.length; j++) {
            for (int k = 0; k < alen; k++) {
              if (opDef.getOpLevelCond(i, j, k)) {
                ParamAndPosition pap = new ParamAndPosition(opArg, k);
                Integer mlevel = Integer.valueOf(this.operands[j].getLevel());
                this.argLevelConstraints.put(pap, mlevel);
              }
            }
          }
        }
      } // for i
      iter = alpSet.iterator();
      while (iter.hasNext()) {
        ArgLevelParam alp = iter.next();
        ExprOrOpArgNode arg = this.getArg(alp.op);
        if (arg != null) {
          arg.levelCheck(itr, errors) ;
            /***************************************************************
            * Have to invoke levelCheck before invoking getLevel.          *
            ***************************************************************/
          ParamAndPosition pap = new ParamAndPosition(alp.op, alp.i);
          this.argLevelConstraints.put(pap, Integer.valueOf(arg.getLevel()));
        }
      }

      /*********************************************************************
      * Compute this.argLevelParams.                                       *
      *********************************************************************/
      this.argLevelParams = new HashSet<>();
      for (int i = 0; i < this.operands.length; i++) {
        if (this.operands[i] != null) {
          if (allBoundSymbols.size() == 0) {
            add(this.argLevelParams, this.operands[i].getArgLevelParams());
           }
          else {
            /***************************************************************
            * There are bound identifiers, so we add an ArgLevelParam alp  *
            * of the operand to this.argLevelParams iff alp.param is not   *
            * a bound identifier.  For now at least, we will not add to    *
            * argLevelConstraints the element implied as described above   *
            * if alp.param IS a bound identifier.                          *
            ***************************************************************/
            Iterator<ArgLevelParam> alpIter = this.operands[i].getArgLevelParams().iterator();
            while (alpIter.hasNext()) {
              ArgLevelParam alp = alpIter.next() ;
              if (!allBoundSymbols.contains(alp.param)) {
                this.argLevelParams.add(alp) ;
               }
             } ;
           }
        }
      } ;
      for (int i = 0; i < this.ranges.length; i++) {
        add(this.argLevelParams, this.ranges[i].getArgLevelParams());
      } ;
      iter = alpSet.iterator();
      while (iter.hasNext()) {
        ArgLevelParam alp = (ArgLevelParam)iter.next();
        ExprOrOpArgNode arg = this.getArg(alp.op);
        if (arg == null) {
          arg = this.getArg(alp.param);
          if (arg == null) {
            this.argLevelParams.add(alp);
          }
          else {
            arg.levelCheck(itr, errors) ;
              /*************************************************************
              * Need to invoke levelCheck before invoking getLevelParams.  *
              *************************************************************/
            Iterator<SymbolNode> iter1 = arg.getLevelParams().iterator();
            while (iter1.hasNext()) {
              SymbolNode param = iter1.next();
              this.argLevelParams.add(new ArgLevelParam(alp.op, alp.i, param));
            }
          }
        }
        else {
          if (arg instanceof OpArgNode &&
              ((OpArgNode)arg).getOp().isParam()) {
            SymbolNode argOp = ((OpArgNode)arg).getOp();
            this.argLevelParams.add(new ArgLevelParam(argOp, alp.i, alp.param));
          }
        }
      } // while
      /*********************************************************************
      * Add to argLevelParams the elements generated for operators that    *
      * appear as operator arguments.                                      *
      *********************************************************************/
      for (int i = 0; i < this.operands.length; i++) {
        ExprOrOpArgNode opdi = this.operands[i];
        if (opdi != null &&
            opdi instanceof OpArgNode &&
            ((OpArgNode)opdi).getOp().isParam()) {
          SymbolNode opArg = ((OpArgNode)opdi).getOp();
          int alen = opArg.getArity();
          for (int j = 0; j < this.operands.length; j++) {
            for (int k = 0; k < alen; k++) {
              if (opDef.getOpLevelCond(i, j, k)) {
                Iterator<SymbolNode> iter1 = this.operands[j].getLevelParams().iterator();
                while (iter1.hasNext()) {
                  SymbolNode param = iter1.next();
                  this.argLevelParams.add(new ArgLevelParam(opArg, k, param));
                }
              }
            }
          }
        }
      }
      } // sTLA+
    } // if (this.operator instanceof OpDefNode)
    else {
      // Application of a declared operator
      this.operator.levelCheck(itr, errors) ;
        /*******************************************************************
        * Need to invoke levelCheck before invoking getLevel.              *
        *******************************************************************/
      this.level = this.operator.getLevel();
      for (int i = 0; i < this.operands.length; i++) {
        this.operands[i].levelCheck(itr, errors) ;
        this.level = Math.max(this.level, this.operands[i].getLevel());
      } // for

      if (this.operands.length == 0) { // sTLA+: the name of a variable, a constant or a parameter
        if (again) this.stays = itr;
        this.levelParams = this.operator.alone(); this.allParams = Params.with(shut(this.allParams), this.operator.alone());
        this.levelConstraints = SetOfLevelConstraints.NONE; this.argLevelConstraints = SetOfArgLevelConstraints.NONE; this.argLevelParams = NO_ARGUMENTS;
      } else { own();

      this.levelParams = new HashSet<>();
      /*********************************************************************
      * We only add this.operator to the levelParams and allParams.        *
      *********************************************************************/
      this.levelParams.add(this.operator);
      this.allParams.add(this.operator);

      /*********************************************************************
      * Add to levelParams, allParams, and nonLeibnizParams the            *
      * corresponding parameters of the operands.                          *
      *********************************************************************/
      for (int i = 0; i < this.operands.length; i++) {
        add(this.levelParams, this.operands[i].getLevelParams());
        add(this.allParams, this.operands[i].getAllParams());
        add(this.nonLeibnizParams, this.operands[i].getNonLeibnizParams());
      }

      /*********************************************************************
      * Set levelConstraints to the union of the levelConstraints of the   *
      * operands.                                                          *
      *********************************************************************/
      this.levelConstraints = new SetOfLevelConstraints();
      for (int i = 0; i < this.operands.length; i++) {
        put(this.levelConstraints, this.operands[i].getLevelConstraints());
      }

      this.argLevelConstraints = new SetOfArgLevelConstraints();
      for (int i = 0; i < this.operands.length; i++) {
        /*******************************************************************
        * We add an argLevelConstraint for this.operator for it            *
        * indicating that it must allow its i-th argument to have          *
        * level at least the level of the i-th operand.                    *
        *******************************************************************/
        this.argLevelConstraints.put(this.operator,
                                         i, this.operands[i].getLevel());

        /*******************************************************************
        * We add to argLevelConstraints all the argLevelConstraints        *
        * coming from the i-th argument.                                   *
        *******************************************************************/
        put(this.argLevelConstraints, 
           this.operands[i].getArgLevelConstraints());
      }

      this.argLevelParams = new HashSet<>();
      for (int i = 0; i < this.operands.length; i++) {
        /*******************************************************************
        * For every levelParam p of the i-th operand, add to               *
        * argLevelParams an entry asserting that p appears within an i-th  *
        * operand of this.operator.                                        *
        *******************************************************************/
        HashSet<SymbolNode> lpSet = this.operands[i].getLevelParams();
        Iterator<SymbolNode> iter = lpSet.iterator();
        while (iter.hasNext()) {
          SymbolNode param = iter.next();
          this.argLevelParams.add(
             new ArgLevelParam(this.operator, i, param));
         }; // end while

        /*******************************************************************
        * Add to argLevelParams all the argLevelParams entry for the i-th  *
        * operand.                                                         *
        *******************************************************************/
        add(this.argLevelParams, this.operands[i].getArgLevelParams());
       }; // end for
      } // sTLA+
    }; // end else !(this.operator instanceof OpDefNode)

    /***********************************************************************
    * Check for the following illegal uses of temporal operators, where A  *
    * is an action-level formula.                                          *
    *                                                                      *
    *  - [] A where A is not [B]_v                                         *
    *                                                                      *
    *  - <> A where A is no <<B>>_v                                        *
    *                                                                      *
    *  - A ~> X or X ~> A                                                  *
    *                                                                      *
    *  - A -+-> X or X -+-> X                                              *
    *                                                                      *
    *  - \E or \A with a temporal-level body and an action-level bound.    *
    *    (Should this be an error with a state-level bound too?)           *
    *    Note that not a problem with CHOOSE, which does not allow a       *
    *    temporal body.                                                    *
    ***********************************************************************/
    String opName = this.operator.getName().toString();
    /***********************************************************************
    * Check for []A.                                                       *
    ***********************************************************************/
    if (opName.equals("[]")) {
      ExprNode arg = (ExprNode) this.getArgs()[0];
      if (  (arg.getLevel() == ActionLevel)
          && (arg.getKind() == OpApplKind)) {
        if (!((OpApplNode) arg).operator.getName().toString().equals(
                                                           "$SquareAct")) {
          errors.addMessage(
            ErrorCode.ALWAYS_PROPERTY_SENSITIVE_TO_STUTTERING,
            stn.getLocation(),
            "[] followed by action not of form [A]_v.");
          this.levelCorrect = false;
        }
      }
    };

    /***********************************************************************
    * Check for <>A.                                                       *
    ***********************************************************************/
    if (opName.equals("<>")) {
        ExprNode arg = (ExprNode) this.getArgs()[0];
        if (  (arg.getLevel() == ActionLevel)
            && (arg.getKind() == OpApplKind)) {
          if (!((OpApplNode) arg).operator.getName().toString().equals(
                                                             "$AngleAct")) {
            errors.addMessage(
              ErrorCode.EVENTUALLY_PROPERTY_SENSITIVE_TO_STUTTERING,
              stn.getLocation(),
              "<> followed by action not of form <<A>>_v.");
            this.levelCorrect = false;
          }
        }
      };

    /***********************************************************************
    * Check of ~> and -+->                                                 *
    ***********************************************************************/
    if (opName.equals("~>") || opName.equals("-+->")) {
      if (   (this.getArgs()[0].getLevel() == ActionLevel)
          || (this.getArgs()[1].getLevel() == ActionLevel)) {
          errors.addMessage(
             ErrorCode.BINARY_TEMPORAL_OPERATOR_WITH_ACTION_LEVEL_PARAMETER,
             stn.getLocation(),
             "Action used where only temporal formula or " +
             "state predicate allowed.");
          this.levelCorrect = false;
      }
    };

    /*
     * Check of logical operators /\ , \/ , => , <=>, and dis/conjunction
     * lists.  Added by LL 25 Oct 2013
     */
    if (   opName.equals("\\land")
    	|| opName.equals("\\lor")
    	|| opName.equals("=>")
    	|| opName.equals("\\equiv")
    	|| opName.equals("$ConjList")
    	|| opName.equals("$DisjList")) {
    	boolean hasTemporal = false ;
    	boolean hasAction = false ;
    	for (int i = 0; i < this.getArgs().length; i++) {
    		hasTemporal = hasTemporal || (this.getArgs()[i].getLevel() == TemporalLevel) ;
    		hasAction = hasAction || (this.getArgs()[i].getLevel() == ActionLevel) ;
    	}
    	if (hasTemporal && hasAction) {
    		String pop = opName ;
    		if (pop.equals("$ConjList")) {
    			pop = "Conjunction list" ;
    		}
    		if (pop.equals("$DisjList")) {
    			pop = "Disjunction list" ;
    		}
    		errors.addMessage(
    			ErrorCode.LOGICAL_OPERATOR_WITH_MIXED_ACTION_TEMPORAL_PARAMETERS,
    			stn.getLocation(),
    			"%s has both temporal formula and action as arguments.",
    			pop);
    		this.levelCorrect = false;
    	}
    }

    /***********************************************************************
    * Check of \A and \E.                                                  *
    ***********************************************************************/
    if (    (this.level == TemporalLevel)
        && (   opName.equals("$BoundedExists")
            || opName.equals("$BoundedForall"))) {
      for (int i = 0; i < this.ranges.length; i++) {
          if (this.ranges[i].getLevel() == ActionLevel) {
              errors.addMessage(
                 ErrorCode.QUANTIFIED_TEMPORAL_FORMULA_WITH_ACTION_LEVEL_BOUND,
                 this.ranges[i].stn.getLocation(),
                 "Action-level bound of quantified temporal formula.");
              this.levelCorrect = false;
            }
          }

    }

    return this.levelCorrect;
  }

//  public final int getLevel() { return this.level; }
//
//  public final HashSet getLevelParams() { return this.levelParams; }
//
//  public final SetOfLevelConstraints getLevelConstraints() {
//    return this.levelConstraints;
//  }
//
//  public final SetOfArgLevelConstraints getArgLevelConstraints() {
//    return this.argLevelConstraints;
//  }
//
//  public final HashSet getArgLevelParams() { return this.argLevelParams; }

  /**
   * toString, levelDataToString, and walkGraph methods to implement
   * ExploreNode interface
   */
//  public final String levelDataToString() {
//    return "Level: "               + this.level               + "\n" +
//           "LevelParams: "         + this.levelParams         + "\n" +
//           "LevelConstraints: "    + this.levelConstraints    + "\n" +
//           "ArgLevelConstraints: " + this.argLevelConstraints + "\n" +
//           "ArgLevelParams: "      + this.argLevelParams      + "\n" ;
//  }


  public boolean hasOpcode(final int opCode) {
      return opCode == BuiltInOPs.getOpCode(getOperator().getName());
  }

  @Override
  public SemanticNode[] getChildren() {
      final ExprOrOpArgNode[] operands = getArgs(); // sTLA+
      SemanticNode[] res =
         new SemanticNode[this.ranges.length + operands.length];
      int i;
      for (i = 0; i < this.ranges.length; i++) {
          res[i] = this.ranges[i];
      }
      for (int j = 0; j < operands.length; j++) {
          res[i+j] = operands[j];
      }
      return res;
   }

  /**
   * walkGraph finds all reachable nodes in the semantic graph
   * and inserts them in the Hashtable semNodesTable for use by the Explorer tool.
   */
  @Override
  public void walkGraph(Hashtable<Integer, ExploreNode> semNodesTable, ExplorerVisitor visitor) {
    Integer uid = Integer.valueOf(myUID);
    if (semNodesTable.get(uid) != null) return;

    semNodesTable.put(uid, this);
    visitor.preVisit(this);
    final ExprOrOpArgNode[] operands = getArgs(); // sTLA+

    if (operator != null) {
      operator.walkGraph(semNodesTable, visitor);
    }

    if (unboundedBoundSymbols != null && unboundedBoundSymbols.length > 0) {
      for (int i = 0; i < unboundedBoundSymbols.length; i++)
        if (unboundedBoundSymbols[i] != null)
           unboundedBoundSymbols[i].walkGraph(semNodesTable, visitor);
    }

    if (operands != null && operands.length > 0) {
      for (int i = 0; i < operands.length; i++)
        if (operands[i] != null) operands[i].walkGraph(semNodesTable, visitor);
    }

    if (ranges.length > 0) {
      for (int i = 0; i < ranges.length; i++)
        if (ranges[i] != null) ranges[i].walkGraph(semNodesTable, visitor);
    }

    if (boundedBoundSymbols != null && boundedBoundSymbols.length > 0) {
      for (int i = 0; i < boundedBoundSymbols.length; i++) {
        if (boundedBoundSymbols[i] != null && boundedBoundSymbols[i].length > 0) {
          for (int j = 0; j < boundedBoundSymbols[i].length; j++) {
            if (boundedBoundSymbols[i][j] != null)
               boundedBoundSymbols[i][j].walkGraph(semNodesTable, visitor);
          }
        }
      }
    }
    visitor.postVisit(this);
  }

  // Used in implementation of toString() below
  private String toStringBody(int depth, Errors errors) {
    if (depth <= 1) return "";
    final ExprOrOpArgNode[] operands = getArgs(); // sTLA+

    String ret;
    if (operator == null) {
      ret = "\nOperator: null";
    }
    else {
      ret = "\nOperator: " + operator.getName().toString() + "  "
            + operator.getUid() + "  ";
    }

    if (unboundedBoundSymbols!=null && unboundedBoundSymbols.length > 0) {
      ret += "\nUnbounded bound symbols:  ";
      for (int i = 0; i < unboundedBoundSymbols.length; i++) {
        ret += Strings.indent(2,unboundedBoundSymbols[i].toString(depth-1, errors));
      }
    }

    if (boundedBoundSymbols != null && boundedBoundSymbols.length > 0) {
      ret += "\nBounded bound symbols: " + getNumberOfBoundedBoundSymbols();
      for (int i = 0; i < boundedBoundSymbols.length; i++) {
        if (boundedBoundSymbols[i] != null && boundedBoundSymbols[i].length > 0) {
          for (int j = 0; j < boundedBoundSymbols[i].length; j++) {
            ret += Strings.indent(2, "\n[" + i + "," + j + "]" +
                      Strings.indent(2,boundedBoundSymbols[i][j].toString(depth-1, errors)));
          }
        }
      }
    }

    if (ranges.length > 0) {
      ret += "\nRanges: ";
      for (int i = 0; i < ranges.length; i++)
        ret += Strings.indent(2,(ranges[i] != null ?
                                     ranges[i].toString(depth-1, errors) : "null" ));
    }

    if (tupleOrs != null && tupleOrs.length > 0 /* && tupleOrs[0] */) {
      ret += "\nTupleOrs:   ";
      for (int i = 0; i < tupleOrs.length; i++) {
        ret += Strings.indent(2, (tupleOrs[i] ? "\ntrue" : "\nfalse"));
      }
    }

    if (operands != null) {
      if (operands.length > 0) {
        ret += "\nOperands: " + operands.length;
        for (int i = 0; i < operands.length; i++) {
          ret += Strings.indent(2,
                    (operands[i] == null ? "\nnull" : operands[i].toString(depth-1, errors)));
        }
      }
    }
    else {
      ret += "\nOperands: null";
    }
    return Strings.indent(2, ret);
  }

  /**
   * Displays this node as a String, implementing ExploreNode interface; depth
   * parameter is a bound on the depth of the portion of the tree that is displayed.
   */
  @Override
  public String toString(int depth, Errors errors) {
    if (depth <= 0) return "";
    String sEO = "" ;
    if (this.subExpressionOf != null) {
     sEO = Strings.indent(2,
              "\nsubExpressionOf: " +
              Strings.indent(2, this.subExpressionOf.toString(1, errors))) ;} ;
    return "\n*OpApplNode: " + operator.getName() + "  " + super.toString(depth+1, errors)
           + "  errors: " + (errors != null ? "non-null" : "null")
           + toStringBody(depth, errors) + sEO ;
  }

    @Override
	public String toString(final IValue aValue) {
		this.whole(); // sTLA+
		if (aValue instanceof ITupleValue && allParams.size() == ((ITupleValue) aValue).size()) {
			final StringBuffer result = new StringBuffer();
			
			// The values in aValue are ordered by the varloc of the variable names (see
			// tlc2.tool.TLCStateMut.bind(UniqueString, Value, SemanticNode). Thus, sort
			// allParams - which are unordered - under same varloc order.
			final TreeSet<SymbolNode> s = new TreeSet<SymbolNode>(new java.util.Comparator<SymbolNode>() {
				@Override
				public int compare(SymbolNode o1, SymbolNode o2) {
					return Integer.compare(o1.getName().getVarLoc(), o2.getName().getVarLoc());
				}
			});
			s.addAll(allParams);
			
			int idx = 0;
			for (final SymbolNode sn : s) {
				result.append("/\\ ");
				result.append(sn.getName().toString());

				final IValue value = ((ITupleValue) aValue).getElem(idx++);
				result.append(" = ");
				result.append(Values.ppr(value));
				result.append("\n");
			}
			return result.toString();
		}
		return super.toString(aValue);
	}
  
  @Override
  protected Element getLevelElement(Document doc, SymbolContext context, BiPredicate<SemanticNode, SemanticNode> filter) {
    final ExprOrOpArgNode[] operands = getArgs(); // sTLA+
    Element e = doc.createElement("OpApplNode");

    // TL 2014 - A fix for detecting null representing OTHER inside a case (please refrain from using null as a semantical object),
    // its form is
    // OpApplNode: Operator: $Case - Operands: 3(_,_,OpApplNode: Operator: $Pair - Operands: 2(null,_))
    if (operator.getName().toString().equals("$Case") && operands.length > 1 /* OTHER cannot occur alone in a CASE */) {
      // OTHER should be last operand
       ExprOrOpArgNode lastOperand = operands[operands.length-1];
       if (lastOperand instanceof tla2sany.semantic.OpApplNode) {
          OpApplNode other = (OpApplNode)lastOperand;
          // indeed the OTHER case
          if (other.getOperator().getName().toString().equals("$Pair") && other.getArgs()[0] == null) {
            // we pass a flag that tells any future OpApplNode that a null operand in 0 position should be replaced by the string $Other
            context = new SymbolContext(context);
            context.setFlag(SymbolContext.OTHER_BUG);
          }
       }

    }

    // operator
    Element op = doc.createElement("operator");
    op.appendChild(operator.export(doc,context, filter));
    e.appendChild(op);

    // operands
    Element ope = doc.createElement("operands");
    for (int i=0; i< operands.length; i++) {
      // dealing with the $Case OTHER null bug
      if (i == 0 && operands[0] == null && context.hasFlag(SymbolContext.OTHER_BUG)) {
        Element otherValue = appendText(doc, "StringValue", "$Other");
        ope.appendChild(appendElement(doc, "StringNode", otherValue));
      }
      else {
        ope.appendChild(operands[i].export(doc,context, filter));
      }
    }
    e.appendChild(ope);

    // bound variables (optional)
    if (unboundedBoundSymbols != null | boundedBoundSymbols != null ) {
      Element bvars = doc.createElement("boundSymbols");
      if (unboundedBoundSymbols != null) {
        for (int i=0; i< unboundedBoundSymbols.length; i++) {
          Element bvar = doc.createElement("unbound");
          bvar.appendChild(unboundedBoundSymbols[i].export(doc,context, filter));
          if (tupleOrs != null && tupleOrs[i]) bvar.appendChild(doc.createElement("tuple"));
          bvars.appendChild(bvar);
        }
      }

      if (boundedBoundSymbols != null) {
        for (int i=0; i< boundedBoundSymbols.length; i++) {
          Element bvar = doc.createElement("bound");
          for (int j=0; j<boundedBoundSymbols[i].length; j++)
            bvar.appendChild(boundedBoundSymbols[i][j].export(doc,context, filter));
          if (tupleOrs != null && tupleOrs[i]) bvar.appendChild(doc.createElement("tuple"));
          bvar.appendChild(ranges[i].export(doc,context, filter));
          bvars.appendChild(bvar);
        }
      }
      e.appendChild(bvars);
    }

    return e;
  }
}
