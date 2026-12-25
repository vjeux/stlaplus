package java.security;

import java.io.ByteArrayOutputStream;
import java.util.Arrays;

/** SHA-1, SHA-256 and MD5. */
public class MessageDigest {
  private final String algorithm;
  private final ByteArrayOutputStream data = new ByteArrayOutputStream();
  private MessageDigest(String a) { algorithm = a; }
  public static MessageDigest getInstance(String algorithm) throws NoSuchAlgorithmException {
    String n = algorithm.toUpperCase(java.util.Locale.ROOT);
    if (!n.equals("SHA-1") && !n.equals("SHA1") && !n.equals("SHA") && !n.equals("SHA-256") && !n.equals("MD5")) throw new NoSuchAlgorithmException(algorithm + " MessageDigest not available");
    return new MessageDigest(n);
  }
  public String getAlgorithm() { return algorithm; }
  public void reset() { data.reset(); }
  public void update(byte b) { data.write(b); }
  public void update(byte[] input) { data.write(input, 0, input.length); }
  public void update(byte[] input, int off, int n) { data.write(input, off, n); }
  public byte[] digest(byte[] input) { update(input); return digest(); }
  public byte[] digest() { byte[] m = data.toByteArray(); reset(); return algorithm.equals("MD5") ? md5(pad(m, true)) : algorithm.equals("SHA-256") ? sha256(pad(m, false)) : sha1(pad(m, false)); }
  private static int[] pad(byte[] m, boolean little) {
    byte[] p = Arrays.copyOf(m, (m.length + 9 + 63) / 64 * 64);
    p[m.length] = (byte) 0x80;
    for (int i = 0; i < 8; i++) p[little ? p.length - 8 + i : p.length - 1 - i] = (byte) (8L * m.length >> 8 * i);
    int[] w = new int[p.length / 4];
    for (int i = 0; i < w.length; i++) { int v = p[4 * i] << 24 | (p[4 * i + 1] & 255) << 16 | (p[4 * i + 2] & 255) << 8 | p[4 * i + 3] & 255; w[i] = little ? Integer.reverseBytes(v) : v; }
    return w;
  }
  private static byte[] bytes(int[] h, boolean little) { byte[] r = new byte[4 * h.length]; for (int i = 0; i < r.length; i++) r[i] = (byte) (h[i / 4] >> 8 * (little ? i % 4 : 3 - i % 4)); return r; }
  private static byte[] sha1(int[] p) {
    int[] h = {0x67452301, 0xefcdab89, 0x98badcfe, 0x10325476, 0xc3d2e1f0}, w = new int[80];
    for (int at = 0; at < p.length; at += 16) {
      for (int i = 0; i < 80; i++) w[i] = i < 16 ? p[at + i] : Integer.rotateLeft(w[i - 3] ^ w[i - 8] ^ w[i - 14] ^ w[i - 16], 1);
      int a = h[0], b = h[1], c = h[2], d = h[3], e = h[4];
      for (int i = 0; i < 80; i++) {
        int f = i < 20 ? (b & c | ~b & d) + 0x5a827999 : i < 40 ? (b ^ c ^ d) + 0x6ed9eba1 : i < 60 ? (b & c | b & d | c & d) + 0x8f1bbcdc : (b ^ c ^ d) + 0xca62c1d6;
        int t = Integer.rotateLeft(a, 5) + f + e + w[i];
        e = d; d = c; c = Integer.rotateLeft(b, 30); b = a; a = t;
      }
      h[0] += a; h[1] += b; h[2] += c; h[3] += d; h[4] += e;
    }
    return bytes(h, false);
  }
  /** The first 32 bits of the fractions of a root of the first primes. */
  private static int[] roots(int n, boolean cube) { int[] r = new int[n]; int k = 0; for (int p = 2; k < n; p++) { boolean prime = true; for (int q = 2; q * q <= p; q++) prime &= p % q != 0; if (prime) { double v = cube ? Math.cbrt(p) : Math.sqrt(p); r[k++] = (int) (long) ((v - Math.floor(v)) * 4294967296.0); } } return r; }
  private static byte[] sha256(int[] p) {
    int[] h = roots(8, false), k = roots(64, true), w = new int[64], s = new int[8];
    for (int at = 0; at < p.length; at += 16) {
      for (int i = 0; i < 64; i++) w[i] = i < 16 ? p[at + i] : w[i - 16] + (Integer.rotateRight(w[i - 15], 7) ^ Integer.rotateRight(w[i - 15], 18) ^ w[i - 15] >>> 3) + w[i - 7] + (Integer.rotateRight(w[i - 2], 17) ^ Integer.rotateRight(w[i - 2], 19) ^ w[i - 2] >>> 10);
      System.arraycopy(h, 0, s, 0, 8);
      for (int i = 0; i < 64; i++) {
        int a = s[0], e = s[4], t = s[7] + (Integer.rotateRight(e, 6) ^ Integer.rotateRight(e, 11) ^ Integer.rotateRight(e, 25)) + (e & s[5] ^ ~e & s[6]) + k[i] + w[i];
        int u = (Integer.rotateRight(a, 2) ^ Integer.rotateRight(a, 13) ^ Integer.rotateRight(a, 22)) + (a & s[1] ^ a & s[2] ^ s[1] & s[2]);
        System.arraycopy(s, 0, s, 1, 7);
        s[4] += t; s[0] = t + u;
      }
      for (int i = 0; i < 8; i++) h[i] += s[i];
    }
    return bytes(h, false);
  }
  private static byte[] md5(int[] p) {
    int[] h = {0x67452301, 0xefcdab89, 0x98badcfe, 0x10325476}, r = {7, 12, 17, 22, 5, 9, 14, 20, 4, 11, 16, 23, 6, 10, 15, 21};
    for (int at = 0; at < p.length; at += 16) {
      int a = h[0], b = h[1], c = h[2], d = h[3];
      for (int i = 0; i < 64; i++) {
        int f = i < 16 ? b & c | ~b & d : i < 32 ? d & b | ~d & c : i < 48 ? b ^ c ^ d : c ^ (b | ~d), g = i < 16 ? i : i < 32 ? 5 * i + 1 & 15 : i < 48 ? 3 * i + 5 & 15 : 7 * i & 15;
        int t = a + f + (int) (long) (Math.abs(Math.sin(i + 1)) * 4294967296.0) + p[at + g];
        a = d; d = c; c = b; b += Integer.rotateLeft(t, r[i / 16 * 4 + i % 4]);
      }
      h[0] += a; h[1] += b; h[2] += c; h[3] += d;
    }
    return bytes(h, true);
  }
}
