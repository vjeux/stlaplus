package java.nio.charset;

public class UnsupportedCharsetException extends IllegalArgumentException {
  private final String charsetName;
  public UnsupportedCharsetException(String s) { super(String.valueOf(s)); charsetName = s; }
  public String getCharsetName() { return charsetName; }
}
