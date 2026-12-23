package java.lang;

public class LinkageError extends Error {
  public LinkageError() {}
  public LinkageError(String m) { super(m); }
  public LinkageError(String m, Throwable t) { super(m, t); }
}
