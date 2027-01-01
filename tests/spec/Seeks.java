import java.util.*;
import tlc2.value.impl.*;

/**
 * Looking for values in a list that nobody has sorted (`tlc2.value.impl.Sought`) beside TLC's own loops, which stand below as they are in TLC: `member`, `\cup`, `\cap`, `\`, `\subseteq` and UNION. Both get the same random values, each its own objects, from `Sorts`. Then all has to be the same: which members come out and in which order, which one of several equal values
 * stays, how often one is there that was written several times, what has been sorted or listed inside of all values, and the error if two can't be compared or there are too many members.
 *
 * `java -cp CLASSES:tla2tools.jar tests/spec/Seeks.java COUNT [SEED [KINDS]]`, with a compiled `Sorts` in the class path. KINDS as there. The last line says how often a table has answered: if that is not a good part, the test fails, because it would say nothing.
 */
public class Seeks {
  static boolean search(Value[] l, Value v) { for (Value x : l) if (x.equals(v)) return true; return false; }
  static Value[] members(Value v) { if (v instanceof IntervalValue) { IntervalValue i = (IntervalValue) v; Value[] l = new Value[Math.max(0, i.high - i.low + 1)]; for (int k = 0; k < l.length; k++) l[k] = IntValue.gen(i.low + k); return l; } return ((SetEnumValue) v).elems.toArray(); }
  /** What TLC's own classes do. `how`: 0 \cup, 1 \cap, 2 \, 3 \subseteq, 4 UNION, 5 x \in S for each x of the second list. */
  static Object tlc(int how, Value a, Value b, Value[] sets) {
    ValueVec r = new ValueVec(); Value[] l = members(a);
    switch (how) {
      case 0: { if (l.length == 0) return b; for (Value x : l) r.addElement(x); ValueEnumeration n = ((Enumerable) b).elements(); Value x; while ((x = n.nextElement()) != null) if (!in(a, x)) r.addElement(x); return r; }
      case 1: for (Value x : l) if (in(b, x)) r.addElement(x); return r;
      case 2: for (Value x : l) if (!in(b, x)) r.addElement(x); return r;
      case 3: { ValueEnumeration n = ((Enumerable) a).elements(); Value x; while ((x = n.nextElement()) != null) if (!in(b, x)) return "no"; return "yes"; }
      case 4: for (Value s : sets) for (Value x : members(s)) if (!search(r.toArray(), x)) r.addElement(x); return r;
      default: { StringBuilder s = new StringBuilder(); for (Value x : l) s.append(in(b, x) ? '1' : '0'); return s.toString(); }
    }
  }
  static boolean in(Value s, Value x) { return s instanceof SetEnumValue && !s.isNormalized() ? search(members(s), x) : ((Enumerable) s).member(x); }
  static Object here(int how, Value a, Value b, Value[] sets) {
    switch (how) {
      case 0: return ((Reducible) a).cup(b); case 1: return ((Reducible) a).cap(b); case 2: return ((Reducible) a).diff(b); case 3: return ((BoolValue) ((Enumerable) a).isSubsetEq(b)).val ? "yes" : "no";
      case 4: return UnionValue.union(new SetEnumValue(sets, false));
      default: { StringBuilder s = new StringBuilder(); for (Value x : members(a)) s.append(((Enumerable) b).member(x) ? '1' : '0'); return s.toString(); }
    }
  }
  static String show(Object o, Value[] all) {
    if (o instanceof String) return (String) o; Value[] l = o instanceof ValueVec ? ((ValueVec) o).toArray() : o instanceof Value ? members((Value) o) : null; StringBuilder s = new StringBuilder();
    for (Value v : l) { String p = "?"; for (int i = 0; i < all.length; i++) if (all[i] == v) { p = "" + i; break; } s.append(p.equals("?") ? "=" + v : p).append(' '); } return s.toString();
  }
  static Value set(Random r, Value[] l, boolean sorted) { SetEnumValue s = new SetEnumValue(l.clone(), false); if (sorted) try { s.normalize(); } catch (RuntimeException e) { } return s; }
  /** The two sides, and all values that are in them, always the same ones for a seed. */
  static Object[] make(long seed, int how) {
    Value[] l = Sorts.list(seed); Random r = new Random((seed * 31 + how) * 0x9E3779B97F4A7C15L); tlc2.TLCGlobals.setBound = r.nextInt(6) == 0 ? 20 + r.nextInt(300) : 1000000; int n = l.length, cut = n == 0 ? 0 : r.nextInt(n + 1);
    // A second list with some of the same values, made again, so that they are equal but other objects.
    Value[] m = r.nextInt(3) > 0 ? Sorts.list(seed) : Sorts.list(seed + 7000000001L); if (r.nextInt(2) == 0 && l.length > 0) { List<Value> d = new ArrayList<>(Arrays.asList(l)); d.addAll(Arrays.asList(Sorts.list(seed))); if (r.nextInt(2) == 0) Collections.shuffle(d, r); l = d.toArray(new Value[0]); n = l.length; }
    Value a = set(r, l, r.nextInt(4) == 0), b = set(r, m, r.nextInt(4) == 0); if (r.nextInt(8) == 0) { int from = r.nextInt(5) - 2; b = new IntervalValue(from, from + r.nextInt(200) - 1); } if (r.nextInt(12) == 0) { int from = r.nextInt(5) - 2; a = new IntervalValue(from, from + r.nextInt(200) - 1); }
    Value[] sets = new Value[1 + r.nextInt(4)]; for (int i = 0; i < sets.length; i++) { int f = r.nextInt(l.length + 1), t = f + r.nextInt(l.length - f + 1); sets[i] = set(r, Arrays.copyOfRange(l, f, t), r.nextInt(3) == 0); }
    List<Value> all = new ArrayList<>(Arrays.asList(l)); all.addAll(Arrays.asList(m)); return new Object[] {a, b, sets, all.toArray(new Value[0])};
  }
  public static void main(String[] a) throws Exception {
    int count = Integer.parseInt(a[0]); long seed = a.length > 1 ? Long.parseLong(a[1]) : 1; Sorts.main(new String[] {"0", "1", a.length > 2 ? a[2] : "0"}); java.lang.reflect.Field f = SetEnumValue.class.getDeclaredField("sought"); f.setAccessible(true);
    int bad = 0, errors = 0, tables = 0, unions = 0; int[] each = new int[6];
    for (int i = 0; i < count; i++) for (int how = 0; how < 6; how++) {
      Object[] x = make(seed + i, how), y = make(seed + i, how); String p, q;
      try { p = show(tlc(how, (Value) x[0], (Value) x[1], (Value[]) x[2]), (Value[]) x[3]); } catch (RuntimeException e) { p = "" + e.getMessage(); errors++; }
      try { q = show(here(how, (Value) y[0], (Value) y[1], (Value[]) y[2]), (Value[]) y[3]); } catch (RuntimeException e) { q = "" + e.getMessage(); }
      StringBuilder s = new StringBuilder(p), t = new StringBuilder(q); for (Value v : (Value[]) x[3]) s.append('\n').append(Sorts.look(v)); for (Value v : (Value[]) y[3]) t.append('\n').append(Sorts.look(v));
      for (int k = 0; k < 2; k++) if (y[k] instanceof SetEnumValue) { Object o = f.get(y[k]); if (o != null) { java.lang.reflect.Field g = o.getClass().getDeclaredField("table"); g.setAccessible(true); if (g.get(o) != null) { tables++; each[how]++; } } }
      if (how == 4) { long n = 0; for (Value v : (Value[]) x[2]) n += members(v).length; if (n >= 100) unions++; }
      if (!s.toString().equals(t.toString()) && bad++ < 5) { String[] u = s.toString().split("\n"), w = t.toString().split("\n"); int j = 0; while (j < u.length && j < w.length && u[j].equals(w[j])) j++; System.out.println("values " + (seed + i) + ", way " + how + ", line " + j + "\n    " + (j < w.length ? w[j] : "(end)") + "\n  and not\n    " + (j < u.length ? u[j] : "(end)")); }
    }
    System.out.println(count * 6L + " cases, " + bad + " different; " + errors + " with an error, " + tables + " with a table " + Arrays.toString(each) + ", " + unions + " long unions"); if (bad > 0 || !(a.length > 2 && a[2].equals("1")) && tables < count / 20) System.exit(1); // about one of 14 values gets a table: fewer, and this says nothing about it
  }
}
