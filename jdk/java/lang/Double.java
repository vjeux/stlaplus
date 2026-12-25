package java.lang;

public final class Double extends Number implements Comparable<Double> {
  public static final double POSITIVE_INFINITY = 1.0 / 0.0, NEGATIVE_INFINITY = -1.0 / 0.0, NaN = 0.0d / 0.0;
  public static final double MAX_VALUE = 1.7976931348623157E308, MIN_VALUE = 4.9E-324, MIN_NORMAL = 2.2250738585072014E-308;
  public static final int SIZE = 64, BYTES = 8, MAX_EXPONENT = 1023, MIN_EXPONENT = -1022;
  private final double value;

  public Double(double v) { value = v; }
  public static Double valueOf(double v) { return new Double(v); }
  public static Double valueOf(String s) { return new Double(parseDouble(s)); }
  public int intValue() { return (int) value; }
  public long longValue() { return (long) value; }
  public float floatValue() { return (float) value; }
  public double doubleValue() { return value; }
  public String toString() { return toString(value); }
  public int hashCode() { return hashCode(value); }
  public static int hashCode(double v) { return Long.hashCode(doubleToLongBits(v)); }
  public boolean equals(Object obj) { return obj instanceof Double && doubleToLongBits(((Double) obj).value) == doubleToLongBits(value); }
  public int compareTo(Double anotherDouble) { return compare(value, anotherDouble.value); }
  public static int compare(double a, double b) {
    if (a < b) return -1;
    if (a > b) return 1;
    return Long.compare(doubleToLongBits(a), doubleToLongBits(b));
  }
  public static double sum(double a, double b) { return a + b; }
  public static double max(double a, double b) { return Math.max(a, b); }
  public static double min(double a, double b) { return Math.min(a, b); }
  public boolean isNaN() { return value != value; }
  public boolean isInfinite() { return isInfinite(value); }
  public static boolean isNaN(double v) { return v != v; }
  public static boolean isInfinite(double v) { return v == POSITIVE_INFINITY || v == NEGATIVE_INFINITY; }
  public static boolean isFinite(double v) { return Math.abs(v) <= MAX_VALUE; }
  public static long doubleToLongBits(double v) { return v != v ? 0x7ff8000000000000L : doubleToRawLongBits(v); }
  @Fx("") public static native long doubleToRawLongBits(double v);
  @Fx("") public static native double longBitsToDouble(long v);

  /** Shortest digits that read back as `v`, a positive finite number: "digits" and, after an `e`, the exponent of 0.digits. */
  @Fx("gc") static native String digits(double v);
  /** Value of digits that were checked before. */
  @Fx("vm") static native double read(char[] s);

  public static String toString(double v) { return Decimal.toString(v); }
  public static String toHexString(double v) {
    if (v != v || isInfinite(v)) return toString(v);
    long b = doubleToRawLongBits(v), m = b & 0xfffffffffffffL;
    int e = (int) (b >> 52) & 0x7ff;
    String s = Long.toHexString(m | 1L << 52).substring(1);
    while (s.length() > 1 && s.endsWith("0")) s = s.substring(0, s.length() - 1);
    return (b < 0 ? "-0x" : "0x") + (e == 0 ? "0." : "1.") + s + "p" + (e > 0 ? e - 1023 : m == 0 ? 0 : -1022);
  }
  public static double parseDouble(String s) { return Decimal.parse(s.trim()); }
  @SuppressWarnings("unchecked") public static final Class<Double> TYPE = (Class<Double>) Class.primitive(6);
}
