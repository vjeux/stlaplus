import java.util.*;
import tlc2.module.TLC;
import tlc2.value.impl.*;
import util.UniqueString;
/** f @@ g for random functions with arguments of all kinds, also of different ones: prints the result part for part in the order in which it is kept, or the error. Run with TLC's jar and with the classes here, both have to print the same. */
public class Combine {
  static Random r; static final String[] N = {"a", "b", "c", "dd", "e", "f1", "zz", "y"};
  static Value key(int kind) { switch (kind) { case 0: return IntValue.gen(r.nextInt(12) - 3); case 1: return new StringValue(N[r.nextInt(N.length)]); case 2: return ModelValue.make("m" + r.nextInt(5)); case 3: return new TupleValue(new Value[] {IntValue.gen(r.nextInt(4)), new StringValue(N[r.nextInt(3)])}); case 4: return r.nextBoolean() ? BoolValue.ValTrue : BoolValue.ValFalse; case 5: return new SetEnumValue(new Value[] {IntValue.gen(r.nextInt(4)), IntValue.gen(r.nextInt(4))}, false); default: return key(r.nextInt(6)); } }
  static Value fcn() {
    int n = r.nextInt(7), kind = r.nextInt(9); if (kind > 6) kind = 1; Value[] v = new Value[n]; for (int i = 0; i < n; i++) v[i] = IntValue.gen(r.nextInt(1000));
    if (r.nextInt(4) == 0) { int lo = r.nextInt(6) - 2; return new FcnRcdValue(new IntervalValue(lo, lo + n - 1), v); } if (r.nextInt(8) == 0) return new TupleValue(v);
    if (r.nextInt(8) == 0) { UniqueString[] u = new UniqueString[Math.min(n, N.length)]; List<String> l = new ArrayList<>(Arrays.asList(N)); Collections.shuffle(l, r); for (int i = 0; i < u.length; i++) u[i] = UniqueString.uniqueStringOf(l.get(i)); return new RecordValue(u, Arrays.copyOf(v, u.length), false); }
    List<Value> d = new ArrayList<>(); for (int t = 0; t < 40 && d.size() < n; t++) { Value k = key(kind); boolean in = false; for (Value x : d) in |= x.toString().equals(k.toString()); if (!in) d.add(k); } return new FcnRcdValue(d.toArray(new Value[0]), Arrays.copyOf(v, d.size()), false);
  }
  static String show(Value v) { FcnRcdValue f = (FcnRcdValue) v; StringBuilder b = new StringBuilder(); for (int i = 0; i < f.values.length; i++) b.append(f.domain == null ? (f.intv.low + i) + "" : f.domain[i].toString()).append(":>").append(f.values[i]).append(' '); return b.append(f.domain == null ? "interval" : "list").append(f.isNormalized() ? " sorted" : "").toString(); }
  public static void main(String[] a) {
    r = new Random(Long.parseLong(a[0])); int n = Integer.parseInt(a[1]);
    for (int i = 0; i < n; i++) { Value f = fcn(), g = fcn(); String s; if (r.nextInt(3) == 0) try { f.normalize(); } catch (RuntimeException e) { } try { s = show(TLC.CombineFcn(f, g)); } catch (Throwable e) { s = e.getClass().getSimpleName() + " " + e.getMessage(); } System.out.println(i + " " + s.replace('\n', ' ')); }
  }
}
