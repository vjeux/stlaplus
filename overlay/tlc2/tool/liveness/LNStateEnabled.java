// Copyright (c) 2003 Compaq Corporation.  All rights reserved.
// Portions Copyright (c) 2003 Microsoft Corporation.  All rights reserved.
// Last modified on Mon 30 Apr 2007 at 15:30:15 PST by lamport
//      modified on Sat Jul 28 00:36:53 PDT 2001 by yuanyu

package tlc2.tool.liveness;

import tla2sany.parser.SyntaxTreeNode;
import tla2sany.semantic.ExprNode;
import tla2sany.semantic.OpApplNode;
import tla2sany.st.TreeNode;
import tlc2.tool.IActionItemList;
import tlc2.tool.ITool;
import tlc2.tool.TLCState;
import tlc2.tool.TLCStateFun;
import tlc2.util.Context;

/**
 * The Enabled Predicate
 * 
 * <p>
 * For any action A, we define <i>Enabled A<i> to be the predicate that is true for a
 * state iff it is possible to take an <i>A<i> step starting in that state.
 * </p>
 * 
 * <p>
 * If action <i>A<i> represents an atomic operation of a program, then <i>Enabled A<i> is
 * true for those states in which it is possible to perform the operation.
 * </p>
 * 
 */
class LNStateEnabled extends LNState {
	private final ExprNode pred;
	private final ExprNode subscript;
	private final boolean isBox;

	public LNStateEnabled(ExprNode pred, Context con, ExprNode subscript, boolean isBox) {
		super(con);
		this.pred = pred;
		this.subscript = subscript;
		this.isBox = isBox;
	}

	// sTLA+: for the compiler, see `Parts`.
	final ExprNode getPred() { return this.pred; }
	final ExprNode getSubscript() { return this.subscript; }
	final boolean isBox() { return this.isBox; }

	/** sTLA+: the answer for the state of the last time, see `Once`: TLC asks for each step from it. `quiet`: whether that may be kept, 1 no, 2 yes. */
	private final tlc2.tool.impl.Once known = new tlc2.tool.impl.Once(0);
	private byte quiet;
	public final boolean eval(ITool tool, TLCState s1, TLCState s2) {
		if (quiet == 0) { quiet = (byte) (tlc2.tool.impl.Once.quiet(tool, getContext(), this.pred, this.subscript) ? 2 : 1); }
		if (quiet == 1 || tlc2.value.impl.Foreign.any || !(tool instanceof tlc2.tool.impl.FastTool)) { return eval1(tool, s1, s2); } // after an error, TLC does it once more and writes down each expression that it comes to
		final tlc2.value.impl.Value k = known.value(s1);
		if (k != null) { final boolean b = ((tlc2.value.impl.BoolValue) k).val; if (tlc2.tool.impl.Once.CHECK && eval1(tool, s1, s2) != b) { throw new IllegalStateException("ENABLED was " + b + " for this state, and isn't any more: " + s1); } return b; }
		final int w = tlc2.output.MP.warned;
		final tlc2.value.IValue[] x = tlc2.tool.impl.Once.still(s1); // before TLC compares anything
		final boolean r = eval1(tool, s1, s2);
		known.keep(x, r ? tlc2.value.impl.BoolValue.ValTrue : tlc2.value.impl.BoolValue.ValFalse, w);
		return r;
	}
	private boolean eval1(ITool tool, TLCState s1, TLCState s2) {
		// Note that s2 is useless.
		if (this.isBox && this.subscript != null) {
			return true;
		}

		TLCState sfun = TLCStateFun.Empty;
		Context c1 = Context.branch(getContext());
		if (this.subscript != null) {
			sfun = tool.enabled(this.pred, c1, s1, sfun, this.subscript, IActionItemList.CHANGED);
		} else {
			sfun = tool.enabled(this.pred, c1, s1, sfun);
		}
		return sfun != null;
	}

	public final void toString(StringBuffer sb, String padding) {
		sb.append("ENABLED ");
		if (this.subscript == null) {
			this.pred.toString(sb, padding + "        ");
		} else {
			sb.append((this.isBox) ? "[" : "<");
			this.pred.toString(sb, padding + "         ");
			sb.append(((this.isBox) ? "]_" : ">_") + this.subscript);
		}
	}
	
	/* (non-Javadoc)
	 * @see tlc2.tool.liveness.LiveExprNode#toDotViz()
	 */
	public String toDotViz() {
		final StringBuffer sb = new StringBuffer();
		if (this.pred instanceof OpApplNode) {
			final OpApplNode oan = (OpApplNode) this.pred;
			sb.append("(");
			// Zeros
			final TreeNode[] zero = oan.getTreeNode().zero();
			for (TreeNode treeNode : zero) {
				// TreeNode is interface with only STN being impl => unchecked
				// cast is safe.
				SyntaxTreeNode stn = (SyntaxTreeNode) treeNode;
				sb.append(stn.getHumanReadableImage());
			}
			// Ones
			final TreeNode[] one = oan.getTreeNode().one();
			if (one != null) {
				for (TreeNode treeNode : one) {
					SyntaxTreeNode stn = (SyntaxTreeNode) treeNode;
					sb.append(stn.getHumanReadableImage());
				}
			}
			sb.append(")");
		} else {
			toString(sb, "");
		}
		return sb.toString();
	}

}
