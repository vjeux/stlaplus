package java.time.format;

import java.time.*;
import java.util.*;

public final class DateTimeFormatter {
  private final String p;
  private final ZoneId zone;
  private DateTimeFormatter(String p, ZoneId z) { this.p = p; zone = z; }
  public static DateTimeFormatter ofPattern(String p) {
    for (int i = 0; i < p.length(); i++) {
      char c = p.charAt(i);
      if (c == '\'') { do i = p.indexOf('\'', i + 1) + 1; while (i > 0 && i < p.length() && p.charAt(i) == '\''); if (--i < 0) throw new IllegalArgumentException("Pattern ends with an incomplete string literal: " + p); }
      else if ((c >= 'a' && c <= 'z' || c >= 'A' && c <= 'Z') && "GuyDMLdQqYwWEecFaBhKkHmsSAnNVvzOXxZp".indexOf(c) < 0) throw new IllegalArgumentException("Unknown pattern letter: " + c);
      else if (c == '{' || c == '}' || c == '#') throw new IllegalArgumentException("Pattern includes reserved character: '" + c + "'");
    }
    return new DateTimeFormatter(p, null);
  }
  public DateTimeFormatter withZone(ZoneId z) { return new DateTimeFormatter(p, z); }
  public String format(java.time.temporal.TemporalAccessor t) { Instant i = (Instant) t; TimeZone z = (zone == null ? ZoneId.systemDefault() : zone).zone; return new DateText(i.toEpochMilli(), z).format(p, z); }
}
