import java.util.*;

/** Small and capital letters in Turkish, Azerbaijani, Lithuanian and two other languages: a number for each block of texts, to compare with Java. */
public class Cases {
  static long hash;
  static void add(String s) { for (int i = 0; i < s.length(); i++) hash = hash * 1000003 + s.charAt(i); hash = hash * 1000003 + s.length(); }
  static void both(String s, Locale l) { add(s.toLowerCase(l)); add(s.toUpperCase(l)); }
  public static void main(String[] a) {
    String[] parts = {"I", "i", "J", "j", "\u0130", "\u0131", "\u0307", "\u0300", "\u0323", "\u0301", "\u012e", "\u012f", "\u00cc", "\u0128", "\u03a3", "x", " ", "\u0268", "\u1e2d", "\u1d62", "\ud835\udc22", "\ud800", "\u0345", "\u00df"};
    for (String t : new String[] {"tr", "az-Latn-AZ", "lt-LT", "en", "de"}) {
      Locale l = Locale.forLanguageTag(t);
      for (int c = 0; c < 0x110000; c++) { both(new String(Character.toChars(c)), l); if ((c & 0xffff) == 0xffff) { System.out.println(t + " " + (c >> 16) + " " + hash); hash = 0; } }
      for (int c = 0x300; c < 0x20000; c++) for (String s : new String[] {"I", "J", "i"}) { String m = new String(Character.toChars(c)); both(s + m + "\u0307", l); both(s + m + "\u0300", l); both(m + "\u0307", l); }
      System.out.println(t + " marks " + hash);
      hash = 0;
      int n = parts.length;
      for (int k = 0; k < n * n * n * n; k++) both(parts[k % n] + parts[k / n % n] + parts[k / n / n % n] + parts[k / n / n / n], l);
      System.out.println(t + " rows " + hash);
      hash = 0;
      Locale.setDefault(l);
      for (String s : parts) { add(s.toLowerCase()); add(s.toUpperCase()); }
      System.out.println(t + " default " + hash);
      hash = 0;
    }
  }
}
