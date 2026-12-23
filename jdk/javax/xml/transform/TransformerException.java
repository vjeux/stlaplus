package javax.xml.transform;

public class TransformerException extends Exception {
  public TransformerException(String m) { super(m); }
  public TransformerException(Throwable t) { super(t); }
  public TransformerException(String m, Throwable t) { super(m, t); }
}
