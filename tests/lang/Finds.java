import java.util.*;

/** `indexOf` and `contains` against a plain loop, for a String and a StringBuilder: texts of all lengths up to 300 from few letters, so that what is looked for nearly stands there again and again. `java Finds` prints the same with Java and with the port. */
public class Finds {
  static int plain(String s, String t, int from) {
    int n = s.length(), m = t.length();
    if (from >= n) return m == 0 ? n : -1;
    if (from < 0) from = 0;
    if (m == 0) return from;
    for (int i = from; i + m <= n; i++) if (s.startsWith(t, i)) return i;
    return -1;
  }
  public static void main(String[] a) {
    Random r = new Random(5); long h = 0; int found = 0, none = 0;
    for (int i = 0; i < 600000; i++) {
      int few = 2 + r.nextInt(3), n = r.nextInt(300), m = r.nextInt(14);
      StringBuilder b = new StringBuilder(), c = new StringBuilder();
      for (int k = 0; k < n; k++) b.append((char) ((r.nextInt(7) == 0 ? 0x6100 : 0) + 'a' + r.nextInt(few)));
      for (int k = 0; k < m; k++) c.append((char) ('a' + r.nextInt(few)));
      String s = b.toString(), t = c.toString();
      if (r.nextInt(3) == 0 && n > m) { int p = r.nextInt(n - m); t = s.substring(p, p + m); }
      int from = r.nextInt(4) == 0 ? r.nextInt(n + 20) - 5 : 0, x = s.indexOf(t, from), y = plain(s, t, from);
      if (x != y || b.indexOf(t, from) != y || from == 0 && s.contains(t) != (y >= 0)) { System.out.println("WRONG: " + n + " " + m + " " + from + ": " + x + " and not " + y); System.exit(1); }
      h = h * 31 + x;
      if (x < 0) none++; else found++;
    }
    System.out.println(found + " found, " + none + " not: " + h);
  }
}
