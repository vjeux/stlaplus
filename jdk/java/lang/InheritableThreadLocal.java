package java.lang;

/** A new thread begins with the value of the thread that makes it. */
public class InheritableThreadLocal<T> extends ThreadLocal<T> {
  public InheritableThreadLocal() { }
  protected T childValue(T parentValue) { return parentValue; }
}
