package java.util;

public class ConcurrentModificationException extends RuntimeException {
  public ConcurrentModificationException() {}
  public ConcurrentModificationException(String m) { super(m); }
  public ConcurrentModificationException(String m, Throwable t) { super(m, t); }
  public ConcurrentModificationException(Throwable t) { super(t); }
}
