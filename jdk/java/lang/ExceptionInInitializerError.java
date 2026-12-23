package java.lang;

public class ExceptionInInitializerError extends LinkageError {
  public ExceptionInInitializerError() { super(null, null); }
  public ExceptionInInitializerError(Throwable t) { super(null, t); }
  public ExceptionInInitializerError(String m) { super(m, null); }
  public Throwable getException() { return getCause(); }
}
