package java.lang;

public final class Float extends Number implements Comparable<Float> {
  public static final float POSITIVE_INFINITY = 1.0f / 0.0f, NEGATIVE_INFINITY = -1.0f / 0.0f, NaN = 0.0f / 0.0f, MAX_VALUE = 3.4028235e+38f, MIN_VALUE = 1.4e-45f, MIN_NORMAL = 1.17549435E-38f;
  public static final int SIZE = 32, BYTES = 4, PRECISION = 24, MAX_EXPONENT = 127, MIN_EXPONENT = -126;
  private final float value;

  public Float(float v) { value = v; }
  public static Float valueOf(float v) { return new Float(v); }
  public static float parseFloat(String s) { return Decimal.parseFloat(s.trim()); }
  public int intValue() { return (int) value; }
  public long longValue() { return (long) value; }
  public float floatValue() { return value; }
  public double doubleValue() { return value; }
  public String toString() { return toString(value); }
  public int hashCode() { return hashCode(value); }
  public static int hashCode(float v) { return floatToIntBits(v); }
  public boolean equals(Object obj) { return obj instanceof Float && floatToIntBits(((Float) obj).value) == floatToIntBits(value); }
  public int compareTo(Float anotherFloat) { return compare(value, anotherFloat.value); }
  public static int compare(float a, float b) { return Double.compare(a, b); }
  public static float sum(float a, float b) { return a + b; }
  public static float max(float a, float b) { return Math.max(a, b); }
  public static float min(float a, float b) { return Math.min(a, b); }
  public boolean isNaN() { return value != value; }
  public byte byteValue() { return (byte) value; }
  public short shortValue() { return (short) value; }
  public static boolean isNaN(float v) { return v != v; }
  public static boolean isFinite(float v) { return Math.abs(v) <= MAX_VALUE; }
  public static boolean isInfinite(float v) { return v == POSITIVE_INFINITY || v == NEGATIVE_INFINITY; }
  public static int floatToIntBits(float v) { return v != v ? 0x7fc00000 : floatToRawIntBits(v); }
  @Fx("") public static native int floatToRawIntBits(float v);
  @Fx("") public static native float intBitsToFloat(int v);
  @Fx("gc") static native String digits(float v);
  public static String toString(float v) { return Decimal.toString(v); }
  public static String toHexString(float v) {
    if (v == 0 || Math.abs(v) >= MIN_NORMAL || v != v) return Double.toHexString(v);
    // The smallest ones begin with 0, as they lie in memory.
    String s = Integer.toHexString(floatToRawIntBits(v) & 0x7fffff | 0x800000).substring(1);
    int m = (floatToRawIntBits(v) & 0x7fffff) << 1; s = Integer.toHexString(m | 0x1000000).substring(1);
    while (s.length() > 1 && s.endsWith("0")) s = s.substring(0, s.length() - 1);
    return (v < 0 ? "-0x0." : "0x0.") + s + "p-126";
  }
  /** The number with 16 bits that is nearest, the even one of two. */
  public static short floatToFloat16(float v) {
    int b = floatToRawIntBits(v), sign = b >>> 16 & 0x8000;
    if (v != v) return (short) (sign | 0x7e00 | (b & 0x007fe000) >> 13); // as the processor does it
    float a = Math.abs(v);
    if (a >= 65520f) return (short) (sign | 0x7c00);
    if (a <= 0x1p-25f) return (short) sign;
    int e = (b >> 23 & 0xff) - 127, m = b & 0x7fffff | 0x800000, cut = e >= -14 ? 13 : 13 + -14 - e;
    int r = m >> cut, rest = m & (1 << cut) - 1, half = 1 << cut - 1;
    if (rest > half || rest == half && (r & 1) != 0) r++;
    return (short) (sign | (e >= -14 ? (e + 14 << 10) + r : r));
  }
  public static float float16ToFloat(short x) {
    int b = x, sign = (b & 0x8000) << 16, e = b >> 10 & 0x1f, m = b & 0x3ff;
    if (e == 31) return intBitsToFloat(sign | (m == 0 ? 0x7f800000 : 0x7fc00000) | m << 13);
    if (e == 0) return intBitsToFloat(sign | floatToRawIntBits(m * 0x1p-24f));
    return intBitsToFloat(sign | e - 15 + 127 << 23 | m << 13);
  }
  @SuppressWarnings("unchecked") public static final Class<Float> TYPE = (Class<Float>) Class.primitive(7);
  public boolean isInfinite() { return isInfinite(floatValue()); }
  public static Float valueOf(String s) { return new Float(parseFloat(s)); }
}
