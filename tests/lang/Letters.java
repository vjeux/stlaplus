import java.util.*;

/** Everything that java.lang.Character knows about all characters, and case in strings. */
public class Letters {
  interface P { int of(int c); }
  static void hash(String name, P p) {
    long h = 0;
    StringBuilder parts = new StringBuilder();
    for (int c = 0; c < 0x110000; c++) { h = h * 31 + p.of(c); if ((c & 0xffff) == 0xffff) { parts.append(' ').append(Long.toHexString(h)); h = 0; } }
    System.out.println(name + parts);
  }
  static int b(boolean v) { return v ? 1 : 0; }
  static String shown(String s) { StringBuilder b = new StringBuilder(); for (char c : s.toCharArray()) b.append(c < 128 ? String.valueOf(c) : String.format("\\u%04x", (int) c)); return b.toString(); }

  public static void main(String[] args) {
    hash("type", Character::getType);
    hash("digit", c -> b(Character.isDigit(c)) + 2 * b(Character.isLetter(c)) + 4 * b(Character.isLetterOrDigit(c)) + 8 * b(Character.isAlphabetic(c)));
    hash("case", c -> b(Character.isUpperCase(c)) + 2 * b(Character.isLowerCase(c)) + 4 * b(Character.isTitleCase(c)));
    hash("space", c -> b(Character.isWhitespace(c)) + 2 * b(Character.isSpaceChar(c)) + 4 * b(Character.isISOControl(c)) + 8 * b(Character.isDefined(c)));
    hash("identifier", c -> b(Character.isJavaIdentifierStart(c)) + 2 * b(Character.isJavaIdentifierPart(c)) + 4 * b(Character.isUnicodeIdentifierStart(c)) + 8 * b(Character.isUnicodeIdentifierPart(c)) + 16 * b(Character.isIdentifierIgnorable(c)));
    hash("other", c -> b(Character.isMirrored(c)) + 2 * b(Character.isIdeographic(c)) + 4 * Character.getDirectionality(c));
    hash("upper", Character::toUpperCase);
    hash("lower", Character::toLowerCase);
    hash("title", Character::toTitleCase);
    hash("number", Character::getNumericValue);
    hash("digit 36", c -> Character.digit(c, 36));
    hash("digit 10", c -> Character.digit(c, 10));
    System.out.println(Character.getType(-1) + " " + Character.getNumericValue(0x110000) + " " + Character.digit('7', 1) + " " + Character.isLetter(-5) + " " + Character.getDirectionality(0x110000));

    long up = 0, low = 0;
    for (int c = 0; c < 0x110000; c++) {
      if (c >= 0xd800 && c < 0xe000) continue;
      String s = new String(Character.toChars(c));
      up = up * 31 + s.toUpperCase(Locale.ROOT).hashCode();
      // Java looks for the end of the word in a way that does not work for characters above 0xffff, which the port does not imitate.
      low = low * 31 + s.toLowerCase(Locale.ROOT).hashCode() + (c < 0x10000 ? ("a" + s + "\u03a3").toLowerCase(Locale.ROOT).hashCode() : 0);
    }
    System.out.println("strings " + up + " " + low);
    String[] l = {"STRASSE stra\u00dfe", "\u039f\u0394\u039f\u03a3 \u03a3 \u03a3\u03a3a \u03a3.", "\u0130I\u0131i", "\ufb01\u0149\u01c4\u1fb3", "\ud801\udc00\ud801\udc28", "\ud801x", "", "ABC", "abc", "a1", "\u1e9e"};
    for (String s : l) System.out.println(shown(s) + " " + shown(s.toUpperCase(Locale.ROOT)) + " " + shown(s.toLowerCase(Locale.ROOT)) + " " + s.length());
    Random r = new Random(3);
    long h = 0;
    for (int i = 0; i < 200000; i++) {
      StringBuilder a = new StringBuilder(), c = new StringBuilder();
      for (int k = r.nextInt(6); k > 0; k--) { int x = r.nextInt(4) == 0 ? r.nextInt(0x10800) : r.nextInt(0x600); if (x == 0x3a3) x = 'S'; a.appendCodePoint(x); c.appendCodePoint(r.nextInt(3) == 0 ? Character.toUpperCase(x) : r.nextInt(3) == 0 ? Character.toLowerCase(x) : r.nextInt(9) == 0 ? r.nextInt(0x600) : x); }
      String x = a.toString(), y = c.toString();
      h = h * 31 + b(x.equalsIgnoreCase(y)) + 2 * Integer.signum(x.compareToIgnoreCase(y)) + b(x.regionMatches(true, 1, y, 1, 2));
      h = h * 31 + x.toUpperCase(Locale.ROOT).hashCode() + x.toLowerCase(Locale.ROOT).hashCode() + x.strip().length() + x.trim().length() + b(x.isBlank());
    }
    System.out.println("compared " + h);
    String t = "a\ud83d\ude00b\ud83d";
    System.out.println(t.codePointBefore(3) + " " + t.offsetByCodePoints(0, 2) + " " + t.offsetByCodePoints(5, -2) + " " + t.codePointCount(0, 5) + " " + Character.isSurrogatePair(t.charAt(1), t.charAt(2)) + " " + (int) Character.reverseBytes('\u1234'));
  }
}
