package java.text;

import java.util.*;

public abstract class DateFormat extends Format {
  public static final int FULL = 0, LONG = 1, MEDIUM = 2, SHORT = 3, DEFAULT = MEDIUM;
  protected TimeZone zone = TimeZone.getDefault();
  protected NumberFormat numberFormat;
  boolean lenient = true;
  protected DateFormat() {}
  public final String format(Date d) { return date(d); }
  abstract String date(Date d);
  public abstract Date parse(String s, ParsePosition p);
  public Date parse(String s) throws ParseException { ParsePosition p = new ParsePosition(0); Date d = parse(s, p); if (p.index == 0) throw new ParseException("Unparseable date: \"" + s + "\"", p.errorIndex); return d; }
  public Object parseObject(String s, ParsePosition p) { return parse(s, p); }
  String text(Object o) { if (o instanceof Date) return date((Date) o); if (o instanceof Number) return date(new Date(((Number) o).longValue())); throw new IllegalArgumentException("Cannot format given Object as a Date"); }
  public void setTimeZone(TimeZone z) { zone = z; }
  public TimeZone getTimeZone() { return zone; }
  public void setLenient(boolean b) { lenient = b; }
  public boolean isLenient() { return lenient; }
  public void setNumberFormat(NumberFormat f) { numberFormat = f; }
  public NumberFormat getNumberFormat() { return numberFormat; }

  private static Locale here() { return Locale.getDefault(Locale.Category.FORMAT); }
  private static DateFormat of(int d, int t, Locale l) {
    if (t < -1 || t > 3) throw new IllegalArgumentException("Illegal time style " + t);
    if (d < -1 || d > 3) throw new IllegalArgumentException("Illegal date style " + d);
    return new SimpleDateFormat(LocaleData.of(l).date(d, t), LocaleData.placed(l));
  }
  private static int style(int s, String what) { if (s < 0) throw new IllegalArgumentException("Illegal " + what + " style " + s); return s; }
  public static final DateFormat getTimeInstance() { return of(-1, DEFAULT, here()); }
  public static final DateFormat getTimeInstance(int t) { return of(-1, style(t, "time"), here()); }
  public static final DateFormat getTimeInstance(int t, Locale l) { return of(-1, style(t, "time"), l); }
  public static final DateFormat getDateInstance() { return of(DEFAULT, -1, here()); }
  public static final DateFormat getDateInstance(int d) { return of(style(d, "date"), -1, here()); }
  public static final DateFormat getDateInstance(int d, Locale l) { return of(style(d, "date"), -1, l); }
  public static final DateFormat getDateTimeInstance() { return of(DEFAULT, DEFAULT, here()); }
  public static final DateFormat getDateTimeInstance(int d, int t) { return getDateTimeInstance(d, t, here()); }
  public static final DateFormat getDateTimeInstance(int d, int t, Locale l) { style(t, "time"); return of(style(d, "date"), t, l); }
  public static final DateFormat getInstance() { return of(SHORT, SHORT, here()); }
  public static Locale[] getAvailableLocales() { return Locale.getAvailableLocales(); }
}
