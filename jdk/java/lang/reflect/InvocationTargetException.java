package java.lang.reflect;

public class InvocationTargetException extends ReflectiveOperationException {
  private final Throwable target;
  public InvocationTargetException(Throwable t) { super((Throwable) null); target = t; }
  public Throwable getTargetException() { return target; }
  public Throwable getCause() { return target; }
}
