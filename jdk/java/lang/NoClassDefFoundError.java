package java.lang;

public class NoClassDefFoundError extends LinkageError {
  public NoClassDefFoundError() {}
  public NoClassDefFoundError(String s) { super(s); }
  public NoClassDefFoundError(String m, Throwable t) { super(m, t); }
}
