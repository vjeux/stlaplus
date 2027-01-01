package java.io;

import java.util.Objects;

/** Letters of an array. */
public class CharArrayReader extends Reader {
  protected char[] buf;
  protected int pos, markedPos, count;
  public CharArrayReader(char[] buf) { this.buf = buf; count = buf.length; }
  public CharArrayReader(char[] buf, int offset, int length) { if (offset < 0 || offset > buf.length || length < 0 || offset + length < 0) throw new IllegalArgumentException(); this.buf = buf; pos = markedPos = offset; count = Math.min(offset + length, buf.length); }
  private void open() throws IOException { if (buf == null) throw new IOException("Stream closed"); }
  public int read() throws IOException { synchronized (lock) { open(); return pos < count ? buf[pos++] : -1; } }
  public int read(char[] cbuf, int off, int len) throws IOException { synchronized (lock) { open(); Objects.checkFromIndexSize(off, len, cbuf.length); if (len == 0) return 0; if (pos >= count) return -1; int n = Math.min(len, count - pos); System.arraycopy(buf, pos, cbuf, off, n); pos += n; return n; } }
  public long skip(long n) throws IOException { synchronized (lock) { open(); long k = Math.max(0, Math.min(n, count - pos)); pos += (int) k; return k; } }
  public boolean ready() throws IOException { synchronized (lock) { open(); return count - pos > 0; } }
  public boolean markSupported() { return true; }
  public void mark(int readAheadLimit) throws IOException { synchronized (lock) { open(); markedPos = pos; } }
  public void reset() throws IOException { synchronized (lock) { open(); pos = markedPos; } }
  public void close() { synchronized (lock) { buf = null; } }
}
