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
  public static UUID fromString(String name) {
    int n = name.length(); if (n > 36) throw new IllegalArgumentException("UUID string too large");
    int a = name.indexOf('-'), b = name.indexOf('-', a + 1), c = name.indexOf('-', b + 1), d = name.indexOf('-', c + 1), e = name.indexOf('-', d + 1);
    if (d < 0 || e >= 0) throw new IllegalArgumentException("Invalid UUID string: " + name);
    long l1 = part(name, 0, a) & 0xffffffffL, l2 = part(name, a + 1, b) & 0xffffL, l3 = part(name, b + 1, c) & 0xffffL, l4 = part(name, c + 1, d) & 0xffffL, l5 = part(name, d + 1, n) & 0xffffffffffffL;
    return new UUID(l1 << 32 | l2 << 16 | l3, l4 << 48 | l5);
  }
  /** Hexadecimal digits, perhaps with a sign in front. Java says at which place it goes wrong. */
  private static long part(String s, int from, int to) {
    if (from >= to) throw new NumberFormatException("");
    long v = 0, max = Long.MAX_VALUE; int i = from; char c = s.charAt(i); boolean minus = false;
    if (c < '0') { minus = c == '-'; if (!minus && c != '+') throw bad(s, from, to, 0); if (to - from == 1) throw bad(s, from, to, 1); if (minus) max = Long.MIN_VALUE; i++; }
    else if (Character.digit(c, 16) < 0) throw bad(s, from, to, 0);
    for (; i < to; i++) { int d = Character.digit(s.charAt(i), 16); if (d < 0 || v < Long.MIN_VALUE / 16 || v * 16 < (minus ? Long.MIN_VALUE : -Long.MAX_VALUE) + d) throw bad(s, from, to, i - from); v = v * 16 - d; }
    return minus ? v : -v;
  }
  private static NumberFormatException bad(String s, int from, int to, int i) { return new NumberFormatException("Error at index " + i + " in: \"" + s.substring(from, to) + "\""); }
  public long getMostSignificantBits() { return mostSigBits; }
  public long getLeastSignificantBits() { return leastSigBits; }
  private static String hex(long v, int n) { StringBuilder s = new StringBuilder(); for (int i = n - 1; i >= 0; i--) s.append(Character.forDigit((int) (v >> 4 * i) & 15, 16)); return s.toString(); }
  public String toString() { return hex(mostSigBits >> 32, 8) + "-" + hex(mostSigBits >> 16, 4) + "-" + hex(mostSigBits, 4) + "-" + hex(leastSigBits >> 48, 4) + "-" + hex(leastSigBits, 12); }
  public int hashCode() { long h = mostSigBits ^ leastSigBits; return (int) (h >> 32) ^ (int) h; }
  public boolean equals(Object obj) { return obj instanceof UUID && mostSigBits == ((UUID) obj).mostSigBits && leastSigBits == ((UUID) obj).leastSigBits; }
  public int compareTo(UUID val) { int c = Long.compare(mostSigBits, val.mostSigBits); return c != 0 ? c : Long.compare(leastSigBits, val.leastSigBits); }
}
