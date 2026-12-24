import java.util.*;
/** Many small arrays that stay, between others that do not, and now and then a larger one: how much of the heap can a program keep? */
public class Keep {
  static Object sink;
  public static void main(String[] a) {
    int words = Integer.parseInt(a[0]), junk = Integer.parseInt(a[1]), large = Integer.parseInt(a[2]);
    boolean longs = a.length > 3;
    long max = Runtime.getRuntime().maxMemory(), kept = 0;
    Object[][] all = new Object[65536][];
    int n = 0;
    try {
      while (true) {
        Object[] page = new Object[4096];
        all[n++] = page;
        for (int i = 0; i < page.length; i++) {
          page[i] = longs ? new long[words] : (Object) new int[words * 2];
          for (int j = 0; j < junk; j++) sink = new int[6 + (j & 7)];
          if ((i & 255) == 0) sink = new byte[large];
        }
        kept += 4096L * (16 + words * 8L + 4);
      }
    } catch (OutOfMemoryError e) { all = null; sink = null; System.out.println("kept " + kept * 100 / max + "% of the heap in arrays of " + words + " longs, " + junk + " short-lived ones for each, larger ones of " + large + " bytes" + (longs ? "" : ", as int[]")); }
  }
}
