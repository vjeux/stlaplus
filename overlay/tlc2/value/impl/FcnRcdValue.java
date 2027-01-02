// Copyright (c) 2003 Compaq Corporation.  All rights reserved.
// Portions Copyright (c) 2003 Microsoft Corporation.  All rights reserved.
// Last modified on Wed 12 Jul 2017 at 16:10:00 PST by ian morris nieves
//      modified on Sat 23 February 2008 at 10:07:06 PST by lamport
//      modified on Fri Aug 10 15:07:25 PDT 2001 by yuanyu

package tlc2.value.impl;

import stla.spec.Stamp;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Random;

import tlc2.tool.FingerprintException;
import tlc2.tool.TLCState;
import tlc2.tool.coverage.CostModel;
import tlc2.util.FP64;
import tlc2.value.IFcnRcdValue;
import tlc2.value.IMVPerm;
import tlc2.value.IValue;
import tlc2.value.IValueInputStream;
import tlc2.value.IValueOutputStream;
import tlc2.value.ValueInputStream;
import tlc2.value.Values;
import util.Assert;
import util.TLAConstants;
import util.ToolIO;
import util.UniqueString;

public class FcnRcdValue extends Value implements FunctionValue, IFcnRcdValue {
	
	// -Dtlc2.value.impl.FcnRcdValue.threshold=16
	private static final int LINEAR_SEARCH_THRESHOLD = Integer.getInteger(FcnRcdValue.class.getName() + ".threshold", 32);
	static {
		if (LINEAR_SEARCH_THRESHOLD != 32) {
			ToolIO.out.println("FcnRcdValue#threshold is: " + LINEAR_SEARCH_THRESHOLD);
		}
	}
	
  public final Value[] domain;
  public final IntervalValue intv;
  public final Value[] values;
  // Workers may share this function, so normalize() sorts domain and values in
  // place under a lock. A method that reads them unsorted reads snapshot().
  private volatile boolean isNorm;
  /** sTLA+: see {@link Itself}. */
  transient boolean plain, right; transient int whole;
  /** sTLA+: see `Among`. */ transient byte sure;
//  private int[] indexTbl;  // speed up function application
  public static final Value EmptyFcn = new FcnRcdValue(new Value[0], new Value[0], true);

  /** sTLA+: how many arguments there were in functions whose arguments are numbers in a list, and in those with a model value among them, one bit for each number: see `Mixed.apart`. */
  private static volatile long listed, named;
  private static void note(final Value[] d, final boolean sorted) {
    final long b = 1L << Math.min(d.length, 63); if (d[0] instanceof IntValue && (listed & b) == 0) add(b, 0);
    if ((named & b) != 0) return; if (d[0] instanceof ModelValue) { add(0, b); return; }
    if (!sorted) for (final Value v : d) if (v instanceof ModelValue) { add(0, b); return; } // in a sorted list they stand first
  }
  private static synchronized void add(final long l, final long m) { listed |= l; named |= m; if ((listed & named) != 0) Mixed.apart = true; }

  /* Constructor */
  public FcnRcdValue(Value[] domain, Value[] values, boolean isNorm) {
    this.domain = domain;
    this.values = values;
    this.intv = null;
    this.isNorm = isNorm;
    if (domain != null && domain.length > 0) note(domain, isNorm); // sTLA+
//    this.indexTbl = null;
  }

  public FcnRcdValue(IntervalValue intv, Value[] values) {
    this.intv = intv;
    this.values = values;
    this.domain = null;
    this.isNorm = true;
//    this.indexTbl = null;
  }

  public FcnRcdValue(IntervalValue intv, Value[] values, CostModel cm) {
	  this(intv, values);
	  this.cm = cm;
  }

  private FcnRcdValue(FcnRcdValue fcn, Value[] values) {
    this.domain = fcn.domain;
    this.intv = fcn.intv;
    this.values = values;
    this.isNorm = fcn.isNorm;
//    this.indexTbl = fcn.indexTbl;
  }

  public FcnRcdValue(ValueVec elems, Value[] values, boolean isNorm) {
	  this(elems.toArray(), values, isNorm);
  }

  public FcnRcdValue(ValueVec elems, Value[] values, boolean isNorm, CostModel cm) {
	  this(elems, values, isNorm);
	  this.cm = cm;
  }

  public FcnRcdValue(Value[] domain, Value[] values, boolean isNorm, CostModel cm) {
	  this(domain, values, isNorm);
	  this.cm = cm;
  }

	public FcnRcdValue(final List<Value> vals) {
		this(new IntervalValue(1, vals.size()), vals.toArray(Value[]::new));
	}

  public FcnRcdValue(final Map<Value, Value> pairs) {
	  this(pairs, false);
  }

  public FcnRcdValue(final Map<Value, Value> pairs, final boolean isNorm) {
	  this(pairs.keySet().toArray(Value[]::new), pairs.values().toArray(Value[]::new), isNorm);
  }

  @Override
  public final byte getKind() { return FCNRCDVALUE; }

//  /* We create an index only when the domain is not very small. */
//  private final void createIndex() {
//    if (this.domain != null && this.domain.length > 10) {
//      int len = this.domain.length * 2 + 1;
//
//      int[] tbl = new int[len];
//      Arrays.fill(tbl, -1);
//
//      synchronized(this) {
//        for (int i = 0; i < this.domain.length; i++) {
//          int loc = (this.domain[i].hashCode() & 0x7FFFFFFF) % len;
//          while (tbl[loc] != -1) {
//            loc = (loc + 1) % len;
//          }
//          tbl[loc] = i;
//        }
//      }
//
//      synchronized(this) { this.indexTbl = tbl; }
//    }
//  }
//
//  private final int lookupIndex(Value arg) {
//    int len = this.indexTbl.length;
//    int loc = (arg.hashCode() & 0x7FFFFFFF) % len;
//    while (true) {
//      int idx = this.indexTbl[loc];
//      if (idx == -1) {
//        Assert.fail("Attempted to apply function:\n" + Values.ppr(this.toString()) +
//              "\nto argument " + Values.ppr(arg.toString()) +
//              ", which is not in the domain of the function.", getSource());
//      }
//      if (this.domain[idx].equals(arg)) {
//        return idx;
//      }
//      loc = (loc + 1) % len;
//    }
//  }

  @Override
  public final int compareTo(Object obj) {
    if (this == obj && Itself.clear(this)) return 0; // sTLA+
    try {

			final FcnRcdValue fcn = obj instanceof Value ? (FcnRcdValue) ((Value) obj).toFcnRcd() : null;
			if (fcn == null) {
				if (obj instanceof ModelValue) {
				      return ((ModelValue) obj).modelValueCompareTo(this);
				}
				Assert.fail("Attempted to compare the function " + Values.ppr(this.toString()) + " with the value:\n"
						+ Values.ppr(obj.toString()), getSource());
			}
			this.normalize();
			fcn.normalize();

			final int result = this.values.length - fcn.values.length;
			if (result != 0) {
				return result;
			}

			if (this.intv != null) {
				return compareToInterval(fcn);
			} else {
				return compareOtherInterval(fcn);
			}

    }
    catch (RuntimeException | OutOfMemoryError e) {
      if (hasSource()) { throw FingerprintException.getNewHead(this, e); }
      else { throw e; }
    }
  }

  private final int compareOtherInterval(final FcnRcdValue fcn) {
	int result;
	if (fcn.intv != null) {
		for (int i = 0; i < this.domain.length; i++) {
			final Value dElem = this.domain[i];
			if (!(dElem instanceof IntValue)) {
				Assert.fail(
						"Attempted to compare integer with non-integer\n" + Values.ppr(dElem.toString()) + ".", getSource());
			}
			final long intervalElement = (long) fcn.intv.low + i;
			final long domainElement = ((IntValue) dElem).val;
			result = domainElement < intervalElement ? -1 : domainElement == intervalElement ? 0 : 1;
			if (result != 0) {
				return result;
			}
		}
		for (int i = 0; i < this.domain.length; i++) {
			result = (this.values[i] != null ? Among.order(this.values[i], fcn.values[i]) : this.values[i].compareTo(fcn.values[i])); // sTLA+: the same
			if (result != 0) {
				return result;
			}
		}
	} else {
		for (int i = 0; i < this.domain.length; i++) {
			result = (this.domain[i] != null ? Among.order(this.domain[i], fcn.domain[i]) : this.domain[i].compareTo(fcn.domain[i])); // sTLA+: the same
			if (result != 0) {
				return result;
			}
		}
		for (int i = 0; i < this.domain.length; i++) {
			result = (this.values[i] != null ? Among.order(this.values[i], fcn.values[i]) : this.values[i].compareTo(fcn.values[i])); // sTLA+: the same
			if (result != 0) {
				return result;
			}
		}
	}
	return 0;
  }

  private final int compareToInterval(final FcnRcdValue fcn) {
  	int result;
  	if (this.values.length == 0) {
  		return 0;
  	}
  	if (fcn.intv != null) {
		  result = this.intv.low < fcn.intv.low ? -1 : this.intv.low == fcn.intv.low ? 0 : 1;
  		if (result != 0) {
  			return result;
  		}
  		for (int i = 0; i < this.values.length; i++) {
  			result = (this.values[i] != null ? Among.order(this.values[i], fcn.values[i]) : this.values[i].compareTo(fcn.values[i])); // sTLA+: the same
  			if (result != 0) {
  				return result;
  			}
  		}
  	} else {
  		for (int i = 0; i < fcn.domain.length; i++) {
  			final Value dElem = fcn.domain[i];
  			if (!(dElem instanceof IntValue)) {
  				Assert.fail(
  						"Attempted to compare integer with non-integer:\n" + Values.ppr(dElem.toString()) + ".", getSource());
  			}
			  final long intervalElement = (long) this.intv.low + i;
			  final long domainElement = ((IntValue) dElem).val;
			  result = intervalElement < domainElement ? -1 : intervalElement == domainElement ? 0 : 1;
  			if (result != 0) {
  				return result;
  			}
  		}
  		for (int i = 0; i < fcn.domain.length; i++) {
  			result = (this.values[i] != null ? Among.order(this.values[i], fcn.values[i]) : this.values[i].compareTo(fcn.values[i])); // sTLA+: the same
  			if (result != 0) {
  				return result;
  			}
  		}
  	}
  	return 0;
  }
  
  public final boolean equals(Object obj) {
    if (this == obj && Itself.clear(this)) return true; // sTLA+
    try {

      FcnRcdValue fcn = obj instanceof Value ? (FcnRcdValue) ((Value)obj).toFcnRcd() : null;
      if (fcn == null) {
        if (obj instanceof ModelValue)
           return ((ModelValue) obj).modelValueEquals(this) ;
        Assert.fail("Attempted to check equality of the function " + Values.ppr(this.toString()) +
        " with the value:\n" + Values.ppr(obj.toString()), getSource());
      }
      this.normalize();
      fcn.normalize();

      if (this.intv != null) {
        if (fcn.intv != null) {
          if (!this.intv.equals(fcn.intv)) return false;
          for (int i = 0; i < this.values.length; i++) {
            if (!(this.values[i] != null ? Among.equal(this.values[i], fcn.values[i]) : this.values[i].equals(fcn.values[i]))) // sTLA+: the same
              return false;
          }
        }
        else {
          if (fcn.domain.length != this.intv.size()) return false;
          for (int i = 0; i < fcn.domain.length; i++) {
            Value dElem = fcn.domain[i];
            if (!(dElem instanceof IntValue)) {
              Assert.fail("Attempted to compare an integer with non-integer:\n" +
              Values.ppr(dElem.toString()) + ".", getSource());
            }
            if ((long) ((IntValue)dElem).val != (long) this.intv.low + i) {
              return false;
            }
          }
          for (int i = 0; i < fcn.values.length; i++) {
              if (!(this.values[i] != null ? Among.equal(this.values[i], fcn.values[i]) : this.values[i].equals(fcn.values[i]))) { // sTLA+: the same
                return false;
              }
          }
        }
      }
      else {
        if (this.values.length != fcn.values.length) return false;
        if (fcn.intv != null) {
          for (int i = 0; i < this.domain.length; i++) {
            Value dElem = this.domain[i];
            if (!(dElem instanceof IntValue)) {
              Assert.fail("Attempted to compare an integer with non-integer:\n" +
              Values.ppr(dElem.toString()) + ".", getSource());
            }
            if ((long) ((IntValue)dElem).val != (long) fcn.intv.low + i) {
              return false;
            }
          }
          for (int i = 0; i < this.values.length; i++) {
              if (!(this.values[i] != null ? Among.equal(this.values[i], fcn.values[i]) : this.values[i].equals(fcn.values[i]))) { // sTLA+: the same
                return false;
              }
          }
        }
        else {
          if (this.domain != fcn.domain || this.sure != Among.SURE) for (int i = 0; i < this.domain.length; i++) { // sTLA+: a function that an EXCEPT has made has the list of the one before
            if (!(this.domain[i] != null ? Among.equal(this.domain[i], fcn.domain[i]) : this.domain[i].equals(fcn.domain[i]))) {
              return false;
            }
          }
          for (int i = 0; i < this.values.length; i++) {
              if (!(this.values[i] != null ? Among.equal(this.values[i], fcn.values[i]) : this.values[i].equals(fcn.values[i]))) { // sTLA+: the same
                return false;
              }
          }
        }
      }
      return true;

    }
    catch (RuntimeException | OutOfMemoryError e) {
      if (hasSource()) { throw FingerprintException.getNewHead(this, e); }
      else { throw e; }
    }
  }

  @Override
  public final boolean member(Value elem) {
    try {
      Assert.fail("Attempted to check if the value:\n" + Values.ppr(elem.toString()) +
      "\nis an element of the function " + Values.ppr(this.toString()), getSource());
      return false;  // make compiler happy
    }
    catch (RuntimeException | OutOfMemoryError e) {
      if (hasSource()) { throw FingerprintException.getNewHead(this, e); }
      else { throw e; }
    }
  }

  @Override
  public final boolean isFinite() { return true; }

  @Override
  public final Value apply(Value arg, int control) {
    try {
    	Value result = this.select(arg);
      if (result == null) {
        Assert.fail("Attempted to apply function:\n" + Values.ppr(this.toString()) +
        "\nto argument " + Values.ppr(arg.toString()) + ", which is" +
        " not in the domain of the function.", getSource());
      }
      return result;
    }
    catch (RuntimeException | OutOfMemoryError e) {
      if (hasSource()) { throw FingerprintException.getNewHead(this, e); }
      else { throw e; }
    }
  }

  @Override
  public final Value select(Value arg) {
    try {

      if (this.intv != null) {
          // domain is represented as an integer interval:
          if (!(arg instanceof IntValue)) {
            Assert.fail("Attempted to apply function with integer domain to" +
                  " the non-integer argument " + Values.ppr(arg.toString()), getSource());
          }
          int idx = ((IntValue)arg).val;
          if ((idx >= this.intv.low) && (idx <= this.intv.high)) {
            final long offset = (long) idx - this.intv.low;
            // Evaluator-produced functions satisfy values.length == intv.size(),
            // so an in-domain index always has an offset within values. The
            // bounds check is retained out of an abundance of caution.
            return offset < this.values.length ? this.values[(int) offset] : null;
          }
          return null;
      }
      else {
    	  return snapshot().selectBinarySearch(arg);
      }
    }
    catch (RuntimeException | OutOfMemoryError e) {
      if (hasSource()) { throw FingerprintException.getNewHead(this, e); }
      else { throw e; }
    }
  }
  
  // This implementation has a concurrency bug: https://github.com/tlaplus/tlaplus/issues/439
//  final Value selectIndexTable(final Value arg) {
//    // domain is represented as an array of values:
//    if (this.indexTbl != null) {
//      return this.values[this.lookupIndex(arg)];
//    }
//    if (this.isNorm) {
//    	this.createIndex();
//    }
//    if (this.indexTbl != null) {
//      return this.values[this.lookupIndex(arg)];
//    }
//    else {
//	  return selectLinearSearch(arg);
//    }
//  }

  final Value selectLinearSearch(final Value arg) {
      // domain is represented as an array of values:
      int len = this.domain.length;
      for (int i = 0; i < len; i++) {
        if ((this.domain[i] != null ? Among.equal(this.domain[i], arg) : this.domain[i].equals(arg))) { // sTLA+: the same
          return this.values[i];
        }
      }
      return null;
  }

  /** sTLA+: the place of this very object among the arguments, or -1, also if somebody could notice that it was not compared with others, see `Among`. */
  private final int place(final Value arg) {
    if (!this.isNorm) return -1; final int k = Among.place(this.domain, this.domain.length, arg); return k >= 0 && (this.sure = Among.asked(this.sure, this.domain, this.domain.length)) == Among.SURE ? k : -1;
  }
  /** sTLA+: `getDomain().member(x)`, without a set for it. */
  public final boolean has(final Value x) {
    if (this.intv != null) return this.intv.member(x); this.normalize(); // an error in there has the place of this function already
    return this.place(x) >= 0 || ValueVec.search(this.domain, this.domain.length, x, true);
  }

  final Value selectBinarySearch(final Value arg) {
	  if (Mixed.apart) Filled.look(this.domain, this.domain.length, arg); // sTLA+
	  final int at = this.place(arg); if (at >= 0) return this.values[at]; // sTLA+
	  // The value 32 has been determined empirically (see FcnRcdBenachmark).
	  // In older versions of TLC this the threshold was 10.
      if (this.isNorm && this.domain.length >= LINEAR_SEARCH_THRESHOLD) {
        // domain is represented as an array of values:
    	// iff normalized, use binary search to speedup lookups.
    	int idx = -1; // sTLA+: the same as Arrays.binarySearch(this.domain, arg, Value::compareTo)
    	for (int low = 0, high = this.domain.length - 1; low <= high;) { final int mid = (low + high) >>> 1, cmp = (this.domain[mid] != null ? Among.order(this.domain[mid], arg) : this.domain[mid].compareTo(arg)); if (cmp < 0) low = mid + 1; else if (cmp > 0) high = mid - 1; else { idx = mid; break; } }
		// Arrays.binarySearch returns either a negative value or an index into
		// domain; the upper bound is retained out of an abundance of caution.
		if (idx >= 0 && idx < this.domain.length) {
			if (!(this.domain[idx] != null ? Among.equal(this.domain[idx], arg) : this.domain[idx].equals(arg))) { // sTLA+: the same
				return null;
			}
			// Check equality and cmp here to not introduce subtle bugs should Value#compareTo
			// behaving slightly differently for some types. Linear search and the old,
			// hash-based lookup use/used Value#equals.
			return this.values[idx];
    	}
		return null;
	  } else {
		return selectLinearSearch(arg);
	  }
  }

//  public final boolean assign(Value[] args, Value val) {
//    try {
//
//      if (this.intv != null) {
//        // domain is represented as an integer interval:
//        if (args.length != 1) {
//          Assert.fail("Wrong number of function arguments.", getSource());
//        }
//        if (args[0] instanceof IntValue) {
//          int idx = ((IntValue)args[0]).val;
//          if ((idx >= this.intv.low) && (idx <= this.intv.high)) {
//            int vIdx = idx - this.intv.low;
//            if (this.values[vIdx] == UndefValue.ValUndef ||
//                this.values[vIdx].equals(val)) {
//              this.values[vIdx] = val;
//              return true;
//            }
//            return false;
//          }
//        }
//      }
//      else {
//        // domain is represented as an array of values:
//        Value argv = new TupleValue(args);
//        int len = this.domain.length;
//        for (int i = 0; i < len; i++) {
//          if (this.domain[i].equals(argv)) {
//            if (this.values[i] == UndefValue.ValUndef ||
//                this.values[i].equals(val)) {
//              this.values[i] = val;
//              return true;
//            }
//            return false;
//          }
//        }
//      }
//      Assert.fail("Function initialization out of domain.", getSource());
//      return false;    // make compiler happy
//
//    }
//    catch (RuntimeException | OutOfMemoryError e) {
//      if (hasSource()) { throw FingerprintException.getNewHead(this, e); }
//      else { throw e; }
//    }
//  }

  @Override
  public final Value takeExcept(ValueExcept ex) {
    try {

      if (ex.idx >= ex.path.length) return ex.value;

      final FcnRcdValue f = this.snapshot();
      int flen = f.values.length;
      Value[] newValues = new Value[flen];
      for (int i = 0; i < flen; i++) {
        newValues[i] = f.values[i];
      }
      Value arg = ex.path[ex.idx];

      if (this.intv != null) {
        // domain is represented as an integer interval:
        if (arg instanceof IntValue) {
          int idx = ((IntValue)arg).val;
          if ((idx >= this.intv.low) && (idx <= this.intv.high)) {
            final long offset = (long) idx - this.intv.low;
            // Evaluator-produced functions satisfy values.length == intv.size(),
            // so an in-domain EXCEPT index always has an offset within newValues.
            // The bounds check is retained out of an abundance of caution.
            if (offset >= newValues.length) {
              return this;
            }
            final int vidx = (int) offset;
            ex.idx++;
            newValues[vidx] = f.values[vidx].takeExcept(ex);
          }
          return new FcnRcdValue(this.intv, newValues);
        }
      }
      else {
        // domain is represented as an array of values:
        if (Mixed.apart) Filled.look(f.domain, flen, arg); // sTLA+
        for (int i = Math.max(0, f.place(arg)); i < flen; i++) { // sTLA+: from its place on, if that is known
          if ((arg != null ? Among.equal(arg, f.domain[i]) : arg.equals(f.domain[i]))) {
            ex.idx++;
            newValues[i] = newValues[i].takeExcept(ex);
            // An unsorted snapshot's domain is already a private copy.
            final FcnRcdValue r = new FcnRcdValue(f.domain, newValues, f.isNorm); r.sure = f.sure; return r; // sTLA+: the list is the same one
          }
        }
      }
      return this;

    }
    catch (RuntimeException | OutOfMemoryError e) {
      if (hasSource()) { throw FingerprintException.getNewHead(this, e); }
      else { throw e; }
    }
  }

  @Override
  public final Value takeExcept(ValueExcept[] exs) {
    try {
      Value res = this;
      for (int i = 0; i < exs.length; i++) {
        res = res.takeExcept(exs[i]);
      }
      return res;
    }
    catch (RuntimeException | OutOfMemoryError e) {
      if (hasSource()) { throw FingerprintException.getNewHead(this, e); }
      else { throw e; }
    }
  }

  @Override
  public final Value getDomain() {
    try {
      if (this.intv != null) {
        return this.intv;
      }
      this.normalize();
      final SetEnumValue s = new SetEnumValue(this.domain, true); s.sure = this.sure; return s; // sTLA+: the same list
    }
    catch (RuntimeException | OutOfMemoryError e) {
      if (hasSource()) { throw FingerprintException.getNewHead(this, e); }
      else { throw e; }
    }
  }

  /**
   * Returns the domain of this FunctionRecordValue regardless of its internal
   * representation as either Value[] or IntervalValue as Value[].
   */
  public final Value[] getDomainAsValues() {
	  if (this.intv != null) {
		  return this.intv.asValues();
	  } else {
          return this.domain;		  
	  }
  }
  
  @Override
  public final int size() {
    try {
      this.normalize();
      return this.values.length;
    }
    catch (RuntimeException | OutOfMemoryError e) {
      if (hasSource()) { throw FingerprintException.getNewHead(this, e); }
      else { throw e; }
    }
  }
  
  /**
   * {@link #size()} first normalizes, destructively, this instance; for inspections on the size without normalization
   * 	use this method.
   * 
   * @return
   */
  public int nonNormalizedSize() {
	  return values.length;
  }

  @Override
  public final Value toTuple() {
      if (this.intv != null) {
        if (this.intv.low != 1 && this.intv.size() != 0) return null;
        return new TupleValue(this.values);
      }
      final FcnRcdValue f = this.snapshot();
      int len = f.values.length;
      Value[] elems = new Value[len];
      for (int i = 0; i < len; i++) {
        if (!(f.domain[i] instanceof IntValue)) return null;
        int idx = ((IntValue)f.domain[i]).val;
        if (0 < idx && idx <= len) {
          if (elems[idx-1] != null) return null;
          elems[idx-1] = f.values[i];
        }
        else {
          return null;
        }
      }
      if (coverage) {cm.incSecondary(elems.length);}
      return new TupleValue(elems, cm);
  }

  @Override
  public final Value toRcd() {
      if (this.domain == null) return null;
      this.normalize();
      UniqueString[] vars = new UniqueString[this.domain.length];
      for (int i = 0; i < this.domain.length; i++) {
        if (!(this.domain[i] instanceof StringValue)) {
          return null;
        }
        vars[i] = ((StringValue)this.domain[i]).getVal();
      }
      if (coverage) {cm.incSecondary(this.values.length);}
      return new RecordValue(vars, this.values, this.isNormalized(), cm);
  }
  
  @Override
  public TLCState toState() {
	  final Value rcd = toRcd();
	  if (rcd != null) {
		  return rcd.toState();
	  }
	  return super.toState();
  }

    @Override
	public final Value toFcnRcd() {
		return this;
	}
  
  /* Return true iff this function is in normal form. */
  @Override
  public final boolean isNormalized() { return this.isNorm; }

  /* This method normalizes (destructively) this function. */
  // Returns this function if it's sorted, or else a copy of it taken under the
  // lock. The copy is private to the caller, so no worker sorts it midway.
  // Code outside this class must read domain and values only of a snapshot.
  public final FcnRcdValue snapshot() {
    if (this.isNorm) {
      return this;
    }
    synchronized (this) {
      if (this.isNorm) {
        return this;
      }
      final FcnRcdValue f = new FcnRcdValue(this.domain.clone(), this.values.clone(), false);
      f.cm = this.cm;
      return f;
    }
  }

  @Override
  public final Value normalize() {
    try {
      if (!this.isNorm) {
        InPlace.now(); // sTLA+
        synchronized (this) {
          if (!this.isNorm) {
            sort();
            this.isNorm = true;
          }
        }
      }
      return this;
    }
    catch (RuntimeException | OutOfMemoryError e) {
      if (hasSource()) { throw FingerprintException.getNewHead(this, e); }
      else { throw e; }
    }
  }

  /** sTLA+: for tests, see `Slowly`. If TLC can't compare two of them, or if two are the same, it fails in the middle. */
  private final boolean slowly() { if (this.values.length != this.domain.length) return false; final FcnRcdValue f = new FcnRcdValue(this.domain.clone(), this.values.clone(), false); try { f.sort1(); } catch (RuntimeException | StackOverflowError e) { return false; } Slowly.moves(this.domain, f.domain, this.values, f.values); return true; }
  private final void sort() {
        // Assert.check(this.domain != null)
        int dlen = this.domain.length;
        if (Mixed.apart) Filled.sorts(this.domain, dlen); // sTLA+
        if (!Foreign.any && this.values != null && this.values.length >= dlen && Among.ordered(this.domain, dlen)) return; if (Slowly.ON && !Foreign.any && this.values != null && this.slowly()) return; // sTLA+: if a value is missing, TLC fails while it sorts, each time that somebody asks. An operator of the user's can make such a function, and ask it itself
        this.sort1();
  }
  private final void sort1() {
        int dlen = this.domain.length;
        for (int i = 1; i < dlen; i++) {
          int cmp = (this.domain[0] != null ? Among.order(this.domain[0], this.domain[i]) : this.domain[0].compareTo(this.domain[i])); // sTLA+: the same
          if (cmp == 0) {
            Assert.fail("The value\n" + this.domain[i] +
                  "\noccurs multiple times in the function domain.", getSource());
          }
          else if (cmp > 0) {
        	  Value tv = this.domain[0];
            this.domain[0] = this.domain[i];
            this.domain[i] = tv;
            tv = this.values[0];
            this.values[0] = this.values[i];
            this.values[i] = tv;
          }
        }
        for (int i = 2; i < dlen; i++) {
        	Value d = this.domain[i];
        	Value v = this.values[i];
          int j = i;
          int cmp = -1;
          while (j > 0 && (cmp = (d != null ? Among.order(d, this.domain[j-1]) : d.compareTo(this.domain[j-1]))) < 0) { // sTLA+: the same
            this.domain[j] = this.domain[j-1];
            this.values[j] = this.values[j-1];
            j--;
          }
          if (cmp == 0) {
            Assert.fail("The value\n" + this.domain[i] +
                  "\noccurs multiple times in the function domain.", getSource());
          }
          this.domain[j] = d;
          this.values[j] = v;
        }
  }

  @Override
  public final void deepNormalize() {
    if (this.plain) return; // sTLA+: all of it is sorted already, see `Itself.plain`
	  try {
      final Value[] values = this.snapshot().values;
      for (int i = 0; i < values.length; i++) {
           values[i].deepNormalize();
        }
        normalize();
	    }
	    catch (RuntimeException | OutOfMemoryError e) {
	      if (hasSource()) { throw FingerprintException.getNewHead(this, e); }
	      else { throw e; }
	    }
  }

  @Override
  public final boolean isDefined() {
    try {

      final FcnRcdValue f = this.snapshot();
      boolean defined = true;
      if (f.intv == null) {
        for (int i = 0; i < f.values.length; i++) {
          defined = defined && f.domain[i].isDefined();
        }
      }
      for (int i = 0; i < f.values.length; i++) {
        defined = defined && f.values[i].isDefined();
      }
      return defined;

    }
    catch (RuntimeException | OutOfMemoryError e) {
      if (hasSource()) { throw FingerprintException.getNewHead(this, e); }
      else { throw e; }
    }
  }

  @Override
  public final IValue deepCopy() {
    try {
      final FcnRcdValue f = this.snapshot();
    	Value[] vals = new Value[f.values.length];
      for (int i = 0; i < vals.length; i++) {
        vals[i] = (Value) f.values[i].deepCopy();
      }
      // WRT Arrays.copyOf, see comment in tlc2.value.impl.RecordValue.deepCopy() introduced
      // by git commit 09cfee2d47f98cf9d76b906e1a8cda7cfd06eccc.
      if (f.intv == null) {
    	  return new FcnRcdValue(Arrays.copyOf(f.domain, f.domain.length), vals, false);
      }
      return new FcnRcdValue(this, vals);
    }
    catch (RuntimeException | OutOfMemoryError e) {
      if (hasSource()) { throw FingerprintException.getNewHead(this, e); }
      else { throw e; }
    }
  }

	@Override
	public final void write(final IValueOutputStream vos) throws IOException {
		final int index = vos.put(this);
		if (index == -1) {
			vos.writeByte(FCNRCDVALUE);
			final FcnRcdValue f = this.snapshot();
			final Value[] values = f.values;
			final Value[] domain = f.domain;
			int len = values.length;
			vos.writeNat(len);
			if (intv != null) {
				vos.writeByte((byte) 0);
				vos.writeInt(intv.low);
				vos.writeInt(intv.high);
				for (int i = 0; i < len; i++) {
					values[i].write(vos);
				}
			} else {
				vos.writeByte(f.isNorm ? (byte) 1 : (byte) 2);
				for (int i = 0; i < len; i++) {
					domain[i].write(vos);
					values[i].write(vos);
				}
			}
		} else {
			vos.writeByte(DUMMYVALUE);
			vos.writeNat(index);
		}
	}

  /* The fingerprint method.  */
  @Override
  public final long fingerPrint(long fp) {
    // sTLA+: from the second time on, two numbers do
    Stamp p = this.print;
    if (p != null && p.turn == FP64.turn) return p.on(fp);
    if (!Stamp.ON || Foreign.any) return fingerPrint1(fp);
    if (p == null) { fp = fingerPrint1(fp); this.print = Stamp.ONCE; return fp; }
    this.print = p = Stamp.of(fingerPrint1(FP64.One), fingerPrint1(0));
    return p.on(fp);
  }
  private transient Stamp print;
  private final long fingerPrint1(long fp) {
    try {
      this.normalize();
      int flen = this.values.length;
      fp = FP64.Extend(fp, FCNRCDVALUE);
      fp = FP64.Extend(fp, flen);
      if (this.intv == null) {
        for (int i = 0; i < flen; i++) {
          fp = this.domain[i].fingerPrint(fp);
          fp = this.values[i].fingerPrint(fp);
        }
      }
      else {
        for (int i = 0; i < flen; i++) {
          fp = FP64.Extend(fp, INTVALUE);
          fp = FP64.Extend(fp, Math.addExact(i, this.intv.low));
          fp = this.values[i].fingerPrint(fp);
        }
      }
      return fp;
    }
    catch (RuntimeException | OutOfMemoryError e) {
      if (hasSource()) { throw FingerprintException.getNewHead(this, e); }
      else { throw e; }
    }
  }

  @Override
  public final IValue permute(IMVPerm perm) {
    try {

      this.normalize();
      int flen = this.size();
      Value[] vals = new Value[flen];

      boolean vchanged = false;
      for (int i = 0; i < flen; i++) {
        vals[i] = (Value) this.values[i].permute(perm);
        vchanged = vchanged || (vals[i] != this.values[i]);
      }

      if (this.intv == null) {
    	  Value[] dom = new Value[flen];
        boolean dchanged = false;
        for (int i = 0; i < flen; i++) {
          dom[i] = (Value) this.domain[i].permute(perm);
          dchanged = dchanged || (dom[i] != this.domain[i]);
        }

        if (dchanged) {
          return new FcnRcdValue(dom, vals, false);
        }
        else if (vchanged) {
          return new FcnRcdValue(this.domain, vals, true);
        }
      }
      else {
        if (vchanged) {
          return new FcnRcdValue(this.intv, vals);
        }
      }
      return this;

    }
    catch (RuntimeException | OutOfMemoryError e) {
      if (hasSource()) { throw FingerprintException.getNewHead(this, e); }
      else { throw e; }
    }
  }

  private static final boolean isName(String name) {
    int len = name.length();
    boolean hasLetter = false;

    for (int idx = 0; idx < len; idx++) {
      char ch = name.charAt(idx);
      if (ch == '_') continue;
      if (!Character.isLetterOrDigit(ch)) return false;
      hasLetter = hasLetter || Character.isLetter(ch);
    }

    return hasLetter && (len < 4 || (!name.startsWith("WF_") && !name.startsWith("SF_")));
  }

  private final boolean isRcd() {
    if (this.intv != null) return false;
    for (int i = 0; i < this.domain.length; i++) {
      Value dval = this.domain[i];
      boolean isName = ((dval instanceof StringValue) &&
      isName(((StringValue)dval).val.toString()));
      if (!isName) return false;
    }
    return true;
  }

  private final boolean isTuple() {
    if (this.intv != null) {
      return (this.intv.low == 1 || this.intv.size() == 0);
    }
    for (int i = 0; i < this.domain.length; i++) {
      if (!(this.domain[i] instanceof IntValue)) {
        return false;
      }
    }
    this.normalize();
    for (int i = 0; i < this.domain.length; i++) {
      if (((IntValue)this.domain[i]).val != (i+1)) {
        return false;
      }
    }
    return true;
  }

  /* The string representation of the value.  */
  @Override
  public final StringBuffer toString(StringBuffer sb, int offset, boolean swallow) {
    try {

      // isTuple() normalizes f, which is this function or a private copy of it.
      final FcnRcdValue f = this.snapshot();
      int len = f.values.length;
      if (len == 0) {
        sb.append("<<>>");
      }
      else if (f.isRcd()) {
        sb.append("[");
        sb.append(((StringValue)f.domain[0]).val + TLAConstants.RECORD_ARROW);
        sb = f.values[0].toString(sb, offset, swallow);

        for (int i = 1; i < len; i++) {
          sb.append(", ");
          sb.append(((StringValue)f.domain[i]).val + TLAConstants.RECORD_ARROW);
          sb = f.values[i].toString(sb, offset, swallow);
        }
        sb.append("]");
      }
      else if (f.isTuple()) {
        // It is actually a sequence:
        sb = sb.append("<<");
        sb = f.values[0].toString(sb, offset, swallow);

        for (int i = 1; i < len; i++) {
          sb.append(", ");
          sb = f.values[i].toString(sb, offset, swallow);
        }
        sb.append(">>");
      }
      else {
    	final Value[] domainAsValues = f.intv != null ? f.intv.asValues() : f.domain;
        sb = sb.append("(");
        sb = domainAsValues[0].toString(sb, offset, swallow);
        sb.append(" :> ");
        sb = f.values[0].toString(sb, offset, swallow);

        for (int i = 1; i < len; i++) {
          sb.append(" @@ ");
          sb = domainAsValues[i].toString(sb, offset, swallow);
          sb.append(" :> ");
          sb = f.values[i].toString(sb, offset, swallow);
        }
        sb.append(")");
      }
      return sb;

    }
    catch (RuntimeException | OutOfMemoryError e) {
      if (hasSource()) { throw FingerprintException.getNewHead(this, e); }
      else { throw e; }
    }
  }

	public static IValue createFrom(final IValueInputStream vos) throws IOException {
		final int index = vos.getIndex();
		final int len = vos.readNat();
		final int info = vos.readByte();
		Value res;
		final Value[] rvals = new Value[len];
		if (info == 0) {
			final int low = vos.readInt();
			final int high = vos.readInt();
			for (int i = 0; i < len; i++) {
				rvals[i] = (Value) vos.read();
			}
			final IntervalValue intv = new IntervalValue(low, high);
			res = new FcnRcdValue(intv, rvals);
		} else {
			final Value[] dvals = new Value[len];
			for (int i = 0; i < len; i++) {
				dvals[i] = (Value) vos.read();
				rvals[i] = (Value) vos.read();
			}
			res = new FcnRcdValue(dvals, rvals, (info == 1));
		}
		vos.assign(res, index);
		return res;
	}

	public static IValue createFromExternal(final ValueInputStream vos) throws IOException {
		final int index = vos.getIndex();
		final int len = vos.readNat();
		final int info = vos.readByte();
		Value res;
		final Value[] rvals = new Value[len];
		if (info == 0) {
			final int low = vos.readInt();
			final int high = vos.readInt();
			for (int i = 0; i < len; i++) {
				rvals[i] = (Value) vos.readExternal();
			}
			final IntervalValue intv = new IntervalValue(low, high);
			res = new FcnRcdValue(intv, rvals);
		} else {
			final Value[] dvals = new Value[len];
			for (int i = 0; i < len; i++) {
				dvals[i] = (Value) vos.readExternal();
				rvals[i] = (Value) vos.readExternal();
			}
			res = new FcnRcdValue(dvals, rvals, (info == 1));
		}
		vos.assign(res, index);
		return res;
	}

	@Override
	public List<TLCVariable> getTLCVariables(final TLCVariable prototype, Random rnd) {
		final FcnRcdValue f = this.snapshot();
		final Value[] values = f.values;
		final List<TLCVariable> nestedVars = new ArrayList<>(values.length);
		final Value[] domains = f.intv != null ? f.intv.asValues() : f.domain;
		for (int i = 0; i < domains.length; i++) {
			Value dom = domains[i];
			Value value = values[i];
			final TLCVariable nested = prototype.newInstance(dom.toString(), value, rnd);
			nested.setValue(value.toString());
			nested.setType(value.getTypeString());
			nestedVars.add(nested);
		}
		return nestedVars;
	}
}
