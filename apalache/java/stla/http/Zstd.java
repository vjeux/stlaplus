package stla.http;

import java.io.*;
import java.util.Arrays;

/** Zstandard (RFC 8878): reads all of it but dictionaries, and writes blocks of repeated strings with plain letters and the codes that every reader knows. */
final class Zstd {
  private static final int[] LL_BASE = {0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16, 18, 20, 22, 24, 28, 32, 40, 48, 64, 128, 256, 512, 1024, 2048, 4096, 8192, 16384, 32768, 65536};
  private static final int[] LL_BITS = {0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1, 1, 1, 1, 2, 2, 3, 3, 4, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16};
  private static final int[] ML_BASE = {3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16, 17, 18, 19, 20, 21, 22, 23, 24, 25, 26, 27, 28, 29, 30, 31, 32, 33, 34, 35, 37, 39, 41, 43, 47, 51, 59, 67, 83, 99, 131, 259, 515, 1027, 2051, 4099, 8195, 16387, 32771, 65539};
  private static final int[] ML_BITS = {0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1, 1, 1, 1, 2, 2, 3, 3, 4, 4, 5, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16};
  private static final Table LL = new Table(new int[] {4, 3, 2, 2, 2, 2, 2, 2, 2, 2, 2, 2, 2, 1, 1, 1, 2, 2, 2, 2, 2, 2, 2, 2, 2, 3, 2, 1, 1, 1, 1, 1, -1, -1, -1, -1}, 6), OF = new Table(new int[] {1, 1, 1, 1, 1, 1, 2, 2, 2, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, -1, -1, -1, -1, -1}, 5),
    ML = new Table(new int[] {1, 4, 3, 2, 2, 2, 2, 2, 2, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, -1, -1, -1, -1, -1, -1, -1}, 6);

  /** A table of finite states: for each state its letter, how many bits come next, and what is added to them. */
  private static final class Table {
    final int log; final int[] letter, bits, base; private final int[] count;
    /** For the one letter `x`. */
    Table(int x) { log = 0; letter = new int[] {x}; bits = new int[1]; base = new int[1]; count = null; }
    Table(int[] n, int log) {
      this.log = log; count = n; int size = 1 << log, high = size; letter = new int[size]; bits = new int[size]; base = new int[size]; int[] next = new int[n.length];
      for (int s = 0; s < n.length; s++) if (n[s] == -1) { letter[--high] = s; next[s] = 1; } else next[s] = n[s];
      int at = 0, step = (size >> 1) + (size >> 3) + 3; for (int s = 0; s < n.length; s++) for (int i = 0; i < n[s]; i++) { letter[at] = s; do at = at + step & size - 1; while (at >= high); }
      for (int i = 0; i < size; i++) { int x = next[letter[i]]++; bits[i] = log - (31 - Integer.numberOfLeadingZeros(x)); base[i] = (x << bits[i]) - size; }
    }
    /** For the writer: the state for `s` from which one comes to `to`, or any state for it if `to` is -1. */
    int before(int s, int to) { for (int i = 0; i < letter.length; i++) if (letter[i] == s && (to < 0 || to >= base[i] && to < base[i] + (1 << bits[i]))) return i; throw new IllegalStateException(); }
  }

  /** Bits from the end of a piece of an array to its beginning. */
  private static final class Bits {
    final byte[] b; final int from; long at; // the bits that are left
    Bits(byte[] b, int from, int to) throws IOException { this.b = b; this.from = from; if (to <= from || b[to - 1] == 0) throw bad(); at = 8L * (to - from) - 1 - Integer.numberOfLeadingZeros(b[to - 1] & 255) + 24; }
    /** The next n bits; behind the beginning are zeros. */
    int get(int n) { int r = 0; at -= n; for (int i = n - 1; i >= 0; i--) { long k = at + i; r = r << 1 | (k < 0 ? 0 : b[from + (int) (k >> 3)] >> (int) (k & 7) & 1); } return r; }
    int peek(int n) { int r = get(n); at += n; return r; }
  }
  private static IOException bad() { return new IOException("Data corruption detected"); }

  // ---------------------------------------------------------------- reading

  /** What a stream of frames stands for. */
  static final class In extends InputStream {
    private final InputStream in; private byte[] w = new byte[1 << 17]; private int start, end, given; // the window and what was not given out yet
    private boolean inside, sum; private long window; private final int[] back = new int[3]; private Table ll, of, ml; private int[] letters, lengths; private int most; private final Sum hash = new Sum(); private boolean finished;
    In(InputStream in) { this.in = in; }

    @Override public int read() throws IOException { byte[] b = new byte[1]; return read(b, 0, 1) < 0 ? -1 : b[0] & 255; }
    @Override public int read(byte[] b, int at, int n) throws IOException {
      if (n == 0) return 0; while (given == end) { if (finished) return -1; more(); } n = Math.min(n, end - given); System.arraycopy(w, given, b, at, n); given += n; return n;
    }
    private int one() throws IOException { int c = in.read(); if (c < 0) throw new EOFException("Early EOF"); return c; }
    private long number(int n) throws IOException { long r = 0; for (int i = 0; i < n; i++) r |= (long) one() << 8 * i; return r; }
    /** The next block, or what is before or after the blocks. */
    private void more() throws IOException {
      if (!inside) {
        int c = in.read(); if (c < 0) { finished = true; return; } long magic = c | number(3) << 8; if ((magic & 0xfffffff0L) == 0x184d2a50L) { for (long n = number(4); n > 0; n--) one(); return; } if (magic != 0xfd2fb528L) throw new IOException("Unknown frame descriptor");
        int d = one(); boolean single = (d & 32) != 0; if ((d & 8) != 0) throw new IOException("Unsupported frame parameter"); sum = (d & 4) != 0; window = 0; if (!single) { int x = one(); window = 1L << 10 + (x >> 3); window += (window >> 3) * (x & 7); } if (number(new int[] {0, 1, 2, 4}[d & 3]) != 0) throw new IOException("Dictionary mismatch"); int k = new int[] {single ? 1 : 0, 2, 4, 8}[d >> 6]; long size = number(k) + (k == 2 ? 256 : 0); if (single) window = size;
        if (window > 1L << 27) throw new IOException("Frame requires too much memory for decoding"); inside = true; start = end = given = 0; back[0] = 1; back[1] = 4; back[2] = 8; ll = of = ml = null; letters = null; hash.clear(); return;
      }
      int h = (int) number(3), kind = h >> 1 & 3, n = h >> 3; boolean last = (h & 1) != 0; if (n > 1 << 17 && kind != 1 || kind == 3) throw bad(); int before = end;
      if (kind == 0) { room(n); for (int i = 0; i < n; i++) w[end++] = (byte) one(); } else if (kind == 1) { if (n > 1 << 17) throw bad(); room(n); byte x = (byte) one(); Arrays.fill(w, end, end + n, x); end += n; }
      else { byte[] b = new byte[n]; for (int i = 0; i < n; ) { int k = in.read(b, i, n - i); if (k < 0) throw new EOFException("Early EOF"); i += k; } block(b); }
      if (sum) hash.add(w, before, end - before);
      if (last) { if (sum && (int) number(4) != (int) hash.value()) throw new IOException("Restored data doesn't match checksum"); inside = false; }
    }
    /** Room for n more bytes; what is behind the window goes. */
    private void room(int n) {
      if (w.length - end >= n) return; int keep = (int) Math.min(end - start, Math.max(window, end - given)), from = end - keep; byte[] x = keep + (long) n > w.length ? new byte[(int) Math.max(2L * w.length, keep + (long) n)] : w; System.arraycopy(w, from, x, 0, keep); given -= from; end = keep; start = 0; w = x;
    }

    private void block(byte[] b) throws IOException {
      if (b.length < 2) throw bad(); int h = b[0] & 255, kind = h & 3, form = h >> 2 & 3, i, n, packed = 0; boolean four = false; byte[] l; int at = 0;
      if (kind < 2) { if ((form & 1) == 0) { n = h >> 3; i = 1; } else if (form == 1) { n = (h | at(b, 1) << 8) >> 4; i = 2; } else { n = (h | at(b, 1) << 8 | at(b, 2) << 16) >> 4; i = 3; } }
      else { four = form != 0; long v = 0; int k = form < 2 ? 3 : form == 2 ? 4 : 5, bits = form < 2 ? 10 : form == 2 ? 14 : 18; for (int j = 0; j < k; j++) v |= (long) at(b, j) << 8 * j; n = (int) (v >> 4 & (1 << bits) - 1); packed = (int) (v >> 4 + bits & (1 << bits) - 1); i = k; }
      if (n > 1 << 17) throw bad();
      if (kind == 0) { if (n > b.length - i) throw bad(); l = b; at = i; i += n; } else if (kind == 1) { l = new byte[n]; Arrays.fill(l, (byte) at(b, i++)); }
      else { int to = i + packed; if (to > b.length) throw bad(); if (kind == 2) i = tree(b, i, to); if (letters == null) throw bad(); l = new byte[n]; if (!four) huffman(b, i, to, l, 0, n); else { if (to - i < 6) throw bad(); int k = (n + 3) / 4, a = at(b, i) | at(b, i + 1) << 8, c = at(b, i + 2) | at(b, i + 3) << 8, d = at(b, i + 4) | at(b, i + 5) << 8, p = i + 6; if (p + a + c + d > to || 3 * k > n) throw bad(); huffman(b, p, p + a, l, 0, k); huffman(b, p + a, p + a + c, l, k, k); huffman(b, p + a + c, p + a + c + d, l, 2 * k, k); huffman(b, p + a + c + d, to, l, 3 * k, n - 3 * k); } i = to; }
      int left = n, s = at(b, i++); if (s >= 128) s = s == 255 ? at(b, i++) + (at(b, i++) << 8) + 0x7f00 : (s - 128 << 8) + at(b, i++);
      if (s > 0) {
        int m = at(b, i++); if ((m & 3) != 0) throw bad(); int[] p = {i}; ll = table(b, p, m >> 6, LL, ll, 35, 9); of = table(b, p, m >> 4 & 3, OF, of, 31, 8); ml = table(b, p, m >> 2 & 3, ML, ml, 52, 9); Bits r = new Bits(b, p[0], b.length); int x = r.get(ll.log), y = r.get(of.log), z = r.get(ml.log);
        for (int k = 0; k < s; k++) {
          int o = of.letter[y], a = ll.letter[x], c = ml.letter[z]; if (o > 31) throw bad(); long far = (1L << o) + (o > 24 ? (long) r.get(o - 16) << 16 | r.get(16) : r.get(o)); int length = ML_BASE[c] + r.get(ML_BITS[c]), plain = LL_BASE[a] + r.get(LL_BITS[a]);
          if (far > 3) { far -= 3; back[2] = back[1]; back[1] = back[0]; back[0] = (int) far; } else { int q = (int) far - 1 + (plain == 0 ? 1 : 0); int v = q == 3 ? back[0] - 1 : back[q]; if (q > 1) back[2] = back[1]; if (q > 0) { back[1] = back[0]; back[0] = v; } }
          if (k + 1 < s) { x = ll.base[x] + r.get(ll.bits[x]); z = ml.base[z] + r.get(ml.bits[z]); y = of.base[y] + r.get(of.bits[y]); }
          if (r.at < 0 || plain > left) throw bad(); room(plain + length); System.arraycopy(l, at, w, end, plain); at += plain; left -= plain; end += plain; int q = back[0]; if (q <= 0 || q > end - start) throw bad(); for (int j = 0; j < length; j++, end++) w[end] = w[end - q];
        }
        if (r.at != 0) throw bad();
      } else if (i != b.length) throw bad();
      room(left); System.arraycopy(l, at, w, end, left); end += left;
    }
    private static int at(byte[] b, int i) throws IOException { if (i >= b.length) throw bad(); return b[i] & 255; }
    private static Table table(byte[] b, int[] p, int kind, Table known, Table before, int most, int log) throws IOException {
      if (kind == 0) return known; if (kind == 1) { int x = at(b, p[0]++); if (x > most) throw bad(); return new Table(x); } if (kind == 3) { if (before == null) throw bad(); return before; } return counts(b, p, b.length, most, log);
    }
    /** How often each letter is in a table. */
    private static Table counts(byte[] b, int[] p, int to, int most, int max) throws IOException {
      long at = 8L * p[0]; int log = (int) bits(b, at, 4, to) + 5; at += 4; if (log > max) throw bad(); int left = (1 << log) + 1, s = 0; int[] n = new int[most + 1];
      while (left > 1) {
        if (s > most) throw bad(); int k = 32 - Integer.numberOfLeadingZeros(left); int v = (int) bits(b, at, k, to), low = (1 << k) - 1 - left; if ((v & (1 << k - 1) - 1) < low) { v &= (1 << k - 1) - 1; at += k - 1; } else { if (v >= 1 << k - 1) v -= low; at += k; }
        n[s++] = v - 1; left -= v == 0 ? 1 : v - 1; if (v == 1) for (int r = 3; r == 3; ) { r = (int) bits(b, at, 2, to); at += 2; s += r; }
      }
      if (left != 1 || s > most + 1) throw bad(); p[0] = (int) (at + 7 >> 3); if (p[0] > to) throw bad(); return new Table(n, log);
    }
    private static long bits(byte[] b, long at, int n, int to) { long r = 0; for (int i = 0; i < n; i++) { int k = (int) (at + i >> 3); if (k < to) r |= (long) (b[k] >> (at + i & 7) & 1) << i; } return r; }
    /** The code for the letters: for each `most` bits the letter and how many of the bits are its own. */
    private int tree(byte[] b, int i, int to) throws IOException {
      int h = at(b, i++), n = 0; int[] weight = new int[256];
      if (h >= 128) { n = h - 127; if (i + (n + 1) / 2 > to) throw bad(); for (int k = 0; k < n; k++) weight[k] = b[i + k / 2] >> (k % 2 == 0 ? 4 : 0) & 15; i += (n + 1) / 2; }
      else {
        int e = i + h; if (e > to) throw bad(); int[] p = {i}; Table t = counts(b, p, e, 12, 6); Bits r = new Bits(b, p[0], e); int x = r.get(t.log), y = r.get(t.log);
        // Two states take turns until the bits are used up.
        while (true) { if (n > 254) throw bad(); weight[n++] = t.letter[x]; if (r.at < t.bits[x]) { weight[n++] = t.letter[y]; break; } x = t.base[x] + r.get(t.bits[x]); if (n > 254) throw bad(); weight[n++] = t.letter[y]; if (r.at < t.bits[y]) { weight[n++] = t.letter[x]; break; } y = t.base[y] + r.get(t.bits[y]); } i = e;
      }
      int all = 0; for (int k = 0; k < n; k++) all += weight[k] > 0 ? 1 << weight[k] - 1 : 0; if (all == 0) throw bad(); most = 32 - Integer.numberOfLeadingZeros(all); int rest = (1 << most) - all; if (most > 11 || Integer.bitCount(rest) != 1) throw bad(); weight[n++] = 32 - Integer.numberOfLeadingZeros(rest);
      letters = new int[1 << most]; lengths = new int[1 << most]; int at = 0; for (int k = 1; k <= most; k++) for (int s = 0; s < n; s++) if (weight[s] == k) for (int j = 0; j < 1 << k - 1; j++) { letters[at] = s; lengths[at++] = most + 1 - k; } return i;
    }
    private void huffman(byte[] b, int from, int to, byte[] l, int at, int n) throws IOException { Bits r = new Bits(b, from, to); for (int k = 0; k < n; k++) { int x = r.peek(most); r.at -= lengths[x]; l[at + k] = (byte) letters[x]; } if (r.at != 0) throw bad(); }
  }

  /** XXH64 with seed 0. */
  private static final class Sum {
    private static final long A = 0x9e3779b185ebca87L, B = 0xc2b2ae3d27d4eb4fL, C = 0x165667b19e3779f9L, D = 0x85ebca77c2b2ae63L, E = 0x27d4eb2f165667c5L; private final long[] v = new long[4]; private final byte[] part = new byte[32]; private int n; private long all;
    void clear() { v[0] = A + B; v[1] = B; v[2] = 0; v[3] = -A; n = 0; all = 0; }
    private static long eight(byte[] b, int i) { long r = 0; for (int k = 7; k >= 0; k--) r = r << 8 | b[i + k] & 255; return r; }
    private static long round(long a, long x) { return Long.rotateLeft(a + x * B, 31) * A; }
    void add(byte[] b, int at, int k) { all += k; for (int i = 0; i < k; i++) { part[n++] = b[at + i]; if (n == 32) { for (int j = 0; j < 4; j++) v[j] = round(v[j], eight(part, 8 * j)); n = 0; } } }
    long value() {
      long h; if (all >= 32) { h = Long.rotateLeft(v[0], 1) + Long.rotateLeft(v[1], 7) + Long.rotateLeft(v[2], 12) + Long.rotateLeft(v[3], 18); for (int j = 0; j < 4; j++) h = (h ^ round(0, v[j])) * A + D; } else h = E; h += all; int i = 0;
      for (; i + 8 <= n; i += 8) h = Long.rotateLeft(h ^ round(0, eight(part, i)), 27) * A + D; if (i + 4 <= n) { h = Long.rotateLeft(h ^ (eight(part, i) & 0xffffffffL) * A, 23) * B + C; i += 4; } for (; i < n; i++) h = Long.rotateLeft(h ^ (part[i] & 255) * E, 11) * A; h ^= h >>> 33; h *= B; h ^= h >>> 29; h *= C; return h ^ h >>> 32;
    }
  }

  // ---------------------------------------------------------------- writing

  /** One frame with all of `b`. */
  static byte[] pack(byte[] b) {
    ByteArrayOutputStream o = new ByteArrayOutputStream(); for (int c : new int[] {0x28, 0xb5, 0x2f, 0xfd, 0xa0, b.length, b.length >> 8, b.length >> 16, b.length >> 24}) o.write(c); int[] seen = new int[1 << 14]; Arrays.fill(seen, -1); int size = 1 << 17;
    for (int at = 0; at == 0 || at < b.length; at += size) { int n = Math.min(size, b.length - at); byte[] x = block(b, at, at + n, seen); boolean plain = x.length >= n; int h = (at + n == b.length ? 1 : 0) | (plain ? 0 : 4) | (plain ? n : x.length) << 3; o.write(h); o.write(h >> 8); o.write(h >> 16); if (plain) o.write(b, at, n); else o.write(x, 0, x.length); }
    return o.toByteArray();
  }
  private static int code(int[] base, int v) { int c = base.length - 1; while (base[c] > v) c--; return c; }
  private static byte[] block(byte[] b, int from, int to, int[] seen) {
    ByteArrayOutputStream l = new ByteArrayOutputStream(); int[] q = new int[3 * ((to - from) / 4 + 1)]; int n = 0, plain = from;
    for (int i = from; i + 4 <= to; ) {
      int v = b[i] & 255 | (b[i + 1] & 255) << 8 | (b[i + 2] & 255) << 16 | b[i + 3] << 24, h = v * 0x9e3779b1 >>> 18, k = seen[h]; seen[h] = i; if (k < 0 || i - k > 1 << 20 || b[k] != b[i] || b[k + 1] != b[i + 1] || b[k + 2] != b[i + 2] || b[k + 3] != b[i + 3]) { i++; continue; }
      int m = 4; while (i + m < to && b[k + m] == b[i + m]) m++; l.write(b, plain, i - plain); q[n++] = i - plain; q[n++] = i - k; q[n++] = m; i += m; plain = i;
    }
    l.write(b, plain, to - plain); ByteArrayOutputStream o = new ByteArrayOutputStream(); int c = l.size(), s = n / 3; o.write(c << 4 | 12); o.write(c >> 4); o.write(c >> 12); byte[] x = l.toByteArray(); o.write(x, 0, x.length);
    if (s < 128) o.write(s); else if (s < 0x7f00) { o.write((s >> 8) + 128); o.write(s); } else { o.write(255); o.write(s - 0x7f00); o.write(s - 0x7f00 >> 8); } if (s == 0) return o.toByteArray(); o.write(0);
    // The reader begins with the last bits, so the last string is written first.
    long acc = 0; int bits = 0, ls = -1, os = -1, ms = -1;
    for (int k = s - 1; k >= 0; k--) {
      int p = q[3 * k], f = q[3 * k + 1] + 3, m = q[3 * k + 2], a = code(LL_BASE, p), e = 31 - Integer.numberOfLeadingZeros(f), d = code(ML_BASE, m); int[] v = new int[14]; int w = 0;
      int lb = LL.before(a, ls), ob = OF.before(e, os), mb = ML.before(d, ms); if (ls >= 0) { v[w++] = os - OF.base[ob]; v[w++] = OF.bits[ob]; v[w++] = ms - ML.base[mb]; v[w++] = ML.bits[mb]; v[w++] = ls - LL.base[lb]; v[w++] = LL.bits[lb]; } ls = lb; os = ob; ms = mb;
      v[w++] = p - LL_BASE[a]; v[w++] = LL_BITS[a]; v[w++] = m - ML_BASE[d]; v[w++] = ML_BITS[d]; v[w++] = f - (1 << e); v[w++] = e; for (int j = 0; j < w; j += 2) { acc |= (long) v[j] << bits; bits += v[j + 1]; while (bits >= 8) { o.write((int) acc); acc >>>= 8; bits -= 8; } }
    }
    for (int[] v : new int[][] {{ms, ML.log}, {os, OF.log}, {ls, LL.log}, {1, 1}}) { acc |= (long) v[0] << bits; bits += v[1]; while (bits >= 8) { o.write((int) acc); acc >>>= 8; bits -= 8; } } if (bits > 0) o.write((int) acc); return o.toByteArray();
  }
}
