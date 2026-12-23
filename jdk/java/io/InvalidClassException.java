package java.io;

public class InvalidClassException extends ObjectStreamException {
  public String classname;
  public InvalidClassException(String m) { super(m); }
  public InvalidClassException(String c, String m) { super(m); classname = c; }
  @Override public String getMessage() { return classname == null ? super.getMessage() : classname + "; " + super.getMessage(); }
}
