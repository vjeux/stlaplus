import java.io.*;
import java.nio.charset.*;
import java.util.*;

/**
 * All character sets of Java: names, what every sequence of up to three bytes means, how every character is written, and longer random texts, whole and
 * through readers and writers. Prints numbers that stand for all of that, to compare with Java. Arguments: a pattern for names (all), how many random
 * texts (2000), and `short` to leave out the sequences of three bytes.
 */
public class Encodings {
  static long hash;
  static void add(int x) { hash = (hash ^ x) * 0x100000001b3L; hash ^= hash >>> 29; }
  static void add(String s) { add(s.length()); for (int i = 0; i < s.length(); i++) add(s.charAt(i)); }
  static void add(byte[] b) { add(b.length); for (byte x : b) add(x); }
  static void print(String what) { System.out.println("  " + what + " " + Long.toHexString(hash)); hash = 0; }

  static String read(InputStreamReader r, Random q) throws IOException {
    StringBuilder b = new StringBuilder();
    char[] c = new char[40];
    for (boolean one = false; ; ) {
      one = one || q.nextInt(4) == 0;
      int n = one ? r.read() : r.read(c, 0, 1 + q.nextInt(39));
      if (n < 0) return b.toString();
      b.append(n).append(':');
      if (!one) b.append(c, 0, n);
      one = n == 0; // Java can answer 0 if there is no room for a pair of surrogates
    }
  }
  public static void main(String[] a) throws Exception {
    String names = a.length > 0 ? a[0] : ".*";
    int count = a.length > 1 ? Integer.parseInt(a[1]) : 2000;
    for (Charset c : Charset.availableCharsets().values()) {
      if (!c.name().matches(names)) continue;
      System.out.println(c.name() + " " + new TreeSet<>(c.aliases()) + " " + new InputStreamReader(new ByteArrayInputStream(new byte[0]), c).getEncoding() + " " + c.canEncode() + " " + c.isRegistered());
      byte[] one = new byte[1], two = new byte[2], three = new byte[3];
      for (int i = 0; i < 256; i++) { one[0] = (byte) i; add(new String(one, c)); }
      print("1");
      for (int i = 0; i < 65536; i++) { two[0] = (byte) (i >> 8); two[1] = (byte) i; add(new String(two, c)); }
      print("2");
      if (a.length < 3) for (int i = 0; i < 1 << 24; i++) { three[0] = (byte) (i >> 16); three[1] = (byte) (i >> 8); three[2] = (byte) i; add(new String(three, c)); if ((i & 0x1fffff) == 0x1fffff) print("3 " + (i >> 21)); }
      Random r = new Random(c.name().hashCode());
      List<String> texts = new ArrayList<>();
      for (int i = 0; i < count; i++) {
        byte[] b = new byte[1 + r.nextInt(300)];
        r.nextBytes(b);
        // Parts that are ASCII, and codes that change the state in some sets.
        for (int at = 0; at < b.length; at += 1 + r.nextInt(12)) { int k = r.nextInt(5); byte[] p = k == 0 ? new byte[] {27, '$', 'B'} : k == 1 ? new byte[] {27, '(', 'B'} : k == 2 ? new byte[] {14} : k == 3 ? new byte[] {15} : "text ".getBytes("US-ASCII"); for (int j = 0; j < p.length && at + j < b.length; j++) b[at + j] = p[j]; }
        String s = new String(b, c);
        add(s);
        if (i < 200) texts.add(s);
        add(read(new InputStreamReader(new ByteArrayInputStream(b), c), r));
      }
      print("read");
      if (!c.canEncode()) continue;
      for (int x = 0; x < 0x110000; x++) { String s = new String(Character.toChars(x)); add(s.getBytes(c)); if ((x & 0x3ffff) == 0x3ffff) print("write " + (x >> 18)); }
      print("write 4");
      // Which ones depend on what comes before and after.
      for (int x = 0; x < 0x10000; x++) { String s = String.valueOf((char) x); add(("a" + s + "b").getBytes(c)); add((s + "\u3042" + s).getBytes(c)); add(("\u4e00" + s + "\ud840\udc0b").getBytes(c)); }
      print("mixed");
      for (int i = 0; i < count; i++) {
        StringBuilder b = new StringBuilder();
        for (int n = r.nextInt(60); n > 0; n--) { String t = texts.get(r.nextInt(texts.size())); int k = r.nextInt(4); if (k == 0) b.append((char) r.nextInt(65536)); else if (k == 1) b.appendCodePoint(r.nextInt(0x110000)); else { int from = r.nextInt(t.length() + 1); b.append(t, from, Math.min(t.length(), from + r.nextInt(9))); } }
        String s = b.toString();
        add(s.getBytes(c));
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        OutputStreamWriter w = new OutputStreamWriter(o, c);
        for (int at = 0; at < s.length(); ) { int n = Math.min(s.length() - at, 1 + r.nextInt(20)); if (n == 1) w.write(s.charAt(at)); else w.write(s, at, n); at += n; if (r.nextInt(8) == 0) { w.flush(); add(o.size()); } }
        w.close();
        add(o.toByteArray());
      }
      print("written");
    }
  }
}
