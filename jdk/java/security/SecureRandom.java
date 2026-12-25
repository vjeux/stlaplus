package java.security;

/** Random numbers from the system. */
public class SecureRandom extends java.util.Random {
  public SecureRandom() { super(0); }
  public static SecureRandom getInstance(String algorithm) throws NoSuchAlgorithmException { return new SecureRandom(); }
  public static SecureRandom getInstance(String algorithm, String provider) throws NoSuchAlgorithmException, NoSuchProviderException { return new SecureRandom(); }
  @Override public void setSeed(long s) {}
  @Override public void nextBytes(byte[] bytes) { Sys.random(bytes); }
  @Override protected int next(int bits) { byte[] b = new byte[4]; nextBytes(b); return (b[0] << 24 | (b[1] & 255) << 16 | (b[2] & 255) << 8 | b[3] & 255) >>> 32 - bits; }
}
