package java.util;

public class IllformedLocaleException extends RuntimeException {
  private int errorIndex = -1;
  public IllformedLocaleException() {}
  public IllformedLocaleException(String message) { super(message); }
  public IllformedLocaleException(String message, int at) { super((message == null ? "" : message) + (at < 0 ? "" : " [at index " + at + "]")); errorIndex = at; }
  public int getErrorIndex() { return errorIndex; }
}
