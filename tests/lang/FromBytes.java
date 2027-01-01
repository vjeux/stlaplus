import java.nio.charset.StandardCharsets;
import java.util.*;

/** Bytes as text in UTF-8, from all places of an array and of all lengths up to 50, with ASCII letters only and with others, right and broken: `java FromBytes` prints the same with Java and with the port. */
public class FromBytes {
  public static void main(String[] a) {
    Random r = new Random(9); long h = 1; int ascii = 0, others = 0; byte[] u = "a\u00e9\u20ac\ud83d\ude00z".getBytes(StandardCharsets.UTF_8);
    for (int i = 0; i < 400000; i++) {
      byte[] b = new byte[r.nextInt(40)]; int kind = r.nextInt(4); for (int k = 0; k < b.length; k++) b[k] = (byte) (kind == 0 || kind == 1 && r.nextInt(20) > 0 ? r.nextInt(128) : r.nextInt(256));
      if (kind == 3) { b = Arrays.copyOf(b, b.length + u.length); System.arraycopy(u, 0, b, r.nextInt(b.length - u.length + 1), u.length); }
      int off = r.nextInt(b.length + 1), n = r.nextInt(b.length - off + 1); String s = new String(b, off, n, StandardCharsets.UTF_8); boolean plain = true; for (int k = 0; k < n; k++) plain &= b[off + k] >= 0; if (plain) ascii++; else others++;
      for (char c : s.toCharArray()) h = h * 31 + c; h = h * 31 + s.length() + (s + "x").hashCode() + (s.equals(new String(b, off, n, StandardCharsets.UTF_8)) ? 1 : 0);
    }
    System.out.println(ascii + " texts with ASCII letters only, " + others + " others: " + h);
  }
}
