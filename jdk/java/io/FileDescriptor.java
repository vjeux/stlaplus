package java.io;

public final class FileDescriptor {
  public static final FileDescriptor in = new FileDescriptor(0), out = new FileDescriptor(1), err = new FileDescriptor(2);
  int fd;
  /** 1 for a file, 2 for something that one may have to wait for; 0 if nobody has asked yet. */
  private byte kind;
  private static boolean regular(int fd) { long[] s = new long[8]; return Sys.fstat(fd, s) == 0 && (s[0] & 0170000) == 0100000; }
  public FileDescriptor() { fd = -1; }
  public FileDescriptor(int fd) { this.fd = fd; }
  public boolean valid() { return fd >= 0; }
  public void sync() throws SyncFailedException { if (Sys.sync(fd) < 0) throw new SyncFailedException("sync failed"); }

  void close() { int f = fd; fd = -1; if (f > 2) Sys.close(f); }
  static FileDescriptor open(File f, int flags) throws FileNotFoundException {
    if (f == null) throw new NullPointerException();
    if (f.broken()) throw new FileNotFoundException("Invalid file path");
    String path = f.getPath();
    int fd = Sys.open(File.zero(path), flags, 0666);
    if (fd >= 0 && (flags & 3) == 0) { long[] s = new long[8]; if (Sys.fstat(fd, s) == 0 && (s[0] & 0170000) == 0040000) { Sys.close(fd); fd = -21; } }
    if (fd < 0) throw new FileNotFoundException(path + " (" + Sys.error(fd) + ")");
    return new FileDescriptor(fd);
  }
  int read(byte[] b, int off, int n) throws IOException {
    if (b == null) throw new NullPointerException();
    if (off < 0 || n < 0 || n > b.length - off) throw new IndexOutOfBoundsException();
    if (n == 0) return 0;
    if (fd < 0) throw new IOException("Stream Closed");
    if (kind == 0) kind = (byte) (regular(fd) ? 1 : 2);
    int r = Sys.read(fd, b, off, n, kind == 1);
    // `Sys.read` reads a megabyte at most. Of a file, Java reads all that somebody wants in one call.
    if (kind == 1) for (int k = r; k == 1 << 20 && r < n && (k = Sys.read(fd, b, off + r, n - r, true)) > 0; ) r += k;
    if (r < 0) throw new IOException(Sys.error(r));
    return r == 0 ? -1 : r;
  }
  void write(byte[] b, int off, int n) throws IOException {
    if (b == null) throw new NullPointerException();
    if (off < 0 || n < 0 || n > b.length - off) throw new IndexOutOfBoundsException();
    if (n == 0) return;
    if (fd < 0) throw new IOException("Stream Closed");
    while (n > 0) { int r = Sys.write(fd, b, off, n); if (r < 0) throw new IOException(Sys.error(r)); off += r; n -= r; }
  }
}
