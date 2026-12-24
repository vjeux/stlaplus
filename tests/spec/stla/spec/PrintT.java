package stla.spec;

import java.util.Random;
import tlc2.util.FP64;

/** The steps of eight and four bytes in {@link Print} against TLC's own steps of one byte, for each polynomial that TLC can choose. */
public final class PrintT {
  public static void main(String[] a) {
    Random r = new Random(1); long n = 0;
    for (int k = 0; k < 131; k++) {
      FP64.Init(k); long[] t = Print.later();
      for (int i = 0; i < 20000; i++) {
        long fp = r.nextLong(), x = r.nextLong(); byte[] b = new byte[8];
        for (int j = 0; j < 8; j++) b[j] = (byte) (x >>> 8 * j);
        if (Print.eight(t, fp, x) != FP64.Extend(fp, b, 0, 8) || Print.four(t, fp, (int) x) != FP64.Extend(fp, (int) x)) throw new IllegalStateException("polynomial " + k + ", fingerprint " + fp + ", bytes " + x);
        n++;
      }
    }
    System.out.println(n + " steps the same");
  }
}
