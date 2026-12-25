package java.io;

import java.nio.charset.*;

public class InputStreamReader extends Reader {
  private final InputStream in;
  private final Charset charset;
  private final int bad, none;
  // Bytes from at[0] to `n` are waiting. at[1] is for the characters, at[2] what the bytes before mean for the next ones.
  private final byte[] b = new byte[8192];
  private int n;
  private final int[] at = new int[3];
  // A single character is read as one of two, and the other one is kept, also when the reader is closed.
  private char second;
  private boolean kept, closed, broken;

  public InputStreamReader(InputStream in) { this(in, Charset.defaultCharset()); }
  public InputStreamReader(InputStream in, String charsetName) throws UnsupportedEncodingException { this(java.util.Objects.requireNonNull(in), Charset.named(charsetName)); }
  public InputStreamReader(InputStream in, Charset cs) { this(in, java.util.Objects.requireNonNull(java.util.Objects.requireNonNull(in) == in ? cs : null, "charset"), Charset.REPLACE, Charset.REPLACE); }
  /** Reports broken bytes, unless the decoder says something else. */
  public InputStreamReader(InputStream in, CharsetDecoder dec) { this(in, dec.charset(), dec.malformed(), dec.unmappable()); }
  private InputStreamReader(InputStream in, Charset cs, int bad, int none) { super(in); this.in = in; charset = cs; this.bad = bad; this.none = none; }

  public String getEncoding() { return closed ? null : charset.old(); }
  private void open() throws IOException { if (closed) throw new IOException("Stream closed"); }

  /** At least two characters of room. Waits for bytes only until there is a character. */
  private int fill(char[] c, int from, int to) throws IOException {
    boolean end = false;
    if (broken) throw new IllegalStateException("Current state = CODING_END, new state = CODING");
    at[1] = from;
    while (true) {
      int k = charset.decode(b, n, c, to, at, end, bad, none);
      if (k > 0) { broken = end; throw Charset.broken(k); }
      if (end || k < 0 || at[1] == to) break;
      if (at[1] > from && in.available() <= 0) break;
      System.arraycopy(b, at[0], b, 0, n - at[0]);
      n -= at[0];
      at[0] = 0;
      k = in.read(b, n, b.length - n);
      if (k == 0) throw new IOException("Underlying input stream returned zero bytes");
      if (k < 0) { end = true; if (at[1] == from && n == 0) break; } else n += k;
    }
    if (end) at[2] = 0;
    return at[1] == from ? -1 : at[1] - from;
  }
  private int one() throws IOException {
    if (kept) { kept = false; return second; }
    char[] c = new char[2];
    open();
    int k = fill(c, 0, 2);
    if (k < 0) return -1;
    if (k == 2) { second = c[1]; kept = true; }
    return c[0];
  }
  public int read() throws IOException { synchronized (lock) { return one(); } }
  public int read(char[] cbuf, int off, int len) throws IOException {
    synchronized (lock) {
      open();
      if (off < 0 || len < 0 || len > cbuf.length - off) throw new IndexOutOfBoundsException();
      if (len == 0) return 0;
      int k = 0;
      if (kept) { cbuf[off++] = second; kept = false; k = 1; if (--len == 0 || !waiting()) return 1; }
      if (len == 1) { int x = one(); if (x < 0) return k == 0 ? -1 : k; cbuf[off] = (char) x; return k + 1; }
      int m = fill(cbuf, off, off + len);
      return m < 0 ? k == 0 ? -1 : k : k + m;
    }
  }
  private boolean waiting() throws IOException { return at[0] < n || in.available() > 0; }
  public boolean ready() throws IOException { synchronized (lock) { open(); return kept || waiting(); } }
  public void close() throws IOException { synchronized (lock) { if (closed) return; try { in.close(); } finally { closed = true; } } }
}
