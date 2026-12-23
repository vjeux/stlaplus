package java.nio.file;

public class AccessDeniedException extends FileSystemException {
  public AccessDeniedException(String f) { super(f); }
  public AccessDeniedException(String f, String o, String reason) { super(f, o, reason); }
}
