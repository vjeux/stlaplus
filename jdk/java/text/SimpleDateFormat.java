package java.text;

import java.util.*;

public class SimpleDateFormat extends DateFormat {
  private final String p;
  public SimpleDateFormat(String p) { this(p, Locale.getDefault(Locale.Category.FORMAT)); }
  public SimpleDateFormat(String p, Locale l) { if (p == null || l == null) throw new NullPointerException(); this.p = p; new DateText(0, zone).format(p, zone); }
  public String toPattern() { return p; }
  String date(Date d) { return new DateText(d.getTime(), zone).format(p, zone); }
  public Date parse(String s) throws ParseException {
    int at = 0, y = 1970, mo = 1, d = 1, h = 0, mi = 0, sec = 0, ms = 0;
    boolean ok = true;
    for (int i = 0; i < p.length() && ok; ) {
      char c = p.charAt(i);
      if (c == '\'') { int e = p.indexOf('\'', i + 1); String t = p.substring(i + 1, e); ok = s.startsWith(t, at); at += t.length(); i = e + 1; continue; }
      if (!Character.isLetter(c)) { ok = at < s.length() && s.charAt(at) == c; at++; i++; continue; }
      int n = 1;
      while (i + n < p.length() && p.charAt(i + n) == c) n++;
      boolean next = i + n < p.length() && Character.isLetter(p.charAt(i + n));
      i += n;
      int from = at, v = 0;
      while (at < s.length() && Character.isDigit(s.charAt(at)) && !(next && at - from == n)) v = v * 10 + s.charAt(at++) - '0';
      ok = at > from;
      switch (c) {
        case 'y': y = n == 2 && at - from == 2 ? v + (v < 50 ? 2000 : 1900) : v; break;
        case 'M': mo = v; break;
        case 'd': d = v; break;
        case 'H': h = v; break;
        case 'm': mi = v; break;
        case 's': sec = v; break;
        case 'S': ms = v; break;
        default: ok = false;
      }
    }
    if (!ok || at == 0) throw new ParseException("Unparseable date: \"" + s + "\"", Math.min(at, s.length()));
    long t = (DateText.days(y, mo, d) * 86400 + h * 3600 + mi * 60 + sec) * 1000 + ms;
    return new Date(t - zone.getOffset(t - zone.getOffset(t)));
  }
}
