package tlc2.tool.impl;

import tlc2.tool.*;
import tlc2.tool.coverage.CostModel;

/**
 * The states in which an expression is worked out, and how. TLC hands these four from each expression to all of its parts, and for nearly all of them they are the same. So they are one object here, which nobody ever changes, and the evaluator hands that on instead of four arguments.
 */
public final class Moment {
  public final TLCState s0, s1; public final int control; public final CostModel cm; private Moment lazy; /** See `Answers`. */ Answers answers;
  public Moment(final TLCState s0, final TLCState s1, final int control, final CostModel cm) { this.s0 = s0; this.s1 = s1; this.control = control; this.cm = cm; }
  /** The same for a function that is only applied: it doesn't have to be listed (`EvalControl.KeepLazy`). Only one thread has a moment. */
  final Moment lazy() { Moment l = this.lazy; if (l == null) this.lazy = l = EvalControl.isKeepLazy(this.control) ? this : this.other(EvalControl.setKeepLazy(this.control), this.cm); return l; }
  /** With `-coverage`, each expression has counts of its own. */
  final Moment with(final CostModel cm) { return cm == this.cm ? this : this.other(this.control, cm); }
  /** Who has asked for the answers of this thread already needs not do that again. */
  private final Moment other(final int control, final CostModel cm) { final Moment m = new Moment(this.s0, this.s1, control, cm); m.answers = this.answers; return m; }
}
