package java.io;

public abstract class Reader implements Readable, Closeable {
  protected Object lock;
  protected Reader() { lock = this; }
  protected Reader(Object lock) { if (lock == null) throw new NullPointerException(); this.lock = lock; }
  public int read() throws IOException { char[] c = new char[1]; return read(c, 0, 1) < 0 ? -1 : c[0]; }
  public int read(char[] cbuf) throws IOException { return read(cbuf, 0, cbuf.length); }
  public abstract int read(char[] c, int off, int n) throws IOException;
  public long skip(long n) throws IOException { if (n < 0) throw new IllegalArgumentException("skip value is negative"); long left = n; char[] c = new char[(int) Math.min(n, 8192)]; while (left > 0) { int k = read(c, 0, (int) Math.min(left, c.length)); if (k < 0) break; left -= k; } return n - left; }
  public boolean ready() throws IOException { return false; }
  public boolean markSupported() { return false; }
  public void mark(int n) throws IOException { throw new IOException("mark() not supported"); }
  public void reset() throws IOException { throw new IOException("reset() not supported"); }
  public abstract void close() throws IOException;
  public long transferTo(Writer out) throws IOException { java.util.Objects.requireNonNull(out, "out"); char[] c = new char[8192]; long t = 0; for (int n; (n = read(c, 0, c.length)) >= 0; t += n) out.write(c, 0, n); return t; }
  public int read(java.nio.CharBuffer target) throws IOException { if (!target.hasArray()) throw new java.nio.ReadOnlyBufferException(); char[] c = new char[target.remaining()]; int n = read(c, 0, c.length); if (n > 0) target.put(c, 0, n); return n; }
}
