import java.util.*;
import tlc2.value.*;
import tlc2.value.impl.*;
import util.UniqueString;

/**
 * Whether a set comes in TLC's order when nobody makes a list of it first (`tlc2.value.impl.Ordered`), beside TLC's own classes. The same program runs twice, with the classes of the port in front of the jar and with the jar alone, and has to print the same:
 *
 * `java -cp CLASSES:tla2tools.jar tests/spec/InOrder.java COUNT SEED`, and once more with `-cp tla2tools.jar`.
 *
 * For one set in four, TLC takes only a few members (`-maxSetSize`), and a longer list is an error there. The sets are [S -> T], [a : S], S \X T, SUBSET S and unions of [S -> T], also inside of each other. Their parts are intervals, sorted lists, lists that nobody has sorted, lists that say they are sorted and are not, empty ones, and values that TLC can't compare. Each set is gone through several times, in part and as
 * a whole, and with the names of a quantifier over two of them. Then it is asked what else can be noticed: whether TLC has a list now, whether it says that it is sorted, how its members are written, and how many there are. The last line says how many of them had an error, and how many had more than one member: if one
 * of these is 0, the test says little.
 */
public class InOrder {
  static Random r; static int n(int k) { return r.nextInt(k); } static StringBuilder out = new StringBuilder(); static int errors, long_; static Value[] models;
  static Value atom(int kind, int i) { return kind == 0 ? IntValue.gen(i) : kind == 1 ? new StringValue("q" + (char) ('a' + i % 26)) : kind == 2 ? models[i % models.length] : kind == 3 ? new TupleValue(new Value[] {IntValue.gen(i / 3), IntValue.gen(i % 3)}) : new SetEnumValue(new Value[] {IntValue.gen(i + 2), IntValue.gen(i)}, false); }
  /** A set that can be listed: the members of one kind, but for a few where TLC can't compare them. */
  static Value plain(int most) {
    int k = n(7), size = n(6) == 0 ? 0 : 1 + n(most); if (n(4) == 0) { int low = n(9) - 3; return new IntervalValue(low, low + size - 1); }
    int kind = k < 3 ? 0 : k == 3 ? 1 : k == 4 ? 2 : k == 5 ? 3 : 4; List<Value> l = new ArrayList<>(); for (int i = 0; i < size; i++) l.add(atom(kind, n(3) == 0 ? n(9) : i * 2 + 1)); if (n(25) == 0) l.add(atom(1, 3)); Collections.shuffle(l, r);
    boolean says = n(12) == 0; SetEnumValue s = new SetEnumValue(l.toArray(new Value[0]), says); if (!says && n(4) > 0) try { if (n(2) == 0) s.normalize(); else s.deepNormalize(); } catch (RuntimeException e) { } return s;
  }
  static Value part(int d, int most) { return d == 0 || n(3) > 0 ? n(8) == 0 ? new SubsetValue(plain(3)) : plain(most) : set(d - 1, 2); }
  static Value set(int d, int most) {
    switch (n(9)) {
      case 0: case 1: case 2: return new SetOfFcnsValue(plain(3), part(d, most));
      case 3: { int k = 1 + n(3); UniqueString[] f = new UniqueString[k]; Value[] v = new Value[k]; List<String> names = new ArrayList<>(List.of("qe", "qa", "qd", "qb")); Collections.shuffle(names, r); for (int i = 0; i < k; i++) { f[i] = UniqueString.uniqueStringOf(names.get(i)); v[i] = part(d, most); } return new SetOfRcdsValue(f, v, false); }
      case 4: { Value[] v = new Value[2 + n(2)]; for (int i = 0; i < v.length; i++) v[i] = part(d, most); return new SetOfTuplesValue(v); }
      case 5: return new SubsetValue(n(3) == 0 ? new SubsetValue(plain(2)) : plain(5));
      case 6: return new UnionValue(plain(3));
      default: {
        int k = n(5); List<Value> l = new ArrayList<>(); Value t = part(0, most); for (int i = 0; i < k; i++) l.add(new SetOfFcnsValue(n(6) == 0 ? plain(3) : new IntervalValue(1, n(7) == 0 ? n(4) : i), n(5) == 0 ? part(d, most) : t)); if (n(3) == 0) Collections.shuffle(l, r);
        SetEnumValue s = new SetEnumValue(l.toArray(new Value[0]), false); if (n(4) == 0) try { s.normalize(); } catch (RuntimeException e) { } return new UnionValue(s);
      }
    }
  }
  static String say(Value v) { return v.toString() + (v.isNormalized() ? "" : "?"); }
  static void through(ValueEnumeration e, int most) { Value v; int k = 0; while (k < most && (v = e.nextElement()) != null) { out.append(' ').append(say(v)); k++; } out.append(k < most ? "." : ","); if (k > 1) long_++; }
  static void safely(Runnable f) { try { f.run(); } catch (RuntimeException | StackOverflowError e) { errors++; out.append(" !").append(e.getClass().getSimpleName()).append(' ').append(String.valueOf(e.getMessage()).replaceAll("@[0-9a-f]+", "@")); } out.append('\n'); }
  public static void main(String[] a) throws Exception {
    int count = Integer.parseInt(a[0]); r = new Random(Long.parseLong(a[1])); models = new Value[] {ModelValue.make("mb"), ModelValue.make("ma"), ModelValue.make("mc"), ModelValue.make("md")}; boolean typed = a.length > 2; if (typed) models = new Value[] {ModelValue.make("T_b"), ModelValue.make("ma"), ModelValue.make("T_c"), ModelValue.make("U_d")}; ModelValue.setValues();  
    long sum = 0; for (int i = 0; i < count; i++) {
      tlc2.TLCGlobals.setBound = n(4) == 0 ? 1 + n(60) : 3000; out.setLength(0); final Value s = set(2, 3), t = set(1, 2); final Enumerable e = (Enumerable) s; if (n(5) == 0) safely(s::normalize); if (n(9) == 0) safely(s::deepNormalize);
      int most = n(3) == 0 ? 3 : 400; safely(() -> through(e.elements(Enumerable.Ordering.NORMALIZED), most)); safely(() -> through(e.elements(Enumerable.Ordering.NORMALIZED), 400));
      safely(() -> { ValueEnumeration x = e.elements(Enumerable.Ordering.NORMALIZED); for (int k = 0; k < 4; k++) { through(x, k == 1 ? 2 : 400); x.reset(); } });
      if (n(3) == 0) safely(() -> { ValueEnumeration x = e.elements(Enumerable.Ordering.NORMALIZED), y = ((Enumerable) t).elements(Enumerable.Ordering.NORMALIZED); Value v, w; int k = 0; while ((w = y.nextElement()) != null && k < 300) { while ((v = x.nextElement()) != null && k++ < 300) out.append(' ').append(say(v)).append('/').append(say(w)); x.reset(); } });
      safely(() -> through(e.elements(), 60)); safely(() -> out.append(s.isNormalized())); safely(() -> out.append(s)); safely(() -> out.append(s.size())); if (n(2) == 0) safely(() -> { s.deepNormalize(); through(e.elements(Enumerable.Ordering.NORMALIZED), 400); });
      if (a.length > 3 || Boolean.getBoolean("all")) System.out.println(i + ":\n" + out); else { long h = 7; for (int k = 0; k < out.length(); k++) h = h * 1000003 + out.charAt(k); System.out.println(i + " " + h); }
    }
    System.out.println(count + " sets, " + errors + " errors, " + long_ + " times more than one member");
  }
}
