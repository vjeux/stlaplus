package java.nio.file;

public class NotDirectoryException extends FileSystemException {
  public NotDirectoryException(String file) { super(file); }
  public NotDirectoryException(String f, String o, String reason) { super(f, o, reason); }
}
