package java.io;

import java.nio.charset.Charset;

public class InputStreamReader extends Reader {
  private final InputStream in;
  private final Charset charset;
  private byte[] b = new byte[8192];
  private int bn;
  private char[] c = new char[0];
  private int at;
  private boolean closed;

  public InputStreamReader(InputStream in) { this(in, Charset.defaultCharset()); }
  public InputStreamReader(InputStream in, String cs) throws UnsupportedEncodingException { this(in, Charset.named(cs)); }
  public InputStreamReader(InputStream in, Charset cs) { super(in); this.in = in; charset = cs; }
  public String getEncoding() { return closed ? null : charset.utf8() ? "UTF8" : charset.name(); }
  /** Bytes at the end that belong to a character not all of which has arrived. */
  private int partial() {
    if (!charset.utf8()) return charset.name().startsWith("UTF-16") ? bn & 1 : 0;
    for (int i = 1; i <= 3 && i <= bn; i++) {
      int x = b[bn - i] & 0xff;
      if (x < 0x80) return 0;
      if (x >= 0xc0) { int need = x >= 0xf0 ? 4 : x >= 0xe0 ? 3 : 2; return need > i ? i : 0; }
    }
    return 0;
  }
  private boolean fill() throws IOException {
    while (at >= c.length) {
      int n = in.read(b, bn, b.length - bn);
      if (n < 0) { if (bn == 0) return false; c = charset.decode(b, 0, bn); bn = 0; at = 0; return c.length > 0; }
      bn += n;
      int keep = partial();
      c = charset.decode(b, 0, bn - keep);
      System.arraycopy(b, bn - keep, b, 0, keep);
      bn = keep;
      at = 0;
    }
    return true;
  }
  public int read() throws IOException { synchronized (lock) { if (closed) throw new IOException("Stream closed"); return fill() ? c[at++] : -1; } }
  public int read(char[] d, int off, int n) throws IOException {
    synchronized (lock) {
      if (closed) throw new IOException("Stream closed");
      InputStream.check(off, n, d.length);
      if (n == 0) return 0;
      if (!fill()) return -1;
      n = Math.min(n, c.length - at);
      System.arraycopy(c, at, d, off, n);
      at += n;
      return n;
    }
  }
  public boolean ready() throws IOException { return at < c.length || in.available() > 0; }
  public void close() throws IOException { synchronized (lock) { closed = true; in.close(); } }
}
