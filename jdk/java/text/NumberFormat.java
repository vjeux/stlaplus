package java.text;

import java.math.*;
import java.util.*;

public abstract class NumberFormat extends Format {
  int minInt = 1, maxInt = 40, minFrac, maxFrac = 3;
  boolean grouping = true, wholeOnly;
  protected NumberFormat() {}
  public final String format(double d) { return number(d, true); }
  public final String format(long l) { return integer(l); }
  /** `quick` if the number is not an object: Java then rounds a few numbers in another way. */
  abstract String number(double d, boolean quick);
  abstract String integer(long l);
  String big(BigDecimal v) { return number(v.doubleValue(), false); }
  String big(BigInteger v) { return big(new BigDecimal(v)); }
  String text(Object o) {
    if (o instanceof Long || o instanceof Integer || o instanceof Short || o instanceof Byte || o instanceof java.util.concurrent.atomic.AtomicInteger || o instanceof java.util.concurrent.atomic.AtomicLong || o instanceof BigInteger && ((BigInteger) o).bitLength() < 64) return integer(((Number) o).longValue());
    if (o instanceof BigDecimal) return big((BigDecimal) o);
    if (o instanceof BigInteger) return big((BigInteger) o);
    if (o instanceof Number) return number(((Number) o).doubleValue(), false);
    throw new IllegalArgumentException("Cannot format given Object as a Number");
  }
  public Number parse(String s, ParsePosition p) { throw new UnsupportedOperationException(); }
  public Number parse(String source) throws ParseException { ParsePosition p = new ParsePosition(0); Number n = parse(source, p); if (p.index == 0) throw new ParseException("Unparseable number: \"" + source + "\"", p.errorIndex); return n; }
  public final Object parseObject(String source, ParsePosition pos) { return parse(source, pos); }

  public boolean isParseIntegerOnly() { return wholeOnly; }
  public void setParseIntegerOnly(boolean b) { wholeOnly = b; }
  public boolean isGroupingUsed() { return grouping; }
  public void setGroupingUsed(boolean b) { grouping = b; }
  public int getMaximumIntegerDigits() { return maxInt; }
  public int getMinimumIntegerDigits() { return minInt; }
  public int getMaximumFractionDigits() { return maxFrac; }
  public int getMinimumFractionDigits() { return minFrac; }
  public void setMaximumIntegerDigits(int n) { maxInt = Math.max(0, n); if (minInt > maxInt) minInt = maxInt; }
  public void setMinimumIntegerDigits(int n) { minInt = Math.max(0, n); if (minInt > maxInt) maxInt = minInt; }
  public void setMaximumFractionDigits(int n) { maxFrac = Math.max(0, n); if (minFrac > maxFrac) minFrac = maxFrac; }
  public void setMinimumFractionDigits(int n) { minFrac = Math.max(0, n); if (maxFrac < minFrac) maxFrac = minFrac; }
  public RoundingMode getRoundingMode() { throw new UnsupportedOperationException(); }
  public void setRoundingMode(RoundingMode roundingMode) { throw new UnsupportedOperationException(); }

  private static Locale here() { return Locale.getDefault(Locale.Category.FORMAT); }
  private static NumberFormat of(Locale l, int pattern) { return new DecimalFormat(LocaleData.of(l).pattern(pattern), new DecimalFormatSymbols(l)); }
  public static NumberFormat getInstance() { return of(here(), 0); }
  public static NumberFormat getInstance(Locale inLocale) { return of(inLocale, 0); }
  public static NumberFormat getNumberInstance() { return of(here(), 0); }
  public static NumberFormat getNumberInstance(Locale inLocale) { return of(inLocale, 0); }
  public static NumberFormat getIntegerInstance() { return getIntegerInstance(here()); }
  public static NumberFormat getIntegerInstance(Locale inLocale) { NumberFormat f = of(inLocale, 0); f.setMaximumFractionDigits(0); f.wholeOnly = true; return f; }
  public static NumberFormat getPercentInstance() { return of(here(), 1); }
  public static NumberFormat getPercentInstance(Locale inLocale) { return of(inLocale, 1); }
  public static Locale[] getAvailableLocales() { return Locale.getAvailableLocales(); }

  public boolean equals(Object obj) { if (obj == null || getClass() != obj.getClass()) return false; NumberFormat f = (NumberFormat) obj; return minInt == f.minInt && maxInt == f.maxInt && minFrac == f.minFrac && maxFrac == f.maxFrac && grouping == f.grouping && wholeOnly == f.wholeOnly; }
  public int hashCode() { return maxInt * 37 + maxFrac; }
}
