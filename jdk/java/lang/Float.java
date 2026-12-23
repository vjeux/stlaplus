package java.lang;

public final class Float extends Number implements Comparable<Float> {
  public static final float POSITIVE_INFINITY = 1.0f / 0.0f, NEGATIVE_INFINITY = -1.0f / 0.0f, NaN = 0.0f / 0.0f, MAX_VALUE = 3.4028235e+38f, MIN_VALUE = 1.4e-45f;
  public static final int SIZE = 32, BYTES = 4;
  private final float value;

  public Float(float v) { value = v; }
  public static Float valueOf(float v) { return new Float(v); }
  public static float parseFloat(String s) { return (float) Double.parseDouble(s); }
  public int intValue() { return (int) value; }
  public long longValue() { return (long) value; }
  public float floatValue() { return value; }
  public double doubleValue() { return value; }
  public String toString() { return toString(value); }
  public int hashCode() { return floatToIntBits(value); }
  public boolean equals(Object o) { return o instanceof Float && floatToIntBits(((Float) o).value) == floatToIntBits(value); }
  public int compareTo(Float o) { return compare(value, o.value); }
  public static int compare(float a, float b) { return Double.compare(a, b); }
  public static boolean isNaN(float v) { return v != v; }
  public static boolean isInfinite(float v) { return v == POSITIVE_INFINITY || v == NEGATIVE_INFINITY; }
  public static int floatToIntBits(float v) { return v != v ? 0x7fc00000 : floatToRawIntBits(v); }
  @Fx("") public static native int floatToRawIntBits(float v);
  @Fx("") public static native float intBitsToFloat(int v);
  @Fx("gc") static native String digits(float v);
  public static String toString(float v) { return Decimal.toString(v); }
  @SuppressWarnings("unchecked") public static final Class<Float> TYPE = (Class<Float>) Class.primitive(7);
  public boolean isInfinite() { return isInfinite(floatValue()); }
  public static Float valueOf(String s) { return new Float(parseFloat(s)); }
}
