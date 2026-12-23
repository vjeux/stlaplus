package java.util;

public class IllegalFormatConversionException extends IllegalFormatException {
  private final char c;
  private final Class<?> a;
  public IllegalFormatConversionException(char c, Class<?> a) { this.c = c; this.a = a; }
  public String getMessage() { return c + " != " + a.getName(); }
}
