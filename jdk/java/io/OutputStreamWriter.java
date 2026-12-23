package java.io;

import java.nio.charset.Charset;

public class OutputStreamWriter extends Writer {
  private final OutputStream out;
  private final Charset charset;
  private final byte[] b = new byte[8192];
  private int n;
  private char high; // a surrogate that waits for its other half
  private boolean closed;

  public OutputStreamWriter(OutputStream out) { this(out, Charset.defaultCharset()); }
  public OutputStreamWriter(OutputStream out, String cs) throws UnsupportedEncodingException { this(out, Charset.named(cs)); }
  public OutputStreamWriter(OutputStream out, Charset cs) { super(out); this.out = out; charset = cs; }
  public String getEncoding() { return closed ? null : charset.utf8() ? "UTF8" : charset.name(); }
  private void push() throws IOException { if (n > 0) { out.write(b, 0, n); n = 0; } }
  public void write(char[] c, int off, int len) throws IOException {
    synchronized (lock) {
      if (closed) throw new IOException("Stream closed");
      InputStream.check(off, len, c.length);
      if (len == 0) return;
      if (high != 0) { char[] d = new char[len + 1]; d[0] = high; System.arraycopy(c, off, d, 1, len); c = d; off = 0; len++; high = 0; }
      if (Character.isHighSurrogate(c[off + len - 1])) high = c[off + --len];
      byte[] e = charset.encode(c, off, len);
      if (e.length > b.length - n) push();
      if (e.length > b.length) out.write(e, 0, e.length); else { System.arraycopy(e, 0, b, n, e.length); n += e.length; }
    }
  }
  public void flush() throws IOException { synchronized (lock) { if (closed) throw new IOException("Stream closed"); push(); out.flush(); } }
  public void close() throws IOException { synchronized (lock) { if (closed) return; try { if (high != 0) { n += 1; b[n - 1] = '?'; high = 0; } push(); out.flush(); } finally { closed = true; out.close(); } } }
}
