package java.io;

public class DataOutputStream extends FilterOutputStream implements DataOutput {
  protected int written;
  private final byte[] tmp = new byte[8];
  public DataOutputStream(OutputStream out) { super(out); }
  public synchronized void write(int b) throws IOException { out.write(b); written++; }
  public synchronized void write(byte[] b, int off, int n) throws IOException { out.write(b, off, n); written += n; }
  public void flush() throws IOException { out.flush(); }
  public final void writeBoolean(boolean v) throws IOException { write(v ? 1 : 0); }
  public final void writeByte(int v) throws IOException { write(v); }
  public final void writeShort(int v) throws IOException { tmp[0] = (byte) (v >> 8); tmp[1] = (byte) v; write(tmp, 0, 2); }
  public final void writeChar(int v) throws IOException { writeShort(v); }
  public final void writeInt(int v) throws IOException { for (int i = 0; i < 4; i++) tmp[i] = (byte) (v >> 24 - 8 * i); write(tmp, 0, 4); }
  public final void writeLong(long v) throws IOException { for (int i = 0; i < 8; i++) tmp[i] = (byte) (v >> 56 - 8 * i); write(tmp, 0, 8); }
  public final void writeFloat(float v) throws IOException { writeInt(Float.floatToIntBits(v)); }
  public final void writeDouble(double v) throws IOException { writeLong(Double.doubleToLongBits(v)); }
  public final void writeBytes(String s) throws IOException { for (int i = 0; i < s.length(); i++) write((byte) s.charAt(i)); }
  public final void writeChars(String s) throws IOException { for (int i = 0; i < s.length(); i++) writeShort(s.charAt(i)); }
  public final void writeUTF(String str) throws IOException {
    byte[] b = utf(str);
    if (b.length > 65535) throw new UTFDataFormatException(tooLong(str, b.length));
    byte[] all = new byte[b.length + 2];
    all[0] = (byte) (b.length >> 8);
    all[1] = (byte) b.length;
    System.arraycopy(b, 0, all, 2, b.length);
    write(all, 0, all.length);
  }
  static String tooLong(String s, int n) { return "encoded string (" + s.substring(0, 8) + "..." + s.substring(s.length() - 8) + ") too long: " + n + " bytes"; }
  static byte[] utf(String s) {
    int n = 0;
    for (int i = 0; i < s.length(); i++) { char c = s.charAt(i); n += c >= 1 && c < 0x80 ? 1 : c < 0x800 ? 2 : 3; }
    byte[] b = new byte[n];
    n = 0;
    for (int i = 0; i < s.length(); i++) {
      char c = s.charAt(i);
      if (c >= 1 && c < 0x80) b[n++] = (byte) c;
      else if (c < 0x800) { b[n++] = (byte) (0xc0 | c >> 6); b[n++] = (byte) (0x80 | c & 63); }
      else { b[n++] = (byte) (0xe0 | c >> 12); b[n++] = (byte) (0x80 | c >> 6 & 63); b[n++] = (byte) (0x80 | c & 63); }
    }
    return b;
  }
  public final int size() { return written; }
}
