package java.nio.charset;

import java.io.UnsupportedEncodingException;

public final class Charset implements Comparable<Charset> {
  private final String name;
  private final int kind; // 0 UTF-8, 1 Latin-1, 2 ASCII, 3 UTF-16 big endian, 4 UTF-16 little endian, 5 UTF-16 with mark
  Charset(String name, int kind) { this.name = name; this.kind = kind; }

  public static Charset defaultCharset() { return StandardCharsets.UTF_8; }
  private static Charset find(String s) {
    String n = s.toUpperCase();
    if (n.equals("UTF-8") || n.equals("UTF8")) return StandardCharsets.UTF_8;
    if (n.equals("ISO-8859-1") || n.equals("ISO8859_1") || n.equals("LATIN1") || n.equals("ISO8859-1")) return StandardCharsets.ISO_8859_1;
    if (n.equals("US-ASCII") || n.equals("ASCII")) return StandardCharsets.US_ASCII;
    if (n.equals("UTF-16BE")) return StandardCharsets.UTF_16BE;
    if (n.equals("UTF-16LE")) return StandardCharsets.UTF_16LE;
    if (n.equals("UTF-16")) return StandardCharsets.UTF_16;
    return null;
  }
  public static Charset forName(String s) { Charset c = find(s); if (c == null) throw new UnsupportedCharsetException(s); return c; }
  public static Charset named(String s) throws UnsupportedEncodingException { Charset c = find(s); if (c == null) throw new UnsupportedEncodingException(s); return c; }
  public static boolean isSupported(String s) { return find(s) != null; }
  public String name() { return name; }
  public String displayName() { return name; }
  public String toString() { return name; }
  public int compareTo(Charset o) { return name.compareToIgnoreCase(o.name); }
  public boolean utf8() { return kind == 0; }
  public CharsetDecoder newDecoder() { return new CharsetDecoder(this); }
  public CharsetEncoder newEncoder() { return new CharsetEncoder(this); }
  /** The last character that it has. */
  int last() { return kind == 1 ? 255 : kind == 2 ? 127 : 0xffff; }

  public boolean latin1() { return kind == 1; }
  /** The most bytes that one character takes. */
  public int most() { return kind == 0 ? 3 : kind <= 2 ? 1 : kind == 5 ? 4 : 2; }
  /**
   * Encodes characters until the end, or until the next one does not fit. `at[0]` is the place in `b`, and `at[1]` says whether
   * something was written before. Returns the number of characters. A high surrogate at the end remains, unless this is `last`.
   */
  public int encode(char[] c, int from, int to, byte[] b, int[] at, boolean last) {
    int i = from, n = at[0], end = b.length;
    if (kind == 5 && at[1] == 0 && from < to) { if (end - n < 2) return 0; b[n++] = (byte) 0xfe; b[n++] = (byte) 0xff; }
    at[1] = 1;
    while (i < to) {
      if (kind == 1 && n == end) break;
      int x = c[i], k = 1;
      if (x < 0x80 && kind < 3) { if (n == end) break; b[n++] = (byte) x; i++; continue; }
      boolean bad = false;
      if (x >= 0xd800 && x < 0xe000) {
        if (x >= 0xdc00) bad = true;
        else if (i + 1 == to) { if (!last) break; bad = true; }
        else if (Character.isLowSurrogate(c[i + 1])) { x = Character.toCodePoint(c[i], c[i + 1]); k = 2; }
        else bad = true;
      }
      if (kind >= 3) {
        if (end - n < 2 * k) break;
        for (int j = 0; j < k; j++) { int y = bad ? 0xfffd : c[i + j]; b[n++] = (byte) (kind == 4 ? y : y >> 8); b[n++] = (byte) (kind == 4 ? y >> 8 : y); }
      } else if (bad || kind > 0 && x >= (kind == 1 ? 256 : 128)) { if (n == end) break; b[n++] = '?'; }
      else if (kind > 0) { if (n == end) break; b[n++] = (byte) x; }
      else if (x < 0x800) { if (end - n < 2) break; b[n++] = (byte) (0xc0 | x >> 6); b[n++] = (byte) (0x80 | x & 63); }
      else if (x < 0x10000) { if (end - n < 3) break; b[n++] = (byte) (0xe0 | x >> 12); b[n++] = (byte) (0x80 | x >> 6 & 63); b[n++] = (byte) (0x80 | x & 63); }
      else { if (end - n < 4) break; b[n++] = (byte) (0xf0 | x >> 18); b[n++] = (byte) (0x80 | x >> 12 & 63); b[n++] = (byte) (0x80 | x >> 6 & 63); b[n++] = (byte) (0x80 | x & 63); }
      i += k;
    }
    at[0] = n;
    return i - from;
  }
  public byte[] encode(char[] v, int off, int n) {
    if (kind == 0) return new String(v, off, n).getBytes();
    byte[] b = new byte[(kind <= 2 ? 1 : 2) * n + (kind == 5 && n > 0 ? 2 : 0)];
    int[] at = new int[2];
    encode(v, off, off + n, b, at, true);
    return at[0] == b.length ? b : java.util.Arrays.copyOf(b, at[0]);
  }
  public char[] decode(byte[] b, int off, int n) {
    if (kind == 0) return new String(b, off, n).toCharArray();
    if (kind <= 2) { char[] v = new char[n]; for (int i = 0; i < n; i++) { v[i] = (char) (b[off + i] & 0xff); if (kind == 2 && v[i] > 127) v[i] = '\ufffd'; } return v; }
    boolean little = kind == 4;
    if (kind == 5 && n >= 2) {
      int x = b[off] & 0xff, y = b[off + 1] & 0xff;
      if (x == 0xfe && y == 0xff || x == 0xff && y == 0xfe) { little = x == 0xff; off += 2; n -= 2; }
    }
    char[] v = new char[n / 2];
    for (int i = 0; i < v.length; i++) { int x = b[off + 2 * i] & 0xff, y = b[off + 2 * i + 1] & 0xff; v[i] = (char) (little ? y << 8 | x : x << 8 | y); }
    return v;
  }
}
