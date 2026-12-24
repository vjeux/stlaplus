import java.util.*;
import java.text.SimpleDateFormat;

/** Time zones: offsets and names now, in the past and far ahead. `Zones` takes the zone of the system, `Zones all` a hash for every zone. */
public class Zones {
  static String show(TimeZone z, long t) { TimeZone.setDefault(z); return new Date(t).toString(); }
  public static void main(String[] a) {
    long[] times = {1767000000000L, 1785000000000L, 1774000000000L, 1772964000000L, 1772963999999L, 1793523600000L, 1793523599999L, 4100000000000L, 4115000000000L, 9500000000000L, 0L, -1L, -1000000000000L, 951782400000L, 253402300799000L};
    if (a.length == 0) { TimeZone z = TimeZone.getDefault(); System.out.println(z.getID() + " " + z.getRawOffset()); for (long t : times) System.out.println(t + " " + z.getOffset(t) + " " + show(z, t)); return; }
    List<String> l = new ArrayList<>(Arrays.asList(a).subList(1, a.length));
    for (String id : l) {
      TimeZone z = TimeZone.getTimeZone(id);
      StringBuilder b = new StringBuilder();
      Random r = new Random(4);
      // From 1970 to 2100, a time about every two weeks, and the changes of every year to the hour.
      for (long t = 0; t < 4102444800000L; t += 1200000000L + r.nextInt(100000000)) b.append(z.getOffset(t)).append(show(z, t));
      for (long t = 1767225600000L; t < 1767225600000L + 3 * 365 * 86400000L; t += 1800000L) b.append(z.getOffset(t));
      System.out.println(id + " " + z.getID() + " " + z.getRawOffset() + " " + b.toString().hashCode() + " " + show(z, times[1]) + " | " + show(z, times[0]));
    }
    TimeZone.setDefault(TimeZone.getTimeZone("Europe/Paris"));
    for (String p : new String[] {"yyyy-MM-dd HH:mm:ss.SSS", "yy-M-d H:m:s z Z X", "EEE EEEE MMM MMMM", "D'd' HH'h'", "hh a K k", "yyyy.MM.dd.HHmmss", "''yyyy''"}) for (long t : times) System.out.println(p + " " + new SimpleDateFormat(p, Locale.US).format(new Date(t)));
  }
}
