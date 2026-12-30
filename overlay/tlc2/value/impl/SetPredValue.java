// Copyright (c) 2003 Compaq Corporation.  All rights reserved.
// Portions Copyright (c) 2003 Microsoft Corporation.  All rights reserved.
// Last modified on Wed 12 Jul 2017 at 16:10:00 PST by ian morris nieves
//      modified on Thu  5 Jul 2007 at  4:44:23 PST by lamport
//      modified on Fri Aug 10 15:10:04 PDT 2001 by yuanyu

package tlc2.value.impl;

import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;

import tla2sany.semantic.FormalParamNode;
import tla2sany.semantic.SemanticNode;
import tlc2.TLCGlobals;
import tlc2.tool.EvalException;
import tlc2.tool.FingerprintException;
import tlc2.tool.ITool;
import tlc2.tool.TLCState;
import tlc2.tool.coverage.CostModel;
import tlc2.util.Context;
import tlc2.value.IBoolValue;
import tlc2.value.IMVPerm;
import tlc2.value.IValue;
import tlc2.value.IValueOutputStream;
import tlc2.value.Values;
import util.Assert;

public class SetPredValue extends EnumerableValue implements Enumerable {
  public final Object vars;           // FormalParamNode or FormalParamNode[]
    /***********************************************************************
    * Was OpDeclNode or OpDeclNode[].                                      *
    ***********************************************************************/
  public volatile Value inVal;  // the in value or the real set
  public final SemanticNode pred;     // the predicate
  public final ITool tool;             // null iff inVal is the real set
  /**
   * true after inVal has been converted to a SetEnumValue.  I assume this
   * implies (inVal instanceof SetEnumValue) too but the serialization
   * might interfere.
   * MAK 07/18/2019
   */
  private volatile boolean converted = false;
  private Value was; // sTLA+: the set as it was written, for a copy that has to forget its list
  boolean converted() { return converted; }
  /** sTLA+: the members that `more` has found, for whoever makes the list. */
  private volatile SetEnumValue found;
  /** sTLA+: only one thread gets them: two would sort the same list at the same time. */
  private synchronized SetEnumValue found() { final SetEnumValue l = this.found; this.found = null; return l; }
  /** sTLA+: whether it has more than n members. If not, it keeps them: nobody has to go through the set below once more to list them. */
  final boolean more(long n) {
    if (this.converted) return ((SetEnumValue) this.inVal).elems.size() > n;
    final boolean isNorm = this.isNormalized(); // before, as in `toSetEnum`: somebody can sort the set below at any time, and what is found here stays in the old order
    ValueVec l = new ValueVec(); ValueEnumeration e = this.elements(); Value v;
    while ((v = e.nextElement()) != null) { if (l.size() >= n) return true; l.addElement(v); }
    this.found = new SetEnumValue(l, isNorm, cm); return false;
  }
  /** sTLA+: a filter that has its list already. */
  SetPredValue(SetEnumValue list) { this(new FormalParamNode[0], list, null, null, Context.Empty, TLCState.Empty, null, tlc2.tool.EvalControl.Clear); converted = true; }
  /**
   * sTLA+: for an evaluator that only knows the members, see `stla.spec.Compiler.valued`. They come in TLC's order, and each one once, so TLC does everything as with a filter that has no list yet: it goes through them, compares it, counts it, takes its fingerprint and prints it. Two things are
   * different. `x \in {y \in S : P(y)}` asks S and P as long as there is no list, and that can fail, or say FALSE, where a look at the list fails. And `IsFiniteSet` asks S, which can fail although TLC finds all of its members: `(SUBSET (Nat \cap Int)) \X {}` is empty. There this stops, and then TLC's evaluator does all of it with the filter itself.
   */
  static SetPredValue only(SetEnumValue members) { final SetPredValue f = new SetPredValue(members); f.only = true; return f; }
  private boolean only;
  private void known() { if (this.only) throw new tlc2.tool.impl.QuietTool.Stop("a filter of which only the members are known"); }
  /**
   * sTLA+: the members of a constant, in the order in which they come from the set below, once somebody has gone through all of them. A quantifier, a CHOOSE or another filter goes through the whole set below again in TLC, with the same result. `inVal` and `converted` stay as they are: whether TLC
   * itself has a list can be noticed. See `Again`.
   */
  private transient volatile Value[] members;
  /** sTLA+: whether nobody works out the condition again: there is a list, this one or TLC's. */
  final boolean kept() { return this.converted || this.members() != null; }
  /** sTLA+: how many definitions had a value when somebody has seen that `members` can be taken. */
  transient int looked;
  /** sTLA+: `members`, if they can still be taken, see `Again.holds`. */
  private Value[] members() {
    final Value[] l = this.members; if (l == null) return null; final int n = Again.values(); if (this.looked == n) return l;
    if (Again.holds(this)) { this.looked = n; return l; } this.constant = false; this.members = null; return null;
  }
  /** sTLA+: whether this is a constant, so that somebody may come again, and nothing speaks against such a list so far. */
  transient boolean constant;
  void forget() { if (converted && was != null) { inVal = was; converted = false; } }
  public final Context con;
  public final TLCState state;
  public final TLCState pstate;
  public final int control;
  /** sTLA+: the condition for one who goes through the set, see `tlc2.tool.impl.Quick`: 1 if it holds for a member, 0 if not, 2 if it isn't a boolean. */
  public abstract static class Quick { public abstract int test(Value v); public abstract int test(Value[] l); /** The same for `x \in S`, which asks once. */ public abstract int asked(Value v); public abstract int asked(Value[] l); }
  private Quick quick(final boolean one) { return this.tool instanceof tlc2.tool.impl.FastTool ? ((tlc2.tool.impl.Tool) this.tool).quick(this, one) : null; }
  public final CostModel cm() { return this.cm; }

  /* Constructor */
  public SetPredValue(Object vars, Value  inVal, SemanticNode pred, ITool tool,
          Context con, TLCState s0, TLCState s1, int control) {
    this.vars = vars;
    this.inVal = inVal;
    this.pred = pred;
    this.tool = tool;
    this.con = con;
    this.state = s0.copy();
    if (s1 != null) {
        this.pstate = s1.copy();
    } else {
        this.pstate = null;
    }
      /**
       * The two copy()s above were added by YY on 12 Mar 2010 to fix the
       * following bug: When a lazily evaluated expression is saved, the
       * state under which it should be evaluated must be saved.  The
       * s0 and s1 objects with which this method is called can be modified
       * after the call, so copies must be made.
       */
    this.control = control;
  }

  public SetPredValue(Object vars, Value  inVal, SemanticNode pred, ITool tool,
          Context con, TLCState s0, TLCState s1, int control, CostModel cm) {
	  this(vars, inVal, pred, tool, con, s0, s1, control);
	  this.cm = cm;
  }
  
	public SetPredValue(SetPredValue other, ITool tool) {
		this(other.vars, other.inVal, other.pred, tool, other.con, other.state, other.pstate, other.control, other.cm);
	}

  @Override
  public final byte getKind() { return SETPREDVALUE; }

  @Override
  public final int compareTo(Object obj) {
    try {
      return this.convertAndCache().compareTo(obj);
    }
    catch (RuntimeException | OutOfMemoryError e) {
      if (hasSource()) { throw FingerprintException.getNewHead(this, e); }
      else { throw e; }
    }
  }

  public final boolean equals(Object obj) {
    try {
      return this.convertAndCache().equals(obj);
    }
    catch (RuntimeException | OutOfMemoryError e) {
      if (hasSource()) { throw FingerprintException.getNewHead(this, e); }
      else { throw e; }
    }
  }

  @Override
  public final boolean member(Value elem) {
    known(); // sTLA+
    try {
      if (this.converted) {
        return this.inVal.member(elem);
      }
      if (this.tool instanceof tlc2.tool.impl.QuietTool) ((tlc2.tool.impl.QuietTool) this.tool).meets(this.inVal, elem); // sTLA+: TLC's own set may have a list by now, and is searched in another way
      try {
        if (this.tool instanceof tlc2.tool.impl.QuietTool ? Filled.member(this.inVal, elem) : this.inVal.member(elem)) {
          final Quick quick = quick(true); int holds = -1; // sTLA+: as in `Enumerator.nextElement`
          Context con1 = this.con;
          if (this.vars instanceof FormalParamNode) {
            if (quick != null) holds = quick.asked(elem); else // sTLA+
            con1 = con1.cons((FormalParamNode)this.vars, elem);
          }
          else {
            FormalParamNode[] ids = (FormalParamNode[])this.vars;
            TupleValue tv = (TupleValue) elem.toTuple();
            if ((tv != null) && (tv.elems.length == ids.length)) {
              Value [] vals = ((TupleValue)tv).elems;
              if (quick != null) holds = quick.asked(vals); else // sTLA+
              for (int i = 0; i < ids.length; i++) {
                con1 = con1.cons(ids[i], vals[i]);
              }
            }
            else {
              Assert.fail("Attempted to check if the value:\n" + Values.ppr(elem.toString()) +
              "\nis an element of a set of " + ids.length + "-tuples.", getSource());
            }
          }
          Value  res = holds >= 0 ? holds == 1 ? BoolValue.ValTrue : holds == 0 ? BoolValue.ValFalse : null : (Value) this.tool.eval(this.pred, con1, this.state, this.pstate, this.control); // sTLA+
          if (!(res instanceof IBoolValue)) {
            Assert.fail("The evaluation of predicate " + this.pred +
                  " yielded non-Boolean value.", getSource());
          }
          return ((BoolValue)res).val;
        }
      }
      catch (EvalException e) {
        Assert.fail("Cannot decide if element:\n" + Values.ppr(elem.toString()) +
        "\n is element of:\n" + Values.ppr(this.inVal.toString()) +
        "\nand satisfies the predicate " + this.pred, getSource());
      }
      return false;
    }
    catch (RuntimeException | OutOfMemoryError e) {
      if (hasSource()) { throw FingerprintException.getNewHead(this, e); }
      else { throw e; }
    }
  }

  @Override
  public final boolean isFinite() {
    known(); // sTLA+
    try {
      if (!(this.inVal.isFinite())) {
        Assert.fail("Attempted to check if expression of form {x \\in S : p(x)} is a " +
        "finite set, but cannot check if S:\n" + Values.ppr(this.inVal.toString()) +
        "\nis finite.", getSource());
      }
      return true;
    }
    catch (RuntimeException | OutOfMemoryError e) {
      if (hasSource()) { throw FingerprintException.getNewHead(this, e); }
      else { throw e; }
    }
  }

  @Override
  public final Value takeExcept(ValueExcept ex) {
    try {
      if (ex.idx < ex.path.length) {
        Assert.fail("Attempted to apply EXCEPT to the set " + Values.ppr(this.toString()) + ".", getSource());
      }
      return ex.value;
    }
    catch (RuntimeException | OutOfMemoryError e) {
      if (hasSource()) { throw FingerprintException.getNewHead(this, e); }
      else { throw e; }
    }
  }

  @Override
  public final Value takeExcept(ValueExcept[] exs) {
    try {
      if (exs.length != 0) {
        Assert.fail("Attempted to apply EXCEPT to the set " + Values.ppr(this.toString()) + ".", getSource());
      }
      return this;
    }
    catch (RuntimeException | OutOfMemoryError e) {
      if (hasSource()) { throw FingerprintException.getNewHead(this, e); }
      else { throw e; }
    }
  }

  @Override
  public final int size() {
    try {
      return this.convertAndCache().size();
    }
    catch (RuntimeException | OutOfMemoryError e) {
      if (hasSource()) { throw FingerprintException.getNewHead(this, e); }
      else { throw e; }
    }
  }

  private final void readObject(ObjectInputStream ois) throws IOException, ClassNotFoundException {
    this.inVal = (Value )ois.readObject();
    this.converted = true;
  }

  private final void writeObject(ObjectOutputStream oos) throws IOException {
    oos.writeObject(this.convertAndCache());
  }

  /* This method normalizes (destructively) this set. */
  @Override
  public final boolean isNormalized() {
    try {
      return this.inVal.isNormalized();
    }
    catch (RuntimeException | OutOfMemoryError e) {
      if (hasSource()) { throw FingerprintException.getNewHead(this, e); }
      else { throw e; }
    }
  }

  @Override
  public final Value normalize() {
    try {
      this.inVal.normalize();
      return this;
    }
    catch (RuntimeException | OutOfMemoryError e) {
      if (hasSource()) { throw FingerprintException.getNewHead(this, e); }
      else { throw e; }
    }
  }

  @Override
  public final void deepNormalize() {
	  try {
      inVal.deepNormalize();
	    }
	    catch (RuntimeException | OutOfMemoryError e) {
	      if (hasSource()) { throw FingerprintException.getNewHead(this, e); }
	      else { throw e; }
	    }
  }

  @Override
  public final boolean isDefined() { return true; }

  @Override
  public final IValue deepCopy() { return this; }

  /* The fingerprint method */
  @Override
  public final long fingerPrint(long fp) {
    try {
      return this.convertAndCache().fingerPrint(fp);
    }
    catch (RuntimeException | OutOfMemoryError e) {
      if (hasSource()) { throw FingerprintException.getNewHead(this, e); }
      else { throw e; }
    }
  }

  @Override
  public final IValue permute(IMVPerm perm) {
    try {
      return this.convertAndCache().permute(perm);
    }
    catch (RuntimeException | OutOfMemoryError e) {
      if (hasSource()) { throw FingerprintException.getNewHead(this, e); }
      else { throw e; }
    }
  }

  private final SetEnumValue convertAndCache() {
    if (!this.converted) {
      final SetEnumValue val = (SetEnumValue) this.toSetEnum();
      val.normalize();
      if (this.tool instanceof tlc2.tool.impl.QuietTool) this.was = this.inVal;
      this.inVal = val;
      this.converted = true;
      this.members = null; // sTLA+
      return val;
    }
    return (SetEnumValue) this.inVal;
  }

  @Override
  public Value toSetEnum() {
      if (this.converted) {
    	  return (SetEnumValue) this.inVal;
      }
      final SetEnumValue known = this.found == null ? null : this.found(); if (known != null) return known; // sTLA+
      // Read before enumerating, because another worker may concurrently replace
      // inVal with its (normalized) enumeration.
      final boolean isNorm = this.isNormalized();
      ValueVec vals = new ValueVec();
      ValueEnumeration Enum = this.elements();
      Value  elem;
      while ((elem = Enum.nextElement()) != null) {
        vals.addElement(elem);
      }
      if (coverage) {cm.incSecondary(vals.size());}
      return new SetEnumValue(vals, isNorm, cm);
  }

  @Override
  public void write(final IValueOutputStream vos) throws IOException {
	  this.convertAndCache().write(vos);
  }

  /* The string representation of the value. */
  @Override
  public final StringBuffer toString(StringBuffer sb, int offset, boolean swallow) {
    try {
      try {
        if (TLCGlobals.expand) {
          Value  val = this.toSetEnum();
          return val.toString(sb, offset, swallow);
        }
      }
      catch (Throwable e) { if (!swallow) throw e; }

      sb.append("{");
      if (this.vars instanceof FormalParamNode) {
        sb.append(((FormalParamNode)this.vars).getName());
      }
      else {
        FormalParamNode[] ids = (FormalParamNode[])this.vars;
        if (ids.length != 0) sb.append(ids[0].getName());
        for (int i = 1; i < ids.length; i++) {
          sb.append(", " + ids[i].getName());
        }
      }
      sb.append(" \\in " + this.inVal + " : <expression ");
      sb.append(this.pred + "> }");
      return sb;
    }
    catch (RuntimeException | OutOfMemoryError e) {
      if (hasSource()) { throw FingerprintException.getNewHead(this, e); }
      else { throw e; }
    }
  }

  @Override
  public final ValueEnumeration elements() {
    try {
      if (this.converted) {
        return ((SetEnumValue)this.inVal).elements();
      }
      final Value[] l = this.members(); if (l != null) return new Again.Members(l); // sTLA+
      return new Enumerator();
    }
    catch (RuntimeException | OutOfMemoryError e) {
      if (hasSource()) { throw FingerprintException.getNewHead(this, e); }
      else { throw e; }
    }
  }

  final class Enumerator implements ValueEnumeration {
    ValueEnumeration Enum;
    private Again had = constant ? new Again() : null; // sTLA+: what has come so far, if it may be kept
    private Again.Members again; // sTLA+: the list, for whoever begins again and finds one
    private Quick quick; private boolean asked; // sTLA+: see `Quick`

    public Enumerator() {
      if (!(inVal instanceof Enumerable)) {
        Assert.fail("Attempted to enumerate { x \\in S : p(x) } when S:\n" +
              Values.ppr(inVal.toString()) + "\nis not enumerable", getSource());
      }
      this.Enum = ((Enumerable)inVal).elements();
    }

    @Override
    public final void reset() {
      final Value[] l = members(); if (l != null) { again = new Again.Members(l); return; } // sTLA+
      this.Enum.reset(); had = constant ? new Again() : null;
    }

    @Override
    public final Value nextElement() {
    	if (again != null) return again.nextElement(); // sTLA+
    	if (!asked) { asked = true; quick = quick(false); } // sTLA+
    	Value  elem;
      while ((elem = this.Enum.nextElement()) != null) {
    	  if (coverage) { cm.incSecondary(); }
        Context con1 = con;
        int holds = -1; // sTLA+: the answer of `quick`
        if (vars instanceof FormalParamNode) {
          if (quick != null) holds = quick.test(elem); else // sTLA+
          con1 = con1.cons((FormalParamNode)vars, elem);
        }
        else {
          FormalParamNode[] ids = (FormalParamNode[])vars;
          TupleValue tv = (TupleValue) elem.toTuple();
          if ((tv != null) &&
              (((TupleValue)tv).elems.length == ids.length)) {
            Value [] vals = ((TupleValue)tv).elems;
            if (quick != null) holds = quick.test(vals); else // sTLA+
            for (int i = 0; i < ids.length; i++) {
              con1 = con1.cons(ids[i], vals[i]);
            }
          }
          else {
            Assert.fail("Attempted to check if the value:\n" + Values.ppr(elem.toString()) +
            "\nis an element of a set of " + ids.length + "-tuples.", getSource());
          }
        }
        Value  res = holds >= 0 ? holds == 1 ? BoolValue.ValTrue : holds == 0 ? BoolValue.ValFalse : null : (Value) tool.eval(pred, con1, state, pstate, control, cm); // sTLA+
        if (!(res instanceof IBoolValue)) {
          Assert.fail("Evaluating predicate " + pred + " yielded non-Boolean value.", getSource());
        }
        if (((BoolValue)res).val) { if (had != null && !had.add(elem)) { had = null; constant = false; } return elem; } // sTLA+
      }
      if (had != null) { final Value[] l = had.all(SetPredValue.this); had = null; if (l == null) constant = false; else members = l; } // sTLA+
      return null;
    }

  }

}
