import java.io.*;
import java.util.*;
import java.util.concurrent.Callable;
import java.util.function.*;
import tlc2.value.impl.*;
import util.UniqueString;

/**
 * Things that lie in each other 300,000 times, and what the library and the tools do with them. Most of that ends in a StackOverflowError, which the program can catch, and after that everything works as before.
 * Compile it with `-cp tla2tools.jar`, run it with `-Xss1m -Xmx3g`.
 */
public class Nested {
  static final int DEEP = 300000;
  static String say(Throwable e) { return e.getClass().getSimpleName(); }
  /** Once in the main thread, once in another one. */
  static void t(String name, Callable<?> r) throws Exception {
    String[] s = new String[2];
    Runnable k = () -> { try { r.call(); s[0] = "ends"; } catch (StackOverflowError e) { s[0] = "overflows"; } catch (Throwable e) { s[0] = "ends with " + say(e); } };
    k.run(); s[1] = s[0];
    Thread x = new Thread(k); x.start(); x.join();
    System.out.println(name + ": " + s[1] + ", " + s[0]);
  }
  static <T> T nest(T first, UnaryOperator<T> next) { for (int i = 0; i < DEEP; i++) first = next.apply(first); return first; }
  interface Make { Value of(Value v); }
  static void values(String name, Value last, Make next) throws Exception {
    Value v = nest(last, next::of), w = nest(last, next::of);
    // Sets that are not listed ask at each level for all that is below.
    if (!(v instanceof EnumerableValue) || v instanceof SetEnumValue) t(name + " toString", () -> v.toString());
    t(name + " compareTo", () -> v.compareTo(w));
    t(name + " equals", () -> v.equals(w));
    t(name + " fingerPrint", () -> v.fingerPrint(1));
    t(name + " hashCode", () -> v.hashCode());
    t(name + " deepCopy", () -> v.deepCopy());
    t(name + " deepNormalize", () -> { v.deepNormalize(); return 0; });
    t(name + " isDefined", () -> v.isDefined());
    t(name + " isFinite", () -> v.isFinite());
    t(name + " permute", () -> v.permute(MVPerms.permutationSubgroup(new SetEnumValue(new Value[] {new FcnRcdValue(new Value[] {ModelValue.make("m"), ModelValue.make("n")}, new Value[] {ModelValue.make("n"), ModelValue.make("m")}, true)}, true))[0]));
    if (!(v instanceof EnumerableValue) || v instanceof SetEnumValue) t(name + " member", () -> v.member(w));
    t(name + " size", () -> v.size());
  }
  public static void main(String[] a) throws Exception {
    // Each stream flushes before it closes the next one, so the time would grow with the square of the depth.
    t("streams, close", () -> { nest((OutputStream) new ByteArrayOutputStream(), o -> new FilterOutputStream(o) { @Override public void flush() { } }).close(); return 0; });
    t("streams, flush", () -> { nest((OutputStream) new ByteArrayOutputStream(), FilterOutputStream::new).flush(); return 0; });
    t("streams, write", () -> { nest((OutputStream) new ByteArrayOutputStream(), FilterOutputStream::new).write(1); return 0; });
    t("streams, buffered", () -> { OutputStream o = nest((OutputStream) new ByteArrayOutputStream(), x -> new BufferedOutputStream(x, 1)); o.write(1); o.write(2); o.close(); return 0; });
    t("readers", () -> nest((InputStream) new ByteArrayInputStream(new byte[9]), x -> new BufferedInputStream(x, 1)).read());
    t("comparators", () -> nest(Comparator.<Integer>naturalOrder(), x -> x.reversed().thenComparing(x)).compare(1, 1));
    t("functions", () -> nest(Function.<Integer>identity(), x -> x.andThen(y -> y + 1)).apply(1));
    t("predicates", () -> nest((Predicate<Integer>) x -> x > 0, x -> x.and(y -> true)).test(1));
    t("lists, toString", () -> nest((Object) "x", x -> List.of(x)).toString());
    t("lists, hashCode", () -> nest((Object) "x", x -> new ArrayList<>(List.of(x))).hashCode());
    t("lists, equals", () -> nest((Object) "x", x -> new ArrayList<>(List.of(x))).equals(nest((Object) "x", x -> new LinkedList<>(List.of(x)))));
    t("maps, toString", () -> nest((Object) "x", x -> { Map<Object, Object> m = new HashMap<>(4); m.put("k", x); return m; }).toString());
    t("maps, hashCode", () -> nest((Object) "x", x -> { Map<Object, Object> m = new TreeMap<>(); m.put("k", x); return m; }).hashCode());
    t("unmodifiable", () -> nest(new ArrayList<Integer>(List.of(1)), x -> new ArrayList<>(x)).size());
    t("unmodifiable, get", () -> { List<Integer> l = List.of(1); for (int i = 0; i < DEEP; i++) l = Collections.unmodifiableList(new AbstractList<Integer>() { List<Integer> k; AbstractList<Integer> of(List<Integer> x) { k = x; return this; } public Integer get(int j) { return k.get(j); } public int size() { return 1; } }.of(l)); return l.get(0); });
    t("optional", () -> nest(Optional.of((Object) "x"), x -> Optional.of(x)).toString());
    t("streams, map", () -> nest(java.util.stream.Stream.of(1, 2), x -> x.map(y -> y)).count());
    t("causes", () -> { Throwable e = nest(new Throwable("x"), x -> new Throwable(x)); return e.toString().length(); });
    values("tuple", IntValue.gen(1), v -> new TupleValue(new Value[] {v}));
    values("set", IntValue.gen(1), v -> new SetEnumValue(new Value[] {v}, true));
    UniqueString f = UniqueString.uniqueStringOf("f");
    values("record", IntValue.gen(1), v -> new RecordValue(new UniqueString[] {f}, new Value[] {v}, true));
    values("function", IntValue.gen(1), v -> new FcnRcdValue(new Value[] {IntValue.gen(1)}, new Value[] {v}, true));
    values("subset", new SetEnumValue(new Value[] {IntValue.gen(1)}, true), v -> new SubsetValue(v));
    values("union", new SetEnumValue(new Value[] {IntValue.gen(1)}, true), v -> new SetCupValue(v, v));
    values("difference", new SetEnumValue(new Value[] {IntValue.gen(1)}, true), v -> new SetDiffValue(v, new SetEnumValue()));
    values("functions", new SetEnumValue(new Value[] {IntValue.gen(1)}, true), v -> new SetOfFcnsValue(new SetEnumValue(), v));
    values("tuples", new SetEnumValue(new Value[] {IntValue.gen(1)}, true), v -> new SetOfTuplesValue(new Value[] {v}));
    values("records", new SetEnumValue(new Value[] {IntValue.gen(1)}, true), v -> new SetOfRcdsValue(new UniqueString[] {f}, new Value[] {v}, true));
    System.out.println("after all: " + new TupleValue(new Value[] {IntValue.gen(1), new StringValue("x")}) + " " + List.of(1, 2));
  }
}
