package java.io;

public class FileOutputStream extends OutputStream {
  private final FileDescriptor fd;
  public FileOutputStream(String name) throws FileNotFoundException { this(name == null ? null : new File(name), false); }
  public FileOutputStream(String name, boolean append) throws FileNotFoundException { this(name == null ? null : new File(name), append); }
  public FileOutputStream(File file) throws FileNotFoundException { this(file, false); }
  public FileOutputStream(File file, boolean append) throws FileNotFoundException { fd = FileDescriptor.open(file, Sys.O_WRONLY | Sys.O_CREAT | (append ? Sys.O_APPEND : Sys.O_TRUNC)); }
  public FileOutputStream(FileDescriptor fdObj) { if (fdObj == null) throw new NullPointerException(); this.fd = fdObj; }
  public final FileDescriptor getFD() { return fd; }
  public void write(int b) throws IOException { fd.write(new byte[] {(byte) b}, 0, 1); }
  public void write(byte[] b, int off, int n) throws IOException { fd.write(b, off, n); }
  public void close() throws IOException { fd.close(); }
}
