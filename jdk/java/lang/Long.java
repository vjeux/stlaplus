package java.lang;

public final class Long extends Number implements Comparable<Long> {
  public static final long MIN_VALUE = 0x8000000000000000L, MAX_VALUE = 0x7fffffffffffffffL;
  public static final int SIZE = 64, BYTES = 8;
  @SuppressWarnings("unchecked") public static final Class<Long> TYPE = (Class<Long>) Class.primitive(1);

  private final long value;
  private static final Long[] CACHE = new Long[256];
  static { for (int i = 0; i < 256; i++) CACHE[i] = new Long(i - 128); }

  public Long(long v) { value = v; }
  public static Long valueOf(long v) { return v >= -128 && v <= 127 ? CACHE[(int) v + 128] : new Long(v); }
  public static Long valueOf(String s) { return valueOf(parseLong(s, 10)); }

  public int intValue() { return (int) value; }
  public long longValue() { return value; }
  public float floatValue() { return value; }
  public double doubleValue() { return value; }
  public String toString() { return toString(value); }
  public int hashCode() { return hashCode(value); }
  public static int hashCode(long v) { return (int) (v ^ v >>> 32); }
  public boolean equals(Object obj) { return obj instanceof Long && ((Long) obj).value == value; }
  public int compareTo(Long anotherLong) { return compare(value, anotherLong.value); }
  public static int compare(long a, long b) { return a < b ? -1 : a == b ? 0 : 1; }
  public static int compareUnsigned(long a, long b) { return compare(a + MIN_VALUE, b + MIN_VALUE); }
  public static int signum(long v) { return (int) (v >> 63 | -v >>> 63); }
  public static long sum(long a, long b) { return a + b; }
  public static long max(long a, long b) { return a >= b ? a : b; }
  public static long min(long a, long b) { return a <= b ? a : b; }

  public static String toString(long v) {
    char[] b = new char[20];
    int at = 20;
    long r = v < 0 ? v : -v;
    do { b[--at] = (char) ('0' - (int) (r % 10)); r /= 10; } while (r != 0);
    if (v < 0) b[--at] = '-';
    return new String(Native.sub(b, at, 20 - at), true);
  }
  public static String toString(long v, int radix) {
    if (radix < 2 || radix > 36 || radix == 10) return toString(v);
    char[] b = new char[65];
    int at = 65;
    long r = v < 0 ? v : -v;
    do { b[--at] = Character.forDigit((int) -(r % radix), radix); r /= radix; } while (r != 0);
    if (v < 0) b[--at] = '-';
    return new String(b, at, 65 - at);
  }
  public static String toHexString(long v) { return Integer.bits(v, 4); }
  public static String toOctalString(long v) { return Integer.bits(v, 3); }
  public static String toBinaryString(long v) { return Integer.bits(v, 1); }
  public static String toUnsignedString(long v) {
    if (v >= 0) return toString(v);
    long q = (v >>> 1) / 5;
    return toString(q) + (v - q * 10);
  }

  static NumberFormatException bad(String s, int radix) { return new NumberFormatException("For input string: \"" + s + "\"" + (radix == 10 ? "" : " under radix " + radix)); }
  /** Reads a number, which must be between the limits. */
  static long parse(String s, int radix, long min, long max) {
    if (radix < 2) throw new NumberFormatException("radix " + radix + " less than Character.MIN_RADIX");
    if (radix > 36) throw new NumberFormatException("radix " + radix + " greater than Character.MAX_RADIX");
    int n = s.length(), i = 0;
    if (n == 0) throw bad("", radix);
    boolean neg = s.charAt(0) == '-';
    if (neg || s.charAt(0) == '+') { i = 1; if (n == 1) throw bad(s, radix); }
    long limit = neg ? min : -max, r = 0, stop = limit / radix;
    for (; i < n; i++) {
      int d = Character.digit(s.charAt(i), radix);
      if (d < 0 || r < stop) throw bad(s, radix);
      r *= radix;
      if (r < limit + d) throw bad(s, radix);
      r -= d;
    }
    return neg ? r : -r;
  }
  public static long parseLong(String s) { return parseLong(s, 10); }
  public static long parseLong(String s, int radix) {
    if (s == null) throw new NumberFormatException("Cannot parse null string");
    return parse(s, radix, MIN_VALUE, MAX_VALUE);
  }
  public static Long decode(String nm) { return valueOf(decodeRange(nm, MIN_VALUE, MAX_VALUE)); }
  static long decodeRange(String s, long min, long max) {
    if (s.isEmpty()) throw new NumberFormatException("Zero length string");
    int i = 0, radix = 10;
    boolean neg = s.charAt(0) == '-';
    if (neg || s.charAt(0) == '+') i++;
    if (s.startsWith("0x", i) || s.startsWith("0X", i)) { i += 2; radix = 16; }
    else if (s.startsWith("#", i)) { i++; radix = 16; }
    else if (s.startsWith("0", i) && s.length() > i + 1) { i++; radix = 8; }
    if (s.startsWith("-", i) || s.startsWith("+", i)) throw new NumberFormatException("Sign character in wrong position");
    return parse((neg ? "-" : "") + s.substring(i), radix, min, max);
  }
  public static Long getLong(String nm) { return getLong(nm, null); }
  public static Long getLong(String nm, long dflt) { Long r = getLong(nm, null); return r == null ? valueOf(dflt) : r; }
  public static Long getLong(String nm, Long val) {
    String v = nm == null || nm.isEmpty() ? null : System.getProperty(nm);
    if (v != null) try { return decode(v); } catch (NumberFormatException e) { }
    return val;
  }

  public static int bitCount(long i) { return Integer.bitCount((int) i) + Integer.bitCount((int) (i >>> 32)); }
  public static int numberOfLeadingZeros(long i) { int h = (int) (i >>> 32); return h == 0 ? 32 + Integer.numberOfLeadingZeros((int) i) : Integer.numberOfLeadingZeros(h); }
  public static int numberOfTrailingZeros(long i) { int l = (int) i; return l == 0 ? 32 + Integer.numberOfTrailingZeros((int) (i >>> 32)) : Integer.numberOfTrailingZeros(l); }
  public static long highestOneBit(long i) { return i & MIN_VALUE >>> numberOfLeadingZeros(i); }
  public static long lowestOneBit(long i) { return i & -i; }
  public static long rotateLeft(long i, int d) { return i << d | i >>> -d; }
  public static long rotateRight(long i, int d) { return i >>> d | i << -d; }
  public static long reverse(long i) { return (long) Integer.reverse((int) i) << 32 | Integer.toUnsignedLong(Integer.reverse((int) (i >>> 32))); }
  public static long divideUnsigned(long a, long b) {
    if (b < 0) return compareUnsigned(a, b) < 0 ? 0 : 1;
    if (a >= 0) return a / b;
    long q = (a >>> 1) / b << 1, r = a - q * b;
    return q + (compareUnsigned(r, b) >= 0 ? 1 : 0);
  }
  public static long remainderUnsigned(long a, long b) { return a - divideUnsigned(a, b) * b; }
}
