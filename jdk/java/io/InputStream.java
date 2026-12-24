package java.io;

import java.util.Arrays;

public abstract class InputStream implements Closeable {
  public InputStream() {}
  public static InputStream nullInputStream() { return new ByteArrayInputStream(new byte[0]); }
  public abstract int read() throws IOException;
  public int read(byte[] b) throws IOException { return read(b, 0, b.length); }
  public int read(byte[] b, int off, int n) throws IOException {
    java.util.Objects.requireNonNull(b);
    check(off, n, b.length);
    if (n == 0) return 0;
    int c = read();
    if (c < 0) return -1;
    b[off] = (byte) c;
    int i = 1;
    for (; i < n; i++) { c = read(); if (c < 0) break; b[off + i] = (byte) c; }
    return i;
  }
  static void check(int off, int n, int len) { if (off < 0 || n < 0 || n > len - off) throw new IndexOutOfBoundsException("Range [" + off + ", " + off + " + " + n + ") out of bounds for length " + len); }
  public byte[] readAllBytes() throws IOException { return readNBytes(Integer.MAX_VALUE); }
  public byte[] readNBytes(int max) throws IOException {
    if (max < 0) throw new IllegalArgumentException("len < 0");
    byte[] b = new byte[Math.min(max, 8192)];
    int n = 0;
    while (n < max) {
      if (n == b.length) b = Arrays.copyOf(b, Math.min(max, n * 2));
      int k = read(b, n, b.length - n);
      if (k < 0) break;
      n += k;
    }
    return n == b.length ? b : Arrays.copyOf(b, n);
  }
  public int readNBytes(byte[] b, int off, int n) throws IOException { check(off, n, b.length); int r = 0; while (r < n) { int k = read(b, off + r, n - r); if (k < 0) break; r += k; } return r; }
  public long skip(long n) throws IOException {
    byte[] b = new byte[(int) Math.min(2048, Math.max(n, 0))];
    long left = n;
    while (left > 0) { int k = read(b, 0, (int) Math.min(b.length, left)); if (k < 0) break; left -= k; }
    return n - left;
  }
  public int available() throws IOException { return 0; }
  public void close() throws IOException {}
  public void mark(int limit) {}
  public void reset() throws IOException { throw new IOException("mark/reset not supported"); }
  public boolean markSupported() { return false; }
  public long transferTo(OutputStream out) throws IOException { java.util.Objects.requireNonNull(out, "out"); byte[] b = new byte[8192]; long t = 0; for (int n; (n = read(b, 0, b.length)) >= 0; t += n) out.write(b, 0, n); return t; }
}
