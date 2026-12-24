package java.util;

public class IllformedLocaleException extends RuntimeException {
  private int errorIndex = -1;
  public IllformedLocaleException() {}
  public IllformedLocaleException(String m) { super(m); }
  public IllformedLocaleException(String m, int at) { super((m == null ? "" : m) + (at < 0 ? "" : " [at index " + at + "]")); errorIndex = at; }
  public int getErrorIndex() { return errorIndex; }
}
