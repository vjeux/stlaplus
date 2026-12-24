package java.lang;

/** Decimal text of floating point numbers. */
public final class Decimal {
  public final String digits; // without leading or trailing zeros, "0" for zero
  public final int exp;       // the value is 0.digits * 10^exp

  private Decimal(String s) {
    int e = s.indexOf('e');
    digits = s.substring(0, e);
    exp = Integer.parseInt(s.substring(e + 1));
  }
  /** The shortest digits that identify a positive finite number. */
  public static Decimal of(double v) { return v == 0 ? new Decimal("0e1") : new Decimal(Double.digits(v)).two(v < 0x1p-1022 ? Double.doubleToRawLongBits(v) : 0, 1074); }
  public static Decimal of(float v) { return v == 0 ? new Decimal("0e1") : new Decimal(Float.digits(v)).two(v < 0x1p-126f ? Float.floatToRawIntBits(v) : 0, 149); }

  /**
   * Java wants the nearest number with two digits where one digit would be enough. That can be another one only for the smallest
   * numbers, which have few bits: n / 2^k, which is n * 5^k / 10^k.
   */
  private Decimal two(long n, int k) {
    if (digits.length() > 1 || n == 0) return this;
    String s = java.math.BigInteger.valueOf(5).pow(k).multiply(java.math.BigInteger.valueOf(n)).toString();
    int d = (s.charAt(0) - '0') * 10 + s.charAt(1) - '0', at = s.length() - k, up = s.charAt(2) - '5';
    for (int i = 3; up == 0 && i < s.length(); i++) if (s.charAt(i) != '0') up = 1;
    if (up > 0 || up == 0 && d % 2 != 0) d++;
    if (d == 100) { d = 10; at++; }
    return new Decimal((d % 10 == 0 ? d / 10 : d) + "e" + at);
  }

  static String toString(double v) {
    if (v != v) return "NaN";
    boolean neg = Double.doubleToRawLongBits(v) < 0;
    String s = v == Double.POSITIVE_INFINITY || v == Double.NEGATIVE_INFINITY ? "Infinity" : text(of(neg ? -v : v), v == 0 || Math.abs(v) >= 1e-3 && Math.abs(v) < 1e7);
    return neg ? "-" + s : s;
  }
  static String toString(float v) {
    if (v != v) return "NaN";
    boolean neg = Float.floatToRawIntBits(v) < 0;
    String s = Float.isInfinite(v) ? "Infinity" : text(of(neg ? -v : v), v == 0 || Math.abs(v) >= 1e-3f && Math.abs(v) < 1e7f);
    return neg ? "-" + s : s;
  }
  private static String text(Decimal d, boolean plain) {
    String g = d.digits;
    if (!plain) return g.charAt(0) + "." + (g.length() == 1 ? "0" : g.substring(1)) + "E" + (d.exp - 1);
    if (d.exp <= 0) return "0." + "0".repeat(-d.exp) + g;
    if (d.exp >= g.length()) return g + "0".repeat(d.exp - g.length()) + ".0";
    return g.substring(0, d.exp) + "." + g.substring(d.exp);
  }

  static double parse(String s) { return parse(s, false); }
  /** The nearest float. By way of a double it could be the wrong one, where the double lies in the middle of two of them. */
  static float parseFloat(String s) { return (float) parse(s, true); }
  private static double parse(String s0, boolean single) {
    String s = s0.trim();
    if (s.isEmpty()) throw new NumberFormatException("empty String");
    int i = 0, n = s.length();
    boolean neg = s.charAt(0) == '-';
    if (neg || s.charAt(0) == '+') i++;
    if (s.startsWith("NaN", i) && n == i + 3) return Double.NaN;
    if (s.startsWith("Infinity", i) && n == i + 8) return neg ? Double.NEGATIVE_INFINITY : Double.POSITIVE_INFINITY;
    if (s.startsWith("0x", i) || s.startsWith("0X", i)) { double v = hex(s, i + 2, single); return neg ? -v : v; }
    int start = i, digits = 0;
    while (i < n && s.charAt(i) >= '0' && s.charAt(i) <= '9') { i++; digits++; }
    if (i < n && s.charAt(i) == '.') { i++; while (i < n && s.charAt(i) >= '0' && s.charAt(i) <= '9') { i++; digits++; } }
    boolean ok = digits > 0;
    int end = i;
    if (ok && i < n && (s.charAt(i) == 'e' || s.charAt(i) == 'E')) {
      i++;
      if (i < n && (s.charAt(i) == '-' || s.charAt(i) == '+')) i++;
      int k = i;
      while (i < n && s.charAt(i) >= '0' && s.charAt(i) <= '9') i++;
      ok = i > k;
      end = i;
    }
    if (ok && i < n && "fFdD".indexOf(s.charAt(i)) >= 0) i++;
    if (!ok || i != n) throw new NumberFormatException("For input string: \"" + s + "\"");
    double v = Double.read(s.substring(start, end).toCharArray());
    if (single) v = middle(s.substring(start, end), v);
    return neg ? -v : v;
  }
  /** v is the double next to the number in the text. If it lies in the middle of two floats, the text says on which side the number is. */
  private static double middle(String s, double v) {
    long b = Double.doubleToRawLongBits(v); int e = (int) (b >> 52) - 1023;
    if (e < -150 || e > 127) return v;
    int cut = e >= -126 ? 29 : 29 + -126 - e; // bits of the double that a float has no room for; with 53 its first bit is the middle
    long rest = cut >= 53 ? b & (1L << 52) - 1 : b & (1L << cut) - 1;
    if (cut >= 53 ? rest != 0 || cut > 53 : rest != 1L << cut - 1) return v;
    int c = new java.math.BigDecimal(s).compareTo(new java.math.BigDecimal(v));
    return c == 0 ? v : Double.longBitsToDouble(b + c);
  }
  // Digits with base 16 and a power of two, such as 0x1.8p3. The nearest value, and the even one of two that are equally near.
  private static double hex(String s, int i, boolean single) {
    int n = s.length(), digits = 0;
    long v = 0, places = 0, exp = 0;
    boolean point = false, more = false;
    for (; i < n; i++) {
      char c = s.charAt(i);
      if (c == '.' && !point) { point = true; continue; }
      int d = c >= '0' && c <= '9' ? c - '0' : c >= 'a' && c <= 'f' ? c - 'a' + 10 : c >= 'A' && c <= 'F' ? c - 'A' + 10 : -1;
      if (d < 0) break;
      digits++;
      if (point) places -= 4;
      // 60 bits are more than enough. Of the others it only matters whether one is set.
      if (v < 1L << 56) v = v * 16 + d; else { more |= d != 0; places += 4; }
    }
    boolean ok = digits > 0 && i < n && (s.charAt(i) == 'p' || s.charAt(i) == 'P'), down = false;
    if (ok) {
      i++;
      if (i < n && (s.charAt(i) == '-' || s.charAt(i) == '+')) down = s.charAt(i++) == '-';
      int k = i;
      for (; i < n && s.charAt(i) >= '0' && s.charAt(i) <= '9'; i++) if (exp < 1L << 40) exp = exp * 10 + (s.charAt(i) - '0');
      ok = i > k;
      if (i < n && "fFdD".indexOf(s.charAt(i)) >= 0) i++;
    }
    if (!ok || i != n) throw new NumberFormatException("For input string: \"" + s + "\"");
    if (v == 0) return 0;
    long e = places + (down ? -exp : exp);
    int bits = 64 - Long.numberOfLeadingZeros(v);
    long top = e + bits - 1; // the exponent of the first bit
    if (top > (single ? 127 : 1023)) return Double.POSITIVE_INFINITY;
    if (top < (single ? -150 : -1075)) return 0;
    int cut = bits - (single ? top >= -126 ? 24 : (int) (top + 150) : top >= -1022 ? 53 : (int) (top + 1075)); // the bits that there is no room for
    if (cut > 0) {
      long half = 1L << cut - 1, rest = v & (half * 2 - 1);
      v >>>= cut;
      e += cut;
      if (rest > half || rest == half && (more || (v & 1) != 0)) v++;
    }
    // Both factors and the result are exact. A power of two below the usual range has a single bit.
    return e >= -1022 ? e > 1023 ? v * 0x1p1023 * Double.longBitsToDouble(e - 1023 + 1023 << 52) : v * Double.longBitsToDouble(e + 1023 << 52) : v * Double.longBitsToDouble(1L << (int) e + 1074);
  }
}
