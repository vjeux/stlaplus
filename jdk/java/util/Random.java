package java.util;

import java.util.stream.*;

/** Java's linear congruential generator; the numbers for a seed are part of its specification. */
public class Random implements java.io.Serializable {
  private static long uniquifier = 8682522807148012L;
  private long seed;
  private double nextNextGaussian;
  private boolean haveNextNextGaussian;

  private static synchronized long unique() { return uniquifier *= 1181783497276652981L; }
  public Random() { this(unique() ^ System.nanoTime()); }
  public Random(long s) { if (getClass() == Random.class) seed = scramble(s); else { seed = 0; setSeed(s); } }
  private static long scramble(long s) { return (s ^ 0x5DEECE66DL) & (1L << 48) - 1; }
  public synchronized void setSeed(long s) { seed = scramble(s); haveNextNextGaussian = false; }
  protected synchronized int next(int bits) { seed = seed * 0x5DEECE66DL + 0xBL & (1L << 48) - 1; return (int) (seed >>> 48 - bits); }
  public void nextBytes(byte[] bytes) { for (int i = 0; i < bytes.length; ) for (int r = nextInt(), n = Math.min(bytes.length - i, 4); n-- > 0; r >>= 8) bytes[i++] = (byte) r; }
  public int nextInt() { return next(32); }
  public int nextInt(int n) {
    if (n <= 0) throw new IllegalArgumentException("bound must be positive");
    int r = next(31), m = n - 1;
    if ((n & m) == 0) return (int) (n * (long) r >> 31);
    for (int u = r; u - (r = u % n) + m < 0; u = next(31)) { }
    return r;
  }
  public int nextInt(int a, int b) {
    if (a >= b) throw new IllegalArgumentException("bound must be greater than origin");
    int r = nextInt(), n = b - a, m = n - 1;
    if (n <= 0) { while (r < a || r >= b) r = nextInt(); return r; }
    if ((n & m) == 0) return (r & m) + a;
    for (int u = r >>> 1; u + m - (r = u % n) < 0; u = nextInt() >>> 1) { }
    return r + a;
  }
  public long nextLong() { return ((long) next(32) << 32) + next(32); }
  public boolean nextBoolean() { return next(1) != 0; }
  public float nextFloat() { return next(24) / (float) (1 << 24); }
  public double nextDouble() { return (((long) next(26) << 27) + next(27)) * 0x1.0p-53; }
  public synchronized double nextGaussian() {
    if (haveNextNextGaussian) { haveNextNextGaussian = false; return nextNextGaussian; }
    double a, b, s;
    do { a = 2 * nextDouble() - 1; b = 2 * nextDouble() - 1; s = a * a + b * b; } while (s >= 1 || s == 0);
    double m = Math.sqrt(-2 * StrictMath.log(s) / s);
    nextNextGaussian = b * m;
    haveNextNextGaussian = true;
    return a * m;
  }
  public IntStream ints(long n, int a, int b) { return IntStream.generate(() -> nextInt(a, b)).limit(n); }
  public IntStream ints(int a, int b) { return IntStream.generate(() -> nextInt(a, b)); }
  public LongStream longs() { return LongStream.generate(() -> nextLong()); }
  public long nextLong(long bound) {
    if (bound <= 0) throw new IllegalArgumentException("bound must be positive");
    long m = bound - 1, r = nextLong();
    if ((bound & m) == 0) return r & m;
    for (long u = r >>> 1; u + m - (r = u % bound) < 0; u = nextLong() >>> 1) { }
    return r;
  }
  public long nextLong(long from, long bound) {
    if (from >= bound) throw new IllegalArgumentException("bound must be greater than origin");
    long r = nextLong(), n = bound - from, m = n - 1;
    if ((n & m) == 0) return (r & m) + from;
    if (n > 0) { for (long u = r >>> 1; u + m - (r = u % n) < 0; u = nextLong() >>> 1) { } return r + from; }
    while (r < from || r >= bound) r = nextLong();
    return r;
  }
  private void writeObject(java.io.ObjectOutputStream s) throws java.io.IOException { s.defaultWriteObject(); }
}
