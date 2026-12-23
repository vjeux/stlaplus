package java.lang;

public class ExceptionInInitializerError extends LinkageError {
  public ExceptionInInitializerError() { super(null, null); }
  public ExceptionInInitializerError(Throwable t) { super(null, t); }
  public ExceptionInInitializerError(String m) { super(m, null); }
  public Throwable getException() { return getCause(); }
  private void writeObject(java.io.ObjectOutputStream o) throws java.io.IOException { java.io.ObjectOutputStream.PutField f = o.putFields(); f.put("exception", (Object) super.getCause()); o.writeFields(); }
  private void readObject(java.io.ObjectInputStream i) throws java.io.IOException, ClassNotFoundException { Object x = i.readFields().get("exception", (Object) null); if (x != null && super.getCause() == null) setCause((Throwable) x); }
}
