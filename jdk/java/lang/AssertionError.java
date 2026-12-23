package java.lang;

public class AssertionError extends Error {
  public AssertionError() {}
  private AssertionError(String m) { super(m); }
  public AssertionError(Object m) { this(String.valueOf(m)); if (m instanceof Throwable) initCause((Throwable) m); }
  public AssertionError(boolean m) { this(String.valueOf(m)); }
  public AssertionError(char m) { this(String.valueOf(m)); }
  public AssertionError(int m) { this(String.valueOf(m)); }
  public AssertionError(long m) { this(String.valueOf(m)); }
  public AssertionError(double m) { this(String.valueOf(m)); }
  public AssertionError(String m, Throwable t) { super(m, t); }
}
