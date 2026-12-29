import java.util.*;
import tlc2.value.impl.*;
import util.UniqueString;

/**
 * `java -cp CLASSES:JAR tests/spec/Copies.java SEED COUNT`: random values with parts that nobody has sorted yet, and with the same object in several places. Whoever gets one from `Plan` has to get it part for part as it was: the order, the marks, and where one object stands twice. What TLC does with the first one,
 * and what others do with theirs, must not change the next one: they are sorted, compared, printed and changed by EXCEPT in between, as a whole or in some part. The values are only looked at here, because TLC's own text of a set sorts it.
 */
public class Copies {
  private final Random r; private final List<Value> made = new ArrayList<>(); private Copies(long seed) { r = new Random(seed); }
  private Value[] list(int n, int d) { Value[] l = new Value[n]; int k = r.nextInt(4); for (int i = 0; i < n; i++) l[i] = k == 0 ? value(d) : k == 1 ? new SetEnumValue(some(r.nextInt(4)), false) : k == 2 ? new TupleValue(new Value[] {IntValue.gen(r.nextInt(5)), new SetEnumValue(some(2), false)}) : IntValue.gen(r.nextInt(9)); return l; }
  private Value[] some(int n) { List<Value> a = new ArrayList<>(); for (int i = 0; i < 5; i++) a.add(IntValue.gen(i)); Collections.shuffle(a, r); return a.subList(0, n).toArray(new Value[0]); }
  private Value value(int d) {
    if (!made.isEmpty() && r.nextInt(5) == 0) return made.get(r.nextInt(made.size())); int k = d == 0 ? r.nextInt(3) : r.nextInt(10); Value v;
    if (k == 0) return IntValue.gen(r.nextInt(9) - 2); if (k == 1) return new StringValue(r.nextInt(12) == 0 ? "\u0142" + r.nextInt(3) : "s" + r.nextInt(9)); if (k == 2) return r.nextBoolean() ? BoolValue.ValTrue : new IntervalValue(r.nextInt(3), r.nextInt(5));
    int n = r.nextInt(4);
    if (k < 5) { Value[] l = new Value[n]; for (int i = 0; i < n; i++) l[i] = value(d - 1); v = new TupleValue(l); }
    else if (k < 7) { Value[] l = new Value[n]; for (int i = 0; i < n; i++) l[i] = value(d - 1); List<String> all = new ArrayList<>(List.of("ga", "gb", "gc", "gd", "ge")); Collections.shuffle(all, r); UniqueString[] s = new UniqueString[n]; for (int i = 0; i < n; i++) s[i] = UniqueString.uniqueStringOf(all.get(i)); v = new RecordValue(s, l, false); }
    else if (k < 9) v = new SetEnumValue(list(n, d - 1), false);
    else { Value[] l = new Value[n]; for (int i = 0; i < n; i++) l[i] = value(d - 1); v = r.nextBoolean() && n > 0 ? new FcnRcdValue(new IntervalValue(1, n), l) : new FcnRcdValue(list(n, d - 1), l, false); }
    int s = r.nextInt(6); try { if (s == 0) v.deepNormalize(); else if (s < 3) v.normalize(); } catch (RuntimeException e) { } made.add(v); return v;
  }
  /** What can be done with a value that is one's own, or with a part of it. */
  private void use(Value v) {
    while (r.nextInt(3) == 0) { Value[] l = parts(v); if (l == null || l.length == 0) break; v = l[r.nextInt(l.length)]; }
    try { switch (r.nextInt(6)) { case 0: v.deepNormalize(); break; case 1: v.toString(); break; case 2: v.fingerPrint(0L); break; case 3: v.equals(v); break; case 4: v.takeExcept(new ValueExcept(new Value[] {v instanceof RecordValue ? new StringValue("ga") : IntValue.gen(1)}, IntValue.gen(7))); break; default: v.normalize(); } } catch (RuntimeException e) { }
  }
  private static Value[] parts(Value v) { return v instanceof TupleValue ? ((TupleValue) v).elems : v instanceof RecordValue ? ((RecordValue) v).values : v instanceof SetEnumValue ? ((SetEnumValue) v).elems.toArray() : v instanceof FcnRcdValue ? ((FcnRcdValue) v).values : null; }

  /** A value as it stands, with its marks, and with a number instead of an object that was there before. */
  private static String say(Value v) { StringBuilder s = new StringBuilder(); say(v, s, new IdentityHashMap<>()); return s.toString(); }
  private static void say(Value v, StringBuilder s, Map<Value, Integer> had) {
    Value[] l = parts(v); if (l == null) { s.append(v); return; } Integer k = had.get(v); if (k != null) { s.append('#').append(k); return; } had.put(v, had.size()); s.append(v.isNormalized() ? "!" : "?");
    if (v instanceof TupleValue) { s.append("<<"); for (Value x : l) { say(x, s, had); s.append(", "); } s.append(">>"); } else if (v instanceof SetEnumValue) { s.append("{"); for (Value x : l) { say(x, s, had); s.append(", "); } s.append("}"); }
    else if (v instanceof RecordValue) { s.append("["); for (int i = 0; i < l.length; i++) { s.append(((RecordValue) v).names[i]).append(" |-> "); say(l[i], s, had); s.append(", "); } s.append("]"); }
    else { FcnRcdValue f = (FcnRcdValue) v; s.append("("); if (f.intv != null) s.append(f.intv).append(": "); for (int i = 0; i < l.length; i++) { if (f.domain != null) { say(f.domain[i], s, had); s.append(" :> "); } say(l[i], s, had); s.append(" @@ "); } s.append(")"); }
  }

  public static void main(String[] a) {
    long seed = Long.parseLong(a[0]); int n = Integer.parseInt(a[1]), bad = 0, whole = 0, parts = 0, unsorted = 0, twice = 0, domains = 0; Map<String, Integer> why = new TreeMap<>();
    for (int i = 0; i < n; i++) {
      Copies t = new Copies(seed + i); Value v = t.value(4); String text = say(v), no = null, now; if (text.contains("?{")) unsorted++; if (text.contains("#")) twice++; if (text.matches("(?s).*\\?\\{[^:]*\\} :> .*")) domains++;
      Plan g = Plan.of(v, 20000); if (g == null) { bad++; why.merge("not kept", 1, Integer::sum); continue; } if (!say(v).equals(text)) no = "it was changed when it was kept"; Value x = g.make(), y = g.make(); if (x == y) whole++; else parts++;
      if (!(now = say(x)).equals(text) || !(now = say(y)).equals(text)) no = "it is another value"; for (int k = 0; k < 9 && no == null; k++) { t.use(k % 3 == 0 ? v : k % 3 == 1 ? x : y); if (!(now = say(g.make())).equals(text)) no = "somebody has changed it for the others"; }
      if (no != null) { bad++; if (why.merge(no, 1, Integer::sum) == 1) System.out.println(no + ", seed " + (seed + i) + ": " + text + " and then " + now); }
    }
    Value deep = IntValue.gen(1), set = new SetEnumValue(new Value[] {IntValue.gen(2), IntValue.gen(1)}, false); for (int i = 0; i < 200000; i++) deep = new TupleValue(new Value[] {deep}); if (Plan.of(deep, 20000) != null) { bad++; why.merge("a very deep value was kept", 1, Integer::sum); }
    Value[] many = new Value[30000]; for (int i = 0; i < many.length; i++) many[i] = new SetEnumValue(new Value[] {IntValue.gen(i + 1), IntValue.gen(0)}, false); if (Plan.of(new TupleValue(many), 20000) != null) { bad++; why.merge("too many parts were kept", 1, Integer::sum); }
    if (Plan.of(new TupleValue(new Value[] {new SubsetValue(set)}), 20000) != null) { bad++; why.merge("a set without a list was kept", 1, Integer::sum); }
    System.out.println(n + " values, " + whole + " that never change, " + parts + " made again each time; " + unsorted + " with a set that is not sorted, " + twice + " with an object in two places, " + domains + " with such a set in a domain; " + bad + " wrong " + why); System.exit(bad == 0 && parts > 0 && whole > 0 && unsorted > 0 && twice > 0 && domains > 0 ? 0 : 1);
  }
}
