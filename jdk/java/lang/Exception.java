package java.lang;

public class Exception extends Throwable {
  public Exception() {}
  public Exception(String message) { super(message); }
  public Exception(String message, Throwable cause) { super(message, cause); }
  public Exception(Throwable cause) { super(cause); }
  protected Exception(String message, Throwable cause, boolean a, boolean b) { super(message, cause, a, b); }
}
