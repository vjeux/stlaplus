package java.io;

import java.util.Arrays;

/** The pieces that go to the writer below are the same as in Java. Files that are open twice depend on it. */
public class BufferedWriter extends Writer {
  private Writer out;
  private char[] c;      // grows up to `max`
  private final int max;
  private int n;
  public BufferedWriter(Writer out) { this(out, 8192); }
  public BufferedWriter(Writer out, int size) { super(out); if (size <= 0) throw new IllegalArgumentException("Buffer size <= 0"); this.out = out; max = size; c = new char[Math.min(size, 512)]; }
  private void open() throws IOException { if (out == null) throw new IOException("Stream closed"); }
  private void room(int k) { if (k > c.length) c = Arrays.copyOf(c, Math.min(max, Math.max(k, 2 * c.length))); }
  void flushBuffer() throws IOException { synchronized (lock) { open(); if (n > 0) { out.write(c, 0, n); n = 0; } } }
  @Override public void write(int v) throws IOException { synchronized (lock) { open(); if (n >= max) flushBuffer(); room(n + 1); c[n++] = (char) v; } }
  @Override public void write(char[] cbuf, int off, int k) throws IOException {
    synchronized (lock) {
      open();
      if (off < 0 || k < 0 || k > cbuf.length - off) throw new IndexOutOfBoundsException();
      if (k >= max) { flushBuffer(); out.write(cbuf, off, k); return; }
      while (k > 0) {
        int m = Math.min(max - n, k);
        room(n + m);
        System.arraycopy(cbuf, off, c, n, m);
        off += m; k -= m; n += m;
        if (n >= max) flushBuffer();
      }
    }
  }
  /** Long strings go through the buffer, long arrays do not. */
  @Override public void write(String s, int off, int k) throws IOException {
    synchronized (lock) {
      open();
      while (k > 0) {
        int m = Math.min(max - n, k);
        room(n + m);
        s.getChars(off, off + m, c, n);
        off += m; k -= m; n += m;
        if (n >= max) flushBuffer();
      }
    }
  }
  public void newLine() throws IOException { write(System.lineSeparator()); }
  @Override public void flush() throws IOException { synchronized (lock) { flushBuffer(); out.flush(); } }
  @Override public void close() throws IOException { synchronized (lock) { if (out == null) return; Writer w = out; try { flushBuffer(); } finally { out = null; w.close(); } } }
}
