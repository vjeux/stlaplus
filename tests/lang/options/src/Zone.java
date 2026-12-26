import java.time.ZoneId;
import java.util.*;

/** What becomes of TZ and of user.timezone: the zone of the system, how far it is from Greenwich, what is written into the property, and the same for `java.time`, which does not take more than 18 hours. */
public class Zone {
  public static void main(String[] a) {
    TimeZone z = TimeZone.getDefault();
    System.out.println(z.getID() + " " + z.getRawOffset() + " " + System.getProperty("user.timezone") + " " + new Date(1700000000000L));
    try { System.out.println(ZoneId.systemDefault()); } catch (RuntimeException e) { System.out.println(e + " / " + e.getCause()); }
  }
}
