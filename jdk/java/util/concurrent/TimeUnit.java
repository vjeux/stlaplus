package java.util.concurrent;

public enum TimeUnit {
  NANOSECONDS(1L), MICROSECONDS(1000L), MILLISECONDS(1000000L), SECONDS(1000000000L), MINUTES(60000000000L), HOURS(3600000000000L), DAYS(86400000000000L);
  private final long nanos;
  TimeUnit(long n) { nanos = n; }
  public long convert(long d, TimeUnit sourceUnit) {
    if (sourceUnit.nanos <= nanos) return d / (nanos / sourceUnit.nanos);
    long f = sourceUnit.nanos / nanos;
    return d > Long.MAX_VALUE / f ? Long.MAX_VALUE : d < Long.MIN_VALUE / f ? Long.MIN_VALUE : d * f;
  }
  public long toNanos(long d) { return NANOSECONDS.convert(d, this); }
  public long toMicros(long d) { return MICROSECONDS.convert(d, this); }
  public long toMillis(long d) { return MILLISECONDS.convert(d, this); }
  public long toSeconds(long d) { return SECONDS.convert(d, this); }
  public long toMinutes(long d) { return MINUTES.convert(d, this); }
  public long toHours(long d) { return HOURS.convert(d, this); }
  public long toDays(long d) { return DAYS.convert(d, this); }
  public void sleep(long d) throws InterruptedException { if (d > 0) Thread.sleep(toMillis(d)); }
}
