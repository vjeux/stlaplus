package java.lang;

import java.nio.charset.Charset;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import java.util.stream.IntStream;
import java.util.stream.Stream;

public final class String implements java.io.Serializable, Comparable<String>, CharSequence {
  final char[] value;
  int hash;

  public static final Comparator<String> CASE_INSENSITIVE_ORDER = (s1, s2) -> s1.compareToIgnoreCase(s2);

  public String() { value = new char[0]; }
  public String(String original) { value = original.value; hash = original.hash; }
  public String(char[] value) { this.value = Native.sub(value, 0, value.length); }
  public String(char[] v, int off, int n) { check(off, n, v.length); value = Native.sub(v, off, n); }
  /** Takes the array itself. */
  String(char[] v, boolean own) { value = v; }
  public String(int[] codePoints, int off, int n) {
    check(off, n, codePoints.length);
    StringBuilder b = new StringBuilder(n);
    for (int i = 0; i < n; i++) b.appendCodePoint(codePoints[off + i]);
    value = Native.sub(b.value, 0, b.count);
  }
  public String(byte[] bytes) { this(bytes, 0, bytes.length); }
  public String(byte[] bytes, int off, int n) { this(bytes, off, n, usual()); }
  public String(byte[] bytes, Charset charset) { this(bytes, 0, bytes.length, charset); }
  public String(byte[] bytes, int off, int n, Charset charset) { check(off, n, bytes.length); value = charset.utf8() ? Native.decode(bytes, off, n) : charset.decode(bytes, off, n); }
  public String(byte[] bytes, int off, int n, String charsetName) throws java.io.UnsupportedEncodingException { this(bytes, off, n, Charset.named(charsetName)); }
  /** Each byte is the lower half of a letter, and `hi` the upper one. */
  @Deprecated public String(byte[] bytes, int hi, int off, int n) { check(off, n, bytes.length); char[] v = new char[n]; for (int i = 0; i < n; i++) v[i] = (char) (hi << 8 | bytes[off + i] & 255); value = v; }
  public String(byte[] bytes, String charsetName) throws java.io.UnsupportedEncodingException { this(bytes, 0, bytes.length, Charset.named(charsetName)); }
  public String(StringBuffer buffer) { value = Native.sub(buffer.value, 0, buffer.count); }
  public String(StringBuilder builder) { value = Native.sub(builder.value, 0, builder.count); }

  private static Charset usual;
  /** The default character set, near at hand. */
  private static Charset usual() { Charset c = usual; if (c == null) usual = c = Charset.defaultCharset(); return c; }

  static void check(int off, int n, int len) {
    if (off < 0 || n < 0 || off > len - n) throw new StringIndexOutOfBoundsException("Range [" + off + ", " + off + " + " + n + ") out of bounds for length " + len);
  }
  static void checkIndex(int i, int n) { if (i < 0 || i >= n) throw new StringIndexOutOfBoundsException("Index " + i + " out of bounds for length " + n); }
  static void checkRange(int a, int b, int n) { if (a < 0 || a > b || b > n) throw new StringIndexOutOfBoundsException("Range [" + a + ", " + b + ") out of bounds for length " + n); }

  public int length() { return value.length; }
  public boolean isEmpty() { return value.length == 0; }
  public char charAt(int i) { if (i < 0 || i >= value.length) checkIndex(i, value.length); return value[i]; }
  public int codePointAt(int i) { checkIndex(i, value.length); return Character.codePointAt(value, i, value.length); }
  public int codePointCount(int a, int b) {
    int n = b - a;
    for (int i = a; i + 1 < b; i++) if (Character.isHighSurrogate(value[i]) && Character.isLowSurrogate(value[i + 1])) { n--; i++; }
    return n;
  }
  public void getChars(int a, int b, char[] dst, int at) {
    checkRange(a, b, value.length);
    check(at, b - a, dst.length);
    System.arraycopy(value, a, dst, at, b - a);
  }
  @Deprecated public void getBytes(int a, int b, byte[] dst, int at) {
    checkRange(a, b, value.length);
    for (int i = a; i < b; i++) dst[at++] = (byte) value[i];
  }
  public byte[] getBytes() { return getBytes(usual()); }
  public byte[] getBytes(Charset charset) { if (charset == null) throw new NullPointerException(); return charset.utf8() ? Native.encode(value, 0, value.length) : charset.encode(value, 0, value.length); }
  public byte[] getBytes(String charsetName) throws java.io.UnsupportedEncodingException { if (charsetName == null) throw new NullPointerException(); return getBytes(Charset.named(charsetName)); }

  public boolean equals(Object anObject) {
    if (this == anObject) return true;
    return anObject instanceof String && Native.same(value, ((String) anObject).value);
  }
  public int hashCode() {
    int h = hash;
    if (h == 0 && value.length > 0) hash = h = Native.hash(value);
    return h;
  }
  public boolean contentEquals(CharSequence cs) {
    if (cs.length() != value.length) return false;
    for (int i = 0; i < value.length; i++) if (value[i] != cs.charAt(i)) return false;
    return true;
  }
  public boolean equalsIgnoreCase(String anotherString) { return anotherString != null && anotherString.value.length == value.length && regionMatches(true, 0, anotherString, 0, value.length); }
  public int compareTo(String anotherString) {
    char[] v = anotherString.value;
    int n = Math.min(value.length, v.length);
    for (int i = 0; i < n; i++) if (value[i] != v[i]) return value[i] - v[i];
    return value.length - v.length;
  }
  /** A character without its case. */
  private static int fold(int c) { return Character.toLowerCase(Character.toUpperCase(c)); }
  public int compareToIgnoreCase(String str) {
    int i = 0, j = 0;
    while (i < value.length && j < str.value.length) {
      int a = Character.codePointAt(value, i, value.length), b = Character.codePointAt(str.value, j, str.value.length);
      if (a != b) { int x = fold(a), y = fold(b); if (x != y) return x - y; }
      i += Character.charCount(a);
      j += Character.charCount(b);
    }
    return value.length - str.value.length;
  }
  public boolean regionMatches(int at, String other, int oat, int n) {
    if (oat < 0 || at < 0 || at > (long) value.length - n || oat > (long) other.value.length - n) return false;
    for (int i = 0; i < n; i++) if (value[at + i] != other.value[oat + i]) return false;
    return true;
  }
  public boolean regionMatches(boolean ignore, int at, String other, int oat, int n) {
    if (!ignore) return regionMatches(at, other, oat, n);
    if (oat < 0 || at < 0 || at > (long) value.length - n || oat > (long) other.value.length - n) return false;
    for (int i = 0; i < n; ) {
      int a = Character.codePointAt(value, at + i, at + n), b = Character.codePointAt(other.value, oat + i, oat + n);
      if (a != b && (Character.charCount(a) != Character.charCount(b) || fold(a) != fold(b))) return false;
      i += Character.charCount(a);
    }
    return true;
  }
  public boolean startsWith(String prefix, int at) { return at >= 0 && at <= value.length - prefix.value.length && regionMatches(at, prefix, 0, prefix.value.length); }
  public boolean startsWith(String prefix) { return startsWith(prefix, 0); }
  public boolean endsWith(String suffix) { return startsWith(suffix, value.length - suffix.length()); }

  public int indexOf(int ch) { return indexOf(ch, 0); }
  public int indexOf(int ch, int from) {
    if (ch >= 0x10000) return ch > Character.MAX_CODE_POINT ? -1 : indexOf(Character.toString(ch), from);
    for (int i = Math.max(from, 0); i < value.length; i++) if (value[i] == ch) return i;
    return -1;
  }
  public int lastIndexOf(int ch) { return lastIndexOf(ch, value.length - 1); }
  public int lastIndexOf(int ch, int from) {
    if (ch >= 0x10000) return ch > Character.MAX_CODE_POINT ? -1 : lastIndexOf(Character.toString(ch), from);
    for (int i = Math.min(from, value.length - 1); i >= 0; i--) if (value[i] == ch) return i;
    return -1;
  }
  public int indexOf(String str) { return indexOf(str, 0); }
  public int indexOf(String str, int from) { int n = str.length(); return index(value, value.length, str.value, n, from); }
  static int index(char[] v, int n, char[] s, int m, int from) {
    if (from >= n) return m == 0 ? n : -1;
    if (from < 0) from = 0;
    if (m == 0) return from;
    if (n - from >= 64 && n <= v.length && m <= s.length) return Native.index(v, n, s, m, from); // the lengths: another thread can change a builder at the same time
    for (int i = from; i <= n - m; i++) {
      if (v[i] != s[0]) continue;
      int k = 1;
      while (k < m && v[i + k] == s[k]) k++;
      if (k == m) return i;
    }
    return -1;
  }
  public int lastIndexOf(String str) { return lastIndexOf(str, value.length); }
  public int lastIndexOf(String str, int from) { return lastIndex(value, value.length, str.value, str.value.length, from); }
  static int lastIndex(char[] v, int n, char[] s, int m, int from) {
    for (int i = Math.min(from, n - m); i >= 0; i--) {
      int k = 0;
      while (k < m && v[i + k] == s[k]) k++;
      if (k == m) return i;
    }
    return -1;
  }
  public boolean contains(CharSequence s) { return indexOf(s.toString()) >= 0; }

  public String substring(int a) { return substring(a, value.length); }
  public String substring(int a, int b) {
    checkRange(a, b, value.length);
    if (a == 0 && b == value.length) return this;
    return new String(Native.sub(value, a, b - a), true);
  }
  public CharSequence subSequence(int a, int b) { return substring(a, b); }
  public String concat(String str) { return str.isEmpty() ? this : this + str; }
  public String replace(char a, char b) {
    if (a == b || indexOf(a) < 0) return this;
    char[] v = Native.sub(value, 0, value.length);
    for (int i = 0; i < v.length; i++) if (v[i] == a) v[i] = b;
    return new String(v, true);
  }
  public String replace(CharSequence target, CharSequence replacement) {
    String a = target.toString(), b = replacement.toString();
    int i = indexOf(a);
    if (i < 0) return this;
    StringBuilder r = new StringBuilder(value.length + 16);
    int at = 0;
    // An empty target matches between all characters.
    while (i >= 0) {
      r.append(value, at, i - at).append(b);
      at = i + a.value.length;
      if (i >= value.length) break;
      i = indexOf(a, a.value.length == 0 ? i + 1 : at);
    }
    return r.append(value, at, value.length - at).toString();
  }
  public String replaceAll(String regex, String replacement) { return Pattern.compile(regex).matcher(this).replaceAll(replacement); }
  public String replaceFirst(String regex, String replacement) { return Pattern.compile(regex).matcher(this).replaceFirst(replacement); }
  public boolean matches(String regex) { return Pattern.matches(regex, this); }
  public String[] split(String regex) { return split(regex, 0); }
  /** An ordinary character between the parts needs no pattern. */
  public String[] split(String regex, int limit) {
    int k = regex.length(), c = k == 1 ? regex.charAt(0) : k == 2 && regex.charAt(0) == '\\' ? regex.charAt(1) : -1;
    boolean word = c >= '0' && c <= '9' || c >= 'A' && c <= 'Z' || c >= 'a' && c <= 'z';
    if (c < 0 || Character.isSurrogate((char) c) || (k == 1 ? "\\^$.|?*+()[{".indexOf(c) >= 0 : word)) return Pattern.compile(regex).split(this, limit);
    int n = 1;
    for (int i = indexOf(c); i >= 0 && n != limit; i = indexOf(c, i + 1)) n++;
    if (n == 1) return new String[] {this};
    String[] r = new String[n];
    for (int i = 0, at = 0; i < n; i++) { int to = i == n - 1 ? length() : indexOf(c, at); r[i] = substring(at, to); at = to + 1; }
    if (limit != 0) return r;
    while (n > 0 && r[n - 1].isEmpty()) n--;
    return n == r.length ? r : java.util.Arrays.copyOf(r, n);
  }

  /** Where the first character is that is no ASCII or one of 26 letters. */
  private int first(char from) { int i = 0; while (i < value.length && value[i] < 128 && !(value[i] >= from && value[i] < from + 26)) i++; return i; }
  public String toLowerCase() { return first('A') == value.length ? this : lower(Locale.getDefault()); }
  public String toLowerCase(Locale locale) { if (locale == null) throw new NullPointerException(); return first('A') == value.length ? this : lower(locale); }
  private String lower(Locale l) {
    String r = plain('A', 'I', 32, l);
    if (r != null) return r;
    StringBuilder b = new StringBuilder(value.length);
    boolean same = true;
    int rules = rules(l), i = 0;
    while (i < value.length) {
      int c = Character.codePointAt(value, i, value.length), n = Character.charCount(c);
      String s = rules > 0 ? small(rules, c, i) : null;
      if (s == null && c == 0x130) s = "i\u0307";
      if (s != null) { b.append(s); same &= s.length() == 1 && s.charAt(0) == c; } else {
        int x = c == 0x3a3 && lastSigma(i) ? 0x3c2 : Character.toLowerCase(c);
        same &= x == c;
        b.appendCodePoint(x);
      }
      i += n;
    }
    return same ? this : b.toString();
  }
  /** Text in ASCII with all letters from `first` on moved by `by`, or null for other text and if there is an I with rules of its own. */
  private String plain(char first, char own, int by, Locale l) {
    char[] r = new char[value.length];
    boolean seen = false;
    for (int i = 0; i < r.length; i++) {
      int c = value[i];
      if (c >= 128) return null;
      if (c >= first && c < first + 26) { seen |= c == own; c += by; }
      r[i] = (char) c;
    }
    return seen && rules(l) == 1 ? null : new String(r, true);
  }
  /** Languages with rules of their own: 1 for Turkish and Azerbaijani, 2 for Lithuanian. */
  private static int rules(Locale l) { String s = l.getLanguage(); return s.equals("tr") || s.equals("az") ? 1 : s.equals("lt") ? 2 : 0; }
  /** The small letters there for the character at `at`, or null for the usual ones. In Turkish an I without a dot is another letter; Lithuanian keeps the dot of an i below other marks. */
  private String small(int rules, int c, int at) {
    if (rules == 1) return c == 0x130 ? "i" : c == 'I' ? marked(at + 1, false) ? "i" : "\u0131" : c == 0x307 && follows(at, false) ? "" : null;
    if (c == 0xcc || c == 0xcd || c == 0x128) return "i\u0307" + (c == 0xcc ? '\u0300' : c == 0xcd ? '\u0301' : '\u0303');
    return (c == 'I' || c == 'J' || c == 0x12e) && marked(at + 1, true) ? (c == 'I' ? 'i' : c == 'J' ? 'j' : '\u012f') + "\u0307" : null;
  }
  /** Whether a mark above the letter comes next, or a dot above; other marks may stand between. */
  private boolean marked(int i, boolean any) {
    for (int c; i < value.length; i += Character.charCount(c)) { c = codePointAt(i); if (any ? java.util.LocaleData.mark("above", c) : c == 0x307) return true; if (!java.util.LocaleData.mark("between", c)) return false; }
    return false;
  }
  /** Whether the letter before is one with a dot, or an I; marks may stand between. */
  private boolean follows(int i, boolean any) {
    for (int c; i > 0; i -= Character.charCount(c)) { c = codePointBefore(i); if (any ? java.util.LocaleData.mark("dotted", c) : c == 'I') return true; if (!java.util.LocaleData.mark("between", c)) return false; }
    return false;
  }
  /** Whether there is something that carries the marks before a place. */
  private boolean based(int i) {
    int t = Character.NON_SPACING_MARK;
    while (i > 0 && (t == Character.NON_SPACING_MARK || t == Character.ENCLOSING_MARK)) { int c = codePointBefore(i); i -= Character.charCount(c); t = Character.getType(c); }
    return t != Character.NON_SPACING_MARK && t < Character.SPACE_SEPARATOR && t != Character.ENCLOSING_MARK;
  }
  /** Whether a sigma is at the end of a word: there it has another small form. */
  private boolean lastSigma(int at) {
    for (int i = at; ; ) {
      if (i == 0) return false;
      int c = codePointBefore(i);
      i -= Character.charCount(c);
      // Java counts a pair of surrogates only at the start of a text. An iota below a letter counts, but not alone.
      if (c == 0x345 ? based(i) : Unicode.cased(c)) { if (c > 0xffff && i > 0) return false; break; }
      if (!Unicode.ignorable(c)) return false;
    }
    for (int i = at + 1; i < value.length; ) { int c = codePointAt(i); i += Character.charCount(c); if (c == 0x345 || Unicode.cased(c)) return false; if (!Unicode.ignorable(c)) return true; }
    return true;
  }
  public String toUpperCase() { return first('a') == value.length ? this : upper(Locale.getDefault()); }
  public String toUpperCase(Locale locale) { if (locale == null) throw new NullPointerException(); return first('a') == value.length ? this : upper(locale); }
  private String upper(Locale l) {
    String p = plain('a', 'i', -32, l);
    if (p != null) return p;
    StringBuilder b = new StringBuilder(value.length);
    int rules = rules(l), i = 0;
    // Java looks at the marks only behind the first letter that has another capital one.
    if (rules == 2) while (!Character.isSurrogate(value[i]) && value[i] != 0x130 && Unicode.upper(value[i]).equals(String.valueOf(value[i]))) if (++i == value.length) return this;
    b.append(value, 0, i);
    while (i < value.length) {
      int c = Character.codePointAt(value, i, value.length);
      if (rules == 1 && c == 'i') b.append('\u0130');
      else if (rules == 2 && c == 0x307 && follows(i, true)) { }
      else if (c < 128) b.append((char) Character.toUpperCase(c)); else b.append(Unicode.upper(c));
      i += Character.charCount(c);
    }
    String r = b.toString();
    return r.equals(this) ? this : r;
  }
  public String trim() {
    int a = 0, b = value.length;
    while (a < b && value[a] <= ' ') a++;
    while (a < b && value[b - 1] <= ' ') b--;
    return substring(a, b);
  }
  public String strip() { return stripLeading().stripTrailing(); }
  public String stripLeading() { int a = 0; while (a < value.length && Character.isWhitespace(value[a])) a++; return substring(a); }
  public String stripTrailing() { int b = value.length; while (b > 0 && Character.isWhitespace(value[b - 1])) b--; return substring(0, b); }
  public boolean isBlank() { for (char c : value) if (!Character.isWhitespace(c)) return false; return true; }
  public String repeat(int n) {
    if (n < 0) throw new IllegalArgumentException("count is negative: " + n);
    StringBuilder b = new StringBuilder(value.length * n);
    for (int i = 0; i < n; i++) b.append(this);
    return b.toString();
  }
  public String indent(int n) {
    if (isEmpty()) return "";
    StringBuilder b = new StringBuilder();
    for (Iterator<String> i = lineList().iterator(); i.hasNext(); ) {
      String l = i.next();
      if (n > 0) b.append(" ".repeat(n)).append(l);
      else { int k = 0; while (k < -n && k < l.length() && Character.isWhitespace(l.charAt(k))) k++; b.append(l, k, l.length()); }
      b.append('\n');
    }
    return b.toString();
  }
  List<String> lineList() {
    List<String> r = new ArrayList<>();
    int a = 0;
    for (int i = 0; i < value.length; i++) {
      if (value[i] != '\n' && value[i] != '\r') continue;
      r.add(substring(a, i));
      if (value[i] == '\r' && i + 1 < value.length && value[i + 1] == '\n') i++;
      a = i + 1;
    }
    if (a < value.length) r.add(substring(a));
    return r;
  }
  public Stream<String> lines() { return lineList().stream(); }
  public IntStream chars() { int[] v = new int[value.length]; for (int i = 0; i < v.length; i++) v[i] = value[i]; return IntStream.of(v); }
  public IntStream codePoints() {
    int[] v = new int[codePointCount(0, value.length)];
    for (int i = 0, k = 0; i < value.length; k++) { v[k] = Character.codePointAt(value, i, value.length); i += Character.charCount(v[k]); }
    return IntStream.of(v);
  }

  public String toString() { return this; }
  public char[] toCharArray() { return Native.sub(value, 0, value.length); }
  public String intern() { return Native.intern(this); }

  public static String valueOf(Object obj) { return obj == null ? "null" : obj.toString(); }
  public static String valueOf(char[] data) { return new String(data); }
  public static String valueOf(char[] data, int off, int n) { return new String(data, off, n); }
  public static String copyValueOf(char[] data) { return new String(data); }
  public static String valueOf(boolean v) { return v ? "true" : "false"; }
  public static String valueOf(char c) { return new String(new char[] {c}, true); }
  public static String valueOf(int i) { return Integer.toString(i); }
  public static String valueOf(long i) { return Long.toString(i); }
  public static String valueOf(float i) { return Float.toString(i); }
  public static String valueOf(double i) { return Double.toString(i); }
  public static String format(String format, Object... args) { return new java.util.Formatter().format(format, args).toString(); }
  public static String format(Locale l, String format, Object... args) { return new java.util.Formatter(l).format(format, args).toString(); }
  public String formatted(Object... args) { return format(this, args); }
  public static String join(CharSequence delimiter, CharSequence... elements) {
    StringBuilder b = new StringBuilder();
    for (int i = 0; i < elements.length; i++) { if (i > 0) b.append(delimiter); b.append(elements[i]); }
    return b.toString();
  }
  public static String join(CharSequence delimiter, Iterable<? extends CharSequence> elements) {
    StringBuilder b = new StringBuilder();
    boolean first = true;
    for (CharSequence p : elements) { if (!first) b.append(delimiter); first = false; b.append(p); }
    return b.toString();
  }
  public int codePointBefore(int i) { if (i < 1 || i > value.length) throw new StringIndexOutOfBoundsException("Index " + i + " out of bounds for length " + value.length); return Character.codePointBefore(value, i); }
  public int offsetByCodePoints(int i, int n) { return Character.offsetByCodePoints(this, i, n); }
  public boolean contentEquals(StringBuffer sb) { return contentEquals((CharSequence) sb); }
  public <R> R transform(java.util.function.Function<? super String, ? extends R> f) { return f.apply(this); }
  public static String copyValueOf(char[] data, int off, int n) { return new String(data, off, n); }
}
