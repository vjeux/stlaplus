package javax.naming;

public class NamingException extends Exception {
  protected String remainingName;
  protected Throwable rootException;
  public NamingException() {}
  public NamingException(String explanation) { super(explanation); }
  public void setRemainingName(String name) { remainingName = name; }
  public Throwable getRootCause() { return rootException; }
  public void setRootCause(Throwable e) { if (e != this) rootException = e; }
  public Throwable getCause() { return rootException; }
  public String getExplanation() { return getMessage(); }
  public String toString() { return super.toString() + (rootException == null ? "" : " [Root exception is " + rootException + "]") + (remainingName == null ? "" : "; remaining name '" + remainingName + "'"); }
}
