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
    if (a instanceof RecordValue) return more(((RecordValue) a).values, ((RecordValue) b).values);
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
    else if (a instanceof RecordValue) forget(((RecordValue) a).values, ((RecordValue) b).values);
    else if (a instanceof FcnRcdValue) { FcnRcdValue f = (FcnRcdValue) a, g = (FcnRcdValue) b; forget(f.values, g.values); if (f.domain != null && g.domain != null) forget(f.domain, g.domain); }
    else if (a instanceof SetEnumValue) forget(((SetEnumValue) a).elems.toArray(), ((SetEnumValue) b).elems.toArray());
  }
  private static void forget(Value[] a, Value[] b) { if (a.length == b.length) for (int i = 0; i < a.length; i++) forget(a[i], b[i]); }
  private static boolean more(Value[] a, Value[] b) { if (a.length != b.length) return any(a); for (int i = 0; i < a.length; i++) if (more(a[i], b[i])) return true; return false; }
  /**
   * Whether nobody can notice any more if TLC lists this set, to compare it or to count its members: it has a list, or its members come in order and each once as it was written. There must be no filter in it, since a value is looked up in a filter in another way
   * once that has a list. To compare or count one of the last kinds, TLC does the same with what it is made of.
   */
  public static boolean still(Value v) {
    if (stla.spec.Engine.listed(v)) return true; boolean both = v instanceof SetCupValue || v instanceof SetCapValue || v instanceof SetDiffValue || v instanceof UnionValue;
    if (v instanceof SetCupValue && ((SetCupValue) v).cupSet != null || v instanceof SetCapValue && ((SetCapValue) v).capSet != null || v instanceof SetDiffValue && ((SetDiffValue) v).diffSet != null || v instanceof UnionValue && ((UnionValue) v).realSet != null) return true;
    if (!(both || v instanceof SubsetValue || v instanceof SetOfFcnsValue || v instanceof SetOfRcdsValue || v instanceof SetOfTuplesValue)) return false;
    if (!both) for (Value x : parts(v)) if (!still(x)) return false; return stla.spec.Engine.ordered(v);
  }
  /** What a value that TLC does not list is made of; always in the same order. */
  public static Value[] parts(Value v) {
    if (v instanceof FcnLambdaValue) return new Value[] {((FcnLambdaValue) v).getDomain()};
    if (v instanceof UnionValue) return new Value[] {((UnionValue) v).set}; if (v instanceof SetPredValue) return new Value[] {((SetPredValue) v).inVal}; if (v instanceof SubsetValue) return new Value[] {((SubsetValue) v).set};
    if (v instanceof SetCupValue) return new Value[] {((SetCupValue) v).set1, ((SetCupValue) v).set2}; if (v instanceof SetCapValue) return new Value[] {((SetCapValue) v).set1, ((SetCapValue) v).set2};
    if (v instanceof SetDiffValue) return new Value[] {((SetDiffValue) v).set1, ((SetDiffValue) v).set2}; if (v instanceof SetOfFcnsValue) return new Value[] {((SetOfFcnsValue) v).domain, ((SetOfFcnsValue) v).range};
    if (v instanceof SetOfRcdsValue) return ((SetOfRcdsValue) v).values; if (v instanceof SetOfTuplesValue) return ((SetOfTuplesValue) v).sets; if (v instanceof TupleValue) return ((TupleValue) v).elems; if (v instanceof RecordValue) return ((RecordValue) v).values;
    return new Value[0];
  }

  /**
   * `x \in s`, `a \subseteq b`: TLC goes through a union or through the members of `a` until one of them decides. Which one comes first depends on whether the set has a list yet, and that is only known in the run. So here all of them are looked at, and if one
   * fails, it all does: then the answer is the same in whatever order they come.
   */
  public static boolean member(Value s, Value x) { every(s, x); return s.member(x); }
  public static Value subset(Value a, Value b) { through(a, b); return ((Enumerable) a).isSubsetEq(b); }
  private static final int MANY = 1 << 17;
  private static boolean listed(Value v) { return v instanceof SetEnumValue || v instanceof IntervalValue; }
  private static void through(Value a, Value b) {
    if (!(a instanceof Enumerable) || listed(a) && listed(b)) return; if (listed(a)) { ValueEnumeration n = ((Enumerable) a).elements(); Value y; while ((y = n.nextElement()) != null) if (!member(b, y)) return; return; }
    if (a instanceof SubsetValue && b instanceof SubsetValue && !(a instanceof KSubsetValue || b instanceof KSubsetValue)) { through(((SubsetValue) a).set, ((SubsetValue) b).set); return; }
    int k = 0; ValueEnumeration n = ((Enumerable) a).elements(); Value y; while ((y = n.nextElement()) != null) { if (++k > MANY) throw new tlc2.tool.impl.QuietTool.Stop("a large set"); member(b, y); }
  }
  /** Looks at everything that `s.member(x)` looks at in one order or another. */
  private static void every(Value s, Value x) {
    if (listed(s) || s instanceof SetPredValue) return; // a filter that is not listed does it itself
    if (s instanceof UnionValue && ((UnionValue) s).set instanceof Enumerable) { int k = 0; ValueEnumeration n = ((Enumerable) ((UnionValue) s).set).elements(); Value y; while ((y = n.nextElement()) != null) { if (++k > MANY) throw new tlc2.tool.impl.QuietTool.Stop("a large set"); member(y, x); } }
    else if (s instanceof SetCupValue) { if (!member(((SetCupValue) s).set1, x)) every(((SetCupValue) s).set2, x); }
    else if (s instanceof SetCapValue) { if (member(((SetCapValue) s).set1, x)) every(((SetCapValue) s).set2, x); }
    else if (s instanceof SetDiffValue) { if (member(((SetDiffValue) s).set1, x)) every(((SetDiffValue) s).set2, x); }
    else if (s instanceof SubsetValue && !(s instanceof KSubsetValue)) through(x, ((SubsetValue) s).set);
    else if (s instanceof SetOfFcnsValue && !listed(((SetOfFcnsValue) s).range)) { Value f = x.toFcnRcd(); if (f != null) for (Value y : ((FcnRcdValue) f).values) if (!member(((SetOfFcnsValue) s).range, y)) return; }
    else if (s instanceof SetOfRcdsValue) { Value r = x.toRcd(); Value[] l = ((SetOfRcdsValue) s).values; if (r != null) { r.normalize(); Value[] v = ((RecordValue) r).values; if (v.length == l.length) for (int i = 0; i < l.length; i++) if (!((SetOfRcdsValue) s).names[i].equals(((RecordValue) r).names[i]) || !member(l[i], v[i])) return; } }
    else if (s instanceof SetOfTuplesValue) { Value t = x.toTuple(); Value[] l = ((SetOfTuplesValue) s).sets; if (t != null) { Value[] v = ((TupleValue) t).elems; if (v.length == l.length) for (int i = 0; i < l.length; i++) if (!member(l[i], v[i])) return; } }
  }
  private static boolean there(Value v) { return v != null; }
  private static boolean any(Value[] l) { for (Value v : l) if (in(v)) return true; return false; }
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
