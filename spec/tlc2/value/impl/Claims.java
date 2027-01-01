package tlc2.value.impl;

import util.UniqueString;

/**
 * What a value from an operator of the user's says about itself, and whether it is made like those of TLC. An operator in Java can give a list that says that it is sorted, and isn't: `new SetEnumValue(l, true)`, or a set that got more members after somebody had sorted it. TLC believes that and looks for a value by halves, so it doesn't find
 * one that is there. It can also give a function with fewer values than arguments, or a list with a null: then TLC fails where it comes to that, and whoever leaves a step out doesn't.
 *
 * So each result of such an operator is looked at once, with all its parts, before anybody else gets to see it (`made`, asked by `MethodValue`). If something is not as it has to be, TLC does everything itself from there on ({@link Foreign}). The look changes nothing and calls nothing of the user's, and it asks nothing that TLC could fail at.
 *
 * These fields are not in `Foreign`: whoever asks for `Foreign.any`, which is on the way of each expression, would have to ask first whether that class has begun.
 */
public final class Claims {
  private Claims() { }
  /** Whether the user has operators in Java whose class isn't known here (`Ours`). It is set before TLC works anything out. */
  public static volatile boolean brings; /** Whether one of them can give the same list of names, arguments or values to more than one value. TLC sorts such a list where it is, and then all of them have it sorted. */ public static volatile boolean shares; /** Whether a class of the CommunityModules is there that comes from an older release than the one that this program has (`Ours`). Some of these read the names and values of a record where they are, without `snapshot`, and have to find them as TLC has them. */ public static volatile boolean reads; public static final boolean CHECK = Boolean.getBoolean("stla.claims");
  /** For tests: how many results were looked at, and how many of them weren't as they have to be. */ public static long looked, wrong;
  /** `v` is what TLC has for an operator of the user's: a `MethodValue`, or its result, if TLC has worked it out already because it has no arguments. */
  public static Value theirs(final Value v) { if (v instanceof MethodValue) { ((MethodValue) v).theirs = true; return v; } return made(v); }
  /** A result of an operator of the user's, for whoever called it. */
  static Value made(final Value v) { if (!Foreign.any) look(v); return v; }
  private static void look(final Value v) {
    boolean r; try { r = known(v) || !Filled.repeats(v) && right(v, 0); } catch (RuntimeException | StackOverflowError e) { r = false; } if (CHECK) count(v, r); if (!r) Foreign.comes();
  }
  private static synchronized void count(final Value v, final boolean r) { looked++; if (!r) { wrong++; System.err.println("CLAIM " + (v == null ? "null" : v.getClass().getSimpleName())); } }
  /** Deeper than this nobody looks: then TLC does it. */ private static final int DEEP = 200;
  /** Whether this value and all that is in it are made like TLC's own. What has been looked at before stays so ({@link Itself#plain}). */
  private static boolean right(final Value v, final int d) {
    if (v == null || d > DEEP) return false; if (v instanceof ModelValue) return listed((ModelValue) v); if (v instanceof StringValue) return ((StringValue) v).val != null; if (v instanceof IntValue || v instanceof BoolValue || v instanceof IntervalValue || v instanceof UserValue) return true; if (Itself.plain(v) || known(v)) return true;
    if (v instanceof TupleValue) { final Value[] l = ((TupleValue) v).elems; return right(l, d) && known(v, l.length); }
    if (v instanceof SetEnumValue) { final SetEnumValue s = (SetEnumValue) v; final ValueVec e = s.elems; if (e == null) return false; final Value[] l = e.toArray(); return right(l, d) && (!s.isNormalized() || ordered(l)) && known(v, l.length); }
    if (v instanceof RecordValue) { final RecordValue r = (RecordValue) v; return r.names != null && r.values != null && r.names.length == r.values.length && names(r.names, r.isNormalized() || shares) && right(r.values, d) && known(v, r.values.length); }
    if (v instanceof FcnRcdValue) { final FcnRcdValue f = (FcnRcdValue) v; if (f.values == null || !right(f.values, d)) return false; if (f.domain == null) return f.intv != null && Math.max(0, (long) f.intv.high - f.intv.low + 1) == f.values.length && known(v, f.values.length); return f.domain.length == f.values.length && right(f.domain, d) && (!(f.isNormalized() || shares) || ordered(f.domain)) && known(v, f.values.length); }
    if (v instanceof SetCupValue) { final SetCupValue s = (SetCupValue) v; return right(s.set1, d + 1) && right(s.set2, d + 1) && (s.cupSet == null || right(s.cupSet, d + 1)); }
    if (v instanceof SetCapValue) { final SetCapValue s = (SetCapValue) v; return right(s.set1, d + 1) && right(s.set2, d + 1) && (s.capSet == null || right(s.capSet, d + 1)); }
    if (v instanceof SetDiffValue) { final SetDiffValue s = (SetDiffValue) v; return right(s.set1, d + 1) && right(s.set2, d + 1) && (s.diffSet == null || right(s.diffSet, d + 1)); }
    if (v instanceof UnionValue) { final UnionValue s = (UnionValue) v; return right(s.set, d + 1) && (s.realSet == null || right(s.realSet, d + 1)); }
    if (v instanceof SubsetValue) { final SubsetValue s = (SubsetValue) v; return right(s.set, d + 1) && (s.pset == null || right(s.pset, d + 1)); }
    if (v instanceof SetOfFcnsValue) { final SetOfFcnsValue s = (SetOfFcnsValue) v; return right(s.domain, d + 1) && right(s.range, d + 1) && (s.fcnSet == null || right(s.fcnSet, d + 1)); }
    if (v instanceof SetOfTuplesValue) { final SetOfTuplesValue s = (SetOfTuplesValue) v; return right(s.sets, d) && s.sets.length != 0 && (s.tupleSet == null || right(s.tupleSet, d + 1)); } // of no sets: TLC never comes to an end with its members
    if (v instanceof SetOfRcdsValue) { final SetOfRcdsValue s = (SetOfRcdsValue) v; return s.names != null && s.values != null && s.names.length != 0 && s.names.length == s.values.length && names(s.names, true) && right(s.values, d) && (s.rcdSet == null || right(s.rcdSet, d + 1)); }
    return v instanceof SetPredValue || v instanceof FcnLambdaValue; // TLC has made these: the user has them from an argument. Any other one is worked out at each use, or isn't a value of TLC's
  }
  /**
   * Whether this very object, with more than `FEW` parts, was right before. An operator can give back the same large table in each state. It stays right: nobody but TLC writes into it, which sorts it. A class of the user's that could do so isn't harmless (`java.lang.Writes`), and then nobody looks here.
   */
  private static boolean known(final Value v) { return v instanceof SetEnumValue ? ((SetEnumValue) v).right : v instanceof TupleValue ? ((TupleValue) v).right : v instanceof FcnRcdValue ? ((FcnRcdValue) v).right : v instanceof RecordValue && ((RecordValue) v).right; }
  /** Whether TLC's list of all model values has this one. An operator can make one while TLC runs (`ModelValue.make`), and only `add` puts it into the list. The compiled code has a number for each of the list. */
  private static boolean listed(final ModelValue v) { final ModelValue[] l = ModelValue.mvs; return l != null && v.index < l.length && l[v.index] == v; }
  private static final int FEW = 16;
  private static boolean known(final Value v, final int n) { if (n > FEW) { if (v instanceof SetEnumValue) ((SetEnumValue) v).right = true; else if (v instanceof TupleValue) ((TupleValue) v).right = true; else if (v instanceof FcnRcdValue) ((FcnRcdValue) v).right = true; else ((RecordValue) v).right = true; } return true; }
  private static boolean right(final Value[] l, final int d) { if (l == null) return false; for (final Value x : l) if (!right(x, d + 1)) return false; return true; }
  /** Whether no name is missing or there twice, and, if they are called sorted, whether they are. */
  private static boolean names(final UniqueString[] l, final boolean sorted) {
    for (final UniqueString x : l) if (x == null) return false; if (sorted) { for (int i = 1; i < l.length; i++) if (l[i - 1].compareTo(l[i]) >= 0) return false; return true; }
    if (l.length > 40) return new java.util.HashSet<>(java.util.Arrays.asList(l)).size() == l.length; for (int i = 1; i < l.length; i++) for (int j = 0; j < i; j++) if (l[i] == l[j] || l[i].equals(l[j])) return false; return true;
  }
  /**
   * Whether each of these comes behind the one before. Two that can't be compared aren't in order. TLC's comparison sorts what isn't sorted in there: a set of tuples can be sorted, and the sets in the tuples not, because TLC stops at the first thing that is different. Nobody may notice this look, so copies are compared then.
   */
  private static boolean ordered(final Value[] l) {
    if (l.length < 2 || Among.ordered(l, l.length)) return true; boolean clear = !Value.coverage; for (int i = 0; i < l.length && clear; i++) clear = Itself.clear(l[i]); Value[] c = l;
    if (!clear) { c = new Value[l.length]; for (int i = 0; i < c.length; i++) { if (!listed(l[i], 0)) return false; c[i] = copy(l[i]); } }
    for (int i = 1; i < c.length; i++) if (c[i - 1].compareTo(c[i]) >= 0) return false; return true;
  }
  /** A copy that shares no list with `v`. TLC's `deepCopy` gives back a set as it is. */
  private static Value copy(final Value v) {
    if (v instanceof TupleValue) return new TupleValue(copy(((TupleValue) v).elems)); if (v instanceof SetEnumValue) { final boolean n = v.isNormalized(); return new SetEnumValue(copy(((SetEnumValue) v).elems.toArray()), n); }
    if (v instanceof RecordValue) { final RecordValue r = ((RecordValue) v).snapshot(); return new RecordValue(r.names.clone(), copy(r.values), r.isNormalized()); }
    if (v instanceof FcnRcdValue) { final FcnRcdValue f = ((FcnRcdValue) v).snapshot(); return f.domain == null ? new FcnRcdValue(f.intv, copy(f.values)) : new FcnRcdValue(copy(f.domain), copy(f.values), f.isNormalized()); } return v;
  }
  private static Value[] copy(final Value[] l) { final Value[] r = new Value[l.length]; for (int i = 0; i < r.length; i++) r[i] = copy(l[i]); return r; }
  /** Whether there are only lists in it, so that a copy shares nothing that is sorted later. With `-coverage` TLC counts how often it lists an interval. */
  private static boolean listed(final Value v, final int d) {
    if (d > DEEP) return false; if (v instanceof IntValue || v instanceof StringValue || v instanceof BoolValue || v instanceof ModelValue) return true; if (v instanceof IntervalValue) return !Value.coverage;
    if (v instanceof TupleValue) return listed(((TupleValue) v).elems, d); if (v instanceof RecordValue) return listed(((RecordValue) v).values, d); if (v instanceof SetEnumValue) return listed(((SetEnumValue) v).elems.toArray(), d);
    return v instanceof FcnRcdValue && listed(((FcnRcdValue) v).values, d) && (((FcnRcdValue) v).domain == null || listed(((FcnRcdValue) v).domain, d));
  }
  private static boolean listed(final Value[] l, final int d) { for (final Value x : l) if (!listed(x, d + 1)) return false; return true; }

  /** For a value whose parts are listed and sorted, as they say: whether what it says itself is true. If not, TLC does everything itself from here on. */
  public static boolean sorted(final Value v) {
    if (!brings && !CHECK) return true; boolean r = true;
    if (v instanceof RecordValue) { final UniqueString[] n = ((RecordValue) v).names; for (int i = 1; i < n.length; i++) r &= n[i - 1].compareTo(n[i]) < 0; }
    else { final Value[] l = v instanceof SetEnumValue ? ((SetEnumValue) v).elems.toArray() : v instanceof FcnRcdValue ? ((FcnRcdValue) v).domain : null; if (l != null) try { for (int i = 1; i < l.length && r; i++) r = l[i - 1].compareTo(l[i]) < 0; } catch (RuntimeException e) { r = false; } }
    if (!r) { if (CHECK) System.err.println("CLAIM " + v.getClass().getSimpleName() + " " + (v.toString().length() > 200 ? v.toString().substring(0, 200) : v.toString())); if (brings) Foreign.comes(); } return r;
  }
}
