package java.io;

public class UncheckedIOException extends RuntimeException {
  public UncheckedIOException(String m, IOException e) { super(m, java.util.Objects.requireNonNull(e)); }
  public UncheckedIOException(IOException e) { super(java.util.Objects.requireNonNull(e)); }
  public IOException getCause() { return (IOException) super.getCause(); }
}
