package java.lang;

public class ClassNotFoundException extends ReflectiveOperationException {
  // As in Java, the cause is null and cannot be set later.
  public ClassNotFoundException() { super((Throwable) null); }
  public ClassNotFoundException(String s) { super(s, null); }
  public ClassNotFoundException(String s, Throwable ex) { super(s, ex); }
  public Throwable getException() { return super.getCause(); }
  private void writeObject(java.io.ObjectOutputStream out) throws java.io.IOException { java.io.ObjectOutputStream.PutField f = out.putFields(); f.put("ex", (Object) super.getCause()); out.writeFields(); }
  private void readObject(java.io.ObjectInputStream s) throws java.io.IOException, ClassNotFoundException { Object x = s.readFields().get("ex", (Object) null); if (x != null && super.getCause() == null) setCause((Throwable) x); }
}
