package java.time;

import java.time.temporal.TemporalUnit;

/** Seconds, and nanoseconds from 0 to 999,999,999. */
public final class Duration implements Comparable<Duration>, java.io.Serializable {
  public static final Duration ZERO = new Duration(0, 0);
  private final long seconds;
  private final int nanos;
  private Duration(long s, int n) { seconds = s; nanos = n; }
  public static Duration ofSeconds(long s, long n) { return new Duration(Math.addExact(s, Math.floorDiv(n, 1000000000L)), (int) Math.floorMod(n, 1000000000L)); }
  public static Duration ofSeconds(long s) { return new Duration(s, 0); }
  public static Duration ofNanos(long n) { return ofSeconds(0, n); }
  public static Duration ofMillis(long ms) { return new Duration(Math.floorDiv(ms, 1000L), (int) Math.floorMod(ms, 1000L) * 1000000); }
  public static Duration ofMinutes(long m) { return ofSeconds(Math.multiplyExact(m, 60L)); }
  public static Duration ofHours(long h) { return ofSeconds(Math.multiplyExact(h, 3600L)); }
  public static Duration ofDays(long d) { return ofSeconds(Math.multiplyExact(d, 86400L)); }
  public static Duration of(long n, TemporalUnit unit) { Duration d = unit.getDuration(); return ofSeconds(Math.multiplyExact(d.seconds, n), Math.multiplyExact((long) d.nanos, n % 1000000000)).plusSeconds(d.nanos * (n / 1000000000)); }
  public Duration plusSeconds(long s) { return new Duration(Math.addExact(seconds, s), nanos); }
  public Duration plus(Duration duration) { return ofSeconds(Math.addExact(seconds, duration.seconds), (long) nanos + duration.nanos); }
  public Duration minus(Duration duration) { return ofSeconds(Math.subtractExact(seconds, duration.seconds), (long) nanos - duration.nanos); }
  public long getSeconds() { return seconds; }
  public long toSeconds() { return seconds; }
  public int getNano() { return nanos; }
  /** Seconds and nanoseconds with the same sign, in smaller units. */
  private long in(long units) { boolean n = seconds < 0; return Math.addExact(Math.multiplyExact(n ? seconds + 1 : seconds, units), (n ? nanos - 1000000000L : nanos) / (1000000000L / units)); }
  public long toMillis() { return in(1000); }
  public long toNanos() { return in(1000000000); }
  public long toMinutes() { return seconds / 60; }
  public long toHours() { return seconds / 3600; }
  public long toDays() { return seconds / 86400; }
  public boolean isZero() { return (seconds | nanos) == 0; }
  public boolean isNegative() { return seconds < 0; }
  public int compareTo(Duration otherDuration) { int c = Long.compare(seconds, otherDuration.seconds); return c != 0 ? c : nanos - otherDuration.nanos; }
  public boolean equals(Object other) { return other instanceof Duration && compareTo((Duration) other) == 0; }
  public int hashCode() { return (int) (seconds ^ seconds >>> 32) + 51 * nanos; }
  public String toString() {
    if (isZero()) return "PT0S";
    long all = seconds < 0 && nanos > 0 ? seconds + 1 : seconds, h = all / 3600;
    int m = (int) (all % 3600 / 60), s = (int) (all % 60);
    StringBuilder b = new StringBuilder("PT");
    if (h != 0) b.append(h).append('H');
    if (m != 0) b.append(m).append('M');
    if (s == 0 && nanos == 0 && b.length() > 2) return b.toString();
    b.append(seconds < 0 && nanos > 0 && s == 0 ? "-0" : String.valueOf(s));
    if (nanos > 0) {
      String f = String.valueOf(1000000000L + (seconds < 0 ? 1000000000L - nanos : nanos)).substring(1);
      int e = f.length();
      while (f.charAt(e - 1) == '0') e--;
      b.append('.').append(f, 0, e);
    }
    return b.append('S').toString();
  }
}
