package java.time.temporal;

import java.time.Duration;

public enum ChronoUnit implements TemporalUnit {
  NANOS("Nanos", 0, 1), MICROS("Micros", 0, 1000), MILLIS("Millis", 0, 1000000), SECONDS("Seconds", 1, 0), MINUTES("Minutes", 60, 0), HOURS("Hours", 3600, 0), HALF_DAYS("HalfDays", 43200, 0), DAYS("Days", 86400, 0);
  private final String name;
  private final Duration length;
  ChronoUnit(String name, long s, int n) { this.name = name; length = Duration.ofSeconds(s, n); }
  public Duration getDuration() { return length; }
  public String toString() { return name; }
}
