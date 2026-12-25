package java.util;

import java.math.BigDecimal;
import java.math.BigInteger;

/** `String.format`, with the digits and the words of a locale. */
public final class Formatter implements java.io.Closeable, java.io.Flushable {
  private final Appendable out;
  private final Locale locale;
  private java.io.IOException error;
  private static Locale here() { return Locale.getDefault(Locale.Category.FORMAT); }
  public Formatter() { this(new StringBuilder(), here()); }
  public Formatter(Locale l) { this(new StringBuilder(), l); }
  public Formatter(Appendable a) { this(a, here()); }
  public Formatter(Appendable a, Locale l) { out = a == null ? new StringBuilder() : a; locale = l; }
  public Formatter(java.io.PrintStream ps) { this(Objects.requireNonNull(ps), here()); }
  public Appendable out() { return out; }
  public Locale locale() { return locale; }
  public String toString() { return out.toString(); }
  public java.io.IOException ioException() { return error; }
  public void flush() { if (out instanceof java.io.Flushable) try { ((java.io.Flushable) out).flush(); } catch (java.io.IOException e) { error = e; } }
  public void close() { if (out instanceof java.io.Closeable) try { ((java.io.Closeable) out).close(); } catch (java.io.IOException e) { error = e; } }

  /** A part of the format: text, or a conversion. */
  private static final class Part {
    int from, to, index, width = -1, precision = -1;
    char c, t;
    String flags = ""; // in the order of FLAGS
    boolean has(char f) { return flags.indexOf(f) >= 0; }
    private void none(String bad) { String b = ""; for (int i = 0; i < bad.length(); i++) if (has(bad.charAt(i))) b += bad.charAt(i); if (!b.isEmpty()) throw new FormatFlagsConversionMismatchException(b, t != 0 ? t : c >= 'A' && c <= 'Z' ? (char) (c + 32) : c); }
    private void wide(String f) { for (int i = 0; i < f.length(); i++) if (width < 0 && has(f.charAt(i))) throw new MissingFormatWidthException(toString()); }
    /** What a conversion can't have. */
    void check() {
      char k = c >= 'A' && c <= 'Z' ? (char) (c + 32) : c;
      if (k == 't') {
        if (precision >= 0) throw new IllegalFormatPrecisionException(precision);
        if ("HIklMNLQpsSTzZaAbBCdehjmyYrRcDF".indexOf(t) < 0) throw new UnknownFormatConversionException("t" + t);
        none("#+ 0,(");
        wide("-");
      } else if (k == 'b' || k == 's' || k == 'h') {
        if (k != 's') none("#");
        wide("-");
        none("+ 0,(");
      } else if (k == 'c') {
        if (precision >= 0) throw new IllegalFormatPrecisionException(precision);
        none("#+ 0,(");
        wide("-");
      } else if (c == '%' || c == 'n') {
        if (precision >= 0) throw new IllegalFormatPrecisionException(precision);
        if (c == '%') { if (!flags.isEmpty() && !flags.equals("-")) throw new IllegalFormatFlagsException(flags); wide("-"); }
        else { if (width >= 0) throw new IllegalFormatWidthException(width); if (!flags.isEmpty()) throw new IllegalFormatFlagsException(flags); }
      } else {
        wide("-0");
        if (has('+') && has(' ') || has('-') && has('0')) throw new IllegalFormatFlagsException(c == k ? flags : has('-') ? "-^" + flags.substring(1) : "^" + flags);
        if (k == 'd' || k == 'o' || k == 'x') { if (precision >= 0) throw new IllegalFormatPrecisionException(precision); none(k == 'd' ? "#" : ","); }
        else none(k == 'a' ? ",(" : k == 'e' ? "," : k == 'g' ? "#" : "");
      }
    }
    public String toString() { return "%" + flags + (index > 0 && c != '%' && !has('<') ? index + "$" : "") + (width >= 0 ? width : "") + (precision >= 0 ? "." + precision : "") + (c == 'T' ? "T" + Character.toUpperCase(t) : c == 't' ? "t" + t : "" + c); }
  }
  private static final String FLAGS = "-#+ 0,(<";

  private static boolean digit(String f, int i) { return i < f.length() && f.charAt(i) >= '0' && f.charAt(i) <= '9'; }
  /** The number from i to k, or the least one if it is too large. */
  private static int number(String f, int i, int k) { try { return Integer.parseInt(f.substring(i, k)); } catch (NumberFormatException e) { return Integer.MIN_VALUE; } }
  /** All of the format is checked before anything is written. */
  private static List<Part> parse(String s) {
    List<Part> l = new ArrayList<>();
    int n = s.length();
    for (int i = 0; i < n; ) {
      int p = s.indexOf('%', i);
      if (p != i) { Part x = new Part(); x.from = i; x.to = p < 0 ? n : p; l.add(x); if (p < 0) break; }
      Part x = new Part();
      x.from = p;
      i = p + 1;
      // %[index$][flags][width][.precision]conversion
      int first = i, k = i, w, r = -1;
      while (digit(s, k)) k++;
      if (k > i && k < n && s.charAt(k) == '$') i = k + 1;
      int marks = i;
      while (i < n && FLAGS.indexOf(s.charAt(i)) >= 0) i++;
      w = i;
      while (digit(s, i)) i++;
      int end = i;
      if (i < n && s.charAt(i) == '.') { r = ++i; while (digit(s, i)) i++; }
      x.c = i < n && i != r ? s.charAt(i++) : 0;
      if (x.c == 't' || x.c == 'T') { x.t = i < n ? s.charAt(i) : 0; if (x.t >= 'a' && x.t <= 'z' || x.t >= 'A' && x.t <= 'Z' || x.t == '%') i++; else x.t = 0; }
      if (!(x.c >= 'a' && x.c <= 'z' || x.c >= 'A' && x.c <= 'Z' || x.c == '%')) throw new UnknownFormatConversionException(first < n ? s.substring(first, first + 1) : "%");
      if (marks > first) { x.index = number(s, first, marks - 1); if (x.index <= 0) throw new IllegalFormatArgumentIndexException(x.index); }
      if (w > marks) {
        String flags = s.substring(marks, w);
        for (int j = 0; j < flags.length(); j++) if (flags.indexOf(flags.charAt(j)) < j) throw new DuplicateFormatFlagsException(flags.substring(j, j + 1));
        if (flags.length() < 2) x.flags = flags; else for (int j = 0; j < FLAGS.length(); j++) if (flags.indexOf(FLAGS.charAt(j)) >= 0) x.flags += FLAGS.charAt(j);
      }
      if (end > w) { x.width = number(s, w, end); if (x.width < 0) throw new IllegalFormatWidthException(x.width); }
      if (r >= 0) { x.precision = number(s, r, x.t != 0 ? i - 2 : i - 1); if (x.precision < 0) throw new IllegalFormatPrecisionException(x.precision); }
      if ("bBhHsScCdoxXeEfgGaAtTn%".indexOf(x.c) < 0 || (x.c == 't' || x.c == 'T') && x.t == 0) throw new UnknownFormatConversionException(String.valueOf(x.c));
      x.check();
      x.to = i;
      l.add(x);
    }
    return l;
  }

  public Formatter format(String f, Object... args) { return format(locale, f, args); }
  public Formatter format(Locale l, String format, Object... args) {
    int ordinary = 0, last = -1;
    for (Part x : parse(format)) {
      if (x.c == 0) { put(format.substring(x.from, x.to)); continue; }
      if (x.c == 'n') { put(System.lineSeparator()); continue; }
      if (x.c == '%') { pad("%", x); continue; }
      int at = x.has('<') ? last : x.index > 0 ? x.index - 1 : ordinary++;
      if (at < 0 || args != null && at >= args.length) throw new MissingFormatArgumentException(x.toString());
      last = at;
      one(x, l, args == null ? null : args[at]);
    }
    return this;
  }

  private void put(String s) { try { out.append(s); } catch (java.io.IOException e) { error = e; } }
  private void pad(String s, Part x) {
    if (x.width <= s.length()) { put(s); return; }
    boolean left = x.has('-');
    if (left) put(s);
    try { for (int i = s.length(); i < x.width; i++) out.append(' '); } catch (java.io.IOException e) { error = e; }
    if (!left) put(s);
  }
  private void put(String s, Part x, Locale l) { pad(x.c >= 'A' && x.c <= 'Z' ? s.toUpperCase(l == null ? here() : l) : s, x); }

  private void one(Part x, Locale l, Object a) {
    char c = x.c, k = c >= 'A' && c <= 'Z' ? (char) (c + 32) : c;
    if (k == 's' || k == 'b' || k == 'h') {
      String s = k == 'b' ? String.valueOf(a instanceof Boolean ? (Boolean) a : a != null) : a == null ? "null" : k == 'h' ? Integer.toHexString(a.hashCode()) : a.toString();
      if (s == null) s = "null";
      if (x.has('#')) throw new FormatFlagsConversionMismatchException("#", 's');
      put(x.precision >= 0 && x.precision < s.length() ? s.substring(0, x.precision) : s, x, l);
      return;
    }
    if (a == null) { put(k != 't' && x.precision >= 0 && x.precision < 4 ? "null".substring(0, x.precision) : "null", x, l); return; }
    if (k == 'c') {
      if (a instanceof Character) put(a.toString(), x, l);
      else if (a instanceof Integer || a instanceof Short || a instanceof Byte) { int v = ((Number) a).intValue(); if (!Character.isValidCodePoint(v)) throw new IllegalFormatCodePointException(v); put(Character.toString(v), x, l); }
      else throw new IllegalFormatConversionException(k, a.getClass());
      return;
    }
    LocaleData t = l == null ? null : LocaleData.of(l);
    char zero = t == null ? '0' : t.symbol(LocaleData.ZERO).charAt(0);
    if (k == 't') { put(DateText.field(x.t, a, l, zero), x, l); return; }
    String s, tail = "";
    boolean neg = false, finite = true;
    if (k == 'd' || k == 'x' || k == 'o') {
      if (!(a instanceof Integer || a instanceof Long || a instanceof Short || a instanceof Byte || a instanceof BigInteger)) throw new IllegalFormatConversionException(k, a.getClass());
      if (k == 'd') { s = a.toString(); neg = s.charAt(0) == '-'; if (neg) s = s.substring(1); }
      else if (a instanceof BigInteger) { s = ((BigInteger) a).toString(k == 'x' ? 16 : 8); neg = s.charAt(0) == '-'; if (neg) s = s.substring(1); }
      else {
        x.none("+ (");
        long v = ((Number) a).longValue();
        if (!(a instanceof Long)) v &= a instanceof Integer ? 0xffffffffL : a instanceof Short ? 0xffff : 0xff;
        s = k == 'x' ? Long.toHexString(v) : Long.toOctalString(v);
      }
    } else {
      if (!(a instanceof Double || a instanceof Float || a instanceof BigDecimal && k != 'a')) throw new IllegalFormatConversionException(k, a.getClass());
      if (a instanceof BigDecimal) { BigDecimal d = (BigDecimal) a; neg = d.signum() < 0; s = real(k, d.abs(), x.precision); }
      else {
        double v = ((Number) a).doubleValue();
        neg = Double.doubleToRawLongBits(v) < 0 && v == v;
        finite = Math.abs(v) <= Double.MAX_VALUE;
        s = v != v ? "NaN" : !finite ? "Infinity" : k == 'a' ? hex(Math.abs(v), x.precision) : real(k, Decimal.of(Math.abs(v)), x.precision);
      }
      if (x.has('#') && finite && k != 'a' && s.indexOf('.') < 0) { int e = s.indexOf('e'); s = e < 0 ? s + "." : s.substring(0, e) + "." + s.substring(e); }
    }
    // Java fills up numbers with base 16 before it adds the zeros that the precision asks for.
    int more = k == 'a' && finite && x.precision > 0 ? Math.max(0, x.precision + 2 - s.indexOf('p')) : 0;
    String sign = neg ? x.has('(') ? "(" : "-" : x.has('+') && s != "NaN" ? "+" : x.has(' ') && s != "NaN" ? " " : "", close = neg && x.has('(') ? ")" : "", head = k == 'a' && finite ? "0x" : x.has('#') && k == 'x' ? "0x" : x.has('#') && k == 'o' ? "0" : "";
    boolean digits = finite && t != null && k != 'x' && k != 'o' && k != 'a';
    if (digits) LocaleData.check(l, true);
    if (digits || finite && x.has(',')) s = local(s, x, t, zero);
    if (x.has('0') && finite) { int zeros = x.width - sign.length() - close.length() - head.length() - s.length(); if (zeros > 0) s = String.valueOf(k == 'x' || k == 'o' || k == 'a' ? '0' : zero).repeat(zeros) + s; }
    if (more > 0) s = s.substring(0, s.indexOf('p')) + "0".repeat(more) + s.substring(s.indexOf('p'));
    s = sign + head + s + close;
    pad(c == k ? s : s.toUpperCase(Locale.ROOT), x);
  }
  /** Puts the digits and marks of a locale into a number. */
  private static String local(String s, Part x, LocaleData t, char zero) {
    boolean groups = x.has(',');
    char point = t == null ? '.' : t.symbol(LocaleData.DECIMAL).charAt(0), comma = !groups ? 0 : t == null ? ',' : t.symbol(LocaleData.GROUP).charAt(0);
    if (!groups && zero == '0' && point == '.') return s;
    int size = 3, dot = s.indexOf('.');
    if (groups && t != null) { String p = t.pattern(0); int d = p.indexOf('.'), g = p.lastIndexOf(','); size = g < 0 ? 0 : (d < 0 ? p.length() : d) - g - 1; }
    if (dot < 0) dot = s.indexOf('e');
    if (dot < 0) dot = s.length();
    StringBuilder b = new StringBuilder(s.length() * 4 / 3 + 1);
    for (int i = 0; i < s.length(); i++) {
      char c = s.charAt(i);
      if (c == '.') { b.append(point); continue; }
      b.append(c >= '0' && c <= '9' ? (char) (c - '0' + zero) : c);
      if (size > 0 && groups && i < dot - 1 && (dot - i) % size == 1) b.append(comma);
    }
    return b.toString();
  }
  /** `1.8p3` for 12, rounded to so many digits after the point. */
  private static String hex(double v, int digits) {
    if (digits == 0) digits = 1;
    if (digits < 0 || digits > 12 || v == 0) return Double.toHexString(v).substring(2);
    boolean small = v < Double.MIN_NORMAL;
    long m = Double.doubleToRawLongBits(small ? v * 0x1p54 : v), cut = 52 - digits * 4L, half = 1L << cut - 1, rest = m & (1L << cut) - 1;
    m -= rest;
    if (rest > half || rest == half && (m >> cut & 1) != 0) m += 1L << cut;
    String s = Double.toHexString(Double.longBitsToDouble(m)).substring(2);
    int p = s.indexOf('p');
    return s.substring(0, p + 1) + (Integer.parseInt(s.substring(p + 1)) - (small ? 54 : 0));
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
    // A zero with a scale keeps its exponent.
    if (v.signum() == 0 && v.scale() != 0 && k != 'f') return real('e', s.toCharArray(), 1 - v.scale(), false, k == 'e' ? precision : precision < 0 ? 5 : Math.max(precision - 1, 0));
    String r = real(k, s.toCharArray(), v.signum() == 0 ? 1 : s.length() - v.scale(), v.signum() == 0, precision);
    // Java writes `e+9` if what remains is a whole number of ten digits.
    int p = (precision < 0 ? 6 : precision) + (k == 'g' ? 0 : 1);
    if (r.endsWith("e+09")) { BigDecimal w = v.round(new java.math.MathContext(Math.min(Math.max(p, 1), s.length()), java.math.RoundingMode.HALF_UP)); if (w.scale() == 0 && w.precision() == 10) r = r.substring(0, r.length() - 2) + "9"; }
    return r;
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
