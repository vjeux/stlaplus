package java.time;

import java.util.TimeZone;

public class ZoneId {
  public final TimeZone zone;
  private ZoneId(TimeZone z) { zone = z; }
  public static ZoneId systemDefault() { return new ZoneId(TimeZone.getDefault()); }
  public static ZoneId of(String s) { return new ZoneId(TimeZone.getTimeZone(s)); }
  public String getId() { return zone.getID(); }
  public String toString() { return getId(); }
}
