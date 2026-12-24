package java.util;

/** The parts of a time in one of Java's calendars, for all classes that print dates. */
public final class DateText {
  /** The calendar of java.time, the usual one with the days of Julius Caesar before October 15, 1582, those of Thailand and Japan, and the usual one without a change in 1582. */
  public static final int ISO = 0, USUAL = 1, BUDDHIST = 2, JAPANESE = 3, PURE = 4;
  public final int kind, era, year; // the year of the era; it can be below one only in the calendar of java.time and in that of Japan
  public final int month, day, hour, minute, second, milli, weekday, offset; // month from 1, weekday from 0 = Sunday, offset in seconds
  public final int dayOfYear, dayInMonth; // from 1. The second counts the days that there are, so it can be less than `day` in 1582
  public final long time;
  private final long days, start, next, from; // days since 1970: of this day, of the first one of its year and of the next year, and of its month
  private final int full; // the year from 1, and 0 and less before that

  private static final long REFORM = -141427;
  /** When the eras of Japan begin: Meiji, Taisho, Showa, Heisei, Reiwa. */
  private static final long[] ERAS = {days(1868, 1, 1), days(1912, 7, 30), days(1926, 12, 25), days(1989, 1, 8), days(2019, 5, 1)};

  public DateText(long ms, TimeZone z) { this(ms, z, USUAL); }
  public DateText(long ms, TimeZone z, int kind) {
    time = ms;
    this.kind = kind;
    offset = z.getOffset(ms) / 1000;
    long s = Math.floorDiv(ms, 1000L) + offset, d = Math.floorDiv(s, 86400L);
    milli = (int) Math.floorMod(ms, 1000L);
    int t = (int) Math.floorMod(s, 86400L);
    hour = t / 3600;
    minute = t / 60 % 60;
    second = t % 60;
    weekday = (int) Math.floorMod(d + 4, 7L);
    days = d;
    boolean old = d < REFORM && (kind == USUAL || kind == BUDDHIST);
    // Days since March 1 of the year 0, in cycles of 400 years, or of 4 years.
    long n = d + (old ? 719470 : 719468), cycle = Math.floorDiv(n, old ? 1461L : 146097L);
    int in = (int) (n - cycle * (old ? 1461 : 146097)), y = old ? (in - in / 1460) / 365 : (in - in / 1460 + in / 36524 - in / 146096) / 365, doy = in - (365 * y + y / 4 - (old ? 0 : y / 100)), mp = (5 * doy + 2) / 153;
    day = doy - (153 * mp + 2) / 5 + 1;
    month = mp < 10 ? mp + 3 : mp - 9;
    full = (int) (y + cycle * (old ? 4 : 400)) + (month <= 2 ? 1 : 0);
    long a = first(full), b = first(full + 1);
    int e = 0;
    if (kind == JAPANESE) {
      while (e < ERAS.length && d >= ERAS[e]) e++;
      if (e > 0) a = Math.max(a, ERAS[e - 1]);
      if (e < ERAS.length) b = Math.min(b, ERAS[e]);
      year = e == 0 ? full : full - new DateText(ERAS[e - 1] * 86400000, UTC, ISO).full + 1;
    } else if (kind == ISO) { year = full; e = full > 0 ? 1 : 0; }
    else { e = full > 0 ? 1 : 0; year = (full > 0 ? full : 1 - full) + (kind == BUDDHIST ? 543 : 0); }
    era = e;
    start = a;
    next = b;
    dayOfYear = (int) (d - a) + 1;
    long m = month == 10 && full == 1582 && !old && (kind == USUAL || kind == BUDDHIST) ? days(1582, 10, 11) : d - day + 1;
    dayInMonth = (int) (d - m) + 1;
    from = kind == JAPANESE ? Math.max(m, a) : m;
  }
  private static final TimeZone UTC = TimeZone.getTimeZone("GMT+00:00");
  /** The first day of a year. */
  private long first(int y) { return y > 1582 || kind != USUAL && kind != BUDDHIST ? days(y, 1, 1) : Math.floorDiv((y - 1) * 1461L, 4) - 719164; }
  /** The first day of the first week of the year that begins at a day. */
  private static long week(long from, int w) { long s = from - Math.floorMod(from + 4 - (w / 10 - 1), 7L); return from - s <= 7 - w % 10 ? s : s + 7; }
  /** The number of the week, and in `year` the year that it belongs to. `w` says how weeks are counted, see LocaleData.week. */
  public int week(int w, int[] year) {
    long s = week(start, w), n = week(next, w);
    int own = kind != BUDDHIST ? full : full > 0 ? full + 543 : full - 543;
    if (days >= s || days >= n) {
      boolean later = days >= n;
      year[0] = later ? own + 1 : own;
      // Before Christ Java takes the days in December that belong to the next year from another year, the one without a minus.
      if (full <= 0 && days >= next - 6 && (kind == USUAL || kind == BUDDHIST)) { long k = Math.floorMod(first(kind == BUDDHIST ? 1086 - full : -full) + 4 - (w / 10 - 1), 7L); year[0] = k <= 7 - w % 10 && days >= next - k ? own + 1 : own; }
      return (int) ((days - (later ? n : s)) / 7) + 1;
    }
    year[0] = kind == BUDDHIST && full == 1583 ? own : own - 1; // a mistake of Java
    return (int) ((days - week(kind == JAPANESE ? new DateText((start - 1) * 86400000, UTC, kind).start : first(full - 1), w)) / 7) + 1;
  }
  public int weekOfMonth(int w) { return (int) Math.floorDiv(days - week(from, w), 7L) + 1; }

  /** The year that has the d-th day after 1970-01-01. */
  static int year(long d) { int y = (int) Math.floorDiv(d * 400, 146097L) + 1970; while (days(y, 1, 1) > d) y--; while (days(y + 1, 1, 1) <= d) y++; return y; }
  /** Days from 1970-01-01 to a date. */
  public static long days(int y, int m, int d) {
    y += Math.floorDiv(m - 1, 12);
    m = Math.floorMod(m - 1, 12) + 1;
    if (m <= 2) y--;
    long era = Math.floorDiv(y, 400);
    int yoe = (int) (y - era * 400), doy = (153 * (m + (m > 2 ? -3 : 9)) + 2) / 5 + d - 1;
    return era * 146097 + yoe * 365 + yoe / 4 - yoe / 100 + doy - 719468;
  }
  /** The same with the days of Julius Caesar for those before October 15, 1582. */
  public static long usualDays(int y, int m, int d) {
    long r = days(y, m, d);
    if (r >= REFORM) return r;
    y += Math.floorDiv(m - 1, 12);
    m = Math.floorMod(m - 1, 12) + 1;
    if (m <= 2) y--;
    return Math.floorDiv(y * 1461L, 4) + (153 * (m + (m > 2 ? -3 : 9)) + 2) / 5 + d - 1 - 719470;
  }
  // The parts of a date that a text can have, for `time`.
  public static final int ERA = 0, YEAR = 1, WEEK_YEAR = 2, MONTH = 3, DAY = 4, DAY_OF_YEAR = 5, WEEKDAY = 6, WEEK = 7, WEEK_OF_MONTH = 8, IN_MONTH = 9, HOUR = 10, SMALL_HOUR = 11, HALF = 12, MINUTE = 13, SECOND = 14, MILLI = 15, PARTS = 16;
  /**
   * What the parts of a date mean, in milliseconds without a time zone. `o` says in which order they came, 0 for those that are missing. If they contradict
   * each other, those that came last count: a day, a day of the year, or a week or a number together with a weekday (from 1 = Sunday).
   */
  public static long time(int kind, int w, int[] v, int[] o) {
    int small = both(o, SMALL_HOUR, HALF);
    boolean usual = o[HOUR] > 0 && o[HOUR] >= small;
    long hour = usual ? v[HOUR] : v[SMALL_HOUR] + (v[HALF] == 1 ? 12 : 0);
    long t = ((hour * 60 + v[MINUTE]) * 60 + v[SECOND]) * 1000 + v[MILLI], d = Math.floorDiv(t, 86400000L);
    return day(kind, w, v, o, d) * 86400000 + t - d * 86400000;
  }
  private static int both(int[] o, int a, int b) { return o[a] > 0 && o[b] > 0 ? Math.max(o[a], o[b]) : 0; }
  /** The day, and `more` days later. */
  private static long day(int kind, int w, int[] v, int[] o, long more) {
    boolean weeks = kind != JAPANESE && o[WEEK_YEAR] > o[YEAR], change = kind == USUAL || kind == BUDDHIST;
    int last = Math.max(o[YEAR], o[WEEK_YEAR]), y = last == 0 ? 1970 : v[last == o[YEAR] ? YEAR : WEEK_YEAR];
    long start = Long.MIN_VALUE;
    if (last > 0 && kind == BUDDHIST) y -= 543;
    if (kind == JAPANESE) { if (last > 0 || o[ERA] > 0) { int e = o[ERA] > 0 ? v[ERA] : ERAS.length; if (last == 0) y = 1; if (e > 0) { if (y == 1) start = ERAS[e - 1]; y += year(ERAS[e - 1]) - 1; } } }
    else if (!weeks) { if (o[ERA] > 0 && v[ERA] == 0) y = 1 - y; }
    else {
      // The era is the one of the day that the other parts mean.
      int[] others = o.clone();
      others[WEEK_YEAR] = 0;
      if (new DateText(time(kind, w, v, others), UTC).full <= 0) y = 1 - y;
      int n = o[WEEK] > 0 ? v[WEEK] : 1, first = w / 10, wd = o[WEEKDAY] > 0 ? v[WEEKDAY] : first;
      // A weekday that is none is a number from Monday, in a later or an earlier week.
      if (wd > 7) { n += (wd - 1) / 7; wd = (wd - 1) % 7 + 1; wd = wd % 7 + 1; }
      else if (wd < 1) { while (wd < 1) { wd += 7; n--; } wd = wd % 7 + 1; }
      long d = week(date(y, 1, 1, change && y <= 1582), w);
      if (change && y > 1582 && d < REFORM) d = week(date(y, 1, 1, true), w);
      d += 7 * (n - 1) + Math.floorMod(wd - first, 7);
      if (!change) return d + more;
      DateText t = new DateText(d * 86400000, UTC);
      // In the calendar of Thailand Java takes away the 543 years a second time.
      y = kind == USUAL ? t.full : t.full > 0 ? t.full - 543 : t.full + 543;
      v = new int[PARTS];
      o = new int[PARTS];
      v[MONTH] = t.month;
      v[DAY] = t.day;
      o[MONTH] = o[DAY] = 1;
    }
    // Years before 1582 are those of Julius Caesar to their end and beyond. Later ones are too if a day before October 15, 1582 comes out.
    long r = day(w, v, o, y, Math.max(start, date(y, 1, 1, change && y <= 1582)), change && y < 1582) + more;
    return change && y >= 1582 && r < REFORM ? day(w, v, o, y, date(y, 1, 1, true), true) + more : r;
  }
  private static long day(int w, int[] v, int[] o, int y, long start, boolean old) {
    int first = w / 10, wd = o[WEEKDAY] > 0 ? v[WEEKDAY] : first, m = o[MONTH] > 0 ? v[MONTH] : 1;
    int inWeek = both(o, WEEK_OF_MONTH, WEEKDAY), inMonth = both(o, IN_MONTH, WEEKDAY), inYear = both(o, WEEK, WEEKDAY);
    int last = Math.max(Math.max(o[DAY], o[DAY_OF_YEAR]), Math.max(inWeek, Math.max(inMonth, inYear)));
    if (last == 0) {
      inWeek = o[WEEK_OF_MONTH];
      inMonth = Math.max(o[IN_MONTH], o[WEEKDAY]);
      inYear = o[WEEK];
      last = Math.max(inWeek, Math.max(inMonth, inYear));
    }
    if (last == 0 || last == o[DAY]) return date(y, m, last == 0 ? 1 : v[DAY], old);
    if (last == o[DAY_OF_YEAR]) return start + v[DAY_OF_YEAR] - 1;
    // If the weekday came last, the later one of the others decides. Products with int are too big sometimes, in Java too.
    boolean year = last == inYear && !(last == inWeek && o[WEEK_OF_MONTH] >= o[WEEK]) && !(last == inMonth && o[IN_MONTH] >= o[WEEK]);
    if (year) return week(start, w) + 7L * (v[WEEK] - 1) + Math.floorMod(wd - first, 7);
    if (last == inWeek && (last != inMonth || o[WEEK_OF_MONTH] >= o[IN_MONTH])) return week(date(y, m, 1, old), w) + 7 * (v[WEEK_OF_MONTH] - 1) + Math.floorMod(wd - first, 7);
    int n = o[IN_MONTH] > 0 ? v[IN_MONTH] : 1;
    // A negative number counts from the end of the month.
    long d = n >= 0 ? date(y, m, 1, old) + 6 + 7 * (n - 1) : date(y, m + 1, 1, old) - 1 + 7 * (n + 1);
    return d - Math.floorMod(d + 4 - (wd - 1), 7L);
  }
  private static long date(int y, int m, int d, boolean old) {
    if (!old) return days(y, m, d);
    y += Math.floorDiv(m - 1, 12);
    m = Math.floorMod(m - 1, 12) + 1;
    return Math.floorDiv((m <= 2 ? y - 1 : y) * 1461L, 4) + (153 * (m + (m > 2 ? -3 : 9)) + 2) / 5 + d - 1 - 719470;
  }

  static String two(int v) { return v < 10 ? "0" + v : String.valueOf(v); }
  /** At least n digits, of those that begin with `zero`. Java takes a minus for a digit. */
  public static String pad(long v, int n, char zero) {
    String s = String.valueOf(v);
    if (s.length() < n) s = "0".repeat(n - s.length()) + s;
    if (zero == '0') return s;
    char[] c = s.toCharArray();
    for (int i = 0; i < c.length; i++) c[i] += zero - '0';
    return new String(c);
  }
  private static String pad(long v, int n) { return pad(v, n, '0'); }
  public static String zone(int offset, String sep) { int m = Math.abs(offset) / 60; return (offset < 0 ? "-" : "+") + two(m / 60) + sep + two(m % 60); }

  /** Which calendar a locale has. */
  public static int calendar(Locale l) { String c = LocaleData.of(l).calendar; return c != null ? c.equals("buddhist") ? BUDDHIST : JAPANESE : "iso8601".equals(l.getUnicodeLocaleType("ca")) ? PURE : USUAL; }

  /** One `%t` conversion of java.util.Formatter. */
  static String field(char c, Object a, Locale l, char zero) {
    long ms = a instanceof Long ? (Long) a : a instanceof Date ? ((Date) a).getTime() : 0;
    if (!(a instanceof Long) && !(a instanceof Date)) throw new IllegalFormatConversionException(c, a.getClass());
    if (l == null) l = Locale.US;
    LocaleData.check(l, false);
    TimeZone z = LocaleData.zone(l);
    DateText d = new DateText(ms, z, calendar(l));
    LocaleData t = LocaleData.of(l);
    StringBuilder b = new StringBuilder();
    d.field(b, c, z, t, l, zero);
    return b.toString();
  }
  private void field(StringBuilder b, char c, TimeZone z, LocaleData t, Locale l, char zero) {
    switch (c) {
      case 'Y': b.append(pad(year, 4, zero)); break;
      case 'y': b.append(pad(year % 100, 2, zero)); break;
      case 'C': b.append(pad(year / 100, 2, zero)); break;
      case 'm': b.append(pad(month, 2, zero)); break;
      case 'd': b.append(pad(day, 2, zero)); break;
      case 'e': b.append(pad(day, 1, zero)); break;
      case 'j': b.append(pad(dayOfYear, 3, zero)); break;
      case 'H': b.append(pad(hour, 2, zero)); break;
      case 'k': b.append(pad(hour, 1, zero)); break;
      case 'I': b.append(pad((hour + 11) % 12 + 1, 2, zero)); break;
      case 'l': b.append(pad((hour + 11) % 12 + 1, 1, zero)); break;
      case 'M': b.append(pad(minute, 2, zero)); break;
      case 'S': b.append(pad(second, 2, zero)); break;
      case 'L': b.append(pad(milli, 3, zero)); break;
      case 'N': b.append(pad(milli * 1000000L, 9, zero)); break;
      case 'B': b.append(t.names(LocaleData.MONTHS)[month - 1]); break;
      case 'b': case 'h': b.append(t.names(LocaleData.SHORT_MONTHS)[month - 1]); break;
      case 'A': b.append(t.names(LocaleData.DAYS)[weekday]); break;
      case 'a': b.append(t.names(LocaleData.SHORT_DAYS)[weekday]); break;
      case 'p': b.append(t.names(LocaleData.HALVES)[hour < 12 ? 0 : 1].toLowerCase(l)); break;
      case 's': b.append(pad(time / 1000, 1, zero)); break;
      case 'Q': b.append(pad(time, 1, zero)); break;
      case 'R': all(b, "H:M", z, t, l, zero); break;
      case 'T': all(b, "H:M:S", z, t, l, zero); break;
      case 'r': all(b, "I:M:S ", z, t, l, zero); b.append(t.names(LocaleData.HALVES)[hour < 12 ? 0 : 1].toLowerCase(l).toUpperCase(l)); break;
      case 'D': all(b, "m/d/y", z, t, l, zero); break;
      case 'F': all(b, "Y-m-d", z, t, l, zero); break;
      case 'Z': b.append(z.name(time, false, l)); break;
      case 'z': { int m = Math.abs(offset) / 60; b.append(offset < 0 ? '-' : '+').append(pad(m / 60 * 100 + m % 60, 4, zero)); break; }
      case 'c': all(b, "a b d T Z Y", z, t, l, zero); break;
      default: throw new UnknownFormatConversionException("t" + c);
    }
  }
  private void all(StringBuilder b, String p, TimeZone z, LocaleData t, Locale l, char zero) { for (int i = 0; i < p.length(); i++) { char c = p.charAt(i); if (c == ' ' || c == ':' || c == '/' || c == '-') b.append(c); else field(b, c, z, t, l, zero); } }

  /** Text of a pattern as in java.time. */
  public String format(String p, TimeZone z, Locale l) {
    LocaleData t = LocaleData.of(l);
    StringBuilder b = new StringBuilder();
    for (int i = 0; i < p.length(); ) {
      char c = p.charAt(i);
      if (c == '\'') {
        int e = p.indexOf('\'', i + 1);
        if (e == i + 1) b.append('\''); else b.append(p, i + 1, e < 0 ? p.length() : e);
        i = e < 0 ? p.length() : e + 1;
        continue;
      }
      if (!(c >= 'a' && c <= 'z' || c >= 'A' && c <= 'Z')) { b.append(c); i++; continue; }
      int n = 1;
      while (i + n < p.length() && p.charAt(i + n) == c) n++;
      i += n;
      switch (c) {
        // The year of the era, or the one that goes on below 1. A year with more digits than wanted has a sign.
        case 'y': case 'u': { int v = c == 'y' && year <= 0 ? 1 - year : year; b.append(n == 2 ? two(Math.abs(v % 100)) : (v < 0 ? "-" : n > 3 && Integer.toString(v).length() > n ? "+" : "") + pad(Math.abs(v), n)); break; }
        case 'M': b.append(n >= 3 ? t.alone(0, n == 3 ? l.getLanguage().equals("zh") && l.getCountry().equals("SG") && l.getScript().isEmpty() ? 4 : 1 : n == 4 ? 0 : 2)[month - 1] : pad(month, n)); break;
        case 'L': b.append(n >= 3 ? t.alone(0, n == 3 ? 4 : n == 4 ? 3 : 5)[month - 1] : pad(month, n)); break;
        case 'd': b.append(pad(day, n)); break;
        case 'D': b.append(pad(dayOfYear, n)); break;
        case 'H': b.append(pad(hour, n)); break;
        case 'k': b.append(pad(hour == 0 ? 24 : hour, n)); break;
        case 'h': b.append(pad((hour + 11) % 12 + 1, n)); break;
        case 'K': b.append(pad(hour % 12, n)); break;
        case 'm': b.append(pad(minute, n)); break;
        case 's': b.append(pad(second, n)); break;
        case 'S': b.append((pad(milli, 3) + "000000").substring(0, n)); break;
        case 'E': b.append(t.alone(1, n == 5 ? 2 : n == 4 ? 0 : 1)[weekday]); break;
        case 'a': b.append(t.alone(2, 1)[hour < 12 ? 0 : 1]); break;
        case 'z': b.append(z.name(time, n >= 4, l)); break;
        case 'Z': b.append(n < 4 ? zone(offset, "") : n == 4 ? offset == 0 ? "GMT" : "GMT" + zone(offset, ":") : offset == 0 ? "Z" : zone(offset, ":")); break;
        case 'X': case 'x': b.append(c == 'X' && offset == 0 ? "Z" : n == 1 && offset / 60 % 60 == 0 ? zone(offset, "").substring(0, 3) : zone(offset, n % 2 == 1 && n > 1 ? ":" : "")); break;
        default: throw new IllegalArgumentException("Illegal pattern character '" + c + "'");
      }
    }
    return b.toString();
  }
}
