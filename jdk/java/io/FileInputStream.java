package java.io;

public class FileInputStream extends InputStream {
  private final FileDescriptor fd;
  public FileInputStream(String name) throws FileNotFoundException { this(name == null ? null : new File(name)); }
  public FileInputStream(File file) throws FileNotFoundException { fd = FileDescriptor.open(file, Sys.O_RDONLY); }
  public FileInputStream(FileDescriptor fdObj) { if (fdObj == null) throw new NullPointerException(); this.fd = fdObj; }
  public final FileDescriptor getFD() { return fd; }
  public int read() throws IOException { byte[] b = new byte[1]; return fd.read(b, 0, 1) < 0 ? -1 : b[0] & 0xff; }
  public int read(byte[] b, int off, int n) throws IOException { return fd.read(b, off, n); }
  public long skip(long n) throws IOException { long a = Sys.seek(fd.fd, 0, 1); if (a < 0) return super.skip(n); long z = Sys.seek(fd.fd, n, 1); if (z < 0) throw new IOException(Sys.error((int) z)); return z - a; }
  public int available() throws IOException {
    if (fd.fd < 0) throw new IOException("Stream Closed");
    long[] s = new long[8];
    long at = Sys.seek(fd.fd, 0, 1);
    // Windows says how much is in a pipe, and knows no answer for some other things.
    if (Sys.windows() && at < 0) { if (at != -29) throw new IOException(Sys.error((int) at)); return Sys.fstat(fd.fd, s) < 0 ? 0 : (int) Math.min(Integer.MAX_VALUE, s[1]); }
    if (at < 0 || Sys.fstat(fd.fd, s) < 0) return Sys.poll(fd.fd, 1, 0) > 0 ? 1 : 0;
    return (int) Math.max(0, Math.min(Integer.MAX_VALUE, s[1] - at));
  }
  public void close() throws IOException { fd.close(); }
}
