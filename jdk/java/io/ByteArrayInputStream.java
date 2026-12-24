package java.io;

public class ByteArrayInputStream extends InputStream {
  protected byte[] buf;
  protected int pos, mark, count;
  public ByteArrayInputStream(byte[] buf) { this.buf = buf; count = buf.length; }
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
  public synchronized long skip(long n) { long k = Math.min(n, count - pos); if (n < count - pos) k = n < 0 ? 0 : n; pos += (int) k; return k; }
  public synchronized byte[] readAllBytes() { byte[] r = java.util.Arrays.copyOfRange(buf, pos, count); pos = count; return r; }
  public int readNBytes(byte[] b, int off, int n) { int k = read(b, off, n); return k < 0 ? 0 : k; }
  public synchronized long transferTo(OutputStream out) throws IOException { int k = count - pos; if (k > 0) out.write(buf, pos, k); pos = count; return k; }
  public synchronized int available() { return count - pos; }
  public boolean markSupported() { return true; }
  public void mark(int limit) { mark = pos; }
  public synchronized void reset() { pos = mark; }
  public void close() throws IOException {}
}
