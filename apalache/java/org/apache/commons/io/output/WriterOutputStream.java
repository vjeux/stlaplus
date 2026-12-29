package org.apache.commons.io.output;

import java.io.IOException;
import java.io.OutputStream;
import java.io.Writer;
import java.nio.charset.Charset;

/** Bytes as text for a Writer. What isn't a letter in the end comes when the next bytes do, and a wrong byte is an error. */
public final class WriterOutputStream extends OutputStream {
  /** What the stream gets. */
  public static final class Builder extends org.apache.commons.io.build.AbstractOriginSupplier<WriterOutputStream, Builder> {
    private Charset charset = Charset.defaultCharset();
    public Builder setCharset(Charset c) { charset = c; return this; }
    @Override public WriterOutputStream get() { return new WriterOutputStream(writer, charset); }
  }

  private final Writer writer;
  private final Charset charset;
  private byte[] rest = new byte[0];
  private final StringBuilder text = new StringBuilder();
  private WriterOutputStream(Writer w, Charset c) { writer = w; charset = c; }
  public static Builder builder() { return new Builder(); }

  @Override public void write(int b) throws IOException { write(new byte[] {(byte) b}, 0, 1); }
  @Override public void write(byte[] b) throws IOException { write(b, 0, b.length); }
  @Override public void write(byte[] b, int off, int n) throws IOException {
    byte[] a = new byte[rest.length + n]; System.arraycopy(rest, 0, a, 0, rest.length); System.arraycopy(b, off, a, rest.length, n);
    int k = whole(a); String t = new String(a, 0, k, charset); wrong(t, a, k); text.append(t); rest = new byte[a.length - k]; System.arraycopy(a, k, rest, 0, rest.length);
    if (text.length() >= 8192) out();
  }
  /** How many of these bytes are whole letters of UTF-8. */
  private static int whole(byte[] a) {
    int n = a.length;
    for (int i = n - 1; i >= 0 && i >= n - 3; i--) { int c = a[i] & 255; if (c < 128) return n; if (c >= 192) return n - i < (c >= 240 ? 4 : c >= 224 ? 3 : 2) ? i : n; }
    return n;
  }
  /** Whether some of these bytes are no letters: then there is a letter for it that they don't have themselves. */
  private void wrong(String t, byte[] a, int n) throws IOException {
    if (t.indexOf('\uFFFD') >= 0 && !java.util.Arrays.equals(t.getBytes(charset), n == a.length ? a : java.util.Arrays.copyOf(a, n))) throw new IOException("Unexpected coder result");
  }
  private void out() throws IOException { writer.write(text.toString()); text.setLength(0); }
  @Override public void flush() throws IOException { out(); writer.flush(); }
  @Override public void close() throws IOException { String t = new String(rest, charset); wrong(t, rest, rest.length); text.append(t); rest = new byte[0]; out(); writer.close(); }
}
