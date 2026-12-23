package java.lang;

/**
 * Functions whose results are the same everywhere. The logarithm follows fdlibm:
 *
 * Copyright (C) 1993 by Sun Microsystems, Inc. All rights reserved.
 * Developed at SunSoft, a Sun Microsystems, Inc. business.
 * Permission to use, copy, modify, and distribute this software is freely granted, provided that this notice is preserved.
 *
 * The others are the ones of {@link Math}, which can differ from fdlibm in the last bit.
 */
public final class StrictMath {
  public static final double E = Math.E, PI = Math.PI;
  private static final double LN2_HI = 6.93147180369123816490e-01, LN2_LO = 1.90821492927058770002e-10, TWO54 = 1.80143985094819840000e+16,
      LG1 = 6.666666666666735130e-01, LG2 = 3.999999999940941908e-01, LG3 = 2.857142874366239149e-01, LG4 = 2.222219843214978396e-01,
      LG5 = 1.818357216161805012e-01, LG6 = 1.531383769920937332e-01, LG7 = 1.479819860511658591e-01;

  private static int high(double x) { return (int) (Double.doubleToRawLongBits(x) >> 32); }
  private static double high(double x, int h) { return Double.longBitsToDouble((long) h << 32 | Double.doubleToRawLongBits(x) & 0xffffffffL); }

  public static double log(double x) {
    int hx = high(x), lx = (int) Double.doubleToRawLongBits(x), k = 0;
    if (hx < 0x00100000) { // x < 2**-1022
      if ((hx & 0x7fffffff | lx) == 0) return Double.NEGATIVE_INFINITY;
      if (hx < 0) return Double.NaN;
      k -= 54;
      x *= TWO54;
      hx = high(x);
    }
    if (hx >= 0x7ff00000) return x + x;
    k += (hx >> 20) - 1023;
    hx &= 0x000fffff;
    int i = hx + 0x95f64 & 0x100000;
    x = high(x, hx | i ^ 0x3ff00000); // normalize x or x/2
    k += i >> 20;
    double f = x - 1.0, dk = k;
    if ((0x000fffff & 2 + hx) < 3) { // |f| < 2**-20
      if (f == 0) return k == 0 ? 0 : dk * LN2_HI + dk * LN2_LO;
      double r = f * f * (0.5 - 0.33333333333333333 * f);
      return k == 0 ? f - r : dk * LN2_HI - (r - dk * LN2_LO - f);
    }
    double s = f / (2.0 + f), z = s * s, w = z * z;
    double t1 = w * (LG2 + w * (LG4 + w * LG6)), t2 = z * (LG1 + w * (LG3 + w * (LG5 + w * LG7))), r = t2 + t1;
    if ((hx - 0x6147a | 0x6b851 - hx) > 0) {
      double hfsq = 0.5 * f * f;
      return k == 0 ? f - (hfsq - s * (hfsq + r)) : dk * LN2_HI - (hfsq - (s * (hfsq + r) + dk * LN2_LO) - f);
    }
    return k == 0 ? f - s * (f - r) : dk * LN2_HI - (s * (f - r) - dk * LN2_LO - f);
  }

  /** The remainder with the quotient rounded to the nearest whole number, to the even one if two are as near. */
  public static double IEEEremainder(double x, double p) {
    if (p == 0 || x != x || p != p || Double.isInfinite(x)) return Double.NaN;
    if (Double.isInfinite(p)) return x;
    double a = Math.abs(p), r = a <= Double.MAX_VALUE / 2 ? x % (a + a) : x, h = 0.5 * a, y = Math.abs(r);
    if (a < 0x1p-1021) { if (y + y > a) { y -= a; if (y + y >= a) y -= a; } } else if (y > h) { y -= a; if (y >= h) y -= a; }
    return Double.longBitsToDouble(Double.doubleToRawLongBits(y) ^ Double.doubleToRawLongBits(x) & Long.MIN_VALUE);
  }

  public static int abs(int v) { return Math.abs(v); }
  public static long abs(long v) { return Math.abs(v); }
  public static double abs(double v) { return Math.abs(v); }
  public static int max(int a, int b) { return Math.max(a, b); }
  public static double max(double a, double b) { return Math.max(a, b); }
  public static int min(int a, int b) { return Math.min(a, b); }
  public static double min(double a, double b) { return Math.min(a, b); }
  public static double sqrt(double v) { return Math.sqrt(v); }
  public static double cbrt(double v) { return Math.cbrt(v); }
  public static double floor(double v) { return Math.floor(v); }
  public static double ceil(double v) { return Math.ceil(v); }
  public static double rint(double v) { return Math.rint(v); }
  public static double exp(double v) { return Math.exp(v); }
  public static double log10(double v) { return Math.log10(v); }
  public static double log1p(double v) { return Math.log1p(v); }
  public static double pow(double a, double b) { return Math.pow(a, b); }
  public static double sin(double v) { return Math.sin(v); }
  public static double cos(double v) { return Math.cos(v); }
  public static double tan(double v) { return Math.tan(v); }
  public static double atan(double v) { return Math.atan(v); }
  public static double atan2(double a, double b) { return Math.atan2(a, b); }
  public static double hypot(double a, double b) { return Math.hypot(a, b); }
  public static double sinh(double v) { return Math.sinh(v); }
  public static double cosh(double v) { return Math.cosh(v); }
}
