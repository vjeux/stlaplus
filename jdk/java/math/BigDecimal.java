package java.math;

/** An integer and the number of its decimal places. */
public class BigDecimal extends Number implements Comparable<BigDecimal> {
  public static final BigDecimal ZERO = new BigDecimal(BigInteger.ZERO, 0), ONE = new BigDecimal(BigInteger.ONE, 0), TWO = new BigDecimal(BigInteger.TWO, 0), TEN = new BigDecimal(BigInteger.TEN, 0);
  public static final int ROUND_UP = 0, ROUND_DOWN = 1, ROUND_CEILING = 2, ROUND_FLOOR = 3, ROUND_HALF_UP = 4, ROUND_HALF_DOWN = 5, ROUND_HALF_EVEN = 6, ROUND_UNNECESSARY = 7;
  private BigInteger v;
  private int scale;

  public BigDecimal(BigInteger val) { this(val, 0); }
  public BigDecimal(BigInteger unscaledVal, int scale) { this.v = unscaledVal; this.scale = scale; }
  public BigDecimal(int i) { this(BigInteger.valueOf(i), 0); }
  public BigDecimal(long i) { this(BigInteger.valueOf(i), 0); }
  /** The exact value of the double. */
  public BigDecimal(double d) {
    if (d != d || Double.isInfinite(d)) throw new NumberFormatException("Infinite or NaN");
    long b = Double.doubleToLongBits(d), m = b & 0xfffffffffffffL;
    int e = (int) (b >> 52 & 0x7ff);
    if (e == 0) e = 1; else m |= 1L << 52;
    e -= 1075;
    if (m == 0) { v = BigInteger.ZERO; scale = 0; return; }
    while ((m & 1) == 0) { m >>= 1; e++; }
    BigInteger x = BigInteger.valueOf(b < 0 ? -m : m);
    v = e >= 0 ? x.shiftLeft(e) : x.multiply(BigInteger.valueOf(5).pow(-e));
    scale = Math.max(-e, 0);
  }
  public BigDecimal(String val) {
    int e = Math.max(val.indexOf('e'), val.indexOf('E')), n = e < 0 ? val.length() : e, p = val.indexOf('.');
    String d = p < 0 ? val.substring(0, n) : val.substring(0, p) + val.substring(p + 1, n);
    if (d.isEmpty() || d.equals("-") || d.equals("+")) throw new NumberFormatException(val.isEmpty() ? "Index 0 out of bounds for length 0" : "No digits found.");
    for (int i = d.charAt(0) == '-' || d.charAt(0) == '+' ? 1 : 0; i < d.length(); i++) if (!Character.isDigit(d.charAt(i))) throw new NumberFormatException("Character " + d.charAt(i) + " is neither a decimal digit number, decimal point, nor \"e\" notation exponential mark.");
    v = new BigInteger(d);
    scale = (p < 0 ? 0 : n - p - 1) - (e < 0 ? 0 : Integer.parseInt(val.substring(e + 1)));
  }
  public BigDecimal(String val, MathContext mc) { BigDecimal d = new BigDecimal(val).round(mc); v = d.v; scale = d.scale; }
  public static BigDecimal valueOf(long i) { return new BigDecimal(BigInteger.valueOf(i), 0); }
  public static BigDecimal valueOf(long i, int scale) { return new BigDecimal(BigInteger.valueOf(i), scale); }
  public static BigDecimal valueOf(double d) { return new BigDecimal(Double.toString(d)); }

  private static BigInteger ten(int n) { return BigInteger.TEN.pow(n); }
  private BigInteger at(int s) { return s == scale ? v : v.multiply(ten(s - scale)); }
  public BigDecimal add(BigDecimal augend) { int s = Math.max(scale, augend.scale); return new BigDecimal(at(s).add(augend.at(s)), s); }
  public BigDecimal add(BigDecimal augend, MathContext mc) { return add(augend).round(mc); }
  public BigDecimal subtract(BigDecimal subtrahend) { return add(subtrahend.negate()); }
  public BigDecimal negate() { return new BigDecimal(v.negate(), scale); }
  public BigDecimal abs() { return signum() < 0 ? negate() : this; }
  public BigDecimal multiply(BigDecimal multiplicand) { return new BigDecimal(v.multiply(multiplicand.v), scale + multiplicand.scale); }
  public BigDecimal multiply(BigDecimal multiplicand, MathContext mc) { return multiply(multiplicand).round(mc); }
  public BigDecimal movePointRight(int n) { BigDecimal d = new BigDecimal(v, scale - n); return d.scale < 0 ? d.setScale(0) : d; }
  public BigDecimal movePointLeft(int n) { return movePointRight(-n); }
  public BigDecimal pow(int n) { return new BigDecimal(v.pow(n), scale * n); }

  private static BigInteger quotient(BigInteger a, BigInteger b, RoundingMode m) {
    BigInteger[] q = a.divideAndRemainder(b);
    if (q[1].signum() == 0) return q[0];
    int s = a.signum() * b.signum(), half = q[1].abs().shiftLeft(1).compareTo(b.abs());
    boolean up;
    switch (m) {
      case UP: up = true; break;
      case DOWN: up = false; break;
      case CEILING: up = s > 0; break;
      case FLOOR: up = s < 0; break;
      case HALF_UP: up = half >= 0; break;
      case HALF_DOWN: up = half > 0; break;
      case HALF_EVEN: up = half > 0 || half == 0 && q[0].testBit(0); break;
      default: throw new ArithmeticException("Rounding necessary");
    }
    return up ? q[0].add(BigInteger.valueOf(s)) : q[0];
  }
  public BigDecimal divide(BigDecimal divisor, int s, RoundingMode roundingMode) {
    if (divisor.signum() == 0) throw new ArithmeticException(signum() == 0 ? "Division undefined" : "Division by zero");
    int d = s + divisor.scale - scale;
    return new BigDecimal(quotient(d >= 0 ? v.multiply(ten(d)) : v, d >= 0 ? divisor.v : divisor.v.multiply(ten(-d)), roundingMode), s);
  }
  public BigDecimal divide(BigDecimal divisor, int s, int m) { return divide(divisor, s, RoundingMode.valueOf(m)); }
  public BigDecimal divide(BigDecimal divisor, RoundingMode roundingMode) { return divide(divisor, scale, roundingMode); }
  public BigDecimal divide(BigDecimal divisor, int m) { return divide(divisor, scale, m); }
  public BigDecimal divide(BigDecimal divisor, MathContext mc) {
    if (mc.precision == 0) return divide(divisor);
    int want = scale - divisor.scale;
    if (divisor.signum() == 0) throw new ArithmeticException(signum() == 0 ? "Division undefined" : "Division by zero");
    if (signum() == 0) return new BigDecimal(BigInteger.ZERO, want);
    BigDecimal q = divide(divisor, want + mc.precision + 3 + Math.max(0, divisor.precision() - precision()), RoundingMode.DOWN);
    // Keep a mark of what was cut off, so that ties are seen for what they are.
    if (q.multiply(divisor).compareTo(this) != 0) q = new BigDecimal(q.v.multiply(BigInteger.TEN).add(BigInteger.valueOf(signum() * divisor.signum())), q.scale + 1);
    return q.round(mc).strip(want);
  }
  /** Drops zeros at the end down to a scale. */
  private BigDecimal strip(int to) { BigInteger x = v; int s = scale; while (s > to) { BigInteger[] q = x.divideAndRemainder(BigInteger.TEN); if (q[1].signum() != 0) break; x = q[0]; s--; } return new BigDecimal(x, s); }
  public BigDecimal divide(BigDecimal divisor) {
    if (divisor.signum() == 0) throw new ArithmeticException(signum() == 0 ? "Division undefined" : "Division by zero");
    int want = scale - divisor.scale;
    if (signum() == 0) return new BigDecimal(BigInteger.ZERO, want);
    BigInteger d = divisor.v.abs().divide(v.gcd(divisor.v)), five = BigInteger.valueOf(5);
    int twos = d.getLowestSetBit(), fives = 0;
    d = d.shiftRight(twos);
    while (d.remainder(five).signum() == 0) { d = d.divide(five); fives++; }
    if (!d.equals(BigInteger.ONE)) throw new ArithmeticException("Non-terminating decimal expansion; no exact representable decimal result.");
    return divide(divisor, want + Math.max(twos, fives), RoundingMode.UNNECESSARY).strip(want);
  }
  public BigDecimal divideToIntegralValue(BigDecimal divisor) { int want = scale - divisor.scale; BigDecimal q = divide(divisor, 0, RoundingMode.DOWN); return want >= 0 ? q.setScale(want) : q.strip(want); }
  public BigDecimal remainder(BigDecimal divisor) { return subtract(divideToIntegralValue(divisor).multiply(divisor)); }
  public BigDecimal round(MathContext mc) { int p = precision(); if (mc.precision == 0 || p <= mc.precision) return this; BigDecimal r = setScale(scale - (p - mc.precision), mc.mode); return r.precision() > mc.precision ? r.round(mc) : r; }
  public BigDecimal setScale(int s) { return setScale(s, RoundingMode.UNNECESSARY); }
  public BigDecimal setScale(int s, int m) { return setScale(s, RoundingMode.valueOf(m)); }
  public BigDecimal setScale(int s, RoundingMode roundingMode) { return s >= scale ? new BigDecimal(at(s), s) : new BigDecimal(quotient(v, ten(scale - s), roundingMode), s); }
  public BigDecimal stripTrailingZeros() { return signum() == 0 ? ZERO : strip(Integer.MIN_VALUE); }
  public int scale() { return scale; }
  public int signum() { return v.signum(); }
  public int precision() { return v.signum() == 0 ? 1 : v.abs().toString().length(); }
  public BigInteger unscaledValue() { return v; }
  public BigInteger toBigInteger() { return scale <= 0 ? at(0) : v.divide(ten(scale)); }
  public int compareTo(BigDecimal val) { int s = Math.max(scale, val.scale); return at(s).compareTo(val.at(s)); }
  public boolean equals(Object x) { return x instanceof BigDecimal && scale == ((BigDecimal) x).scale && v.equals(((BigDecimal) x).v); }
  public int hashCode() { return 31 * v.hashCode() + scale; }
  public BigDecimal min(BigDecimal val) { return compareTo(val) <= 0 ? this : val; }
  public BigDecimal max(BigDecimal val) { return compareTo(val) >= 0 ? this : val; }
  public int intValue() { return toBigInteger().intValue(); }
  public long longValue() { return toBigInteger().longValue(); }
  public float floatValue() { return Float.parseFloat(toString()); }
  public double doubleValue() { return Double.parseDouble(toString()); }
  public String toString() {
    String s = v.abs().toString(), neg = v.signum() < 0 ? "-" : "";
    if (scale == 0) return neg + s;
    long e = -(long) scale + s.length() - 1;
    if (scale > 0 && e >= -6) { int k = s.length() - scale; return neg + (k > 0 ? s.substring(0, k) + "." + s.substring(k) : "0." + "0".repeat(-k) + s); }
    return neg + s.charAt(0) + (s.length() > 1 ? "." + s.substring(1) : "") + (e != 0 ? "E" + (e > 0 ? "+" : "") + e : "");
  }
  public String toPlainString() {
    if (scale <= 0) return at(0).toString();
    String s = v.abs().toString(), neg = v.signum() < 0 ? "-" : "";
    int k = s.length() - scale;
    return neg + (k > 0 ? s.substring(0, k) + "." + s.substring(k) : "0." + "0".repeat(-k) + s);
  }
  private void writeObject(java.io.ObjectOutputStream s) throws java.io.IOException { java.io.ObjectOutputStream.PutField f = s.putFields(); f.put("scale", scale); f.put("intVal", (Object) v); s.writeFields(); }
  private void readObject(java.io.ObjectInputStream s) throws java.io.IOException, ClassNotFoundException { java.io.ObjectInputStream.GetField f = s.readFields(); scale = f.get("scale", 0); v = (BigInteger) f.get("intVal", (Object) null); if (v == null) throw new java.io.StreamCorruptedException("BigDecimal: null intVal in stream"); }
}
