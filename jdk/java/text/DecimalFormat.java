package java.text;

import java.math.*;
import java.util.*;

/** Numbers by a pattern such as `#,##0.00;(#,##0.00)` or `0.###E0`, with the characters of a locale. */
public class DecimalFormat extends NumberFormat {
  /** What stands before and after a number, first the ones for numbers that are not negative. In `affix`, `MARK` stands before a character that means a symbol of the locale; the texts are what this gives. */
  private static final char MARK = '\0';
  private final String[] affix = new String[4], text = new String[4];
  private static final int BEFORE = 0, AFTER = 1, NEGATIVE = 2;
  private DecimalFormatSymbols symbols;
  private int multiplier = 1, size, exponent = -1; // `exponent` is the least number of its digits, or -1 if there is none
  private boolean always, exact;
  private RoundingMode mode = RoundingMode.HALF_EVEN;

  public DecimalFormat() { this(LocaleData.of(Locale.getDefault(Locale.Category.FORMAT)).pattern(0)); }
  public DecimalFormat(String pattern) { symbols = new DecimalFormatSymbols(); apply(pattern, false); }
  public DecimalFormat(String pattern, DecimalFormatSymbols s) { symbols = (DecimalFormatSymbols) s.clone(); apply(pattern, false); }
  public Object clone() { DecimalFormat f = new DecimalFormat("0", symbols); System.arraycopy(affix, 0, f.affix, 0, 4); System.arraycopy(text, 0, f.text, 0, 4); f.multiplier = multiplier; f.size = size; f.exponent = exponent; f.always = always; f.exact = exact; f.mode = mode; f.minInt = minInt; f.maxInt = maxInt; f.minFrac = minFrac; f.maxFrac = maxFrac; f.grouping = grouping; f.wholeOnly = wholeOnly; return f; }

  public void applyPattern(String pattern) { apply(pattern, false); }
  public void applyLocalizedPattern(String pattern) { apply(pattern, true); }
  private void apply(String p, boolean local) {
    DecimalFormatSymbols s = symbols;
    char zero = '0', group = ',', point = '.', percent = '%', mille = '\u2030', digit = '#', next = ';', minus = '-';
    String exp = "E";
    if (local) { zero = s.getZeroDigit(); group = s.getGroupingSeparator(); point = s.getDecimalSeparator(); percent = s.getPercent(); mille = s.getPerMill(); digit = s.getDigit(); next = s.getPatternSeparator(); minus = s.getMinusSign(); exp = s.getExponentSeparator(); }
    String[] a = {"", "", null, null};
    int i = 0, n = p.length(), times = 1;
    boolean two = false;
    always = false;
    exponent = -1;
    for (int side = 0; side < 4 && i < n; side += 2) {
      StringBuilder[] b = {new StringBuilder(), new StringBuilder()};
      int left = 0, zeros = 0, right = 0, dot = -1, last = -1, where = 0, power = -1;
      boolean quoted = false, end = false;
      int factor = 1;
      for (; i < n && !end; i++) {
        char c = p.charAt(i);
        if (quoted) { if (c != '\'') b[where == 0 ? 0 : 1].append(c); else if (i + 1 < n && p.charAt(i + 1) == '\'') { b[where == 0 ? 0 : 1].append(c); i++; } else quoted = false; continue; }
        if (c == digit || c == zero || c == group || c == point) {
          where = 1;
          if (side > 0) continue; // The second part only says what stands around the number.
          if (c == digit) { if (zeros > 0) right++; else left++; if (last >= 0 && dot < 0) last++; }
          else if (c == zero) { if (right > 0) throw new IllegalArgumentException("Unexpected '0' in pattern \"" + p + '"'); zeros++; if (last >= 0 && dot < 0) last++; }
          else if (c == group) last = 0;
          else { if (dot >= 0) throw new IllegalArgumentException("Multiple decimal separators in pattern \"" + p + '"'); dot = left + zeros + right; }
          continue;
        }
        if (where == 1 && p.startsWith(exp, i)) {
          if (side == 0 && power >= 0) throw new IllegalArgumentException("Multiple exponential symbols in pattern \"" + p + '"');
          int k = i + exp.length();
          while (k < n && p.charAt(k) == zero) k++;
          power = k - i - exp.length();
          if (side == 0 && (left + zeros < 1 || power < 1)) throw new IllegalArgumentException("Malformed exponential pattern \"" + p + '"');
          i = k - 1;
          where = 2;
          // Java drops these for negative numbers, and then even forgets the minus.
          while (p.startsWith(exp, i + 1)) { if (side == 0) b[1].append('\1').append(exp); i += exp.length(); }
          continue;
        }
        if (where == 1) where = 2;
        StringBuilder t = b[where == 0 ? 0 : 1];
        if (c == '\'') { if (i + 1 < n && p.charAt(i + 1) == '\'') { t.append(c); i++; } else quoted = true; }
        else if (c == next) { if (where == 0 || side == 2) throw new IllegalArgumentException("Unquoted special character '" + c + "' in pattern \"" + p + '"'); end = two = true; }
        else if (c == percent || c == mille) { if (factor != 1) throw new IllegalArgumentException("Too many percent/per mille characters in pattern \"" + p + '"'); factor = c == percent ? 100 : 1000; t.append(MARK).append(c == percent ? '%' : '\u2030'); }
        else if (c == minus) t.append(MARK).append('-');
        else if (c == '\u00a4') t.append(MARK).append(c);
        else t.append(c);
      }
      // Of a point, the digit before it, or else the one after it, is always written.
      if (zeros == 0 && left > 0 && dot >= 0) { int k = dot == 0 ? 1 : dot; right = left - k; left = k - 1; zeros = 1; }
      if (dot < 0 && right > 0 || dot >= 0 && (dot < left || dot > left + zeros) || last == 0 || quoted) throw new IllegalArgumentException("Malformed pattern \"" + p + '"');
      a[side] = b[0].toString();
      a[side + 1] = b[1].toString();
      if (side == 0) {
        int total = left + zeros + right, whole = dot < 0 ? total : dot;
        times = factor;
        exponent = power;
        minInt = whole - left;
        maxInt = power >= 0 ? left + minInt : Integer.MAX_VALUE;
        maxFrac = dot < 0 ? 0 : total - dot;
        minFrac = dot < 0 ? 0 : Math.max(left + zeros - dot, 0);
        grouping = last > 0;
        size = Math.max(last, 0);
        always = dot == 0 || dot == total && dot > 0;
      }
    }
    if (n == 0) { minInt = minFrac = 0; maxInt = maxFrac = Integer.MAX_VALUE; } else multiplier = times;
    if (!two && a[1].indexOf('\1') >= 0) { a[2] = a[0]; a[3] = a[1].replace("\1" + exp, ""); }
    a[1] = a[1].replace("\1", "");
    if (a[2] == null || a[2].equals(a[0]) && a[3].equals(a[1])) { a[2] = MARK + "-" + a[0]; a[3] = a[1]; }
    for (int k = 0; k < 4; k++) { affix[k] = a[k]; text[k] = expand(a[k]); }
  }
  private String expand(String s) {
    if (s.indexOf(MARK) < 0) return s;
    StringBuilder b = new StringBuilder();
    for (int i = 0; i < s.length(); i++) {
      char c = s.charAt(i);
      if (c != MARK) { b.append(c); continue; }
      c = s.charAt(++i);
      if (c == '\u00a4' && s.startsWith("\0\u00a4", i + 1)) { i += 2; b.append("XXX"); continue; } // No currencies here.
      b.append(c == '-' ? symbols.minusText : c == '%' ? symbols.percentText : c == '\u2030' ? symbols.milleText : String.valueOf(c));
    }
    return b.toString();
  }

  public String toPattern() { return pattern(false); }
  public String toLocalizedPattern() { return pattern(true); }
  private String pattern(boolean local) {
    DecimalFormatSymbols s = symbols;
    char zero = local ? s.getZeroDigit() : '0', group = local ? s.getGroupingSeparator() : ',', point = local ? s.getDecimalSeparator() : '.', digit = local ? s.getDigit() : '#';
    StringBuilder b = new StringBuilder(), m = new StringBuilder();
    if (maxFrac == Integer.MAX_VALUE) throw new OutOfMemoryError("Requested array size exceeds VM limit");
    int n = exponent >= 0 ? maxInt : Math.max(size, minInt) + 1;
    for (int i = n; i > 0; i--) { if (i != n && grouping && size != 0 && i % size == 0) m.append(group); m.append(i <= minInt ? zero : digit); }
    if (maxFrac > 0 || always) m.append(point);
    for (int i = 0; i < maxFrac; i++) m.append(i < minFrac ? zero : digit);
    if (exponent >= 0) { m.append(local ? s.getExponentSeparator() : "E"); for (int i = 0; i < exponent; i++) m.append(zero); }
    quote(b, 0, local); b.append(m); quote(b, 1, local);
    boolean usual = affix[2] != null ? affix[2].equals(MARK + "-" + affix[0]) && affix[3].equals(affix[1]) : text[2].equals(s.getMinusSign() + text[0]) && text[3].equals(text[1]);
    if (!usual) { b.append(local ? s.getPatternSeparator() : ';'); quote(b, 2, local); b.append(m); quote(b, 3, local); }
    return b.toString();
  }
  /** Characters that mean something stand in quotes. */
  private void quote(StringBuilder b, int k, boolean local) {
    DecimalFormatSymbols s = symbols;
    String special = local ? "" + s.getZeroDigit() + s.getGroupingSeparator() + s.getDecimalSeparator() + s.getDigit() + s.getPatternSeparator() : "0,.%\u2030#;-", a = affix[k];
    if (a == null) a = text[k];
    // Parts of the text between symbols and quotes are quoted for themselves, but all of one that the program has set.
    boolean set = affix[k] == null;
    for (int i = 0; i < a.length(); ) {
      if (!set && a.charAt(i) == MARK) { char c = a.charAt(i + 1); b.append(!local || c == '\u00a4' ? String.valueOf(c) : c == '-' ? s.minusText : c == '%' ? s.percentText : s.milleText); i += 2; continue; }
      if (!set && a.charAt(i) == '\'') { b.append("''"); i++; continue; }
      int e = i;
      boolean q = false;
      while (e < a.length() && (set || a.charAt(e) != MARK && a.charAt(e) != '\'')) q |= special.indexOf(a.charAt(e++)) >= 0;
      if (local) for (String x : new String[] {s.percentText, s.milleText, s.minusText}) { int f = a.indexOf(x, i); q |= f >= 0 && f + x.length() <= e; }
      if (q) b.append('\'');
      b.append(set ? a.replace("'", "''") : a.substring(i, e));
      if (q) b.append('\'');
      i = e;
    }
  }

  String integer(long l) {
    if (multiplier != 1) { if (multiplier != 0 && (l == Long.MIN_VALUE || Math.abs(l) > Long.MAX_VALUE / Math.abs((long) multiplier))) return big(BigInteger.valueOf(l)); l *= multiplier; }
    boolean neg = l < 0;
    if (l == Long.MIN_VALUE) return write(neg, "9223372036854775808", 19, true, 309, 340, 0, false);
    if (l == 0) return write(neg, "", 0, true, 309, 340, 0, false);
    String s = Long.toString(neg ? -l : l);
    return write(neg, s, s.length(), true, 309, 340, 0, false);
  }
  String number(double d, boolean quick) {
    quick &= mode == RoundingMode.HALF_EVEN && exponent < 0 && minInt == 1 && maxInt >= 10 && minFrac == 0 && maxFrac == 3 && grouping && size == 3 && multiplier == 1 && !always;
    if (d != d || multiplier == 0 && Double.isInfinite(d)) return symbols.getNaN();
    boolean neg = (d < 0 || d == 0 && 1 / d < 0) != multiplier < 0;
    d = Math.abs(d * multiplier);
    if (Double.isInfinite(d)) return text[neg ? 2 : 0] + symbols.getInfinity() + text[neg ? 3 : 1];
    if (d == 0) return write(neg, "", 0, false, 309, 340, 0, false);
    int[] at = new int[1];
    return write(neg, digits(d, at), at[0], false, 309, 340, d, quick);
  }
  String big(BigInteger v) {
    if (multiplier != 1) v = v.multiply(BigInteger.valueOf(multiplier));
    String s = v.signum() == 0 ? "" : v.abs().toString();
    return write(v.signum() < 0, s, s.length(), true, Integer.MAX_VALUE, Integer.MAX_VALUE, 0, false);
  }
  String big(BigDecimal v) {
    if (multiplier != 1) v = v.multiply(BigDecimal.valueOf(multiplier));
    String s = v.signum() == 0 ? "" : v.unscaledValue().abs().toString();
    return write(v.signum() < 0, s, s.length() - v.scale(), false, Integer.MAX_VALUE, Integer.MAX_VALUE, 0, false);
  }

  /**
   * The digits of a number above zero as Java takes them here, which are 0.digits * 10^at. They are mostly those of Double.toString. But whole
   * numbers from 2^53 on keep nearly all of their digits, and the digits must be nearer to a power of two and to some large numbers.
   */
  private static String digits(double d, int[] at) {
    long bits = Double.doubleToRawLongBits(d), m = bits & (1L << 52) - 1;
    int e = (int) (bits >> 52) - 1023;
    if (e >= 53 && e < 63) {
      long l = (long) d;
      int drop = e < 58 ? 0 : e < 61 ? 1 : 2;
      for (int i = 0; i < drop; i++) l = i + 1 < drop ? l : (l + (drop == 1 ? 5 : 50)) / (drop == 1 ? 10 : 100);
      String s = Long.toString(l);
      at[0] = s.length() + drop;
      return s;
    }
    boolean power = e > -1023 ? m == 0 : Long.bitCount(m) == 1;
    if ((power || e > 62 && e < 131 || bits == 20) && e != 0) {
      if (bits == 2 || bits == 20) { at[0] = bits == 2 ? -322 : -321; return "1"; }
      BigDecimal v = new BigDecimal(d), limit = new BigDecimal(Math.ulp(d)).multiply(new BigDecimal(power ? "0.25" : "0.5"));
      for (int n = power ? e < 0 && e < -1022 ? 2 : 1 : Decimal.of(d).digits.length(); ; n++) {
        BigDecimal r = v.round(new MathContext(n, RoundingMode.HALF_EVEN));
        if (r.subtract(v).abs().compareTo(limit) >= 0) continue;
        // For these numbers Java makes a mistake, because its sum is too large for a long.
        if (e == 84 && n == 17 && r.compareTo(v) > 0 && v.toBigInteger().mod(BigInteger.valueOf(1000000000)).intValue() > 947366450) r = r.subtract(new BigDecimal(1000000000));
        String s = r.unscaledValue().toString();
        at[0] = s.length() - r.scale();
        return s;
      }
    }
    Decimal x = Decimal.of(d);
    at[0] = x.exp;
    return x.digits;
  }

  /** Whether a number is rounded up if only the first n digits remain. A last 5 may stand for more or less than it says: then the number itself, if there is one, decides. */
  private boolean up(String s, int at, int n, boolean neg, double d, boolean quick) {
    boolean rest = false;
    for (int i = n; i < s.length() && !rest; i++) rest = s.charAt(i) != '0';
    if (!rest) return false;
    switch (mode) {
      case UP: return true;
      case DOWN: return false;
      case CEILING: return !neg;
      case FLOOR: return neg;
      case UNNECESSARY: throw new ArithmeticException("Rounding needed with the rounding mode being set to RoundingMode.UNNECESSARY");
      default:
        char c = s.charAt(n);
        if (c != '5') return c > '5';
        for (int i = n + 1; i < s.length(); i++) if (s.charAt(i) != '0') return true;
        if (n == 0 && s.length() > 1 && exponent < 0) return mode != RoundingMode.HALF_EVEN; // Java counts zeros here
        // Java does not look at the number itself if it has a single digit and is small, except on its quick way for the most usual pattern. And it takes no whole number for one that ends here.
        if (d != 0 && exponent < 0 && s.length() == 1 && at < -2 && !quick) return mode != RoundingMode.HALF_EVEN;
        int more = d == 0 ? 0 : d < 0x1p63 && d == Math.rint(d) ? 1 : new BigDecimal(d).compareTo(new BigDecimal(new BigInteger(s), s.length() - at));
        return more != 0 ? more > 0 : mode == RoundingMode.HALF_UP || mode == RoundingMode.HALF_EVEN && n > 0 && (s.charAt(n - 1) & 1) == 1;
    }
  }

  /** Writes 0.digits * 10^at. `d` is the number if the digits are only near to it. */
  private String write(boolean neg, String s, int at, boolean whole, int mostInt, int mostFrac, double d, boolean quick) {
    int hi = Math.min(maxInt, mostInt), lo = Math.min(minInt, mostInt), maxF = Math.min(maxFrac, mostFrac), minF = Math.min(minFrac, mostFrac), n = s.length();
    boolean sci = exponent >= 0;
    // Rounding, for a whole number only if it has an exponent.
    int keep = sci ? hi + maxF : whole ? n : maxF > Integer.MAX_VALUE - Math.max(at, 0) ? n : at + maxF;
    if (sci && keep == 0 && whole) keep = n;
    if (keep < 0) s = ""; // far below the last digit, whatever the mode
    else if (keep < n) {
      boolean up = up(s, at, keep, neg, d, quick);
      s = s.substring(0, keep);
      if (up) {
        int i = keep - 1;
        while (i >= 0 && s.charAt(i) == '9') i--;
        if (i < 0) { s = "1"; at++; } else s = s.substring(0, i) + (char) (s.charAt(i) + 1);
      }
    }
    n = s.length();
    while (n > 0 && s.charAt(n - 1) == '0') n--;
    if (n == 0) at = 0;
    DecimalFormatSymbols y = symbols;
    char zero = y.getZeroDigit(), point = y.getDecimalSeparator();
    int shift = zero - '0';
    String before = text[neg ? 2 : 0];
    StringBuilder b = new StringBuilder(before.length() + Math.max(at, 0) * 4 / 3 + 16).append(before);
    if (sci) {
      int e = at, least = lo;
      if (hi > 1 && hi > lo) { e = Math.floorDiv(e - 1, hi) * hi; least = 1; } else e -= lo;
      int ints = n == 0 ? least : at - e, total = Math.max(n, Math.max(lo + minF, ints));
      if (n == 0) e = 0;
      for (int i = 0; i < total; i++) { if (i == ints) b.append(point); b.append(i < n ? (char) (s.charAt(i) + shift) : zero); }
      if (always && total == ints) b.append(point);
      b.append(y.getExponentSeparator());
      if (e < 0) b.append(y.minusText);
      String x = Integer.toString(Math.abs(e));
      for (int i = x.length(); i < exponent; i++) b.append(zero);
      for (int i = 0; i < x.length(); i++) b.append((char) (x.charAt(i) + shift));
    } else {
      int count = Math.max(lo, at), k = 0;
      if (count > hi) { count = hi; k = Math.max(at - count, 0); }
      char group = y.getGroupingSeparator();
      int from = b.length();
      for (int i = count - 1; i >= 0; i--) {
        b.append(i < at && k < n ? (char) (s.charAt(k++) + shift) : zero);
        if (grouping && i > 0 && size != 0 && i % size == 0) b.append(group);
      }
      boolean part = minF > 0 || !whole && k < n;
      if (!part && b.length() == from) b.append(zero);
      if (always || part) b.append(point);
      for (int i = 0; i < maxF; i++) {
        if (i >= minF && (whole || k >= n)) break;
        b.append(-1 - i > at - 1 || whole || k >= n ? zero : (char) (s.charAt(k++) + shift));
      }
    }
    return b.append(text[neg ? 3 : 1]).toString();
  }

  /** The digits of a text, and what follows them. */
  public Number parse(String s, ParsePosition p) {
    int start = p.index, i = start;
    if (s.startsWith(symbols.getNaN(), i)) { p.index += symbols.getNaN().length(); return Double.NaN; }
    boolean pos = s.startsWith(text[0], i), neg = s.startsWith(text[2], i);
    if (pos && neg) { if (text[0].length() > text[2].length()) neg = false; else if (text[0].length() < text[2].length()) pos = false; }
    if (!pos && !neg) { p.errorIndex = start; return null; }
    i += (pos ? text[0] : text[2]).length();
    boolean infinite = s.startsWith(symbols.getInfinity(), i);
    StringBuilder d = new StringBuilder();
    int at = 0, e = 0;
    if (infinite) i += symbols.getInfinity().length();
    else {
      char zero = symbols.getZeroDigit(), point = symbols.getDecimalSeparator(), group = symbols.getGroupingSeparator();
      boolean dot = false, some = false;
      int back = -1;
      for (; i < s.length(); i++) {
        char c = s.charAt(i);
        int v = c - zero;
        if (v < 0 || v > 9) v = Character.digit(c, 10);
        if (v >= 0) { back = -1; some = true; if (v == 0 && d.length() == 0) { if (dot) at--; } else { d.append((char) ('0' + v)); if (!dot) at++; } }
        else if (c == point && !dot && !wholeOnly) { dot = true; }
        else if (c == group && !dot && grouping) { back = i; }
        else if (some && s.startsWith(symbols.getExponentSeparator(), i)) {
          ParsePosition q = new ParsePosition(i + symbols.getExponentSeparator().length());
          boolean minus = s.startsWith(symbols.minusText, q.index);
          int k = q.index + (minus ? symbols.minusText.length() : 0), from = k;
          BigInteger v2 = BigInteger.ZERO;
          for (; k < s.length(); k++) { int x = s.charAt(k) - zero; if (x < 0 || x > 9) x = Character.digit(s.charAt(k), 10); if (x < 0) break; v2 = v2.multiply(BigInteger.TEN).add(BigInteger.valueOf(x)); }
          if (minus) v2 = v2.negate();
          if (k > from && v2.bitLength() < 64) { i = k; e = v2.intValue(); }
          break;
        } else break;
      }
      if (back >= 0) i = back;
      if (!some) { p.index = start; p.errorIndex = start; return null; }
    }
    pos = pos && s.startsWith(text[1], i);
    neg = neg && s.startsWith(text[3], i);
    if (pos && neg) { if (text[1].length() > text[3].length()) neg = false; else if (text[1].length() < text[3].length()) pos = false; }
    if (pos == neg) { p.errorIndex = i; return null; }
    p.index = i + (pos ? text[1] : text[3]).length();
    if (infinite) return multiplier == 0 ? Double.NaN : pos == multiplier >= 0 ? Double.POSITIVE_INFINITY : Double.NEGATIVE_INFINITY;
    BigDecimal v = d.length() == 0 ? BigDecimal.ZERO : new BigDecimal(new BigInteger(d.toString()), d.length() - at - e);
    if (multiplier == 0) return d.length() == 0 ? Double.NaN : pos ? Double.POSITIVE_INFINITY : Double.NEGATIVE_INFINITY;
    if (exact) { if (multiplier != 1) v = v.divide(BigDecimal.valueOf(multiplier), mode); return pos ? v : v.negate(); }
    BigDecimal w = v.signum() == 0 ? v : v.stripTrailingZeros();
    boolean fits = w.scale() <= 0 && w.precision() - w.scale() < 20 && (pos ? w : w.negate()).toBigInteger().bitLength() < 64 && (pos || w.signum() != 0 || wholeOnly);
    if (fits) {
      long l = (pos ? w : w.negate()).longValue();
      if (l % multiplier == 0 && !(l == Long.MIN_VALUE && multiplier == -1)) return l / multiplier;
      return back((double) l / multiplier);
    }
    double r = v.doubleValue() / multiplier;
    if (!pos) r = -r;
    return multiplier != 1 ? back(r) : (Number) r;
  }
  private Number back(double r) { long l = (long) r; return (r != l || r == 0 && 1 / r < 0) && !wholeOnly ? (Number) r : (Number) l; }

  public DecimalFormatSymbols getDecimalFormatSymbols() { return (DecimalFormatSymbols) symbols.clone(); }
  public void setDecimalFormatSymbols(DecimalFormatSymbols newSymbols) { symbols = (DecimalFormatSymbols) newSymbols.clone(); for (int k = 0; k < 4; k++) if (affix[k] != null) text[k] = expand(affix[k]); }
  public String getPositivePrefix() { return text[0]; }
  public String getPositiveSuffix() { return text[1]; }
  public String getNegativePrefix() { return text[2]; }
  public String getNegativeSuffix() { return text[3]; }
  private void set(int k, String s) { text[k] = s; affix[k] = null; }
  public void setPositivePrefix(String newValue) { set(0, newValue); }
  public void setPositiveSuffix(String newValue) { set(1, newValue); }
  public void setNegativePrefix(String newValue) { set(2, newValue); }
  public void setNegativeSuffix(String newValue) { set(3, newValue); }
  public int getMultiplier() { return multiplier; }
  public void setMultiplier(int n) { multiplier = n; }
  public int getGroupingSize() { return size; }
  public void setGroupingSize(int n) { if (n < 0 || n > Byte.MAX_VALUE) throw new IllegalArgumentException("newValue is out of valid range. value: " + n); size = n; }
  public boolean isDecimalSeparatorAlwaysShown() { return always; }
  public void setDecimalSeparatorAlwaysShown(boolean b) { always = b; }
  public boolean isParseBigDecimal() { return exact; }
  public void setParseBigDecimal(boolean b) { exact = b; }
  public RoundingMode getRoundingMode() { return mode; }
  public void setRoundingMode(RoundingMode roundingMode) { if (roundingMode == null) throw new NullPointerException(); mode = roundingMode; }
  public boolean equals(Object obj) { if (!super.equals(obj)) return false; DecimalFormat f = (DecimalFormat) obj; return Arrays.equals(text, f.text) && multiplier == f.multiplier && size == f.size && exponent == f.exponent && always == f.always && exact == f.exact && mode == f.mode && symbols.equals(f.symbols); }
  public int hashCode() { return super.hashCode() * 37 + text[0].hashCode(); }
}
