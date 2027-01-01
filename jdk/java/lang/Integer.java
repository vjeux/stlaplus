package java.lang;

public final class Integer extends Number implements Comparable<Integer> {
  public static final int MIN_VALUE = 0x80000000, MAX_VALUE = 0x7fffffff, SIZE = 32, BYTES = 4;
  @SuppressWarnings("unchecked") public static final Class<Integer> TYPE = (Class<Integer>) Class.primitive(0);

  private final int value;

  /** Java promises the same object for the numbers from -128 to 127. */
  private static final Integer[] CACHE = new Integer[256];
  static { for (int i = 0; i < 256; i++) CACHE[i] = new Integer(i - 128); }

  public Integer(int v) { value = v; }
  public static Integer valueOf(int v) { return v >= -128 && v <= 127 ? CACHE[v + 128] : new Integer(v); }
  public static Integer valueOf(String s) { return valueOf(parseInt(s, 10)); }
  public static Integer valueOf(String s, int radix) { return valueOf(parseInt(s, radix)); }

  public byte byteValue() { return (byte) value; }
  public short shortValue() { return (short) value; }
  public int intValue() { return value; }
  public long longValue() { return value; }
  public float floatValue() { return value; }
  public double doubleValue() { return value; }
  public String toString() { return toString(value); }
  public int hashCode() { return value; }
  public static int hashCode(int v) { return v; }
  public boolean equals(Object obj) { return obj instanceof Integer && ((Integer) obj).value == value; }
  public int compareTo(Integer anotherInteger) { return compare(value, anotherInteger.value); }
  public static int compare(int a, int b) { return a < b ? -1 : a == b ? 0 : 1; }
  public static int compareUnsigned(int a, int b) { return compare(a + MIN_VALUE, b + MIN_VALUE); }
  public static int signum(int v) { return v >> 31 | -v >>> 31; }
  public static int sum(int a, int b) { return a + b; }
  public static int max(int a, int b) { return a >= b ? a : b; }
  public static int min(int a, int b) { return a <= b ? a : b; }

  public static String toString(int v) {
    char[] b = new char[11];
    int at = 11;
    int r = v < 0 ? v : -v;
    do { b[--at] = (char) ('0' - r % 10); r /= 10; } while (r != 0);
    if (v < 0) b[--at] = '-';
    return new String(Native.sub(b, at, 11 - at), true);
  }
  public static String toString(int v, int radix) { return Long.toString(v, radix); }
  public static String toUnsignedString(int v) { return Long.toString(toUnsignedLong(v)); }
  public static long toUnsignedLong(int v) { return v & 0xffffffffL; }
  public static String toHexString(int v) { return bits(toUnsignedLong(v), 4); }
  public static String toOctalString(int v) { return bits(toUnsignedLong(v), 3); }
  public static String toBinaryString(int v) { return bits(toUnsignedLong(v), 1); }
  static String bits(long v, int shift) {
    char[] b = new char[64];
    int at = 64;
    do { b[--at] = "0123456789abcdef".charAt((int) v & (1 << shift) - 1); v >>>= shift; } while (v != 0);
    return new String(b, at, 64 - at);
  }

  public static int parseInt(String s) { return parseInt(s, 10); }
  public static int parseInt(String s, int radix) {
    if (s == null) throw new NumberFormatException("Cannot parse null string");
    long v = Long.parse(s, radix, MIN_VALUE, MAX_VALUE);
    return (int) v;
  }
  /** The number in a part of a text. An error names the place of the first character that is not part of it. */
  public static int parseInt(CharSequence s, int beginIndex, int endIndex, int radix) throws NumberFormatException {
    java.util.Objects.requireNonNull(s); java.util.Objects.checkFromToIndex(beginIndex, endIndex, s.length()); if (radix < 2 || radix > 36) return parseInt(s.subSequence(beginIndex, endIndex).toString(), radix);
    if (beginIndex == endIndex) throw new NumberFormatException("For input string: \"\"" + (radix == 10 ? "" : " under radix " + radix));
    boolean minus = s.charAt(beginIndex) == '-'; int i = minus || s.charAt(beginIndex) == '+' ? beginIndex + 1 : beginIndex, from = i; long n = 0;
    for (; i < endIndex; i++) { int d = Character.digit(s.charAt(i), radix); if (d < 0 || (n = n * radix + d) > (minus ? 1L << 31 : MAX_VALUE)) break; }
    if (i < endIndex || i == from) throw new NumberFormatException("Error at index " + (i - beginIndex) + " in: \"" + s.subSequence(beginIndex, endIndex) + "\""); return (int) (minus ? -n : n);
  }
  public static int parseUnsignedInt(String s, int radix) { return (int) Long.parse(s, radix, 0, 0xffffffffL); }
  public static int parseUnsignedInt(String s) { return parseUnsignedInt(s, 10); }
  public static Integer decode(String nm) { return valueOf(Long.decodeRange(nm, MIN_VALUE, MAX_VALUE)); }
  private static Integer valueOf(long v) { return valueOf((int) v); }
  public static Integer getInteger(String nm) { return getInteger(nm, null); }
  public static Integer getInteger(String nm, int dflt) { Integer r = getInteger(nm, null); return r == null ? valueOf(dflt) : r; }
  public static Integer getInteger(String nm, Integer val) {
    String v = nm == null || nm.isEmpty() ? null : System.getProperty(nm);
    if (v != null) try { return decode(v); } catch (NumberFormatException e) { }
    return val;
  }

  public static int bitCount(int i) {
    i = i - (i >>> 1 & 0x55555555);
    i = (i & 0x33333333) + (i >>> 2 & 0x33333333);
    i = i + (i >>> 4) & 0x0f0f0f0f;
    return i * 0x01010101 >>> 24;
  }
  public static int highestOneBit(int i) { return i & MIN_VALUE >>> numberOfLeadingZeros(i); }
  public static int lowestOneBit(int i) { return i & -i; }
  public static int numberOfLeadingZeros(int i) {
    if (i <= 0) return i == 0 ? 32 : 0;
    int n = 31;
    if (i >= 1 << 16) { n -= 16; i >>>= 16; }
    if (i >= 1 << 8) { n -= 8; i >>>= 8; }
    if (i >= 1 << 4) { n -= 4; i >>>= 4; }
    if (i >= 1 << 2) { n -= 2; i >>>= 2; }
    return n - (i >>> 1);
  }
  public static int numberOfTrailingZeros(int i) { return i == 0 ? 32 : 31 - numberOfLeadingZeros(i & -i); }
  public static int rotateLeft(int i, int d) { return i << d | i >>> -d; }
  public static int rotateRight(int i, int d) { return i >>> d | i << -d; }
  public static int reverseBytes(int i) { return i << 24 | (i & 0xff00) << 8 | i >>> 8 & 0xff00 | i >>> 24; }
  public static int reverse(int i) {
    i = (i & 0x55555555) << 1 | i >>> 1 & 0x55555555;
    i = (i & 0x33333333) << 2 | i >>> 2 & 0x33333333;
    i = (i & 0x0f0f0f0f) << 4 | i >>> 4 & 0x0f0f0f0f;
    return reverseBytes(i);
  }
  public static int divideUnsigned(int a, int b) { return (int) (toUnsignedLong(a) / toUnsignedLong(b)); }
  public static int remainderUnsigned(int a, int b) { return (int) (toUnsignedLong(a) % toUnsignedLong(b)); }
}
