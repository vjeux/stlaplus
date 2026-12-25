package java.io;

import java.nio.charset.Charset;
import java.nio.charset.CharsetEncoder;
import java.util.Objects;

/** The pieces that go to the stream below are the same as in Java. */
public class OutputStreamWriter extends Writer {
  private static final int MOST = 8192;
  private final OutputStream out;
  private final Charset charset;
  private byte[] b = new byte[512];
  private final int[] at = new int[3]; // place in `b`; whether text came before; what is wrong with the next character
  private final int bad, none; // what happens to half a pair, and to a character that the set does not have
  private char high; // a surrogate that waits for its other half
  private boolean closed;

  public OutputStreamWriter(OutputStream out) { this(out, Charset.defaultCharset()); }
  public OutputStreamWriter(OutputStream out, String charsetName) throws UnsupportedEncodingException { this(Objects.requireNonNull(out), Charset.named(charsetName)); }
  public OutputStreamWriter(OutputStream out, Charset cs) { this(out, Objects.requireNonNull(Objects.requireNonNull(out) == out ? cs : null, "charset"), Charset.REPLACE, Charset.REPLACE); }
  /** Reports what it can't write, unless the encoder says something else. */
  public OutputStreamWriter(OutputStream out, CharsetEncoder enc) { this(out, enc.charset(), enc.malformed(), enc.unmappable()); }
  private OutputStreamWriter(OutputStream out, Charset cs, int bad, int none) { super(out); this.out = out; charset = cs; this.bad = bad; this.none = none; }
  public String getEncoding() { return closed ? null : charset.old(); }
  private void open() throws IOException { if (closed) throw new IOException("Stream closed"); }
  private void push() throws IOException { int n = at[0]; at[0] = 0; if (n > 0) out.write(b, 0, n); }
/** An exception for the next character leaves the ones before it in the buffer. */
private int encode(char[] c, int from, int to, boolean last) throws IOException { int n = charset.encode(c, from, to, b, at, last, bad, none); if (at[2] != 0) throw Charset.failure(at[2]); return n; }
/** Whether the last character has to wait for its other half. The encoder for Latin-1 wants room before it looks at it. */
  private boolean waits(char c) { return Character.isHighSurrogate(c) && (at[0] < b.length || !charset.latin1()); }
  void flushBuffer() throws IOException { synchronized (lock) { open(); push(); } }

  @Override public void write(int c) throws IOException { write(new char[] {(char) c}, 0, 1); }
  @Override public void write(String str, int off, int n) throws IOException { if (n < 0) throw new IndexOutOfBoundsException(); char[] c = new char[n]; str.getChars(off, off + n, c, 0); write(c, 0, n); }
  @Override public Writer append(CharSequence s) throws IOException { write(String.valueOf(s)); return this; }
  @Override public void write(char[] cbuf, int off, int len) throws IOException {
    synchronized (lock) {
      open();
      if (off < 0 || len < 0 || len > cbuf.length - off) throw new IndexOutOfBoundsException();
      if (len == 0) return;
      int end = off + len;
      // The waiting half goes out together with the next character, before anything else.
      while (high != 0 && off < end) {
        char[] two = {high, cbuf[off++]};
        char next = 0;
        int k = 0;
        while ((k += encode(two, k, 2, false)) < 2) {
          if (k == 1 && waits(two[1])) { next = two[1]; break; }
          push();
        }
        high = next;
      }
      if (off == end) return;
      // The buffer grows for a long text, but what it has goes out first.
      int want = (int) Math.min((long) (end - off) * charset.most(), MOST);
      if (want > b.length) { push(); b = new byte[want]; }
      while (true) {
        off += encode(cbuf, off, end, false);
        if (off == end) return;
        if (off == end - 1 && waits(cbuf[off])) { high = cbuf[off]; return; }
        push();
      }
    }
  }
  @Override public void flush() throws IOException { synchronized (lock) { open(); push(); out.flush(); } }
  @Override public void close() throws IOException {
    synchronized (lock) {
      if (closed) return;
      try {
        char[] one = high != 0 ? new char[] {high} : new char[0];
        high = 0;
        while (encode(one, 0, one.length, true) < one.length || charset.unfinished(at)) push();
        push();
        out.flush();
      } finally { closed = true; out.close(); }
    }
  }
}
