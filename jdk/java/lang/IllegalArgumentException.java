package java.lang;

public class IllegalArgumentException extends RuntimeException {
  public IllegalArgumentException() {}
  public IllegalArgumentException(String m) { super(m); }
  public IllegalArgumentException(String m, Throwable t) { super(m, t); }
  public IllegalArgumentException(Throwable t) { super(t); }
}
