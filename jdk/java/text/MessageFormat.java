package java.text;

import java.util.*;

public class MessageFormat extends Format {
  private final String p;
  public MessageFormat(String p) { this.p = p; }
  public MessageFormat(String p, Locale l) { this.p = p; }
  public static String format(String p, Object... a) { return new MessageFormat(p).text(a); }
  String text(Object o) {
    Object[] a = (Object[]) o;
    StringBuilder b = new StringBuilder();
    for (int i = 0; i < p.length(); i++) {
      char c = p.charAt(i);
      if (c == '\'') {
        if (i + 1 < p.length() && p.charAt(i + 1) == '\'') { b.append('\''); i++; continue; }
        int e = p.indexOf('\'', i + 1);
        b.append(p, i + 1, e < 0 ? p.length() : e);
        i = e < 0 ? p.length() : e;
      } else if (c == '{') {
        int e = p.indexOf('}', i);
        if (e < 0) throw new IllegalArgumentException("Unmatched braces in the pattern.");
        String s = p.substring(i + 1, e);
        int k = s.indexOf(','), n;
        try { n = Integer.parseInt((k < 0 ? s : s.substring(0, k)).trim()); } catch (NumberFormatException x) { throw new IllegalArgumentException("can't parse argument number: " + s); }
        Object v = a == null || n >= a.length ? "{" + n + "}" : a[n];
        b.append(v instanceof Number ? NumberFormat.getInstance().format(v) : String.valueOf(v));
        i = e;
      } else b.append(c);
    }
    return b.toString();
  }
}
