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
  private static boolean more(Value[] a, Value[] b) { if (a.length != b.length) return any(a); for (int i = 0; i < a.length; i++) if (more(a[i], b[i])) return true; return false; }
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
