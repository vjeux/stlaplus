package java.io;

public class DataInputStream extends FilterInputStream implements DataInput {
  public DataInputStream(InputStream in) { super(in); }
  public final int read(byte[] b) throws IOException { return in.read(b, 0, b.length); }
  public final int read(byte[] b, int off, int n) throws IOException { return in.read(b, off, n); }
  public final void readFully(byte[] b) throws IOException { readFully(b, 0, b.length); }
  public final void readFully(byte[] b, int off, int n) throws IOException { check(off, n, b.length); for (int r = 0; r < n; ) { int k = in.read(b, off + r, n - r); if (k < 0) throw new EOFException(); r += k; } }
  public final int skipBytes(int n) throws IOException { int t = 0; for (int k; t < n && (k = (int) in.skip(n - t)) > 0; ) t += k; return t; }
  private int one() throws IOException { int c = in.read(); if (c < 0) throw new EOFException(); return c; }
  public final boolean readBoolean() throws IOException { return one() != 0; }
  public final byte readByte() throws IOException { return (byte) one(); }
  public final int readUnsignedByte() throws IOException { return one(); }
  public final short readShort() throws IOException { return (short) readUnsignedShort(); }
  public final int readUnsignedShort() throws IOException { int a = one(); return a << 8 | one(); }
  public final char readChar() throws IOException { return (char) readUnsignedShort(); }
  /** All bytes at once, as Java reads them: a stream below sees one call. */
  private long number(int n) throws IOException { byte[] b = new byte[n]; readFully(b, 0, n); long v = 0; for (byte x : b) v = v << 8 | x & 255; return v; }
  public final int readInt() throws IOException { return (int) number(4); }
  public final long readLong() throws IOException { return number(8); }
  public final float readFloat() throws IOException { return Float.intBitsToFloat(readInt()); }
  public final double readDouble() throws IOException { return Double.longBitsToDouble(readLong()); }
  @Deprecated public final String readLine() throws IOException {
    StringBuilder b = new StringBuilder();
    int c = in.read();
    if (c < 0) return null;
    for (; c >= 0 && c != '\n'; c = in.read()) if (c != '\r') b.append((char) c);
    return b.toString();
  }
  public final String readUTF() throws IOException { return readUTF(this); }
  /** Java's own form of UTF-8: surrogates one by one, zero as two bytes. */
  public static final String readUTF(DataInput in) throws IOException {
    int n = in.readUnsignedShort();
    byte[] b = new byte[n];
    in.readFully(b);
    return utf(b, n);
  }
  static String utf(byte[] b, int n) throws UTFDataFormatException {
    StringBuilder s = new StringBuilder(n);
    for (int i = 0; i < n; ) {
      int c = b[i++] & 0xff;
      if (c < 0x80) { s.append((char) c); continue; }
      int more = c >> 5 == 6 ? 1 : c >> 4 == 14 ? 2 : 0;
      if (more == 0) throw new UTFDataFormatException("malformed input around byte " + (i - 1));
      if (i + more > n) throw new UTFDataFormatException("malformed input: partial character at end");
      int v = more == 1 ? c & 31 : c & 15;
      for (; more > 0; more--) { int d = b[i++]; if ((d & 0xc0) != 0x80) throw new UTFDataFormatException("malformed input around byte " + (i - 1)); v = v << 6 | d & 63; }
      s.append((char) v);
    }
    return s.toString();
  }
}
