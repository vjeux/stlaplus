package java.io;

public class FileOutputStream extends OutputStream {
  private final FileDescriptor fd;
  public FileOutputStream(String name) throws FileNotFoundException { this(new File(name), false); }
  public FileOutputStream(String name, boolean append) throws FileNotFoundException { this(new File(name), append); }
  public FileOutputStream(File f) throws FileNotFoundException { this(f, false); }
  public FileOutputStream(File f, boolean append) throws FileNotFoundException { fd = FileDescriptor.open(f.getPath(), Sys.O_WRONLY | Sys.O_CREAT | (append ? Sys.O_APPEND : Sys.O_TRUNC)); }
  public FileOutputStream(FileDescriptor fd) { this.fd = fd; }
  public final FileDescriptor getFD() { return fd; }
  public void write(int b) throws IOException { fd.write(new byte[] {(byte) b}, 0, 1); }
  public void write(byte[] b, int off, int n) throws IOException { fd.write(b, off, n); }
  public void close() throws IOException { fd.close(); }
}
