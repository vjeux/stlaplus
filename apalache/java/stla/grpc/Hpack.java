package stla.grpc;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Header lists as HTTP/2 packs them (RFC 7541): all of it for what clients send, and the plain form, without a table, for what the server says. */
final class Hpack {
  private static final String[] FIXED = {":authority", "", ":method", "GET", ":method", "POST", ":path", "/", ":path", "/index.html", ":scheme", "http", ":scheme", "https", ":status", "200", ":status", "204", ":status", "206", ":status", "304", ":status", "400", ":status", "404", ":status", "500",
    "accept-charset", "", "accept-encoding", "gzip, deflate", "accept-language", "", "accept-ranges", "", "accept", "", "access-control-allow-origin", "", "age", "", "allow", "", "authorization", "", "cache-control", "", "content-disposition", "", "content-encoding", "", "content-language", "", "content-length", "",
    "content-location", "", "content-range", "", "content-type", "", "cookie", "", "date", "", "etag", "", "expect", "", "expires", "", "from", "", "host", "", "if-match", "", "if-modified-since", "", "if-none-match", "", "if-range", "", "if-unmodified-since", "", "last-modified", "", "link", "", "location", "",
    "max-forwards", "", "proxy-authenticate", "", "proxy-authorization", "", "range", "", "referer", "", "refresh", "", "retry-after", "", "server", "", "set-cookie", "", "strict-transport-security", "", "transfer-encoding", "", "user-agent", "", "vary", "", "via", "", "www-authenticate", ""};
  /** Huffman's code of appendix B: the length for each letter, and the codes of one length follow each other in the order of the letters. */
  private static final String LENGTHS = "13,23,28,28,28,28,28,28,28,24,30,28,28,30,28,28,28,28,28,28,28,28,30,28,28,28,28,28,28,28,28,28,6,10,10,12,13,6,8,11,10,10,8,11,8,6,6,6,5,5,5,6,6,6,6,6,6,6,7,8,15,6,12,10,13,6,7,7,7,7,7,7,7,7,7,7,7,7,7,7,7,7,7,7,7,7,7,7,8,7,8,13,19,13,14,6,15,5,6,5,6,5,6,6,6,5,7,7,6,6,6,5,6,7,6,5,5,6,7,7,7,7,7,15,11,14,13,28,20,22,20,20,22,22,22,23,22,23,23,23,23,23,24,23,24,24,22,23,24,23,23,23,23,21,22,23,22,23,23,24,22,21,20,22,22,23,23,21,23,22,22,24,21,22,23,23,21,21,22,21,23,22,23,23,20,22,22,22,23,22,22,23,26,26,20,19,22,23,22,25,26,26,26,27,27,26,24,25,19,21,26,27,27,26,27,24,21,21,26,26,28,27,27,27,20,24,20,21,22,21,21,23,22,22,25,25,24,24,26,23,26,27,26,26,27,27,27,27,27,28,27,27,27,27,27,26,30";
  private static final int[] first = new int[32], count = new int[32], place = new int[32], letters = new int[257];
  static {
    String[] l = LENGTHS.split(","); int code = 0, at = 0;
    for (int n = 1; n <= 30; n++) { code <<= 1; first[n] = code; place[n] = at; for (int c = 0; c < 257; c++) if (Integer.parseInt(l[c]) == n) { letters[at++] = c; count[n]++; code++; } }
  }

  /** The latest headers first; all of them together may have `room` bytes. */
  private final ArrayDeque<String[]> kept = new ArrayDeque<>(); private int room = 4096, used;
  private byte[] b; private int i, end;

  /** Name, value, name, value and so on. */
  List<String> read(byte[] block, int length) throws IOException {
    b = block; i = 0; end = length; List<String> r = new ArrayList<>();
    while (i < end) {
      int c = b[i] & 255; String[] h;
      if (c >= 128) { h = entry(number(7)); }
      else if (c >= 64) { int n = number(6); h = new String[] {n == 0 ? text() : entry(n)[0], text()}; keep(h); }
      else if (c >= 32) { int n = number(5); if (n > 4096) throw new IOException("a table that is too large"); room = n; shrink(0); continue; }
      else { int n = number(4); h = new String[] {n == 0 ? text() : entry(n)[0], text()}; }
      r.add(h[0]); r.add(h[1]);
    }
    return r;
  }
  private String[] entry(int n) throws IOException {
    if (n >= 1 && n <= 61) return new String[] {FIXED[2 * n - 2], FIXED[2 * n - 1]};
    if (n < 62 || n - 62 >= kept.size()) throw new IOException("no such header: " + n);
    n -= 62; for (String[] h : kept) if (n-- == 0) return h; throw new IOException("no such header");
  }
  private static int size(String[] h) { return h[0].length() + h[1].length() + 32; }
  private void shrink(int more) { while (used + more > room && !kept.isEmpty()) used -= size(kept.removeLast()); }
  private void keep(String[] h) { int n = size(h); shrink(n); if (n <= room) { kept.addFirst(h); used += n; } }
  private int number(int bits) throws IOException {
    int most = (1 << bits) - 1, n = b[i++] & most; if (n < most) return n;
    for (int shift = 0; ; shift += 7) { if (i >= end || shift > 21) throw new IOException("a number that does not end"); int c = b[i++] & 255; n += (c & 127) << shift; if (c < 128) return n; }
  }
  /** One letter for each byte, as HTTP has them. */
  private String text() throws IOException {
    if (i >= end) throw new IOException("a text that is missing"); boolean packed = b[i] < 0; int n = number(7); if (n > end - i) throw new IOException("a text that is too short"); int to = i + n; StringBuilder s = new StringBuilder();
    if (!packed) { while (i < to) s.append((char) (b[i++] & 255)); return s.toString(); }
    int code = 0, bits = 0;
    while (i < to) { int c = b[i++] & 255; for (int k = 7; k >= 0; k--) {
      code = code << 1 | c >> k & 1; bits++; if (bits > 30) throw new IOException("no such letter"); int d = code - first[bits];
      if (count[bits] > 0 && d >= 0 && d < count[bits]) { int x = letters[place[bits] + d]; if (x == 256) throw new IOException("the end inside of a text"); s.append((char) x); code = 0; bits = 0; }
    } }
    if (bits > 7 || code != (1 << bits) - 1) throw new IOException("a text that ends in a letter"); return s.toString();
  }

  /** Headers without a table: name, value, name, value. */
  static byte[] write(String... h) {
    java.io.ByteArrayOutputStream o = new java.io.ByteArrayOutputStream();
    for (int k = 0; k < h.length; k += 2) { if (h[k].equals(":status") && h[k + 1].equals("200")) { o.write(0x88); continue; } o.write(0); put(o, h[k]); put(o, h[k + 1]); }
    return o.toByteArray();
  }
  private static void put(java.io.ByteArrayOutputStream o, String s) {
    byte[] x = s.getBytes(StandardCharsets.ISO_8859_1); int n = x.length; if (n < 127) o.write(n); else { o.write(127); n -= 127; while (n >= 128) { o.write(n & 127 | 128); n >>= 7; } o.write(n); }
    o.write(x, 0, x.length);
  }
}
