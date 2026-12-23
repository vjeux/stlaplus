package java.util;

public final class UUID implements java.io.Serializable, Comparable<UUID> {
  private final long a, b;
  public UUID(long a, long b) { this.a = a; this.b = b; }
  public static UUID randomUUID() {
    byte[] r = new byte[16];
    Sys.random(r);
    long a = 0, b = 0;
    for (int i = 0; i < 8; i++) { a = a << 8 | r[i] & 0xff; b = b << 8 | r[i + 8] & 0xff; }
    return new UUID(a & ~0xf000L | 0x4000L, b & 0x3fffffffffffffffL | 0x8000000000000000L);
  }
  public long getMostSignificantBits() { return a; }
  public long getLeastSignificantBits() { return b; }
  private static String hex(long v, int n) { StringBuilder s = new StringBuilder(); for (int i = n - 1; i >= 0; i--) s.append(Character.forDigit((int) (v >> 4 * i) & 15, 16)); return s.toString(); }
  public String toString() { return hex(a >> 32, 8) + "-" + hex(a >> 16, 4) + "-" + hex(a, 4) + "-" + hex(b >> 48, 4) + "-" + hex(b, 12); }
  public int hashCode() { long h = a ^ b; return (int) (h >> 32) ^ (int) h; }
  public boolean equals(Object o) { return o instanceof UUID && a == ((UUID) o).a && b == ((UUID) o).b; }
  public int compareTo(UUID o) { int c = Long.compare(a, o.a); return c != 0 ? c : Long.compare(b, o.b); }
}
