package stla.spec;

import java.util.*;
import tlc2.value.impl.*;

/** What the compiler knows about a value: its form, and the registers with the rest. */
abstract class V {
  /** A value that is known when the code is made. */
  static final class Known extends V { final Value v; Known(Value v) { this.v = v; } }
  /** A value of TLC with a part that is not listed or not sorted. TLC fills in such parts when it needs them, and what it does afterwards can be another
   *  thing. So nobody may ask it for more than its members, and the code answers for nothing else. */
  static final class Other extends V { final Value v; Other(Value v) { this.v = v; } }
  static final class Int extends V { final int r; Int(int r) { this.r = r; } }
  static final class Bool extends V { final int r; Bool(int r) { this.r = r; } }
  /** A string: the number of its text. */
  static final class Str extends V { final int r; Str(int r) { this.r = r; } }
  /** An untyped model value: its index. */
  static final class Mod extends V { final int r; Mod(int r) { this.r = r; } }
  /** Tuple, record or function with a domain that is known, in TLC's order. */
  static final class Fcn extends V { final int kind; final Value[] dom; final V[] vals; util.UniqueString[] names; IntervalValue interval; int words = -1, held; Fcn(int kind, Value[] dom, V[] vals) { this.kind = kind; this.dom = dom; this.vals = vals; } }
  static final int TUPLE = 0, RECORD = 1, FUNCTION = 2, INTERVAL = 3;
  /** An enumerated set: one bit for each value of a list that is in TLC's order. */
  static final class Set extends V { final Value[] list; final int r; Set(Value[] list, int r) { this.list = list; this.r = r; } }
  /** A sequence whose length changes: the length, and as many elements as it can have. Those behind its end are all zeros. */
  static final class Seq extends V { final int len; final V[] vals; int words = -1, held; Seq(int len, V[] vals) { this.len = len; this.vals = vals; } }
  /** The numbers from one to another, in TLC an interval. */
  static final class Range extends V { final int lo, hi; Range(int lo, int hi) { this.lo = lo; this.hi = hi; } }
  /** A set that is never listed, only asked for members: what it is, and its parts. */
  static final class Lots extends V { static final int PRODUCT = 0, FUNCTIONS = 1, RECORDS = 2, SUBSETS = 3; final int kind; final V[] parts; final util.UniqueString[] names; Lots(int kind, V[] parts, util.UniqueString[] names) { this.kind = kind; this.parts = parts; this.names = names; } }
  /** Seq(S) */
  static final class SeqOf extends V { final V of; SeqOf(V of) { this.of = of; } }
  /** Anything else: a place in the list of the values of the state. It can only be copied. */
  static final class Held extends V { final int r; Held(int r) { this.r = r; } }
}
