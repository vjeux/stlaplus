package java.io;

public class RandomAccessFile implements DataOutput, DataInput, Closeable {
  private final FileDescriptor fd;
  private final byte[] tmp = new byte[8];

  public RandomAccessFile(String name, String mode) throws FileNotFoundException { this(new File(name), mode); }
  public RandomAccessFile(File f, String mode) throws FileNotFoundException {
    int flags;
    if (mode.equals("r")) flags = Sys.O_RDONLY;
    else if (mode.equals("rw")) flags = Sys.O_RDWR | Sys.O_CREAT;
    else if (mode.equals("rws")) flags = Sys.O_RDWR | Sys.O_CREAT | 0x101000;
    else if (mode.equals("rwd")) flags = Sys.O_RDWR | Sys.O_CREAT | 0x1000;
    else throw new IllegalArgumentException("Illegal mode \"" + mode + "\" must be one of \"r\", \"rw\", \"rws\", or \"rwd\"");
    fd = FileDescriptor.open(f.getPath(), flags);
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
  public long getFilePointer() throws IOException { open(); return check(Sys.seek(fd.fd, 0, 1)); }
  public void seek(long at) throws IOException { if (at < 0) throw new IOException("Negative seek offset"); open(); check(Sys.seek(fd.fd, at, 0)); }
  public long length() throws IOException { open(); long[] s = new long[8]; check(Sys.fstat(fd.fd, s)); return s[1]; }
  public void setLength(long n) throws IOException { open(); long at = getFilePointer(); check(Sys.truncate(fd.fd, n)); if (at > n) seek(n); }
  public void close() throws IOException { fd.close(); }
  private int one() throws IOException { int c = read(); if (c < 0) throw new EOFException(); return c; }
  public final boolean readBoolean() throws IOException { return one() != 0; }
  public final byte readByte() throws IOException { return (byte) one(); }
  public final int readUnsignedByte() throws IOException { return one(); }
  public final short readShort() throws IOException { return (short) readUnsignedShort(); }
  public final int readUnsignedShort() throws IOException { int a = one(); return a << 8 | one(); }
  public final char readChar() throws IOException { return (char) readUnsignedShort(); }
  public final int readInt() throws IOException { int a = readUnsignedShort(); return a << 16 | readUnsignedShort(); }
  public final long readLong() throws IOException { long a = readInt(); return a << 32 | readInt() & 0xffffffffL; }
  public final float readFloat() throws IOException { return Float.intBitsToFloat(readInt()); }
  public final double readDouble() throws IOException { return Double.longBitsToDouble(readLong()); }
  public final String readLine() throws IOException {
    StringBuilder b = new StringBuilder();
    int c = read();
    if (c < 0) return null;
    for (; c >= 0 && c != '\n'; c = read()) { if (c == '\r') { long at = getFilePointer(); if (read() != '\n') seek(at); break; } b.append((char) c); }
    return b.toString();
  }
  public final String readUTF() throws IOException { return DataInputStream.readUTF(this); }
  public final void writeBoolean(boolean v) throws IOException { write(v ? 1 : 0); }
  public final void writeByte(int v) throws IOException { write(v); }
  public final void writeShort(int v) throws IOException { tmp[0] = (byte) (v >> 8); tmp[1] = (byte) v; fd.write(tmp, 0, 2); }
  public final void writeChar(int v) throws IOException { writeShort(v); }
  public final void writeInt(int v) throws IOException { for (int i = 0; i < 4; i++) tmp[i] = (byte) (v >> 24 - 8 * i); fd.write(tmp, 0, 4); }
  public final void writeLong(long v) throws IOException { for (int i = 0; i < 8; i++) tmp[i] = (byte) (v >> 56 - 8 * i); fd.write(tmp, 0, 8); }
  public final void writeFloat(float v) throws IOException { writeInt(Float.floatToIntBits(v)); }
  public final void writeDouble(double v) throws IOException { writeLong(Double.doubleToLongBits(v)); }
  public final void writeBytes(String s) throws IOException { byte[] b = new byte[s.length()]; s.getBytes(0, b.length, b, 0); write(b, 0, b.length); }
  public final void writeChars(String s) throws IOException { for (int i = 0; i < s.length(); i++) writeShort(s.charAt(i)); }
  public final void writeUTF(String s) throws IOException { byte[] b = DataOutputStream.utf(s); if (b.length > 65535) throw new UTFDataFormatException("encoded string too long: " + b.length + " bytes"); writeShort(b.length); write(b, 0, b.length); }
}
