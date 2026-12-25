package java.lang;

public class AssertionError extends Error {
  public AssertionError() {}
  private AssertionError(String detailMessage) { super(detailMessage); }
  public AssertionError(Object detailMessage) { this(String.valueOf(detailMessage)); if (detailMessage instanceof Throwable) initCause((Throwable) detailMessage); }
  public AssertionError(boolean m) { this(String.valueOf(m)); }
  public AssertionError(char m) { this(String.valueOf(m)); }
  public AssertionError(int m) { this(String.valueOf(m)); }
  public AssertionError(long m) { this(String.valueOf(m)); }
  public AssertionError(double m) { this(String.valueOf(m)); }
  public AssertionError(String message, Throwable cause) { super(message, cause); }
}
