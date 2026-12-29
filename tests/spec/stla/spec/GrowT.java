package stla.spec;

import java.util.*;

/** Compares {@link Grow} with the plain loop: tables of random size and fill, with many entries that want the same place, also at the end of the table. GrowT LIBRARY SEED COUNT, with the library of machine.c. */
public final class GrowT {
  private static void enter(long[] t, int shift, long h, long x) { int m = t.length - 1, q = (int) (h >>> shift); while (t[q] != 0) q = q + 1 & m; t[q] = x; }
  public static void main(String[] a) {
    System.load(a[0]); Random r = new Random(Long.parseLong(a[1])); int count = Integer.parseInt(a[2]); long all = 0, slices = 0, behind = 0;
    for (int n = 0; n < count; n++) {
      int bits = 3 + r.nextInt(n % 50 == 0 ? 18 : 9), by = 1 + r.nextInt(2), shift = 64 - bits; boolean inside = r.nextBoolean(); long[] t = new long[1 << bits]; int full = r.nextInt((1 << bits) * 7 / 8 + 1), few = bits > 12 ? 1 : 1 + r.nextInt(6); long near = r.nextLong(); // in a large table, many that want the same place take forever
      for (int i = 0; i < full; i++) {
        long h = r.nextInt(few) == 0 ? r.nextLong() : r.nextInt(3) == 0 ? -1L - r.nextInt(1 << 20) : near + r.nextInt(1 << 10) * (1L << Math.max(0, shift - 6)), x;
        if (inside) { long y = r.nextInt(few) == 0 ? r.nextLong() >>> 1 : r.nextInt(1 << 12); x = y | Long.MIN_VALUE; h = Pack.hash(y); } else x = h & 0xffffffff00000000L | i + 1; enter(t, shift, h, x);
      }
      long[] x = new long[t.length << by], y = new long[x.length]; for (long e : t) if (e != 0) { enter(x, shift - by, inside ? Pack.hash(e & Long.MAX_VALUE) : e, e); all++; }
      long o = Machine.room(t.length * 8L), l = Machine.room(y.length * 8L); Machine.save(t, 0, o, t.length); boolean ok = Grow.move(o, t.length, l, y.length, shift - by, inside); Machine.load(l, y, 0, y.length); Machine.leave(o, t.length * 8L); Machine.leave(l, y.length * 8L);
      if (!ok) throw new IllegalStateException("no code");
      // The same in slices, each by itself. What finds no place in its part comes afterwards.
      long o2 = Machine.room(t.length * 8L), l2 = Machine.room(y.length * 8L), part = Grow.part(inside); Machine.save(t, 0, o2, t.length); int k = 1 + r.nextInt(Math.min(9, t.length)); long[] w = new long[Grow.LATE + 1 + Grow.ROOM], z = new long[y.length]; List<Long> late = new ArrayList<>();
      for (int i = 0; i < k; i++) { long lo = (long) t.length * i / k, hi = (long) t.length * (i + 1) / k; w[Grow.FROM] = lo; w[Grow.TO] = hi; w[Grow.SHIFT] = shift - by; w[Grow.MASK] = t.length - 1; w[Grow.OLD] = o2; w[Grow.NEW] = l2; w[Grow.START] = lo << by; w[Grow.STOP] = hi << by; w[Grow.END] = lo + t.length; do { w[Grow.LATE] = 0; Machine.run(part, w, new long[1], new long[1]); for (int j = 0; j < w[Grow.LATE]; j++) late.add(w[Grow.LATE + 1 + j]); } while (w[Grow.LATE] == Grow.ROOM); }
      Machine.load(l2, z, 0, z.length); Machine.leave(o2, t.length * 8L); Machine.leave(l2, y.length * 8L); slices += k; behind += late.size(); for (long e : late) enter(z, shift - by, inside ? Pack.hash(e & Long.MAX_VALUE) : e, e);
      // The order of those that want the same place can be another one. Each has to be found, and all have to be the same ones.
      long[] p = x.clone(), q = z.clone(); Arrays.sort(p); Arrays.sort(q); if (!Arrays.equals(p, q)) throw new IllegalStateException("other entries from slices: " + n + " " + bits + " " + by + " " + inside + " " + k);
      for (long e : t) if (e != 0) { int m = z.length - 1, v = (int) ((inside ? Pack.hash(e & Long.MAX_VALUE) : e) >>> shift - by); while (z[v] != 0 && z[v] != e) v = v + 1 & m; if (z[v] != e) throw new IllegalStateException("an entry that nobody finds: " + n + " " + bits + " " + by + " " + inside + " " + k); } if (!Arrays.equals(x, y)) throw new IllegalStateException("other tables: " + n + " " + bits + " " + by + " " + inside);
    }
    System.out.println(count + " tables with " + all + " entries are the same, also in " + slices + " slices, with " + behind + " entries that came later");
  }
}
