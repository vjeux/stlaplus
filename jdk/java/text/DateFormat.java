package java.text;

import java.util.*;

public abstract class DateFormat extends Format {
  public static final int FULL = 0, LONG = 1, MEDIUM = 2, SHORT = 3;
  protected TimeZone zone = TimeZone.getDefault();
  protected DateFormat() {}
  public final String format(Date d) { return date(d); }
  abstract String date(Date d);
  public abstract Date parse(String s) throws ParseException;
  String text(Object o) { if (o instanceof Date) return date((Date) o); if (o instanceof Number) return date(new Date(((Number) o).longValue())); throw new IllegalArgumentException("Cannot format given Object as a Date"); }
  public void setTimeZone(TimeZone z) { zone = z; }
  public TimeZone getTimeZone() { return zone; }
  public void setLenient(boolean b) {}
  public static DateFormat getDateTimeInstance() { return new SimpleDateFormat("MMM d, yyyy, h:mm:ss a"); }
}
