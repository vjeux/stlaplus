package java.util;

import java.math.BigDecimal;
import java.math.BigInteger;

/** `String.format`, for the conversions s, S, d, x, X, o, c, b, h, e, f, g, n, % and dates. */
public final class Formatter implements java.io.Closeable, java.io.Flushable {
  private final Appendable out;
  private java.io.IOException error;
  public Formatter() { out = new StringBuilder(); }
  public Formatter(Locale l) { this(); }
  public Formatter(Appendable a) { out = a == null ? new StringBuilder() : a; }
  public Formatter(java.io.PrintStream p) { out = Objects.requireNonNull(p); }
  public Appendable out() { return out; }
  public String toString() { return out.toString(); }
  public java.io.IOException ioException() { return error; }
  public void flush() { if (out instanceof java.io.Flushable) try { ((java.io.Flushable) out).flush(); } catch (java.io.IOException e) { error = e; } }
  public void close() { if (out instanceof java.io.Closeable) try { ((java.io.Closeable) out).close(); } catch (java.io.IOException e) { error = e; } }
  public Formatter format(Locale l, String f, Object... a) { return format(f, a); }

  /** A part of the format: text, or a conversion. */
  private static final class Part {
    int from, to, index, width = -1, precision = -1;
    char c, t;
    String flags = "";
  }

  /** All of the format is checked before anything is written. */
  private static List<Part> parse(String f) {
    List<Part> l = new ArrayList<>();
    int n = f.length();
    for (int i = 0; i < n; ) {
      int p = f.indexOf('%', i);
      if (p != i) { Part x = new Part(); x.from = i; x.to = p < 0 ? n : p; l.add(x); if (p < 0) break; }
      Part x = new Part();
      x.from = p;
      i = p + 1;
      // %[index$][flags][width][.precision]conversion
      int k = i, num = 0;
      while (k < n && Character.isDigit(f.charAt(k))) num = num * 10 + f.charAt(k++) - '0';
      if (k > i && k < n && f.charAt(k) == '$') { x.index = num; i = k + 1; }
      while (i < n && "-#+ 0,(<".indexOf(f.charAt(i)) >= 0) {
        char c = f.charAt(i++);
        if (x.flags.indexOf(c) >= 0) throw new DuplicateFormatFlagsException(x.flags + c);
        x.flags += c;
      }
      if (i < n && Character.isDigit(f.charAt(i))) { x.width = 0; while (i < n && Character.isDigit(f.charAt(i))) x.width = x.width * 10 + f.charAt(i++) - '0'; }
      if (i < n && f.charAt(i) == '.') {
        i++;
        if (i >= n || !Character.isDigit(f.charAt(i))) throw new UnknownFormatConversionException(i < n ? String.valueOf(f.charAt(i - 1)) : "%");
        x.precision = 0;
        while (i < n && Character.isDigit(f.charAt(i))) x.precision = x.precision * 10 + f.charAt(i++) - '0';
      }
      if (i >= n) throw new UnknownFormatConversionException("%");
      x.c = f.charAt(i++);
      if (x.c == 't' || x.c == 'T') { if (i >= n) throw new UnknownFormatConversionException(String.valueOf(x.c)); x.t = f.charAt(i++); }
      if ("bBhHsScCdoxXeEfgGaAtTn%".indexOf(x.c) < 0) throw new UnknownFormatConversionException(String.valueOf(x.c));
      x.to = i;
      if (x.width < 0 && x.flags.indexOf('-') >= 0) throw new MissingFormatWidthException(f.substring(p, i));
      if (x.width < 0 && x.flags.indexOf('0') >= 0) throw new MissingFormatWidthException(f.substring(p, i));
      if (x.precision >= 0 && "doxX".indexOf(x.c) >= 0) throw new IllegalFormatPrecisionException(x.precision);
      l.add(x);
    }
    return l;
  }

  public Formatter format(String f, Object... args) {
    int ordinary = 0, last = -1;
    for (Part x : parse(f)) {
      if (x.c == 0) { put(f.substring(x.from, x.to)); continue; }
      if (x.c == 'n') { put("\n"); continue; }
      if (x.c == '%') { pad("%", x.width, x.flags, false); continue; }
      int at = x.flags.indexOf('<') >= 0 ? last : x.index > 0 ? x.index - 1 : ordinary++;
      if (at < 0 || args != null && at >= args.length) throw new MissingFormatArgumentException(f.substring(x.from, x.to));
      last = at;
      one(x.c, x.t, x.flags, x.width, x.precision, args == null ? null : args[at]);
    }
    return this;
  }

  private void put(String s) { try { out.append(s); } catch (java.io.IOException e) { error = e; } }
  private void pad(String s, int width, String flags, boolean upper) {
    if (upper) s = s.toUpperCase();
    boolean left = flags.indexOf('-') >= 0;
    if (left) put(s);
    try { for (int i = s.length(); i < width; i++) out.append(' '); } catch (java.io.IOException e) { error = e; }
    if (!left) put(s);
  }

  private void one(char c, char t, String flags, int width, int precision, Object a) {
    boolean upper = Character.isUpperCase(c);
    char k = Character.toLowerCase(c);
    if (k == 's' || k == 'b' || k == 'h') {
      String s = k == 'b' ? String.valueOf(a instanceof Boolean ? (Boolean) a : a != null) : a == null ? "null" : k == 'h' ? Integer.toHexString(a.hashCode()) : a.toString();
      if (s == null) s = "null";
      pad(precision >= 0 && precision < s.length() ? s.substring(0, precision) : s, width, flags, upper);
      return;
    }
    if (a == null) { pad("null", width, flags, upper); return; }
    if (k == 'c') {
      if (a instanceof Character) pad(a.toString(), width, flags, upper);
      else if (a instanceof Integer || a instanceof Short || a instanceof Byte) pad(Character.toString(((Number) a).intValue()), width, flags, upper);
      else throw new IllegalFormatConversionException(c, a.getClass());
      return;
    }
    if (k == 't') { pad(DateText.field(t, a), width, flags, upper); return; }
    String s;
    boolean neg = false, finite = true;
    if (k == 'd' || k == 'x' || k == 'o') {
      if (!(a instanceof Integer || a instanceof Long || a instanceof Short || a instanceof Byte || a instanceof BigInteger)) throw new IllegalFormatConversionException(c, a.getClass());
      if (k == 'd') { s = a.toString(); neg = s.charAt(0) == '-'; if (neg) s = s.substring(1); }
      else if (a instanceof BigInteger) { s = ((BigInteger) a).toString(k == 'x' ? 16 : 8); neg = s.charAt(0) == '-'; if (neg) s = s.substring(1); }
      else {
        long v = ((Number) a).longValue();
        if (!(a instanceof Long)) v &= a instanceof Integer ? 0xffffffffL : a instanceof Short ? 0xffff : 0xff;
        s = k == 'x' ? Long.toHexString(v) : Long.toOctalString(v);
      }
      if (k != 'd' && flags.indexOf('#') >= 0) s = (k == 'x' ? "0x" : "0") + s;
    } else {
      if (a instanceof BigDecimal) { BigDecimal d = (BigDecimal) a; neg = d.signum() < 0; s = real(k, d.abs(), precision); }
      else {
        if (!(a instanceof Double || a instanceof Float)) throw new IllegalFormatConversionException(c, a.getClass());
        double v = ((Number) a).doubleValue();
        neg = Double.doubleToRawLongBits(v) < 0 && v == v;
        finite = Math.abs(v) <= Double.MAX_VALUE;
        s = v != v ? "NaN" : !finite ? "Infinity" : real(k, a instanceof Float ? Decimal.of(Math.abs((Float) a)) : Decimal.of(Math.abs(v)), precision);
      }
    }
    if (flags.indexOf(',') >= 0 && finite) {
      int end = s.indexOf('.');
      if (end < 0) end = s.length();
      for (int i = end - 3; i > 0; i -= 3) s = s.substring(0, i) + "," + s.substring(i);
    }
    String sign = neg ? flags.indexOf('(') >= 0 ? "(" : "-" : flags.indexOf('+') >= 0 ? "+" : flags.indexOf(' ') >= 0 ? " " : "", tail = neg && flags.indexOf('(') >= 0 ? ")" : "";
    if (flags.indexOf('0') >= 0) {
      if (finite) { int zeros = width - sign.length() - tail.length() - s.length(); if (zeros > 0) s = s.startsWith("0x") ? "0x" + "0".repeat(zeros) + s.substring(2) : "0".repeat(zeros) + s; }
    }
    pad(sign + s + tail, width, flags.replace("0", ""), upper);
  }

  /** The digits of 0.digits * 10^exp, rounded half up to `n` of them. Adds zeros where digits are missing. */
  private static int round(char[] d, int have, int n, char[] to) {
    for (int i = 0; i < n; i++) to[i + 1] = i < have ? d[i] : '0';
    to[0] = '0';
    if (n < 0 || n >= have || d[n] < '5') return to[0] - '0';
    int i = n;
    while (to[i] == '9') to[i--] = '0';
    to[i]++;
    return to[0] - '0';
  }
  private static String real(char k, Decimal d, int precision) { return real(k, d.digits.toCharArray(), d.digits.equals("0") ? 1 : d.exp, d.digits.equals("0"), precision); }
  private static String real(char k, BigDecimal v, int precision) {
    String s = v.unscaledValue().toString();
    return real(k, s.toCharArray(), v.signum() == 0 ? 1 : s.length() - v.scale(), v.signum() == 0, precision);
  }
  private static String real(char k, char[] d, int exp, boolean zero, int precision) {
    if (precision < 0) precision = 6;
    if (k == 'g') {
      if (precision == 0) precision = 1;
      // Between 10^-4 and 10^precision, after rounding, it is written without an exponent.
      char[] t = new char[precision + 1];
      int e = exp + round(d, d.length, precision, t);
      return zero || e > -4 && e <= precision ? real('f', d, exp, zero, zero ? precision - 1 : precision - e) : real('e', d, exp, false, precision - 1);
    }
    if (k == 'e') {
      char[] t = new char[precision + 2];
      if (round(d, d.length, precision + 1, t) == 1) { exp++; } else System.arraycopy(t, 1, t, 0, precision + 1);
      int e = zero ? 0 : exp - 1;
      return t[0] + (precision > 0 ? "." + new String(t, 1, precision) : "") + (e < 0 ? "e-" : "e+") + (Math.abs(e) < 10 ? "0" : "") + Math.abs(e);
    }
    int n = exp + precision; // digits that remain
    if (n < 0) return precision > 0 ? "0." + "0".repeat(precision) : "0";
    char[] t = new char[n + 1];
    if (round(d, d.length, n, t) == 1) exp++; else { t = Arrays.copyOfRange(t, 1, n + 1); }
    String s = new String(t);
    if (exp <= 0) s = "0".repeat(1 - exp) + s;
    int point = Math.max(exp, 1);
    s = s.length() < point + precision ? s + "0".repeat(point + precision - s.length()) : s.substring(0, point + precision);
    return precision > 0 ? s.substring(0, point) + "." + s.substring(point) : s.substring(0, point);
  }
}
