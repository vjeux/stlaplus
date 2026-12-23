package java.text;

import java.util.Locale;

public abstract class NumberFormat extends Format {
  protected NumberFormat() {}
  public final String format(double d) { return number(d); }
  public final String format(long l) { return integer(l); }
  abstract String number(double d);
  abstract String integer(long l);
  String text(Object o) {
    if (o instanceof Long || o instanceof Integer || o instanceof Short || o instanceof Byte || o instanceof java.util.concurrent.atomic.AtomicInteger || o instanceof java.util.concurrent.atomic.AtomicLong) return integer(((Number) o).longValue());
    if (o instanceof Number) return number(((Number) o).doubleValue());
    throw new IllegalArgumentException("Cannot format given Object as a Number");
  }
  public static NumberFormat getInstance() { return new DecimalFormat("#,##0.###"); }
  public static NumberFormat getInstance(Locale l) { return getInstance(); }
  public static NumberFormat getNumberInstance() { return getInstance(); }
  public static NumberFormat getNumberInstance(Locale l) { return getInstance(); }
  public static NumberFormat getIntegerInstance() { return new DecimalFormat("#,##0"); }
  public static NumberFormat getPercentInstance() { return new DecimalFormat("#,##0%"); }
}
