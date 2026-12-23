package java.util;

public class NoSuchElementException extends RuntimeException {
  public NoSuchElementException() {}
  public NoSuchElementException(String m) { super(m); }
  public NoSuchElementException(String m, Throwable t) { super(m, t); }
  public NoSuchElementException(Throwable t) { super(t); }
}
