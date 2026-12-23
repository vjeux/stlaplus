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

  public byte[] encode(char[] v, int off, int n) {
    if (kind == 0) return new String(v, off, n).getBytes();
    if (kind <= 2) { byte[] b = new byte[n]; int max = kind == 1 ? 256 : 128; for (int i = 0; i < n; i++) b[i] = v[off + i] < max ? (byte) v[off + i] : (byte) '?'; return b; }
    int at = kind == 5 ? 2 : 0;
    byte[] b = new byte[2 * n + at];
    if (at > 0) { b[0] = (byte) 0xfe; b[1] = (byte) 0xff; }
    for (int i = 0; i < n; i++) { char c = v[off + i]; b[at++] = (byte) (kind == 4 ? c : c >> 8); b[at++] = (byte) (kind == 4 ? c >> 8 : c); }
    return b;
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
