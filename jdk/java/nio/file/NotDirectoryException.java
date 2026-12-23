package java.nio.file;

public class NotDirectoryException extends FileSystemException {
  public NotDirectoryException(String f) { super(f); }
  public NotDirectoryException(String f, String o, String reason) { super(f, o, reason); }
}
