package java.lang;

public class NumberFormatException extends IllegalArgumentException {
  public NumberFormatException() {}
  public NumberFormatException(String m) { super(m); }
  public static NumberFormatException forInputString(String s, int radix) { return new NumberFormatException("For input string: \"" + s + "\"" + (radix == 10 ? "" : " under radix " + radix)); }
}
