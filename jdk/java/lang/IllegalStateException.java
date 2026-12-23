package java.lang;

public class IllegalStateException extends RuntimeException {
  public IllegalStateException() {}
  public IllegalStateException(String m) { super(m); }
  public IllegalStateException(String m, Throwable t) { super(m, t); }
  public IllegalStateException(Throwable t) { super(t); }
}
