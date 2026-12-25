package java.time;

public final class Instant implements java.time.temporal.TemporalAccessor, Comparable<Instant> {
  private final long ms;
  private Instant(long ms) { this.ms = ms; }
  public static Instant now() { return new Instant(System.currentTimeMillis()); }
  public static Instant ofEpochMilli(long ms) { return new Instant(ms); }
  public static Instant ofEpochSecond(long s) { return new Instant(s * 1000); }
  public long getEpochSecond() { return Math.floorDiv(ms, 1000L); }
  public int getNano() { return (int) Math.floorMod(ms, 1000L) * 1000000; }
  public long toEpochMilli() { return ms; }
  public int compareTo(Instant otherInstant) { return Long.compare(ms, otherInstant.ms); }
  public boolean equals(Object other) { return other instanceof Instant && ms == ((Instant) other).ms; }
  public int hashCode() { return Long.hashCode(ms); }
  public String toString() { java.util.TimeZone z = java.util.TimeZone.getTimeZone("UTC"); return new java.util.DateText(ms, z, java.util.DateText.ISO).format(ms % 1000 == 0 ? "yyyy-MM-dd'T'HH:mm:ss'Z'" : "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", z, java.util.Locale.ROOT); }
}
