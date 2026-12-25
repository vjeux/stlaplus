package java.io;

public abstract class ObjectStreamException extends IOException {
  public ObjectStreamException() {}
  public ObjectStreamException(String message) { super(message); }
}
