import java.util.*;
/** Writes resources/zones.txt: the names of all time zones that Java knows, for the winter and for the summer. */
public class ZoneNames {
  public static void main(String[] a) {
    TreeMap<String, List<String>> by = new TreeMap<>();
    String[] ids = TimeZone.getAvailableIDs();
    Arrays.sort(ids);
    for (String id : ids) { TimeZone z = TimeZone.getTimeZone(id); by.computeIfAbsent(z.getDisplayName(false, 0, Locale.US) + " " + z.getDisplayName(true, 0, Locale.US), k -> new ArrayList<>()).add(id); }
    by.forEach((k, v) -> System.out.println(k + " " + String.join(",", v)));
  }
}
