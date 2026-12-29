package java.time;

import java.time.format.DateTimeFormatter;
import java.time.temporal.Temporal;
import java.util.DateText;
import java.util.TimeZone;

/** A date and a time without a zone. Inside it's the time that a clock in UTC would show, in milliseconds. */
public final class LocalDateTime implements Temporal, Comparable<LocalDateTime> {
  private static final TimeZone UTC = TimeZone.getTimeZone("UTC");
  final long ms;
  private LocalDateTime(long m) { ms = m; }
  public static LocalDateTime now() { long t = System.currentTimeMillis(); return new LocalDateTime(t + TimeZone.getDefault().getOffset(t)); }
  public static LocalDateTime of(int year, int month, int day, int hour, int minute, int second) { return new LocalDateTime(DateText.days(year, month, day) * 86400000L + (hour * 3600 + minute * 60 + second) * 1000L); }
  public String format(DateTimeFormatter f) { return f.format(this); }
  /** The parts of this time. */
  public DateText text() { return new DateText(ms, UTC, DateText.ISO); }
  @Override public long nanosUntil(Temporal end) { return Math.multiplyExact(((LocalDateTime) end).ms - ms, 1000000L); }
  @Override public int compareTo(LocalDateTime o) { return Long.compare(ms, o.ms); }
  @Override public boolean equals(Object o) { return o instanceof LocalDateTime && ms == ((LocalDateTime) o).ms; }
  @Override public int hashCode() { return Long.hashCode(ms); }
  @Override public String toString() { return text().format(ms % 1000 != 0 ? "yyyy-MM-dd'T'HH:mm:ss.SSS" : ms % 60000 != 0 ? "yyyy-MM-dd'T'HH:mm:ss" : "yyyy-MM-dd'T'HH:mm", UTC, java.util.Locale.ROOT); }
}
