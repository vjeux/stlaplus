package java.time.format;

import java.time.*;
import java.util.*;

public final class DateTimeFormatter {
  private final String p;
  private final ZoneId zone;
  private DateTimeFormatter(String p, ZoneId z) { this.p = p; zone = z; }
  public static DateTimeFormatter ofPattern(String p) { return new DateTimeFormatter(p, null); }
  public DateTimeFormatter withZone(ZoneId z) { return new DateTimeFormatter(p, z); }
  public String format(java.time.temporal.TemporalAccessor t) { Instant i = (Instant) t; TimeZone z = (zone == null ? ZoneId.systemDefault() : zone).zone; return new DateText(i.toEpochMilli(), z).format(p, z); }
}
