package java.util;

import java.io.FilterOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;

public class Base64 {
  private static final String ABC = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/", URL = ABC.substring(0, 62) + "-_";
  private static final byte[] NEW_LINE = {'\r', '\n'};
  private Base64() { }
  /** What each character stands for, -1 if it stands for nothing, -2 for the sign at the end. */
  private static byte[] values(String abc) { byte[] r = new byte[256]; Arrays.fill(r, (byte) -1); for (int i = 0; i < 64; i++) r[abc.charAt(i)] = (byte) i; r['='] = -2; return r; }

  public static Encoder getEncoder() { return Encoder.USUAL; }
  public static Encoder getUrlEncoder() { return Encoder.FOR_URLS; }
  public static Encoder getMimeEncoder() { return Encoder.MIME; }
  public static Encoder getMimeEncoder(int lineLength, byte[] lineSeparator) {
    Objects.requireNonNull(lineSeparator); for (byte b : lineSeparator) if (Decoder.USUAL.values[b & 255] != -1) throw new IllegalArgumentException("Illegal base64 line separator character 0x" + Integer.toString(b, 16));
    lineLength &= ~3; return lineLength <= 0 ? Encoder.USUAL : new Encoder(ABC, lineLength, lineSeparator, true);
  }
  public static Decoder getDecoder() { return Decoder.USUAL; }
  public static Decoder getUrlDecoder() { return Decoder.FOR_URLS; }
  public static Decoder getMimeDecoder() { return Decoder.MIME; }

  public static class Encoder {
    static final Encoder USUAL = new Encoder(ABC, 0, NEW_LINE, true), FOR_URLS = new Encoder(URL, 0, NEW_LINE, true), MIME = new Encoder(ABC, 76, NEW_LINE, true);
    private final String abc;
    private final int width;
    private final byte[] line;
    private final boolean full;
    private Encoder(String a, int w, byte[] l, boolean f) { abc = a; width = w; line = l; full = f; }
    public Encoder withoutPadding() { return full ? new Encoder(abc, width, line, false) : this; }

    private int length(int n) { long r = full ? (n + 2L) / 3 * 4 : (n * 4L + 2) / 3; if (width > 0 && r > 0) r += (r - 1) / width * line.length; if (r > Integer.MAX_VALUE) throw new OutOfMemoryError("Encoded size is too large"); return (int) r; }
    private int into(byte[] b, int from, int to, byte[] r) {
      int n = 0, at = 0;
      for (int i = from; i < to; i += 3) {
        if (width > 0 && at == width) { for (byte c : line) r[n++] = c; at = 0; }
        int k = Math.min(3, to - i), v = (b[i] & 255) << 16 | (k > 1 ? (b[i + 1] & 255) << 8 : 0) | (k > 2 ? b[i + 2] & 255 : 0);
        for (int j = 0; j <= k; j++) r[n++] = (byte) abc.charAt(v >> 18 - 6 * j & 63);
        if (full) for (int j = k; j < 3; j++) r[n++] = '=';
        at += 4;
      }
      return n;
    }
    public byte[] encode(byte[] src) { byte[] r = new byte[length(src.length)]; into(src, 0, src.length, r); return r; }
    public int encode(byte[] src, byte[] dst) { int n = length(src.length); if (dst.length < n) throw new IllegalArgumentException("Output byte array is too small for encoding all input bytes"); return into(src, 0, src.length, dst); }
    public String encodeToString(byte[] src) { return new String(encode(src), StandardCharsets.ISO_8859_1); }
    public ByteBuffer encode(ByteBuffer buffer) { byte[] b = new byte[buffer.remaining()]; buffer.get(b); return ByteBuffer.wrap(encode(b)); }
    /** Three bytes at a time; the last ones come when it is closed. */
    public OutputStream wrap(OutputStream os) { Objects.requireNonNull(os); return new Out(os, this); }
  }

  private static final class Out extends FilterOutputStream {
    private final Encoder e;
    private final byte[] part = new byte[3], four = new byte[4];
    private int n, at;
    private boolean closed;
    Out(OutputStream os, Encoder e) { super(os); this.e = e; }
    private void put(int k) throws IOException { if (k == 0) return; if (e.width > 0 && at == e.width) { out.write(e.line); at = 0; } int m = (e.full ? e : new Encoder(e.abc, 0, e.line, false)).into(part, 0, k, four); out.write(four, 0, m); at += 4; n = 0; }
    @Override public void write(int b) throws IOException { if (closed) throw new IOException("Stream is closed"); part[n++] = (byte) b; if (n == 3) put(3); }
    @Override public void write(byte[] b, int off, int len) throws IOException { if (closed) throw new IOException("Stream is closed"); if (off < 0 || len < 0 || len > b.length - off) throw new ArrayIndexOutOfBoundsException(); for (int i = 0; i < len; i++) write(b[off + i]); }
    @Override public void close() throws IOException { if (closed) return; closed = true; put(n); out.close(); }
  }

  public static class Decoder {
    private static final String SHORT = "Input byte[] should at least have 2 bytes for base64 bytes";
    static final Decoder USUAL = new Decoder(ABC, false), FOR_URLS = new Decoder(URL, false), MIME = new Decoder(ABC, true);
    private final byte[] values;
    private final boolean loose;
    private Decoder(String abc, boolean l) { values = values(abc); loose = l; }

    public byte[] decode(byte[] src) {
      byte[] r = new byte[(int) ((src.length + 3L) / 4 * 3)]; int n = into(src, r); return n == r.length ? r : Arrays.copyOf(r, n);
    }
    private int into(byte[] src, byte[] r) {
      int size = src.length; if (size == 0) return 0; if (size == 1 && !loose) throw new IllegalArgumentException(SHORT);
      // k characters of four are there, with v as their bits.
      int n = 0, v = 0, k = 0, i = 0;
      while (i < size) {
        int d = values[src[i++] & 255];
        if (d == -2) { if (k == 0 || k == 2 && (i == size || src[i++] != '=')) throw new IllegalArgumentException("Input byte array has wrong 4-byte ending unit"); break; }
        if (d < 0) { if (loose) continue; throw new IllegalArgumentException("Illegal base64 character " + Integer.toString(src[i - 1], 16)); }
        v = v << 6 | d;
        if (++k == 4) { r[n++] = (byte) (v >> 16); r[n++] = (byte) (v >> 8); r[n++] = (byte) v; k = v = 0; }
      }
      if (k == 1) throw new IllegalArgumentException("Last unit does not have enough valid bits");
      if (k == 2) r[n++] = (byte) (v >> 4);
      if (k == 3) { r[n++] = (byte) (v >> 10); r[n++] = (byte) (v >> 2); }
      while (i < size) if (!loose || values[src[i++] & 255] >= 0) throw new IllegalArgumentException("Input byte array has incorrect ending byte at " + i);
      return n;
    }
    public byte[] decode(String src) { return decode(src.getBytes(StandardCharsets.ISO_8859_1)); }
    public int decode(byte[] src, byte[] dst) { if (dst.length < room(src)) throw new IllegalArgumentException("Output byte array is too small for decoding all input bytes"); return into(src, dst); }
    /** How many bytes come out of a right text; whoever has fewer is told so before anything else. */
    private int room(byte[] src) {
      int n = src.length, signs = 0; if (n == 0 || n == 1 && loose) return 0; if (n == 1) throw new IllegalArgumentException(SHORT);
      if (loose) { n = 0; for (int i = 0; i < src.length && src[i] != '='; i++) if (values[src[i] & 255] >= 0) n++; } else if (src[n - 1] == '=') signs = src[n - 2] == '=' ? 2 : 1;
      if (signs == 0 && (n & 3) != 0) signs = 4 - (n & 3); return (int) ((n + 3L) / 4 * 3) - signs;
    }
    public ByteBuffer decode(ByteBuffer buffer) { int at = buffer.position(); byte[] b = new byte[buffer.remaining()]; buffer.get(b); try { return ByteBuffer.wrap(decode(b)); } catch (IllegalArgumentException e) { buffer.position(at); throw e; } }
    public InputStream wrap(InputStream is) { Objects.requireNonNull(is); return new In(is, this); }
  }

  private static final class In extends InputStream {
    private final InputStream in;
    private final Decoder d;
    private final byte[] ready = new byte[3];
    private int has, at;
    private boolean end, closed;
    In(InputStream in, Decoder d) { this.in = in; this.d = d; }
    /** The next bytes, up to three; none at the end. */
    private void more() throws IOException {
      int v = 0, k = 0; has = at = 0;
      while (k < 4) {
        int c = in.read();
        if (c < 0) { end = true; if (k == 0) return; if (k == 1) throw new IOException("Base64 stream has one un-decoded dangling byte."); break; }
        int x = d.values[c & 255];
        if (x == -2) { if (k == 0 || k == 1 || k == 2 && in.read() != '=' && !d.loose) throw new IOException("Illegal base64 ending sequence:" + (k < 2 ? 18 - 6 * k : 6)); end = true; break; }
        if (x < 0) { if (d.loose) continue; throw new IOException("Illegal base64 character 0x" + Integer.toHexString(c)); }
        v = v << 6 | x; k++;
      }
      v <<= 6 * (4 - k); for (int i = 0; i < k - 1; i++) ready[has++] = (byte) (v >> 16 - 8 * i);
    }
    @Override public int read() throws IOException { byte[] b = new byte[1]; return read(b, 0, 1) == -1 ? -1 : b[0] & 255; }
    @Override public int read(byte[] b, int off, int len) throws IOException {
      if (closed) throw new IOException("Stream is closed"); Objects.checkFromIndexSize(off, len, b.length); if (len == 0) return 0; int n = 0;
      while (n < len) { if (at == has) { if (end) break; more(); if (at == has) break; } b[off + n++] = ready[at++]; } return n == 0 ? -1 : n;
    }
    @Override public int available() throws IOException { if (closed) throw new IOException("Stream is closed"); return in.available(); }
    @Override public void close() throws IOException { if (!closed) { closed = true; in.close(); } }
  }
}
