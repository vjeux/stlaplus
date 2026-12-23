package java.lang;

public class RuntimeException extends Exception {
  public RuntimeException() {}
  public RuntimeException(String m) { super(m); }
  public RuntimeException(String m, Throwable t) { super(m, t); }
  public RuntimeException(Throwable t) { super(t); }
  protected RuntimeException(String m, Throwable t, boolean a, boolean b) { super(m, t, a, b); }
}
