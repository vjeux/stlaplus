package java.time;

import java.util.TimeZone;

public class ZoneId {
  public final TimeZone zone;
  private final String id;
  private ZoneId(TimeZone z, String id) { zone = z; this.id = id; }
  // Java gives these names of three letters another one here.
  private static final String SHORT = " EST=-05:00 HST=-10:00 MST=-07:00 ACT=Australia/Darwin AET=Australia/Sydney AGT=America/Argentina/Buenos_Aires ART=Africa/Cairo AST=America/Anchorage BET=America/Sao_Paulo BST=Asia/Dhaka"
      + " CAT=Africa/Harare CNT=America/St_Johns CST=America/Chicago CTT=Asia/Shanghai EAT=Africa/Addis_Ababa ECT=Europe/Paris IET=America/Indiana/Indianapolis IST=Asia/Kolkata JST=Asia/Tokyo MIT=Pacific/Apia NET=Asia/Yerevan"
      + " NST=Pacific/Auckland PLT=Asia/Karachi PNT=America/Phoenix PRT=America/Puerto_Rico PST=America/Los_Angeles SST=Pacific/Guadalcanal VST=Asia/Ho_Chi_Minh ";
  static ZoneId of(TimeZone z) {
    String s = z.getID();
    int k = SHORT.indexOf(" " + s + "=");
    if (k >= 0) return new ZoneId(z, SHORT.substring(k + s.length() + 2, SHORT.indexOf(' ', k + 1)));
    if (s.startsWith("GMT") && s.length() > 4) {
      int m = Math.abs(z.getRawOffset()) / 60000;
      if (m == 0 && z.getRawOffset() % 60000 == 0) s = "GMT";
      else if (z.getRawOffset() / 60000 > 1080 || z.getRawOffset() < -64800000 || z.getRawOffset() > 64800000) {
        String why = m / 60 > 18 ? "Zone offset hours not in valid range: value " + (z.getRawOffset() < 0 ? "-" : "") + m / 60 + " is not in the range -18 to 18" : "Zone offset not in valid range: -18:00 to +18:00";
        throw new DateTimeException("Invalid ID for offset-based ZoneId: " + s, new DateTimeException(why));
      }
    }
    return new ZoneId(z, s);
  }
  public static ZoneId systemDefault() { return of(TimeZone.getDefault()); }
  public static ZoneId of(String zoneId) { return of(TimeZone.getTimeZone(zoneId)); }
  public String getId() { return id; }
  public String toString() { return id; }
}
