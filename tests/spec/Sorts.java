import java.util.*;
import tlc2.value.impl.*;
import util.UniqueString;

/**
 * Sorting the members of a set (`tlc2.value.impl.Sorting`) beside TLC's own way to do it, which stands below as it is in TLC. Both get the same random values, each its own objects, and then all has to be the same: which members are left and in which order, which one of several equal ones stays,
 * what has been sorted or listed inside of them, how TLC goes through them afterwards, and the error if two can't be compared or one has too many members. For that, some lists have a lower limit than TLC's million.
 *
 * `java -cp CLASSES:tla2tools.jar tests/spec/Sorts.java COUNT [SEED [KINDS]]`. KINDS is 1 to have model values with a type and functions over model values, too: then there can be three values of which only two pairs can be compared, and `Sorting` leaves everything to TLC. Without them it has to
 * have done a good part of the lists itself, or the test fails: it would say nothing.
 */
public class Sorts {
  static Random r; static boolean kinds; static ModelValue[] models;
  static int n(int k) { return r.nextInt(k); }
  /** A kind of values, so that most of a list can be compared: 0 number, 1 string, 2 boolean, 3 model value, 4 set, 5 tuple, 6 record, 7 function, 8 set of functions, 9 number or model value. */
  static final class Kind { int k; Kind[] in; int size; }
  static Kind kind(int deep) {
    Kind k = new Kind(); k.k = deep == 0 ? new int[] {0, 0, 1, 2, 3, 9}[n(6)] : n(10); if (k.k == 9 && deep > 0) k.k = 4; k.size = n(4); int parts = k.k == 4 ? 1 : k.k == 5 || k.k == 6 ? k.size : k.k == 7 || k.k == 8 ? 2 : 0;
    k.in = new Kind[parts]; for (int i = 0; i < parts; i++) k.in[i] = kind(deep - 1 - (k.k == 8 ? 1 : 0) < 0 ? 0 : deep - 1); return k;
  }
  /** Whether there can be a model value among these: a function on such arguments switches `Sorting` off for good. */
  static boolean model(Kind k) { return !kinds && (k.k == 3 || k.k == 9); }
  static Value[] some(Kind k, int c) { Value[] l = new Value[c]; for (int i = 0; i < c; i++) l[i] = value(k); return l; }
  /** Arguments of a function that TLC takes: no two are equal. */
  static Value[] apart(Value[] l) { List<Value> o = new ArrayList<>(); for (Value v : l) { boolean there = false; for (Value w : o) try { there |= w.equals(v); } catch (RuntimeException e) { there = true; } if (!there) o.add(v); } return o.toArray(new Value[0]); }
  /** Without model values, unless they are wanted. */
  static Value[] numbers(Value[] d) { if (!kinds) for (Value v : d) if (v instanceof ModelValue) return new Value[0]; return d; }
  static Value value(Kind k) {
    if (n(400) == 0) k = kind(1);
    switch (k.k) {
      case 0: return IntValue.gen(n(5) - 1); case 1: return new StringValue("abcd".substring(n(4)).substring(0, 1)); case 2: return n(2) == 0 ? BoolValue.ValFalse : BoolValue.ValTrue; case 3: return models[n(kinds ? models.length : 3)]; case 9: return n(3) == 0 ? models[n(kinds ? models.length : 2)] : IntValue.gen(n(4));
      case 4: if (k.in[0].k == 0 && n(3) == 0) { int a = n(4) - 1; return new IntervalValue(a, a + n(4) - 1); } { SetEnumValue s = new SetEnumValue(some(k.in[0], n(4)), false); if (n(2) == 0) try { s.normalize(); } catch (RuntimeException e) { } return s; }
      case 5: { Value[] l = new Value[k.size]; for (int i = 0; i < l.length; i++) l[i] = value(k.in[i]); if (n(4) == 0) return new FcnRcdValue(new IntervalValue(1, l.length), l); return new TupleValue(l); }
      case 6: { String[] f = {"b", "a", "d", "c"}; if (k.size == 0) return new TupleValue(new Value[0]); UniqueString[] u = new UniqueString[k.size]; Value[] l = new Value[k.size]; for (int i = 0; i < l.length; i++) { u[i] = UniqueString.uniqueStringOf(f[i]); l[i] = value(k.in[i]); } RecordValue v = new RecordValue(u, l, false); if (n(2) == 0) v.normalize(); return v; }
      case 7: { if (model(k.in[0])) k.in[0].k = 0; if (k.in[0].k == 0 && n(2) == 0) { int a = n(3); Value[] l = some(k.in[1], n(4)); return new FcnRcdValue(new IntervalValue(a, a + l.length - 1), l); } Value[] d = apart(some(k.in[0], n(4))); d = numbers(d); FcnRcdValue f = new FcnRcdValue(d, some(k.in[1], d.length), false); if (n(2) == 0) try { f.normalize(); } catch (RuntimeException e) { } return f; }
      default: { if (model(k.in[0])) k.in[0].k = 0; int c = n(5); Value d = n(2) == 0 ? new IntervalValue(1, c) : new SetEnumValue(numbers(apart(some(k.in[0], c))), false); SetEnumValue s = new SetEnumValue(apart(some(k.in[1], n(4))), false); if (n(4) > 0) try { d.normalize(); s.normalize(); } catch (RuntimeException e) { } return new SetOfFcnsValue(d, n(8) == 0 ? new SetCupValue(s, s) : s); }
    }
  }
  /** `ValueVec.sort(true)` of TLC. Answers with how many are left. */
  static int tlc(Value[] l) {
    int newCount = l.length == 0 ? 0 : 1;
    for (int i = 1; i < l.length; i++) {
      Value elem = l[i]; int cmp = 0, idx = 0, low = 0, high = newCount;
      while (low < high) { idx = low + ((high - low) >> 1); cmp = elem.compareTo(l[idx]); if (cmp == 0) break; if (cmp < 0) high = idx; else low = idx + 1; }
      if (cmp != 0) { idx = cmp < 0 ? idx : idx + 1; for (int j = newCount; j > idx; j--) l[j] = l[j - 1]; l[idx] = elem; newCount++; }
    }
    return newCount;
  }
  /** All that can be seen of a value: how it is written, what is sorted in it, and how TLC goes through it. A set of functions with sorted parts counts as listed, since that shows nowhere. */
  static String look(Value v) {
    StringBuilder s = new StringBuilder(v.getClass().getSimpleName()).append(v.isNormalized() ? "" : " not sorted"); boolean clear = v instanceof SetOfFcnsValue && sorted(((SetOfFcnsValue) v).domain) && sorted(((SetOfFcnsValue) v).range);
    if (!clear && Filled.itself(v)) s.append(" listed"); Value[] in = v instanceof SetEnumValue ? ((SetEnumValue) v).elems.toArray() : v instanceof FcnRcdValue ? ((FcnRcdValue) v).values : Filled.parts(v); s.append('('); for (Value x : in) s.append(look(x)).append(' '); s.append(')');
    if (v instanceof FcnRcdValue && ((FcnRcdValue) v).domain != null) for (Value x : ((FcnRcdValue) v).domain) s.append(look(x)); if (v instanceof IntValue || v instanceof StringValue || v instanceof BoolValue || v instanceof ModelValue || v instanceof IntervalValue) s.append(v); if (v instanceof RecordValue) s.append(Arrays.toString(((RecordValue) v).names));
    if (v instanceof SetOfFcnsValue && clear) { ValueEnumeration m = ((SetOfFcnsValue) v).elements(); Value x; int k = 0; while (k++ < 50 && (x = m.nextElement()) != null) s.append(look(x)).append(';'); }
    return s.toString();
  }
  static boolean sorted(Value v) { if (!v.isNormalized() || !(v instanceof SetEnumValue || v instanceof IntervalValue)) return false; if (v instanceof SetEnumValue) for (Value x : ((SetEnumValue) v).elems.toArray()) if (!all(x)) return false; return true; }
  static boolean all(Value v) { if (!v.isNormalized()) return false; for (Value x : v instanceof SetEnumValue ? ((SetEnumValue) v).elems.toArray() : v instanceof FcnRcdValue ? ((FcnRcdValue) v).values : Filled.parts(v)) if (!all(x)) return false; if (v instanceof FcnRcdValue && ((FcnRcdValue) v).domain != null) for (Value x : ((FcnRcdValue) v).domain) if (!all(x)) return false; return true; }
  static Value[] list(long seed) {
    r = new Random(seed); Kind k = kind(n(4)); int c = n(5) == 0 ? n(300) : n(40), order = n(3); if (kinds && n(6) == 0) k.k = 9; if (n(8) == 0) { k.k = 8; k.in = new Kind[] {kind(0), kind(n(2))}; c = 2 + n(4); } tlc2.TLCGlobals.setBound = n(4) == 0 ? 12 + n(12) : 1000000; Value[] l = some(k, c); if (order == 0) return l;
    try { Value[] m = l.clone(); int q = tlc(m); m = Arrays.copyOf(m, q); if (order == 1 || q < 3) return m; for (int i = 0; i < 1 + n(3); i++) { int a = n(q), b = n(q); Value t = m[a]; m[a] = m[b]; m[b] = t; } return m; } catch (RuntimeException e) { return l; }
  }
  static String place(Value[] all, Value v) { for (int i = 0; i < all.length; i++) if (all[i] == v) return "" + i; return "?"; }
  public static void main(String[] a) throws Exception {
    java.lang.reflect.Method own = Class.forName("tlc2.value.impl.Sorting").getDeclaredMethod("sort", Value[].class, int.class); own.setAccessible(true); int done = 0, moved = 0, sets = 0;
    int count = Integer.parseInt(a[0]); long seed = a.length > 1 ? Long.parseLong(a[1]) : 1; kinds = a.length > 2 && a[2].equals("1"); ModelValue.init(); List<ModelValue> l = new ArrayList<>(); for (String s : new String[] {"A_x", "m1", "B_x", "m2", "A_y", "m3"}) /* every way of sorting compares neighbours: only if one without a type stands between A_x and B_x, it depends on the way whether these are compared */ if (kinds || s.startsWith("m")) l.add((ModelValue) ModelValue.make(s)); models = l.toArray(new ModelValue[0]); ModelValue.setValues();
    int bad = 0, errors = 0, less = 0, ordered = 0;
    for (int i = 0; i < count; i++) {
      Value[] x = list(seed + i), y = list(seed + i), x0 = x.clone(), y0 = y.clone(); String p, q; int k = 0; boolean in = false;
      try { k = tlc(x); StringBuilder s = new StringBuilder(); for (int j = 0; j < k; j++) s.append(place(x0, x[j])).append(' '); p = s.toString(); in = k == x.length; for (int j = 0; j < k; j++) in &= x[j] == x0[j]; } catch (RuntimeException e) { p = "" + e.getMessage(); k = -1; }
      if (x.length > 1) { Value[] z = list(seed + i), z0 = z.clone(); if ((int) own.invoke(null, z, z.length) > 0) { done++; if (z[0] instanceof SetOfFcnsValue) sets++; for (int j = 0; j < z.length; j++) if (z[j] != z0[j]) { moved++; break; } } }
      try { ValueVec v = new ValueVec(y).sort(true); StringBuilder s = new StringBuilder(); for (int j = 0; j < v.size(); j++) s.append(place(y0, v.elementAt(j))).append(' '); q = s.toString(); } catch (RuntimeException e) { q = "" + e.getMessage(); }
      StringBuilder s = new StringBuilder(p), t = new StringBuilder(q); for (int j = 0; j < x0.length; j++) { s.append('\n').append(look(x0[j])); t.append('\n').append(look(y0[j])); }
      if (k < 0) errors++; else if (k < x.length) less++; else if (in) ordered++; if (!s.toString().equals(t.toString())) { if (bad++ < 5) { String[] u = s.toString().split("\n"), w = t.toString().split("\n"); int j = 0; while (j < u.length && j < w.length && u[j].equals(w[j])) j++; System.out.println("list " + (seed + i) + " with " + x.length + " values, line " + j + ":\n  TLC  " + (j < u.length ? u[j] : "-") + "\n  here " + (j < w.length ? w[j] : "-")); } }
    }
    System.out.println(count + " lists, " + bad + " different; " + errors + " with values that can't be compared, " + less + " with equal ones, " + ordered + " in order already; " + done + " by Sorting, " + moved + " of them not in order, " + sets + " of sets of functions"); if (bad > 0 || !kinds && done < count / 5) System.exit(1);
  }
}
