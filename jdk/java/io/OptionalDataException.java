package java.io;

public class OptionalDataException extends ObjectStreamException {
  public int length;
  public boolean eof;
  OptionalDataException(int n) { length = n; }
  OptionalDataException(boolean end) { eof = end; }
}
