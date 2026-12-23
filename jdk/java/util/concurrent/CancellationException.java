package java.util.concurrent;

public class CancellationException extends IllegalStateException {
  public CancellationException() {}
  public CancellationException(String m) { super(m); }
}
