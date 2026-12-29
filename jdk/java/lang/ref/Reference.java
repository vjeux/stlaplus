package java.lang.ref;

/** Something that the collector may take away if nobody else holds it. Here it never does. */
public abstract class Reference<T> {
  private T referent;
  Reference(T r) { referent = r; }
  public T get() { return referent; }
  public void clear() { referent = null; }
  public final boolean refersTo(T o) { return referent == o; }
}
