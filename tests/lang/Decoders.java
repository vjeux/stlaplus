import java.net.*;
import java.nio.charset.*;
import java.util.*;

/** `URLDecoder` and `URLEncoder` for random texts, right ones and wrong ones: `java Decoders SEED COUNT` prints the same with Java and with the port. */
public class Decoders {
  interface Ask { Object get() throws Exception; }
  static String of(Ask a) { try { StringBuilder b = new StringBuilder(); for (char c : ("" + a.get()).toCharArray()) if (c > 32 && c < 127) b.append(c); else b.append('<').append(Integer.toHexString(c)).append('>'); return b.toString(); } catch (Exception e) { return "!! " + e; } }
  public static void main(String[] a) {
    String[] parts = {"%", "%2", "%zz", "%C3%A4", "%c3%a4", "%ff", "%F0%9F%98%80", "%ed%a0%bd", "%-1", "%+1", "%4 ", "% 4", "%00", "+", " ", "a", "Z", "9", "-", "_", ".", "*", "~", "/", "&", "=", "\u00e4", "\u20ac", "\ud83d\ude00", "\ud83d", "\ude00", "\ufffd", "%EF%BF%BD", "\n", "%41"};
    Random r = new Random(Long.parseLong(a[0])); int n = Integer.parseInt(a[1]);
    for (int i = 0; i < n; i++) {
      StringBuilder b = new StringBuilder(); for (int k = i < parts.length ? 0 : 1 + r.nextInt(7); k > 0; k--) b.append(parts[r.nextInt(parts.length)]); String s = i < parts.length ? parts[i] : b.toString();
      System.out.println(of(() -> s) + " | " + of(() -> URLDecoder.decode(s, "UTF-8")) + " | " + of(() -> URLDecoder.decode(s, StandardCharsets.ISO_8859_1)) + " | " + of(() -> URLEncoder.encode(s, "UTF-8")) + " | " + of(() -> URLEncoder.encode(s, StandardCharsets.ISO_8859_1)));
    }
    System.out.println(of(() -> URLDecoder.decode("a%20b", "nobody")) + " " + of(() -> URLDecoder.decode("ab", "nobody")) + " " + of(() -> URLEncoder.encode("a b", "nobody")) + " " + of(() -> URLDecoder.decode("a", "")));
  }
}
