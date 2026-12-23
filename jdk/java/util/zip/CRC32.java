package java.util.zip;

public class CRC32 implements Checksum {
  private static final int[] T = new int[256];
  static { for (int i = 0; i < 256; i++) { int c = i; for (int k = 0; k < 8; k++) c = (c & 1) != 0 ? c >>> 1 ^ 0xedb88320 : c >>> 1; T[i] = c; } }
  private int c;
  public CRC32() {}
  public void update(int b) { c = ~c; c = T[(c ^ b) & 0xff] ^ c >>> 8; c = ~c; }
  public void update(byte[] b, int off, int n) { int x = ~c; for (int i = 0; i < n; i++) x = T[(x ^ b[off + i]) & 0xff] ^ x >>> 8; c = ~x; }
  public long getValue() { return c & 0xffffffffL; }
  public void reset() { c = 0; }
}
