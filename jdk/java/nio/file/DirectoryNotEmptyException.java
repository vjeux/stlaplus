package java.nio.file;

public class DirectoryNotEmptyException extends FileSystemException {
  public DirectoryNotEmptyException(String f) { super(f); }
  public DirectoryNotEmptyException(String f, String o, String reason) { super(f, o, reason); }
}
