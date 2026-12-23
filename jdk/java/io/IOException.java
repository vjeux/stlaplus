package java.io;

public class IOException extends Exception {
  public IOException() {}
  public IOException(String m) { super(m); }
  public IOException(String m, Throwable t) { super(m, t); }
  public IOException(Throwable t) { super(t); }
}
