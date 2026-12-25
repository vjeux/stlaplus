package java.util.zip;

import java.io.*;

/** Compresses with repeated strings and the fixed code of RFC 1951. */
public class GZIPOutputStream extends FilterOutputStream {
  private static final int[] LENGTH = {3, 4, 5, 6, 7, 8, 9, 10, 11, 13, 15, 17, 19, 23, 27, 31, 35, 43, 51, 59, 67, 83, 99, 115, 131, 163, 195, 227, 258, 259};
  private static final int[] DIST = {1, 2, 3, 4, 5, 7, 9, 13, 17, 25, 33, 49, 65, 97, 129, 193, 257, 385, 513, 769, 1025, 1537, 2049, 3073, 4097, 6145, 8193, 12289, 16385, 24577, 32769};
  private static final int HALF = 32768;
  private final CRC32 crc = new CRC32();
  private final byte[] w = new byte[2 * HALF]; // the last half is where new bytes go
  private final int[] head = new int[1 << 13];
  private int at = HALF;
  private long total;
  private int bits, bitCount;
  private boolean finished;
  private final byte[] outBuf = new byte[4096];
  private int outAt;

  public GZIPOutputStream(OutputStream out) throws IOException { this(out, 512); }
  public GZIPOutputStream(OutputStream out, int size) throws IOException { super(out); if (out == null) throw new NullPointerException(); if (size <= 0) throw new IllegalArgumentException("buffer size <= 0"); out.write(new byte[] {0x1f, (byte) 0x8b, 8, 0, 0, 0, 0, 0, 0, (byte) 0xff}); java.util.Arrays.fill(head, -1); }

  private void raw(int b) throws IOException { if (outAt == outBuf.length) { out.write(outBuf, 0, outAt); outAt = 0; } outBuf[outAt++] = (byte) b; }
  private void put(int v, int n) throws IOException { bits |= v << bitCount; bitCount += n; while (bitCount >= 8) { raw(bits); bits >>>= 8; bitCount -= 8; } }
  /** Codes go out with their first bit first. */
  private void code(int v, int n) throws IOException { put(Integer.reverse(v) >>> 32 - n, n); }
  private void symbol(int s) throws IOException { if (s < 144) code(48 + s, 8); else if (s < 256) code(400 + s - 144, 9); else if (s < 280) code(s - 256, 7); else code(192 + s - 280, 8); }

  public void write(int c) throws IOException { write(new byte[] {(byte) c}, 0, 1); }
  public void write(byte[] buf, int off, int n) throws IOException {
    if (finished) throw new IOException("write beyond end of stream");
    if (off < 0 || n < 0 || n > buf.length - off) throw new IndexOutOfBoundsException();
    crc.update(buf, off, n);
    total += n;
    while (n > 0) { int k = Math.min(n, w.length - at); System.arraycopy(buf, off, w, at, k); at += k; off += k; n -= k; if (at == w.length) block(false); }
  }
  private void block(boolean last) throws IOException {
    put(last ? 1 : 0, 1);
    put(1, 2);
    int low = (int) Math.max(0, HALF - (total - (at - HALF)));
    for (int i = HALF; i < at; ) {
      int best = 0, from = 0;
      if (i + 3 <= at) {
        int h = ((w[i] & 0xff) << 16 | (w[i + 1] & 0xff) << 8 | w[i + 2] & 0xff) * 0x9E3779B1 >>> 19;
        int p = head[h];
        head[h] = i;
        if (p >= low && i - p <= HALF) { int l = 0; while (l < 258 && i + l < at && w[p + l] == w[i + l]) l++; if (l >= 3) { best = l; from = p; } }
      }
      if (best == 0) { symbol(w[i++] & 0xff); continue; }
      int s = 0;
      while (best >= LENGTH[s + 1]) s++;
      symbol(257 + s);
      if (s >= 8 && s < 28) put(best - LENGTH[s], (s >> 2) - 1);
      int d = i - from, k = 0;
      while (d >= DIST[k + 1]) k++;
      code(k, 5);
      if (k >= 4) put(d - DIST[k], (k >> 1) - 1);
      i += best;
    }
    symbol(256);
    // The new bytes become the window. Positions move by one half.
    if (!last) { System.arraycopy(w, HALF, w, 0, HALF); for (int i = 0; i < head.length; i++) head[i] = head[i] < HALF ? -1 : head[i] - HALF; at = HALF; }
  }
  public void finish() throws IOException {
    if (finished) return;
    finished = true;
    block(true);
    if (bitCount > 0) put(0, 8 - bitCount);
    long c = crc.getValue();
    for (int i = 0; i < 4; i++) raw((int) (c >> 8 * i));
    for (int i = 0; i < 4; i++) raw((int) (total >> 8 * i));
    out.write(outBuf, 0, outAt);
    outAt = 0;
  }
  public void close() throws IOException { finish(); out.close(); }
}
