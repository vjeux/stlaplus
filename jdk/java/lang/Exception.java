package java.lang;

public class Exception extends Throwable {
  public Exception() {}
  public Exception(String m) { super(m); }
  public Exception(String m, Throwable t) { super(m, t); }
  public Exception(Throwable t) { super(t); }
  protected Exception(String m, Throwable t, boolean a, boolean b) { super(m, t, a, b); }
}
