package java.lang;

public class UnsupportedOperationException extends RuntimeException {
  public UnsupportedOperationException() {}
  public UnsupportedOperationException(String m) { super(m); }
  public UnsupportedOperationException(String m, Throwable t) { super(m, t); }
  public UnsupportedOperationException(Throwable t) { super(t); }
}
