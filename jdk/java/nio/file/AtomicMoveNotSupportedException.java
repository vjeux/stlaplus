package java.nio.file;

public class AtomicMoveNotSupportedException extends FileSystemException {
  public AtomicMoveNotSupportedException(String f, String o, String reason) { super(f, o, reason); }
}
