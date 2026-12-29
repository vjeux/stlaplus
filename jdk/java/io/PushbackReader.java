package java.io;

import java.util.Objects;

/** Letters can go back into it. */
public class PushbackReader extends FilterReader {
  private char[] buf;
  private int pos;
  public PushbackReader(Reader in, int size) { super(in); if (size <= 0) throw new IllegalArgumentException("size <= 0"); buf = new char[size]; pos = size; }
  public PushbackReader(Reader in) { this(in, 1); }
  private void open() throws IOException { if (buf == null) throw new IOException("Stream closed"); }
  public int read() throws IOException { synchronized (lock) { open(); return pos < buf.length ? buf[pos++] : super.read(); } }
  public int read(char[] b, int off, int n) throws IOException {
    synchronized (lock) {
      open(); Objects.requireNonNull(b); Objects.checkFromIndexSize(off, n, b.length); if (n == 0) return 0; int k = Math.min(n, buf.length - pos); if (k > 0) { System.arraycopy(buf, pos, b, off, k); pos += k; off += k; n -= k; }
      if (n == 0) return k; int r = super.read(b, off, n); return r == -1 ? k == 0 ? -1 : k : k + r;
    }
  }
  public void unread(int c) throws IOException { synchronized (lock) { open(); if (pos == 0) throw new IOException("Pushback buffer overflow"); buf[--pos] = (char) c; } }
  public void unread(char[] b, int off, int n) throws IOException { synchronized (lock) { open(); if (n > pos) throw new IOException("Pushback buffer overflow"); pos -= n; System.arraycopy(b, off, buf, pos, n); } }
  public void unread(char[] b) throws IOException { unread(b, 0, b.length); }
  public boolean ready() throws IOException { synchronized (lock) { open(); return pos < buf.length || super.ready(); } }
  public void mark(int n) throws IOException { throw new IOException("mark/reset not supported"); }
  public void reset() throws IOException { throw new IOException("mark/reset not supported"); }
  public boolean markSupported() { return false; }
  public void close() throws IOException { synchronized (lock) { super.close(); buf = null; } }
  public long skip(long n) throws IOException { if (n < 0) throw new IllegalArgumentException("skip value is negative"); synchronized (lock) { open(); int k = buf.length - pos; if (k > 0) { if (n <= k) { pos += (int) n; return n; } pos = buf.length; n -= k; } return k + super.skip(n); } }
}
