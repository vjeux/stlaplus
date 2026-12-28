package stla.spec;

import java.util.*;

/** Compares {@link Grow} with the plain loop: tables of random size and fill, with many entries that want the same place, also at the end of the table. GrowT LIBRARY SEED COUNT, with the library of machine.c. */
public final class GrowT {
  private static void enter(long[] t, int shift, long h, long x) { int m = t.length - 1, q = (int) (h >>> shift); while (t[q] != 0) q = q + 1 & m; t[q] = x; }
  public static void main(String[] a) {
    System.load(a[0]); Random r = new Random(Long.parseLong(a[1])); int count = Integer.parseInt(a[2]); long all = 0;
    for (int n = 0; n < count; n++) {
      int bits = 3 + r.nextInt(n % 50 == 0 ? 18 : 9), by = 1 + r.nextInt(2), shift = 64 - bits; boolean inside = r.nextBoolean(); long[] t = new long[1 << bits]; int full = r.nextInt((1 << bits) * 7 / 8 + 1), few = bits > 12 ? 1 : 1 + r.nextInt(6); long near = r.nextLong(); // in a large table, many that want the same place take forever
      for (int i = 0; i < full; i++) {
        long h = r.nextInt(few) == 0 ? r.nextLong() : r.nextInt(3) == 0 ? -1L - r.nextInt(1 << 20) : near + r.nextInt(1 << 10) * (1L << Math.max(0, shift - 6)), x;
        if (inside) { long y = r.nextInt(few) == 0 ? r.nextLong() >>> 1 : r.nextInt(1 << 12); x = y | Long.MIN_VALUE; h = Pack.hash(y); } else x = h & 0xffffffff00000000L | i + 1; enter(t, shift, h, x);
      }
      long[] x = new long[t.length << by], y = new long[x.length]; for (long e : t) if (e != 0) { enter(x, shift - by, inside ? Pack.hash(e & Long.MAX_VALUE) : e, e); all++; }
      if (!Grow.move(t, y, shift - by, inside)) throw new IllegalStateException("no code"); if (!Arrays.equals(x, y)) throw new IllegalStateException("other tables: " + n + " " + bits + " " + by + " " + inside);
    }
    System.out.println(count + " tables with " + all + " entries are the same");
  }
}
