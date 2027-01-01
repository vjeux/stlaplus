package java.nio.charset;

import java.io.UnsupportedEncodingException;

public final class Charset implements Comparable<Charset> {
  /** What happens to a part that is broken: a mark takes its place, it is left out, or it ends the work. */
  public static final int REPLACE = 0, IGNORE = 1, REPORT = 2;

  /** UTF-8, Latin-1, ASCII, UTF-16 with the high byte first, the low one first, and with a mark; then the same with the low byte first by default. */
  private static final int UTF8 = 0, LATIN1 = 1, ASCII = 2, BIG16 = 3, LITTLE16 = 4, MARK16 = 5, LITTLE_MARK16 = 6;
  /** UTF-8 of surrogates, UTF-32, a table, a table where some characters join the next one, and one that finds out which of three Japanese sets it has. */
  private static final int CESU8 = 7, BIG32 = 8, LITTLE32 = 9, ANY32 = 10, BIG_MARK32 = 11, LITTLE_MARK32 = 12, TABLE = 13, ISCII = 14, JAPANESE = 15;

  private final String name, old; // `old` is what readers and writers call it
  private final int kind;
  private final int most;
  private String mark = "3f"; // what stands for a character that it does not have
  private String[] aliases;
  private Table table;
  private boolean early = true; // whether it belongs to the inner part of Java
  Charset(String name, int kind, String old) { this.name = name; this.kind = kind; this.old = old; most = kind == UTF8 ? 3 : kind <= ASCII ? 1 : kind == MARK16 ? 4 : 2; }
  /** From a line of the table with all names. */
  private Charset(String[] p) {
    name = p[0];
    old = p[1];
    early = p[2].equals("base");
    mark = p[3];
    most = Integer.parseInt(p[4]);
    aliases = p[5].isEmpty() ? new String[0] : p[5].split(" ");
    int k = (" x-UTF-16LE-BOM CESU-8 UTF-32BE UTF-32LE UTF-32 X-UTF-32BE-BOM X-UTF-32LE-BOM ").indexOf(" " + name + " ");
    kind = k >= 0 ? k == 0 ? LITTLE_MARK16 : k == 15 ? CESU8 : k == 22 ? BIG32 : k == 31 ? LITTLE32 : k == 40 ? ANY32 : k == 47 ? BIG_MARK32 : LITTLE_MARK32 : name.equals("x-ISCII91") ? ISCII : name.equals("x-JISAutoDetect") ? JAPANESE : TABLE;
  }
  /** Whether a text in ASCII is written as it is. Then it needs no table, and unpacking that takes longer than all of a small run. All sets of the inner part that have one are so, but for these two. */
  private boolean plain() { return kind == TABLE && early && table == null && !name.equals("x-JIS0208") && !name.equals("JIS_X0212-1990"); }
  private synchronized Table table() { if (table == null) table = new Table(name, bytes(mark)); return table; }
  private static byte[] bytes(String s) { byte[] b = new byte[s.length() / 2]; for (int i = 0; i < b.length; i++) b[i] = (byte) Integer.parseInt(s.substring(2 * i, 2 * i + 2), 16); return b; }

  private static Charset usual;
  /** What `file.encoding` said at the start of the program. */
  public static Charset defaultCharset() {
    if (usual == null) { Charset c = early(System.first("file.encoding")); usual = c == null ? StandardCharsets.UTF_8 : c; }
    return usual;
  }
  /** A set that Java can use while it starts, or null. */
  public static Charset early(String s) { Charset c = s != null && legal(s) ? find(s) : null; return c != null && c.early ? c : null; }
  private static final String[] ALIASES = {
    " utf-8 utf8 unicode-1-1-utf-8 ",
    " iso-8859-1 iso_8859_1 latin1 l1 ibm-819 csisolatin1 819 ibm819 iso8859_1 iso_8859-1:1987 iso_8859-1 8859_1 iso8859-1 cp819 iso-ir-100 ",
    " us-ascii iso-ir-6 ansi_x3.4-1986 iso_646.irv:1991 ascii iso646-us us ibm367 cp367 csascii 646 iso_646.irv:1983 ansi_x3.4-1968 ascii7 ",
    " utf-16be utf_16be iso-10646-ucs-2 x-utf-16be unicodebigunmarked ", " utf-16le utf_16le x-utf-16le unicodelittleunmarked ", " utf-16 utf_16 utf16 unicode unicodebig "};
  private static Charset basic(int i) { return i == 0 ? StandardCharsets.UTF_8 : i == 1 ? StandardCharsets.ISO_8859_1 : i == 2 ? StandardCharsets.US_ASCII : i == 3 ? StandardCharsets.UTF_16BE : i == 4 ? StandardCharsets.UTF_16LE : StandardCharsets.UTF_16; }
  private static java.util.Map<String, Charset> others;
  /** The sets that come from the table, by all of their names in small letters. The six basic ones are there too, with their other names. */
  private static synchronized java.util.Map<String, Charset> others() {
    if (others == null) {
      java.util.Map<String, Charset> m = new java.util.HashMap<>();
      for (String l : Table.names()) {
        Charset c = new Charset(l.split("\t", -1));
        for (int i = 0; i < ALIASES.length; i++) if (ALIASES[i].startsWith(" " + small(c.name) + " ")) { basic(i).aliases = c.aliases; c = basic(i); }
        m.put(small(c.name), c);
        for (String a : c.aliases) m.put(small(a), c);
      }
      others = m;
    }
    return others;
  }
  private static String small(String s) { char[] c = s.toCharArray(); for (int i = 0; i < c.length; i++) if (c[i] >= 'A' && c[i] <= 'Z') c[i] += 32; return new String(c); }
  private static Charset find(String s) {
    s = small(s);
    String n = " " + s + " ";
    for (int i = 0; i < ALIASES.length; i++) if (ALIASES[i].contains(n)) return basic(i);
    return others().get(s);
  }
  private static boolean legal(String s) {
    for (int i = 0; i < s.length(); i++) { char c = s.charAt(i); if (!(c >= 'A' && c <= 'Z' || c >= 'a' && c <= 'z' || c >= '0' && c <= '9' || i > 0 && "-+:_.".indexOf(c) >= 0)) return false; }
    return !s.isEmpty();
  }
  public static Charset forName(String charsetName) {
    if (charsetName == null) throw new IllegalArgumentException("Null charset name");
    if (!legal(charsetName)) throw new IllegalCharsetNameException(charsetName);
    Charset c = find(charsetName);
    if (c == null) throw new UnsupportedCharsetException(charsetName);
    return c;
  }
  public static Charset forName(String charsetName, Charset fallback) { if (charsetName == null) throw new IllegalArgumentException("Null charset name"); Charset c = legal(charsetName) ? find(charsetName) : null; return c == null ? fallback : c; }
  public static Charset named(String s) throws UnsupportedEncodingException {
    if (s == null) throw new NullPointerException("charsetName");
    Charset c = legal(s) ? find(s) : null;
    if (c == null) throw new UnsupportedEncodingException(s);
    return c;
  }
  public static boolean isSupported(String charsetName) {
    if (charsetName == null) throw new IllegalArgumentException("Null charset name");
    if (!legal(charsetName)) throw new IllegalCharsetNameException(charsetName);
    return find(charsetName) != null;
  }
  public static java.util.SortedMap<String, Charset> availableCharsets() {
    java.util.TreeMap<String, Charset> m = new java.util.TreeMap<>(String.CASE_INSENSITIVE_ORDER);
    for (int i = 0; i < ALIASES.length; i++) m.put(basic(i).name, basic(i));
    for (Charset c : others().values()) m.put(c.name, c);
    return java.util.Collections.unmodifiableSortedMap(m);
  }
  public java.util.Set<String> aliases() { others(); return java.util.Collections.unmodifiableSet(new java.util.LinkedHashSet<>(java.util.Arrays.asList(aliases == null ? new String[0] : aliases))); }
  public boolean isRegistered() { return !name.startsWith("X-") && !name.startsWith("x-"); }
  public boolean canEncode() { return !mark.equals("-"); }
  public String name() { return name; }
  public String displayName() { return name; }
  /** The name that readers and writers give. */
  public String old() { return old; }
  public String toString() { return name; }
  public int hashCode() { return name.hashCode(); }
  public boolean equals(Object ob) { return ob instanceof Charset && name.equals(((Charset) ob).name); }
  public int compareTo(Charset that) { return name.compareToIgnoreCase(that.name); }
  public CharsetDecoder newDecoder() { return new CharsetDecoder(this); }
  public CharsetEncoder newEncoder() { if (!canEncode()) throw new UnsupportedOperationException(); return new CharsetEncoder(this); }
  /** Whether it has a character that is not half of a pair. */
  boolean has(char c) { return kind == LATIN1 ? c < 256 : kind == ASCII ? c < 128 : kind < TABLE || table().has(c); }

  public boolean latin1() { return kind == LATIN1; }
  public boolean utf8() { return kind == UTF8; }
  /** The most bytes that one character takes. */
  public int most() { return most; }
  /** Whether the end of a text needs more bytes. */
  public boolean unfinished(int[] at) { return kind >= TABLE && at[1] != 0 && table().unfinished(at[1]); }

  /**
   * Encodes characters until the end, or until the next one does not fit. `at[0]` is the place in `b`, and `at[1]` says whether
   * something was written before. Returns the number of characters. A high surrogate at the end remains, unless this is `last`.
   * `bad` is for half a surrogate pair, `none` for characters that this set does not have. If one of them ends the work, `at[2]` is
   * the number of its chars, below zero for the second kind.
   */
  public int encode(char[] c, int from, int to, byte[] b, int[] at, boolean last, int bad, int none) { return encode(c, from, to, b, at, last, last, bad, none); }
  /** `closes`: whether the end of the text gets what belongs there. */
  int encode(char[] c, int from, int to, byte[] b, int[] at, boolean last, boolean closes, int bad, int none) {
    if (plain() && at[1] == 0) {
      int i = from, n = at[0];
      while (i < to && n < b.length && c[i] < 128) b[n++] = (byte) c[i++];
      if (i == to || n == b.length && c[i] < 128) { at[0] = n; at[2] = 0; return i - from; }
    }
    if (kind >= CESU8) return kind >= TABLE ? table().encode(c, from, to, b, at, last, closes, bad, none) : wide(c, from, to, b, at, last, bad);
    int i = from, n = at[0], end = b.length;
    at[2] = 0;
    if (kind >= MARK16 && at[1] == 0 && from < to) { if (end - n < 2) return 0; b[n++] = (byte) (kind == MARK16 ? 0xfe : 0xff); b[n++] = (byte) (kind == MARK16 ? 0xff : 0xfe); }
    at[1] = 1;
    while (i < to) {
      if (kind == LATIN1 && n == end) break;
      int x = c[i], k = 1;
      if (x < 0x80 && kind <= ASCII) { if (n == end) break; b[n++] = (byte) x; i++; continue; }
      boolean broken = false;
      if (x >= 0xd800 && x < 0xe000) {
        if (x >= 0xdc00) broken = true;
        else if (i + 1 == to) { if (!last) break; broken = true; }
        else if (Character.isLowSurrogate(c[i + 1])) { x = Character.toCodePoint(c[i], c[i + 1]); k = 2; }
        else broken = true;
      }
      boolean unknown = !broken && (kind == LATIN1 && x > 255 || kind == ASCII);
      int how = broken ? bad : unknown ? none : REPLACE;
      if (how == REPORT) { at[2] = broken ? k : -k; break; }
      if (how == IGNORE) { i += k; continue; }
      if (kind >= BIG16) {
        if (end - n < 2 * k) break;
        boolean little = kind == LITTLE16 || kind == LITTLE_MARK16;
        for (int j = 0; j < k; j++) { int y = broken ? 0xfffd : c[i + j]; b[n++] = (byte) (little ? y : y >> 8); b[n++] = (byte) (little ? y >> 8 : y); }
      } else if (broken || unknown) { if (n == end) break; b[n++] = '?'; }
      else if (kind == LATIN1) { if (n == end) break; b[n++] = (byte) x; }
      else if (x < 0x800) { if (end - n < 2) break; b[n++] = (byte) (0xc0 | x >> 6); b[n++] = (byte) (0x80 | x & 63); }
      else if (x < 0x10000) { if (end - n < 3) break; b[n++] = (byte) (0xe0 | x >> 12); b[n++] = (byte) (0x80 | x >> 6 & 63); b[n++] = (byte) (0x80 | x & 63); }
      else { if (end - n < 4) break; b[n++] = (byte) (0xf0 | x >> 18); b[n++] = (byte) (0x80 | x >> 12 & 63); b[n++] = (byte) (0x80 | x >> 6 & 63); b[n++] = (byte) (0x80 | x & 63); }
      i += k;
    }
    at[0] = n;
    return i - from;
  }
  /** The same for CESU-8 and UTF-32. */
  private int wide(char[] c, int from, int to, byte[] b, int[] at, boolean last, int bad) {
    int i = from, n = at[0], end = b.length;
    boolean little = kind == LITTLE32 || kind == LITTLE_MARK32;
    at[2] = 0;
    if (kind >= BIG_MARK32 && at[1] == 0 && from < to) { if (end - n < 4) return 0; four(b, n, 0xfeff, little); n += 4; }
    at[1] = 1;
    while (i < to) {
      int x = c[i], k = 1;
      boolean broken = false;
      if (x >= 0xd800 && x < 0xe000) {
        if (x >= 0xdc00) broken = true;
        else if (i + 1 == to) { if (!last) break; broken = true; }
        else if (Character.isLowSurrogate(c[i + 1])) { x = Character.toCodePoint(c[i], c[i + 1]); k = 2; }
        else broken = true;
      }
      if (broken && bad == REPORT) { at[2] = k; break; }
      if (broken && bad == IGNORE) { i += k; continue; }
      if (kind != CESU8) { if (end - n < 4) break; four(b, n, broken ? 0xfffd : x, little); n += 4; }
      else if (broken || x < 0x80) { if (n == end) break; b[n++] = (byte) (broken ? '?' : x); }
      else if (x < 0x800) { if (end - n < 2) break; b[n++] = (byte) (0xc0 | x >> 6); b[n++] = (byte) (0x80 | x & 63); }
      else { if (end - n < 3 * k) break; for (int j = i; j < i + k; j++) { b[n++] = (byte) (0xe0 | c[j] >> 12); b[n++] = (byte) (0x80 | c[j] >> 6 & 63); b[n++] = (byte) (0x80 | c[j] & 63); } }
      i += k;
    }
    at[0] = n;
    return i - from;
  }
  private static void four(byte[] b, int n, int x, boolean little) { for (int j = 0; j < 4; j++) b[n + j] = (byte) (x >> 8 * (little ? j : 3 - j)); }

  public byte[] encode(char[] v, int off, int n) {
    // Names of files go this way all the time.
    if (kind == LATIN1) { byte[] b = new byte[n]; int i = 0; while (i < n && v[off + i] < 256) { b[i] = (byte) v[off + i]; i++; } if (i == n) return b; }
    if (kind == UTF8) return new String(v, off, n).getBytes(StandardCharsets.UTF_8);
    if (!canEncode()) throw new UnsupportedOperationException();
    byte[] b = new byte[kind <= ASCII ? n : kind < MARK16 ? 2 * n : (int) Math.min((long) n * (kind <= LITTLE_MARK16 ? 2 : most) + (n > 0 ? 8 : 0), Integer.MAX_VALUE - 8)];
    int[] at = new int[3];
    encode(v, off, off + n, b, at, true, REPLACE, REPLACE);
    return at[0] == b.length ? b : java.util.Arrays.copyOf(b, at[0]);
  }
  /** All of a text, or the exception of `Files.writeString`: UTF-8 and Latin-1 call every character that they can't write unmappable. */
  public byte[] strict(String s) throws CharacterCodingException {
    if (!canEncode()) throw new UnsupportedOperationException();
    char[] c = s.toCharArray();
    byte[] b = new byte[(int) Math.min((long) c.length * most + 8, Integer.MAX_VALUE - 8)];
    int[] at = new int[3];
    encode(c, 0, c.length, b, at, true, REPORT, REPORT);
    if (at[2] != 0) { if (kind <= LATIN1) throw new UnmappableCharacterException(1); throw failure(at[2]); }
    return java.util.Arrays.copyOf(b, at[0]);
  }
  /** The exception for a result below or above zero of `encode`. */
  public static CharacterCodingException failure(int n) { return n < 0 ? new UnmappableCharacterException(-n) : new MalformedInputException(n); }

  /** The exception for a result above zero of `decode`. */
  public static CharacterCodingException broken(int n) { return n >= 16 ? new UnmappableCharacterException(n - 16) : new MalformedInputException(n); }

  private static int unit(byte[] b, int i, boolean little) { int x = b[i] & 0xff, y = b[i + 1] & 0xff; return little ? y << 8 | x : x << 8 | y; }
  /**
   * Decodes the bytes from `at[0]` to `to`, into `c` from `at[1]` to `end`. A character at the end that is not complete remains, unless this
   * is `last`. A broken part gives one U+FFFD, or what `bad` says, and `none` for bytes that are right but stand for no character. Returns the
   * length of a part that ends the work, and 16 more for the second kind; -1 if there is no room for the next character; and else 0. `at[2]` is what
   * the bytes before mean for the next ones. In UTF-16 that is their order: 0 not known yet, 1 big endian, 2 little endian.
   */
  public int decode(byte[] b, int to, char[] c, int end, int[] at, boolean last, int bad, int none) {
    if (kind >= CESU8) return kind == TABLE ? table().decode(b, to, c, end, at, last, bad, none) : kind == ISCII ? iscii(b, to, c, end, at, last, none) : kind == JAPANESE ? japanese(b, to, c, end, at, last, bad, none) : wide(b, to, c, end, at, last, bad);
    int i = at[0], n = at[1], length = 0;
    while (i < to) {
      int x = b[i] & 0xff, v = x, k = 1; // k bytes give v, or a broken part if v is below zero
      if (kind == UTF8) {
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
      } else if (kind == ASCII) { if (n == end) { length = -1; break; } if (x >= 0x80) v = -1; }
      else if (kind >= BIG16) {
        if (to - i < 2) { if (!last) break; v = -1; }
        else {
          if (kind >= MARK16 && at[2] == 0) { v = unit(b, i, false); at[2] = v == 0xfffe || kind == LITTLE_MARK16 && v != 0xfeff ? 2 : 1; if (v == 0xfffe || v == 0xfeff) { i += 2; continue; } }
          boolean little = kind == LITTLE16 || kind >= MARK16 && at[2] == 2;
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
  /** The same for CESU-8 and UTF-32. */
  private int wide(byte[] b, int to, char[] c, int end, int[] at, boolean last, int bad) {
    int i = at[0], n = at[1], length = 0;
    while (i < to) {
      int x = b[i] & 0xff, left = to - i, k = 1, v = x, size = kind != CESU8 ? 4 : x < 0xc2 || x >= 0xf0 ? 1 : x < 0xe0 ? 2 : 3; // k bytes give v, or a broken part if v is below zero
      if (kind == CESU8) {
        if (x >= 0x80 && size == 1) v = -1;
        else if (size == 2 && left > 1 && n == end) { length = -1; break; } // without room its last byte is not looked at
        else if (size > 1 && left > 1 && ((b[i + 1] & 0xc0) != 0x80 || x == 0xe0 && (b[i + 1] & 0xff) < 0xa0)) v = -1;
        else if (size == 3 && left > 2 && n == end) { length = -1; break; }
        else if (size == 3 && left > 2 && (b[i + 2] & 0xc0) != 0x80) { v = -1; k = 2; }
        else if (left < size) { if (!last) break; v = -1; k = left; }
        else if (size > 1) { k = size; v = size == 2 ? (x & 31) << 6 | b[i + 1] & 63 : (x & 15) << 12 | (b[i + 1] & 63) << 6 | b[i + 2] & 63; }
      } else if (left < 4) { if (!last) break; v = -1; k = left; }
      else {
        k = 4;
        v = x << 24 | (b[i + 1] & 0xff) << 16 | (b[i + 2] & 0xff) << 8 | b[i + 3] & 0xff;
        if (at[2] == 0) {
          at[2] = kind == LITTLE32 || kind == LITTLE_MARK32 || kind == ANY32 && v == 0xfffe0000 ? 2 : 1;
          if (v == (at[2] == 2 ? 0xfffe0000 : 0xfeff)) { i += 4; continue; }
        }
        if (at[2] == 2) v = Integer.reverseBytes(v);
        if (v > 0x10ffff) v = -1;
      }
      if (v < 0 && bad == REPORT) { length = k; break; }
      if (v >= 0 ? end - n < (v < 0x10000 ? 1 : 2) : bad == REPLACE && n == end) { length = -1; break; }
      if (v < 0) { if (bad == REPLACE) c[n++] = '\ufffd'; }
      else if (v < 0x10000) c[n++] = (char) v;
      else { c[n++] = Character.highSurrogate(v); c[n++] = Character.lowSurrogate(v); }
      i += k;
    }
    at[0] = i;
    at[1] = n;
    return length;
  }
  private static final String JOINED = "\u0901\u0950\u0907\u090c\u0908\u0961\u090b\u0960\u093f\u0962\u0940\u0963\u0943\u0944\u0964\u093d";
  /**
   * ISCII. Some characters become another one together with a dot below (E9). After such a one every character waits for the next one, until there
   * is a dot that joins. `at[2]`: 1 after a virama (E8), 2 after EF or F0, which take the next byte with them, and 3 and more for a character that waits.
   */
  private int iscii(byte[] b, int to, char[] c, int end, int[] at, boolean last, int none) {
    int i = at[0], n = at[1], length = 0;
    int[] all = table().first();
    while (i < to) {
      int x = b[i] & 0xff, v = all[x] > 0xffff ? 0xffff : all[x], held = at[2] - 3;
      if (at[2] < 2 && v == 0xffff) {
        if (none == REPORT) { length = 17; break; }
        if (none == REPLACE) { if (n == end) { length = -1; break; } c[n++] = '\ufffd'; }
        i++;
        continue;
      }
      if (at[2] < 2 && JOINED.indexOf(v) % 2 == 0) { at[2] = 3 + v; i++; continue; }
      if (n == end) { length = -1; break; }
      if (at[2] >= 3) {
        int j = JOINED.indexOf(held);
        if (held == 0xfffd) at[2] = 0;
        else if (x == 0xe9 && j % 2 == 0) { held = JOINED.charAt(j + 1); at[2] = 0; }
        else at[2] = 3 + v;
        c[n++] = (char) held;
      } else {
        c[n++] = at[2] == 2 ? '\ufffd' : at[2] == 1 && x == 0xe8 ? '\u200c' : at[2] == 1 && x == 0xe9 ? '\u200d' : (char) v;
        at[2] = at[2] == 2 ? 0 : x == 0xe8 ? 1 : x == 0xef || x == 0xf0 ? 2 : 0;
      }
      i++;
    }
    if (last && i == to && at[2] >= 3) { if (n == end) length = -1; else { c[n++] = (char) (at[2] - 3); at[2] = 0; } }
    at[0] = i;
    at[1] = n;
    return length;
  }
  /** ASCII, until another byte comes. Then the bytes that are there say which set this is: `at[2]` is 1 for ISO-2022-JP, 2 for EUC-JP, 3 for Shift_JIS, and four times the state there. */
  private int japanese(byte[] b, int to, char[] c, int end, int[] at, boolean last, int bad, int none) {
    if (at[2] == 0) {
      for (; at[0] < to && b[at[0]] >= 0 && b[at[0]] != 0x1b; at[0]++) { if (at[1] == end) return -1; c[at[1]++] = (char) b[at[0]]; }
      if (at[0] == to) return 0;
      at[2] = guess(b, at[0], to);
      if (at[2] == 0) { if (!last) return 0; at[2] = 3; }
    }
    int which = at[2] & 3;
    at[2] >>= 2;
    int r = japanese(which).decode(b, to, c, end, at, last, bad, none);
    at[2] = at[2] << 2 | which;
    return r;
  }
  private static Charset japanese(int i) { return find(i == 1 ? "iso-2022-jp" : i == 2 ? "euc-jp" : "shift_jis"); }
  private static int guess(byte[] b, int from, int to) {
    char[] v = new char[to - from], w = new char[to - from];
    int[] at = {from, 0, 0}, by = {from, 0, 0};
    if (japanese(1).decode(b, to, v, v.length, at, false, REPORT, REPORT) == 0) return 1;
    at = new int[] {from, 0, 0};
    if (japanese(2).decode(b, to, v, v.length, at, false, REPORT, REPORT) != 0) return 3;
    if (japanese(3).decode(b, to, w, w.length, by, false, REPORT, REPORT) != 0) return 2;
    if (at[0] != by[0]) return at[0] > by[0] ? 2 : 3;
    if (at[0] == from) return 0; // the beginning of a character decides nothing
    // Both can read it. Two characters that are typical for Japanese decide.
    int hiragana = 0, narrow = 0;
    for (int i = 0; i < at[1]; i++) if (v[i] >= 0x3040 && v[i] <= 0x309f) hiragana++; else if (v[i] >= 0xff65 && v[i] <= 0xff9f) narrow++;
    return hiragana > 1 || narrow > 1 ? 2 : 3;
  }

  /** The most characters that so many bytes give. */
  int chars(int n) { return kind >= BIG16 && kind <= LITTLE_MARK16 ? (n + 1) / 2 : n; }
  public char[] decode(byte[] b, int off, int n) {
    if (kind == LATIN1) { char[] v = new char[n]; for (int i = 0; i < n; i++) v[i] = (char) (b[off + i] & 0xff); return v; }
    if (kind == UTF8) return new String(b, off, n, StandardCharsets.UTF_8).toCharArray();
    char[] v = new char[chars(n)];
    int[] at = {off, 0, 0};
    decode(b, off + n, v, v.length, at, true, REPLACE, REPLACE);
    return at[1] == v.length ? v : java.util.Arrays.copyOf(v, at[1]);
  }
  /** All of a file, or the exception of `Files.readString`. For UTF-8 its number says how many bytes were looked at. */
  public String strict(byte[] b) throws CharacterCodingException {
    char[] v = new char[chars(b.length)];
    int[] at = {0, 0, 0};
    int n = decode(b, b.length, v, v.length, at, true, REPORT, REPORT);
    if (n == 0) return new String(v, 0, at[1]);
    if (kind == UTF8) {
      int x = b[at[0]] & 0xff, left = b.length - at[0];
      n = x >= 0xe0 && x < 0xf0 ? left >= 3 ? 3 : left == 2 && n == 1 ? 2 : 1 : x >= 0xf0 && x < 0xf8 && left >= 4 ? 4 : 1;
    }
    throw broken(n);
  }
}
