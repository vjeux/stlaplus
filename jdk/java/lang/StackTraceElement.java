package java.lang;

public final class StackTraceElement implements java.io.Serializable {
  private final String cls, method, file;
  private final int line;

  public StackTraceElement(String cls, String method, String file, int line) { this.cls = cls; this.method = method; this.file = file; this.line = line; }
  public String getClassName() { return cls; }
  public String getMethodName() { return method; }
  public String getFileName() { return file; }
  public int getLineNumber() { return line; }
  public String toString() { return cls + "." + method + "(" + (file == null ? "Unknown Source" : line >= 0 ? file + ":" + line : file) + ")"; }
}
