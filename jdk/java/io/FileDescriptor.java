package java.io;

public final class FileDescriptor {
  public static final FileDescriptor in = new FileDescriptor(0), out = new FileDescriptor(1), err = new FileDescriptor(2);
  int fd;
  public FileDescriptor() { fd = -1; }
  public FileDescriptor(int fd) { this.fd = fd; }
  public boolean valid() { return fd >= 0; }
  public void sync() throws SyncFailedException { if (Sys.sync(fd) < 0) throw new SyncFailedException("sync failed"); }

  void close() { int f = fd; fd = -1; if (f > 2) Sys.close(f); }
  static FileDescriptor open(String path, int flags) throws FileNotFoundException {
    int fd = path.indexOf('\0') >= 0 ? -2 : Sys.open(File.zero(path), flags, 0666);
    if (fd >= 0 && (flags & 3) == 0) { long[] s = new long[8]; if (Sys.fstat(fd, s) == 0 && (s[0] & 0170000) == 0040000) { Sys.close(fd); fd = -21; } }
    if (fd < 0) throw new FileNotFoundException(path + " (" + Sys.error(fd) + ")");
    return new FileDescriptor(fd);
  }
  int read(byte[] b, int off, int n) throws IOException {
    InputStream.check(off, n, b.length);
    if (n == 0) return 0;
    if (fd < 0) throw new IOException("Stream Closed");
    int r = Sys.read(fd, b, off, n);
    if (r < 0) throw new IOException(Sys.error(r));
    return r == 0 ? -1 : r;
  }
  void write(byte[] b, int off, int n) throws IOException {
    InputStream.check(off, n, b.length);
    if (fd < 0) throw new IOException("Stream Closed");
    while (n > 0) { int r = Sys.write(fd, b, off, n); if (r < 0) throw new IOException(Sys.error(r)); off += r; n -= r; }
  }
}
