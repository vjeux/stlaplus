package java.io;

public class ByteArrayInputStream extends InputStream {
  protected byte[] buf;
  protected int pos, mark, count;
  public ByteArrayInputStream(byte[] b) { buf = b; count = b.length; }
  public ByteArrayInputStream(byte[] b, int off, int n) { buf = b; pos = mark = off; count = Math.min(off + n, b.length); }
  public synchronized int read() { return pos < count ? buf[pos++] & 0xff : -1; }
  public synchronized int read(byte[] b, int off, int n) {
    check(off, n, b.length);
    if (pos >= count) return -1;
    n = Math.min(n, count - pos);
    if (n <= 0) return 0;
    System.arraycopy(buf, pos, b, off, n);
    pos += n;
    return n;
  }
  public synchronized long skip(long n) { long k = Math.max(0, Math.min(n, count - pos)); pos += (int) k; return k; }
  public synchronized int available() { return count - pos; }
  public boolean markSupported() { return true; }
  public void mark(int limit) { mark = pos; }
  public synchronized void reset() { pos = mark; }
  public void close() throws IOException {}
}
