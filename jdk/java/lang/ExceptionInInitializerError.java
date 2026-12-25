package java.lang;

public class ExceptionInInitializerError extends LinkageError {
  public ExceptionInInitializerError() { super(null, null); }
  public ExceptionInInitializerError(Throwable thrown) { super(null, thrown); }
  public ExceptionInInitializerError(String s) { super(s, null); }
  public Throwable getException() { return getCause(); }
  private void writeObject(java.io.ObjectOutputStream out) throws java.io.IOException { java.io.ObjectOutputStream.PutField f = out.putFields(); f.put("exception", (Object) super.getCause()); out.writeFields(); }
  private void readObject(java.io.ObjectInputStream s) throws java.io.IOException, ClassNotFoundException { Object x = s.readFields().get("exception", (Object) null); if (x != null && super.getCause() == null) setCause((Throwable) x); }
}
