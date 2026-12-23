package java.io;

import java.nio.charset.Charset;
import java.nio.charset.CharsetEncoder;

/** The pieces that go to the stream below are the same as in Java. */
public class OutputStreamWriter extends Writer {
  private static final int MOST = 8192;
  private final OutputStream out;
  private final Charset charset;
  private byte[] b = new byte[512];
  private final int[] at = new int[2]; // place in `b`; whether text came before
  private char high; // a surrogate that waits for its other half
  private boolean closed;

  public OutputStreamWriter(OutputStream out) { this(out, Charset.defaultCharset()); }
  public OutputStreamWriter(OutputStream out, String cs) throws UnsupportedEncodingException { this(out, Charset.named(cs)); }
  public OutputStreamWriter(OutputStream out, Charset cs) { super(out); this.out = out; charset = cs; }
  public OutputStreamWriter(OutputStream out, CharsetEncoder e) { this(out, e.charset()); }
  public String getEncoding() { return closed ? null : charset.utf8() ? "UTF8" : charset.name(); }
  private void open() throws IOException { if (closed) throw new IOException("Stream closed"); }
  private void push() throws IOException { int n = at[0]; at[0] = 0; if (n > 0) out.write(b, 0, n); }
  /** Whether the last character has to wait for its other half. The encoder for Latin-1 wants room before it looks at it. */
  private boolean waits(char c) { return Character.isHighSurrogate(c) && (at[0] < b.length || !charset.latin1()); }
  void flushBuffer() throws IOException { synchronized (lock) { open(); push(); } }

  @Override public void write(int c) throws IOException { write(new char[] {(char) c}, 0, 1); }
  @Override public void write(String s, int off, int n) throws IOException { if (n < 0) throw new IndexOutOfBoundsException(); char[] c = new char[n]; s.getChars(off, off + n, c, 0); write(c, 0, n); }
  @Override public Writer append(CharSequence s) throws IOException { write(String.valueOf(s)); return this; }
  @Override public void write(char[] c, int off, int len) throws IOException {
    synchronized (lock) {
      open();
      InputStream.check(off, len, c.length);
      if (len == 0) return;
      int end = off + len;
      // The waiting half goes out together with the next character, before anything else.
      while (high != 0 && off < end) {
        char[] two = {high, c[off++]};
        high = 0;
        int k = 0;
        while ((k += charset.encode(two, k, 2, b, at, false)) < 2) {
          if (k == 1 && waits(two[1])) { high = two[1]; break; }
          push();
        }
      }
      if (off == end) return;
      // The buffer grows for a long text, but what it has goes out first.
      int want = (int) Math.min((long) (end - off) * charset.most(), MOST);
      if (want > b.length) { push(); b = new byte[want]; }
      while (true) {
        off += charset.encode(c, off, end, b, at, false);
        if (off == end) return;
        if (off == end - 1 && waits(c[off])) { high = c[off]; return; }
        push();
      }
    }
  }
  @Override public void flush() throws IOException { synchronized (lock) { open(); push(); out.flush(); } }
  @Override public void close() throws IOException {
    synchronized (lock) {
      if (closed) return;
      try {
        if (high != 0) { char[] one = {high}; high = 0; while (charset.encode(one, 0, 1, b, at, true) == 0) push(); }
        push();
        out.flush();
      } finally { closed = true; out.close(); }
    }
  }
}
