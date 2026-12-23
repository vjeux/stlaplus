package java.lang;

public class ClassNotFoundException extends ReflectiveOperationException {
  public ClassNotFoundException() {}
  public ClassNotFoundException(String m) { super(m); }
  public ClassNotFoundException(String m, Throwable t) { super(m, t); }
}
