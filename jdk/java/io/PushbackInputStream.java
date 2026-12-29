package java.io;

import java.util.Objects;

/** Bytes can go back into it. */
public class PushbackInputStream extends FilterInputStream {
  protected byte[] buf;
  protected int pos;
  public PushbackInputStream(InputStream in, int size) { super(in); if (size <= 0) throw new IllegalArgumentException("size <= 0"); buf = new byte[size]; pos = size; }
  public PushbackInputStream(InputStream in) { this(in, 1); }
  private void open() throws IOException { if (in == null) throw new IOException("Stream closed"); }
  public int read() throws IOException { open(); return pos < buf.length ? buf[pos++] & 255 : super.read(); }
  public int read(byte[] b, int off, int n) throws IOException {
    open(); Objects.requireNonNull(b); Objects.checkFromIndexSize(off, n, b.length); if (n == 0) return 0; int k = Math.min(n, buf.length - pos); if (k > 0) { System.arraycopy(buf, pos, b, off, k); pos += k; off += k; n -= k; }
    if (n == 0) return k; int r = super.read(b, off, n); return r == -1 ? k == 0 ? -1 : k : k + r;
  }
  public void unread(int b) throws IOException { open(); if (pos == 0) throw new IOException("Push back buffer is full"); buf[--pos] = (byte) b; }
  public void unread(byte[] b, int off, int n) throws IOException { open(); if (n > pos) throw new IOException("Push back buffer is full"); pos -= n; System.arraycopy(b, off, buf, pos, n); }
  public void unread(byte[] b) throws IOException { unread(b, 0, b.length); }
  public int available() throws IOException { open(); int n = buf.length - pos, k = super.available(); return n > Integer.MAX_VALUE - k ? Integer.MAX_VALUE : n + k; }
  public long skip(long n) throws IOException { open(); if (n <= 0) return 0; int k = buf.length - pos; if (k >= n) { pos += (int) n; return n; } if (k > 0) { pos = buf.length; n -= k; } return k + super.skip(n); }
  public boolean markSupported() { return false; }
  public void mark(int n) { }
  public void reset() throws IOException { throw new IOException("mark/reset not supported"); }
  public void close() throws IOException { if (in == null) return; in.close(); in = null; buf = null; }
}
