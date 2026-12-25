package java.util;

public final class UUID implements java.io.Serializable, Comparable<UUID> {
  private final long mostSigBits, leastSigBits;
  public UUID(long mostSigBits, long leastSigBits) { this.mostSigBits = mostSigBits; this.leastSigBits = leastSigBits; }
  public static UUID randomUUID() {
    byte[] r = new byte[16];
    Sys.random(r);
    long mostSigBits = 0, leastSigBits = 0;
    for (int i = 0; i < 8; i++) { mostSigBits = mostSigBits << 8 | r[i] & 0xff; leastSigBits = leastSigBits << 8 | r[i + 8] & 0xff; }
    return new UUID(mostSigBits & ~0xf000L | 0x4000L, leastSigBits & 0x3fffffffffffffffL | 0x8000000000000000L);
  }
  public long getMostSignificantBits() { return mostSigBits; }
  public long getLeastSignificantBits() { return leastSigBits; }
  private static String hex(long v, int n) { StringBuilder s = new StringBuilder(); for (int i = n - 1; i >= 0; i--) s.append(Character.forDigit((int) (v >> 4 * i) & 15, 16)); return s.toString(); }
  public String toString() { return hex(mostSigBits >> 32, 8) + "-" + hex(mostSigBits >> 16, 4) + "-" + hex(mostSigBits, 4) + "-" + hex(leastSigBits >> 48, 4) + "-" + hex(leastSigBits, 12); }
  public int hashCode() { long h = mostSigBits ^ leastSigBits; return (int) (h >> 32) ^ (int) h; }
  public boolean equals(Object obj) { return obj instanceof UUID && mostSigBits == ((UUID) obj).mostSigBits && leastSigBits == ((UUID) obj).leastSigBits; }
  public int compareTo(UUID val) { int c = Long.compare(mostSigBits, val.mostSigBits); return c != 0 ? c : Long.compare(leastSigBits, val.leastSigBits); }
}
