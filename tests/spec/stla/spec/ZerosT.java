package stla.spec;
import java.util.*; import tlc2.util.FP64;
/** The tables for zeros behind a fingerprint, for each length up to 256 and for long ones, against TLC's own Extend. */
public class ZerosT { public static void main(String[] a) throws Exception { Random r = new Random(7); long n = 0, none = 0; java.lang.reflect.Method z = Print.class.getDeclaredMethod("zeros", int.class), s = Print.class.getDeclaredMethod("skip", long[].class, long.class); z.setAccessible(true); s.setAccessible(true);
  for (int poly = 0; poly < 131; poly += 13) { FP64.Init(poly); int made = 0;
    for (int i = 0; i < 300; i++) { int l = i < 40 ? i : i < 60 ? (1 << i % 16) + i % 3 - 1 : r.nextInt(1 << (4 + r.nextInt(13))); long[] t = (long[]) z.invoke(null, l); if (t == null) { none++; if (l < 1 << 16 && made < 200) throw new RuntimeException("no table for " + l); continue; } made++; byte[] b = new byte[l];
      for (int k = 0; k < 40; k++) { long x = k == 0 ? 0 : k == 1 ? -1 : k < 34 ? 1L << 2 * (k - 2) : r.nextLong(); long want = FP64.Extend(x, b, 0, l), got = (long) s.invoke(null, t, x); if (want != got) throw new RuntimeException("length " + l + " of " + x + ": " + got + " and not " + want); n++; } } }
  System.out.println(n + " fingerprints the same, " + none + " lengths without a table"); } }
