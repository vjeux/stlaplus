package tlc2.value.impl;

/** TLC lists a set or a function when it needs that for the first time, and keeps the list in the same object. Afterwards some errors have another text, and the members can come in another order. */
public final class Filled {
  /** Whether something is listed in `a` that is not listed in `b`. Both come from the same expression, so they have the same parts. */
  public static boolean more(Value a, Value b) {
    if (a == b || !in(a)) return false; if (b == null || a.getClass() != b.getClass()) return true;
    if (a instanceof FcnLambdaValue) return ((FcnLambdaValue) a).fcnRcd != null && ((FcnLambdaValue) b).fcnRcd == null || more(((FcnLambdaValue) a).getDomain(), ((FcnLambdaValue) b).getDomain());
    if (a instanceof UnionValue) return ((UnionValue) a).realSet != null && ((UnionValue) b).realSet == null || more(((UnionValue) a).set, ((UnionValue) b).set);
    if (a instanceof SetCupValue) return ((SetCupValue) a).cupSet != null && ((SetCupValue) b).cupSet == null || more(((SetCupValue) a).set1, ((SetCupValue) b).set1) || more(((SetCupValue) a).set2, ((SetCupValue) b).set2);
    if (a instanceof SetCapValue) return ((SetCapValue) a).capSet != null && ((SetCapValue) b).capSet == null || more(((SetCapValue) a).set1, ((SetCapValue) b).set1) || more(((SetCapValue) a).set2, ((SetCapValue) b).set2);
    if (a instanceof SetDiffValue) return ((SetDiffValue) a).diffSet != null && ((SetDiffValue) b).diffSet == null || more(((SetDiffValue) a).set1, ((SetDiffValue) b).set1) || more(((SetDiffValue) a).set2, ((SetDiffValue) b).set2);
    if (a instanceof SetPredValue) return ((SetPredValue) a).inVal instanceof SetEnumValue && !(((SetPredValue) b).inVal instanceof SetEnumValue) || more(((SetPredValue) a).inVal, ((SetPredValue) b).inVal);
    if (a instanceof SetOfFcnsValue) return ((SetOfFcnsValue) a).fcnSet != null && ((SetOfFcnsValue) b).fcnSet == null || more(((SetOfFcnsValue) a).domain, ((SetOfFcnsValue) b).domain) || more(((SetOfFcnsValue) a).range, ((SetOfFcnsValue) b).range);
    if (a instanceof SetOfRcdsValue) return ((SetOfRcdsValue) a).rcdSet != null && ((SetOfRcdsValue) b).rcdSet == null || more(((SetOfRcdsValue) a).values, ((SetOfRcdsValue) b).values);
    if (a instanceof SetOfTuplesValue) return ((SetOfTuplesValue) a).tupleSet != null && ((SetOfTuplesValue) b).tupleSet == null || more(((SetOfTuplesValue) a).sets, ((SetOfTuplesValue) b).sets);
    if (a instanceof SubsetValue) return ((SubsetValue) a).pset != null && ((SubsetValue) b).pset == null || more(((SubsetValue) a).set, ((SubsetValue) b).set);
    if (a instanceof TupleValue) return more(((TupleValue) a).elems, ((TupleValue) b).elems);
    if (a instanceof RecordValue) return more(parts(a), parts(b));
    if (a instanceof FcnRcdValue) { FcnRcdValue f = (FcnRcdValue) a, g = (FcnRcdValue) b; return more(f.values, g.values) || f.domain != null && (g.domain == null || more(f.domain, g.domain)); }
    if (a instanceof SetEnumValue) return more(((SetEnumValue) a).elems.toArray(), ((SetEnumValue) b).elems.toArray());
    return true;
  }
  /** Takes back what `a` has listed and `b` has not. Both come from the same expression. */
  public static void forget(Value a, Value b) {
    if (a == b || b == null || a.getClass() != b.getClass()) return;
    if (a instanceof FcnLambdaValue) { FcnLambdaValue f = (FcnLambdaValue) a, g = (FcnLambdaValue) b; if (g.fcnRcd == null) f.fcnRcd = null; forget(f.getDomain(), g.getDomain()); }
    else if (a instanceof UnionValue) { UnionValue f = (UnionValue) a, g = (UnionValue) b; if (g.realSet == null) f.realSet = null; forget(f.set, g.set); }
    else if (a instanceof SetCupValue) { SetCupValue f = (SetCupValue) a, g = (SetCupValue) b; if (g.cupSet == null) f.cupSet = null; forget(f.set1, g.set1); forget(f.set2, g.set2); }
    else if (a instanceof SetCapValue) { SetCapValue f = (SetCapValue) a, g = (SetCapValue) b; if (g.capSet == null) f.capSet = null; forget(f.set1, g.set1); forget(f.set2, g.set2); }
    else if (a instanceof SetDiffValue) { SetDiffValue f = (SetDiffValue) a, g = (SetDiffValue) b; if (g.diffSet == null) f.diffSet = null; forget(f.set1, g.set1); forget(f.set2, g.set2); }
    else if (a instanceof SetPredValue) { SetPredValue f = (SetPredValue) a, g = (SetPredValue) b; if (!g.converted()) f.forget(); forget(f.inVal, g.inVal); }
    else if (a instanceof SetOfFcnsValue) { SetOfFcnsValue f = (SetOfFcnsValue) a, g = (SetOfFcnsValue) b; if (g.fcnSet == null) f.fcnSet = null; forget(f.domain, g.domain); forget(f.range, g.range); }
    else if (a instanceof SetOfRcdsValue) { SetOfRcdsValue f = (SetOfRcdsValue) a, g = (SetOfRcdsValue) b; if (g.rcdSet == null) f.rcdSet = null; forget(f.values, g.values); }
    else if (a instanceof SetOfTuplesValue) { SetOfTuplesValue f = (SetOfTuplesValue) a, g = (SetOfTuplesValue) b; if (g.tupleSet == null) f.tupleSet = null; forget(f.sets, g.sets); }
    else if (a instanceof SubsetValue) { SubsetValue f = (SubsetValue) a, g = (SubsetValue) b; if (g.pset == null) f.pset = null; forget(f.set, g.set); }
    else if (a instanceof TupleValue) forget(((TupleValue) a).elems, ((TupleValue) b).elems);
    else if (a instanceof RecordValue) forget(parts(a), parts(b));
    else if (a instanceof FcnRcdValue) { FcnRcdValue f = (FcnRcdValue) a, g = (FcnRcdValue) b; forget(f.values, g.values); if (f.domain != null && g.domain != null) forget(f.domain, g.domain); }
    else if (a instanceof SetEnumValue) forget(((SetEnumValue) a).elems.toArray(), ((SetEnumValue) b).elems.toArray());
  }
  /**
   * Whether nobody can notice if TLC lists this set, or something that it is made of. If S is a part of a set in a state, as in [a : S], TLC lists S as soon as somebody compares that set, counts it or prints it. S can be the object of a constant itself, and then x' \in S takes other
   * members from then on. The row of a state doesn't know whose object S is. So such a set only gets a row if it makes no difference for all of its parts.
   */
  public static boolean calm(Value v) { return calm(v, null); }
  /** `seen`: those that are known to be like that, if somebody asks for a part after the whole. */
  public static boolean calm(Value v, java.util.Set<Value> seen) {
    if (stla.spec.Engine.listed(v) || seen != null && seen.contains(v)) return true; boolean both = v instanceof SetCupValue || v instanceof SetCapValue || v instanceof SetDiffValue || v instanceof UnionValue; if (both && itself(v)) return true;
    if (v instanceof SetPredValue) return itself(v) && calm(((SetPredValue) v).inVal, seen); Value[] l = v instanceof SetEnumValue ? ((SetEnumValue) v).elems.toArray() : v instanceof FcnRcdValue ? ((FcnRcdValue) v).values : parts(v);
    if (v instanceof SetEnumValue || v instanceof FcnRcdValue || v instanceof RecordValue) { if (!v.isNormalized() || v instanceof FcnRcdValue && ((FcnRcdValue) v).domain != null && !calm(((FcnRcdValue) v).domain, seen)) return false; }
    else if (!(v instanceof TupleValue)) { if (!(both || v instanceof SubsetValue || v instanceof SetOfFcnsValue || v instanceof SetOfRcdsValue || v instanceof SetOfTuplesValue) || !itself(v) && !stla.spec.Engine.ordered(v)) return false; }
    boolean r = calm(l, seen); if (r && seen != null) seen.add(v); return r;
  }
  private static boolean calm(Value[] l, java.util.Set<Value> seen) { for (Value x : l) if (!calm(x, seen)) return false; return true; }
  /** Lists in `a` what is listed in `b`. Both come from the same expression. For whoever goes through a copy and wants the members as they come in TLC's own object now: in order, and each only once. */
  public static void follow(Value a, Value b) {
    if (a == b || a.getClass() != b.getClass()) return; if (!stla.spec.Engine.listed(b) && more(b, a) && (itself(b) || b instanceof FcnLambdaValue && ((FcnLambdaValue) b).fcnRcd != null) && !(itself(a) || a instanceof FcnLambdaValue && ((FcnLambdaValue) a).fcnRcd != null)) { if (a instanceof FcnLambdaValue) a.toFcnRcd(); else a.fingerPrint(tlc2.util.FP64.New()); }
    Value[] x = a instanceof SetEnumValue ? ((SetEnumValue) a).elems.toArray() : a instanceof FcnRcdValue ? ((FcnRcdValue) a).values : parts(a), y = b instanceof SetEnumValue ? ((SetEnumValue) b).elems.toArray() : b instanceof FcnRcdValue ? ((FcnRcdValue) b).values : parts(b); if (x.length == y.length) for (int i = 0; i < x.length; i++) follow(x[i], y[i]);
  }
  private static void forget(Value[] a, Value[] b) { if (a.length == b.length) for (int i = 0; i < a.length; i++) forget(a[i], b[i]); }
  /** Whether TLC has a list of the members of this set itself. */
  public static boolean itself(Value v) {
    if (v instanceof UnionValue) return there(((UnionValue) v).realSet); if (v instanceof SetCupValue) return there(((SetCupValue) v).cupSet); if (v instanceof SetCapValue) return there(((SetCapValue) v).capSet); if (v instanceof SetDiffValue) return there(((SetDiffValue) v).diffSet);
    if (v instanceof SetPredValue) return ((SetPredValue) v).inVal instanceof SetEnumValue; if (v instanceof SetOfFcnsValue) return there(((SetOfFcnsValue) v).fcnSet); if (v instanceof SetOfRcdsValue) return there(((SetOfRcdsValue) v).rcdSet);
    if (v instanceof SetOfTuplesValue) return there(((SetOfTuplesValue) v).tupleSet); return v instanceof SubsetValue && there(((SubsetValue) v).pset);
  }
  /** The list that TLC has made of the members of this set itself, in order; null if there is none. */
  public static SetEnumValue list(Value v) {
    SetEnumValue l = v instanceof SetEnumValue ? (SetEnumValue) v : v instanceof SetCupValue ? ((SetCupValue) v).cupSet : v instanceof SetOfRcdsValue ? ((SetOfRcdsValue) v).rcdSet : v instanceof SetOfTuplesValue ? ((SetOfTuplesValue) v).tupleSet : v instanceof SetOfFcnsValue ? ((SetOfFcnsValue) v).fcnSet : v instanceof SetCapValue ? ((SetCapValue) v).capSet
      : v instanceof SetDiffValue ? ((SetDiffValue) v).diffSet : v instanceof UnionValue ? ((UnionValue) v).realSet : v instanceof SubsetValue ? ((SubsetValue) v).pset : v instanceof SetPredValue && ((SetPredValue) v).inVal instanceof SetEnumValue ? (SetEnumValue) ((SetPredValue) v).inVal : null;
    return there(l) && l.isNormalized() ? l : null;
  }
  /** TLC's own a \cup b after it has listed that. */ public static Value cup(Value a, Value b, SetEnumValue list) { SetCupValue v = new SetCupValue(a, b); v.cupSet = list; return v; }
  /** How many members the list of a set has that TLC keeps as it was written; -1 if it has none. */
  public static int size(Value v) { SetEnumValue s = v instanceof SetCupValue ? ((SetCupValue) v).cupSet : v instanceof SetCapValue ? ((SetCapValue) v).capSet : v instanceof SetDiffValue ? ((SetDiffValue) v).diffSet : v instanceof UnionValue ? ((UnionValue) v).realSet : null; return there(s) ? s.elems.size() : -1; }
  private static boolean more(Value[] a, Value[] b) { if (a.length != b.length) return any(a); for (int i = 0; i < a.length; i++) if (more(a[i], b[i])) return true; return false; }
  /**
   * Whether nobody can notice any more if TLC lists this set, to compare it or to count its members: it has a list, or its members come in order and each once as it was written. There must be no filter in it, since a value is looked up in a filter in another way
   * once that has a list. To compare or count one of the last kinds, TLC does the same with what it is made of.
   */
  public static boolean still(Value v) { return still(v, null); }
  /** `own`: the sets that stand in states, and have a list for certain. What is made of them is looked at as TLC has it. */
  public static boolean still(Value v, java.util.function.Predicate<Value> own) {
    if (stla.spec.Engine.listed(v)) return true; boolean both = v instanceof SetCupValue || v instanceof SetCapValue || v instanceof SetDiffValue || v instanceof UnionValue;
    if (v instanceof SetCupValue && ((SetCupValue) v).cupSet != null || v instanceof SetCapValue && ((SetCapValue) v).capSet != null || v instanceof SetDiffValue && ((SetDiffValue) v).diffSet != null || v instanceof UnionValue && ((UnionValue) v).realSet != null) return true;
    if (!(both || v instanceof SubsetValue || v instanceof SetOfFcnsValue || v instanceof SetOfRcdsValue || v instanceof SetOfTuplesValue)) return false;
    if (!both) for (Value x : parts(v)) if (!still(x, own)) return false; return stla.spec.Engine.ordered(v, own);
  }
  /**
   * Whether nobody can notice that TLC goes through this set, as far as it lists something for that. To go through SUBSET S, TLC counts the members of S first, and so S gets a list. A set that is made of SUBSET S goes through it, too, and so does the search for the members of
   * its left side. Is there nothing in a set that can be listed, or is all of it listed already, there is nothing to notice.
   */
  public static boolean quiet(Value v) {
    if (stla.spec.Engine.listed(v)) return true; if (v instanceof SetCupValue && ((SetCupValue) v).cupSet != null || v instanceof SetCapValue && ((SetCapValue) v).capSet != null || v instanceof SetDiffValue && ((SetDiffValue) v).diffSet != null || v instanceof UnionValue && ((UnionValue) v).realSet != null) return true;
    if (v instanceof SubsetValue) return ((SubsetValue) v).pset != null || still(((SubsetValue) v).set) && quiet(((SubsetValue) v).set); if (v instanceof SetPredValue && ((SetPredValue) v).converted()) return true;
    for (Value x : v instanceof SetEnumValue ? ((SetEnumValue) v).elems.toArray() : v instanceof FcnRcdValue ? ((FcnRcdValue) v).values : parts(v)) if (!quiet(x)) return false; return true;
  }
  /**
   * The same value with the list of its values in place of each function that TLC keeps as it was written, as far as TLC has made that list. A function of several arguments that has none stays as it is: only as a list it is an empty sequence.
   */
  public static Value open(Value v) {
    if (v instanceof FcnLambdaValue) { FcnLambdaValue f = (FcnLambdaValue) v; return f.fcnRcd == null || f.fcnRcd.values.length == 0 && f.getParams().length() > 1 ? v : open(f.fcnRcd); }
    if (v instanceof TupleValue) { Value[] l = ((TupleValue) v).elems, r = open(l); return r == l ? v : new TupleValue(r); }
    // If one of these isn't sorted yet, the new one gets lists of its own: whoever sorts it moves them where they stand, and else the other one would have the names in a new order and the values in the old one.
    if (v instanceof RecordValue) { RecordValue x = ((RecordValue) v).snapshot(); Value[] r = open(x.values); return r == x.values ? v : new RecordValue(x.names, r, x.isNormalized()); }
    if (v instanceof FcnRcdValue) { FcnRcdValue f = ((FcnRcdValue) v).snapshot(); Value[] r = open(f.values), d = f.domain == null ? null : open(f.domain); return r == f.values && d == f.domain ? v : f.intv != null ? new FcnRcdValue(f.intv, r) : new FcnRcdValue(d, r, f.isNormalized()); }
    if (v instanceof SetEnumValue) { boolean n = v.isNormalized(); Value[] l = ((SetEnumValue) v).elems.toArray(), r = open(l); return r == l ? v : new SetEnumValue(r, n); } // first whether it is sorted, then the list: another worker can put the sorted one there in between
    return v;
  }
  private static Value[] open(Value[] l) { Value[] r = l; for (int i = 0; i < l.length; i++) { Value x = open(l[i]); if (x != l[i]) { if (r == l) r = l.clone(); r[i] = x; } } return r; }
  /** The S of a Seq(S), TLC's own object; null for any other value. */
  public static Value range(Value v) { return v instanceof UserValue && ((UserValue) v).userObj instanceof tlc2.module.Sequences ? ((tlc2.module.Sequences) ((UserValue) v).userObj).range() : null; }
  /** Whether a set that is an object in Java is one of TLC's own: Nat, Int, STRING, Any or Seq(S). Nobody notices when somebody looks for something in one of these. A class of the user can count that, print something, or say something else each time, also one that extends one of these. */
  public static boolean own(Value v) { if (!(v instanceof UserValue)) return false; Class<?> c = ((UserValue) v).userObj.getClass(); return c == tlc2.module.Naturals.class || c == tlc2.module.Integers.class || c == tlc2.module.Strings.class || c == tlc2.module.AnySet.class || c == tlc2.module.Sequences.class; }
  /** The same value with objects of its own, so that nothing in the one that TLC has is listed or sorted if somebody asks this one. Null if there is something in it that can't be copied. */
  public static Value copy(Value v) { return repeats(v) ? null : copy1(v); }
  private static Value copy1(Value v) {
    if (v instanceof IntValue || v instanceof StringValue || v instanceof ModelValue || v instanceof BoolValue || v instanceof IntervalValue || v instanceof UserValue && range(v) == null) return v; Value[] l;
    if (v instanceof FcnLambdaValue) { FcnLambdaValue f = (FcnLambdaValue) v; if (f.fcnRcd != null) return copy1(f.fcnRcd); return !f.getCon().isEmpty() || f.held().length > 0 || (l = copy1(((FcnParams) f.getParams()).domains)) == null ? null : f.over(l); }
    if (v instanceof TupleValue) return (l = copy1(((TupleValue) v).elems)) == null ? null : new TupleValue(l); if (v instanceof RecordValue) { RecordValue r = ((RecordValue) v).snapshot(); return (l = copy1(r.values)) == null ? null : new RecordValue(r.names.clone(), l, r.isNormalized()); }
    if (v instanceof FcnRcdValue) { FcnRcdValue f = ((FcnRcdValue) v).snapshot(); if ((l = copy1(f.values)) == null) return null; if (f.intv != null) return new FcnRcdValue(f.intv, l); Value[] d = copy1(f.domain); return d == null ? null : new FcnRcdValue(d, l, f.isNormalized()); }
    if (v instanceof SetEnumValue) { boolean n = v.isNormalized(); return (l = copy1(((SetEnumValue) v).elems.toArray())) == null ? null : new SetEnumValue(l, n); } if (v instanceof SetPredValue && ((SetPredValue) v).converted()) return copy1(((SetPredValue) v).inVal);
    if (v instanceof SetPredValue) { SetPredValue p = (SetPredValue) v; Value s = !p.con.isEmpty() ? null : copy1(p.inVal); return s == null ? null : new SetPredValue(p.vars, s, p.pred, p.tool, p.con, p.state, p.pstate, p.control); }
    if ((l = copy1(parts(v))) == null || l.length == 0) return null;
    if (v instanceof SubsetValue && !(v instanceof KSubsetValue)) return new SubsetValue(l[0]); if (v instanceof UnionValue) return new UnionValue(l[0]); if (v instanceof SetCupValue) return new SetCupValue(l[0], l[1]); if (v instanceof SetCapValue) return new SetCapValue(l[0], l[1]); if (v instanceof SetDiffValue) return new SetDiffValue(l[0], l[1]);
    if (v instanceof SetOfFcnsValue) return new SetOfFcnsValue(l[0], l[1]); if (v instanceof SetOfRcdsValue) return new SetOfRcdsValue(((SetOfRcdsValue) v).names.clone(), l, true); return v instanceof SetOfTuplesValue ? new SetOfTuplesValue(l) : null;
  }
  private static Value[] copy1(Value[] l) { Value[] r = new Value[l.length]; for (int i = 0; i < r.length; i++) if ((r[i] = copy1(l[i])) == null) return null; return r; }
  /**
   * Whether the same sets stand in a value so often that nobody can go through it part by part: with `F(k) == LET x == F(k - 1) IN x \\cup x`, F(30) is made of 30 objects, and of a billion if each one counts where it stands. TLC lists each of them once. Everybody here who copies such a value, or looks at all of its parts, would come to no end, so TLC does everything then.
   * Only the sets that TLC keeps as they were written are remembered: through a tuple that has the same tuple in it twice, TLC itself goes twice. This asks without writing down anything about the value: whoever uses `Engine.listed` for it marks a value of the user's as one that is made well, before `Claims` has looked at it.
   */
  public static boolean repeats(final Value v) {
    final java.util.Map<Value, Long> all = new java.util.IdentityHashMap<>(); final long[] looks = {0}; try { final long n = size(v, all, looks); return n > TIMES && n / 8 > looks[0]; } catch (final RuntimeException | StackOverflowError e) { return false; } // a list that isn't there, for example
  }
  private static final long TIMES = 1 << 16;
  private static long size(final Value v, final java.util.Map<Value, Long> all, final long[] looks) {
    looks[0]++; if (v == null || v instanceof IntValue || v instanceof StringValue || v instanceof BoolValue || v instanceof ModelValue || v instanceof IntervalValue || Itself.plain(v)) return 1;
    final boolean list = v instanceof SetEnumValue, nested = v instanceof Enumerable && !list; if (nested) { final Long k = all.get(v); if (k != null) return k; all.put(v, 1L); }
    long n = 1; for (final Value x : list ? ((SetEnumValue) v).elems.toArray() : v instanceof FcnRcdValue ? ((FcnRcdValue) v).values : parts(v)) n = Math.min(1L << 40, n + size(x, all, looks));
    if (v instanceof FcnRcdValue && ((FcnRcdValue) v).domain != null) for (final Value x : ((FcnRcdValue) v).domain) n = Math.min(1L << 40, n + size(x, all, looks)); if (nested) all.put(v, n); return n;
  }
  /** What TLC works out each time that somebody looks for something in this filter; null if it has a list. */
  public static tla2sany.semantic.SemanticNode condition(SetPredValue v) { return v.converted() ? null : v.pred; }
  /** What a value that TLC does not list is made of; always in the same order. */
  public static Value[] parts(Value v) {
    if (v instanceof FcnLambdaValue) return new Value[] {((FcnLambdaValue) v).getDomain()};
    if (v instanceof UnionValue) return new Value[] {((UnionValue) v).set}; if (v instanceof SetPredValue) return new Value[] {((SetPredValue) v).inVal}; if (v instanceof SubsetValue) return new Value[] {((SubsetValue) v).set};
    if (v instanceof SetCupValue) return new Value[] {((SetCupValue) v).set1, ((SetCupValue) v).set2}; if (v instanceof SetCapValue) return new Value[] {((SetCapValue) v).set1, ((SetCapValue) v).set2};
    if (v instanceof SetDiffValue) return new Value[] {((SetDiffValue) v).set1, ((SetDiffValue) v).set2}; if (v instanceof SetOfFcnsValue) return new Value[] {((SetOfFcnsValue) v).domain, ((SetOfFcnsValue) v).range};
    if (v instanceof SetOfRcdsValue) return ((SetOfRcdsValue) v).values; if (v instanceof SetOfTuplesValue) return ((SetOfTuplesValue) v).sets; if (v instanceof TupleValue) return ((TupleValue) v).elems; if (v instanceof RecordValue) return row((RecordValue) v);
    return new Value[0];
  }
  /** The values of a record in TLC's order, whether somebody has sorted it or not: so two records from the same expression have the same parts at the same places. */
  private static Value[] row(RecordValue r) { if (r.stays()) return r.values; RecordValue x = r.snapshot(); try { x.normalize(); } catch (RuntimeException e) { } return x.values; } // a name that is there twice: TLC fails there, too

  /**
   * `x \in s`, `a \subseteq b`: TLC goes through a union or through the members of `a` until one of them decides. Which one comes first depends on whether the set has a list yet, and that is only known in the run. So here all of them are looked at, and if one
   * fails, it all does: then the answer is the same in whatever order they come.
   */
  public static boolean member(Value s, Value x) { if (two(s) && (two(one(s)) || two(other(s)))) return member(s, x, new java.util.IdentityHashMap<>()); try { return member1(s, x); } catch (Late e) { return member1(s, x); } }
  /**
   * The same for one such set in another one, many levels deep, as an operator makes them that uses itself. TLC looks into the first part and then, if that doesn't decide, into the second one, and so does this. But if the same set stands in there twice, each level would take twice as
   * long, so what is known of it for this value is kept.
   */
  private static boolean member(Value s, Value x, java.util.Map<Value, Boolean> known) {
    Boolean k = known.get(s); if (k != null) return k; if (!two(s)) k = member(s, x); else { k = member(one(s), x, known); if (s instanceof SetCupValue ? !k : k) k = member(other(s), x, known) != s instanceof SetDiffValue; } known.put(s, k); return k;
  }
  private static boolean two(Value v) { return v instanceof SetCupValue || v instanceof SetCapValue || v instanceof SetDiffValue; }
  private static Value one(Value v) { return v instanceof SetCupValue ? ((SetCupValue) v).set1 : v instanceof SetCapValue ? ((SetCapValue) v).set1 : ((SetDiffValue) v).set1; }
  private static Value other(Value v) { return v instanceof SetCupValue ? ((SetCupValue) v).set2 : v instanceof SetCapValue ? ((SetCapValue) v).set2 : ((SetDiffValue) v).set2; }
  private static boolean member1(Value s, Value x) { int q = begin(); boolean r; try { every(s, x); r = s.member(x); } finally { end(q); } sure(q); return r; }
  /**
   * TLC looks for a value in a set that nobody has sorted from the left on, and in a sorted one by halves. All sets here are sorted, but TLC's often are not. Both ways come to the same, unless there are three values of which TLC can compare the second one with
   * both others, but not the first one with the third one. There are two kinds of these:
   * - Model values: A_1, k and B_1, or A_1, k and 1. A type can only be compared with itself and with those that have none.
   * - Functions over 0..2 (or a tuple), over {0, 1, 2}, and over {m, 1, 2} with a model value m: TLC takes only numbers for the arguments of the others if one of two functions has an interval as its domain. The first two can be equal.
   * Then it depends on the order of the members whether TLC gets to the one that it can't compare. As soon as there can be such values, whoever looks for something in a set or a domain while the evaluator works that knows nothing of TLC's order
   * (`QuietTool`) compares it with all members, and whoever sorts something looks whether all of it can be compared. If not, TLC has to do it.
   */
  public static boolean mixed() { return Mixed.apart; }
  /** Whether that evaluator is at work in this thread. */ private static final ThreadLocal<int[]> quiet = ThreadLocal.withInitial(() -> new int[1]);
  /** It begins. Answers with what `end` and `sure` want to have: -1 if there are no such values so far. */
  public static int begin() { if (types() != 1) Mixed.apart = true; if (!Mixed.apart) return -1; int[] q = quiet.get(); int o = q[0]; q[0] = 1; return o; }
  public static void end(int was) { if (was >= 0) quiet.get()[0] = was; }
  /** After an answer: it only counts if somebody has looked all the time. */
  public static void sure(int was) { if (was < 0 && Mixed.apart) throw new Late(); }
  /** The first such value came while an answer was worked out. Whoever has begun does it once more: then somebody looks from the start. */
  public static final class Late extends tlc2.tool.impl.QuietTool.Stop { Late() { super("values that TLC can't all compare"); } }
  private static final int MANY = 1 << 17;
  static void look(Value[] l, int n, Value x) {
    if (n == 0 || quiet.get()[0] == 0) return; if (n > MANY) throw new tlc2.tool.impl.QuietTool.Stop("a large set");
    try { for (int i = 0; i < n; i++) { l[i].equals(x); x.compareTo(l[i]); } } catch (tlc2.tool.impl.QuietTool.Stop e) { throw e; } catch (RuntimeException e) { throw new tlc2.tool.impl.QuietTool.Stop("a value that TLC can't compare with all others"); }
  }
  static void sorts(Value[] l, int n) { if (n > 1 && quiet.get()[0] != 0) whole(l, n); }
  private static void whole(Value[] l, int n) { if (!stla.spec.Engine.fit(l, n)) throw new tlc2.tool.impl.QuietTool.Stop("values that TLC can't all compare"); }
  /**
   * For operators in Java that look for something with a loop of their own, from the first one on, until two are equal. What is compared there, in one order or another, has to be fit for that; what TLC never compares doesn't count. `name`: the method.
   *
   * Two of them go through the values of a function as they stand in its list, and that is only sorted when somebody needs it in order: `IsInjective` ends at two equal values, and `\sqsubseteq` at an argument with too many copies. What they don't get to can be something that they would fail at, such as a string among numbers. So that must not be there.
   */
  public static void loops(String name, Value[] a) {
    switch (name) {
      case "tlc2.overrides.Functions.IsInjective": { Value[] v = a[0] instanceof SetOfRcdsValue ? ((SetOfRcdsValue) a[0]).values : a[0] instanceof TupleValue || a[0] instanceof FcnRcdValue && ((FcnRcdValue) a[0]).intv != null ? new Value[0] : values(a[0]); whole(v, v.length); break; }
      case "tlc2.module.Bags.SqSubseteq": for (Value x : a) for (Value v : values(x)) if (!(v instanceof IntValue)) throw new tlc2.tool.impl.QuietTool.Stop("a bag with something else than numbers"); break;
    }
    if (!Mixed.apart) return;
    switch (name) {
      case "tlc2.module.TLC.CombineFcn": case "tlc2.module.Bags.BagCup": case "tlc2.module.Bags.BagDiff": case "tlc2.module.Bags.SqSubseteq": pairs(kinds(arguments(a[0])), kinds(arguments(a[1]))); return;
      case "tlc2.module.Bags.BagIn": case "tlc2.module.Bags.CopiesIn": pairs(new Value[] {a[0]}, kinds(arguments(a[1]))); return;
      case "tlc2.module.Bags.BagUnion": {
        Value s = a[0].toSetEnum(); if (s == null) return; Value[] l = ((SetEnumValue) s).elems.toArray(), all = {}; // the method sorts them first, see `sorts`
        for (Value x : l) { Value[] b = kinds(arguments(x)); pairs(b, all); Value[] c = java.util.Arrays.copyOf(all, all.length + b.length); System.arraycopy(b, 0, c, all.length, b.length); all = kinds(c); } return;
      }
      default: for (Value x : a) { Value[] d = arguments(x), v = values(x); whole(d, d.length); whole(v, v.length); }
    }
  }
  private static void pairs(Value[] a, Value[] b) { if ((long) a.length * b.length > MANY) throw new tlc2.tool.impl.QuietTool.Stop("large functions"); Value[] p = new Value[2]; for (Value x : a) for (Value y : b) { p[0] = x; p[1] = y; whole(p, 2); } }
  /** One value for each kind: for what TLC can compare, all numbers are the same, and so are all strings, both booleans, and all model values of one type. Any other value stays. */
  private static Value[] kinds(Value[] l) {
    if (l.length < 2) return l; java.util.List<Value> r = new java.util.ArrayList<>(); java.util.Set<Integer> seen = new java.util.HashSet<>(); for (Value v : l) if (v instanceof IntValue || v instanceof StringValue || v instanceof BoolValue || v instanceof ModelValue ? seen.add(v instanceof ModelValue ? 256 + ((ModelValue) v).type : v.getKind()) : true) r.add(v);
    return r.toArray(new Value[0]);
  }
  /** The arguments of a function, those of an interval as one number. Such an operator asks for the list of its values first. */
  private static Value[] arguments(Value x) {
    if (x instanceof FcnLambdaValue) x = x.toFcnRcd(); if (x instanceof FcnRcdValue) { FcnRcdValue f = (FcnRcdValue) x; return f.values.length == 0 ? new Value[0] : f.domain != null ? f.domain : new Value[] {IntValue.gen(f.intv.low)}; }
    if (x instanceof TupleValue) return ((TupleValue) x).elems.length == 0 ? new Value[0] : new Value[] {IntValue.gen(1)}; if (x instanceof RecordValue) { RecordValue r = (RecordValue) x; return r.names.length == 0 ? new Value[0] : new Value[] {new StringValue(r.names[0])}; } return new Value[0];
  }
  private static Value[] values(Value x) {
    if (x instanceof FcnLambdaValue) x = x.toFcnRcd(); return x instanceof FcnRcdValue ? ((FcnRcdValue) x).values : x instanceof TupleValue ? ((TupleValue) x).elems : x instanceof RecordValue ? ((RecordValue) x).values : x instanceof SetEnumValue ? ((SetEnumValue) x).elems.toArray() : new Value[0];
  }
  private static volatile ModelValue[] models; private static volatile int types;
  /** 1: no model value has a type such as `T_a`; 2: all of them have one; 3: some. */
  public static int types() { ModelValue[] l = ModelValue.mvs, m = models; int t = types; return m == l && t != 0 ? t : count(); }
  private static synchronized int count() { ModelValue[] l = ModelValue.mvs; boolean a = false, b = false; if (l != null) for (ModelValue m : l) if (m.type != 0) a = true; else b = true; int t = !a ? 1 : b ? 3 : 2; types = 0; models = l; types = t; return t; }
  public static Value subset(Value a, Value b) { try { return subset1(a, b); } catch (Late e) { return subset1(a, b); } }
  private static Value subset1(Value a, Value b) { int q = begin(); Value r; try { through(a, b); r = ((Enumerable) a).isSubsetEq(b); } finally { end(q); } sure(q); return r; }
  private static boolean listed(Value v) { return v instanceof SetEnumValue || v instanceof IntervalValue; }
  private static void through(Value a, Value b) {
    if (!(a instanceof Enumerable) || listed(a) && listed(b)) return; if (listed(a)) { ValueEnumeration n = ((Enumerable) a).elements(); Value y; while ((y = n.nextElement()) != null) if (!member(b, y)) return; return; }
    if (a instanceof SubsetValue && b instanceof SubsetValue && !(a instanceof KSubsetValue || b instanceof KSubsetValue)) { through(((SubsetValue) a).set, ((SubsetValue) b).set); return; }
    int k = 0; ValueEnumeration n = ((Enumerable) a).elements(); Value y; while ((y = n.nextElement()) != null) { if (++k > MANY) throw new tlc2.tool.impl.QuietTool.Stop("a large set"); member(b, y); }
  }
  /** Looks at everything that `s.member(x)` looks at in one order or another. */
  private static void every(Value s, Value x) {
    if (listed(s) || s instanceof SetPredValue) return; // a filter that is not listed does it itself
    Value of = range(s); if (of != null) { Value t = x.toTuple(); if (t != null) for (Value y : ((TupleValue) t).elems) if (!member(of, y)) return; return; } // Seq(S)
    if (s instanceof UnionValue && ((UnionValue) s).set instanceof Enumerable) { int k = 0; ValueEnumeration n = ((Enumerable) ((UnionValue) s).set).elements(); Value y; while ((y = n.nextElement()) != null) { if (++k > MANY) throw new tlc2.tool.impl.QuietTool.Stop("a large set"); member(y, x); } }
    else if (s instanceof SetCupValue) { if (!member(((SetCupValue) s).set1, x)) every(((SetCupValue) s).set2, x); }
    else if (s instanceof SetCapValue) { if (member(((SetCapValue) s).set1, x)) every(((SetCapValue) s).set2, x); }
    else if (s instanceof SetDiffValue) { if (member(((SetDiffValue) s).set1, x)) every(((SetDiffValue) s).set2, x); }
    else if (s instanceof SubsetValue && !(s instanceof KSubsetValue)) through(x, ((SubsetValue) s).set);
    else if (s instanceof SetOfFcnsValue && !listed(((SetOfFcnsValue) s).range)) { Value f = x.toFcnRcd(); if (f != null && domain((FcnRcdValue) f, ((SetOfFcnsValue) s).domain)) for (Value y : ((FcnRcdValue) f).values) if (!member(((SetOfFcnsValue) s).range, y)) return; }
    else if (s instanceof SetOfRcdsValue) { Value r = x.toRcd(); Value[] l = ((SetOfRcdsValue) s).values; if (r != null) { r.normalize(); Value[] v = ((RecordValue) r).values; if (v.length == l.length) for (int i = 0; i < l.length; i++) if (!((SetOfRcdsValue) s).names[i].equals(((RecordValue) r).names[i]) || !member(l[i], v[i])) return; } }
    else if (s instanceof SetOfTuplesValue) { Value t = x.toTuple(); Value[] l = ((SetOfTuplesValue) s).sets; if (t != null) { Value[] v = ((TupleValue) t).elems; if (v.length == l.length) for (int i = 0; i < l.length; i++) if (!member(l[i], v[i])) return; } }
  }
  /** Whether a function has this domain. TLC looks at that first, and at the values only if it is so. */
  private static boolean domain(FcnRcdValue f, Value d) { return f.intv != null ? f.intv.equals(d) : d.equals(new SetEnumValue(((FcnRcdValue) f.normalize()).domain, true)); }
  private static boolean there(Value v) { return v != null; }
  private static boolean any(Value[] l) { for (Value v : l) if (in(v)) return true; return false; }
  /** Whether a filter has more than n members. If not, it keeps them for whoever lists it. */
  public static boolean more(SetPredValue v, long n) { return v.more(n); }
  /** The same for someone who only knows its members: he may not look for something in it. */
  public static Value only(SetEnumValue list) { return SetPredValue.only(list); }
  /** A filter with this list of members: TLC asks nothing else any more. */
  public static Value filter(SetEnumValue list) { return new SetPredValue(list); }
  /** Whether that has happened to a value, or to a part of it. */
  public static boolean in(Value v) {
    if (v instanceof FcnLambdaValue) return ((FcnLambdaValue) v).fcnRcd != null || in(((FcnLambdaValue) v).getDomain());
    if (v instanceof UnionValue) return there(((UnionValue) v).realSet) || in(((UnionValue) v).set);
    if (v instanceof SetCupValue) return there(((SetCupValue) v).cupSet) || in(((SetCupValue) v).set1) || in(((SetCupValue) v).set2);
    if (v instanceof SetCapValue) return there(((SetCapValue) v).capSet) || in(((SetCapValue) v).set1) || in(((SetCapValue) v).set2);
    if (v instanceof SetDiffValue) return there(((SetDiffValue) v).diffSet) || in(((SetDiffValue) v).set1) || in(((SetDiffValue) v).set2);
    // It is only made for a set that is not listed.
    if (v instanceof SetPredValue) return ((SetPredValue) v).inVal instanceof SetEnumValue || in(((SetPredValue) v).inVal);
    if (v instanceof SetOfFcnsValue) return there(((SetOfFcnsValue) v).fcnSet) || in(((SetOfFcnsValue) v).domain) || in(((SetOfFcnsValue) v).range);
    if (v instanceof SetOfRcdsValue) return there(((SetOfRcdsValue) v).rcdSet) || any(((SetOfRcdsValue) v).values);
    if (v instanceof SetOfTuplesValue) return there(((SetOfTuplesValue) v).tupleSet) || any(((SetOfTuplesValue) v).sets);
    if (v instanceof SubsetValue) return there(((SubsetValue) v).pset) || in(((SubsetValue) v).set);
    if (v instanceof TupleValue) return any(((TupleValue) v).elems);
    if (v instanceof RecordValue) return any(((RecordValue) v).values);
    if (v instanceof FcnRcdValue) return any(((FcnRcdValue) v).values) || ((FcnRcdValue) v).domain != null && any(((FcnRcdValue) v).domain);
    if (v instanceof SetEnumValue) { ValueVec l = ((SetEnumValue) v).elems; for (int i = 0; i < l.size(); i++) if (in(l.elementAt(i))) return true; }
    return false;
  }
}
