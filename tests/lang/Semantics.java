import java.util.*;
import java.util.function.*;

/** Prints what Java does in corners where a translation can go wrong. The port must print the same. */
public class Semantics {
  static int calls;
  static int t(String s, int v) { System.out.print(s + " "); calls++; return v; }
  static int[] arr(String s, int[] a) { System.out.print(s + " "); return a; }

  static void order() {
    int[] a = {1, 2, 3, 4};
    int i = 1;
    a[i] = i = 2;
    System.out.println(Arrays.toString(a) + i);
    i = 0;
    a[i++] = a[i] + i++;
    System.out.println(Arrays.toString(a) + i);
    int x = 5;
    x += x++ * 2 + x;
    System.out.println(x);
    x = x++ + ++x;
    System.out.println(x);
    int r = t("a", 1) + t("b", 2) * t("c", 3);
    System.out.println(r);
    arr("arr", a)[t("idx", 1)] = t("val", 9);
    System.out.println(Arrays.toString(a));
    arr("arr", a)[t("idx", 2)] += t("val", 9);
    System.out.println(Arrays.toString(a));
    try { arr("null", null)[t("idx", 1)] = t("val", 9); } catch (NullPointerException e) { System.out.println("NPE after all"); }
    try { a[t("big", 10)] = t("val", 9); } catch (ArrayIndexOutOfBoundsException e) { System.out.println(e.getMessage()); }
    Box b = null;
    try { b.v = t("val", 1); } catch (NullPointerException e) { System.out.println("NPE"); }
    try { b.set(t("arg", 1)); } catch (NullPointerException e) { System.out.println("NPE"); }
    b = new Box(3);
    b.v += b.bump() + b.v;
    System.out.println(b.v);
    b.v = b.v++ + b.v;
    System.out.println(b.v);
    String s = "x";
    s += s + (s = "y") + s;
    System.out.println(s);
    boolean p = false, q = true;
    if (p & t("no", 1) == 1 | q) System.out.println("yes");
    if (p && t("skipped", 1) == 1 || q) System.out.println("yes");
    p |= q; q ^= p; System.out.println(p + " " + q);
  }
  static class Box {
    int v; static int made;
    Box(int v) { this.v = v; made++; }
    int bump() { v += 10; return v; }
    void set(int x) { v = x; }
  }

  static void numbers() {
    int max = Integer.MAX_VALUE;
    System.out.println((max + 1) + " " + (max * 2) + " " + (Integer.MIN_VALUE / -1) + " " + (Integer.MIN_VALUE % -1) + " " + -Integer.MIN_VALUE);
    System.out.println((-7 / 2) + " " + (-7 % 2) + " " + (7 % -2) + " " + (-7 >> 1) + " " + (-7 >>> 28) + " " + (1 << 33) + " " + (1L << 33) + " " + (-1L >>> 60) + " " + (5 >> 32));
    byte b = (byte) 200; short s = (short) 70000; char c = (char) -1; b += 100; b++; c += 1; c--;
    System.out.println(b + " " + s + " " + (int) c + " " + (byte) 300 + " " + (char) 65 + " " + (int) 'z' + " " + (char) ('a' + 1) + ('a' + 1));
    System.out.println((int) 3.99 + " " + (int) -3.99 + " " + (int) 1e20 + " " + (long) -1e30 + " " + (int) Double.NaN + " " + (byte) 1000.5 + " " + (char) 97.6);
    System.out.println((0.1 + 0.2) + " " + 1.0 / 0 + " " + -1.0 / 0 + " " + 0.0 / 0 + " " + 5.5 % 2 + " " + -5.5 % 2 + " " + (float) 0.1 + " " + (double) 0.1f + " " + 100.0 + " " + 1e7 + " " + 1.0E-5 + " " + 123456789.125 + " " + -0.0);
    System.out.println((0.0 == -0.0) + " " + Double.valueOf(0.0).equals(-0.0) + " " + (Double.NaN == Double.NaN) + " " + Double.valueOf(Double.NaN).equals(Double.NaN) + " " + (Double.NaN < 1) + " " + !(Double.NaN >= 1));
    long l = 0xFFFFFFFFL; int i = (int) l; l = i; System.out.println(i + " " + l + " " + (l & 0xFFFFFFFFL) + " " + Long.toHexString(l) + " " + Integer.toBinaryString(-8) + " " + Integer.toOctalString(64));
    try { System.out.println(1 / (calls - calls)); } catch (ArithmeticException e) { System.out.println(e.getMessage()); }
    try { System.out.println(1L % (long) (calls - calls)); } catch (ArithmeticException e) { System.out.println(e.getMessage()); }
    Integer x = 127, y = 127, z = 128, w = 128;
    System.out.println((x == y) + " " + (z == w) + " " + z.equals(w) + " " + (z <= w && z >= w));
    x++; x += 2; System.out.println(x + 1);
    char k = 'a'; k++; k += 2; System.out.println(k); System.out.println(k + 1); System.out.println("" + k + 1);
    final int cst = 10; byte small = cst; System.out.println(small);
    System.out.println(Long.MAX_VALUE + 1 + " " + Long.MIN_VALUE + " " + Math.abs(Integer.MIN_VALUE) + " " + Math.round(-2.5) + " " + Math.round(2.5) + " " + Math.floorMod(-7, 3) + " " + Math.floorDiv(-7, 3));
    System.out.println(1e21 + " " + 1.0E22 + " " + 4.9E-324 + " " + Double.MAX_VALUE + " " + Float.MAX_VALUE + " " + 0.001 + " " + 9.999E-4 + " " + 9999999.0 + " " + 1.0E10f + " " + 3.4e-5f + " " + 2e-3 + " " + 1.0E23);
  }

  static int fin(int k) {
    int r = 0;
    try {
      if (k == 0) return r = 1;
      if (k == 1) throw new IllegalStateException("one");
      if (k == 2) { Object o = null; o.toString(); }
      r = 5;
    } catch (IllegalStateException e) {
      r = 2;
      return r;
    } finally {
      r += 10;
      System.out.print("fin" + r + " ");
    }
    return r;
  }
  @SuppressWarnings("finally") static int fin2() { try { throw new RuntimeException("lost"); } finally { return 7; } }
  static int fin3() {
    int n = 0;
    outer:
    for (int i = 0; ; i++) {
      try {
        try { if (i == 1) continue; if (i == 3) break outer; n += i; }
        finally { n += 100; if (i == 2) throw new Exception("inner"); }
      } catch (Exception e) { n += 1000; }
      finally { n += 10000; }
    }
    return n;
  }
  static class Res implements AutoCloseable {
    final String n; Res(String n) { this.n = n; System.out.print("open " + n + " "); }
    public void close() throws Exception { System.out.print("close " + n + " "); if (n.equals("b")) throw new Exception("close failed"); }
  }
  static void exceptions() {
    for (int k = 0; k < 4; k++) try { System.out.println(fin(k)); } catch (NullPointerException e) { System.out.println("NPE out"); }
    System.out.println(fin2() + " " + fin3());
    try (Res a = new Res("a"); Res b = new Res("b")) { System.out.print("body "); throw new RuntimeException("body"); }
    catch (Exception e) { System.out.println(e.getMessage() + " suppressed " + e.getSuppressed()[0].getMessage()); }
    try { Object o = "s"; Integer i = (Integer) o; } catch (ClassCastException e) { System.out.println(e.getMessage()); }
    try { Object[] o = new String[1]; o[0] = 1; } catch (ArrayStoreException e) { System.out.println(e.getMessage()); }
    try { int[] n = new int[-1]; } catch (NegativeArraySizeException e) { System.out.println(e.getMessage()); }
    try { "abc".substring(2, 1); } catch (StringIndexOutOfBoundsException e) { System.out.println(e.getMessage()); }
    try { "abc".charAt(5); } catch (StringIndexOutOfBoundsException e) { System.out.println(e.getMessage()); }
    try { Integer.parseInt("12x"); } catch (NumberFormatException e) { System.out.println(e.getMessage()); }
    try { new ArrayList<Integer>().iterator().next(); } catch (NoSuchElementException e) { System.out.println(e); }
    try { List<Integer> l = new ArrayList<>(Arrays.asList(1, 2, 3)); for (Integer i : l) l.remove(i); } catch (ConcurrentModificationException e) { System.out.println(e); }
    try { deep(0); } catch (StackOverflowError e) { System.out.println("deep"); }
    try { try { throw new Error("a", new Exception("b")); } catch (Error e) { throw new RuntimeException(e); } } catch (RuntimeException e) { System.out.println(e + " / " + e.getCause().getCause()); }
    String s = null; System.out.println("null is " + s + (Object) null);
  }
  static int deep(int n) { return deep(n + 1) + 1; }

  static String sw(int k) {
    String r = "";
    switch (k) {
      case 1: r += "one ";
      case 2: r += "two "; break;
      case 3: { if (k == 3) break; r += "never"; }
      default: r += "default ";
      case 4: r += "four ";
    }
    return r;
  }
  enum Color { RED, GREEN { String hi() { return "leaf"; } }, BLUE; String hi() { return name().toLowerCase(); } }
  static int col(Color c) { switch (c) { case RED: return 1; case BLUE: return 3; default: return -1; } }
  static int str(String s) { switch (s) { case "Aa": return 1; case "BB": return 2; case "x": case "y": return 3; default: return 0; } }
  static void switches() {
    for (int i = 0; i < 6; i++) System.out.print(sw(i) + "|");
    System.out.println();
    for (Color c : Color.values()) System.out.print(c + c.hi() + col(c) + c.ordinal() + c.getDeclaringClass().getSimpleName() + " ");
    System.out.println(Color.valueOf("BLUE") == Color.BLUE);
    try { Color.valueOf("PINK"); } catch (IllegalArgumentException e) { System.out.println(e.getMessage()); }
    System.out.println(str("Aa") + "" + str("BB") + str("C#") + str("y"));
    int n = 0;
    loop:
    while (true) { switch (n++) { case 0: continue; case 6: break loop; default: if (n % 2 == 0) continue loop; } n++; }
    System.out.println(n);
    int m = 0; do { m++; if (m == 2) continue; if (m > 4) break; } while (m < 10); System.out.println(m);
    block: { if (m == 5) break block; System.out.println("not here"); }
    outer: for (int i = 0; i < 3; i++) for (int j = 0; j < 3; j++) { if (j == 1) continue outer; if (i == 2) break outer; System.out.print(i + "" + j + " "); }
    System.out.println();
  }

  static abstract class Shape { String name = "shape"; Shape() { init(); } void init() { System.out.print("Shape.init "); } abstract double area(); public String toString() { return name + ":" + area(); } }
  static class Square extends Shape { double side = 2; { System.out.print("block "); } Square() { System.out.print("side=" + side + " "); } void init() { super.init(); System.out.print("early=" + side + " "); } double area() { return side * side; } }
  interface Greeter { default String greet() { return "hi " + who(); } String who(); static Greeter of(String s) { return () -> s; } }
  static class Loud implements Greeter { public String who() { return "ALL"; } public String greet() { return Greeter.super.greet() + "!"; } }
  class Inner { int k = calls0; class Deeper { int j = k + calls0; } }
  int calls0 = 4;
  static class Node<T extends Comparable<T>> implements Comparable<Node<T>> { T v; Node(T v) { this.v = v; } public int compareTo(Node<T> o) { return v.compareTo(o.v); } }
  static int sum(int... v) { int s = 0; for (int x : v) s += x; return s; }
  static String over(Object o) { return "obj"; }
  static String over(String o) { return "str"; }
  static String over(int o) { return "int"; }
  static String over(long o) { return "long"; }
  static String over(Integer o) { return "Integer"; }
  static void objects() {
    System.out.println(new Square());
    System.out.println(new Loud().greet() + " " + Greeter.of("you").greet());
    Semantics s = new Semantics();
    Inner.Deeper d = s.new Inner().new Deeper();
    System.out.println(d.j);
    System.out.println(new Node<>("b").compareTo(new Node<>("a")) + " " + sum() + sum(1) + sum(1, 2, 3) + " " + over("s") + over(1) + over(1L) + over('c') + over((Object) "x") + over((Integer) 5) + over((byte) 1) + over(1.5));
    int[][] g = new int[3][4]; g[1][2] = 7; int[][] j = {{1}, {2, 3}, {}}; long[][][] h = new long[2][3][];
    System.out.println(Arrays.deepToString(g) + Arrays.deepToString(j) + h[1].length + h[1][2] + g.clone()[1][2] + (g.clone() == g) + (g.clone()[0] == g[0]));
    int base = 10;
    IntBinaryOperator f = (a, b) -> a * b + base;
    Function<Integer, Function<Integer, Integer>> cur = a -> b -> a - b;
    Supplier<List<String>> mk = ArrayList::new; List<String> l = mk.get(); l.add("z"); l.add("a"); l.sort(String::compareTo); l.forEach(System.out::print);
    BiFunction<String, String, Boolean> eq = String::equals; Function<String, Integer> len = String::length; ToIntFunction<String> pi = Integer::parseInt; IntFunction<int[]> na = int[]::new;
    System.out.println(f.applyAsInt(3, 4) + " " + cur.apply(5).apply(3) + eq.apply("a", "a") + len.apply("four") + pi.applyAsInt("77") + na.apply(3).length);
    Object o = new Object[] {1, "two", null, 'c'}; System.out.println(o instanceof Object[] ? ((Object[]) o).length : -1);
    System.out.println((o instanceof String[]) + " " + (new String[0] instanceof Object[]) + " " + new int[0].getClass().getName() + " " + new String[0][0].getClass().getName() + " " + String[].class.getSimpleName() + " " + int.class + " " + Map.Entry.class.getName() + " " + new Object() {}.getClass().getName());
    StringBuilder b = new StringBuilder("abc"); b.append(1).append('x').append(2.5).append(true).append((String) null).insert(0, "<").reverse().setLength(5); System.out.println(b);
    System.out.println("a,b,,c,,".split(",").length + " " + Arrays.toString("a1b22c".split("\\d+")) + " " + "Hello World".replaceAll("([A-Z])", "<$1>") + " " + "  trim ".trim() + "|" + String.join("-", "a", "b") + " " + "x".repeat(3) + " " + "abc".contains("bc") + "abcabc".lastIndexOf("bc") + "abc".indexOf('c') + " " + "ABC".toLowerCase() + "b".compareTo("abc"));
    System.out.println(String.format("%5d|%-5d|%05d|%x|%X|%s|%10s|%-10s|%.3f|%8.2f|%e|%c|%b|%%|%,d|%+d", 42, 42, 42, 255, 255, "s", "right", "left", 3.14159, 2.5, 12345.678, 'q', true, 1234567, 5));
  }
  static class Parent { static { System.out.print("P-init "); } static int f = 1; static void hello() { System.out.print("hello "); } }
  static class Child extends Parent { static { System.out.print("C-init "); } static final int K = 5; static final Integer BOX = 6; static int g = 2; }
  static class Bad { static int v = Integer.parseInt("bad"); }
  static void init() {
    System.out.println(Child.K);
    System.out.println(Child.f);
    System.out.println(Child.BOX);
    Child[] none = new Child[3];
    Child.hello(); System.out.println(Child.g);
    for (int i = 0; i < 2; i++) try { System.out.println(Bad.v); } catch (Throwable t) { System.out.println(t.getClass().getName() + " " + (t.getCause() == null ? null : t.getCause().getClass().getName())); }
  }
  public static void main(String[] args) { order(); numbers(); exceptions(); switches(); objects(); init(); System.out.println(calls + " " + Box.made); }
}
