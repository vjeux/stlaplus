package java.lang;

public class ClassNotFoundException extends ReflectiveOperationException {
  // As in Java, the cause is null and cannot be set later.
  public ClassNotFoundException() { super((Throwable) null); }
  public ClassNotFoundException(String m) { super(m, null); }
  public ClassNotFoundException(String m, Throwable t) { super(m, t); }
  public Throwable getException() { return super.getCause(); }
  private void writeObject(java.io.ObjectOutputStream o) throws java.io.IOException { java.io.ObjectOutputStream.PutField f = o.putFields(); f.put("ex", (Object) super.getCause()); o.writeFields(); }
  private void readObject(java.io.ObjectInputStream i) throws java.io.IOException, ClassNotFoundException { Object x = i.readFields().get("ex", (Object) null); if (x != null && super.getCause() == null) setCause((Throwable) x); }
}
