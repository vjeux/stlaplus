package java.text;

import java.util.*;

/** Dates by a pattern such as `yyyy-MM-dd'T'HH:mm:ss`, with the words, the digits and the calendar of a locale. */
public class SimpleDateFormat extends DateFormat {
  private static final String LETTERS = "GyMdkHmsSEDFwWahKzZYuXL";
  private String p;
  private final Locale locale;
  private final int calendar;
  private int week;
  private DateFormatSymbols symbols;
  private boolean alone; // months stand alone: there are no other parts of a date
  private boolean given; // the words are those of `symbols`, which the program has set
  private Date first; // of the hundred years in which years with two digits are
  public SimpleDateFormat() { this(LocaleData.of(Locale.getDefault(Locale.Category.FORMAT)).date(SHORT, SHORT)); }
  public SimpleDateFormat(String pattern) { this(pattern, Locale.getDefault(Locale.Category.FORMAT)); }
  public SimpleDateFormat(String pattern, Locale l) {
    if (pattern == null || l == null) throw new NullPointerException();
    locale = l;
    calendar = DateText.calendar(l);
    week = LocaleData.week(l);
    zone = LocaleData.zone(l);
    symbols = new DateFormatSymbols(l);
    numberFormat = NumberFormat.getIntegerInstance(l);
    numberFormat.setGroupingUsed(false);
    alone = check(pattern);
    this.p = pattern;
    first = new Date(era());
  }
  public SimpleDateFormat(String pattern, DateFormatSymbols formatSymbols) { this(pattern, Locale.getDefault(Locale.Category.FORMAT)); symbols = (DateFormatSymbols) formatSymbols.clone(); given = true; }
  /** Eighty years ago. */
  private long era() { long now = System.currentTimeMillis(); DateText d = new DateText(now, zone); long days = DateText.usualDays(d.year - 80, d.month, 1) + Math.min(d.day, 28 + (d.month != 2 ? 3 : (d.year - 80) % 4 == 0 && ((d.year - 80) % 100 != 0 || (d.year - 80) % 400 == 0) ? 1 : 0)) - 1, t = days * 86400000 + ((d.hour * 60 + d.minute) * 60 + d.second) * 1000 + d.milli; return t - zone.getOffset(t - zone.getOffset(t)); }

  /** Complains about a wrong pattern, and answers whether it has nothing but a month. */
  private static boolean check(String p) {
    boolean quoted = false;
    int months = 0, others = 0;
    int n = p.length();
    for (int i = 0; i < n; ) {
      char c = p.charAt(i);
      if (c == '\'') { if (i + 1 < n && p.charAt(i + 1) == '\'') i += 2; else { quoted = !quoted; i++; } continue; }
      if (quoted || !(c >= 'a' && c <= 'z' || c >= 'A' && c <= 'Z')) { i++; continue; }
      if (LETTERS.indexOf(c) < 0) throw new IllegalArgumentException("Illegal pattern character '" + c + "'");
      int k = i;
      while (i < n && p.charAt(i) == c) i++;
      if (c == 'M') months++; else others++;
      char next = i < n ? p.charAt(i) : 0;
      if (c == 'X' && i - k > 3 && !((next >= 'a' && next <= 'z' || next >= 'A' && next <= 'Z') && LETTERS.indexOf(next) < 0)) throw new IllegalArgumentException("invalid ISO 8601 format: length=" + (i - k));
    }
    if (quoted) throw new IllegalArgumentException("Unterminated quote");
    return others == 0 && months < 2;
  }

  public String toPattern() { return p; }
  public void applyPattern(String pattern) { alone = check(pattern); this.p = pattern; }
  public String toLocalizedPattern() { return translate(LETTERS.substring(0, 19), symbols.getLocalPatternChars()); }
  public void applyLocalizedPattern(String pattern) { String q = p; p = pattern; try { String r = translate(symbols.getLocalPatternChars(), LETTERS); alone = check(r); p = r; } catch (IllegalArgumentException e) { p = q; throw e; } }
  private String translate(String from, String to) {
    StringBuilder b = new StringBuilder();
    boolean quoted = false;
    for (int i = 0; i < p.length(); i++) {
      char c = p.charAt(i);
      if (c == '\'') quoted = !quoted;
      else if (!quoted && (c >= 'a' && c <= 'z' || c >= 'A' && c <= 'Z')) { int k = from.indexOf(c); if (k < 0) { if (LETTERS.indexOf(c) < 0) throw new IllegalArgumentException("Illegal pattern  character '" + c + "'"); } else if (k < to.length()) c = to.charAt(k); }
      b.append(c);
    }
    if (quoted) throw new IllegalArgumentException("Unfinished quote in pattern");
    return b.toString();
  }
  public DateFormatSymbols getDateFormatSymbols() { return (DateFormatSymbols) symbols.clone(); }
  public void setDateFormatSymbols(DateFormatSymbols newFormatSymbols) { symbols = (DateFormatSymbols) newFormatSymbols.clone(); given = true; }
  public Date get2DigitYearStart() { return (Date) first.clone(); }
  public void set2DigitYearStart(Date startDate) { first = new Date(startDate.getTime()); }

  private char zero() { return numberFormat instanceof DecimalFormat ? ((DecimalFormat) numberFormat).getDecimalFormatSymbols().getZeroDigit() : '0'; }
  private void digits(StringBuilder b, int v, int n, char zero) { digits(b, v, n, zero, Integer.MAX_VALUE); }
  /** At least n digits, and the last ones if there are more than `most`. */
  private void digits(StringBuilder b, int v, int n, char zero, int most) {
    if (v >= 0) { b.append(DateText.pad(most == 2 ? v % 100 : v, n, zero)); return; }
    numberFormat.setMinimumIntegerDigits(n);
    numberFormat.setMaximumIntegerDigits(most);
    b.append(numberFormat.format((long) v));
  }
  String date(Date when) {
    DateText d = new DateText(when.getTime(), zone, calendar);
    LocaleData t = LocaleData.of(locale);
    char zero = zero();
    StringBuilder b = new StringBuilder();
    int n = p.length();
    for (int i = 0; i < n; ) {
      char c = p.charAt(i);
      if (c == '\'') {
        if (i + 1 < n && p.charAt(i + 1) == '\'') { b.append('\''); i += 2; continue; }
        for (i++; i < n; i++) { if (p.charAt(i) != '\'') b.append(p.charAt(i)); else if (i + 1 < n && p.charAt(i + 1) == '\'') { b.append('\''); i++; } else break; }
        i++;
        continue;
      }
      if (!(c >= 'a' && c <= 'z' || c >= 'A' && c <= 'Z')) { b.append(c); i++; continue; }
      int k = i;
      while (i < n && p.charAt(i) == c) i++;
      k = i - k;
      int year = d.year, w;
      switch (c) {
        case 'G':
          if (d.kind == DateText.USUAL || d.kind == DateText.PURE) b.append(!given && k < 4 ? t.alone(3, 1)[d.era] : symbols.getEras()[d.era]);
          else b.append(given && d.kind == DateText.BUDDHIST ? symbols.getEras()[d.era] : t.era(d.era, k >= 4));
          break;
        case 'Y': if (d.kind != DateText.JAPANESE) { int[] y = {0}; d.week(week, y); year = y[0]; } // fall through
        case 'y':
          if (d.kind != DateText.JAPANESE) digits(b, year, k, zero, k == 2 ? 2 : Integer.MAX_VALUE);
          else if (k >= 4 && year == 1 && d.era > 0 && locale.getLanguage().equals("ja")) b.append('\u5143');
          else digits(b, year, k >= 4 ? 1 : k, zero);
          break;
        case 'M': if (k < 3) digits(b, d.month, k, zero); else b.append((given || !alone && d.kind != DateText.JAPANESE ? k == 3 ? symbols.getShortMonths() : symbols.getMonths() : t.alone(0, (alone ? 3 : 0) + (k == 3 ? 1 : 0)))[d.month - 1]); break;
        case 'L': if (k < 3) digits(b, d.month, k, zero); else b.append(t.alone(0, k == 3 ? 4 : 3)[d.month - 1]); break;
        case 'd': digits(b, d.day, k, zero); break;
        case 'D': digits(b, d.dayOfYear, k, zero); break;
        case 'F': digits(b, (d.dayInMonth - 1) / 7 + 1, k, zero); break;
        case 'w': digits(b, d.week(week, new int[1]), k, zero); break;
        case 'W': digits(b, d.weekOfMonth(week), k, zero); break;
        case 'u': digits(b, d.weekday == 0 ? 7 : d.weekday, k, zero); break;
        case 'H': digits(b, d.hour, k, zero); break;
        case 'k': digits(b, d.hour == 0 ? 24 : d.hour, k, zero); break;
        case 'h': digits(b, (d.hour + 11) % 12 + 1, k, zero); break;
        case 'K': digits(b, d.hour % 12, k, zero); break;
        case 'm': digits(b, d.minute, k, zero); break;
        case 's': digits(b, d.second, k, zero); break;
        case 'S': digits(b, d.milli, k, zero); break;
        case 'E': b.append(!given && d.kind == DateText.JAPANESE ? t.alone(1, k >= 4 ? 0 : 1)[d.weekday] : (k >= 4 ? symbols.getWeekdays() : symbols.getShortWeekdays())[d.weekday + 1]); break;
        case 'a': b.append((!given && d.kind == DateText.JAPANESE ? t.alone(2, 1) : symbols.getAmPmStrings())[d.hour < 12 ? 0 : 1]); break;
        case 'z': b.append(zone.getDisplayName(zone.inDaylightTime(when), k >= 4 ? TimeZone.LONG : TimeZone.SHORT, locale)); break;
        case 'Z': b.append(DateText.zone(d.offset, "")); break;
        default: b.append(d.offset == 0 ? "Z" : k == 1 ? DateText.zone(d.offset, "").substring(0, 3) : DateText.zone(d.offset, k == 3 ? ":" : "")); // X
      }
    }
    return b.toString();
  }

  /** The name at a place of a text that is the longest, whatever its case, or -1. */
  private static int name(String s, int at, String[] names) {
    int best = -1, most = 0;
    for (int i = 0; i < names.length; i++) if (names[i] != null && names[i].length() > most && s.regionMatches(true, at, names[i], 0, names[i].length())) { best = i; most = names[i].length(); }
    return best;
  }
  /** The names of months that count for M or L. */
  private String[][] months(LocaleData t, char c) {
    if (given) return new String[][] {symbols.getMonths(), symbols.getShortMonths()};
    String[][] in = calendar == DateText.JAPANESE ? new String[][] {t.alone(0, 0), t.alone(0, 1)} : new String[][] {symbols.getMonths(), symbols.getShortMonths()}, alone = {t.alone(0, 3), t.alone(0, 4)};
    return c == 'L' ? new String[][] {in[0], in[1], alone[0], alone[1]} : this.alone ? alone : in;
  }
  /** Reads one of some names, and says in `part` which one. Answers the place behind it, or -1. */
  private static int name(String s, int at, String[][] all, int[] part, int shift) {
    int most = -1;
    for (String[] a : all) { int j = a == null ? -1 : name(s, at, a); if (j >= 0 && a[j].length() > most) { most = a[j].length(); part[0] = j + shift; } }
    return most < 0 ? -1 : at + most;
  }
  private static boolean letter(char c) { return c >= 'a' && c <= 'z' || c >= 'A' && c <= 'Z'; }
  /** Whether digits stand for the field that begins at i. */
  private boolean digits(int i) { char c = i < p.length() ? p.charAt(i) : ' '; return c == 'M' || c == 'L' ? !p.startsWith(c == 'M' ? "MMM" : "LLL", i) : letter(c) && "GEazZX".indexOf(c) < 0; }

  public Date parse(String s, ParsePosition pos) {
    int at = pos.index, n = p.length(), next = 0, century = Integer.MIN_VALUE;
    int[] v = new int[DateText.PARTS], o = new int[DateText.PARTS], x = new int[1];
    Integer away = null; // milliseconds from Greenwich
    LocaleData t = LocaleData.of(locale);
    for (int i = 0; i < n; ) {
      char c = p.charAt(i);
      if (!letter(c)) {
        int e = i + 1;
        String text = String.valueOf(c);
        if (c == '\'') { StringBuilder b = new StringBuilder(); if (e < n && p.charAt(e) == '\'') { b.append('\''); e++; } else { for (; e < n; e++) { if (p.charAt(e) != '\'') b.append(p.charAt(e)); else if (e + 1 < n && p.charAt(e + 1) == '\'') { b.append('\''); e++; } else break; } e++; } text = b.toString(); }
        for (int j = 0; j < text.length(); j++, at++) if (at >= s.length() || s.charAt(at) != text.charAt(j)) { pos.errorIndex = at; return null; }
        i = e;
        continue;
      }
      int k = i;
      while (i < n && p.charAt(i) == c) i++;
      k = i - k;
      int before = at;
      while (at < s.length() && (s.charAt(at) == ' ' || s.charAt(at) == '\t')) at++;
      if (at >= s.length()) { pos.errorIndex = before; return null; }
      int e = -1, f = -1;
      if (c == 'z' || c == 'Z' || c == 'X') {
        int[] ms = {0};
        e = away(s, at, c, k, ms);
        if (e < 0) { pos.errorIndex = -e - 1; return null; }
        away = ms[0] == Integer.MAX_VALUE ? null : ms[0];
        at = e;
        continue;
      }
      if (c == 'G') {
        f = DateText.ERA;
        String[] few = new String[calendar == DateText.JAPANESE ? 6 : 2], full = new String[few.length];
        if (!given) for (int j = 0; j < few.length; j++) { boolean own = calendar == DateText.JAPANESE || calendar == DateText.BUDDHIST; few[j] = own ? t.era(j, false) : t.alone(3, 1)[j]; full[j] = own ? t.era(j, true) : t.alone(3, 0)[j]; }
        e = name(s, at, given ? new String[][] {symbols.getEras()} : new String[][] {full, few, calendar == DateText.USUAL || calendar == DateText.PURE ? symbols.getEras() : null}, x, 0);
      } else if (c == 'E') { f = DateText.WEEKDAY; e = name(s, at, given || calendar != DateText.JAPANESE ? new String[][] {tail(symbols.getWeekdays()), tail(symbols.getShortWeekdays())} : new String[][] {t.alone(1, 0), t.alone(1, 1)}, x, 1); }
      else if (c == 'a') { f = DateText.HALF; e = name(s, at, new String[][] {given || calendar != DateText.JAPANESE ? symbols.getAmPmStrings() : t.alone(2, 1)}, x, 0); }
      else if ((c == 'M' || c == 'L') && k >= 3) { f = DateText.MONTH; e = name(s, at, months(t, c), x, 1); }
      else {
        // Digits, as many as there are letters if other digits can come behind them.
        boolean close = digits(i);
        if (close && before + k > s.length()) { pos.errorIndex = at; return null; }
        // The first year of an era of Japan has a name. If there is no year at all there, Java takes the year 0.
        boolean japan = calendar == DateText.JAPANESE && (c == 'y' || c == 'Y');
        if (japan && k >= 4 && s.charAt(before) == '\u5143' && locale.getLanguage().equals("ja")) { v[c == 'y' ? DateText.YEAR : DateText.WEEK_YEAR] = 1; o[c == 'y' ? DateText.YEAR : DateText.WEEK_YEAR] = ++next; at = before + 1; continue; }
        ParsePosition q = new ParsePosition(at);
        Number r = numberFormat.parse(close ? s.substring(0, before + k) : s, q);
        if (r != null) {
          e = q.index;
          int d = r.intValue();
          if (d < 0 && !close && i < n && p.charAt(i) == '-' && (e == s.length() ? s.charAt(e - 1) == '-' : s.charAt(e) != '-') && s.charAt(e - 1) == '-') { d = -d; e--; }
          x[0] = d;
          switch (c) {
            case 'y': case 'Y': {
              f = c == 'y' ? DateText.YEAR : DateText.WEEK_YEAR;
              if (k > 2 || calendar == DateText.JAPANESE || e - at != 2 || !Character.isDigit(s.charAt(at)) || !Character.isDigit(s.charAt(at + 1))) break;
              // Of the hundred years from `first` on. If it is that year itself, the rest of the date decides.
              int from = new DateText(first.getTime(), zone, calendar).year;
              x[0] = from / 100 * 100 + d + (d < from % 100 ? 100 : 0);
              if (d == from % 100) century = f;
              break;
            }
            case 'M': case 'L': f = DateText.MONTH; break;
            case 'd': f = DateText.DAY; break;
            case 'D': f = DateText.DAY_OF_YEAR; break;
            case 'F': f = DateText.IN_MONTH; break;
            case 'w': f = DateText.WEEK; break;
            case 'W': f = DateText.WEEK_OF_MONTH; break;
            case 'u': f = DateText.WEEKDAY; if (d > 0 && d < 8) x[0] = d % 7 + 1; break;
            case 'H': f = DateText.HOUR; break;
            case 'k': f = DateText.HOUR; if (d == 24) x[0] = 0; break;
            case 'h': f = DateText.SMALL_HOUR; if (d == 12) x[0] = 0; break;
            case 'K': f = DateText.SMALL_HOUR; break;
            case 'm': f = DateText.MINUTE; break;
            case 's': f = DateText.SECOND; break;
            default: f = DateText.MILLI; break;
          }
        } else if (japan) { f = c == 'y' ? DateText.YEAR : DateText.WEEK_YEAR; e = at; x[0] = 0; }
      }
      // Java looks for names at the place before the spaces.
      if (e < 0 || at > before && ("GEa".indexOf(c) >= 0 || f == DateText.MONTH && k >= 3)) { pos.errorIndex = at; return null; }
      at = e;
      v[f] = x[0];
      o[f] = ++next;
    }
    long r = when(v, o, away);
    if (century != Integer.MIN_VALUE && r < first.getTime()) { if (o[DateText.YEAR] > 0) v[DateText.YEAR] += 100; if (o[DateText.WEEK_YEAR] > 0) v[DateText.WEEK_YEAR] += 100; r = when(v, o, away); }
    if (!lenient && !fits(r, v, o, away)) { pos.errorIndex = pos.index; return null; }
    pos.index = at;
    return new Date(r);
  }
  private static String[] tail(String[] a) { return Arrays.copyOfRange(a, 1, a.length); }
  private long when(int[] v, int[] o, Integer away) {
    long r = DateText.time(calendar, week, v, o);
    if (away != null) return r - away;
    // Of two times when the clocks go back it is the later one, and one that does not exist when they go forward is what it would be without that.
    int before = zone.getOffset(r - 86400000), after = zone.getOffset(r + 86400000);
    return before == after || zone.getOffset(r - after) == after ? r - after : r - before;
  }
  /** Whether the time that comes out has all the parts that the text said. */
  private boolean fits(long r, int[] v, int[] o, Integer away) {
    DateText d = new DateText(away == null ? r : r + away, away == null ? zone : TimeZone.getTimeZone("UTC"), calendar);
    int[] y = {0};
    int w = d.week(week, y);
    int[] is = {d.era, d.year, y[0], d.month, d.day, d.dayOfYear, d.weekday + 1, w, d.weekOfMonth(week), (d.dayInMonth - 1) / 7 + 1, d.hour, d.hour % 12, d.hour / 12, d.minute, d.second, d.milli};
    for (int i = 0; i < is.length; i++) if (o[i] > 0 && is[i] != v[i]) return false;
    return true;
  }
  /** Reads a zone or a distance from Greenwich: `+0130` for Z, `+01:30` with GMT before it, and what X writes. Answers the place behind it, or -1 less the place of the mistake. */
  private int away(String s, int at, char c, int k, int[] ms) {
    int n = s.length();
    char x = s.charAt(at);
    if (c == 'X') {
      if (x == 'Z') return at + 1;
      if (x != '+' && x != '-') return -at - 2;
      return hours(s, at + 1, k > 1 ? 2 : 0, k == 3, x == '-', ms);
    }
    if (x == '+' || x == '-') return hours(s, at + 1, 2, false, x == '-', ms);
    if (s.regionMatches(true, at, "GMT", 0, 3)) {
      if (at + 3 >= n || s.charAt(at + 3) != '+' && s.charAt(at + 3) != '-') return at + 3;
      return hours(s, at + 4, 1, true, s.charAt(at + 3) == '-', ms);
    }
    String[] a = {zone.getDisplayName(false, 0, locale), zone.getDisplayName(true, 0, locale), zone.getDisplayName(false, 1, locale), zone.getDisplayName(true, 1, locale)};
    int j = name(s, at, a);
    if (j < 0) { if (!s.regionMatches(true, at, "UTC", 0, 3)) return -at - 1; return at + 3; }
    ms[0] = a[j / 2 * 2].equals(a[j / 2 * 2 + 1]) ? Integer.MAX_VALUE : zone.getRawOffset() + (j % 2 == 1 ? 3600000 : 0);
    return at + a[j].length();
  }
  /** Reads `0130` or `01:30`. `minutes` is 0 if there are none, 1 if the hour can have one digit, and 2 for two digits each. */
  private static int hours(String s, int at, int minutes, boolean colon, boolean minus, int[] ms) {
    int n = s.length(), h = at < n ? digit(s.charAt(at)) : -1;
    if (h < 0) return -at - 1;
    at++;
    int d = at < n ? digit(s.charAt(at)) : -1;
    if (d >= 0) { h = h * 10 + d; if (h > 23) return -at - 1; at++; } else if (minutes != 1) return -at - 1;
    int m = 0;
    if (minutes > 0) {
      if (colon) { if (at >= n || s.charAt(at) != ':') return -at - 1; at++; }
      for (int i = 0; i < 2; i++, at++) { d = at < n ? digit(s.charAt(at)) : -1; if (d < 0) return -at - 1; m = m * 10 + d; }
      if (m > 59) return -at;
    }
    ms[0] = (h * 60 + m) * 60000 * (minus ? -1 : 1);
    return at;
  }
  private static int digit(char c) { return c >= '0' && c <= '9' ? c - '0' : -1; }
  public boolean equals(Object obj) { return obj != null && getClass() == obj.getClass() && p.equals(((SimpleDateFormat) obj).p) && symbols.equals(((SimpleDateFormat) obj).symbols) && zone.equals(((SimpleDateFormat) obj).zone); }
  public int hashCode() { return p.hashCode(); }
  public Object clone() { SimpleDateFormat f = (SimpleDateFormat) super.clone(); f.symbols = (DateFormatSymbols) symbols.clone(); f.numberFormat = (NumberFormat) numberFormat.clone(); return f; }
}
