package java.io;

public class BufferedWriter extends Writer {
  private Writer out;
  private final char[] c;
  private int n;
  public BufferedWriter(Writer out) { this(out, 8192); }
  public BufferedWriter(Writer out, int size) { super(out); if (size <= 0) throw new IllegalArgumentException("Buffer size <= 0"); this.out = out; c = new char[size]; }
  private void open() throws IOException { if (out == null) throw new IOException("Stream closed"); }
  private void push() throws IOException { open(); if (n > 0) { out.write(c, 0, n); n = 0; } }
  public void write(int v) throws IOException { synchronized (lock) { open(); if (n >= c.length) push(); c[n++] = (char) v; } }
  public void write(char[] d, int off, int k) throws IOException {
    synchronized (lock) {
      open();
      InputStream.check(off, k, d.length);
      if (k >= c.length) { push(); out.write(d, off, k); return; }
      if (k > c.length - n) push();
      System.arraycopy(d, off, c, n, k);
      n += k;
    }
  }
  public void write(String s, int off, int k) throws IOException { char[] d = new char[Math.max(k, 0)]; if (k > 0) s.getChars(off, off + k, d, 0); write(d, 0, d.length); }
  public void newLine() throws IOException { write("\n"); }
  public void flush() throws IOException { synchronized (lock) { push(); out.flush(); } }
  public void close() throws IOException { synchronized (lock) { if (out == null) return; try { push(); } finally { Writer w = out; out = null; w.close(); } } }
}
