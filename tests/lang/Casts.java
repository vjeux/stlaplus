import java.io.Serializable;
import java.util.*;

/** `Class.isInstance`, `cast` and `isAssignableFrom` for every pair of an object and a class: compare what it prints with Java. */
public class Casts {
  interface I { } interface J extends I { } static class A implements J { } static class B extends A implements Cloneable { } static final class C extends B implements Comparable<C> { public int compareTo(C o) { return 0; } } enum E { X, Y { } }
  public static void main(String[] a) {
    Object[] o = {new Object(), "s", 1, 2L, 'c', true, 1.5, new A(), new B(), new C(), E.X, E.Y, new int[1], new int[1][1], new long[1], new String[1], new Object[1], new A[1], new B[1][1], new I[1], new J[1][1], new ArrayList<>(), new HashMap<>(), new TreeMap<>(), new StringBuilder(), Object.class,
        new RuntimeException("x"), new Error("y"), (Runnable) () -> { }, new Cloneable[1], new Serializable[1][1], new byte[0], new boolean[2]};
    Class<?>[] c = {Object.class, String.class, Integer.class, Number.class, Long.class, Character.class, Boolean.class, Double.class, Comparable.class, CharSequence.class, I.class, J.class, A.class, B.class, C.class, E.class, Enum.class, Cloneable.class, Serializable.class, Runnable.class, int[].class, int[][].class, long[].class,
        String[].class, Object[].class, Object[][].class, A[].class, B[].class, B[][].class, A[][].class, I[].class, J[].class, I[][].class, Cloneable[].class, Serializable[].class, Comparable[].class, Collection.class, List.class, AbstractList.class, ArrayList.class, Map.class, SortedMap.class, HashMap.class, Throwable.class, Exception.class,
        RuntimeException.class, int.class, void.class, boolean.class, long.class, byte[].class, boolean[].class, Class.class};
    for (Object x : o) {
      StringBuilder b = new StringBuilder(x.getClass().getName().replaceAll("\\$\\$Lambda.*", " lambda")).append(": ");
      for (Class<?> k : c) {
        boolean is = k.isInstance(x), as = k.isAssignableFrom(x.getClass());
        String s;
        try { s = k.cast(x) == x ? "ok" : "?"; } catch (ClassCastException e) { s = x instanceof Runnable ? "no" : e.getMessage(); }
        b.append(is ? 1 : 0).append(as ? 1 : 0).append(is == s.equals("ok") ? "" : "!").append(x instanceof A && !is ? " " + s + " " : "");
      }
      System.out.println(b);
    }
    StringBuilder b = new StringBuilder("null: ");
    for (Class<?> k : c) b.append(k.isInstance(null) ? 1 : 0).append(k.cast(null) == null ? 1 : 0);
    System.out.println(b);
    for (Class<?> x : c) { b = new StringBuilder(x.getName()).append(": "); for (Class<?> k : c) b.append(k.isAssignableFrom(x) ? 1 : 0); System.out.println(b); }
  }
}
