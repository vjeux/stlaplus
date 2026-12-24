package java.lang;

import java.util.*;

/** Properties of characters beyond ASCII, from the Unicode Character Database, version 15.0, in resources/unicode.txt. */
final class Unicode {
  static final int TYPE = 0, ALPHABETIC = 1, UPPER = 2, LOWER = 3, MIRRORED = 4, IDEOGRAPHIC = 5, IGNORABLE = 6, START = 7, PART = 8, DIRECTION = 9, NUMERIC = 10;
  /** For the small sigma at the end of a word: letters with two cases, and characters to skip. */
  private static final int CASED = 11, SKIPPED = 12;
  static final int TO_UPPER = 0, TO_LOWER = 1, TO_TITLE = 2;
  private static final int[][] from = new int[13][], value = new int[13][], map = new int[3][];
  /** Upper case with several letters. */
  private static final Map<Integer, String> special = new HashMap<>();
  static {
    String[] l;
    try (java.io.InputStream in = Resources.library("unicode.txt")) { l = new String(in.readAllBytes(), java.nio.charset.StandardCharsets.ISO_8859_1).split("\n"); } catch (java.io.IOException e) { throw new InternalError(e); }
    for (int k = 0; k < 13; k++) {
      String[] x = l[k < 11 ? k : k + 4].split(" ");
      int n = x.length - 1, at = 0;
      from[k] = new int[n];
      value[k] = new int[n];
      for (int i = 0; i < n; i++) { int c = x[i + 1].indexOf(':'); from[k][i] = at; at += Integer.parseInt(x[i + 1].substring(0, c), 36); value[k][i] = Integer.parseInt(x[i + 1].substring(c + 1), 36); }
    }
    for (int k = 0; k < 3; k++) {
      String[] x = l[11 + k].split(" ");
      map[k] = new int[4 * (x.length - 1)];
      for (int i = 1; i < x.length; i++) { String[] y = x[i].split(":"); for (int j = 0; j < 4; j++) map[k][4 * i - 4 + j] = Integer.parseInt(y[j], 36); }
    }
    for (String x : l[14].split(" ")) if (!x.equals("special")) { String[] y = x.split(":"); char[] c = new char[y.length - 1]; for (int j = 0; j < c.length; j++) c[j] = (char) Integer.parseInt(y[j + 1], 36); special.put(Integer.parseInt(y[0], 36), new String(c)); }
  }
  static int of(int k, int c) { int i = Arrays.binarySearch(from[k], c); return c < 0 || c > 0x10ffff ? 0 : value[k][i < 0 ? -i - 2 : i]; }
  static boolean is(int k, int c) { return of(k, c) != 0; }
  static boolean cased(int c) { return is(CASED, c); }
  static boolean ignorable(int c) { return is(SKIPPED, c); }
  static int to(int k, int c) {
    int[] m = map[k];
    int a = 0, b = m.length / 4 - 1;
    while (a < b) { int mid = (a + b + 1) >>> 1; if (m[4 * mid] <= c) a = mid; else b = mid - 1; }
    int d = c - m[4 * a], step = m[4 * a + 2];
    return d >= 0 && d % step == 0 && d / step < m[4 * a + 1] ? c + m[4 * a + 3] : c;
  }
  /** The upper case of a character in a text. */
  static String upper(int c) { String s = special.get(c); return s != null ? s : new String(Character.toChars(to(TO_UPPER, c))); }
}
