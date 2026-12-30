import java.io.*;
import java.lang.annotation.*;
import java.lang.reflect.*;
import java.util.*;
import java.util.function.*;
import java.util.stream.*;

/** Compiled by javac and run from its class files: covers the instructions and what surrounds them. */
public class Bytecode {
  static byte sb = 1; static short ss = 2; static char sc = 'c'; static int si = 4; static long sl = 5; static float sf = 6; static double sd = 7; static boolean sz = true; static Object so = "o";
  byte b = -1; short s = -2; char c = '\uffff'; int i = -4; long l = -5; float f = -6; double d = -7; boolean z; Object o; volatile int vi = 9; volatile long vl = 10; volatile String vs = "v";
  static final int CONST = 42; static final String TEXT = "text"; static final long BIG = 1L << 40;
  static int made;
  { made++; }

  static String error(Runnable r) { try { r.run(); return "none"; } catch (Throwable t) { return t.toString(); } }
  static int sum(int... v) { int r = 0; for (int x : v) r += x; return r; }
  static long mix(int a, long b, double c, float d, byte e, boolean f, char g, Object h) { return a + b + (long) c + (long) d + e + (f ? 1 : 0) + g + h.hashCode(); }

  static void numbers() {
    int[] is = {0, 1, -1, 7, -7, Integer.MAX_VALUE, Integer.MIN_VALUE};
    long[] ls = {0, 1, -1, 7, -7, Long.MAX_VALUE, Long.MIN_VALUE, 1L << 33};
    double[] ds = {0, -0.0, 1.5, -1.5, Double.NaN, Double.POSITIVE_INFINITY, 1e300, 3e9, -3e9};
    long h = 0;
    for (int a : is) for (int b : is) { h = h * 31 + (a + b); h = h * 31 + (a - b); h = h * 31 + a * b; h = h * 31 + (a & b); h = h * 31 + (a | b); h = h * 31 + (a ^ b); h = h * 31 + (a << b); h = h * 31 + (a >> b); h = h * 31 + (a >>> b); if (b != 0) h = h * 31 + a / b + a % b; h = h * 31 + (a < b ? 1 : a == b ? 2 : 3); }
    System.out.println("int " + h);
    for (long a : ls) for (long b : ls) { h = h * 31 + (a + b); h = h * 31 + (a - b); h = h * 31 + a * b; h = h * 31 + (a & b); h = h * 31 + (a | b); h = h * 31 + (a ^ b); h = h * 31 + (a << b); h = h * 31 + (a >> b); h = h * 31 + (a >>> b); if (b != 0) h = h * 31 + a / b + a % b; h = h * 31 + (a < b ? 1 : a == b ? 2 : 3); }
    System.out.println("long " + h);
    for (double a : ds) for (double b : ds) { h = h * 31 + Double.doubleToLongBits(a + b); h = h * 31 + Double.doubleToLongBits(a - b); h = h * 31 + Double.doubleToLongBits(a * b); h = h * 31 + Double.doubleToLongBits(a / b); h = h * 31 + Double.doubleToLongBits(a % b); h = h * 31 + (a < b ? 1 : 0) + (a > b ? 2 : 0) + (a <= b ? 4 : 0) + (a >= b ? 8 : 0) + (a == b ? 16 : 0);
      float x = (float) a, y = (float) b; h = h * 31 + Float.floatToIntBits(x + y); h = h * 31 + Float.floatToIntBits(x - y); h = h * 31 + Float.floatToIntBits(x * y); h = h * 31 + Float.floatToIntBits(x / y); h = h * 31 + Float.floatToIntBits(x % y); h = h * 31 + (x < y ? 1 : 0) + (x > y ? 2 : 0) + (x <= y ? 4 : 0) + (x >= y ? 8 : 0); }
    System.out.println("floating " + h);
    for (double a : ds) { h = h * 31 + (int) a; h = h * 31 + (long) a; h = h * 31 + (int) (float) a; h = h * 31 + (long) (float) a; h = h * 31 + Double.doubleToLongBits(-a); h = h * 31 + Float.floatToIntBits(-(float) a); h = h * 31 + (byte) a + (char) a + (short) a; }
    for (int a : is) { h = h * 31 + (byte) a; h = h * 31 + (short) a; h = h * 31 + (char) a; h = h * 31 + Float.floatToIntBits(a); h = h * 31 + Double.doubleToLongBits(a); h = h * 31 + -a; h = h * 31 + ~a; }
    for (long a : ls) { h = h * 31 + (int) a; h = h * 31 + Float.floatToIntBits(a); h = h * 31 + Double.doubleToLongBits(a); h = h * 31 + -a; }
    System.out.println("conversions " + h);
  }

  static void arrays() {
    byte[] b = {1, 2, 3}; short[] s = {4, 5}; char[] c = {'x', 'y'}; int[] i = new int[3]; long[] l = {1L << 40, 2}; float[] f = {1.5f}; double[] d = {2.5, 3.5}; boolean[] z = {true, false}; String[] o = {"p", null}; int[][] m = new int[2][3]; long[][][] n = new long[2][2][]; String[][] q = {{"a"}, {}};
    b[1] += 300; s[0]--; c[1]++; i[2] = b[1]-- + ++b[1]; l[0] <<= 3; f[0] *= 2; d[1] /= 2; z[1] |= true; o[1] = o[0] + 1; m[1][2] = 6; m[1][2] += 2; n[1][0] = l;
    System.out.println(Arrays.toString(b) + Arrays.toString(s) + Arrays.toString(c) + Arrays.toString(i) + Arrays.toString(l) + Arrays.toString(f) + Arrays.toString(d) + Arrays.toString(z) + Arrays.toString(o) + Arrays.deepToString(m) + Arrays.deepToString(n) + Arrays.deepToString(q));
    System.out.println(b.clone().length + " " + m.clone()[1][2] + " " + m.getClass() + " " + n.getClass() + " " + new Bytecode[1].getClass() + " " + new Bytecode[2][1].getClass().getComponentType());
    System.out.println(error(() -> { int x = i[3]; }) + "; " + error(() -> { Object[] x = o; x[0] = 5; }) + "; " + error(() -> { int[] x = null; x[0] = 1; }) + "; " + error(() -> { int[] x = new int[-1]; }) + "; " + error(() -> { int[][] x = new int[2][-3]; }));
  }

  void fields() {
    sb += 1; ss *= 2; sc++; si -= 9; sl /= 2; sf++; sd *= 3; sz = !sz; so = this;
    b += 200; s++; c++; i <<= 2; l ^= 3; f /= 4; d %= 4; z = l < 0; o = TEXT + CONST; vi++; vl += BIG; vs += "w";
    System.out.println(sb + " " + ss + " " + sc + " " + si + " " + sl + " " + sf + " " + sd + " " + sz + " " + (so == this) + " " + b + " " + s + " " + (int) c + " " + i + " " + l + " " + f + " " + d + " " + z + " " + o + " " + vi + " " + vl + " " + vs + " " + made);
  }

  static int choose(int k) { switch (k) { case 1: return 10; case 2: case 3: return 20; case 5: k++; default: return k; } }
  static int sparse(int k) { switch (k) { case -1000: return 1; case 0: return 2; case 70000: return 3; default: return 4; } }
  static String text(String k) { switch (k) { case "Aa": return "1"; case "BB": return "2"; case "": return "3"; default: return "4"; } }
  enum Color { RED, GREEN { @Override String say() { return "green!"; } }, BLUE; String say() { return name().toLowerCase() + ordinal(); } }
  static int color(Color c) { switch (c) { case RED: return 1; case BLUE: return 3; default: return 0; } }

  static int flow(int n) {
    int r = 0;
    outer: for (int a = 0; a < n; a++) { for (int b = 0; ; b++) { if (b == a) continue outer; if (a * b > 12) break outer; r += a ^ b; } }
    do { r--; } while (r > 100);
    try { try { if (r % 2 == 0) throw new IllegalStateException("even " + r); return r; } catch (IllegalStateException e) { r = -r; throw new RuntimeException("again", e); } finally { r += 1000; si = r; } } catch (RuntimeException e) { return si + e.getCause().getMessage().length(); }
  }
  static synchronized int locked(Object o, int n) { synchronized (o) { if (n == 0) return Thread.holdsLock(o) ? 1 : 0; return locked(o, n - 1) + 1; } }

  interface Shape { double area(); default String describe() { return getClass().getSimpleName() + " " + area() + " " + unit(); } static Shape unitSquare() { return () -> 1; } private String unit() { return "m2"; } }
  static abstract class Named implements Shape, Comparable<Named> { final String name; Named(String n) { name = n; init(); } void init() {} public int compareTo(Named o) { return Double.compare(area(), o.area()); } @Override public String toString() { return "<" + name + ">"; } }
  static class Circle extends Named { double r = 1; Circle(double r) { super("circle"); this.r = r; } void init() { r = 99; } public double area() { return 3 * r * r; } @Override public String describe() { return super.describe() + "!"; } @Override public boolean equals(Object o) { return o instanceof Circle && ((Circle) o).r == r; } @Override public int hashCode() { return (int) r; } }
  static final class Square extends Named { final double a; Square(double a) { super("square"); this.a = a; } public double area() { return a * a; } }
  /** Java's text for a null writes `StringBuffer` for a parameter, but `java.lang.StringBuffer` for the class of the method, and `java.lang.Integer` for both. */
  interface Taker { void take(StringBuffer b, String s, Object o); int[] more(StringBuilder[][] b, int i, Integer... n); }
  class Inner { int v = i; class Deep { int w = v + Bytecode.this.i; } int twice() { return new Deep().w; } }

  /** Classes below ones that are part of the program. */
  static class Counting<K> extends HashMap<K, Integer> { int puts; @Override public Integer put(K k, Integer v) { puts++; return super.put(k, v); } void count(K k) { merge(k, 1, Integer::sum); } }
  static class Loud extends Exception { final int code; Loud(int code) { super("loud " + code); this.code = code; } @Override public String getMessage() { return super.getMessage() + "!"; } }
  static class Upper extends FilterWriter { Upper(Writer w) { super(w); } @Override public void write(int c) throws IOException { super.write(Character.toUpperCase((char) c)); } @Override public void write(String s, int a, int n) throws IOException { for (int k = a; k < a + n; k++) write(s.charAt(k)); } }
  static class Fib extends AbstractList<Integer> { public Integer get(int n) { int a = 0, b = 1; while (n-- > 0) { int t = a + b; a = b; b = t; } return a; } public int size() { return 10; } }

  static <T extends Comparable<T>> T max(Collection<? extends T> l) { T r = null; for (T x : l) if (r == null || x.compareTo(r) > 0) r = x; return r; }
  static void lambdas() throws Exception {
    int k = 3; String t = "t"; long w = 1L << 35; double e = 0.5;
    IntUnaryOperator add = x -> x + k;
    Supplier<String> all = () -> t + k + w + e;
    Function<Integer, int[]> make = int[]::new;
    BiFunction<String, String, Boolean> eq = String::equals;
    Function<String, Circle> circle = x -> new Circle(x.length());
    Supplier<List<String>> list = ArrayList::new;
    ToLongFunction<Integer> widen = x -> x;
    Runnable r = (Runnable & Serializable) () -> si = 77;
    r.run();
    System.out.println(add.applyAsInt(4) + " " + add.andThen(x -> x * 2).applyAsInt(1) + " " + all.get() + " " + make.apply(3).length + " " + eq.apply("a", "a") + " " + circle.apply("four").area() + " " + list.get() + " " + widen.applyAsLong(8) + " " + si + " " + (r instanceof Serializable));
    System.out.println(IntStream.range(0, 20).filter(x -> x % 3 == 0).mapToObj(Integer::toString).collect(Collectors.joining(",")) + " " + Stream.of("b", "a", "c").sorted(Comparator.reverseOrder()).collect(Collectors.toList()) + " " + new TreeMap<>(Stream.of("x", "yy", "zz").collect(Collectors.groupingBy(String::length))) + " " + Arrays.asList(new Circle(2), new Square(1), new Square(9)).stream().sorted().map(Object::toString).collect(Collectors.toList()));
    Object[] o = {1, "s", null};
    System.out.println(error(() -> { Function<String, Integer> f = String::length; f.apply((String) o[0]); }) + "; " + error(() -> { @SuppressWarnings({"unchecked", "rawtypes"}) Object x = ((Function) (Function<String, Integer>) String::length).apply(5); }));
    Thread th = new Thread(() -> sl = 123); th.start(); th.join();
    System.out.println(sl);
  }

  @Retention(RetentionPolicy.RUNTIME) @interface Note { String value() default "none"; int[] n() default {1, 2}; Class<?> type() default Object.class; Color color() default Color.RED; }
  @Note(value = "here", n = 5, color = Color.BLUE) static String noted(int a, String... b) throws IOException, Loud { return a + b[0]; }
  private int hidden = 5;
  private int secret(long x) { return hidden + (int) x; }
  static void reflection() throws Exception {
    Method m = Bytecode.class.getDeclaredMethod("noted", int.class, String[].class);
    Note n = m.getAnnotation(Note.class);
    System.out.println(m + " " + n.value() + " " + Arrays.toString(n.n()) + " " + n.color() + " " + m.invoke(null, 3, new String[] {"z"}) + " " + Arrays.toString(m.getExceptionTypes()));
    Method p = Bytecode.class.getDeclaredMethod("secret", long.class);
    p.setAccessible(true);
    System.out.println(p + " " + p.invoke(new Bytecode(), 4L));
    Constructor<Circle> c = Circle.class.getDeclaredConstructor(double.class);
    System.out.println(c.newInstance(2.0).describe() + " " + Modifier.toString(Circle.class.getModifiers()) + " " + Circle.class.getSuperclass() + " " + Arrays.toString(Named.class.getInterfaces()) + " " + Shape.class.isInterface() + " " + Shape.class.isAssignableFrom(Square.class) + " " + Color.class.isEnum() + " " + Arrays.toString(Color.values()) + " " + Color.valueOf("GREEN").getClass().getSuperclass());
    Field f = Bytecode.class.getDeclaredField("hidden");
    f.setAccessible(true);
    Bytecode b = new Bytecode();
    f.set(b, 8);
    System.out.println(f.get(b) + " " + Bytecode.class.getDeclaredField("sd").get(null) + " " + f.getType());
    try { m.invoke(null, 1, new String[0]); } catch (InvocationTargetException e) { System.out.println(e.getCause()); }
    System.out.println(error(() -> { try { Class.forName("not.There"); } catch (ClassNotFoundException e) { throw new RuntimeException(e); } }));
    Shape s = (Shape) Proxy.newProxyInstance(Bytecode.class.getClassLoader(), new Class<?>[] {Shape.class, Runnable.class}, (self, k, a) -> k.getName().equals("area") ? (Object) 4.5 : k.getName().equals("toString") ? "proxy" : null);
    System.out.println(s.area() + " " + s + " " + s.describe() + " " + (s instanceof Runnable) + " " + Proxy.isProxyClass(s.getClass()));
  }

  static int depth;
  static int deep(int n) { depth++; return deep(n + 1) + 1; }
  static class Broken { static int x = 1 / Integer.parseInt("0"); static int y() { return x; } }

  public static void main(String[] args) throws Exception {
    numbers();
    arrays();
    new Bytecode().fields();
    System.out.println(choose(1) + " " + choose(3) + " " + choose(4) + " " + choose(5) + " " + choose(-9) + " " + sparse(-1000) + sparse(0) + sparse(70000) + sparse(5) + " " + text("Aa") + text("BB") + text("") + text("C") + " " + color(Color.RED) + color(Color.GREEN) + color(Color.BLUE));
    System.out.println(flow(3) + " " + flow(6) + " " + flow(9) + " " + locked(new Object(), 40) + " " + sum() + sum(1, 2, 3) + " " + mix(1, 2L, 3.5, 4.5f, (byte) 5, true, 'g', "h"));
    System.out.println(new Circle(2).describe() + " " + new Square(3).describe() + " " + Shape.unitSquare().area() + " " + new Circle(4).equals(new Circle(4)) + " " + new HashSet<>(Arrays.asList(new Circle(1), new Circle(1), new Square(1))).size() + " " + max(Arrays.asList(new Circle(1), new Circle(5), new Square(2))) + " " + new Bytecode().new Inner().twice());
    Counting<String> n = new Counting<>();
    for (String w : "a b a c a b".split(" ")) n.count(w);
    n.put("z", 1);
    System.out.println(n + " " + n.puts + " " + new Fib() + " " + new Fib().contains(21) + " " + new Fib().subList(3, 6) + " " + max(new Fib()));
    try { throw new Loud(3); } catch (Loud e) { System.out.println(e + " " + e.code + " " + (e.getCause() == null)); }
    StringWriter w = new StringWriter();
    try (Upper u = new Upper(w)) { u.write("written "); u.append("quietly"); }
    System.out.println(w);
    lambdas();
    reflection();
    System.out.println(error(() -> { Object o = "s"; Integer x = (Integer) o; }) + "; " + error(() -> { Object o = new Circle(1); Square x = (Square) o; }) + "; " + error(() -> { Named x = null; x.area(); }) + "; " + error(() -> System.out.println(1 / (si - si))));
    System.out.println(error(() -> { Taker t = null; t.take(new StringBuffer(), "a", new Object()); }) + "; " + error(() -> { Taker t = null; t.more(null, 1, null); }) + "; " + error(() -> { StringBuffer t = null; t.append(new StringBuffer()); }));
    System.out.println(error(() -> deep(0)) + " " + (depth > 1000));
    System.out.println(error(() -> Broken.y()) + "; " + error(() -> Broken.y()));
    StringBuilder t = new StringBuilder();
    for (Color c : Color.values()) t.append(c.say()).append(c.compareTo(Color.GREEN)).append(' ');
    System.out.println(t + "" + new EnumMapTest().run());
    List<int[]> garbage = new ArrayList<>();
    long total = 0;
    for (int k = 0; k < 20000; k++) { garbage.add(new int[k % 50]); if (garbage.size() > 100) garbage.clear(); total += new Circle(k).hashCode() + garbage.size(); }
    System.out.println(total);
  }
  static class EnumMapTest { String run() { EnumSet<Color> s = EnumSet.of(Color.BLUE, Color.RED); return s + " " + EnumSet.complementOf(s) + " " + s.contains(Color.GREEN); } }
}
