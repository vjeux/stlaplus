package java.util.zip;

import java.io.*;

/** Reads what gzip wrote: RFC 1952 around RFC 1951. */
public class GZIPInputStream extends FilterInputStream {
  private static final int[] LENGTH = {3, 4, 5, 6, 7, 8, 9, 10, 11, 13, 15, 17, 19, 23, 27, 31, 35, 43, 51, 59, 67, 83, 99, 115, 131, 163, 195, 227, 258};
  private static final int[] LENGTH_BITS = {0, 0, 0, 0, 0, 0, 0, 0, 1, 1, 1, 1, 2, 2, 2, 2, 3, 3, 3, 3, 4, 4, 4, 4, 5, 5, 5, 5, 0};
  private static final int[] DIST = {1, 2, 3, 4, 5, 7, 9, 13, 17, 25, 33, 49, 65, 97, 129, 193, 257, 385, 513, 769, 1025, 1537, 2049, 3073, 4097, 6145, 8193, 12289, 16385, 24577};
  private static final int[] DIST_BITS = {0, 0, 0, 0, 1, 1, 2, 2, 3, 3, 4, 4, 5, 5, 6, 6, 7, 7, 8, 8, 9, 9, 10, 10, 11, 11, 12, 12, 13, 13};
  private static final int[] ORDER = {16, 17, 18, 0, 8, 7, 9, 6, 10, 5, 11, 4, 12, 3, 13, 2, 14, 1, 15};

  private final byte[] inBuf;
  private int inAt, inEnd, bits, bitCount;
  // The last 32 KiB of output, as a ring; `from` is what the caller took, `to` what was decoded.
  private final byte[] ring = new byte[1 << 16];
  private long from, to;
  private final CRC32 crc = new CRC32();
  private int state; // 0 between blocks, 1 stored, 2 coded, 3 the end
  private boolean last;
  private int stored, copy, dist;
  private int[] lit, dst;

  public GZIPInputStream(InputStream in) throws IOException { this(in, 512); }
  public GZIPInputStream(InputStream in, int size) throws IOException { super(in); if (in == null) throw new NullPointerException(); bare = false; if (size <= 0) throw new IllegalArgumentException("buffer size <= 0"); inBuf = new byte[Math.max(size, 512)]; if (!header()) throw new EOFException(); }

  /** For the parts of a zip file: without a header, and the end is where the data ends. */
  private final boolean bare;
  GZIPInputStream(InputStream in, boolean bare) throws IOException { super(in); this.bare = bare; inBuf = new byte[8192]; }

  private int raw() throws IOException { if (inAt == inEnd) { inEnd = in.read(inBuf, 0, inBuf.length); inAt = 0; if (inEnd <= 0) { inEnd = 0; return -1; } } return inBuf[inAt++] & 0xff; }
  private int one() throws IOException { int b = raw(); if (b < 0) throw new EOFException("Unexpected end of ZLIB input stream"); return b; }
  private int need(int n) throws IOException { while (bitCount < n) { bits |= one() << bitCount; bitCount += 8; } int v = bits & (1 << n) - 1; bits >>>= n; bitCount -= n; return v; }

  /** False at the end of the file. */
  private boolean header() throws IOException {
    int a = raw();
    if (a < 0) return false;
    if (a != 0x1f || one() != 0x8b) throw new ZipException("Not in GZIP format");
    if (one() != 8) throw new ZipException("Unsupported compression method");
    int f = one();
    for (int i = 0; i < 6; i++) one();
    if ((f & 4) != 0) for (int n = one() | one() << 8; n > 0; n--) one();
    if ((f & 8) != 0) while (one() != 0) { }
    if ((f & 16) != 0) while (one() != 0) { }
    if ((f & 2) != 0) { one(); one(); }
    crc.reset(); from = to = 0; state = 0; last = false; bits = bitCount = 0;
    return true;
  }

  /** A code as a table: counts by length, then symbols in order. */
  private static int[] table(int[] len, int off, int n) {
    int[] t = new int[16 + n], at = new int[16];
    for (int i = 0; i < n; i++) t[len[off + i]]++;
    t[0] = 0;
    for (int i = 1; i < 15; i++) at[i + 1] = at[i] + t[i];
    for (int i = 0; i < n; i++) if (len[off + i] != 0) t[16 + at[len[off + i]]++] = i;
    return t;
  }
  /** `what` is for the message: a code for lengths and characters, or one for distances. */
  private int symbol(int[] t, String what) throws IOException {
    int code = 0, first = 0, index = 0;
    for (int l = 1; l < 16; l++) { code |= need(1); int n = t[l]; if (code - n < first) return t[16 + index + code - first]; index += n; first = first + n << 1; code <<= 1; }
    throw new ZipException(what);
  }
  private void block() throws IOException {
    if (last) { finish(); return; }
    last = need(1) == 1;
    int type = need(2);
    if (type == 0) { bits = bitCount = 0; stored = one() | one() << 8; int n = one() | one() << 8; if ((stored ^ 0xffff) != n) throw new ZipException("invalid stored block lengths"); state = 1; return; }
    int[] len = new int[320];
    if (type == 1) {
      for (int i = 0; i < 288; i++) len[i] = i < 144 ? 8 : i < 256 ? 9 : i < 280 ? 7 : 8;
      lit = table(len, 0, 288);
      for (int i = 0; i < 30; i++) len[i] = 5;
      dst = table(len, 0, 30);
    } else if (type == 2) {
      int nl = need(5) + 257, nd = need(5) + 1, nc = need(4) + 4;
      for (int i = 0; i < nc; i++) len[ORDER[i]] = need(3);
      int[] c = table(len, 0, 19);
      java.util.Arrays.fill(len, 0);
      for (int i = 0; i < nl + nd; ) {
        int s = symbol(c, "invalid code lengths set");
        if (s < 16) { len[i++] = s; continue; }
        int v = 0, n;
        if (s == 16) { if (i == 0) throw new ZipException("invalid bit length repeat"); v = len[i - 1]; n = 3 + need(2); } else n = s == 17 ? 3 + need(3) : 11 + need(7);
        while (n-- > 0) len[i++] = v;
      }
      lit = table(len, 0, nl);
      dst = table(len, nl, nd);
    } else throw new ZipException("invalid block type");
    state = 2;
  }
  private void finish() throws IOException {
    bits = bitCount = 0;
    if (bare) { state = 3; return; }
    long c = 0, n = 0;
    for (int i = 0; i < 4; i++) c |= (long) one() << 8 * i;
    for (int i = 0; i < 4; i++) n |= (long) one() << 8 * i;
    if (c != crc.getValue() || n != (to & 0xffffffffL)) throw new ZipException("Corrupt GZIP trailer");
    if (!header()) state = 3;
  }

  public int read() throws IOException { byte[] b = new byte[1]; return read(b, 0, 1) < 0 ? -1 : b[0] & 0xff; }
  public int read(byte[] buf, int off, int n) throws IOException {
    if (n == 0) return 0;
    int done = 0;
    while (done < n) {
      if (from < to) { int k = (int) Math.min(Math.min(n - done, to - from), ring.length - (from & 0xffff)); System.arraycopy(ring, (int) (from & 0xffff), buf, off + done, k); crc.update(buf, off + done, k); from += k; done += k; continue; }
      if (state == 3) break;
      if (state == 0) { if (done > 0 && last) return done; block(); continue; }
      // Decode up to 32 KiB, which the ring can hold besides the window.
      while (to - from < 32768) {
        if (copy > 0) { ring[(int) (to & 0xffff)] = ring[(int) (to - dist & 0xffff)]; to++; copy--; continue; }
        if (state == 1) { if (stored == 0) { state = 0; break; } ring[(int) (to++ & 0xffff)] = (byte) one(); stored--; continue; }
        int s = symbol(lit, "invalid literal/length code");
        if (s < 256) { ring[(int) (to++ & 0xffff)] = (byte) s; continue; }
        if (s == 256) { state = 0; break; }
        copy = LENGTH[s - 257] + need(LENGTH_BITS[s - 257]);
        int d = symbol(dst, "invalid distance code");
        dist = DIST[d] + need(DIST_BITS[d]);
        if (dist > to) throw new ZipException("invalid distance too far back");
      }
    }
    return done == 0 ? -1 : done;
  }
  public int available() throws IOException { return state == 3 && from == to ? 0 : 1; }
  public long skip(long n) throws IOException { long k = 0; byte[] b = new byte[512]; while (k < n) { int r = read(b, 0, (int) Math.min(b.length, n - k)); if (r < 0) break; k += r; } return k; }
  public boolean markSupported() { return false; }
}
