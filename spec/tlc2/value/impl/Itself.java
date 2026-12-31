package tlc2.value.impl;

/**
 * Whether nobody can notice that a value is not compared with itself. TLC goes through all of it, also if both sides are the same object: it sorts what is not sorted yet, lists a set that it has kept as it was written, works out a function, and fails at a part that can't be compared.
 * A value that only consists of numbers, strings, model values and of sorted lists of such values has nothing of that, and it stays like that. A state that an EXCEPT has changed at one place shares all of its other parts with the state before, so most of what TLC compares are the same objects.
 *
 * The four kinds of values with many parts remember the answer. It is only ever yes: what is not sorted now can be sorted later. Several workers can write it at once, always the same.
 */
public final class Itself {
  private Itself() { }
  /** Whether the compiler has found before that it can take this value as it is, see `Compiler.plain`. What consists of sorted lists stays like that, and a specification can have a constant with hundreds of thousands of values that is asked for in every step. */
  public static boolean plain(final Value v) { return v instanceof TupleValue ? ((TupleValue) v).plain : v instanceof RecordValue ? ((RecordValue) v).plain : v instanceof FcnRcdValue ? ((FcnRcdValue) v).plain : v instanceof SetEnumValue && ((SetEnumValue) v).plain; }
  public static void found(final Value v) { if (v instanceof TupleValue) ((TupleValue) v).plain = true; else if (v instanceof RecordValue) ((RecordValue) v).plain = true; else if (v instanceof FcnRcdValue) ((FcnRcdValue) v).plain = true; else if (v instanceof SetEnumValue) ((SetEnumValue) v).plain = true; }
  /** The same for a record of that kind whose names only have characters with eight bits: nobody has to look at them again. */
  public static boolean narrow(final RecordValue v) { return v.narrow; }
  public static void found(final RecordValue v) { v.narrow = true; }
  /** If the answer is no, TLC's comparison goes on with the parts, and each of them asks again. So nobody looks deeper than this at once: else a long list, each part of which has the rest of it in it, would be gone through again from each place. */
  private static final int DEEP = 8;
  static boolean clear(final Value v) { return !Foreign.any && clear(v, DEEP); }
  /** Whether somebody has found that out about this value before. Nobody looks at its parts for that. */
  public static boolean whole(final Value v) { return !Foreign.any && (v instanceof TupleValue ? ((TupleValue) v).whole : v instanceof RecordValue ? ((RecordValue) v).whole : v instanceof FcnRcdValue ? ((FcnRcdValue) v).whole : v instanceof SetEnumValue && ((SetEnumValue) v).whole); }
  private static boolean clear(final Value v, final int d) {
    if (v instanceof IntValue || v instanceof StringValue || v instanceof BoolValue || v instanceof ModelValue) return true; if (d == 0) return false;
    if (v instanceof TupleValue) { final TupleValue t = (TupleValue) v; if (t.whole) return true; if (!clear(t.elems, d)) return false; t.whole = true; return true; }
    if (v instanceof RecordValue) { final RecordValue r = (RecordValue) v; if (r.whole) return true; if (!r.isNormalized() || !clear(r.values, d)) return false; r.whole = true; return true; }
    if (v instanceof FcnRcdValue) { final FcnRcdValue f = (FcnRcdValue) v; if (f.whole) return true; if (!f.isNormalized() || !clear(f.values, d) || (f.domain == null ? !clear(f.intv, d) : !clear(f.domain, d))) return false; f.whole = true; return true; }
    if (v instanceof SetEnumValue) { final SetEnumValue s = (SetEnumValue) v; if (s.whole) return true; if (!s.isNormalized()) return false; final ValueVec l = s.elems; for (int i = 0, n = l.size(); i < n; i++) if (!clear(l.elementAt(i), d - 1)) return false; s.whole = true; return true; }
    return v instanceof IntervalValue && (long) ((IntervalValue) v).high - ((IntervalValue) v).low < Integer.MAX_VALUE; // TLC counts its members first, and fails if there are too many for 32 bits
  }
  private static boolean clear(final Value[] l, final int d) { for (final Value v : l) if (!clear(v, d - 1)) return false; return true; }
}
