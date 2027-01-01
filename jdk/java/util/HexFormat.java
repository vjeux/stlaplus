package java.util;

import java.io.IOException;
import java.io.UncheckedIOException;

/** Bytes and numbers as hexadecimal digits, and back. */
public final class HexFormat {
  private static final HexFormat PLAIN = new HexFormat(false, "", "", "");
  private final boolean up;
  private final String delimiter, prefix, suffix;
  private HexFormat(boolean up, String delimiter, String prefix, String suffix) { this.up = up; this.delimiter = Objects.requireNonNull(delimiter, "delimiter"); this.prefix = Objects.requireNonNull(prefix, "prefix"); this.suffix = Objects.requireNonNull(suffix, "suffix"); }
  public static HexFormat of() { return PLAIN; }
  public static HexFormat ofDelimiter(String delimiter) { return new HexFormat(false, delimiter, "", ""); }
  public HexFormat withDelimiter(String delimiter) { return new HexFormat(up, delimiter, prefix, suffix); }
  public HexFormat withPrefix(String prefix) { return new HexFormat(up, delimiter, prefix, suffix); }
  public HexFormat withSuffix(String suffix) { return new HexFormat(up, delimiter, prefix, suffix); }
  public HexFormat withUpperCase() { return new HexFormat(true, delimiter, prefix, suffix); }
  public HexFormat withLowerCase() { return new HexFormat(false, delimiter, prefix, suffix); }
  public String delimiter() { return delimiter; }
  public String prefix() { return prefix; }
  public String suffix() { return suffix; }
  public boolean isUpperCase() { return up; }

  public String formatHex(byte[] bytes) { return formatHex(bytes, 0, bytes.length); }
  public String formatHex(byte[] bytes, int fromIndex, int toIndex) {
    Objects.requireNonNull(bytes, "bytes"); Objects.checkFromToIndex(fromIndex, toIndex, bytes.length); long n = toIndex - fromIndex, size = n == 0 ? 0 : n * (prefix.length() + 2L + suffix.length()) + (n - 1) * delimiter.length();
    if (size > Integer.MAX_VALUE) throw new OutOfMemoryError("String size is too large: " + size); StringBuilder s = new StringBuilder((int) size); write(s, bytes, fromIndex, toIndex); return s.toString();
  }
  public <A extends Appendable> A formatHex(A out, byte[] bytes) { return formatHex(out, bytes, 0, bytes.length); }
  public <A extends Appendable> A formatHex(A out, byte[] bytes, int fromIndex, int toIndex) { Objects.requireNonNull(out, "out"); Objects.requireNonNull(bytes, "bytes"); Objects.checkFromToIndex(fromIndex, toIndex, bytes.length); write(out, bytes, fromIndex, toIndex); return out; }
  private void write(Appendable s, byte[] b, int from, int to) {
    try { for (int i = from; i < to; i++) { if (i > from) s.append(delimiter); s.append(prefix); toHexDigits(s, b[i]); s.append(suffix); } } catch (IOException e) { throw new UncheckedIOException(e.getMessage(), e); }
  }

  public byte[] parseHex(CharSequence string) { return parseHex(string, 0, string.length()); }
  public byte[] parseHex(CharSequence string, int fromIndex, int toIndex) {
    Objects.requireNonNull(string, "string"); Objects.checkFromToIndex(fromIndex, toIndex, string.length()); if (fromIndex != 0 || toIndex != string.length()) string = string.subSequence(fromIndex, toIndex); int n = string.length(); if (n == 0) return new byte[0];
    long one = prefix.length() + 2L + suffix.length(), step = one + delimiter.length();
    if (step == 2) { if ((n & 1) != 0) throw new IllegalArgumentException("string length not even: " + n); } else if ((n - one) % step != 0) throw new IllegalArgumentException("extra or missing delimiters or values consisting of prefix, two hexadecimal digits, and suffix");
    // Java looks at both ends first, and then at the digits and what is between them in turns.
    byte[] r = new byte[(int) ((n - one) / step) + 1]; String between = suffix + delimiter + prefix; literal(string, 0, prefix); literal(string, n - suffix.length(), suffix);
    for (int i = 0, at = prefix.length(); i < r.length; i++) { if (i > 0) { literal(string, at, between); at += between.length(); } r[i] = (byte) (fromHexDigit(string.charAt(at)) << 4 | fromHexDigit(string.charAt(at + 1))); at += 2; }
    return r;
  }
  public byte[] parseHex(char[] chars, int fromIndex, int toIndex) { Objects.requireNonNull(chars, "chars"); Objects.checkFromToIndex(fromIndex, toIndex, chars.length); return parseHex(new String(chars, fromIndex, toIndex - fromIndex)); }
  private static void literal(CharSequence s, int at, String want) {
    for (int i = 0; i < want.length(); i++) if (s.charAt(at + i) != want.charAt(i)) throw new IllegalArgumentException("found: \"" + s.subSequence(at, at + want.length()) + "\", expected: \"" + want + "\", index: " + at + " ch: " + (int) s.charAt(at + i));
  }

  private char digit(int v) { v &= 15; return (char) (v < 10 ? '0' + v : (up ? 'A' : 'a') - 10 + v); }
  public char toLowHexDigit(int value) { return digit(value); }
  public char toHighHexDigit(int value) { return digit(value >> 4); }
  public <A extends Appendable> A toHexDigits(A out, byte value) {
    Objects.requireNonNull(out, "out"); try { out.append(toHighHexDigit(value)); out.append(toLowHexDigit(value)); return out; } catch (IOException e) { throw new UncheckedIOException(e.getMessage(), e); }
  }
  private String digits(long v, int n) { char[] c = new char[n]; for (int i = n; --i >= 0; v >>>= 4) c[i] = digit((int) v); return new String(c); }
  public String toHexDigits(byte value) { return digits(value, 2); }
  public String toHexDigits(char value) { return digits(value, 4); }
  public String toHexDigits(short value) { return digits(value, 4); }
  public String toHexDigits(int value) { return digits(value, 8); }
  public String toHexDigits(long value) { return digits(value, 16); }
  public String toHexDigits(long value, int digits) { if (digits < 0 || digits > 16) throw new IllegalArgumentException("number of digits: " + digits); return digits(value, digits); }

  private static int value(int c) { return c >= '0' && c <= '9' ? c - '0' : c >= 'a' && c <= 'f' ? c - 'a' + 10 : c >= 'A' && c <= 'F' ? c - 'A' + 10 : -1; }
  public static boolean isHexDigit(int ch) { return value(ch) >= 0; }
  public static int fromHexDigit(int ch) { int v = value(ch); if (v < 0) throw new NumberFormatException("not a hexadecimal digit: \"" + (char) ch + "\" = " + ch); return v; }
  private static long number(CharSequence s, int from, int to, int most) { Objects.checkFromToIndex(from, to, s.length()); if (to - from > most) throw new IllegalArgumentException("string length greater than " + most + ": " + (to - from)); long v = 0; for (int i = from; i < to; i++) v = v << 4 | fromHexDigit(s.charAt(i)); return v; }
  public static int fromHexDigits(CharSequence string) { return fromHexDigits(string, 0, string.length()); }
  public static int fromHexDigits(CharSequence string, int fromIndex, int toIndex) { Objects.requireNonNull(string, "string"); return (int) number(string, fromIndex, toIndex, 8); }
  public static long fromHexDigitsToLong(CharSequence string) { return fromHexDigitsToLong(string, 0, string.length()); }
  public static long fromHexDigitsToLong(CharSequence string, int fromIndex, int toIndex) { Objects.requireNonNull(string, "string"); return number(string, fromIndex, toIndex, 16); }

  @Override public boolean equals(Object o) { if (this == o) return true; if (!(o instanceof HexFormat)) return false; HexFormat f = (HexFormat) o; return up == f.up && delimiter.equals(f.delimiter) && prefix.equals(f.prefix) && suffix.equals(f.suffix); }
  @Override public int hashCode() { return 31 * Objects.hash(delimiter, prefix, suffix) + Boolean.hashCode(up); }
  @Override public String toString() { return "uppercase: " + up + ", delimiter: \"" + delimiter + "\", prefix: \"" + prefix + "\", suffix: \"" + suffix + "\""; }
}
