package java.util;

import java.util.function.Supplier;

public final class Objects {
  public static boolean equals(Object a, Object b) { return a == b || a != null && a.equals(b); }
  public static int hashCode(Object o) { return o == null ? 0 : o.hashCode(); }
  public static int hash(Object... values) { return Arrays.hashCode(values); }
  public static String toString(Object o) { return String.valueOf(o); }
  public static String toString(Object o, String nullDefault) { return o == null ? nullDefault : o.toString(); }
  public static <T> int compare(T a, T b, Comparator<? super T> c) { return a == b ? 0 : c.compare(a, b); }
  public static <T> T requireNonNull(T obj) { if (obj == null) throw new NullPointerException(); return obj; }
  public static <T> T requireNonNull(T obj, String message) { if (obj == null) throw new NullPointerException(message); return obj; }
  public static <T> T requireNonNull(T obj, Supplier<String> messageSupplier) { if (obj == null) throw new NullPointerException(messageSupplier == null ? null : messageSupplier.get()); return obj; }
  public static <T> T requireNonNullElse(T obj, T defaultObj) { return obj != null ? obj : requireNonNull(defaultObj, "defaultObj"); }
  public static boolean isNull(Object obj) { return obj == null; }
  public static boolean nonNull(Object obj) { return obj != null; }
  public static int checkFromIndexSize(int off, int n, int len) { if ((off | n | len) < 0 || n > len - off) throw new IndexOutOfBoundsException("Range [" + off + ", " + off + " + " + n + ") out of bounds for length " + len); return off; }
  public static int checkFromToIndex(int from, int to, int len) { if (from < 0 || from > to || to > len) throw new IndexOutOfBoundsException("Range [" + from + ", " + to + ") out of bounds for length " + len); return from; }
  public static int checkIndex(int i, int n) { if (i < 0 || i >= n) throw new IndexOutOfBoundsException("Index " + i + " out of bounds for length " + n); return i; }
  public static boolean deepEquals(Object a, Object b) { return Arrays.deep(a, b); }
}
