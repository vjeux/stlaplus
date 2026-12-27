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

  // Bits that were read, but not used yet, in `bits`: `symbol` takes more of them than it needs, but never more than what is in `inBuf`. So where whole bytes are wanted, the first ones can be there.
  private int next() throws IOException { if (inAt == inEnd) { inEnd = in.read(inBuf, 0, inBuf.length); inAt = 0; if (inEnd <= 0) { inEnd = 0; return -1; } } return inBuf[inAt++] & 0xff; }
  private int raw() throws IOException { if (bitCount < 8) return next(); int v = bits & 0xff; bits >>>= 8; bitCount -= 8; return v; }
  private static int there(int b) throws IOException { if (b < 0) throw new EOFException("Unexpected end of ZLIB input stream"); return b; }
  private int one() throws IOException { return there(raw()); }
  /** Goes on at the next whole byte. */
  private void whole() { bits >>>= bitCount & 7; bitCount &= ~7; }
  private int need(int n) throws IOException { while (bitCount < n) { bits |= there(next()) << bitCount; bitCount += 8; } int v = bits & (1 << n) - 1; bits >>>= n; bitCount -= n; return v; }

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
    crc.reset(); from = to = 0; state = 0; last = false;
    return true;
  }

  /** A code as a table: counts by length, then symbols in order, room for 320 of them, and behind that what the next `QUICK` bits mean: a symbol, and in the lowest four bits how many of these bits it takes; 0 if it takes more. */
  private static int[] table(int[] len, int off, int n) {
    int[] t = new int[ALL + (1 << QUICK)], at = new int[16];
    for (int i = 0; i < n; i++) t[len[off + i]]++;
    t[0] = 0;
    for (int i = 1; i < 15; i++) at[i + 1] = at[i] + t[i];
    for (int i = 0; i < n; i++) if (len[off + i] != 0) t[16 + at[len[off + i]]++] = i;
    // The first bit of a code is its highest one. In a wrong table a long code can begin with a short one, then the short one counts.
    for (int l = 1, code = 0, i = 16; l <= QUICK; l++, code <<= 1) for (int k = t[l]; k > 0; k--, code++, i++) {
      if (code >= 1 << l) continue;
      for (int c = Integer.reverse(code) >>> 32 - l; c < 1 << QUICK; c += 1 << l) if (t[ALL + c] == 0) t[ALL + c] = t[i] << 4 | l;
    }
    return t;
  }
  private static final int QUICK = 10, ALL = 336;
  /** `what` is for the message: a code for lengths and characters, or one for distances. */
  private int symbol(int[] t, String what) throws IOException {
    while (bitCount < QUICK && inAt < inEnd) { bits |= (inBuf[inAt++] & 0xff) << bitCount; bitCount += 8; }
    int q = t[ALL + (bits & (1 << QUICK) - 1)], u = q & 15;
    if (u != 0 && u <= bitCount) { bits >>>= u; bitCount -= u; return q >> 4; }
    int code = 0, first = 0, index = 0;
    for (int l = 1; l < 16; l++) { code |= need(1); int n = t[l]; if (code - n < first) return t[16 + index + code - first]; index += n; first = first + n << 1; code <<= 1; }
    throw new ZipException(what);
  }
  /**
   * Unpacks a part of a zip file at once: `p` without a header, `size` bytes when it is unpacked. Null if something is wrong in it or the size is another one, then the stream says what. Three tables as above, and the bits
   * that come next: 48 of them are enough for a length and a distance.
   */
  static byte[] whole(byte[] p, int size) {
    byte[] r = new byte[size];
    long bits = 0;
    int n = 0, at = 0, to = 0, end;
    int[] len = new int[320], lit, dst;
    do {
      while (n < 48 && at < p.length) { bits |= (p[at++] & 0xffL) << n; n += 8; }
      end = (int) bits & 1;
      int type = (int) (bits >>> 1) & 3;
      bits >>>= 3; n -= 3;
      if (type == 0) {
        bits >>>= n & 7; n &= ~7;
        while (n < 48 && at < p.length) { bits |= (p[at++] & 0xffL) << n; n += 8; }
        int k = (int) bits & 0xffff, x = (int) (bits >>> 16) & 0xffff;
        n -= 32;
        if (n < 0 || (k ^ 0xffff) != x) return null;
        // What is left of the bits are whole bytes, which have to be read again.
        at -= n >> 3; bits = 0; n = 0;
        if (k > p.length - at || k > size - to) return null;
        System.arraycopy(p, at, r, to, k);
        at += k; to += k;
        continue;
      }
      if (type == 3) return null;
      if (type == 1) {
        for (int i = 0; i < 288; i++) len[i] = i < 144 ? 8 : i < 256 ? 9 : i < 280 ? 7 : 8;
        lit = table(len, 0, 288);
        for (int i = 0; i < 30; i++) len[i] = 5;
        dst = table(len, 0, 30);
      } else {
        int nl = ((int) bits & 31) + 257, nd = ((int) (bits >>> 5) & 31) + 1, nc = ((int) (bits >>> 10) & 15) + 4;
        bits >>>= 14; n -= 14;
        java.util.Arrays.fill(len, 0);
        for (int i = 0; i < nc; i++) { while (n < 48 && at < p.length) { bits |= (p[at++] & 0xffL) << n; n += 8; } len[ORDER[i]] = (int) bits & 7; bits >>>= 3; n -= 3; }
        int[] c = table(len, 0, 19);
        java.util.Arrays.fill(len, 0);
        for (int i = 0; i < nl + nd; ) {
          while (n < 48 && at < p.length) { bits |= (p[at++] & 0xffL) << n; n += 8; }
          int q = code(c, bits), s = q >> 4;
          if (q == 0) return null;
          bits >>>= q & 15; n -= q & 15;
          if (s < 16) { len[i++] = s; continue; }
          int b = s == 16 ? 2 : s == 17 ? 3 : 7, k = (s == 18 ? 11 : 3) + ((int) bits & (1 << b) - 1), v = 0;
          if (s == 16) { if (i == 0) return null; v = len[i - 1]; }
          bits >>>= b; n -= b;
          if (n < 0 || k > nl + nd - i) return null;
          while (k-- > 0) len[i++] = v;
        }
        lit = table(len, 0, nl);
        dst = table(len, nl, nd);
      }
      while (true) {
        while (n < 48 && at < p.length) { bits |= (p[at++] & 0xffL) << n; n += 8; }
        int q = code(lit, bits), s = q >> 4;
        if (q == 0) return null;
        bits >>>= q & 15; n -= q & 15;
        if (n < 0) return null;
        if (s < 256) { if (to == size) return null; r[to++] = (byte) s; continue; }
        if (s == 256) break;
        if (s > 285) return null;
        int b = LENGTH_BITS[s - 257], k = LENGTH[s - 257] + ((int) bits & (1 << b) - 1);
        bits >>>= b; n -= b;
        q = code(dst, bits);
        if (q == 0 || q >> 4 > 29) return null;
        bits >>>= q & 15; n -= q & 15;
        b = DIST_BITS[q >> 4];
        int d = DIST[q >> 4] + ((int) bits & (1 << b) - 1);
        bits >>>= b; n -= b;
        if (n < 0 || d > to || k > size - to) return null;
        for (; k > 0; k--, to++) r[to] = r[to - d];
      }
    } while (end == 0);
    return n < 0 || to != size ? null : r;
  }
  /** A symbol and how many bits it takes, as in `table`: 0 if there is none. */
  private static int code(int[] t, long bits) {
    int q = t[ALL + ((int) bits & (1 << QUICK) - 1)];
    if (q != 0) return q;
    int code = 0, first = 0, index = 0;
    for (int l = 1; l < 16; l++) { code |= (int) bits & 1; bits >>>= 1; int n = t[l]; if (code - n < first) return t[16 + index + code - first] << 4 | l; index += n; first = first + n << 1; code <<= 1; }
    return 0;
  }
  private void block() throws IOException {
    if (last) { finish(); return; }
    last = need(1) == 1;
    int type = need(2);
    if (type == 0) { whole(); stored = one() | one() << 8; int n = one() | one() << 8; if ((stored ^ 0xffff) != n) throw new ZipException("invalid stored block lengths"); state = 1; return; }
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
    whole();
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
      if (from < to) { int k = (int) Math.min(Math.min(n - done, to - from), ring.length - (from & 0xffff)); System.arraycopy(ring, (int) (from & 0xffff), buf, off + done, k); if (!bare) crc.update(buf, off + done, k); from += k; done += k; continue; }
      if (state == 3) break;
      if (state == 0) { if (done > 0 && last) return done; block(); continue; }
      // Decode up to 32 KiB, which the ring can hold besides the window.
      while (to - from < 32768) {
        if (copy > 0) { int a = (int) to & 0xffff, c = a - dist & 0xffff; to += copy; for (; copy > 0; copy--) { ring[a] = ring[c]; a = a + 1 & 0xffff; c = c + 1 & 0xffff; } continue; }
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
