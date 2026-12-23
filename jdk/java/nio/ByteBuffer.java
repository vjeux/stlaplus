package java.nio;

public final class ByteBuffer {
  public final byte[] b;
  public final int off, n;
  private ByteBuffer(byte[] b, int off, int n) { this.b = b; this.off = off; this.n = n; }
  public static ByteBuffer wrap(byte[] b) { return new ByteBuffer(b, 0, b.length); }
  public static ByteBuffer wrap(byte[] b, int off, int n) { return new ByteBuffer(b, off, n); }
}
