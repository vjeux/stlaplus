package java.io;

public abstract class Writer implements Appendable, Closeable, Flushable {
  protected Object lock;
  protected Writer() { lock = this; }
  protected Writer(Object lock) { if (lock == null) throw new NullPointerException(); this.lock = lock; }
  public void write(int c) throws IOException { write(new char[] {(char) c}, 0, 1); }
  public void write(char[] cbuf) throws IOException { write(cbuf, 0, cbuf.length); }
  public abstract void write(char[] c, int off, int n) throws IOException;
  public void write(String str) throws IOException { write(str, 0, str.length()); }
  public void write(String str, int off, int n) throws IOException { char[] c = new char[n]; str.getChars(off, off + n, c, 0); write(c, 0, n); }
  public Writer append(CharSequence s) throws IOException { write(String.valueOf(s)); return this; }
  public Writer append(CharSequence s, int a, int b) throws IOException { return append((s == null ? "null" : s).subSequence(a, b)); }
  public Writer append(char c) throws IOException { write(c); return this; }
  public abstract void flush() throws IOException;
  public abstract void close() throws IOException;
}
