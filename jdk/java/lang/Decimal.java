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
  public static Decimal of(double v) { return new Decimal(v == 0 ? "0e1" : Double.digits(v)); }
  public static Decimal of(float v) { return new Decimal(v == 0 ? "0e1" : Float.digits(v)); }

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

  static double parse(String s0) {
    String s = s0.trim();
    if (s.isEmpty()) throw new NumberFormatException("empty String");
    int i = 0, n = s.length();
    boolean neg = s.charAt(0) == '-';
    if (neg || s.charAt(0) == '+') i++;
    if (s.startsWith("NaN", i) && n == i + 3) return Double.NaN;
    if (s.startsWith("Infinity", i) && n == i + 8) return neg ? Double.NEGATIVE_INFINITY : Double.POSITIVE_INFINITY;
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
    return neg ? -v : v;
  }
}
