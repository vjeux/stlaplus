package java.util;

import java.util.function.Supplier;

public final class Objects {
  public static boolean equals(Object a, Object b) { return a == b || a != null && a.equals(b); }
  public static int hashCode(Object o) { return o == null ? 0 : o.hashCode(); }
  public static int hash(Object... a) { return Arrays.hashCode(a); }
  public static String toString(Object o) { return String.valueOf(o); }
  public static String toString(Object o, String dflt) { return o == null ? dflt : o.toString(); }
  public static <T> int compare(T a, T b, Comparator<? super T> c) { return a == b ? 0 : c.compare(a, b); }
  public static <T> T requireNonNull(T o) { if (o == null) throw new NullPointerException(); return o; }
  public static <T> T requireNonNull(T o, String m) { if (o == null) throw new NullPointerException(m); return o; }
  public static <T> T requireNonNull(T o, Supplier<String> m) { if (o == null) throw new NullPointerException(m == null ? null : m.get()); return o; }
  public static <T> T requireNonNullElse(T o, T d) { return o != null ? o : requireNonNull(d, "defaultObj"); }
  public static boolean isNull(Object o) { return o == null; }
  public static boolean nonNull(Object o) { return o != null; }
  public static int checkFromIndexSize(int off, int n, int len) { if (off < 0 || n < 0 || n > len - off) throw new IndexOutOfBoundsException("Range [" + off + ", " + off + " + " + n + ") out of bounds for length " + len); return off; }
  public static int checkIndex(int i, int n) { if (i < 0 || i >= n) throw new IndexOutOfBoundsException("Index " + i + " out of bounds for length " + n); return i; }
  public static boolean deepEquals(Object x, Object y) { return Arrays.deep(x, y); }
}
