package java.io;

public class StreamCorruptedException extends ObjectStreamException {
  public StreamCorruptedException() {}
  public StreamCorruptedException(String m) { super(m); }
}
