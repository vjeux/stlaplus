package java.lang;

public class TypeNotPresentException extends RuntimeException {
  private final String typeName;
  public TypeNotPresentException(String typeName, Throwable t) { super("Type " + typeName + " not present", t); this.typeName = typeName; }
  public String typeName() { return typeName; }
}
