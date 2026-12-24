package java.util;

/** Calendar arithmetic for all classes that print dates. */
public final class DateText {
  static final String[] MONTHS = {"January", "February", "March", "April", "May", "June", "July", "August", "September", "October", "November", "December"};
  static final String[] DAYS = {"Sunday", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday"};
  public final int year, month, day, hour, minute, second, milli, weekday, offset; // month from 1, weekday from 0 = Sunday, offset in seconds
  public final long time;

  public DateText(long ms, TimeZone z) {
    time = ms;
    offset = z.getOffset(ms) / 1000;
    long s = Math.floorDiv(ms, 1000L) + offset, d = Math.floorDiv(s, 86400L);
    milli = (int) Math.floorMod(ms, 1000L);
    int t = (int) Math.floorMod(s, 86400L);
    hour = t / 3600;
    minute = t / 60 % 60;
    second = t % 60;
    weekday = (int) Math.floorMod(d + 4, 7L);
    // Days since 0000-03-01, in cycles of 400 years.
    long n = d + 719468, era = Math.floorDiv(n, 146097L);
    int doe = (int) (n - era * 146097), yoe = (doe - doe / 1460 + doe / 36524 - doe / 146096) / 365, doy = doe - (365 * yoe + yoe / 4 - yoe / 100), mp = (5 * doy + 2) / 153;
    day = doy - (153 * mp + 2) / 5 + 1;
    month = mp < 10 ? mp + 3 : mp - 9;
    year = (int) (yoe + era * 400) + (month <= 2 ? 1 : 0);
  }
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
  static String two(int v) { return v < 10 ? "0" + v : String.valueOf(v); }
  static String pad(long v, int n) { String s = String.valueOf(v); return s.length() < n ? "0".repeat(n - s.length()) + s : s; }

  /** One `%t` conversion of java.util.Formatter. */
  static String field(char c, Object a) {
    long ms = a instanceof Long ? (Long) a : a instanceof Date ? ((Date) a).getTime() : 0;
    if (!(a instanceof Long) && !(a instanceof Date)) throw new IllegalFormatConversionException(c, a.getClass());
    DateText d = new DateText(ms, TimeZone.getDefault());
    switch (c) {
      case 'Y': return pad(d.year, 4);
      case 'y': return two(d.year % 100);
      case 'm': return two(d.month);
      case 'd': return two(d.day);
      case 'e': return String.valueOf(d.day);
      case 'H': return two(d.hour);
      case 'k': return String.valueOf(d.hour);
      case 'I': return two((d.hour + 11) % 12 + 1);
      case 'l': return String.valueOf((d.hour + 11) % 12 + 1);
      case 'M': return two(d.minute);
      case 'S': return two(d.second);
      case 'L': return pad(d.milli, 3);
      case 'B': return MONTHS[d.month - 1];
      case 'b': case 'h': return MONTHS[d.month - 1].substring(0, 3);
      case 'A': return DAYS[d.weekday];
      case 'a': return DAYS[d.weekday].substring(0, 3);
      case 'p': return d.hour < 12 ? "am" : "pm";
      case 's': return String.valueOf(Math.floorDiv(ms, 1000L));
      case 'Q': return String.valueOf(ms);
      case 'R': return field('H', a) + ":" + field('M', a);
      case 'T': return field('R', a) + ":" + field('S', a);
      case 'D': return field('m', a) + "/" + field('d', a) + "/" + field('y', a);
      case 'F': return field('Y', a) + "-" + field('m', a) + "-" + field('d', a);
      case 'Z': return TimeZone.getDefault().name(ms);
      case 'z': return zone(d.offset, "");
      case 'c': return field('a', a) + " " + field('b', a) + " " + field('d', a) + " " + field('T', a) + " " + field('Z', a) + " " + field('Y', a);
      default: throw new UnknownFormatConversionException("t" + c);
    }
  }
  static String zone(int offset, String sep) { int m = Math.abs(offset) / 60; return (offset < 0 ? "-" : "+") + two(m / 60) + sep + two(m % 60); }

  /** Text of a pattern as in SimpleDateFormat and DateTimeFormatter. */
  public String format(String p, TimeZone z) {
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
        case 'y': case 'u': b.append(n == 2 ? two(year % 100) : pad(year, n)); break;
        case 'M': case 'L': b.append(n >= 4 ? MONTHS[month - 1] : n == 3 ? MONTHS[month - 1].substring(0, 3) : pad(month, n)); break;
        case 'd': b.append(pad(day, n)); break;
        case 'D': { int k = day; for (int m = 1; m < month; m++) k += m == 2 ? (year % 4 == 0 && (year % 100 != 0 || year % 400 == 0) ? 29 : 28) : 30 + (m + m / 8) % 2; b.append(pad(k, n)); break; }
        case 'H': b.append(pad(hour, n)); break;
        case 'k': b.append(pad(hour == 0 ? 24 : hour, n)); break;
        case 'h': b.append(pad((hour + 11) % 12 + 1, n)); break;
        case 'K': b.append(pad(hour % 12, n)); break;
        case 'm': b.append(pad(minute, n)); break;
        case 's': b.append(pad(second, n)); break;
        case 'S': b.append(pad(milli, n)); break;
        case 'E': b.append(n >= 4 ? DAYS[weekday] : DAYS[weekday].substring(0, 3)); break;
        case 'a': b.append(hour < 12 ? "AM" : "PM"); break;
        case 'z': b.append(z.name(time)); break;
        case 'Z': b.append(zone(offset, "")); break;
        case 'X': b.append(offset == 0 ? "Z" : zone(offset, n == 3 ? ":" : "")); break;
        default: throw new IllegalArgumentException("Illegal pattern character '" + c + "'");
      }
    }
    return b.toString();
  }
}
