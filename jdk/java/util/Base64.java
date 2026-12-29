package java.util;

public class Base64 {
  private static final String ABC = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/";
  /** What each character stands for, or -1. */
  private static final byte[] VALUES = new byte[128];
  static { Arrays.fill(VALUES, (byte) -1); for (int i = 0; i < 64; i++) VALUES[ABC.charAt(i)] = (byte) i; }
  public static Encoder getEncoder() { return new Encoder(0); }
  public static Encoder getMimeEncoder() { return new Encoder(76); }
  public static Decoder getDecoder() { return new Decoder(false); }
  public static Decoder getMimeDecoder() { return new Decoder(true); }
  public static class Encoder {
    private final int width;
    private Encoder(int w) { width = w; }
    public String encodeToString(byte[] b) {
      StringBuilder s = new StringBuilder();
      int line = 0;
      for (int i = 0; i < b.length; i += 3) {
        if (width > 0 && line == width) { s.append("\r\n"); line = 0; }
        int v = (b[i] & 0xff) << 16 | (i + 1 < b.length ? (b[i + 1] & 0xff) << 8 : 0) | (i + 2 < b.length ? b[i + 2] & 0xff : 0);
        s.append(ABC.charAt(v >> 18)).append(ABC.charAt(v >> 12 & 63)).append(i + 1 < b.length ? ABC.charAt(v >> 6 & 63) : '=').append(i + 2 < b.length ? ABC.charAt(v & 63) : '=');
        line += 4;
      }
      return s.toString();
    }
    public byte[] encode(byte[] b) { return encodeToString(b).getBytes(java.nio.charset.StandardCharsets.ISO_8859_1); }
  }
  public static class Decoder {
    private final boolean loose;
    private Decoder(boolean l) { loose = l; }
    public byte[] decode(String s) {
      char[] a = s.toCharArray();
      byte[] r = new byte[a.length * 3 / 4 + 3];
      int n = 0, v = 0, k = 0;
      for (char c : a) {
        if (c == '=') break;
        int d = c < 128 ? VALUES[c] : -1;
        if (d < 0) { if (loose) continue; throw new IllegalArgumentException("Illegal base64 character " + Integer.toString(c, 16)); }
        v = v << 6 | d;
        if (++k == 4) { r[n++] = (byte) (v >> 16); r[n++] = (byte) (v >> 8); r[n++] = (byte) v; k = v = 0; }
      }
      if (k == 1) throw new IllegalArgumentException("Input byte[] should at least have 2 bytes for base64 bytes");
      if (k >= 2) r[n++] = (byte) (k == 2 ? v >> 4 : v >> 10);
      if (k == 3) r[n++] = (byte) (v >> 2);
      return Arrays.copyOf(r, n);
    }
    public byte[] decode(byte[] b) { return decode(new String(b, java.nio.charset.StandardCharsets.ISO_8859_1)); }
  }
}
