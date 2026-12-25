package java.lang;

public final class Character implements java.io.Serializable, Comparable<Character> {
  public static final char MIN_VALUE = 0, MAX_VALUE = 0xffff;
  public static final int MIN_RADIX = 2, MAX_RADIX = 36, SIZE = 16, BYTES = 2;
  public static final byte UNASSIGNED = 0, UPPERCASE_LETTER = 1, LOWERCASE_LETTER = 2, TITLECASE_LETTER = 3, MODIFIER_LETTER = 4, OTHER_LETTER = 5, NON_SPACING_MARK = 6, ENCLOSING_MARK = 7, COMBINING_SPACING_MARK = 8, DECIMAL_DIGIT_NUMBER = 9, LETTER_NUMBER = 10, OTHER_NUMBER = 11, SPACE_SEPARATOR = 12, LINE_SEPARATOR = 13, PARAGRAPH_SEPARATOR = 14, CONTROL = 15, FORMAT = 16, PRIVATE_USE = 18, SURROGATE = 19, DASH_PUNCTUATION = 20, START_PUNCTUATION = 21, END_PUNCTUATION = 22, CONNECTOR_PUNCTUATION = 23, OTHER_PUNCTUATION = 24, MATH_SYMBOL = 25, CURRENCY_SYMBOL = 26, MODIFIER_SYMBOL = 27, OTHER_SYMBOL = 28, INITIAL_QUOTE_PUNCTUATION = 29, FINAL_QUOTE_PUNCTUATION = 30;
  public static final byte DIRECTIONALITY_UNDEFINED = -1, DIRECTIONALITY_LEFT_TO_RIGHT = 0, DIRECTIONALITY_RIGHT_TO_LEFT = 1, DIRECTIONALITY_RIGHT_TO_LEFT_ARABIC = 2, DIRECTIONALITY_EUROPEAN_NUMBER = 3, DIRECTIONALITY_EUROPEAN_NUMBER_SEPARATOR = 4, DIRECTIONALITY_EUROPEAN_NUMBER_TERMINATOR = 5, DIRECTIONALITY_ARABIC_NUMBER = 6, DIRECTIONALITY_COMMON_NUMBER_SEPARATOR = 7, DIRECTIONALITY_NONSPACING_MARK = 8, DIRECTIONALITY_BOUNDARY_NEUTRAL = 9, DIRECTIONALITY_PARAGRAPH_SEPARATOR = 10, DIRECTIONALITY_SEGMENT_SEPARATOR = 11, DIRECTIONALITY_WHITESPACE = 12, DIRECTIONALITY_OTHER_NEUTRALS = 13, DIRECTIONALITY_LEFT_TO_RIGHT_EMBEDDING = 14, DIRECTIONALITY_LEFT_TO_RIGHT_OVERRIDE = 15, DIRECTIONALITY_RIGHT_TO_LEFT_EMBEDDING = 16, DIRECTIONALITY_RIGHT_TO_LEFT_OVERRIDE = 17, DIRECTIONALITY_POP_DIRECTIONAL_FORMAT = 18, DIRECTIONALITY_LEFT_TO_RIGHT_ISOLATE = 19, DIRECTIONALITY_RIGHT_TO_LEFT_ISOLATE = 20, DIRECTIONALITY_FIRST_STRONG_ISOLATE = 21, DIRECTIONALITY_POP_DIRECTIONAL_ISOLATE = 22;
  public static final char MIN_HIGH_SURROGATE = 0xd800, MAX_HIGH_SURROGATE = 0xdbff, MIN_LOW_SURROGATE = 0xdc00, MAX_LOW_SURROGATE = 0xdfff, MIN_SURROGATE = 0xd800, MAX_SURROGATE = 0xdfff;
  public static final int MIN_SUPPLEMENTARY_CODE_POINT = 0x10000, MIN_CODE_POINT = 0, MAX_CODE_POINT = 0x10ffff;
  private static final int LETTERS = 1 << UPPERCASE_LETTER | 1 << LOWERCASE_LETTER | 1 << TITLECASE_LETTER | 1 << MODIFIER_LETTER | 1 << OTHER_LETTER, SPACES = 1 << SPACE_SEPARATOR | 1 << LINE_SEPARATOR | 1 << PARAGRAPH_SEPARATOR;
  private final char value;
  private static final Character[] CACHE = new Character[128];
  static { for (int i = 0; i < 128; i++) CACHE[i] = new Character((char) i); }

  public Character(char v) { value = v; }
  public static Character valueOf(char v) { return v < 128 ? CACHE[v] : new Character(v); }
  public char charValue() { return value; }
  public String toString() { return String.valueOf(value); }
  public static String toString(char v) { return String.valueOf(v); }
  public static String toString(int c) { if (c < 0 || c > MAX_CODE_POINT) throw new IllegalArgumentException("Not a valid Unicode code point: 0x" + Integer.toHexString(c).toUpperCase()); return new StringBuilder(2).appendCodePoint(c).toString(); }
  public int hashCode() { return value; }
  public static int hashCode(char v) { return v; }
  public boolean equals(Object obj) { return obj instanceof Character && ((Character) obj).value == value; }
  public int compareTo(Character anotherCharacter) { return value - anotherCharacter.value; }
  public static int compare(char a, char b) { return a - b; }

  public static boolean isDigit(char c) { return isDigit((int) c); }
  public static boolean isDigit(int c) { return c >= 0 && c < 128 ? c >= '0' && c <= '9' : Unicode.of(Unicode.TYPE, c) == DECIMAL_DIGIT_NUMBER; }
  public static boolean isLetter(char c) { return isLetter((int) c); }
  public static boolean isLetter(int c) { return c >= 0 && c < 128 ? c >= 'a' && c <= 'z' || c >= 'A' && c <= 'Z' : (1 << Unicode.of(Unicode.TYPE, c) & LETTERS) != 0; }
  public static boolean isLetterOrDigit(char c) { return isLetterOrDigit((int) c); }
  public static boolean isLetterOrDigit(int c) { return c >= 0 && c < 128 ? c >= 'a' && c <= 'z' || c >= 'A' && c <= 'Z' || c >= '0' && c <= '9' : (1 << Unicode.of(Unicode.TYPE, c) & (LETTERS | 1 << DECIMAL_DIGIT_NUMBER)) != 0; }
  public static boolean isUpperCase(char c) { return isUpperCase((int) c); }
  public static boolean isUpperCase(int c) { return c >= 0 && c < 128 ? c >= 'A' && c <= 'Z' : Unicode.is(Unicode.UPPER, c); }
  public static boolean isLowerCase(char c) { return isLowerCase((int) c); }
  public static boolean isLowerCase(int c) { return c >= 0 && c < 128 ? c >= 'a' && c <= 'z' : Unicode.is(Unicode.LOWER, c); }
  public static boolean isTitleCase(char c) { return isTitleCase((int) c); }
  public static boolean isTitleCase(int c) { return c >= 0 && c < 128 ? false : Unicode.of(Unicode.TYPE, c) == TITLECASE_LETTER; }
  public static boolean isDefined(char c) { return isDefined((int) c); }
  public static boolean isDefined(int c) { return c >= 0 && c < 128 ? true : Unicode.of(Unicode.TYPE, c) != 0; }
  public static boolean isWhitespace(char c) { return isWhitespace((int) c); }
  public static boolean isWhitespace(int c) { return c >= 0 && c < 128 ? c == ' ' || c >= 9 && c <= 13 || c >= 28 && c <= 31 : c != 0xa0 && c != 0x2007 && c != 0x202f && (1 << Unicode.of(Unicode.TYPE, c) & SPACES) != 0; }
  public static boolean isSpaceChar(char c) { return isSpaceChar((int) c); }
  public static boolean isSpaceChar(int c) { return c >= 0 && c < 128 ? c == ' ' : (1 << Unicode.of(Unicode.TYPE, c) & SPACES) != 0; }
  public static boolean isISOControl(char c) { return isISOControl((int) c); }
  public static boolean isISOControl(int c) { return c >= 0 && c < 128 ? c < 32 || c == 127 : c >= 128 && c < 160; }
  public static boolean isJavaIdentifierStart(char c) { return isJavaIdentifierStart((int) c); }
  public static boolean isJavaIdentifierStart(int c) { return c >= 0 && c < 128 ? c >= 'a' && c <= 'z' || c >= 'A' && c <= 'Z' || c == '_' || c == '$' : (1 << Unicode.of(Unicode.TYPE, c) & (LETTERS | 1 << LETTER_NUMBER | 1 << CURRENCY_SYMBOL | 1 << CONNECTOR_PUNCTUATION)) != 0; }
  public static boolean isJavaIdentifierPart(char c) { return isJavaIdentifierPart((int) c); }
  public static boolean isJavaIdentifierPart(int c) { return c >= 0 && c < 128 ? c >= 'a' && c <= 'z' || c >= 'A' && c <= 'Z' || c >= '0' && c <= '9' || c == '_' || c == '$' || isIdentifierIgnorable(c) : (1 << Unicode.of(Unicode.TYPE, c) & (LETTERS | 1 << LETTER_NUMBER | 1 << CURRENCY_SYMBOL | 1 << CONNECTOR_PUNCTUATION | 1 << DECIMAL_DIGIT_NUMBER | 1 << NON_SPACING_MARK | 1 << COMBINING_SPACING_MARK)) != 0 || isIdentifierIgnorable(c); }
  public static boolean isUnicodeIdentifierStart(char c) { return isUnicodeIdentifierStart((int) c); }
  public static boolean isUnicodeIdentifierStart(int c) { return c >= 0 && c < 128 ? c >= 'a' && c <= 'z' || c >= 'A' && c <= 'Z' : Unicode.is(Unicode.START, c); }
  public static boolean isUnicodeIdentifierPart(char c) { return isUnicodeIdentifierPart((int) c); }
  public static boolean isUnicodeIdentifierPart(int c) { return c >= 0 && c < 128 ? c >= 'a' && c <= 'z' || c >= 'A' && c <= 'Z' || c >= '0' && c <= '9' || c == '_' || isIdentifierIgnorable(c) : Unicode.is(Unicode.PART, c); }
  public static boolean isIdentifierIgnorable(char c) { return isIdentifierIgnorable((int) c); }
  public static boolean isIdentifierIgnorable(int c) { return c >= 0 && c < 128 ? c <= 8 || c >= 14 && c <= 27 || c == 127 : Unicode.is(Unicode.IGNORABLE, c); }
  public static boolean isMirrored(char c) { return isMirrored((int) c); }
  public static boolean isMirrored(int c) { return c >= 0 && c < 128 ? "()<>[]{}".indexOf(c) >= 0 : Unicode.is(Unicode.MIRRORED, c); }
  public static boolean isAlphabetic(int c) { return c >= 0 && c < 128 ? c >= 'a' && c <= 'z' || c >= 'A' && c <= 'Z' : Unicode.is(Unicode.ALPHABETIC, c); }
  public static boolean isIdeographic(int c) { return c >= 128 && Unicode.is(Unicode.IDEOGRAPHIC, c); }
  public static int getType(char c) { return getType((int) c); }
  public static int getType(int c) { return Unicode.of(Unicode.TYPE, c); }
  public static byte getDirectionality(char c) { return getDirectionality((int) c); }
  public static byte getDirectionality(int c) { return (byte) (Unicode.of(Unicode.DIRECTION, c) - 1); }

  public static char toLowerCase(char c) { return (char) toLowerCase((int) c); }
  public static char toUpperCase(char c) { return (char) toUpperCase((int) c); }
  public static char toTitleCase(char c) { return (char) toTitleCase((int) c); }
  public static int toLowerCase(int c) { return c < 128 ? c >= 'A' && c <= 'Z' ? c + 32 : c : Unicode.to(Unicode.TO_LOWER, c); }
  public static int toUpperCase(int c) { return c < 128 ? c >= 'a' && c <= 'z' ? c - 32 : c : Unicode.to(Unicode.TO_UPPER, c); }
  public static int toTitleCase(int c) { return c < 128 ? toUpperCase(c) : Unicode.to(Unicode.TO_TITLE, c); }
  public static int digit(char c, int radix) { return digit((int) c, radix); }
  public static int digit(int c, int radix) {
    if (radix < MIN_RADIX || radix > MAX_RADIX) return -1;
    int v = c >= '0' && c <= '9' ? c - '0' : c >= 'a' && c <= 'z' ? c - 'a' + 10 : c >= 'A' && c <= 'Z' ? c - 'A' + 10 : c < 128 ? -1 : isDigit(c) || c >= 0xff21 && c <= 0xff3a || c >= 0xff41 && c <= 0xff5a ? getNumericValue(c) : -1;
    return v < radix ? v : -1;
  }
  public static int getNumericValue(char c) { return getNumericValue((int) c); }
  public static int getNumericValue(int c) { return isValidCodePoint(c) ? Unicode.of(Unicode.NUMERIC, c) - 2 : -1; }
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
  static int codePointAt(char[] a, int i, int n) {
    char h = a[i];
    return isHighSurrogate(h) && i + 1 < n && isLowSurrogate(a[i + 1]) ? toCodePoint(h, a[i + 1]) : h;
  }
  public static char[] toChars(int c) { return toString(c).toCharArray(); }
  @SuppressWarnings("unchecked") public static final Class<Character> TYPE = (Class<Character>) Class.primitive(3);
  public static int codePointAt(CharSequence seq, int i) { char c = seq.charAt(i); return isHighSurrogate(c) && i + 1 < seq.length() && isLowSurrogate(seq.charAt(i + 1)) ? toCodePoint(c, seq.charAt(i + 1)) : c; }
  public static int codePointCount(CharSequence seq, int a, int b) { if (a < 0 || b > seq.length() || a > b) throw new IndexOutOfBoundsException(); int n = b - a; for (int i = a; i + 1 < b; i++) if (isHighSurrogate(seq.charAt(i)) && isLowSurrogate(seq.charAt(i + 1))) { n--; i++; } return n; }
  public static boolean isSurrogatePair(char h, char l) { return isHighSurrogate(h) && isLowSurrogate(l); }
  public static char reverseBytes(char c) { return (char) (c << 8 | c >> 8); }
  public static int toChars(int c, char[] dst, int at) { char[] t = toChars(c); System.arraycopy(t, 0, dst, at, t.length); return t.length; }
  public static int codePointAt(char[] a, int i) { return codePointAt(a, i, a.length); }
  public static int codePointBefore(CharSequence seq, int i) { char l = seq.charAt(i - 1); return isLowSurrogate(l) && i > 1 && isHighSurrogate(seq.charAt(i - 2)) ? toCodePoint(seq.charAt(i - 2), l) : l; }
  public static int codePointBefore(char[] a, int i) { char l = a[i - 1]; return isLowSurrogate(l) && i > 1 && isHighSurrogate(a[i - 2]) ? toCodePoint(a[i - 2], l) : l; }
  public static int codePointCount(char[] a, int off, int n) { return codePointCount(new String(a, off, n), 0, n); }
  public static int offsetByCodePoints(CharSequence seq, int i, int n) {
    int len = seq.length();
    if (i < 0 || i > len) throw new IndexOutOfBoundsException();
    for (; n > 0; n--) { if (i >= len) throw new IndexOutOfBoundsException(); i += isHighSurrogate(seq.charAt(i)) && i + 1 < len && isLowSurrogate(seq.charAt(i + 1)) ? 2 : 1; }
    for (; n < 0; n++) { if (i <= 0) throw new IndexOutOfBoundsException(); i -= isLowSurrogate(seq.charAt(i - 1)) && i > 1 && isHighSurrogate(seq.charAt(i - 2)) ? 2 : 1; }
    return i;
  }
}
