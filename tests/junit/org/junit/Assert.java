package org.junit;

import java.lang.reflect.Array;
import java.util.Objects;

/** The assertions of JUnit 4 with the same messages. */
public class Assert {
  protected Assert() {}
  public static void fail() { fail(null); }
  public static void fail(String m) { if (m == null) throw new AssertionError(); throw new AssertionError(m); }
  public static void assertTrue(boolean b) { assertTrue(null, b); }
  public static void assertTrue(String m, boolean b) { if (!b) fail(m); }
  public static void assertFalse(boolean b) { assertFalse(null, b); }
  public static void assertFalse(String m, boolean b) { assertTrue(m, !b); }
  private static boolean same(Object a, Object b) { return a == null ? b == null : a.equals(b); }
  public static void assertEquals(Object a, Object b) { assertEquals(null, a, b); }
  public static void assertEquals(String m, Object a, Object b) {
    if (same(a, b)) return;
    if (a instanceof String && b instanceof String) throw new ComparisonFailure(m == null ? "" : m, (String) a, (String) b);
    fail(format(m, a, b));
  }
  public static void assertEquals(long a, long b) { assertEquals(null, a, b); }
  public static void assertEquals(String m, long a, long b) { if (a != b) fail(format(m, a, b)); }
  private static boolean apart(double a, double b, double d) { return Double.compare(a, b) != 0 && !(Math.abs(a - b) <= d); }
  public static void assertEquals(double a, double b, double d) { assertEquals(null, a, b, d); }
  public static void assertEquals(String m, double a, double b, double d) { if (apart(a, b, d)) fail(format(m, a, b)); }
  public static void assertEquals(float a, float b, float d) { assertEquals(null, a, b, d); }
  public static void assertEquals(String m, float a, float b, float d) { if (Float.compare(a, b) != 0 && !(Math.abs(a - b) <= d)) fail(format(m, a, b)); }
  public static void assertEquals(double a, double b) { fail("Use assertEquals(expected, actual, delta) to compare floating-point numbers"); }
  public static void assertEquals(Object[] a, Object[] b) { assertArrayEquals(a, b); }
  public static void assertNotEquals(Object a, Object b) { assertNotEquals(null, a, b); }
  public static void assertNotEquals(String m, Object a, Object b) { if (same(a, b)) different(m, b); }
  public static void assertNotEquals(long a, long b) { assertNotEquals(null, a, b); }
  public static void assertNotEquals(String m, long a, long b) { if (a == b) different(m, b); }
  public static void assertNotEquals(double a, double b, double d) { assertNotEquals(null, a, b, d); }
  public static void assertNotEquals(String m, double a, double b, double d) { if (!apart(a, b, d)) different(m, b); }
  private static void different(String m, Object v) { fail((m != null ? m + ". " : "Values should be different. ") + "Actual: " + v); }
  public static void assertNull(Object o) { assertNull(null, o); }
  public static void assertNull(String m, Object o) { if (o != null) fail((m != null ? m + " " : "") + "expected null, but was:<" + o + ">"); }
  public static void assertNotNull(Object o) { assertNotNull(null, o); }
  public static void assertNotNull(String m, Object o) { assertTrue(m, o != null); }
  public static void assertSame(Object a, Object b) { assertSame(null, a, b); }
  public static void assertSame(String m, Object a, Object b) { if (a != b) fail((m != null ? m + " " : "") + "expected same:<" + a + "> was not:<" + b + ">"); }
  public static void assertNotSame(Object a, Object b) { assertNotSame(null, a, b); }
  public static void assertNotSame(String m, Object a, Object b) { if (a == b) fail((m != null ? m + " " : "") + "expected not same"); }
  static String format(String m, Object a, Object b) {
    String p = m != null && !m.equals("") ? m + " " : "", x = String.valueOf(a), y = String.valueOf(b);
    if (x.equals(y)) return p + "expected: " + named(a, x) + " but was: " + named(b, y);
    return p + "expected:<" + x + "> but was:<" + y + ">";
  }
  private static String named(Object o, String s) { return (o == null ? "null" : o.getClass().getName()) + "<" + s + ">"; }

  public static void assertArrayEquals(Object[] a, Object[] b) { arrays(null, a, b, ""); }
  public static void assertArrayEquals(String m, Object[] a, Object[] b) { arrays(m, a, b, ""); }
  public static void assertArrayEquals(boolean[] a, boolean[] b) { arrays(null, a, b, ""); }
  public static void assertArrayEquals(byte[] a, byte[] b) { arrays(null, a, b, ""); }
  public static void assertArrayEquals(String m, byte[] a, byte[] b) { arrays(m, a, b, ""); }
  public static void assertArrayEquals(char[] a, char[] b) { arrays(null, a, b, ""); }
  public static void assertArrayEquals(short[] a, short[] b) { arrays(null, a, b, ""); }
  public static void assertArrayEquals(int[] a, int[] b) { arrays(null, a, b, ""); }
  public static void assertArrayEquals(String m, int[] a, int[] b) { arrays(m, a, b, ""); }
  public static void assertArrayEquals(long[] a, long[] b) { arrays(null, a, b, ""); }
  public static void assertArrayEquals(String m, long[] a, long[] b) { arrays(m, a, b, ""); }
  private static void arrays(String m, Object a, Object b, String at) {
    if (a == b) return;
    String h = m == null ? "" : m + ": ";
    if (a == null) fail(h + "expected array was null");
    if (b == null) fail(h + "actual array was null");
    int n = Array.getLength(a), k = Array.getLength(b);
    if (n != k) h += "array lengths differed, expected.length=" + n + " actual.length=" + k + "; ";
    for (int i = 0; i < Math.min(n, k); i++) {
      Object x = Array.get(a, i), y = Array.get(b, i);
      if (x != null && y != null && x.getClass().isArray() && y.getClass().isArray()) { arrays(m, x, y, at + "[" + i + "]"); continue; }
      if (!Objects.equals(x, y)) fail(h + "arrays first differed at element " + at + "[" + i + "]; " + format(null, x, y));
    }
    if (n != k) fail(h.substring(0, h.length() - 2));
  }
}
