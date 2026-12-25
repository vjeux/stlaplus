package java.io;

/** The stream ends with an exception that the writer had. */
public class WriteAbortedException extends ObjectStreamException {
  private static final long serialVersionUID = -3326426625597282442L;
  public Exception detail;
  public WriteAbortedException(String s, Exception ex) { super(s); initCause(null); detail = ex; }
  @Override public String getMessage() { return detail == null ? super.getMessage() : super.getMessage() + "; " + detail; }
  @Override public Throwable getCause() { return detail; }
}
