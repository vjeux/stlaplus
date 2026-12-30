package stla.spec;

/** A number from 0 on for each of some numbers. The code has many constants, and asks for the same ones again and again: a map with an object for each of them takes much longer. */
final class Constants {
  private long[] keys = new long[64]; /** The number and one more, 0 for a free place. */ private int[] values = new int[64]; private int n;
  private int find(long k) { int m = keys.length - 1; long h = k * 0x9e3779b97f4a7c15L; int i = (int) (h ^ h >>> 32) & m; while (values[i] != 0 && keys[i] != k) i = i + 1 & m; return i; }
  /** The number for `k`, or -1. */
  int get(long k) { return values[find(k)] - 1; }
  /** Bytes for larger tables that one more number needs, or 0. While they are made, the old ones are still there. */
  long needs() { return (n + 1) * 2 > keys.length ? keys.length * 24L : 0; }
  int size() { return n; }
  /** `k` has none yet. */
  void put(long k, int v) {
    if ((n + 1) * 2 > keys.length) { long[] a = keys, x = new long[a.length * 2]; int[] b = values, y = new int[a.length * 2]; keys = x; values = y; for (int i = 0; i < a.length; i++) if (b[i] != 0) { int q = find(a[i]); keys[q] = a[i]; values[q] = b[i]; } }
    int q = find(k); keys[q] = k; values[q] = v + 1; n++;
  }
}
