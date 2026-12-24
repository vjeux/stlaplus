import java.util.*; import tlc2.util.FP64;
/** TLC's fingerprint of a row of bytes that is cut into parts: is it the xor of what each part gives alone, moved on by the number of bytes behind it?
 *  And is it enough to replace one part, of the same length or of another one? Compared with FP64 itself, for all polynomials. */
public class Parts {
  static long all(byte[] b) { return FP64.Extend(FP64.New(), b, 0, b.length); }
  static long alone(byte[] b) { return FP64.Extend(0L, b, 0, b.length); }
  /** What n bytes that are 0 make of a number, by tables for each of its 8 bytes. */
  static final Map<Integer, long[]> moves = new HashMap<>();
  static long move(int n, long x) {
    long[] t = moves.computeIfAbsent(n, k -> { long[] r = new long[2048]; byte[] z = new byte[k]; for (int i = 0; i < 8; i++) for (int v = 0; v < 256; v++) r[i * 256 + v] = FP64.Extend((long) v << 8 * i, z, 0, k); return r; });
    long r = 0; for (int i = 0; i < 8; i++) r ^= t[i * 256 + (int) (x >>> 8 * i & 255)]; return r;
  }
  static byte[] some(Random r, int n) { byte[] b = new byte[n]; r.nextBytes(b); return b; }
  public static void main(String[] a) {
    long tests = 0, bad = 0; Random r = new Random(1); int polys = FP64.Polys.length;
    for (int p = 0; p < polys; p++) {
      FP64.Init(p); moves.clear();
      for (int k = 0; k < 400; k++) {
        int n = 1 + r.nextInt(8); byte[][] s = new byte[n][]; for (int i = 0; i < n; i++) s[i] = some(r, r.nextInt(24));
        long fp = sum(s); tests++; if (fp != all(join(s))) bad++;
        int i = r.nextInt(n), behind = 0; for (int j = i + 1; j < n; j++) behind += s[j].length; byte[] old = s[i];
        // the same length: only the difference moves on
        s[i] = some(r, old.length); tests++; if ((fp ^ move(behind, alone(old) ^ alone(s[i]))) != all(join(s))) bad++;
        // another length: all parts in front of it move on by another number of bytes
        s[i] = some(r, r.nextInt(24)); tests++; if (sum(s) != all(join(s))) bad++;
      }
    }
    System.out.println(polys + " polynomials, " + tests + " comparisons, " + bad + " different");
  }
  static byte[] join(byte[][] s) { java.io.ByteArrayOutputStream o = new java.io.ByteArrayOutputStream(); for (byte[] b : s) o.write(b, 0, b.length); return o.toByteArray(); }
  static long sum(byte[][] s) { int behind = 0; long x = 0; for (int i = s.length - 1; i >= 0; i--) { x ^= move(behind, alone(s[i])); behind += s[i].length; } return x ^ move(behind, FP64.New()); }
}
