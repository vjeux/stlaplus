package java.lang;

import java.io.PrintStream;
import java.io.PrintWriter;
import java.util.ArrayList;
import java.util.List;

public class Throwable implements java.io.Serializable {
  private static final StackTraceElement[] NO_TRACE = new StackTraceElement[0];
  private String detailMessage;
  private Throwable cause = this;
  private List<Throwable> suppressedExceptions;
  private StackTraceElement[] stackTrace = NO_TRACE;

  /** The option `-Xlog:exceptions` writes a line for each exception. */
  private static final boolean LOG = Sys.logs();

  public Throwable() { if (LOG) log(null); }
  public Throwable(String message) { detailMessage = message; if (LOG) log(this.detailMessage); }
  public Throwable(String message, Throwable cause) { detailMessage = message; this.cause = cause; if (LOG) log(this.detailMessage); }
  public Throwable(Throwable cause) { this.detailMessage = cause == null ? null : cause.toString(); this.cause = cause; if (LOG) log(this.detailMessage); }
  private void log(String m) {
    Thread t = Thread.currentThread(); // null for those made before the first thread has an object
    if (t == null) return;
    byte[] b = ("[exception] " + getClass().getName() + ": " + m + " in " + t.getName() + "\n").getBytes(java.nio.charset.StandardCharsets.UTF_8);
    Sys.write(2, b, 0, b.length);
  }
  protected Throwable(String message, Throwable cause, boolean suppression, boolean writable) { this(message, cause); }

  public String getMessage() { return detailMessage; }
  public String getLocalizedMessage() { return getMessage(); }
  public synchronized Throwable getCause() { return cause == this ? null : cause; }
  final void setCause(Throwable t) { cause = t; }
  public synchronized Throwable initCause(Throwable c) {
    if (cause != this) throw new IllegalStateException("Can't overwrite cause with " + java.util.Objects.toString(c, "a null"), this);
    if (c == this) throw new IllegalArgumentException("Self-causation not permitted", this);
    cause = c;
    return this;
  }
  public String toString() {
    String s = getClass().getName(), m = getLocalizedMessage();
    return m != null ? s + ": " + m : s;
  }
  public Throwable fillInStackTrace() { return this; }
  /** There are no frames: compiled code does not know Java's lines. */
  public StackTraceElement[] getStackTrace() { return stackTrace.clone(); }
  public void setStackTrace(StackTraceElement[] t) { stackTrace = t.clone(); }
  public final synchronized void addSuppressed(Throwable exception) {
    if (exception == this) throw new IllegalArgumentException("Self-suppression not permitted", exception);
    if (exception == null) throw new NullPointerException("Cannot suppress a null exception.");
    if (suppressedExceptions == null) suppressedExceptions = new ArrayList<>(1);
    suppressedExceptions.add(exception);
  }
  public final synchronized Throwable[] getSuppressed() { return suppressedExceptions == null ? new Throwable[0] : suppressedExceptions.toArray(new Throwable[0]); }

  private void text(StringBuilder b, String indent, String caption, List<Throwable> seen) {
    if (seen.contains(this)) { b.append(indent).append(caption).append("[CIRCULAR REFERENCE: ").append(this).append("]").append(System.lineSeparator()); return; }
    seen.add(this);
    b.append(indent).append(caption).append(this).append(System.lineSeparator());
    for (StackTraceElement e : stackTrace) b.append(indent).append("\tat ").append(e).append(System.lineSeparator());
    if (suppressedExceptions != null) for (Throwable s : suppressedExceptions) s.text(b, indent + "\t", "Suppressed: ", seen);
    Throwable c = getCause();
    if (c != null) c.text(b, indent, "Caused by: ", seen);
  }
  /**
   * In Java, the text of a trace needs a part of the stack: where a stack is full a few calls further down, making it ends in another overflow. TLC shows that. If the stack is full in one of its operators in Java, it names the operator and gives
   * the trace (`MethodValue.eval`), but only if there was room for the trace. Otherwise it only says that the stack was full. With three calls of operators in between, Java never had the room, and with five always. Here that is so many words.
   */
  private static final int ROOM = 280;
  private String text() { if (this instanceof StackOverflowError) { int n = Sys.depth(); if (n >= 0 && n < ROOM) throw new StackOverflowError(); } StringBuilder b = new StringBuilder(); text(b, "", "", new ArrayList<>()); return b.toString(); }
  public void printStackTrace() { printStackTrace(System.err); }
  public void printStackTrace(PrintStream s) { s.print(text()); }
  public void printStackTrace(PrintWriter s) { s.print(text()); }
  private void writeObject(java.io.ObjectOutputStream s) throws java.io.IOException {
    boolean none = suppressedExceptions == null;
    if (none) suppressedExceptions = java.util.Collections.emptyList();
    s.defaultWriteObject();
    if (none) suppressedExceptions = null;
  }
  private void readObject(java.io.ObjectInputStream s) throws java.io.IOException, ClassNotFoundException {
    s.defaultReadObject();
    if (suppressedExceptions != null) suppressedExceptions = suppressedExceptions.isEmpty() ? null : new ArrayList<>(suppressedExceptions);
    if (stackTrace == null) stackTrace = NO_TRACE;
  }
}
