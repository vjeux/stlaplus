package stla.spec;

import java.util.*;
import tlc2.value.impl.*;
import util.UniqueString;

/**
 * CommonT SEED COUNT: whether TLC can compare values, as {@link Questions#same} says, which looks at each value once, against the rule for two values that it stands for: `alike` below, which looks at all pairs, and at all pairs of what is in them.
 * The lists are small, since that rule takes time that grows with each level of sets in sets. What is said to be fine is also compared by TLC itself, in both orders.
 */
public final class CommonT {
  private static Random r; private static ModelValue[] models;
  private static int sort(Value v) { return v instanceof SetEnumValue || v instanceof IntervalValue ? 1 : v instanceof TupleValue || v instanceof RecordValue || v instanceof FcnRcdValue ? 2 : 0; }
  private static int steps; private static final class Long_ extends RuntimeException { Long_() { super("too long", null, false, false); } }
  private static boolean alike(Value a, Value b, boolean strict) {
    if (--steps < 0) throw new Long_();
    if (a instanceof ModelValue || b instanceof ModelValue) return !strict || a instanceof ModelValue && b instanceof ModelValue;
    if (a instanceof IntValue) return b instanceof IntValue; if (a instanceof StringValue) return b instanceof StringValue; if (a instanceof BoolValue) return b instanceof BoolValue;
    int s = sort(a); if (s == 0 || s != sort(b)) return false;
    // TLC compares two functions, tuples and records of different size by their size alone, whatever is in them: `<<>>` and `[a |-> 3]`, `(FALSE :> 2)` and `<<1, 2>>`. With a list of model values (`strict`) the code asks for more than TLC does, because there its members have to have one kind.
    if (!strict && s == 2 && size(a) != size(b)) return true;
    if (s == 1) { if (a instanceof IntervalValue && b instanceof IntervalValue) return true; if (Shape.long_(a) || Shape.long_(b)) return false; return all(members(a), members(b), strict); }
    if (a instanceof RecordValue && b instanceof RecordValue) { RecordValue x = (RecordValue) a, y = (RecordValue) b; for (int i = 0; i < x.names.length; i++) for (int j = 0; j < y.names.length; j++) if (x.names[i].equals(y.names[j]) && !alike(x.values[i], y.values[j], strict)) return false; return true; }
    if (a instanceof RecordValue || b instanceof RecordValue) return false;
    if (a instanceof TupleValue && b instanceof TupleValue) { Value[] x = values(a), y = values(b); for (int i = 0; i < x.length && i < y.length; i++) if (!alike(x[i], y[i], strict)) return false; return true; }
    if (!all(values(a), values(b), strict)) return false; Value[] d = arguments(a), e = arguments(b); return d == null && e == null || (d == null ? numbers(e) : e == null ? numbers(d) : all(d, e, strict));
  }
  private static int size(Value v) { return v instanceof RecordValue ? ((RecordValue) v).values.length : values(v).length; }
  private static boolean numbers(Value[] l) { for (Value v : l) if (!(v instanceof IntValue)) return false; return true; }
  private static Value[] members(Value v) { return v instanceof SetEnumValue ? ((SetEnumValue) v).elems.toArray() : ((IntervalValue) v).low > ((IntervalValue) v).high ? new Value[0] : new Value[] {IntValue.gen(((IntervalValue) v).low)}; }
  private static Value[] values(Value v) { return v instanceof TupleValue ? ((TupleValue) v).elems : ((FcnRcdValue) v).values; }
  private static Value[] arguments(Value v) { return v instanceof FcnRcdValue ? ((FcnRcdValue) v).domain : null; }
  private static boolean all(Value[] x, Value[] y, boolean strict) { Value[] l = Arrays.copyOf(x, x.length + y.length); System.arraycopy(y, 0, l, x.length, y.length); return same(l, strict); }
  private static boolean same(Value[] l, boolean strict) { for (int i = 0; i < l.length; i++) for (int j = 0; j <= i; j++) if (!alike(l[i], l[j], strict)) return false; return true; }

  /** What a list is made of, so that most of its values are of one kind: else nearly nothing could be compared. */
  private static Value value(int kind, int d) {
    if (r.nextInt(25) == 0) kind = r.nextInt(9);
    switch (d <= 0 ? kind % 4 : kind % 9) {
      case 0: return IntValue.gen(r.nextInt(4)); case 1: return new StringValue(UniqueString.of("" + (char) ('a' + r.nextInt(3)))); case 2: return r.nextBoolean() ? BoolValue.ValTrue : BoolValue.ValFalse; case 3: return models[r.nextInt(models.length)];
      case 4: { if (r.nextInt(4) == 0) return new IntervalValue(r.nextInt(3), r.nextInt(12) == 0 ? 1 << 30 : r.nextInt(5)); return new SetEnumValue(list(r.nextInt(4), kind / 9, d - 1), false); }
      case 5: return new TupleValue(list(r.nextInt(4), kind / 9, d - 1));
      case 6: { int n = 1 + r.nextInt(3); if (r.nextInt(3) == 0) { int low = r.nextInt(3); return new FcnRcdValue(new IntervalValue(low, low + n - 1), list(n, kind / 9, d - 1)); } int k = r.nextInt(4); Value[] a = new Value[n]; int m = 0; for (int i = 0; i < n; i++) { Value x = value(r.nextInt(12) == 0 ? 0 : k, 0); boolean there = false; for (int j = 0; j < m; j++) there |= x.getClass() == a[j].getClass() && x.equals(a[j]); if (!there) a[m++] = x; } // TLC has each argument once
        return new FcnRcdValue(Arrays.copyOf(a, m), list(m, kind / 9, d - 1), false); }
      case 7: { int n = 1 + r.nextInt(3); UniqueString[] names = new UniqueString[n]; int from = r.nextInt(3); for (int i = 0; i < n; i++) names[i] = UniqueString.of("f" + (from + i)); return new RecordValue(names, list(n, kind / 9, d - 1), false); }
      default: return new SetEnumValue(new Value[0], true);
    }
  }
  private static Value[] list(int n, int kind, int d) { Value[] l = new Value[n]; for (int i = 0; i < n; i++) l[i] = value(kind, d); return l; }
  /** TLC sorts what it prints, and fails if it can't. */
  private static String show(Value... l) { StringBuilder b = new StringBuilder(); for (Value v : l) { if (b.length() > 0) b.append(" ; "); try { b.append(v.toUnquotedString()); } catch (Throwable e) { b.append(v instanceof SetEnumValue ? "{" + show(((SetEnumValue) v).elems.toArray()) + "}" : v instanceof TupleValue ? "<<" + show(((TupleValue) v).elems) + ">>" : v.getClass().getSimpleName()); } } return b.toString(); }
  public static void main(String[] a) throws Exception {
    long seed = Long.parseLong(a[0]); int count = Integer.parseInt(a[1]); long yes = 0, no = 0, compared = 0, bad = 0, late = 0; models = new ModelValue[3]; ModelValue.init(); for (int i = 0; i < 3; i++) models[i] = (ModelValue) ModelValue.make("m" + i); ModelValue.setValues();
    for (int k = 0; k < count; k++) {
      r = new Random(seed * 1000003 + k); r.nextInt(); Value[] l = list(1 + r.nextInt(5), r.nextInt(9 * 9 * 9), 1 + r.nextInt(3));
      for (int s = 0; s < 2; s++) { steps = 200000; boolean x; try { x = same(l, s == 1); } catch (Long_ e) { late++; continue; } boolean y = s == 1 ? Questions.same(l) : Questions.near(l); if (x) yes++; else no++; if (x != y && bad++ < 5) System.out.println("DIFFERENT " + k + ": " + show(l) + " strict " + (s == 1) + ": " + x + " and " + y); }
      boolean wide = false; for (Value x : l) wide |= Shape.long_(x); // TLC would list these
      if (!wide && Questions.near(l)) for (Value x : l) for (Value y : l) { compared++; try { x.compareTo(y); if (x.equals(y) != y.equals(x)) throw new RuntimeException("not both ways"); } catch (RuntimeException e) { if (bad++ < 5) System.out.println("TLC FAILS " + k + ": " + show(x) + " and " + show(y) + ": " + e.getMessage()); } }
    }
    System.out.println(count + " lists: " + yes + " times fine, " + no + " times not, " + late + " not known, since that rule takes too long, " + compared + " pairs compared by TLC, " + bad + " different");
  }
}
