package java.io;

import java.util.Arrays;

public class BufferedInputStream extends FilterInputStream {
  protected volatile byte[] buf;
  protected int count, pos, markpos = -1, marklimit;

  public BufferedInputStream(InputStream in) { this(in, 8192); }
  public BufferedInputStream(InputStream in, int size) { super(in); if (size <= 0) throw new IllegalArgumentException("Buffer size <= 0"); buf = new byte[size]; }
  /** In Java the buffer is made when it is first used, so a size that is too large only fails then. */
  private void open() throws IOException { if (buf == null) throw new IOException("Stream closed"); }
  private void fill() throws IOException {
    if (markpos < 0) pos = 0;
    else if (pos >= buf.length) {
      if (markpos > 0) { int n = pos - markpos; System.arraycopy(buf, markpos, buf, 0, n); pos = n; markpos = 0; }
      else if (buf.length >= marklimit) { markpos = -1; pos = 0; }
      else buf = Arrays.copyOf(buf, Math.min(pos * 2, marklimit));
    }
    count = pos;
    int n = in.read(buf, pos, buf.length - pos);
    if (n > 0) count = n + pos;
  }
  public synchronized int read() throws IOException { open(); if (pos >= count) { fill(); if (pos >= count) return -1; } return buf[pos++] & 0xff; }
  private int part(byte[] b, int off, int n) throws IOException {
    int k = count - pos;
    if (k <= 0) { if (n >= buf.length && markpos < 0) return in.read(b, off, n); fill(); k = count - pos; if (k <= 0) return -1; }
    k = Math.min(k, n);
    System.arraycopy(buf, pos, b, off, k);
    pos += k;
    return k;
  }
  public synchronized int read(byte[] b, int off, int n) throws IOException {
    open();
    if (off < 0 || n < 0 || n > b.length - off) throw new IndexOutOfBoundsException();
    if (n == 0) return 0;
    int r = 0;
    while (true) {
      int k = part(b, off + r, n - r);
      if (k <= 0) return r == 0 ? k : r;
      r += k;
      if (r >= n || in.available() <= 0) return r;
    }
  }
  public synchronized long skip(long n) throws IOException {
    open();
    if (n <= 0) return 0;
    long k = count - pos;
    if (k <= 0) { if (markpos < 0) return in.skip(n); fill(); k = count - pos; if (k <= 0) return 0; }
    k = Math.min(k, n);
    pos += (int) k;
    return k;
  }
  public synchronized int available() throws IOException { open(); return count - pos + in.available(); }
  public synchronized void mark(int n) { marklimit = n; markpos = pos; }
  public synchronized void reset() throws IOException { open(); if (markpos < 0) throw new IOException("Resetting to invalid mark"); pos = markpos; }
  public boolean markSupported() { return true; }
  public void close() throws IOException { if (buf == null) return; buf = null; InputStream s = in; in = null; if (s != null) s.close(); }
}
