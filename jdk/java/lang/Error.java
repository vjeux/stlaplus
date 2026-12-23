package java.lang;

public class Error extends Throwable {
  public Error() {}
  public Error(String m) { super(m); }
  public Error(String m, Throwable t) { super(m, t); }
  public Error(Throwable t) { super(t); }
}
