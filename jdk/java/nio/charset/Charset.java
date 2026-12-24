package java.nio.charset;

import java.io.UnsupportedEncodingException;

public final class Charset implements Comparable<Charset> {
  /** What happens to a part that is broken: a mark takes its place, it is left out, or it ends the work. */
  public static final int REPLACE = 0, IGNORE = 1, REPORT = 2;

  private final String name, old; // `old` is what readers and writers call it
  private final int kind; // 0 UTF-8, 1 Latin-1, 2 ASCII, 3 UTF-16 big endian, 4 UTF-16 little endian, 5 UTF-16 with mark
  Charset(String name, int kind, String old) { this.name = name; this.kind = kind; this.old = old; }

  public static Charset defaultCharset() { return StandardCharsets.UTF_8; }
  private static final String[] ALIASES = {
    " UTF-8 UTF8 UNICODE-1-1-UTF-8 ",
    " ISO-8859-1 ISO_8859_1 LATIN1 L1 IBM-819 CSISOLATIN1 819 IBM819 ISO8859_1 ISO_8859-1:1987 ISO_8859-1 8859_1 ISO8859-1 CP819 ISO-IR-100 ",
    " US-ASCII ISO-IR-6 ANSI_X3.4-1986 ISO_646.IRV:1991 ASCII ISO646-US US IBM367 CP367 CSASCII DEFAULT 646 ISO_646.IRV:1983 ANSI_X3.4-1968 ASCII7 ",
    " UTF-16BE UTF_16BE ISO-10646-UCS-2 X-UTF-16BE UNICODEBIGUNMARKED ", " UTF-16LE UTF_16LE X-UTF-16LE UNICODELITTLEUNMARKED ", " UTF-16 UTF_16 UTF16 UNICODE UNICODEBIG "};
  private static Charset find(String s) {
    String n = " " + s.toUpperCase() + " ";
    for (int i = 0; i < ALIASES.length; i++) if (ALIASES[i].contains(n))
      return i == 0 ? StandardCharsets.UTF_8 : i == 1 ? StandardCharsets.ISO_8859_1 : i == 2 ? StandardCharsets.US_ASCII : i == 3 ? StandardCharsets.UTF_16BE : i == 4 ? StandardCharsets.UTF_16LE : StandardCharsets.UTF_16;
    return null;
  }
  private static boolean legal(String s) {
    for (int i = 0; i < s.length(); i++) { char c = s.charAt(i); if (!(c >= 'A' && c <= 'Z' || c >= 'a' && c <= 'z' || c >= '0' && c <= '9' || i > 0 && "-+:_.".indexOf(c) >= 0)) return false; }
    return !s.isEmpty();
  }
  public static Charset forName(String s) {
    if (s == null) throw new IllegalArgumentException("Null charset name");
    if (!legal(s)) throw new IllegalCharsetNameException(s);
    Charset c = find(s);
    if (c == null) throw new UnsupportedCharsetException(s);
    return c;
  }
  public static Charset named(String s) throws UnsupportedEncodingException {
    if (s == null) throw new NullPointerException("charsetName");
    Charset c = legal(s) ? find(s) : null;
    if (c == null) throw new UnsupportedEncodingException(s);
    return c;
  }
  public static boolean isSupported(String s) {
    if (s == null) throw new IllegalArgumentException("Null charset name");
    if (!legal(s)) throw new IllegalCharsetNameException(s);
    return find(s) != null;
  }
  public String name() { return name; }
  public String displayName() { return name; }
  /** The name that readers and writers give. */
  public String old() { return old; }
  public String toString() { return name; }
  public int hashCode() { return name.hashCode(); }
  public boolean equals(Object o) { return o instanceof Charset && name.equals(((Charset) o).name); }
  public int compareTo(Charset o) { return name.compareToIgnoreCase(o.name); }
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
   * `bad` is for half a surrogate pair, `none` for characters that this set does not have. If one of them ends the work, `at[2]` is
   * the number of its chars, below zero for the second kind.
   */
  public int encode(char[] c, int from, int to, byte[] b, int[] at, boolean last, int bad, int none) {
    int i = from, n = at[0], end = b.length;
    at[2] = 0;
    if (kind == 5 && at[1] == 0 && from < to) { if (end - n < 2) return 0; b[n++] = (byte) 0xfe; b[n++] = (byte) 0xff; }
    at[1] = 1;
    while (i < to) {
      if (kind == 1 && n == end) break;
      int x = c[i], k = 1;
      if (x < 0x80 && kind < 3) { if (n == end) break; b[n++] = (byte) x; i++; continue; }
      boolean broken = false;
      if (x >= 0xd800 && x < 0xe000) {
        if (x >= 0xdc00) broken = true;
        else if (i + 1 == to) { if (!last) break; broken = true; }
        else if (Character.isLowSurrogate(c[i + 1])) { x = Character.toCodePoint(c[i], c[i + 1]); k = 2; }
        else broken = true;
      }
      boolean unknown = !broken && (kind == 1 || kind == 2) && x > last();
      int how = broken ? bad : unknown ? none : REPLACE;
      if (how == REPORT) { at[2] = broken ? k : -k; break; }
      if (how == IGNORE) { i += k; continue; }
      if (kind >= 3) {
        if (end - n < 2 * k) break;
        for (int j = 0; j < k; j++) { int y = broken ? 0xfffd : c[i + j]; b[n++] = (byte) (kind == 4 ? y : y >> 8); b[n++] = (byte) (kind == 4 ? y >> 8 : y); }
      } else if (broken || unknown) { if (n == end) break; b[n++] = '?'; }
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
    int[] at = new int[3];
    encode(v, off, off + n, b, at, true, REPLACE, REPLACE);
    return at[0] == b.length ? b : java.util.Arrays.copyOf(b, at[0]);
  }
  /** All of a text, or the exception of `Files.writeString`: UTF-8 and Latin-1 call every character that they can't write unmappable. */
  public byte[] strict(String s) throws CharacterCodingException {
    char[] c = s.toCharArray();
    byte[] b = new byte[(int) Math.min((long) c.length * most() + 2, Integer.MAX_VALUE - 8)];
    int[] at = new int[3];
    encode(c, 0, c.length, b, at, true, REPORT, REPORT);
    if (at[2] != 0) { if (kind < 2) throw new UnmappableCharacterException(1); throw failure(at[2]); }
    return java.util.Arrays.copyOf(b, at[0]);
  }
  /** The exception for a result below or above zero of `encode`. */
  public static CharacterCodingException failure(int n) { return n < 0 ? new UnmappableCharacterException(-n) : new MalformedInputException(n); }

  private static int unit(byte[] b, int i, boolean little) { int x = b[i] & 0xff, y = b[i + 1] & 0xff; return little ? y << 8 | x : x << 8 | y; }
  /**
   * Decodes the bytes from `at[0]` to `to`, into `c` from `at[1]` to `end`. A character at the end that is not complete remains, unless this
   * is `last`. A broken part gives one U+FFFD, or what `bad` says. Returns its length if the work ends there, -1 if there is no room
   * for the next character, and else 0. `at[2]` is the
   * order of the bytes in UTF-16: 0 not known yet, 1 big endian, 2 little endian.
   */
  public int decode(byte[] b, int to, char[] c, int end, int[] at, boolean last, int bad) {
    int i = at[0], n = at[1], length = 0;
    while (i < to) {
      int x = b[i] & 0xff, v = x, k = 1; // k bytes give v, or a broken part if v is below zero
      if (kind == 0) {
        if (x >= 0x80) {
          int more = x < 0xc2 ? 0 : x < 0xe0 ? 1 : x < 0xf0 ? 2 : x < 0xf5 ? 3 : 0;
          v = more == 1 ? x & 31 : more == 2 ? x & 15 : x & 7;
          for (; k <= more && i + k < to; k++) {
            int y = b[i + k] & 0xff;
            if (y < (k > 1 ? 0x80 : x == 0xe0 ? 0xa0 : x == 0xf0 ? 0x90 : 0x80) || y > (k == 1 && x == 0xf4 ? 0x8f : 0xbf)) break;
            v = v << 6 | y & 63;
          }
          if (more > 0 && k <= more && i + k == to && !last) break;
          // Without room for the character its last byte is not looked at.
          if (more > 0 && k >= more && i + more < to && end - n < (more == 3 ? 2 : 1)) { length = -1; break; }
          if (more == 0 || k <= more || v >= 0xd800 && v < 0xe000) v = -1;
        }
      } else if (kind == 2) { if (x >= 0x80) v = -1; }
      else if (kind >= 3) {
        if (to - i < 2) { if (!last) break; v = -1; }
        else {
          if (kind == 5 && at[2] == 0) { v = unit(b, i, false); at[2] = v == 0xfffe ? 2 : 1; if (v == 0xfffe || v == 0xfeff) { i += 2; continue; } }
          boolean little = kind == 4 || kind == 5 && at[2] == 2;
          v = unit(b, i, little);
          k = 2;
          if (v >= 0xdc00 && v < 0xe000) v = -1;
          else if (v >= 0xd800 && v < 0xdc00) {
            if (to - i < 4) { if (!last) break; v = -1; k = to - i; }
            else { int w = unit(b, i + 2, little); k = 4; v = w >= 0xdc00 && w < 0xe000 ? Character.toCodePoint((char) v, (char) w) : -1; }
          }
        }
      }
      if (v < 0 && bad == REPORT) { length = k; break; }
      if (n == end && (v >= 0 || bad == REPLACE)) { length = -1; break; }
      if (v < 0) { if (bad == REPLACE) c[n++] = '\ufffd'; }
      else if (v < 0x10000) c[n++] = (char) v;
      else { if (end - n < 2) { length = -1; break; } c[n++] = Character.highSurrogate(v); c[n++] = Character.lowSurrogate(v); }
      i += k;
    }
    at[0] = i;
    at[1] = n;
    return length;
  }
  /** The most characters that so many bytes give. */
  int chars(int n) { return kind <= 2 ? n : (n + 1) / 2; }
  public char[] decode(byte[] b, int off, int n) {
    if (kind == 0) return new String(b, off, n).toCharArray();
    char[] v = new char[chars(n)];
    int[] at = {off, 0, 0};
    decode(b, off + n, v, v.length, at, true, REPLACE);
    return at[1] == v.length ? v : java.util.Arrays.copyOf(v, at[1]);
  }
  /** All of a file, or the exception of `Files.readString`. For UTF-8 its number says how many bytes were looked at. */
  public String strict(byte[] b) throws CharacterCodingException {
    char[] v = new char[chars(b.length)];
    int[] at = {0, 0, 0};
    int n = decode(b, b.length, v, v.length, at, true, REPORT);
    if (n == 0) return new String(v, 0, at[1]);
    if (kind == 0) {
      int x = b[at[0]] & 0xff, left = b.length - at[0];
      n = x >= 0xe0 && x < 0xf0 ? left >= 3 ? 3 : left == 2 && n == 1 ? 2 : 1 : x >= 0xf0 && x < 0xf8 && left >= 4 ? 4 : 1;
    }
    throw new MalformedInputException(n);
  }
}
