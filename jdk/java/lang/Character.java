package java.lang;

/** Classes of characters are exact for ASCII, Latin-1, Greek and Cyrillic; other scripts count as letters. */
public final class Character implements java.io.Serializable, Comparable<Character> {
  public static final char MIN_VALUE = 0, MAX_VALUE = 0xffff;
  public static final int MIN_RADIX = 2, MAX_RADIX = 36, SIZE = 16, BYTES = 2;
  private final char value;
  private static final Character[] CACHE = new Character[128];
  static { for (int i = 0; i < 128; i++) CACHE[i] = new Character((char) i); }

  public Character(char v) { value = v; }
  public static Character valueOf(char v) { return v < 128 ? CACHE[v] : new Character(v); }
  public char charValue() { return value; }
  public String toString() { return String.valueOf(value); }
  public static String toString(char v) { return String.valueOf(v); }
  public static String toString(int c) { return new StringBuilder(2).appendCodePoint(c).toString(); }
  public int hashCode() { return value; }
  public static int hashCode(char v) { return v; }
  public boolean equals(Object o) { return o instanceof Character && ((Character) o).value == value; }
  public int compareTo(Character o) { return value - o.value; }
  public static int compare(char a, char b) { return a - b; }

  public static boolean isDigit(char c) { return isDigit((int) c); }
  public static boolean isDigit(int c) { return c >= '0' && c <= '9' || c >= 0x660 && c <= 0x669 || c >= 0x6f0 && c <= 0x6f9 || c >= 0x966 && c <= 0x96f || c >= 0xff10 && c <= 0xff19; }
  public static boolean isLetter(char c) { return isLetter((int) c); }
  public static boolean isLetter(int c) {
    if (c < 128) return c >= 'a' && c <= 'z' || c >= 'A' && c <= 'Z';
    if (c < 0x100) return c == 0xaa || c == 0xb5 || c == 0xba || c >= 0xc0 && c != 0xd7 && c != 0xf7;
    if (c < 0x2c2) return true;
    if (c < 0x370) return c >= 0x2c6 && c <= 0x2d1 || c >= 0x2e0 && c <= 0x2e4;
    if (c >= 0x2000 && c < 0x2c00) return c >= 0x2100 && c < 0x2150 && letterlike(c) || c == 0x2071 || c == 0x207f || c >= 0x2090 && c <= 0x209c || c == 0x2183 || c == 0x2184;
    if (c >= 0x3000 && c < 0x3041) return c == 0x3005 || c == 0x3006 || c >= 0x3031 && c <= 0x3035 || c == 0x303b || c == 0x303c;
    if (c >= 0xd800 && c < 0xf900) return false;
    if (c >= 0xfe00 && c < 0xfe70 || c >= 0xff00 && c < 0xff21 || c >= 0xffe0 && c < 0x10000) return false;
    return !isDigit(c) && c != 0x37e && c != 0x387 && c != 0x482 && !(c >= 0x483 && c <= 0x489);
  }
  private static boolean letterlike(int c) {
    return c == 0x2102 || c == 0x2107 || c >= 0x210a && c <= 0x2113 || c == 0x2115 || c >= 0x2119 && c <= 0x211d || c == 0x2124 || c == 0x2126 || c == 0x2128
        || c >= 0x212a && c <= 0x212d || c >= 0x212f && c <= 0x2139 || c >= 0x213c && c <= 0x213f || c >= 0x2145 && c <= 0x2149 || c == 0x214e;
  }
  public static boolean isLetterOrDigit(char c) { return isLetter((int) c) || isDigit((int) c); }
  public static boolean isLetterOrDigit(int c) { return isLetter(c) || isDigit(c); }
  public static boolean isAlphabetic(int c) { return isLetter(c); }
  public static boolean isUpperCase(char c) { return c >= 'A' && c <= 'Z' || c >= 128 && toLowerCase(c) != c; }
  public static boolean isLowerCase(char c) { return c >= 'a' && c <= 'z' || c == 0xaa || c == 0xba || c == 0xdf || c >= 128 && toUpperCase(c) != c; }
  public static boolean isUpperCase(int c) { return c < 0x10000 && isUpperCase((char) c); }
  public static boolean isLowerCase(int c) { return c < 0x10000 && isLowerCase((char) c); }
  public static boolean isWhitespace(char c) { return isWhitespace((int) c); }
  public static boolean isWhitespace(int c) {
    return c == ' ' || c >= 9 && c <= 13 || c >= 28 && c <= 31 || c >= 0x1680 && (c == 0x1680 || c >= 0x2000 && c <= 0x200a && c != 0x2007 || c == 0x2028 || c == 0x2029 || c == 0x205f || c == 0x3000);
  }
  public static boolean isSpaceChar(char c) { return c == ' ' || c == 0xa0 || c == 0x2007 || c == 0x202f || c >= 0x1680 && isWhitespace(c); }
  public static boolean isISOControl(char c) { return c < 32 || c >= 127 && c < 160; }
  public static boolean isJavaIdentifierStart(char c) { return isLetter(c) || c == '_' || c == '$'; }
  public static boolean isJavaIdentifierPart(char c) { return isLetterOrDigit(c) || c == '_' || c == '$'; }

  public static char toLowerCase(char c) {
    if (c < 128) return c >= 'A' && c <= 'Z' ? (char) (c + 32) : c;
    if (c < 0x100) return c >= 0xc0 && c <= 0xde && c != 0xd7 ? (char) (c + 32) : c;
    if (c < 0x180) return c == 0x130 ? 'i' : c == 0x178 ? '\u00ff' : c >= 0x139 && c <= 0x148 || c >= 0x179 && c <= 0x17e ? ((c & 1) == 1 ? (char) (c + 1) : c) : c != 0x138 && c != 0x149 && c != 0x17f && (c & 1) == 0 ? (char) (c + 1) : c;
    if (c >= 0x391 && c <= 0x3a9 && c != 0x3a2) return (char) (c + 32);
    if (c >= 0x410 && c <= 0x42f) return (char) (c + 32);
    if (c >= 0x400 && c <= 0x40f) return (char) (c + 80);
    if (c == 0x2126) return '\u03c9';
    return c;
  }
  public static char toUpperCase(char c) {
    if (c < 128) return c >= 'a' && c <= 'z' ? (char) (c - 32) : c;
    if (c < 0x100) return c == 0xb5 ? '\u039c' : c == 0xff ? '\u0178' : c >= 0xe0 && c != 0xf7 ? (char) (c - 32) : c;
    if (c < 0x180) return c == 0x131 ? 'I' : c == 0x17f ? 'S' : c >= 0x139 && c <= 0x148 || c >= 0x179 && c <= 0x17e ? ((c & 1) == 0 ? (char) (c - 1) : c) : c != 0x138 && c != 0x149 && c != 0x178 && (c & 1) == 1 ? (char) (c - 1) : c;
    if (c >= 0x3b1 && c <= 0x3c9 && c != 0x3c2) return (char) (c - 32);
    if (c == 0x3c2) return '\u03a3';
    if (c >= 0x430 && c <= 0x44f) return (char) (c - 32);
    if (c >= 0x450 && c <= 0x45f) return (char) (c - 80);
    return c;
  }
  public static int toLowerCase(int c) { return c < 0x10000 ? toLowerCase((char) c) : c; }
  public static int toUpperCase(int c) { return c < 0x10000 ? toUpperCase((char) c) : c; }
  public static int digit(char c, int radix) { return digit((int) c, radix); }
  public static int digit(int c, int radix) {
    int v = c >= '0' && c <= '9' ? c - '0' : c >= 'a' && c <= 'z' ? c - 'a' + 10 : c >= 'A' && c <= 'Z' ? c - 'A' + 10
        : c >= 0xff10 && c <= 0xff19 ? c - 0xff10 : c >= 0x660 && c <= 0x669 ? c - 0x660 : c >= 0x6f0 && c <= 0x6f9 ? c - 0x6f0 : c >= 0x966 && c <= 0x96f ? c - 0x966 : -1;
    return v < radix && radix >= 2 && radix <= 36 ? v : -1;
  }
  public static int getNumericValue(char c) { return digit(c, 36); }
  public static char forDigit(int d, int radix) { return d < 0 || d >= radix || radix < 2 || radix > 36 ? 0 : (char) (d < 10 ? '0' + d : 'a' + d - 10); }

  public static boolean isHighSurrogate(char c) { return c >= 0xd800 && c < 0xdc00; }
  public static boolean isLowSurrogate(char c) { return c >= 0xdc00 && c < 0xe000; }
  public static boolean isSurrogate(char c) { return c >= 0xd800 && c < 0xe000; }
  public static boolean isSupplementaryCodePoint(int c) { return c >= 0x10000 && c < 0x110000; }
  public static boolean isBmpCodePoint(int c) { return c >>> 16 == 0; }
  public static boolean isValidCodePoint(int c) { return c >= 0 && c < 0x110000; }
  public static int charCount(int c) { return c >= 0x10000 ? 2 : 1; }
  public static int toCodePoint(char h, char l) { return (h - 0xd800 << 10) + (l - 0xdc00) + 0x10000; }
  public static char highSurrogate(int c) { return (char) ((c - 0x10000 >>> 10) + 0xd800); }
  public static char lowSurrogate(int c) { return (char) ((c & 0x3ff) + 0xdc00); }
  static int codePointAt(char[] v, int i, int n) {
    char h = v[i];
    return isHighSurrogate(h) && i + 1 < n && isLowSurrogate(v[i + 1]) ? toCodePoint(h, v[i + 1]) : h;
  }
  public static char[] toChars(int c) { return toString(c).toCharArray(); }
  @SuppressWarnings("unchecked") public static final Class<Character> TYPE = (Class<Character>) Class.primitive(3);
}
