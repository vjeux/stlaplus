package java.io;

/** Subclasses override the basic operations and see what the other ones do with them, so each one has to call the same as in Java. */
public class RandomAccessFile implements DataOutput, DataInput, Closeable {
  private final FileDescriptor fd;
  private final byte[] tmp = new byte[8];

  public RandomAccessFile(String name, String mode) throws FileNotFoundException { this(name == null ? null : new File(name), mode); }
  public RandomAccessFile(File file, String mode) throws FileNotFoundException {
    int flags;
    if (mode.equals("r")) flags = Sys.O_RDONLY;
    else if (mode.equals("rw")) flags = Sys.O_RDWR | Sys.O_CREAT;
    else if (mode.equals("rws")) flags = Sys.O_RDWR | Sys.O_CREAT | 0x101000;
    else if (mode.equals("rwd")) flags = Sys.O_RDWR | Sys.O_CREAT | 0x1000;
    else throw new IllegalArgumentException("Illegal mode \"" + mode + "\" must be one of \"r\", \"rw\", \"rws\", or \"rwd\"");
    fd = FileDescriptor.open(file, flags);
  }
  public final FileDescriptor getFD() { return fd; }
  private void open() throws IOException { if (fd.fd < 0) throw new IOException("Stream Closed"); }
  private long check(long r) throws IOException { if (r < 0) throw new IOException(Sys.error((int) r)); return r; }
  public int read() throws IOException { return fd.read(tmp, 0, 1) < 0 ? -1 : tmp[0] & 0xff; }
  public int read(byte[] b, int off, int n) throws IOException { return fd.read(b, off, n); }
  public int read(byte[] b) throws IOException { return fd.read(b, 0, b.length); }
  public final void readFully(byte[] b) throws IOException { readFully(b, 0, b.length); }
  public final void readFully(byte[] b, int off, int n) throws IOException { int r = 0; do { int k = read(b, off + r, n - r); if (k < 0) throw new EOFException(); r += k; } while (r < n); }
  public int skipBytes(int n) throws IOException { if (n <= 0) return 0; long a = getFilePointer(), z = Math.min(a + n, length()); seek(z); return (int) (z - a); }
  public void write(int b) throws IOException { tmp[0] = (byte) b; fd.write(tmp, 0, 1); }
  public void write(byte[] b) throws IOException { fd.write(b, 0, b.length); }
  public void write(byte[] b, int off, int n) throws IOException { fd.write(b, off, n); }
  private long at() throws IOException { open(); return check(Sys.seek(fd.fd, 0, 1)); }
  public long getFilePointer() throws IOException { return at(); }
  public void seek(long at) throws IOException { if (at < 0) throw new IOException("Negative seek offset"); open(); check(Sys.seek(fd.fd, at, 0)); }
  public long length() throws IOException { open(); long[] s = new long[8]; check(Sys.fstat(fd.fd, s)); return s[1]; }
  public void setLength(long n) throws IOException { long at = at(); check(Sys.truncate(fd.fd, n)); if (at > n) check(Sys.seek(fd.fd, n, 0)); }
  public void close() throws IOException { fd.close(); }
  public final boolean readBoolean() throws IOException { return readUnsignedByte() != 0; }
  public final byte readByte() throws IOException { return (byte) readUnsignedByte(); }
  public final int readUnsignedByte() throws IOException { int b = read(); if (b < 0) throw new EOFException(); return b; }
  private long number(int n) throws IOException { byte[] b = new byte[n]; readFully(b, 0, n); long r = 0; for (int i = 0; i < n; i++) r = r << 8 | b[i] & 0xff; return r; }
  public final short readShort() throws IOException { return (short) number(2); }
  public final int readUnsignedShort() throws IOException { return readShort() & 0xffff; }
  public final char readChar() throws IOException { return (char) readShort(); }
  public final int readInt() throws IOException { return (int) number(4); }
  public final long readLong() throws IOException { return number(8); }
  public final float readFloat() throws IOException { return Float.intBitsToFloat((int) number(4)); }
  public final double readDouble() throws IOException { return Double.longBitsToDouble(number(8)); }
  public final String readLine() throws IOException {
    StringBuilder b = new StringBuilder();
    int c = read();
    for (; c >= 0 && c != '\n'; c = read()) { if (c == '\r') { long at = getFilePointer(); if (read() != '\n') seek(at); break; } b.append((char) c); }
    return c < 0 && b.length() == 0 ? null : b.toString();
  }
  public final String readUTF() throws IOException { return DataInputStream.readUTF(this); }
  public final void writeBoolean(boolean v) throws IOException { write(v ? 1 : 0); }
  public final void writeByte(int v) throws IOException { write(v); }
  private void number(long v, int n) throws IOException { byte[] b = new byte[n]; for (int i = n - 1; i >= 0; i--, v >>= 8) b[i] = (byte) v; write(b, 0, n); }
  public final void writeShort(int v) throws IOException { number(v, 2); }
  public final void writeChar(int v) throws IOException { writeShort(v); }
  public final void writeInt(int v) throws IOException { number(v, 4); }
  public final void writeLong(long v) throws IOException { number(v, 8); }
  public final void writeFloat(float v) throws IOException { number(Float.floatToIntBits(v), 4); }
  public final void writeDouble(double v) throws IOException { number(Double.doubleToLongBits(v), 8); }
  public final void writeBytes(String s) throws IOException { byte[] b = new byte[s.length()]; s.getBytes(0, b.length, b, 0); fd.write(b, 0, b.length); }
  public final void writeChars(String s) throws IOException { byte[] b = new byte[2 * s.length()]; for (int i = 0; i < s.length(); i++) { b[2 * i] = (byte) (s.charAt(i) >> 8); b[2 * i + 1] = (byte) s.charAt(i); } fd.write(b, 0, b.length); }
  public final void writeUTF(String str) throws IOException {
    byte[] b = DataOutputStream.utf(str), c = new byte[b.length + 2];
    if (b.length > 65535) throw new UTFDataFormatException(DataOutputStream.tooLong(str, b.length));
    c[0] = (byte) (b.length >> 8);
    c[1] = (byte) b.length;
    System.arraycopy(b, 0, c, 2, b.length);
    write(c, 0, c.length);
  }
}
