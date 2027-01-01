package java.util;

import java.lang.reflect.Array;
import java.util.function.*;
import java.util.stream.*;

public final class Arrays {
  // ---- int[]
  public static int[] copyOf(int[] original, int n) { int[] r = new int[n]; System.arraycopy(original, 0, r, 0, Math.min(original.length, n)); return r; }
  public static int[] copyOfRange(int[] original, int from, int to) { if (from > to) throw new IllegalArgumentException(from + " > " + to); int[] r = new int[to - from]; System.arraycopy(original, from, r, 0, Math.min(original.length - from, to - from)); return r; }
  public static void fill(int[] a, int v) { for (int i = 0; i < a.length; i++) a[i] = v; }
  public static void fill(int[] a, int from, int to, int v) { check(a.length, from, to); for (int i = from; i < to; i++) a[i] = v; }
  public static boolean equals(int[] a, int[] a2) { if (a == a2) return true; if (a == null || a2 == null || a.length != a2.length) return false; for (int i = 0; i < a.length; i++) if (a[i] != a2[i]) return false; return true; }
  public static int hashCode(int[] a) { if (a == null) return 0; int h = 1; for (int e : a) h = 31 * h + e; return h; }
  public static String toString(int[] a) { if (a == null) return "null"; StringBuilder b = new StringBuilder("["); for (int i = 0; i < a.length; i++) { if (i > 0) b.append(", "); b.append(a[i]); } return b.append(']').toString(); }
  public static void sort(int[] a) { sort(a, 0, a.length); }
  public static void sort(int[] a, int from, int to) { check(a.length, from, to); quick(a, from, to - 1); }
  private static void quick(int[] a, int lo, int hi) {
    while (hi - lo > 24) {
      int p = a[lo + hi >>> 1], x = a[lo], y = a[hi];
      if (y < x) { int t = x; x = y; y = t; }
      if (p < x) p = x; else if (y < p) p = y;
      int i = lo, j = hi;
      while (i <= j) {
        while (a[i] < p) i++;
        while (p < a[j]) j--;
        if (i <= j) { int t = a[i]; a[i++] = a[j]; a[j--] = t; }
      }
      if (j - lo < hi - i) { quick(a, lo, j); lo = i; } else { quick(a, i, hi); hi = j; }
    }
    for (int i = lo + 1; i <= hi; i++) { int v = a[i]; int j = i - 1; while (j >= lo && v < a[j]) { a[j + 1] = a[j]; j--; } a[j + 1] = v; }
  }
  public static int binarySearch(int[] a, int k) { return binarySearch(a, 0, a.length, k); }
  public static int binarySearch(int[] a, int from, int to, int k) { check(a.length, from, to); int lo = from, hi = to - 1; while (lo <= hi) { int m = lo + hi >>> 1; int c = Integer.compare(a[m], k); if (c < 0) lo = m + 1; else if (c > 0) hi = m - 1; else return m; } return -(lo + 1); }
  // ---- long[]
  public static long[] copyOf(long[] original, int n) { long[] r = new long[n]; System.arraycopy(original, 0, r, 0, Math.min(original.length, n)); return r; }
  public static long[] copyOfRange(long[] original, int from, int to) { if (from > to) throw new IllegalArgumentException(from + " > " + to); long[] r = new long[to - from]; System.arraycopy(original, from, r, 0, Math.min(original.length - from, to - from)); return r; }
  public static void fill(long[] a, long v) { for (int i = 0; i < a.length; i++) a[i] = v; }
  public static void fill(long[] a, int from, int to, long v) { check(a.length, from, to); for (int i = from; i < to; i++) a[i] = v; }
  public static boolean equals(long[] a, long[] a2) { if (a == a2) return true; if (a == null || a2 == null || a.length != a2.length) return false; for (int i = 0; i < a.length; i++) if (a[i] != a2[i]) return false; return true; }
  public static int hashCode(long[] a) { if (a == null) return 0; int h = 1; for (long e : a) h = 31 * h + Long.hashCode(e); return h; }
  public static String toString(long[] a) { if (a == null) return "null"; StringBuilder b = new StringBuilder("["); for (int i = 0; i < a.length; i++) { if (i > 0) b.append(", "); b.append(a[i]); } return b.append(']').toString(); }
  public static void sort(long[] a) { sort(a, 0, a.length); }
  public static void sort(long[] a, int from, int to) { check(a.length, from, to); quick(a, from, to - 1); }
  private static void quick(long[] a, int lo, int hi) {
    while (hi - lo > 24) {
      long p = a[lo + hi >>> 1], x = a[lo], y = a[hi];
      if (y < x) { long t = x; x = y; y = t; }
      if (p < x) p = x; else if (y < p) p = y;
      int i = lo, j = hi;
      while (i <= j) {
        while (a[i] < p) i++;
        while (p < a[j]) j--;
        if (i <= j) { long t = a[i]; a[i++] = a[j]; a[j--] = t; }
      }
      if (j - lo < hi - i) { quick(a, lo, j); lo = i; } else { quick(a, i, hi); hi = j; }
    }
    for (int i = lo + 1; i <= hi; i++) { long v = a[i]; int j = i - 1; while (j >= lo && v < a[j]) { a[j + 1] = a[j]; j--; } a[j + 1] = v; }
  }
  public static int binarySearch(long[] a, long k) { return binarySearch(a, 0, a.length, k); }
  public static int binarySearch(long[] a, int from, int to, long k) { check(a.length, from, to); int lo = from, hi = to - 1; while (lo <= hi) { int m = lo + hi >>> 1; int c = Long.compare(a[m], k); if (c < 0) lo = m + 1; else if (c > 0) hi = m - 1; else return m; } return -(lo + 1); }
  // ---- byte[]
  public static byte[] copyOf(byte[] original, int n) { byte[] r = new byte[n]; System.arraycopy(original, 0, r, 0, Math.min(original.length, n)); return r; }
  public static byte[] copyOfRange(byte[] original, int from, int to) { if (from > to) throw new IllegalArgumentException(from + " > " + to); byte[] r = new byte[to - from]; System.arraycopy(original, from, r, 0, Math.min(original.length - from, to - from)); return r; }
  public static void fill(byte[] a, byte v) { for (int i = 0; i < a.length; i++) a[i] = v; }
  public static void fill(byte[] a, int from, int to, byte v) { check(a.length, from, to); for (int i = from; i < to; i++) a[i] = v; }
  public static boolean equals(byte[] a, byte[] a2) { if (a == a2) return true; if (a == null || a2 == null || a.length != a2.length) return false; for (int i = 0; i < a.length; i++) if (a[i] != a2[i]) return false; return true; }
  public static int hashCode(byte[] a) { if (a == null) return 0; int h = 1; for (byte e : a) h = 31 * h + e; return h; }
  public static String toString(byte[] a) { if (a == null) return "null"; StringBuilder b = new StringBuilder("["); for (int i = 0; i < a.length; i++) { if (i > 0) b.append(", "); b.append(a[i]); } return b.append(']').toString(); }
  public static void sort(byte[] a) { sort(a, 0, a.length); }
  public static void sort(byte[] a, int from, int to) { check(a.length, from, to); quick(a, from, to - 1); }
  private static void quick(byte[] a, int lo, int hi) {
    while (hi - lo > 24) {
      byte p = a[lo + hi >>> 1], x = a[lo], y = a[hi];
      if (y < x) { byte t = x; x = y; y = t; }
      if (p < x) p = x; else if (y < p) p = y;
      int i = lo, j = hi;
      while (i <= j) {
        while (a[i] < p) i++;
        while (p < a[j]) j--;
        if (i <= j) { byte t = a[i]; a[i++] = a[j]; a[j--] = t; }
      }
      if (j - lo < hi - i) { quick(a, lo, j); lo = i; } else { quick(a, i, hi); hi = j; }
    }
    for (int i = lo + 1; i <= hi; i++) { byte v = a[i]; int j = i - 1; while (j >= lo && v < a[j]) { a[j + 1] = a[j]; j--; } a[j + 1] = v; }
  }
  public static int binarySearch(byte[] a, byte k) { return binarySearch(a, 0, a.length, k); }
  public static int binarySearch(byte[] a, int from, int to, byte k) { check(a.length, from, to); int lo = from, hi = to - 1; while (lo <= hi) { int m = lo + hi >>> 1; int c = Byte.compare(a[m], k); if (c < 0) lo = m + 1; else if (c > 0) hi = m - 1; else return m; } return -(lo + 1); }
  // ---- char[]
  public static char[] copyOf(char[] original, int n) { char[] r = new char[n]; System.arraycopy(original, 0, r, 0, Math.min(original.length, n)); return r; }
  public static char[] copyOfRange(char[] original, int from, int to) { if (from > to) throw new IllegalArgumentException(from + " > " + to); char[] r = new char[to - from]; System.arraycopy(original, from, r, 0, Math.min(original.length - from, to - from)); return r; }
  public static void fill(char[] a, char v) { for (int i = 0; i < a.length; i++) a[i] = v; }
  public static void fill(char[] a, int from, int to, char v) { check(a.length, from, to); for (int i = from; i < to; i++) a[i] = v; }
  public static boolean equals(char[] a, char[] a2) { if (a == a2) return true; if (a == null || a2 == null || a.length != a2.length) return false; for (int i = 0; i < a.length; i++) if (a[i] != a2[i]) return false; return true; }
  public static int hashCode(char[] a) { if (a == null) return 0; int h = 1; for (char e : a) h = 31 * h + e; return h; }
  public static String toString(char[] a) { if (a == null) return "null"; StringBuilder b = new StringBuilder("["); for (int i = 0; i < a.length; i++) { if (i > 0) b.append(", "); b.append(a[i]); } return b.append(']').toString(); }
  public static void sort(char[] a) { sort(a, 0, a.length); }
  public static void sort(char[] a, int from, int to) { check(a.length, from, to); quick(a, from, to - 1); }
  private static void quick(char[] a, int lo, int hi) {
    while (hi - lo > 24) {
      char p = a[lo + hi >>> 1], x = a[lo], y = a[hi];
      if (y < x) { char t = x; x = y; y = t; }
      if (p < x) p = x; else if (y < p) p = y;
      int i = lo, j = hi;
      while (i <= j) {
        while (a[i] < p) i++;
        while (p < a[j]) j--;
        if (i <= j) { char t = a[i]; a[i++] = a[j]; a[j--] = t; }
      }
      if (j - lo < hi - i) { quick(a, lo, j); lo = i; } else { quick(a, i, hi); hi = j; }
    }
    for (int i = lo + 1; i <= hi; i++) { char v = a[i]; int j = i - 1; while (j >= lo && v < a[j]) { a[j + 1] = a[j]; j--; } a[j + 1] = v; }
  }
  public static int binarySearch(char[] a, char k) { return binarySearch(a, 0, a.length, k); }
  public static int binarySearch(char[] a, int from, int to, char k) { check(a.length, from, to); int lo = from, hi = to - 1; while (lo <= hi) { int m = lo + hi >>> 1; int c = Character.compare(a[m], k); if (c < 0) lo = m + 1; else if (c > 0) hi = m - 1; else return m; } return -(lo + 1); }
  // ---- short[]
  public static short[] copyOf(short[] original, int n) { short[] r = new short[n]; System.arraycopy(original, 0, r, 0, Math.min(original.length, n)); return r; }
  public static short[] copyOfRange(short[] original, int from, int to) { if (from > to) throw new IllegalArgumentException(from + " > " + to); short[] r = new short[to - from]; System.arraycopy(original, from, r, 0, Math.min(original.length - from, to - from)); return r; }
  public static void fill(short[] a, short v) { for (int i = 0; i < a.length; i++) a[i] = v; }
  public static void fill(short[] a, int from, int to, short v) { check(a.length, from, to); for (int i = from; i < to; i++) a[i] = v; }
  public static boolean equals(short[] a, short[] a2) { if (a == a2) return true; if (a == null || a2 == null || a.length != a2.length) return false; for (int i = 0; i < a.length; i++) if (a[i] != a2[i]) return false; return true; }
  public static int hashCode(short[] a) { if (a == null) return 0; int h = 1; for (short e : a) h = 31 * h + e; return h; }
  public static String toString(short[] a) { if (a == null) return "null"; StringBuilder b = new StringBuilder("["); for (int i = 0; i < a.length; i++) { if (i > 0) b.append(", "); b.append(a[i]); } return b.append(']').toString(); }
  public static void sort(short[] a) { sort(a, 0, a.length); }
  public static void sort(short[] a, int from, int to) { check(a.length, from, to); quick(a, from, to - 1); }
  private static void quick(short[] a, int lo, int hi) {
    while (hi - lo > 24) {
      short p = a[lo + hi >>> 1], x = a[lo], y = a[hi];
      if (y < x) { short t = x; x = y; y = t; }
      if (p < x) p = x; else if (y < p) p = y;
      int i = lo, j = hi;
      while (i <= j) {
        while (a[i] < p) i++;
        while (p < a[j]) j--;
        if (i <= j) { short t = a[i]; a[i++] = a[j]; a[j--] = t; }
      }
      if (j - lo < hi - i) { quick(a, lo, j); lo = i; } else { quick(a, i, hi); hi = j; }
    }
    for (int i = lo + 1; i <= hi; i++) { short v = a[i]; int j = i - 1; while (j >= lo && v < a[j]) { a[j + 1] = a[j]; j--; } a[j + 1] = v; }
  }
  public static int binarySearch(short[] a, short k) { return binarySearch(a, 0, a.length, k); }
  public static int binarySearch(short[] a, int from, int to, short k) { check(a.length, from, to); int lo = from, hi = to - 1; while (lo <= hi) { int m = lo + hi >>> 1; int c = Short.compare(a[m], k); if (c < 0) lo = m + 1; else if (c > 0) hi = m - 1; else return m; } return -(lo + 1); }
  // ---- boolean[]
  public static boolean[] copyOf(boolean[] original, int n) { boolean[] r = new boolean[n]; System.arraycopy(original, 0, r, 0, Math.min(original.length, n)); return r; }
  public static boolean[] copyOfRange(boolean[] original, int from, int to) { if (from > to) throw new IllegalArgumentException(from + " > " + to); boolean[] r = new boolean[to - from]; System.arraycopy(original, from, r, 0, Math.min(original.length - from, to - from)); return r; }
  public static void fill(boolean[] a, boolean v) { for (int i = 0; i < a.length; i++) a[i] = v; }
  public static void fill(boolean[] a, int from, int to, boolean v) { check(a.length, from, to); for (int i = from; i < to; i++) a[i] = v; }
  public static boolean equals(boolean[] a, boolean[] a2) { if (a == a2) return true; if (a == null || a2 == null || a.length != a2.length) return false; for (int i = 0; i < a.length; i++) if (a[i] != a2[i]) return false; return true; }
  public static int hashCode(boolean[] a) { if (a == null) return 0; int h = 1; for (boolean e : a) h = 31 * h + Boolean.hashCode(e); return h; }
  public static String toString(boolean[] a) { if (a == null) return "null"; StringBuilder b = new StringBuilder("["); for (int i = 0; i < a.length; i++) { if (i > 0) b.append(", "); b.append(a[i]); } return b.append(']').toString(); }
  // ---- double[]
  public static double[] copyOf(double[] original, int n) { double[] r = new double[n]; System.arraycopy(original, 0, r, 0, Math.min(original.length, n)); return r; }
  public static double[] copyOfRange(double[] original, int from, int to) { if (from > to) throw new IllegalArgumentException(from + " > " + to); double[] r = new double[to - from]; System.arraycopy(original, from, r, 0, Math.min(original.length - from, to - from)); return r; }
  public static void fill(double[] a, double v) { for (int i = 0; i < a.length; i++) a[i] = v; }
  public static void fill(double[] a, int from, int to, double v) { check(a.length, from, to); for (int i = from; i < to; i++) a[i] = v; }
  public static boolean equals(double[] a, double[] a2) { if (a == a2) return true; if (a == null || a2 == null || a.length != a2.length) return false; for (int i = 0; i < a.length; i++) if (Double.compare(a[i], a2[i]) != 0) return false; return true; }
  public static int hashCode(double[] a) { if (a == null) return 0; int h = 1; for (double e : a) h = 31 * h + Double.hashCode(e); return h; }
  public static String toString(double[] a) { if (a == null) return "null"; StringBuilder b = new StringBuilder("["); for (int i = 0; i < a.length; i++) { if (i > 0) b.append(", "); b.append(a[i]); } return b.append(']').toString(); }
  public static void sort(double[] a) { sort(a, 0, a.length); }
  public static void sort(double[] a, int from, int to) { check(a.length, from, to); quick(a, from, to - 1); }
  private static void quick(double[] a, int lo, int hi) {
    while (hi - lo > 24) {
      double p = a[lo + hi >>> 1], x = a[lo], y = a[hi];
      if (Double.compare(y, x) < 0) { double t = x; x = y; y = t; }
      if (Double.compare(p, x) < 0) p = x; else if (Double.compare(y, p) < 0) p = y;
      int i = lo, j = hi;
      while (i <= j) {
        while (Double.compare(a[i], p) < 0) i++;
        while (Double.compare(p, a[j]) < 0) j--;
        if (i <= j) { double t = a[i]; a[i++] = a[j]; a[j--] = t; }
      }
      if (j - lo < hi - i) { quick(a, lo, j); lo = i; } else { quick(a, i, hi); hi = j; }
    }
    for (int i = lo + 1; i <= hi; i++) { double v = a[i]; int j = i - 1; while (j >= lo && Double.compare(v, a[j]) < 0) { a[j + 1] = a[j]; j--; } a[j + 1] = v; }
  }
  public static int binarySearch(double[] a, double k) { return binarySearch(a, 0, a.length, k); }
  public static int binarySearch(double[] a, int from, int to, double k) { check(a.length, from, to); int lo = from, hi = to - 1; while (lo <= hi) { int m = lo + hi >>> 1; int c = Double.compare(a[m], k); if (c < 0) lo = m + 1; else if (c > 0) hi = m - 1; else return m; } return -(lo + 1); }
  // ---- float[]
  public static float[] copyOf(float[] original, int n) { float[] r = new float[n]; System.arraycopy(original, 0, r, 0, Math.min(original.length, n)); return r; }
  public static float[] copyOfRange(float[] original, int from, int to) { if (from > to) throw new IllegalArgumentException(from + " > " + to); float[] r = new float[to - from]; System.arraycopy(original, from, r, 0, Math.min(original.length - from, to - from)); return r; }
  public static void fill(float[] a, float v) { for (int i = 0; i < a.length; i++) a[i] = v; }
  public static void fill(float[] a, int from, int to, float v) { check(a.length, from, to); for (int i = from; i < to; i++) a[i] = v; }
  public static boolean equals(float[] a, float[] a2) { if (a == a2) return true; if (a == null || a2 == null || a.length != a2.length) return false; for (int i = 0; i < a.length; i++) if (Float.compare(a[i], a2[i]) != 0) return false; return true; }
  public static int hashCode(float[] a) { if (a == null) return 0; int h = 1; for (float e : a) h = 31 * h + Float.floatToIntBits(e); return h; }
  public static String toString(float[] a) { if (a == null) return "null"; StringBuilder b = new StringBuilder("["); for (int i = 0; i < a.length; i++) { if (i > 0) b.append(", "); b.append(a[i]); } return b.append(']').toString(); }
  public static void sort(float[] a) { sort(a, 0, a.length); }
  public static void sort(float[] a, int from, int to) { check(a.length, from, to); quick(a, from, to - 1); }
  private static void quick(float[] a, int lo, int hi) {
    while (hi - lo > 24) {
      float p = a[lo + hi >>> 1], x = a[lo], y = a[hi];
      if (Float.compare(y, x) < 0) { float t = x; x = y; y = t; }
      if (Float.compare(p, x) < 0) p = x; else if (Float.compare(y, p) < 0) p = y;
      int i = lo, j = hi;
      while (i <= j) {
        while (Float.compare(a[i], p) < 0) i++;
        while (Float.compare(p, a[j]) < 0) j--;
        if (i <= j) { float t = a[i]; a[i++] = a[j]; a[j--] = t; }
      }
      if (j - lo < hi - i) { quick(a, lo, j); lo = i; } else { quick(a, i, hi); hi = j; }
    }
    for (int i = lo + 1; i <= hi; i++) { float v = a[i]; int j = i - 1; while (j >= lo && Float.compare(v, a[j]) < 0) { a[j + 1] = a[j]; j--; } a[j + 1] = v; }
  }
  public static int binarySearch(float[] a, float k) { return binarySearch(a, 0, a.length, k); }
  public static int binarySearch(float[] a, int from, int to, float k) { check(a.length, from, to); int lo = from, hi = to - 1; while (lo <= hi) { int m = lo + hi >>> 1; int c = Float.compare(a[m], k); if (c < 0) lo = m + 1; else if (c > 0) hi = m - 1; else return m; } return -(lo + 1); }
  // ---- Object[]
  static void check(int n, int from, int to) {
    if (from > to) throw new IllegalArgumentException("fromIndex(" + from + ") > toIndex(" + to + ")");
    if (from < 0) throw new ArrayIndexOutOfBoundsException(from);
    if (to > n) throw new ArrayIndexOutOfBoundsException(to);
  }
  /** An array of the same class with so many places. */
  @Fx("gc") private static native Object[] like(Object[] a, int n);
  @SuppressWarnings("unchecked") public static <T> T[] copyOf(T[] original, int n) {
    if (original == null || n < 0) return (T[]) copyOf(original, n, original.getClass());
    T[] r = (T[]) like(original, n);
    System.arraycopy(original, 0, r, 0, Math.min(original.length, n));
    return r;
  }
  @SuppressWarnings("unchecked") public static <T, U> T[] copyOf(U[] original, int n, Class<? extends T[]> newType) {
    T[] r = (Object) newType == (Object) Object[].class ? (T[]) new Object[n] : (T[]) Array.newInstance(newType.getComponentType(), n);
    System.arraycopy(original, 0, r, 0, Math.min(original.length, n));
    return r;
  }
  @SuppressWarnings("unchecked") public static <T> T[] copyOfRange(T[] original, int from, int to) {
    if (original == null || to - from < 0) return (T[]) copyOfRange(original, from, to, original.getClass());
    T[] r = (T[]) like(original, to - from);
    System.arraycopy(original, from, r, 0, Math.min(original.length - from, to - from));
    return r;
  }
  /** For arrays of objects Java asks whether the length is below 0, and for those of numbers whether `from` is above `to`: with a very large range only the first one says so here. */
  @SuppressWarnings("unchecked") public static <T, U> T[] copyOfRange(U[] original, int from, int to, Class<? extends T[]> newType) {
    if (to - from < 0) throw new IllegalArgumentException(from + " > " + to);
    T[] r = (Object) newType == (Object) Object[].class ? (T[]) new Object[to - from] : (T[]) Array.newInstance(newType.getComponentType(), to - from);
    System.arraycopy(original, from, r, 0, Math.min(original.length - from, to - from));
    return r;
  }
  public static void fill(Object[] a, Object val) { for (int i = 0; i < a.length; i++) a[i] = val; }
  public static void fill(Object[] a, int from, int to, Object val) { check(a.length, from, to); for (int i = from; i < to; i++) a[i] = val; }
  public static boolean equals(Object[] a, Object[] a2) {
    if (a == a2) return true;
    if (a == null || a2 == null || a.length != a2.length) return false;
    for (int i = 0; i < a.length; i++) if (!Objects.equals(a[i], a2[i])) return false;
    return true;
  }
  public static int hashCode(Object[] a) { if (a == null) return 0; int h = 1; for (Object e : a) h = 31 * h + (e == null ? 0 : e.hashCode()); return h; }
  public static String toString(Object[] a) {
    if (a == null) return "null";
    StringBuilder b = new StringBuilder("[");
    for (int i = 0; i < a.length; i++) { if (i > 0) b.append(", "); b.append(String.valueOf(a[i])); }
    return b.append(']').toString();
  }
  private static boolean deepEqual(Object x, Object y) {
    if (x == y) return true;
    if (x == null || y == null) return false;
    if (x instanceof Object[] && y instanceof Object[]) return deepEquals((Object[]) x, (Object[]) y);
    if (x instanceof byte[] && y instanceof byte[]) return equals((byte[]) x, (byte[]) y);
    if (x instanceof int[] && y instanceof int[]) return equals((int[]) x, (int[]) y);
    if (x instanceof long[] && y instanceof long[]) return equals((long[]) x, (long[]) y);
    if (x instanceof char[] && y instanceof char[]) return equals((char[]) x, (char[]) y);
    if (x instanceof boolean[] && y instanceof boolean[]) return equals((boolean[]) x, (boolean[]) y);
    if (x instanceof double[] && y instanceof double[]) return equals((double[]) x, (double[]) y);
    return x.equals(y);
  }
  public static int deepHashCode(Object[] a) {
    if (a == null) return 0;
    int h = 1;
    for (Object e : a) h = 31 * h + (e == null ? 0 : e instanceof Object[] ? deepHashCode((Object[]) e) : e instanceof int[] ? hashCode((int[]) e) : e instanceof long[] ? hashCode((long[]) e) : e instanceof byte[] ? hashCode((byte[]) e) : e instanceof char[] ? hashCode((char[]) e)
        : e instanceof short[] ? hashCode((short[]) e) : e instanceof boolean[] ? hashCode((boolean[]) e) : e instanceof double[] ? hashCode((double[]) e) : e instanceof float[] ? hashCode((float[]) e) : e.hashCode());
    return h;
  }
  static boolean deep(Object x, Object y) { return x == y || x != null && y != null && deepEquals(new Object[] {x}, new Object[] {y}); }
  public static boolean deepEquals(Object[] a1, Object[] a2) {
    if (a1 == a2) return true;
    if (a1 == null || a2 == null || a1.length != a2.length) return false;
    for (int i = 0; i < a1.length; i++) if (!deepEqual(a1[i], a2[i])) return false;
    return true;
  }
  public static String deepToString(Object[] a) {
    if (a == null) return "null";
    StringBuilder b = new StringBuilder("[");
    for (int i = 0; i < a.length; i++) {
      if (i > 0) b.append(", ");
      Object e = a[i];
      b.append(e instanceof Object[] ? deepToString((Object[]) e) : e instanceof int[] ? toString((int[]) e) : e instanceof long[] ? toString((long[]) e) : e instanceof byte[] ? toString((byte[]) e)
          : e instanceof char[] ? toString((char[]) e) : e instanceof boolean[] ? toString((boolean[]) e) : e instanceof double[] ? toString((double[]) e) : e instanceof float[] ? toString((float[]) e) : e instanceof short[] ? toString((short[]) e) : String.valueOf(e));
    }
    return b.append(']').toString();
  }

  public static void sort(Object[] a) { sort(a, 0, a.length, null); }
  public static void sort(Object[] a, int from, int to) { sort(a, from, to, null); }
  public static <T> void sort(T[] a, Comparator<? super T> c) { sort(a, 0, a.length, c); }
  @SuppressWarnings("unchecked") public static <T> void sort(T[] a, int from, int to, Comparator<? super T> c) {
    check(a.length, from, to);
    Sort.sort(a, from, to, c == null ? (x, y) -> ((Comparable<Object>) x).compareTo(y) : (Comparator<Object>) c);
  }
  @SuppressWarnings("unchecked") public static int binarySearch(Object[] a, Object key) { return binarySearch(a, key, (x, y) -> ((Comparable<Object>) x).compareTo(y)); }
  public static <T> int binarySearch(T[] a, T key, Comparator<? super T> c) { return binarySearch(a, 0, a.length, key, c); }
  @SuppressWarnings("unchecked") public static <T> int binarySearch(T[] a, int from, int to, T key, Comparator<? super T> c) {
    check(a.length, from, to);
    if (c == null) c = (x, y) -> ((Comparable<Object>) x).compareTo(y);
    int lo = from, hi = to - 1;
    while (lo <= hi) { int m = lo + hi >>> 1, r = c.compare(a[m], key); if (r < 0) lo = m + 1; else if (r > 0) hi = m - 1; else return m; }
    return -(lo + 1);
  }

  @SafeVarargs public static <T> List<T> asList(T... a) { return new ArrayList<>(a); }
  private static final class ArrayList<E> extends AbstractList<E> implements RandomAccess, java.io.Serializable {
    private final E[] a;
    ArrayList(E[] a) { this.a = Objects.requireNonNull(a); }
    public int size() { return a.length; }
    public E get(int i) { return a[i]; }
    public E set(int i, E e) { E o = a[i]; a[i] = e; return o; }
    public Object[] toArray() { return Arrays.copyOf(a, a.length, Object[].class); }
    public void sort(Comparator<? super E> c) { Arrays.sort(a, c); }
  }

  public static <T> Stream<T> stream(T[] array) { return stream(array, 0, array.length); }
  public static <T> Stream<T> stream(T[] array, int from, int to) {
    if (from > to) throw new ArrayIndexOutOfBoundsException("origin(" + from + ") > fence(" + to + ")");
    if (from < 0) throw new ArrayIndexOutOfBoundsException(from);
    if (to > array.length) throw new ArrayIndexOutOfBoundsException(to);
    return Stream.over(new Iterator<T>() { int i = from; public boolean hasNext() { return i < to; } public T next() { if (i >= to) throw new NoSuchElementException(); return array[i++]; } }, () -> to - from);
  }
  public static IntStream stream(int[] array) { return IntStream.of(array); }
  public static LongStream stream(long[] array) { return LongStream.of(array); }
  public static DoubleStream stream(double[] array) { return DoubleStream.of(array); }
  public static <T> void setAll(T[] array, IntFunction<? extends T> generator) { for (int i = 0; i < array.length; i++) array[i] = generator.apply(i); }
  public static void setAll(int[] array, IntUnaryOperator generator) { for (int i = 0; i < array.length; i++) array[i] = generator.applyAsInt(i); }
  public static void setAll(long[] array, IntToLongFunction generator) { for (int i = 0; i < array.length; i++) array[i] = generator.applyAsLong(i); }
  public static int compareUnsigned(byte[] a, byte[] b) { if (a == b) return 0; if (a == null || b == null) return a == null ? -1 : 1; int n = Math.min(a.length, b.length); for (int i = 0; i < n; i++) if (a[i] != b[i]) return (a[i] & 255) - (b[i] & 255); return a.length - b.length; }
}
