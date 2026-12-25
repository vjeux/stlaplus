package java.nio.file;

public class FileSystemException extends java.io.IOException {
  private final String file, other;
  public FileSystemException(String file) { this(file, null, null); }
  public FileSystemException(String f, String o, String reason) { super(reason); file = f; other = o; }
  public String getFile() { return file; }
  public String getReason() { return super.getMessage(); }
  public String getMessage() { if (file == null && other == null) return getReason(); return (file == null ? "" : file) + (other == null ? "" : " -> " + other) + (getReason() == null ? "" : ": " + getReason()); }
}
