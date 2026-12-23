package javax.mail;

public class MessagingException extends Exception {
  private Exception next;
  public MessagingException() {}
  public MessagingException(String m) { super(m); }
  public MessagingException(String m, Exception e) { super(m); next = e; }
  public Exception getNextException() { return next; }
  public Throwable getCause() { return next; }
  public String toString() { String s = super.toString(); return next == null ? s : s + ";\n  nested exception is:\n\t" + next; }
}
