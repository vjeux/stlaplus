package java.lang;

public final class Math {
  public static final double E = 2.718281828459045, PI = 3.141592653589793;
  private Math() {}

  public static int abs(int v) { return v < 0 ? -v : v; }
  public static long abs(long v) { return v < 0 ? -v : v; }
  public static float abs(float v) { return Float.intBitsToFloat(Float.floatToRawIntBits(v) & 0x7fffffff); }
  public static double abs(double v) { return Double.longBitsToDouble(Double.doubleToRawLongBits(v) & 0x7fffffffffffffffL); }
  public static int max(int a, int b) { return a >= b ? a : b; }
  public static long max(long a, long b) { return a >= b ? a : b; }
  public static float max(float a, float b) { return (float) max((double) a, (double) b); }
  public static double max(double a, double b) { return a != a ? a : a == 0 && b == 0 && Double.doubleToRawLongBits(a) < 0 ? b : a >= b ? a : b; }
  public static int min(int a, int b) { return a <= b ? a : b; }
  public static long min(long a, long b) { return a <= b ? a : b; }
  public static float min(float a, float b) { return (float) min((double) a, (double) b); }
  public static double min(double a, double b) { return a != a ? a : a == 0 && b == 0 && Double.doubleToRawLongBits(b) < 0 ? b : a <= b ? a : b; }

  public static int addExact(int a, int b) { int r = a + b; if (((a ^ r) & (b ^ r)) < 0) throw new ArithmeticException("integer overflow"); return r; }
  public static long addExact(long a, long b) { long r = a + b; if (((a ^ r) & (b ^ r)) < 0) throw new ArithmeticException("long overflow"); return r; }
  public static int subtractExact(int a, int b) { int r = a - b; if (((a ^ b) & (a ^ r)) < 0) throw new ArithmeticException("integer overflow"); return r; }
  public static long subtractExact(long a, long b) { long r = a - b; if (((a ^ b) & (a ^ r)) < 0) throw new ArithmeticException("long overflow"); return r; }
  public static int multiplyExact(int a, int b) { long r = (long) a * b; if ((int) r != r) throw new ArithmeticException("integer overflow"); return (int) r; }
  public static long multiplyExact(long a, long b) {
    long r = a * b;
    if (multiplyHigh(a, b) != r >> 63) throw new ArithmeticException("long overflow");
    return r;
  }
  public static int negateExact(int a) { if (a == Integer.MIN_VALUE) throw new ArithmeticException("integer overflow"); return -a; }
  public static int incrementExact(int a) { return addExact(a, 1); }
  public static int toIntExact(long v) { if ((int) v != v) throw new ArithmeticException("integer overflow"); return (int) v; }
  public static long multiplyHigh(long a, long b) {
    long a1 = a >> 32, a0 = a & 0xffffffffL, b1 = b >> 32, b0 = b & 0xffffffffL;
    long t = a1 * b0 + (a0 * b0 >>> 32), w = (t & 0xffffffffL) + a0 * b1;
    return a1 * b1 + (t >> 32) + (w >> 32);
  }
  public static int floorDiv(int a, int b) { int q = a / b; return (a ^ b) < 0 && q * b != a ? q - 1 : q; }
  public static long floorDiv(long a, long b) { long q = a / b; return (a ^ b) < 0 && q * b != a ? q - 1 : q; }
  public static int floorMod(int a, int b) { int m = a % b; return (m ^ b) < 0 && m != 0 ? m + b : m; }
  public static long floorMod(long a, long b) { long m = a % b; return (m ^ b) < 0 && m != 0 ? m + b : m; }
  public static int floorMod(long a, int b) { return (int) floorMod(a, (long) b); }

  public static long round(double v) {
    if (v != v) return 0;
    double f = floor(v);
    return (long) (v - f >= 0.5 ? f + 1 : f);
  }
  public static int round(float v) { return (int) max(min(round((double) v), Integer.MAX_VALUE), Integer.MIN_VALUE); }
  /** The distance to the next number away from zero. */
  public static double ulp(double v) { double a = Double.longBitsToDouble(Double.doubleToRawLongBits(v) & 0x7ff0000000000000L); return v != v || a == Double.POSITIVE_INFINITY ? abs(v) : max(a * 0x1p-52, Double.MIN_VALUE); }
  public static double nextUp(double v) { return v != v || v == Double.POSITIVE_INFINITY ? v : v == 0 ? Double.MIN_VALUE : Double.longBitsToDouble(Double.doubleToRawLongBits(v) + (v > 0 ? 1 : -1)); }
  public static double nextDown(double v) { return -nextUp(-v); }
  /** What is left of `a` when the nearest multiple of `b` is taken away, or the even one of two that are as near. */
  public static double IEEEremainder(double a, double b) {
    double x = abs(a), y = abs(b);
    if (x != x || y != y || x == Double.POSITIVE_INFINITY || y == 0) return Double.NaN;
    if (y <= Double.MAX_VALUE / 2) x %= y + y;
    boolean small = y < 4.5E-308; // half of it may not be exact
    if (small ? x + x > y : x > y / 2) { x -= y; if (small ? x + x >= y : x >= y / 2) x -= y; }
    return a < 0 || 1 / a < 0 ? -x : x;
  }
  public static double signum(double v) { return v > 0 ? 1 : v < 0 ? -1 : v; }
  public static double toRadians(double v) { return v * 0.017453292519943295; }
  public static double toDegrees(double v) { return v * 57.29577951308232; }
  public static double random() { return Holder.R.nextDouble(); }
  private static final class Holder { static final java.util.Random R = new java.util.Random(); }

  // These are exact in every Java.
  @Fx("") public static native double sqrt(double v);
  @Fx("") public static native double floor(double v);
  @Fx("") public static native double ceil(double v);
  @Fx("") public static native double rint(double v);

  // For these Java has code of its own for each processor. On x86-64 it is Intel's.
  public static double exp(double v) { return IntelMath.exp(v); }
  public static double log(double v) { return IntelMath.log(v); }
  public static double log10(double v) { return IntelMath.log10(v); }
  public static double sin(double v) { return IntelMath.sin(v); }
  public static double cos(double v) { return IntelMath.cos(v); }
  public static double tan(double v) { return IntelMath.tan(v); }
  public static double pow(double a, double b) {
    if (b == 2.0) return a * a;
    if (b == 0.5 && a > 0) return sqrt(a);
    if (b != b || abs(a) == 1 && abs(b) == Double.POSITIVE_INFINITY) return Double.NaN;
    // Intel's code has the same exact result, but it needs its tables. TLC asks for 2^64 at the end of each run.
    if (a == 2 && b == (int) b && abs(b) < 1000) return Double.longBitsToDouble((long) (int) b + 1023 << 52);
    return IntelMath.pow(a, b);
  }
  /** The first bits of 1 / x for a float, as the instruction rcpps gives them. They depend on the processor. */
  @Fx("io") static native int reciprocal(int bits);

  // The others are the same as in StrictMath.
  public static double cbrt(double v) { return StrictMath.cbrt(v); }
  public static double log1p(double v) { return StrictMath.log1p(v); }
  public static double expm1(double v) { return StrictMath.expm1(v); }
  public static double asin(double v) { return StrictMath.asin(v); }
  public static double acos(double v) { return StrictMath.acos(v); }
  public static double atan(double v) { return StrictMath.atan(v); }
  public static double atan2(double a, double b) { return StrictMath.atan2(a, b); }
  public static double hypot(double a, double b) { return StrictMath.hypot(a, b); }
  public static double sinh(double v) { return StrictMath.sinh(v); }
  public static double cosh(double v) { return StrictMath.cosh(v); }
  public static double tanh(double v) { return StrictMath.tanh(v); }

  // ---------------------------------------------------------------- whole numbers

  public static int absExact(int v) { if (v == Integer.MIN_VALUE) throw new ArithmeticException("Overflow to represent absolute value of Integer.MIN_VALUE"); return abs(v); }
  public static long absExact(long v) { if (v == Long.MIN_VALUE) throw new ArithmeticException("Overflow to represent absolute value of Long.MIN_VALUE"); return abs(v); }
  public static long multiplyExact(long a, int b) { return multiplyExact(a, (long) b); }
  public static long multiplyFull(int a, int b) { return (long) a * b; }
  public static long unsignedMultiplyHigh(long a, long b) { return multiplyHigh(a, b) + (a >> 63 & b) + (b >> 63 & a); }
  public static long negateExact(long v) { if (v == Long.MIN_VALUE) throw new ArithmeticException("long overflow"); return -v; }
  public static long incrementExact(long v) { return addExact(v, 1L); }
  public static int decrementExact(int v) { return subtractExact(v, 1); }
  public static long decrementExact(long v) { return subtractExact(v, 1L); }
  public static int divideExact(int a, int b) { if (a == Integer.MIN_VALUE && b == -1) throw new ArithmeticException("integer overflow"); return a / b; }
  public static long divideExact(long a, long b) { if (a == Long.MIN_VALUE && b == -1) throw new ArithmeticException("long overflow"); return a / b; }
  public static int floorDivExact(int a, int b) { if (a == Integer.MIN_VALUE && b == -1) throw new ArithmeticException("integer overflow"); return floorDiv(a, b); }
  public static long floorDivExact(long a, long b) { if (a == Long.MIN_VALUE && b == -1) throw new ArithmeticException("long overflow"); return floorDiv(a, b); }
  public static int ceilDivExact(int a, int b) { if (a == Integer.MIN_VALUE && b == -1) throw new ArithmeticException("integer overflow"); return ceilDiv(a, b); }
  public static long ceilDivExact(long a, long b) { if (a == Long.MIN_VALUE && b == -1) throw new ArithmeticException("long overflow"); return ceilDiv(a, b); }
  public static long floorDiv(long a, int b) { return floorDiv(a, (long) b); }
  public static int ceilDiv(int a, int b) { int q = a / b; return (a ^ b) >= 0 && q * b != a ? q + 1 : q; }
  public static long ceilDiv(long a, int b) { return ceilDiv(a, (long) b); }
  public static long ceilDiv(long a, long b) { long q = a / b; return (a ^ b) >= 0 && q * b != a ? q + 1 : q; }
  public static int ceilMod(int a, int b) { int m = a % b; return (m ^ b) >= 0 && m != 0 ? m - b : m; }
  public static int ceilMod(long a, int b) { return (int) ceilMod(a, (long) b); }
  public static long ceilMod(long a, long b) { long m = a % b; return (m ^ b) >= 0 && m != 0 ? m - b : m; }
  public static int clamp(long v, int min, int max) { if (min > max) throw new IllegalArgumentException(min + " > " + max); return (int) min(max, max(v, min)); }
  public static long clamp(long v, long min, long max) { if (min > max) throw new IllegalArgumentException(min + " > " + max); return min(max, max(v, min)); }
  public static double clamp(double v, double min, double max) {
    if (min != min) throw new IllegalArgumentException("min is NaN");
    if (max != max) throw new IllegalArgumentException("max is NaN");
    if (Double.compare(min, max) > 0) throw new IllegalArgumentException(min + " > " + max);
    return min(max, max(v, min));
  }
  public static float clamp(float v, float min, float max) {
    if (min != min) throw new IllegalArgumentException("min is NaN");
    if (max != max) throw new IllegalArgumentException("max is NaN");
    if (Float.compare(min, max) > 0) throw new IllegalArgumentException(min + " > " + max);
    return min(max, max(v, min));
  }

  // ---------------------------------------------------------------- the parts of a number

  public static double copySign(double v, double sign) { return Double.longBitsToDouble(Double.doubleToRawLongBits(sign) & Long.MIN_VALUE | Double.doubleToRawLongBits(v) & Long.MAX_VALUE); }
  public static float copySign(float v, float sign) { return Float.intBitsToFloat(Float.floatToRawIntBits(sign) & Integer.MIN_VALUE | Float.floatToRawIntBits(v) & Integer.MAX_VALUE); }
  public static float signum(float v) { return v > 0 ? 1f : v < 0 ? -1f : v; }
  public static int getExponent(double v) { return (int) (Double.doubleToRawLongBits(v) >> 52 & 0x7ff) - 1023; }
  public static int getExponent(float v) { return (Float.floatToRawIntBits(v) >> 23 & 0xff) - 127; }
  public static float ulp(float v) { float a = Float.intBitsToFloat(Float.floatToRawIntBits(v) & 0x7fffffff); return a != a || a == Float.POSITIVE_INFINITY ? a : a == Float.MAX_VALUE ? 0x1p104f : nextUp(a) - a; }
  public static float nextUp(float v) { return v != v || v == Float.POSITIVE_INFINITY ? v : v == 0 ? Float.MIN_VALUE : Float.intBitsToFloat(Float.floatToRawIntBits(v) + (v > 0 ? 1 : -1)); }
  public static float nextDown(float v) { return -nextUp(-v); }
  public static double nextAfter(double v, double to) { return v != v || to != to ? v + to : v == to ? to : v < to ? nextUp(v) : nextDown(v); }
  public static float nextAfter(float v, double to) { return v != v || to != to ? v + (float) to : v == to ? (float) to : v < to ? nextUp(v) : nextDown(v); }
  /** v times 2 to the power of n, rounded once. */
  public static double scalb(double v, int n) { return StrictMath.scalbn(v, n); }
  public static float scalb(float v, int n) { return (float) scalb((double) v, max(min(n, 278), -278)); }
  /** a times b plus c, rounded once: worked out with all digits. */
  public static double fma(double a, double b, double c) {
    if (a != a || b != b || c != c) return Double.NaN;
    if (Double.isInfinite(a) || Double.isInfinite(b) || Double.isInfinite(c)) return Double.isInfinite(c) && !Double.isInfinite(a) && !Double.isInfinite(b) ? c : a * b + c;
    if (a == 0 || b == 0) return a * b + c;
    if (c == 0) return a * b;
    java.math.BigDecimal p = new java.math.BigDecimal(a).multiply(new java.math.BigDecimal(b));
    p = p.add(new java.math.BigDecimal(c));
    return p.signum() == 0 ? 0.0 : p.doubleValue();
  }
  public static float fma(float a, float b, float c) {
    if (!Float.isFinite(a) || !Float.isFinite(b) || !Float.isFinite(c)) return (float) fma((double) a, (double) b, (double) c);
    if (a == 0 || b == 0) return a * b + c;
    java.math.BigDecimal p = new java.math.BigDecimal((double) a * b).add(new java.math.BigDecimal(c));
    return p.signum() == 0 ? (float) ((double) a * b + c) : p.floatValue();
  }
}
