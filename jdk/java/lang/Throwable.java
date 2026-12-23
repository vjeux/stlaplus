package java.lang;

import java.io.PrintStream;
import java.io.PrintWriter;
import java.util.ArrayList;
import java.util.List;

public class Throwable implements java.io.Serializable {
  private static final StackTraceElement[] NO_TRACE = new StackTraceElement[0];
  private String message;
  private Throwable cause = this;
  private List<Throwable> suppressed;
  private StackTraceElement[] trace = NO_TRACE;

  /** The option `-Xlog:exceptions` writes a line for each exception. */
  private static final boolean LOG = Sys.logs();

  public Throwable() { if (LOG) log(null); }
  public Throwable(String message) { this.message = message; if (LOG) log(message); }
  public Throwable(String message, Throwable cause) { this.message = message; this.cause = cause; if (LOG) log(message); }
  public Throwable(Throwable cause) { this.message = cause == null ? null : cause.toString(); this.cause = cause; if (LOG) log(message); }
  private void log(String m) {
    Thread t = Thread.currentThread(); // null for those made before the first thread has an object
    if (t == null) return;
    byte[] b = ("[exception] " + getClass().getName() + ": " + m + " in " + t.getName() + "\n").getBytes();
    Sys.write(2, b, 0, b.length);
  }
  protected Throwable(String message, Throwable cause, boolean suppression, boolean writable) { this(message, cause); }

  public String getMessage() { return message; }
  public String getLocalizedMessage() { return getMessage(); }
  public synchronized Throwable getCause() { return cause == this ? null : cause; }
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
  public StackTraceElement[] getStackTrace() { return trace.clone(); }
  public void setStackTrace(StackTraceElement[] t) { trace = t.clone(); }
  public final synchronized void addSuppressed(Throwable t) {
    if (t == this) throw new IllegalArgumentException("Self-suppression not permitted", t);
    if (t == null) throw new NullPointerException("Cannot suppress a null exception.");
    if (suppressed == null) suppressed = new ArrayList<>(1);
    suppressed.add(t);
  }
  public final synchronized Throwable[] getSuppressed() { return suppressed == null ? new Throwable[0] : suppressed.toArray(new Throwable[0]); }

  private void text(StringBuilder b, String indent, String caption, List<Throwable> seen) {
    if (seen.contains(this)) { b.append(indent).append(caption).append("[CIRCULAR REFERENCE: ").append(this).append("]\n"); return; }
    seen.add(this);
    b.append(indent).append(caption).append(this).append('\n');
    for (StackTraceElement e : trace) b.append(indent).append("\tat ").append(e).append('\n');
    if (suppressed != null) for (Throwable s : suppressed) s.text(b, indent + "\t", "Suppressed: ", seen);
    Throwable c = getCause();
    if (c != null) c.text(b, indent, "Caused by: ", seen);
  }
  private String text() { StringBuilder b = new StringBuilder(); text(b, "", "", new ArrayList<>()); return b.toString(); }
  public void printStackTrace() { printStackTrace(System.err); }
  public void printStackTrace(PrintStream s) { s.print(text()); }
  public void printStackTrace(PrintWriter s) { s.print(text()); }
}
