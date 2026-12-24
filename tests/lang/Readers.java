import java.io.*; import java.util.*; import java.nio.charset.*;
/** What a strict and a lenient reader give for pieces of different lengths, with bytes that come in portions. */
public class Readers {
  static final class Slow extends InputStream { final byte[] b; final int step, avail; int at, calls; Slow(byte[] b, int s, int a) { this.b = b; step = s; avail = a; } public int read() { return at < b.length ? b[at++] & 255 : -1; } public int read(byte[] d, int o, int n) { calls++; if (n == 0) return 0; if (at == b.length) return -1; int k = Math.min(n, Math.min(step, b.length - at)); System.arraycopy(b, at, d, o, k); at += k; return k; } public int available() { return avail < 0 ? b.length - at : avail; } }
  public static void main(String[] a) throws Exception {
    Random r; int[][] odd = {{0xff}, {0xe2, 0x82}, {0xc3, 0xa9}, {0xf0, 0x9f, 0x98, 0x80}, {0xf0, 0x9f, 0x98}, {0xed, 0xa0, 0x80}, {0xc3}, {}, {'\n'}};
    for (int i = 0; i < 6000; i++) { r = new Random(i * 7919L);
      ByteArrayOutputStream o = new ByteArrayOutputStream(); int n = r.nextInt(3) == 0 ? new int[] {8190, 8191, 8192, 8193, 16384}[r.nextInt(5)] : r.nextInt(20); for (int k = 0; k < n; k++) o.write('a' + k % 26);
      for (int k = r.nextInt(3); k > 0; k--) { for (int x : odd[r.nextInt(odd.length)]) o.write(x); for (int q = r.nextInt(4); q > 0; q--) o.write('z'); }
      byte[] b = o.toByteArray(); int step = r.nextInt(3) == 0 ? 1 + r.nextInt(4) : 100000, av = r.nextInt(3) - 1; int[] sizes = {1 + r.nextInt(9), 1 + r.nextInt(9000), 1024, 2, 1}; int len = sizes[r.nextInt(5)]; boolean strict = r.nextBoolean();
      Slow s = new Slow(b, step, av); StringBuilder t = new StringBuilder(i + " " + b.length + " step " + step + " avail " + av + " len " + len + " " + strict + ":");
      try (Reader d = strict ? new InputStreamReader(s, StandardCharsets.UTF_8.newDecoder()) : new InputStreamReader(s, StandardCharsets.UTF_8)) { char[] c = new char[len]; int h = 0, count = 0; while (true) { boolean ready = d.ready(); int k = r.nextInt(9) == 0 ? d.read() : len; if (k == len) { k = d.read(c, 0, len); if (k < 0) break; for (int q = 0; q < k; q++) h = h * 31 + c[q]; } else { if (k < 0) break; h = h * 31 + k; k = 1; } count++; if (count < 12) t.append(' ').append(k).append(ready ? "r" : ""); } t.append(" = ").append(count).append(' ').append(h); } catch (IOException e) { t.append(' ').append(e).append(" at ").append(s.at); }
      System.out.println(t.append(" calls ").append(s.calls));
    }
  }
}
