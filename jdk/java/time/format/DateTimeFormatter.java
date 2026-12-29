package java.time.format;

import java.time.*;
import java.util.*;

public final class DateTimeFormatter {
  private final String p;
  private final ZoneId zone;
  private final Locale locale;
  private DateTimeFormatter(String p, ZoneId z, Locale l) { this.p = p; zone = z; locale = l; }
  public static DateTimeFormatter ofPattern(String pattern) { return ofPattern(pattern, Locale.getDefault(Locale.Category.FORMAT)); }
  public static DateTimeFormatter ofPattern(String pattern, Locale locale) {
    if (locale == null) throw new NullPointerException("locale");
    for (int i = 0; i < pattern.length(); i++) {
      char c = pattern.charAt(i);
      if (c == '\'') { do i = pattern.indexOf('\'', i + 1) + 1; while (i > 0 && i < pattern.length() && pattern.charAt(i) == '\''); if (--i < 0) throw new IllegalArgumentException("Pattern ends with an incomplete string literal: " + pattern); }
      else if ((c >= 'a' && c <= 'z' || c >= 'A' && c <= 'Z') && "GuyDMLdQqYwWEecFaBhKkHmsSAnNVvzOXxZp".indexOf(c) < 0) throw new IllegalArgumentException("Unknown pattern letter: " + c);
      else if (c == '{' || c == '}' || c == '#') throw new IllegalArgumentException("Pattern includes reserved character: '" + c + "'");
    }
    return new DateTimeFormatter(pattern, null, locale);
  }
  public DateTimeFormatter withZone(ZoneId zone) { return new DateTimeFormatter(p, zone, locale); }
  public DateTimeFormatter withLocale(Locale locale) { return new DateTimeFormatter(p, zone, locale); }
  public Locale getLocale() { return locale; }
  public String format(java.time.temporal.TemporalAccessor temporal) { if (temporal instanceof LocalDateTime) return ((LocalDateTime) temporal).text().format(p, TimeZone.getTimeZone("UTC"), locale); Instant i = (Instant) temporal; TimeZone z = (zone == null ? ZoneId.systemDefault() : zone).zone; return new DateText(i.toEpochMilli(), z, DateText.ISO).format(p, z, locale); }
}
