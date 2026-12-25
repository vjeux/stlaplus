package java.lang;

/**
 * Functions whose results are the same everywhere. They follow the C files of fdlibm 5.3 line by line, with the same names:
 *
 * Copyright (C) 1993, 2004 by Sun Microsystems, Inc. All rights reserved.
 * Developed at SunSoft, a Sun Microsystems, Inc. business.
 * Permission to use, copy, modify, and distribute this software is freely granted, provided that this notice is preserved.
 *
 * Everything that is exact, or that Java defines by whole numbers, is in {@link Math}.
 */
public final class StrictMath {
  public static final double E = Math.E, PI = Math.PI;
  private StrictMath() {}

  // The upper and the lower half of a number, as whole numbers.
  private static int high(double x) { return (int) (Double.doubleToRawLongBits(x) >> 32); }
  private static int low(double x) { return (int) Double.doubleToRawLongBits(x); }
  private static double high(double x, int h) { return Double.longBitsToDouble((long) h << 32 | Double.doubleToRawLongBits(x) & 0xffffffffL); }
  private static double low(double x, int l) { return Double.longBitsToDouble(Double.doubleToRawLongBits(x) & 0xffffffff00000000L | l & 0xffffffffL); }

  private static final double one = 1.0, two = 2.0, half = 0.5, huge = 1.0e+300, tiny = 1.0e-300, two54 = 1.80143985094819840000e+16, two24 = 1.67772160000000000000e+07, twon24 = 5.96046447753906250000e-08;

  // ---------------------------------------------------------------- e_exp.c

  private static final double twom1000 = 9.33263618503218878990e-302, o_threshold = 7.09782712893383973096e+02, u_threshold = -7.45133219101941108420e+02;
  private static final double ln2_hi = 6.93147180369123816490e-01, ln2_lo = 1.90821492927058770002e-10, invln2 = 1.44269504088896338700e+00;
  private static final double P1 = 1.66666666666666019037e-01, P2 = -2.77777777770155933842e-03, P3 = 6.61375632143793436117e-05, P4 = -1.65339022054652515390e-06, P5 = 4.13813679705723846039e-08;

  public static double exp(double x) {
    double y, hi = 0, lo = 0, c, t;
    int k = 0, hx = high(x), xsb = hx >> 31 & 1;
    hx &= 0x7fffffff;
    if (hx >= 0x40862E42) {
      if (hx >= 0x7ff00000) {
        if ((hx & 0xfffff | low(x)) != 0) return x + x;
        return xsb == 0 ? x : 0.0;
      }
      if (x > o_threshold) return huge * huge;
      if (x < u_threshold) return twom1000 * twom1000;
    }
    if (hx > 0x3fd62e42) {
      if (hx < 0x3FF0A2B2) {
        hi = xsb == 0 ? x - ln2_hi : x + ln2_hi; lo = xsb == 0 ? ln2_lo : -ln2_lo; k = 1 - xsb - xsb;
      } else {
        k = (int) (invln2 * x + (xsb == 0 ? 0.5 : -0.5));
        t = k;
        hi = x - t * ln2_hi;
        lo = t * ln2_lo;
      }
      x = hi - lo;
    } else if (hx < 0x3e300000) {
      if (huge + x > one) return one + x;
    } else k = 0;
    t = x * x;
    c = x - t * (P1 + t * (P2 + t * (P3 + t * (P4 + t * P5))));
    if (k == 0) return one - (x * c / (c - 2.0) - x);
    y = one - (lo - x * c / (2.0 - c) - hi);
    if (k >= -1021) return high(y, high(y) + (k << 20));
    return high(y, high(y) + (k + 1000 << 20)) * twom1000;
  }

  // ---------------------------------------------------------------- e_log.c

  private static final double Lg1 = 6.666666666666735130e-01, Lg2 = 3.999999999940941908e-01, Lg3 = 2.857142874366239149e-01, Lg4 = 2.222219843214978396e-01,
      Lg5 = 1.818357216161805012e-01, Lg6 = 1.531383769920937332e-01, Lg7 = 1.479819860511658591e-01;

  public static double log(double x) {
    int hx = high(x), lx = low(x), k = 0;
    if (hx < 0x00100000) { // x < 2**-1022
      if ((hx & 0x7fffffff | lx) == 0) return Double.NEGATIVE_INFINITY;
      if (hx < 0) return Double.NaN;
      k -= 54;
      x *= two54;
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
      if (f == 0) return k == 0 ? 0 : dk * ln2_hi + dk * ln2_lo;
      double r = f * f * (0.5 - 0.33333333333333333 * f);
      return k == 0 ? f - r : dk * ln2_hi - (r - dk * ln2_lo - f);
    }
    double s = f / (2.0 + f), z = s * s, w = z * z;
    double t1 = w * (Lg2 + w * (Lg4 + w * Lg6)), t2 = z * (Lg1 + w * (Lg3 + w * (Lg5 + w * Lg7))), r = t2 + t1;
    if ((hx - 0x6147a | 0x6b851 - hx) > 0) {
      double hfsq = 0.5 * f * f;
      return k == 0 ? f - (hfsq - s * (hfsq + r)) : dk * ln2_hi - (hfsq - (s * (hfsq + r) + dk * ln2_lo) - f);
    }
    return k == 0 ? f - s * (f - r) : dk * ln2_hi - (s * (f - r) - dk * ln2_lo - f);
  }

  // ---------------------------------------------------------------- e_log10.c

  private static final double ivln10 = 4.34294481903251816668e-01, log10_2hi = 3.01029995663611771306e-01, log10_2lo = 3.69423907715893078616e-13;

  public static double log10(double x) {
    int hx = high(x), lx = low(x), k = 0;
    if (hx < 0x00100000) {
      if ((hx & 0x7fffffff | lx) == 0) return Double.NEGATIVE_INFINITY;
      if (hx < 0) return Double.NaN;
      k -= 54; x *= two54;
      hx = high(x);
    }
    if (hx >= 0x7ff00000) return x + x;
    k += (hx >> 20) - 1023;
    int i = (k & 0x80000000) >>> 31;
    hx = hx & 0x000fffff | 0x3ff - i << 20;
    double y = k + i;
    x = high(x, hx);
    double z = y * log10_2lo + ivln10 * log(x);
    return z + y * log10_2hi;
  }

  // ---------------------------------------------------------------- s_log1p.c

  public static double log1p(double x) {
    double hfsq, f = 0, c = 0, s, z, r, u;
    int k = 1, hx = high(x), hu = 0, ax = hx & 0x7fffffff;
    if (hx < 0x3FDA827A) {
      if (ax >= 0x3ff00000) return x == -1.0 ? Double.NEGATIVE_INFINITY : Double.NaN;
      if (ax < 0x3e200000) {
        if (two54 + x > 0.0 && ax < 0x3c900000) return x;
        return x - x * x * 0.5;
      }
      if (hx > 0 || hx <= 0xbfd2bec3) { k = 0; f = x; hu = 1; }
    }
    if (hx >= 0x7ff00000) return x + x;
    if (k != 0) {
      if (hx < 0x43400000) {
        u = 1.0 + x;
        hu = high(u);
        k = (hu >> 20) - 1023;
        c = k > 0 ? 1.0 - (u - x) : x - (u - 1.0);
        c /= u;
      } else {
        u = x;
        hu = high(u);
        k = (hu >> 20) - 1023;
        c = 0;
      }
      hu &= 0x000fffff;
      if (hu < 0x6a09e) u = high(u, hu | 0x3ff00000);
      else {
        k += 1;
        u = high(u, hu | 0x3fe00000);
        hu = 0x00100000 - hu >> 2;
      }
      f = u - 1.0;
    }
    hfsq = 0.5 * f * f;
    if (hu == 0) {
      if (f == 0.0) { if (k == 0) return 0.0; c += k * ln2_lo; return k * ln2_hi + c; }
      r = hfsq * (1.0 - 0.66666666666666666 * f);
      return k == 0 ? f - r : k * ln2_hi - (r - (k * ln2_lo + c) - f);
    }
    s = f / (2.0 + f);
    z = s * s;
    r = z * (Lg1 + z * (Lg2 + z * (Lg3 + z * (Lg4 + z * (Lg5 + z * (Lg6 + z * Lg7))))));
    return k == 0 ? f - (hfsq - s * (hfsq + r)) : k * ln2_hi - (hfsq - (s * (hfsq + r) + (k * ln2_lo + c)) - f);
  }

  // ---------------------------------------------------------------- s_expm1.c

  private static final double Q1 = -3.33333333333331316428e-02, Q2 = 1.58730158725481460165e-03, Q3 = -7.93650757867487942473e-05, Q4 = 4.00821782732936239552e-06, Q5 = -2.01099218183624371326e-07;

  public static double expm1(double x) {
    double y, hi, lo, c = 0, t, e, hxs, hfx, r1;
    int k, hx = high(x), xsb = hx & 0x80000000;
    hx &= 0x7fffffff;
    if (hx >= 0x4043687A) {
      if (hx >= 0x40862E42) {
        if (hx >= 0x7ff00000) {
          if ((hx & 0xfffff | low(x)) != 0) return x + x;
          return xsb == 0 ? x : -1.0;
        }
        if (x > o_threshold) return huge * huge;
      }
      if (xsb != 0 && x + tiny < 0.0) return tiny - one;
    }
    if (hx > 0x3fd62e42) {
      if (hx < 0x3FF0A2B2) {
        if (xsb == 0) { hi = x - ln2_hi; lo = ln2_lo; k = 1; }
        else { hi = x + ln2_hi; lo = -ln2_lo; k = -1; }
      } else {
        k = (int) (invln2 * x + (xsb == 0 ? 0.5 : -0.5));
        t = k;
        hi = x - t * ln2_hi;
        lo = t * ln2_lo;
      }
      x = hi - lo;
      c = hi - x - lo;
    } else if (hx < 0x3c900000) {
      t = huge + x;
      return x - (t - (huge + x));
    } else k = 0;
    hfx = 0.5 * x;
    hxs = x * hfx;
    r1 = one + hxs * (Q1 + hxs * (Q2 + hxs * (Q3 + hxs * (Q4 + hxs * Q5))));
    t = 3.0 - r1 * hfx;
    e = hxs * ((r1 - t) / (6.0 - x * t));
    if (k == 0) return x - (x * e - hxs);
    e = x * (e - c) - c;
    e -= hxs;
    if (k == -1) return 0.5 * (x - e) - 0.5;
    if (k == 1) return x < -0.25 ? -2.0 * (e - (x + 0.5)) : one + 2.0 * (x - e);
    if (k <= -2 || k > 56) {
      y = one - (e - x);
      return high(y, high(y) + (k << 20)) - one;
    }
    if (k < 20) {
      t = high(one, 0x3ff00000 - (0x200000 >> k));
      y = t - (e - x);
    } else {
      t = high(one, 0x3ff - k << 20);
      y = x - (e + t);
      y += one;
    }
    return high(y, high(y) + (k << 20));
  }

  // ---------------------------------------------------------------- s_scalbn.c

  static double scalbn(double x, int n) {
    int hx = high(x), lx = low(x), k = (hx & 0x7ff00000) >> 20;
    if (k == 0) {
      if ((lx | hx & 0x7fffffff) == 0) return x;
      x *= two54;
      hx = high(x);
      k = ((hx & 0x7ff00000) >> 20) - 54;
      if (n < -50000) return tiny * x;
    }
    if (k == 0x7ff) return x + x;
    k = k + n;
    if (k > 0x7fe) return huge * Math.copySign(huge, x);
    if (k > 0) return high(x, hx & 0x800fffff | k << 20);
    if (k <= -54) return n > 50000 ? huge * Math.copySign(huge, x) : tiny * Math.copySign(tiny, x);
    k += 54;
    x = high(x, hx & 0x800fffff | k << 20);
    return x * 5.55111512312578270212e-17;
  }

  // ---------------------------------------------------------------- e_pow.c

  private static final double L1 = 5.99999999999994648725e-01, L2 = 4.28571428578550184252e-01, L3 = 3.33333329818377432918e-01, L4 = 2.72728123808534006489e-01,
      L5 = 2.30660745775561754067e-01, L6 = 2.06975017800338417784e-01, lg2 = 6.93147180559945286227e-01, lg2_h = 6.93147182464599609375e-01, lg2_l = -1.90465429995776804525e-09,
      ovt = 8.0085662595372944372e-0017, cp = 9.61796693925975554329e-01, cp_h = 9.61796700954437255859e-01, cp_l = -7.02846165095275826516e-09,
      ivln2 = 1.44269504088896338700e+00, ivln2_h = 1.44269502162933349609e+00, ivln2_l = 1.92596299112661746887e-08;

  public static double pow(double x, double y) {
    double z, ax, z_h, z_l, p_h, p_l, y1, t1, t2, r, s, t, u, v, w;
    int i, j, k, n, yisint = 0, hx = high(x), lx = low(x), hy = high(y), ly = low(y), ix = hx & 0x7fffffff, iy = hy & 0x7fffffff;
    if ((iy | ly) == 0) return one;
    if (ix > 0x7ff00000 || ix == 0x7ff00000 && lx != 0 || iy > 0x7ff00000 || iy == 0x7ff00000 && ly != 0) return x + y;
    if (hx < 0) {
      if (iy >= 0x43400000) yisint = 2;
      else if (iy >= 0x3ff00000) {
        k = (iy >> 20) - 0x3ff;
        if (k > 20) {
          j = ly >>> 52 - k;
          if (j << 52 - k == ly) yisint = 2 - (j & 1);
        } else if (ly == 0) {
          j = iy >> 20 - k;
          if (j << 20 - k == iy) yisint = 2 - (j & 1);
        }
      }
    }
    if (ly == 0) {
      if (iy == 0x7ff00000) {
        if ((ix - 0x3ff00000 | lx) == 0) return y - y;
        if (ix >= 0x3ff00000) return hy >= 0 ? y : 0.0;
        return hy < 0 ? -y : 0.0;
      }
      if (iy == 0x3ff00000) return hy < 0 ? one / x : x;
      if (hy == 0x40000000) return x * x;
      if (hy == 0x3fe00000 && hx >= 0) return Math.sqrt(x);
    }
    ax = Math.abs(x);
    if (lx == 0 && (ix == 0x7ff00000 || ix == 0 || ix == 0x3ff00000)) {
      z = ax;
      if (hy < 0) z = one / z;
      if (hx < 0) {
        if ((ix - 0x3ff00000 | yisint) == 0) z = (z - z) / (z - z);
        else if (yisint == 1) z = -z;
      }
      return z;
    }
    n = (hx >> 31) + 1;
    if ((n | yisint) == 0) return Double.NaN;
    s = one;
    if ((n | yisint - 1) == 0) s = -one;
    if (iy > 0x41e00000) {
      if (iy > 0x43f00000) {
        if (ix <= 0x3fefffff) return hy < 0 ? huge * huge : tiny * tiny;
        if (ix >= 0x3ff00000) return hy > 0 ? huge * huge : tiny * tiny;
      }
      if (ix < 0x3fefffff) return hy < 0 ? s * huge * huge : s * tiny * tiny;
      if (ix > 0x3ff00000) return hy > 0 ? s * huge * huge : s * tiny * tiny;
      t = ax - one;
      w = t * t * (0.5 - t * (0.3333333333333333333333 - t * 0.25));
      u = ivln2_h * t;
      v = t * ivln2_l - w * ivln2;
      t1 = low(u + v, 0);
      t2 = v - (t1 - u);
    } else {
      double ss, s2, s_h, s_l, t_h, t_l;
      n = 0;
      if (ix < 0x00100000) { ax *= 9007199254740992.0; n -= 53; ix = high(ax); }
      n += (ix >> 20) - 0x3ff;
      j = ix & 0x000fffff;
      ix = j | 0x3ff00000;
      if (j <= 0x3988E) k = 0;
      else if (j < 0xBB67A) k = 1;
      else { k = 0; n += 1; ix -= 0x00100000; }
      ax = high(ax, ix);
      double bp = k == 0 ? 1.0 : 1.5, dp_h = k == 0 ? 0.0 : 5.84962487220764160156e-01, dp_l = k == 0 ? 0.0 : 1.35003920212974897128e-08;
      u = ax - bp;
      v = one / (ax + bp);
      ss = u * v;
      s_h = low(ss, 0);
      t_h = high(0.0, (ix >> 1 | 0x20000000) + 0x00080000 + (k << 18));
      t_l = ax - (t_h - bp);
      s_l = v * (u - s_h * t_h - s_h * t_l);
      s2 = ss * ss;
      r = s2 * s2 * (L1 + s2 * (L2 + s2 * (L3 + s2 * (L4 + s2 * (L5 + s2 * L6)))));
      r += s_l * (s_h + ss);
      s2 = s_h * s_h;
      t_h = low(3.0 + s2 + r, 0);
      t_l = r - (t_h - 3.0 - s2);
      u = s_h * t_h;
      v = s_l * t_h + t_l * ss;
      p_h = low(u + v, 0);
      p_l = v - (p_h - u);
      z_h = cp_h * p_h;
      z_l = cp_l * p_h + p_l * cp + dp_l;
      t = n;
      t1 = low(z_h + z_l + dp_h + t, 0);
      t2 = z_l - (t1 - t - dp_h - z_h);
    }
    y1 = low(y, 0);
    p_l = (y - y1) * t1 + y * t2;
    p_h = y1 * t1;
    z = p_l + p_h;
    j = high(z);
    i = low(z);
    if (j >= 0x40900000) {
      if ((j - 0x40900000 | i) != 0) return s * huge * huge;
      if (p_l + ovt > z - p_h) return s * huge * huge;
    } else if ((j & 0x7fffffff) >= 0x4090cc00) {
      if ((j - 0xc090cc00 | i) != 0) return s * tiny * tiny;
      if (p_l <= z - p_h) return s * tiny * tiny;
    }
    i = j & 0x7fffffff;
    k = (i >> 20) - 0x3ff;
    n = 0;
    if (i > 0x3fe00000) {
      n = j + (0x00100000 >> k + 1);
      k = ((n & 0x7fffffff) >> 20) - 0x3ff;
      t = high(0.0, n & ~(0x000fffff >> k));
      n = (n & 0x000fffff | 0x00100000) >> 20 - k;
      if (j < 0) n = -n;
      p_h -= t;
    }
    t = low(p_l + p_h, 0);
    u = t * lg2_h;
    v = (p_l - (t - p_h)) * lg2 + t * lg2_l;
    z = u + v;
    w = v - (z - u);
    t = z * z;
    t1 = z - t * (P1 + t * (P2 + t * (P3 + t * (P4 + t * P5))));
    r = z * t1 / (t1 - two) - (w + z * w);
    z = one - (r - z);
    j = high(z);
    j += n << 20;
    if (j >> 20 <= 0) z = scalbn(z, n);
    else z = high(z, high(z) + (n << 20));
    return s * z;
  }

  // ---------------------------------------------------------------- e_hypot.c

  public static double hypot(double x, double y) {
    double a = x, b = y, t1, t2, y1, y2, w;
    int j, k = 0, ha = high(x) & 0x7fffffff, hb = high(y) & 0x7fffffff;
    if (hb > ha) { a = y; b = x; j = ha; ha = hb; hb = j; } else { a = x; b = y; }
    a = high(a, ha);
    b = high(b, hb);
    if (ha - hb > 0x3c00000) return a + b;
    if (ha > 0x5f300000) {
      if (ha >= 0x7ff00000) {
        w = a + b;
        if ((ha & 0xfffff | low(a)) == 0) w = a;
        if ((hb ^ 0x7ff00000 | low(b)) == 0) w = b;
        return w;
      }
      ha -= 0x25800000; hb -= 0x25800000; k += 600;
      a = high(a, ha);
      b = high(b, hb);
    }
    if (hb < 0x20b00000) {
      if (hb <= 0x000fffff) {
        if ((hb | low(b)) == 0) return a;
        t1 = high(0.0, 0x7fd00000);
        b *= t1;
        a *= t1;
        k -= 1022;
      } else {
        ha += 0x25800000;
        hb += 0x25800000;
        k -= 600;
        a = high(a, ha);
        b = high(b, hb);
      }
    }
    w = a - b;
    if (w > b) {
      t1 = high(0.0, ha);
      t2 = a - t1;
      w = Math.sqrt(t1 * t1 - (b * -b - t2 * (a + t1)));
    } else {
      a = a + a;
      y1 = high(0.0, hb);
      y2 = b - y1;
      t1 = high(0.0, ha + 0x00100000);
      t2 = a - t1;
      w = Math.sqrt(t1 * y1 - (w * -w - (t1 * y2 + t2 * b)));
    }
    return k != 0 ? high(1.0, high(1.0) + (k << 20)) * w : w;
  }

  // ---------------------------------------------------------------- s_cbrt.c

  public static double cbrt(double x) {
    int hx = high(x), sign = hx & 0x80000000;
    double r, s, t = 0.0, w;
    hx ^= sign;
    if (hx >= 0x7ff00000) return x + x;
    if ((hx | low(x)) == 0) return x;
    x = high(x, hx);
    if (hx < 0x00100000) {
      t = high(t, 0x43500000);
      t *= x; t = high(t, high(t) / 3 + 696219795);
    } else t = high(t, hx / 3 + 715094163);
    r = t * t / x;
    s = 5.42857142857142815906e-01 + r * t;
    t *= 3.57142857142857150787e-01 + 1.60714285714285720630e+00 / (s + 1.41428571428571436819e+00 + -7.05306122448979611050e-01 / s);
    t = low(t, 0); t = high(t, high(t) + 0x00000001);
    s = t * t;
    r = x / s;
    w = t + t;
    r = (r - t) / (w + r);
    t = t + t * r;
    return high(t, high(t) | sign);
  }

  // ---------------------------------------------------------------- e_sinh.c, e_cosh.c, s_tanh.c

  public static double sinh(double x) {
    double t, w, h = 0.5;
    int jx = high(x), ix = jx & 0x7fffffff;
    if (ix >= 0x7ff00000) return x + x;
    if (jx < 0) h = -h;
    if (ix < 0x40360000) {
      if (ix < 0x3e300000 && 1.0e307 + x > one) return x;
      t = expm1(Math.abs(x));
      if (ix < 0x3ff00000) return h * (2.0 * t - t * t / (t + one));
      return h * (t + t / (t + one));
    }
    if (ix < 0x40862E42) return h * exp(Math.abs(x));
    if (ix < 0x408633CE || ix == 0x408633ce && Integer.compareUnsigned(low(x), 0x8fb9f87d) <= 0) {
      w = exp(0.5 * Math.abs(x));
      t = h * w;
      return t * w;
    }
    return x * 1.0e307;
  }
  public static double cosh(double x) {
    double t, w;
    int ix = high(x) & 0x7fffffff;
    if (ix >= 0x7ff00000) return x * x;
    if (ix < 0x3fd62e43) {
      t = expm1(Math.abs(x));
      w = one + t;
      if (ix < 0x3c800000) return w;
      return one + t * t / (w + w);
    }
    if (ix < 0x40360000) {
      t = exp(Math.abs(x));
      return half * t + half / t;
    }
    if (ix < 0x40862E42) return half * exp(Math.abs(x));
    if (ix < 0x408633CE || ix == 0x408633ce && Integer.compareUnsigned(low(x), 0x8fb9f87d) <= 0) {
      w = exp(half * Math.abs(x));
      t = half * w;
      return t * w;
    }
    return huge * huge;
  }
  public static double tanh(double x) {
    double t, z;
    int jx = high(x), ix = jx & 0x7fffffff;
    if (ix >= 0x7ff00000) return jx >= 0 ? one / x + one : one / x - one;
    if (ix < 0x40360000) {
      if (ix < 0x3c800000) return x * (one + x);
      if (ix >= 0x3ff00000) {
        t = expm1(two * Math.abs(x));
        z = one - two / (t + two);
      } else {
        t = expm1(-two * Math.abs(x));
        z = -t / (t + two);
      }
    } else z = one - tiny;
    return jx >= 0 ? z : -z;
  }

  // ---------------------------------------------------------------- s_atan.c, e_atan2.c

  private static final double[] atanhi = {4.63647609000806093515e-01, 7.85398163397448278999e-01, 9.82793723247329054082e-01, 1.57079632679489655800e+00},
      atanlo = {2.26987774529616870924e-17, 3.06161699786838301793e-17, 1.39033110312309984516e-17, 6.12323399573676603587e-17},
      aT = {3.33333333333329318027e-01, -1.99999999998764832476e-01, 1.42857142725034663711e-01, -1.11111104054623557880e-01, 9.09088713343650656196e-02, -7.69187620504482999495e-02,
          6.66107313738753120669e-02, -5.83357013379057348645e-02, 4.97687799461593236017e-02, -3.65315727442169155270e-02, 1.62858201153657823623e-02};

  public static double atan(double x) {
    double w, s1, s2, z;
    int id, hx = high(x), ix = hx & 0x7fffffff;
    if (ix >= 0x44100000) {
      if (ix > 0x7ff00000 || ix == 0x7ff00000 && low(x) != 0) return x + x;
      return hx > 0 ? atanhi[3] + atanlo[3] : -atanhi[3] - atanlo[3];
    }
    if (ix < 0x3fdc0000) {
      if (ix < 0x3e200000 && huge + x > one) return x;
      id = -1;
    } else {
      x = Math.abs(x);
      if (ix < 0x3ff30000) {
        if (ix < 0x3fe60000) { id = 0; x = (2.0 * x - one) / (2.0 + x); }
        else { id = 1; x = (x - one) / (x + one); }
      } else {
        if (ix < 0x40038000) { id = 2; x = (x - 1.5) / (one + 1.5 * x); }
        else { id = 3; x = -1.0 / x; }
      }
    }
    z = x * x;
    w = z * z;
    s1 = z * (aT[0] + w * (aT[2] + w * (aT[4] + w * (aT[6] + w * (aT[8] + w * aT[10])))));
    s2 = w * (aT[1] + w * (aT[3] + w * (aT[5] + w * (aT[7] + w * aT[9]))));
    if (id < 0) return x - x * (s1 + s2);
    z = atanhi[id] - (x * (s1 + s2) - atanlo[id] - x);
    return hx < 0 ? -z : z;
  }

  private static final double pi_o_4 = 7.8539816339744827900E-01, pi_o_2 = 1.5707963267948965580E+00, pi = 3.1415926535897931160E+00, pi_lo = 1.2246467991473531772E-16;

  public static double atan2(double y, double x) {
    double z;
    int k, m, hx = high(x), ix = hx & 0x7fffffff, lx = low(x), hy = high(y), iy = hy & 0x7fffffff, ly = low(y);
    if (x != x || y != y) return x + y;
    if ((hx - 0x3ff00000 | lx) == 0) return atan(y);
    m = hy >> 31 & 1 | hx >> 30 & 2;
    if ((iy | ly) == 0) return m < 2 ? y : m == 2 ? pi + tiny : -pi - tiny;
    if ((ix | lx) == 0) return hy < 0 ? -pi_o_2 - tiny : pi_o_2 + tiny;
    if (ix == 0x7ff00000) {
      if (iy == 0x7ff00000) return m == 0 ? pi_o_4 + tiny : m == 1 ? -pi_o_4 - tiny : m == 2 ? 3.0 * pi_o_4 + tiny : -3.0 * pi_o_4 - tiny;
      return m == 0 ? 0.0 : m == 1 ? -0.0 : m == 2 ? pi + tiny : -pi - tiny;
    }
    if (iy == 0x7ff00000) return hy < 0 ? -pi_o_2 - tiny : pi_o_2 + tiny;
    k = iy - ix >> 20;
    if (k > 60) z = pi_o_2 + 0.5 * pi_lo;
    else if (hx < 0 && k < -60) z = 0.0;
    else z = atan(Math.abs(y / x));
    switch (m) {
      case 0: return z;
      case 1: return high(z, high(z) ^ 0x80000000);
      case 2: return pi - (z - pi_lo);
      default: return z - pi_lo - pi;
    }
  }

  // ---------------------------------------------------------------- e_asin.c, e_acos.c

  private static final double pio2_hi = 1.57079632679489655800e+00, pio2_lo = 6.12323399573676603587e-17, pio4_hi = 7.85398163397448278999e-01,
      pS0 = 1.66666666666666657415e-01, pS1 = -3.25565818622400915405e-01, pS2 = 2.01212532134862925881e-01, pS3 = -4.00555345006794114027e-02, pS4 = 7.91534994289814532176e-04, pS5 = 3.47933107596021167570e-05,
      qS1 = -2.40339491173441421878e+00, qS2 = 2.02094576023350569471e+00, qS3 = -6.88283971605453293030e-01, qS4 = 7.70381505559019352791e-02;

  public static double asin(double x) {
    double t = 0, w, p, q, c, r, s;
    int hx = high(x), ix = hx & 0x7fffffff;
    if (ix >= 0x3ff00000) {
      if ((ix - 0x3ff00000 | low(x)) == 0) return x * pio2_hi + x * pio2_lo;
      return Double.NaN;
    } else if (ix < 0x3fe00000) {
      if (ix < 0x3e400000) { if (huge + x > one) return x; }
      else t = x * x;
      p = t * (pS0 + t * (pS1 + t * (pS2 + t * (pS3 + t * (pS4 + t * pS5)))));
      q = one + t * (qS1 + t * (qS2 + t * (qS3 + t * qS4)));
      w = p / q;
      return x + x * w;
    }
    w = one - Math.abs(x);
    t = w * 0.5;
    p = t * (pS0 + t * (pS1 + t * (pS2 + t * (pS3 + t * (pS4 + t * pS5)))));
    q = one + t * (qS1 + t * (qS2 + t * (qS3 + t * qS4)));
    s = Math.sqrt(t);
    if (ix >= 0x3FEF3333) {
      w = p / q;
      t = pio2_hi - (2.0 * (s + s * w) - pio2_lo);
    } else {
      w = low(s, 0);
      c = (t - w * w) / (s + w);
      r = p / q;
      p = 2.0 * s * r - (pio2_lo - 2.0 * c);
      q = pio4_hi - 2.0 * w;
      t = pio4_hi - (p - q);
    }
    return hx > 0 ? t : -t;
  }
  public static double acos(double x) {
    double z, p, q, r, w, s, c, df;
    int hx = high(x), ix = hx & 0x7fffffff;
    if (ix >= 0x3ff00000) {
      if ((ix - 0x3ff00000 | low(x)) == 0) return hx > 0 ? 0.0 : 3.14159265358979311600e+00 + 2.0 * pio2_lo;
      return Double.NaN;
    }
    if (ix < 0x3fe00000) {
      if (ix <= 0x3c600000) return pio2_hi + pio2_lo;
      z = x * x;
      p = z * (pS0 + z * (pS1 + z * (pS2 + z * (pS3 + z * (pS4 + z * pS5)))));
      q = one + z * (qS1 + z * (qS2 + z * (qS3 + z * qS4)));
      r = p / q;
      return pio2_hi - (x - (pio2_lo - x * r));
    }
    z = (hx < 0 ? one + x : one - x) * 0.5;
    s = Math.sqrt(z);
    p = z * (pS0 + z * (pS1 + z * (pS2 + z * (pS3 + z * (pS4 + z * pS5)))));
    q = one + z * (qS1 + z * (qS2 + z * (qS3 + z * qS4)));
    r = p / q;
    if (hx < 0) {
      w = r * s - pio2_lo;
      return 3.14159265358979311600e+00 - 2.0 * (s + w);
    }
    df = low(s, 0);
    c = (z - df * df) / (s + df);
    w = r * s + c;
    return 2.0 * (df + w);
  }

  // ---------------------------------------------------------------- s_sin.c, s_cos.c, s_tan.c, k_sin.c, k_cos.c, k_tan.c

  public static double sin(double x) {
    int ix = high(x) & 0x7fffffff;
    if (ix <= 0x3fe921fb) return kSin(x, 0.0, 0);
    if (ix >= 0x7ff00000) return x - x;
    double[] y = new double[2];
    switch (remPio2(x, y) & 3) {
      case 0: return kSin(y[0], y[1], 1);
      case 1: return kCos(y[0], y[1]);
      case 2: return -kSin(y[0], y[1], 1);
      default: return -kCos(y[0], y[1]);
    }
  }
  public static double cos(double x) {
    int ix = high(x) & 0x7fffffff;
    if (ix <= 0x3fe921fb) return kCos(x, 0.0);
    if (ix >= 0x7ff00000) return x - x;
    double[] y = new double[2];
    switch (remPio2(x, y) & 3) {
      case 0: return kCos(y[0], y[1]);
      case 1: return -kSin(y[0], y[1], 1);
      case 2: return -kCos(y[0], y[1]);
      default: return kSin(y[0], y[1], 1);
    }
  }
  public static double tan(double x) {
    int ix = high(x) & 0x7fffffff;
    if (ix <= 0x3fe921fb) return kTan(x, 0.0, 1);
    if (ix >= 0x7ff00000) return x - x;
    double[] y = new double[2];
    int n = remPio2(x, y);
    return kTan(y[0], y[1], 1 - ((n & 1) << 1));
  }
  private static final double S1 = -1.66666666666666324348e-01, S2 = 8.33333333332248946124e-03, S3 = -1.98412698298579493134e-04, S4 = 2.75573137070700676789e-06, S5 = -2.50507602534068634195e-08, S6 = 1.58969099521155010221e-10;
  private static double kSin(double x, double y, int iy) {
    int ix = high(x) & 0x7fffffff;
    if (ix < 0x3e400000 && (int) x == 0) return x;
    double z = x * x, v = z * x, r = S2 + z * (S3 + z * (S4 + z * (S5 + z * S6)));
    return iy == 0 ? x + v * (S1 + z * r) : x - (z * (half * y - v * r) - y - v * S1);
  }
  private static final double C1 = 4.16666666666666019037e-02, C2 = -1.38888888888741095749e-03, C3 = 2.48015872894767294178e-05, C4 = -2.75573143513906633035e-07, C5 = 2.08757232129817482790e-09, C6 = -1.13596475577881948265e-11;
  private static double kCos(double x, double y) {
    int ix = high(x) & 0x7fffffff;
    if (ix < 0x3e400000 && (int) x == 0) return one;
    double z = x * x, r = z * (C1 + z * (C2 + z * (C3 + z * (C4 + z * (C5 + z * C6)))));
    if (ix < 0x3FD33333) return one - (0.5 * z - (z * r - x * y));
    double qx = ix > 0x3fe90000 ? 0.28125 : high(0.0, ix - 0x00200000);
    double hz = 0.5 * z - qx, a = one - qx;
    return a - (hz - (z * r - x * y));
  }
  private static final double[] T = {3.33333333333334091986e-01, 1.33333333333201242699e-01, 5.39682539762260521377e-02, 2.18694882948595424599e-02, 8.86323982359930005737e-03, 3.59207910759131235356e-03, 1.45620945432529025516e-03,
      5.88041240820264096874e-04, 2.46463134818469906812e-04, 7.81794442939557092300e-05, 7.14072491382608190305e-05, -1.85586374855275456654e-05, 2.59073051863633712884e-05};
  private static double kTan(double x, double y, int iy) {
    double z, r, v, w, s, a, t;
    int hx = high(x), ix = hx & 0x7fffffff;
    if (ix < 0x3e300000 && (int) x == 0) {
      if ((ix | low(x) | iy + 1) == 0) return one / Math.abs(x);
      if (iy == 1) return x;
      w = x + y;
      z = low(w, 0);
      v = y - (z - x);
      a = -one / w;
      t = low(a, 0);
      s = one + t * z;
      return t + a * (s + t * v);
    }
    if (ix >= 0x3FE59428) {
      if (hx < 0) { x = -x; y = -y; }
      z = 7.85398163397448278999e-01 - x;
      w = 3.06161699786838301793e-17 - y;
      x = z + w;
      y = 0.0;
    }
    z = x * x;
    w = z * z;
    r = T[1] + w * (T[3] + w * (T[5] + w * (T[7] + w * (T[9] + w * T[11]))));
    v = z * (T[2] + w * (T[4] + w * (T[6] + w * (T[8] + w * (T[10] + w * T[12])))));
    s = z * x;
    r = y + z * (s * (r + v) + y);
    r += T[0] * s;
    w = x + r;
    if (ix >= 0x3FE59428) {
      v = iy;
      return (double) (1 - (hx >> 30 & 2)) * (v - 2.0 * (x - (w * w / (w + v) - r)));
    }
    if (iy == 1) return w;
    z = low(w, 0);
    v = r - (z - x);
    a = -1.0 / w;
    t = low(a, 0);
    s = 1.0 + t * z;
    return t + a * (s + t * v);
  }

  // ---------------------------------------------------------------- e_rem_pio2.c, k_rem_pio2.c

  private static final int[] two_over_pi = {
    0xA2F983, 0x6E4E44, 0x1529FC, 0x2757D1, 0xF534DD, 0xC0DB62,
    0x95993C, 0x439041, 0xFE5163, 0xABDEBB, 0xC561B7, 0x246E3A,
    0x424DD2, 0xE00649, 0x2EEA09, 0xD1921C, 0xFE1DEB, 0x1CB129,
    0xA73EE8, 0x8235F5, 0x2EBB44, 0x84E99C, 0x7026B4, 0x5F7E41,
    0x3991D6, 0x398353, 0x39F49C, 0x845F8B, 0xBDF928, 0x3B1FF8,
    0x97FFDE, 0x05980F, 0xEF2F11, 0x8B5A0A, 0x6D1F6D, 0x367ECF,
    0x27CB09, 0xB74F46, 0x3F669E, 0x5FEA2D, 0x7527BA, 0xC7EBE5,
    0xF17B3D, 0x0739F7, 0x8A5292, 0xEA6BFB, 0x5FB11F, 0x8D5D08,
    0x560330, 0x46FC7B, 0x6BABF0, 0xCFBC20, 0x9AF436, 0x1DA9E3,
    0x91615E, 0xE61B08, 0x659985, 0x5F14A0, 0x68408D, 0xFFD880,
    0x4D7327, 0x310606, 0x1556CA, 0x73A8C9, 0x60E27B, 0xC08C6B,
  };
  private static final int[] npio2_hw = {0x3FF921FB, 0x400921FB, 0x4012D97C, 0x401921FB, 0x401F6A7A, 0x4022D97C, 0x4025FDBB, 0x402921FB, 0x402C463A, 0x402F6A7A, 0x4031475C, 0x4032D97C, 0x40346B9C, 0x4035FDBB, 0x40378FDB, 0x403921FB,
      0x403AB41B, 0x403C463A, 0x403DD85A, 0x403F6A7A, 0x40407E4C, 0x4041475C, 0x4042106C, 0x4042D97C, 0x4043A28C, 0x40446B9C, 0x404534AC, 0x4045FDBB, 0x4046C6CB, 0x40478FDB, 0x404858EB, 0x404921FB};
  private static final double invpio2 = 6.36619772367581382433e-01, pio2_1 = 1.57079632673412561417e+00, pio2_1t = 6.07710050650619224932e-11, pio2_2 = 6.07710050630396597660e-11, pio2_2t = 2.02226624879595063154e-21,
      pio2_3 = 2.02226624871116645580e-21, pio2_3t = 8.47842766036889956997e-32;

  /** x minus the nearest multiple of pi/2, in two parts, and which multiple that is. */
  private static int remPio2(double x, double[] y) {
    double z, w, t, r, fn;
    int e0, i, j, nx, n, hx = high(x), ix = hx & 0x7fffffff;
    if (ix <= 0x3fe921fb) { y[0] = x; y[1] = 0; return 0; }
    if (ix < 0x4002d97c) {
      if (hx > 0) {
        z = x - pio2_1;
        if (ix != 0x3ff921fb) {
          y[0] = z - pio2_1t;
          y[1] = z - y[0] - pio2_1t;
        } else {
          z -= pio2_2;
          y[0] = z - pio2_2t;
          y[1] = z - y[0] - pio2_2t;
        }
        return 1;
      }
      z = x + pio2_1;
      if (ix != 0x3ff921fb) {
        y[0] = z + pio2_1t;
        y[1] = z - y[0] + pio2_1t;
      } else {
        z += pio2_2;
        y[0] = z + pio2_2t;
        y[1] = z - y[0] + pio2_2t;
      }
      return -1;
    }
    if (ix <= 0x413921fb) {
      t = Math.abs(x);
      n = (int) (t * invpio2 + half);
      fn = n;
      r = t - fn * pio2_1;
      w = fn * pio2_1t;
      if (n < 32 && ix != npio2_hw[n - 1]) y[0] = r - w;
      else {
        j = ix >> 20;
        y[0] = r - w;
        i = j - (high(y[0]) >> 20 & 0x7ff);
        if (i > 16) {
          t = r;
          w = fn * pio2_2;
          r = t - w;
          w = fn * pio2_2t - (t - r - w);
          y[0] = r - w;
          i = j - (high(y[0]) >> 20 & 0x7ff);
          if (i > 49) {
            t = r;
            w = fn * pio2_3;
            r = t - w;
            w = fn * pio2_3t - (t - r - w);
            y[0] = r - w;
          }
        }
      }
      y[1] = r - y[0] - w;
      if (hx < 0) { y[0] = -y[0]; y[1] = -y[1]; return -n; }
      return n;
    }
    if (ix >= 0x7ff00000) { y[0] = y[1] = x - x; return 0; }
    e0 = (ix >> 20) - 1046;
    z = high(low(0.0, low(x)), ix - (e0 << 20));
    double[] tx = new double[3];
    for (i = 0; i < 2; i++) {
      tx[i] = (int) z;
      z = (z - tx[i]) * two24;
    }
    tx[2] = z;
    nx = 3;
    while (tx[nx - 1] == 0.0) nx--;
    n = kRemPio2(tx, y, e0, nx);
    if (hx < 0) { y[0] = -y[0]; y[1] = -y[1]; return -n; }
    return n;
  }

  private static final double[] PIo2 = {1.57079625129699707031e+00, 7.54978941586159635335e-08, 5.39030252995776476554e-15, 3.28200341580791294123e-22, 1.27065575308067607349e-29, 1.22933308981111328932e-36, 2.73370053816464559624e-44, 2.16741683877804819444e-51};

  /** The original also has other precisions; here it is always the third one, 53 bits, in two parts. */
  private static int kRemPio2(double[] x, double[] y, int e0, int nx) {
    int jz, jx, jv, jp, jk = 4, carry, n, i, j, k, m, q0, ih;
    double z, fw;
    int[] iq = new int[20];
    double[] f = new double[20], fq = new double[20], q = new double[20];
    jp = jk;
    jx = nx - 1;
    jv = (e0 - 3) / 24; if (jv < 0) jv = 0;
    q0 = e0 - 24 * (jv + 1);
    j = jv - jx; m = jx + jk;
    for (i = 0; i <= m; i++, j++) f[i] = j < 0 ? 0.0 : (double) two_over_pi[j];
    for (i = 0; i <= jk; i++) {
      for (j = 0, fw = 0.0; j <= jx; j++) fw += x[j] * f[jx + i - j];
      q[i] = fw;
    }
    jz = jk;
    while (true) {
      for (i = 0, j = jz, z = q[jz]; j > 0; i++, j--) {
        fw = (int) (twon24 * z);
        iq[i] = (int) (z - two24 * fw);
        z = q[j - 1] + fw;
      }
      z = scalbn(z, q0);
      z -= 8.0 * Math.floor(z * 0.125);
      n = (int) z;
      z -= n;
      ih = 0;
      if (q0 > 0) {
        i = iq[jz - 1] >> 24 - q0; n += i;
        iq[jz - 1] -= i << 24 - q0;
        ih = iq[jz - 1] >> 23 - q0;
      }
      else if (q0 == 0) ih = iq[jz - 1] >> 23;
      else if (z >= 0.5) ih = 2;
      if (ih > 0) {
        n += 1; carry = 0;
        for (i = 0; i < jz; i++) {
          j = iq[i];
          if (carry == 0) {
            if (j != 0) { carry = 1; iq[i] = 0x1000000 - j; }
          } else iq[i] = 0xffffff - j;
        }
        if (q0 > 0) {
          switch (q0) {
            case 1: iq[jz - 1] &= 0x7fffff; break;
            case 2: iq[jz - 1] &= 0x3fffff; break;
          }
        }
        if (ih == 2) {
          z = one - z;
          if (carry != 0) z -= scalbn(one, q0);
        }
      }
      if (z != 0.0) break;
      j = 0;
      for (i = jz - 1; i >= jk; i--) j |= iq[i];
      if (j != 0) break;
      for (k = 1; iq[jk - k] == 0; k++) { }
      for (i = jz + 1; i <= jz + k; i++) {
        f[jx + i] = two_over_pi[jv + i];
        for (j = 0, fw = 0.0; j <= jx; j++) fw += x[j] * f[jx + i - j];
        q[i] = fw;
      }
      jz += k;
    }
    if (z == 0.0) {
      jz -= 1; q0 -= 24;
      while (iq[jz] == 0) { jz--; q0 -= 24; }
    } else {
      z = scalbn(z, -q0);
      if (z >= two24) {
        fw = (int) (twon24 * z);
        iq[jz] = (int) (z - two24 * fw);
        jz += 1; q0 += 24;
        iq[jz] = (int) fw;
      } else iq[jz] = (int) z;
    }
    fw = scalbn(one, q0);
    for (i = jz; i >= 0; i--) { q[i] = fw * iq[i]; fw *= twon24; }
    for (i = jz; i >= 0; i--) {
      for (fw = 0.0, k = 0; k <= jp && k <= jz - i; k++) fw += PIo2[k] * q[i + k];
      fq[jz - i] = fw;
    }
    fw = 0.0;
    for (i = jz; i >= 0; i--) fw += fq[i];
    y[0] = ih == 0 ? fw : -fw;
    fw = fq[0] - fw;
    for (i = 1; i <= jz; i++) fw += fq[i];
    y[1] = ih == 0 ? fw : -fw;
    return n & 7;
  }

  // ---------------------------------------------------------------- exact in every Java

  public static double IEEEremainder(double x, double p) { return Math.IEEEremainder(x, p); }
  public static double sqrt(double v) { return Math.sqrt(v); }
  public static double floor(double v) { return Math.floor(v); }
  public static double ceil(double v) { return Math.ceil(v); }
  public static double rint(double v) { return Math.rint(v); }
  public static long round(double v) { return Math.round(v); }
  public static int round(float v) { return Math.round(v); }
  public static double random() { return Math.random(); }
  public static double toRadians(double v) { return Math.toRadians(v); }
  public static double toDegrees(double v) { return Math.toDegrees(v); }
  public static double fma(double a, double b, double c) { return Math.fma(a, b, c); }
  public static float fma(float a, float b, float c) { return Math.fma(a, b, c); }
  /** Unlike the one in {@link Math}, this takes every NaN as positive. */
  public static double copySign(double v, double sign) { return Math.copySign(v, sign != sign ? 1.0 : sign); }
  public static float copySign(float v, float sign) { return Math.copySign(v, sign != sign ? 1f : sign); }
  public static double signum(double v) { return Math.signum(v); }
  public static float signum(float v) { return Math.signum(v); }
  public static double ulp(double v) { return Math.ulp(v); }
  public static float ulp(float v) { return Math.ulp(v); }
  public static int getExponent(double v) { return Math.getExponent(v); }
  public static int getExponent(float v) { return Math.getExponent(v); }
  public static double scalb(double v, int n) { return Math.scalb(v, n); }
  public static float scalb(float v, int n) { return Math.scalb(v, n); }
  public static double nextUp(double v) { return Math.nextUp(v); }
  public static float nextUp(float v) { return Math.nextUp(v); }
  public static double nextDown(double v) { return Math.nextDown(v); }
  public static float nextDown(float v) { return Math.nextDown(v); }
  public static double nextAfter(double v, double to) { return Math.nextAfter(v, to); }
  public static float nextAfter(float v, double to) { return Math.nextAfter(v, to); }

  public static int abs(int v) { return Math.abs(v); }
  public static long abs(long v) { return Math.abs(v); }
  public static float abs(float v) { return Math.abs(v); }
  public static double abs(double v) { return Math.abs(v); }
  public static int max(int a, int b) { return Math.max(a, b); }
  public static long max(long a, long b) { return Math.max(a, b); }
  public static float max(float a, float b) { return Math.max(a, b); }
  public static double max(double a, double b) { return Math.max(a, b); }
  public static int min(int a, int b) { return Math.min(a, b); }
  public static long min(long a, long b) { return Math.min(a, b); }
  public static float min(float a, float b) { return Math.min(a, b); }
  public static double min(double a, double b) { return Math.min(a, b); }
  public static int clamp(long v, int min, int max) { return Math.clamp(v, min, max); }
  public static long clamp(long v, long min, long max) { return Math.clamp(v, min, max); }
  public static double clamp(double v, double min, double max) { return Math.clamp(v, min, max); }
  public static float clamp(float v, float min, float max) { return Math.clamp(v, min, max); }

  public static int absExact(int v) { return Math.absExact(v); }
  public static long absExact(long v) { return Math.absExact(v); }
  public static int addExact(int a, int b) { return Math.addExact(a, b); }
  public static long addExact(long a, long b) { return Math.addExact(a, b); }
  public static int subtractExact(int a, int b) { return Math.subtractExact(a, b); }
  public static long subtractExact(long a, long b) { return Math.subtractExact(a, b); }
  public static int multiplyExact(int a, int b) { return Math.multiplyExact(a, b); }
  public static long multiplyExact(long a, int b) { return Math.multiplyExact(a, b); }
  public static long multiplyExact(long a, long b) { return Math.multiplyExact(a, b); }
  public static int divideExact(int a, int b) { return Math.divideExact(a, b); }
  public static long divideExact(long a, long b) { return Math.divideExact(a, b); }
  public static int floorDivExact(int a, int b) { return Math.floorDivExact(a, b); }
  public static long floorDivExact(long a, long b) { return Math.floorDivExact(a, b); }
  public static int ceilDivExact(int a, int b) { return Math.ceilDivExact(a, b); }
  public static long ceilDivExact(long a, long b) { return Math.ceilDivExact(a, b); }
  public static int incrementExact(int v) { return Math.incrementExact(v); }
  public static long incrementExact(long v) { return Math.incrementExact(v); }
  public static int decrementExact(int v) { return Math.decrementExact(v); }
  public static long decrementExact(long v) { return Math.decrementExact(v); }
  public static int negateExact(int v) { return Math.negateExact(v); }
  public static long negateExact(long v) { return Math.negateExact(v); }
  public static int toIntExact(long v) { return Math.toIntExact(v); }
  public static long multiplyFull(int a, int b) { return Math.multiplyFull(a, b); }
  public static long multiplyHigh(long a, long b) { return Math.multiplyHigh(a, b); }
  public static long unsignedMultiplyHigh(long a, long b) { return Math.unsignedMultiplyHigh(a, b); }
  public static int floorDiv(int a, int b) { return Math.floorDiv(a, b); }
  public static long floorDiv(long a, int b) { return Math.floorDiv(a, b); }
  public static long floorDiv(long a, long b) { return Math.floorDiv(a, b); }
  public static int floorMod(int a, int b) { return Math.floorMod(a, b); }
  public static int floorMod(long a, int b) { return Math.floorMod(a, b); }
  public static long floorMod(long a, long b) { return Math.floorMod(a, b); }
  public static int ceilDiv(int a, int b) { return Math.ceilDiv(a, b); }
  public static long ceilDiv(long a, int b) { return Math.ceilDiv(a, b); }
  public static long ceilDiv(long a, long b) { return Math.ceilDiv(a, b); }
  public static int ceilMod(int a, int b) { return Math.ceilMod(a, b); }
  public static int ceilMod(long a, int b) { return Math.ceilMod(a, b); }
  public static long ceilMod(long a, long b) { return Math.ceilMod(a, b); }
}
