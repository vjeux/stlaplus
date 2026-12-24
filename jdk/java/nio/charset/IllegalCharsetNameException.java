package java.nio.charset;

public class IllegalCharsetNameException extends IllegalArgumentException {
  private final String charsetName;
  public IllegalCharsetNameException(String s) { super(String.valueOf(s)); charsetName = s; }
  public String getCharsetName() { return charsetName; }
}
