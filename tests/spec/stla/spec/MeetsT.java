package stla.spec;

import java.util.*;
import tlc2.value.impl.*;
import util.UniqueString;

/**
 * MeetsT SEED COUNT: the rule {@link Engine#meets} against TLC, on random sets that TLC does not list by itself, and random values. If the rule says that a value can be compared with whatever may be in the set, TLC has to do that
 * with each member, in both orders, and has to find the same answer to "is it a member" in the set as it was written and in the list of its members. That the rule says no where TLC could do it is no mistake, but it is counted.
 */
public final class MeetsT {
  private static Random r; private static ModelValue[] models;
  private static Value atom(int k) {
    switch (k % 5) {
      case 0: case 4: return IntValue.gen(r.nextInt(4)); case 1: return new StringValue(UniqueString.of("" + (char) ('a' + r.nextInt(3)))); case 2: return r.nextBoolean() ? BoolValue.ValTrue : BoolValue.ValFalse;
      default: { int g = group; return models[g == 0 ? r.nextInt(2) : g == 1 ? r.nextInt(4) : r.nextInt(3) == 0 ? 4 : r.nextInt(2)]; }
    }
  }
  /** Which model values come: without a type; these and `A_0`, `A_1`; these and `B_0`. */ private static int group;
  /** Mostly of one kind, so that TLC can put them in order. */
  private static Value atoms(int k) { group = r.nextInt(3); return atoms1(k); }
  private static Value atoms1(int k) {
    if (k % 5 == 4 && r.nextInt(2) == 0) { int low = r.nextInt(3); return new IntervalValue(low, low + r.nextInt(3) - 1); } int n = r.nextInt(4); TreeSet<Value> m = new TreeSet<>(); for (int i = 0; i < n; i++) m.add(atom(k)); if (r.nextInt(6) == 0) m.add(models[0]);
    return new SetEnumValue(m.toArray(new Value[0]), true);
  }
  /** A set of the kind `k`, which says at each level what comes next. */
  private static Value set(int k, int d) {
    if (d <= 0) return atoms(k); int next = k / 8;
    switch (k % 8) {
      case 0: return atoms(next); case 1: { Value in = set(next, d - 1); return new SubsetValue(few(in, 6) ? in : atoms(next)); } case 2: return new SetOfFcnsValue(atoms(r.nextInt(3) == 0 ? 4 : next / 8), set(next, d - 1));
      case 3: { int n = 1 + r.nextInt(2), from = r.nextInt(2); UniqueString[] names = new UniqueString[n]; Value[] v = new Value[n]; for (int i = 0; i < n; i++) { names[i] = UniqueString.of("f" + (from + i)); v[i] = set(next, d - 1); } return new SetOfRcdsValue(names, v, true); }
      case 4: { Value[] v = new Value[1 + r.nextInt(2)]; for (int i = 0; i < v.length; i++) v[i] = set(next, d - 1); return new SetOfTuplesValue(v); }
      case 5: return new SetCupValue(set(next, d - 1), set(r.nextInt(4) == 0 ? k / 3 : next, d - 1)); case 6: return new SetCapValue(set(next, d - 1), set(next, d - 1)); default: return new SetDiffValue(set(next, d - 1), set(next, d - 1));
    }
  }
  /** A value like the members of a set of that kind, sometimes with another domain, or of another length, or with a part of another kind. */
  private static Value like(int k, int d) { if (r.nextInt(3) == 0) group = r.nextInt(3);
    if (r.nextInt(20) == 0) k = r.nextInt(8 * 8 * 8 * 8); if (r.nextInt(30) == 0) return models[0]; if (d <= 0) return atom(k); int next = k / 8;
    switch (k % 8) {
      case 0: return atom(next); case 1: { int n = r.nextInt(3); List<Value> l = new ArrayList<>(); if (d == 1 && next % 5 == 4 && r.nextInt(3) == 0) return new IntervalValue(0, r.nextInt(3)); for (int i = 0; i < n; i++) l.add(like(next, d - 1)); return new SetEnumValue(l.toArray(new Value[0]), false); }
      case 2: {
        Value a = atoms(r.nextInt(3) == 0 ? 4 : next / 8); if (a instanceof IntervalValue) { Value[] v = new Value[((IntervalValue) a).size()]; for (int i = 0; i < v.length; i++) v[i] = like(next, d - 1); return r.nextBoolean() && ((IntervalValue) a).low == 1 ? new TupleValue(v) : new FcnRcdValue((IntervalValue) a, v); }
        Value[] x = ((SetEnumValue) a).elems.toArray(), v = new Value[x.length]; for (int i = 0; i < v.length; i++) v[i] = like(next, d - 1); return new FcnRcdValue(x, v, true);
      }
      case 3: { int n = 1 + r.nextInt(2), from = r.nextInt(2); UniqueString[] names = new UniqueString[n]; Value[] v = new Value[n]; for (int i = 0; i < n; i++) { names[i] = UniqueString.of("f" + (from + i)); v[i] = like(next, d - 1); } return new RecordValue(names, v, true); }
      case 4: { Value[] v = new Value[1 + r.nextInt(2)]; for (int i = 0; i < v.length; i++) v[i] = like(next, d - 1); return new TupleValue(v); }
      default: return like(next, d - 1);
    }
  }
  /** Whether a set has at most so many members. A new object is asked, so nothing is filled into this one. */
  private static boolean few(Value s, int most) { try { int n = 0; ValueEnumeration e = ((Enumerable) Compiler.fresh(s)).elements(); while (e.nextElement() != null) if (++n > most) return false; return true; } catch (RuntimeException e) { return false; } }
  /** The list that TLC makes of a set. It is sorted before TLC keeps it: if two members can't be compared, there is never one, and this is null. The same if it has too many members. */
  private static SetEnumValue list(Value s) { if (!few(s, 600)) return null; try { SetEnumValue l = (SetEnumValue) Compiler.fresh(s).toSetEnum(); if (l != null) l.normalize(); return l; } catch (RuntimeException e) { return null; } }
  private static String show(Value v) { try { return v.toUnquotedString(); } catch (RuntimeException e) { return v.getClass().getSimpleName(); } }
  public static void main(String[] a) throws Exception {
    long seed = Long.parseLong(a[0]); int count = Integer.parseInt(a[1]); long yes = 0, no = 0, careful = 0, none = 0, compared = 0, in = 0, bad = 0; ModelValue.init(); String[] names = {"m0", "m1", "A_0", "A_1", "B_0"}; models = new ModelValue[names.length]; for (int i = 0; i < models.length; i++) models[i] = (ModelValue) ModelValue.make(names[i]);
    for (int c = 0; c < count; c++) {
      r = new Random(seed * 1000003 + c); r.nextInt(); int k = r.nextInt(8 * 8 * 8 * 8), d = 1 + r.nextInt(3); Value s = set(k, d), x; try { x = like(k, d); x.deepNormalize(); } catch (RuntimeException e) { continue; }
      boolean said = Engine.meets(s, x); SetEnumValue l = list(s); if (l == null) { none++; continue; } String wrong = null;
      try { for (int i = 0; i < l.elems.size(); i++) { Value y = l.elems.elementAt(i); compared++; x.compareTo(y); y.compareTo(x); if (x.equals(y) != y.equals(x)) wrong = "not both ways"; } } catch (RuntimeException e) { wrong = "" + e.getMessage(); }
      if (said && wrong == null) { Boolean m = null; try { m = s.member(x); } catch (RuntimeException e) { } if (m != null) { boolean n = l.member(x); if (m) in++; if (m != n) wrong = "a member " + m + " as it was written, and " + n + " in the list"; } }
      if (said) yes++; else no++; if (!said && wrong == null) careful++; if (said && wrong != null && bad++ < 5) System.out.println("DIFFERENT " + seed + " " + c + ": " + show(x) + " and " + show(s) + ": " + wrong.replace('\n', ' '));
    }
    System.out.println(count + " pairs: " + yes + " times yes, " + in + " of them members, " + no + " times no, " + careful + " of these where TLC could do it, " + none + " without a list, " + compared + " times compared by TLC, " + bad + " different"); if (bad > 0) System.exit(1);
  }
}
