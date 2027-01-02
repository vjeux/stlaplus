package tlc2.value.impl;

/**
 * Whether nobody can notice that a value is not compared with itself. TLC goes through all of it, also if both sides are the same object: it sorts what is not sorted yet, lists a set that it has kept as it was written, works out a function, and fails at a part that can't be compared.
 * A value that only consists of numbers, strings, model values and of sorted lists of such values has nothing of that, and it stays like that. A state that an EXCEPT has changed at one place shares all of its other parts with the state before, so most of what TLC compares are the same objects.
 *
 * The four kinds of values with many parts remember the answer (`whole`): 0 if nobody knows, or if the answer is no, because what is not sorted now can be sorted later; and then a number that is the same for all values with the same parts, for `tlc2.tool.impl.Answers`, or 1 if nobody has asked for that yet. Several workers can write it at once, always the same.
 */
public final class Itself {
  private Itself() { }
  /** Whether the compiler has found before that it can take this value as it is, see `Compiler.plain`. What consists of sorted lists stays like that, and a specification can have a constant with hundreds of thousands of values that is asked for in every step. */
  public static boolean plain(final Value v) { return v instanceof TupleValue ? ((TupleValue) v).plain : v instanceof RecordValue ? ((RecordValue) v).plain : v instanceof FcnRcdValue ? ((FcnRcdValue) v).plain : v instanceof SetEnumValue && ((SetEnumValue) v).plain; }
  /** It has. All parts of the value have been looked at before. Nearly always they are `whole` then, and so is this one: with that, nobody goes through a constant once more. */
  public static void found(final Value v) {
    if (v instanceof TupleValue) { final TupleValue t = (TupleValue) v; if (t.whole == 0 && whole(t.elems, t.elems.length)) t.whole = 1; t.plain = true; }
    else if (v instanceof RecordValue) { final RecordValue r = (RecordValue) v; if (r.whole == 0 && !(r.names.length == 1 && r.names[0] == null) && whole(r.values, r.values.length)) r.whole = 1; r.plain = true; }
    else if (v instanceof FcnRcdValue) { final FcnRcdValue f = (FcnRcdValue) v; if (f.whole == 0 && whole(f.values, f.values.length) && (f.domain == null ? clear(f.intv, 1) : whole(f.domain, f.domain.length))) f.whole = 1; f.plain = true; }
    else if (v instanceof SetEnumValue) { final SetEnumValue s = (SetEnumValue) v; final ValueVec l = s.elems; if (s.whole == 0) { boolean all = true; for (int i = 0, n = l.size(); i < n && all; i++) all = part(l.elementAt(i)); if (all) s.whole = 1; } s.plain = true; }
  }
  private static boolean whole(final Value[] l, final int n) { for (int i = 0; i < n; i++) if (!part(l[i])) return false; return true; }
  private static boolean part(final Value v) { return v instanceof IntValue || v instanceof StringValue || v instanceof BoolValue || v instanceof ModelValue || (v instanceof IntervalValue ? clear(v, 1) : v instanceof TupleValue ? ((TupleValue) v).whole != 0 : v instanceof RecordValue ? ((RecordValue) v).whole != 0 : v instanceof FcnRcdValue ? ((FcnRcdValue) v).whole != 0 : v instanceof SetEnumValue && ((SetEnumValue) v).whole != 0); }
  /** The same for a record of that kind whose names only have characters with eight bits: nobody has to look at them again. */
  public static boolean narrow(final RecordValue v) { return v.narrow; }
  public static void found(final RecordValue v) { v.narrow = true; }
  /** If the answer is no, TLC's comparison goes on with the parts, and each of them asks again. So nobody looks deeper than this at once: else a long list, each part of which has the rest of it in it, would be gone through again from each place. */
  private static final int DEEP = 8;
  /** Whether nothing in a value can change any more: it consists of numbers, strings and so on, and of sorted lists of these. For the evaluator, see `tlc2.tool.impl.Answers`. */
  @Here public static boolean settled(final Value v) { return v instanceof IntValue || v instanceof StringValue || v instanceof BoolValue || clear(v); }
  /** Lists with more parts than that are only the same if they are the same object. */ public static final int LONG = 64;
  private static final int MIX = 0x9E3779B1;
  /** A number for a value that is `settled`. All that have the same parts in the same kinds of values have the same one, unless they are nested deeper than that: then nobody goes on, because the stack could end. */ private static final int NESTED = 24;
  public static int key(final Value v) { return key(v, NESTED); }
  private static int key(final Value v, final int d) {
    if (v instanceof IntValue) return ((IntValue) v).val; if (v instanceof StringValue) return ((StringValue) v).val.getTok() ^ 0x55555555; if (v instanceof BoolValue) return ((BoolValue) v).val ? -7 : -9;
    if (v instanceof TupleValue) { final TupleValue t = (TupleValue) v; final int k = t.whole; return k > 1 || k < 0 ? k : d == 0 ? 11 : (t.whole = key(v, t.elems, null, t.elems.length, 1000, d - 1)); }
    if (v instanceof RecordValue) { final RecordValue r = (RecordValue) v; final int k = r.whole; return k > 1 || k < 0 ? k : d == 0 ? 11 : (r.whole = key(v, r.values, null, r.values.length, 2000, d - 1)); }
    if (v instanceof FcnRcdValue) { final FcnRcdValue f = (FcnRcdValue) v; final int k = f.whole; return k > 1 || k < 0 ? k : d == 0 ? 11 : (f.whole = key(v, f.values, f.domain, f.values.length, 3000, d - 1)); }
    if (v instanceof SetEnumValue) { final SetEnumValue s = (SetEnumValue) v; final int k = s.whole; return k > 1 || k < 0 ? k : d == 0 ? 11 : (s.whole = key(v, s.elems.toArray(), null, s.elems.size(), 4000, d - 1)); }
    return v instanceof IntervalValue ? ((IntervalValue) v).low * MIX ^ ((IntervalValue) v).high : System.identityHashCode(v);
  }
  private static int key(final Value v, final Value[] l, final Value[] x, final int n, final int kind, final int d) {
    int h = kind + n; if (n > LONG) h = System.identityHashCode(v); else { for (int i = 0; i < n; i++) h = (h ^ key(l[i], d)) * MIX; if (x != null) for (int i = 0; i < n; i++) h = (h ^ key(x[i], d)) * MIX; h ^= h >>> 15; } return h == 0 || h == 1 ? 7 : h;
  }
  /** Whether both have the same parts in the same kinds of values, and in the same order. That changes nothing in them. `left`: how many parts somebody compares at most; if there is no limit, lists of any length are compared, too. */
  public static boolean same(final Value a, final Value b, final int[] left) {
    if (a == b) return true; if (a == null || b == null || --left[0] < 0) return false;
    if (a instanceof IntValue) return b instanceof IntValue && ((IntValue) a).val == ((IntValue) b).val; if (a instanceof StringValue) return b instanceof StringValue && ((StringValue) a).val.equals(((StringValue) b).val); if (a instanceof BoolValue) return b instanceof BoolValue && ((BoolValue) a).val == ((BoolValue) b).val;
    if (a instanceof RecordValue) return b instanceof RecordValue && names(((RecordValue) a).names, ((RecordValue) b).names) && same(((RecordValue) a).values, ((RecordValue) b).values, left); if (a instanceof TupleValue) return b instanceof TupleValue && same(((TupleValue) a).elems, ((TupleValue) b).elems, left);
    if (a instanceof IntervalValue) return b instanceof IntervalValue && ((IntervalValue) a).low == ((IntervalValue) b).low && ((IntervalValue) a).high == ((IntervalValue) b).high;
    if (a instanceof FcnRcdValue) { if (!(b instanceof FcnRcdValue)) return false; final FcnRcdValue f = (FcnRcdValue) a, g = (FcnRcdValue) b; return (f.intv == null ? g.intv == null && (f.domain == g.domain || same(f.domain, g.domain, left)) : g.intv != null && f.intv.low == g.intv.low && f.intv.high == g.intv.high) && same(f.values, g.values, left); }
    if (a instanceof SetEnumValue && b instanceof SetEnumValue) { final ValueVec s = ((SetEnumValue) a).elems, t = ((SetEnumValue) b).elems; final int n = s.size(); if (n != t.size() || n > LONG && left[0] < 1 << 30) return false; for (int i = 0; i < n; i++) if (!same(s.elementAt(i), t.elementAt(i), left)) return false; return true; }
    return false;
  }
  private static boolean same(final Value[] l, final Value[] r, final int[] left) { if (l == r) return true; if (l.length != r.length || l.length > LONG && left[0] < 1 << 30) return false; for (int i = 0; i < l.length; i++) if (!same(l[i], r[i], left)) return false; return true; }
  private static boolean names(final util.UniqueString[] n, final util.UniqueString[] q) { if (n == q) return true; if (n.length != q.length) return false; for (int i = 0; i < n.length; i++) if (n[i] != q[i] && !n[i].equals(q[i])) return false; return true; }
  static boolean clear(final Value v) { return !Foreign.any && clear(v, DEEP); }
  /** Whether somebody has found that out about this value before. Nobody looks at its parts for that. */
  public static boolean whole(final Value v) { return !Foreign.any && (v instanceof TupleValue ? ((TupleValue) v).whole != 0 : v instanceof RecordValue ? ((RecordValue) v).whole != 0 : v instanceof FcnRcdValue ? ((FcnRcdValue) v).whole != 0 : v instanceof SetEnumValue && ((SetEnumValue) v).whole != 0); }
  private static boolean clear(final Value v, final int d) {
    if (v instanceof IntValue || v instanceof StringValue || v instanceof BoolValue || v instanceof ModelValue) return true; if (d == 0) return false;
    if (v instanceof TupleValue) { final TupleValue t = (TupleValue) v; if (t.whole != 0) return true; if (!clear(t.elems, d)) return false; t.whole = 1; return true; }
    if (v instanceof RecordValue) { final RecordValue r = (RecordValue) v; if (r.whole != 0) return true; if (!r.isNormalized() || r.names.length == 1 && r.names[0] == null || !clear(r.values, d)) return false; r.whole = 1; return true; }
    if (v instanceof FcnRcdValue) { final FcnRcdValue f = (FcnRcdValue) v; if (f.whole != 0) return true; if (!f.isNormalized() || !clear(f.values, d) || (f.domain == null ? !clear(f.intv, d) : !clear(f.domain, d))) return false; f.whole = 1; return true; }
    if (v instanceof SetEnumValue) { final SetEnumValue s = (SetEnumValue) v; if (s.whole != 0) return true; if (!s.isNormalized()) return false; final ValueVec l = s.elems; for (int i = 0, n = l.size(); i < n; i++) if (!clear(l.elementAt(i), d - 1)) return false; s.whole = 1; return true; }
    return v instanceof IntervalValue && (long) ((IntervalValue) v).high - ((IntervalValue) v).low < Integer.MAX_VALUE; // TLC counts its members first, and fails if there are too many for 32 bits
  }
  private static boolean clear(final Value[] l, final int d) { for (final Value v : l) if (!clear(v, d - 1)) return false; return true; }
}
