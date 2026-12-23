package java.nio.charset;

public class UnsupportedCharsetException extends IllegalArgumentException {
  public UnsupportedCharsetException(String s) { super(String.valueOf(s)); }
}
