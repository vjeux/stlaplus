package java.lang;

public class SecurityException extends RuntimeException {
  public SecurityException() {}
  public SecurityException(String m) { super(m); }
  public SecurityException(String m, Throwable t) { super(m, t); }
  public SecurityException(Throwable t) { super(t); }
}
