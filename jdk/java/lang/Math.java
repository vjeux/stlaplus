package java.lang;

public final class Math {
  public static final double E = 2.718281828459045, PI = 3.141592653589793;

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

  @Fx("") public static native double sqrt(double v);
  @Fx("") public static native double cbrt(double v);
  @Fx("") public static native double floor(double v);
  @Fx("") public static native double ceil(double v);
  @Fx("") public static native double rint(double v);
  @Fx("") public static native double exp(double v);
  @Fx("") public static native double log(double v);
  @Fx("") public static native double log10(double v);
  @Fx("") public static native double log1p(double v);
  @Fx("") public static native double pow(double a, double b);
  @Fx("") public static native double sin(double v);
  @Fx("") public static native double cos(double v);
  @Fx("") public static native double tan(double v);
  @Fx("") public static native double atan(double v);
  @Fx("") public static native double atan2(double a, double b);
  @Fx("") public static native double hypot(double a, double b);
  @Fx("") public static native double sinh(double v);
  @Fx("") public static native double cosh(double v);
}
