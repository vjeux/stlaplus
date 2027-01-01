import java.lang.reflect.Array;
import java.util.*;
import java.util.concurrent.*;

/**
 * Copies of arrays: `Arrays.copyOf` and `copyOfRange` for all kinds of elements, with right and wrong lengths and places, what class the copy has, and what fits into it. Then the classes of arrays themselves: many threads ask for hundreds of them at the same moment that nobody has asked for before,
 * and all have to get the same object for the same class. Java prints the same.
 */
public class ArrayCopies {
  interface I { } static class A implements I { } static class B extends A { } enum E { X, Y } record R(int x) { }
  static String say(Callable<?> c) { try { Object r = c.call(); return r == null ? "null" : r.getClass().getName() + " " + (r instanceof Object[] ? show((Object[]) r) : Array.getLength(r)); } catch (Throwable t) { return t.toString().replaceAll("because .*", "because"); } }
  static String show(Object[] a) { StringBuilder s = new StringBuilder().append(a.length); for (Object x : a) s.append(' ').append(x == null ? "-" : x instanceof Object[] || x.getClass().isArray() ? "[" + Array.getLength(x) + "]" : x.getClass().getSimpleName()); return s.toString(); }
  static String put(Object[] a, Object x) { try { a[0] = x; return "fits"; } catch (Throwable t) { return t.toString(); } }

  public static void main(String[] args) throws Exception {
    Object[][] all = {new Object[] {1, "a", null}, {}, new String[] {"a", "b", "c"}, new Integer[] {1, 2}, new A[] {new A(), new B()}, new B[] {new B()}, new I[] {new A(), null}, new E[] {E.X, E.Y}, new R[] {new R(1)}, new int[][] {{1}, {2, 3}}, new String[][] {{"a"}, null}, new long[2][3][4], new Object[] {new int[1]}, new Comparable[] {1, "a"}, new Class[] {int.class}, null};
    for (Object[] a : all) {
      for (int n : new int[] {0, 1, 2, 3, 5, 100, -1, Integer.MIN_VALUE}) System.out.println("copyOf " + n + ": " + (n == 100 ? say(() -> Arrays.copyOf(a, n)).length() : say(() -> Arrays.copyOf(a, n))));
      for (int[] r : new int[][] {{0, 0}, {0, 1}, {1, 2}, {1, 4}, {2, 1}, {-1, 1}, {7, 8}, {3, 3}, {0, Integer.MIN_VALUE}, {Integer.MIN_VALUE, 1}, {-1, -1}}) System.out.println("copyOfRange " + r[0] + " " + r[1] + ": " + say(() -> Arrays.copyOfRange(a, r[0], r[1])));
      if (a == null) continue;
      for (Class<?> c : new Class<?>[] {Object[].class, String[].class, A[].class, I[].class, int[][].class, a.getClass()}) { @SuppressWarnings("unchecked") Class<? extends Object[]> k = (Class<? extends Object[]>) c; System.out.println("copyOf as " + c.getName() + ": " + say(() -> Arrays.copyOf(a, 2, k)) + "; " + say(() -> Arrays.copyOfRange(a, 0, 1, k))); }
      Object[] b = Arrays.copyOf(a, a.length + 1), d = Arrays.copyOfRange(a, 0, a.length + 1);
      for (Object x : new Object[] {null, 1, "a", new A(), new B(), E.X, new int[2], new String[1], new Object()}) System.out.println("into " + b.getClass().getSimpleName() + ": " + put(b, x).replaceAll("@.*", "") + "; " + put(d, x).replaceAll("@.*", ""));
      System.out.println((b.getClass() == a.getClass()) + " " + (d.getClass() == a.getClass()) + " " + (b != a) + " " + b.getClass().getComponentType().getName());
    }
    // What doesn't fit: Java says another text if nothing that is made for the second array is ever made for the first one. What fits before that is copied.
    Object[][] of2 = {new Object[2], new String[2], new Integer[2], new A[2], new B[2], new I[2], new E[2], new int[2][], new int[2][][], new String[2][], new Object[2][], new long[2][], new Comparable[2], new Cloneable[2], new Number[2], new java.io.Serializable[2], new A[2][], new B[2][]};
    for (Object[] a : of2) for (Object x : new Object[] {new Object(), "s", 1, new A(), new B(), E.X, new int[1], new int[1][1], new String[1], new long[1], new A[1], new B[1], 2.5}) { if (!put(a, x).equals("fits")) continue; for (Object[] b : of2) { Object[] to = b.clone(); to[0] = to[1] = null; String s; try { System.arraycopy(a, 0, to, 0, 2); s = "ok"; } catch (Throwable t) { s = t.toString(); } System.out.println(a.getClass().getSimpleName() + " with " + x.getClass().getSimpleName() + ": " + s + " " + show(to)); } a[0] = null; }
    Object[] mixed = {"a", "b", 1, "c"}; String[] into = new String[4]; try { System.arraycopy(mixed, 0, into, 0, 4); } catch (Throwable t) { System.out.println(t + " " + Arrays.toString(into)); }
    // Each thread makes arrays of the same classes, that nobody has made before, and asks each of them for its class. Then all look whether they have the same ones.
    Class<?>[] of = {String.class, Integer.class, A.class, B.class, I.class, E.class, R.class, int.class, long.class, byte.class, char.class, Object.class, List.class, Map.class, Thread.class};
    int threads = 8, deep = 40; Class<?>[][] got = new Class<?>[threads][of.length * deep]; CyclicBarrier begin = new CyclicBarrier(threads); Thread[] t = new Thread[threads]; String[] failed = new String[threads];
    for (int i = 0; i < threads; i++) { int me = i; t[i] = new Thread(() -> { try { for (int k = 0; k < deep; k++) { begin.await(); for (int j = 0; j < of.length; j++) { int at = (j + me * 2) % of.length; Object x = Array.newInstance(of[at], new int[k + 3]); got[me][k * of.length + at] = x.getClass(); } } } catch (Throwable e) { failed[me] = e.toString(); } }); t[i].start(); }
    for (Thread x : t) x.join();
    int same = 0, other = 0; Set<Object> names = new HashSet<>();
    for (int k = 0; k < of.length * deep; k++) { names.add(got[0][k].getName()); for (int i = 1; i < threads; i++) if (got[i][k] == got[0][k]) same++; else other++; }
    System.out.println(same + " the same, " + other + " others, " + names.size() + " classes, failed: " + Arrays.toString(failed));
    for (int k = 0; k < of.length * deep; k++) { Class<?> c = got[3][k], e = c; int d = 0; while (e.isArray()) { e = e.getComponentType(); d++; } if (e != of[k % of.length] || d != k / of.length + 3 || Class.forName(c.getName(), false, ArrayCopies.class.getClassLoader()) != c || Array.newInstance(c.getComponentType(), 0).getClass() != c) System.out.println("WRONG " + c); }
    System.out.println("all looked at again");
  }
}
