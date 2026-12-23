package java.io;

public class BufferedOutputStream extends FilterOutputStream {
  protected byte[] buf;
  protected int count;

  public BufferedOutputStream(OutputStream out) { this(out, 8192); }
  public BufferedOutputStream(OutputStream out, int size) { super(out); if (size <= 0) throw new IllegalArgumentException("Buffer size <= 0"); buf = new byte[size]; }
  private void push() throws IOException { if (count > 0) { out.write(buf, 0, count); count = 0; } }
  public synchronized void write(int b) throws IOException { if (count >= buf.length) push(); buf[count++] = (byte) b; }
  public synchronized void write(byte[] b, int off, int n) throws IOException {
    if (n >= buf.length) { push(); out.write(b, off, n); return; }
    if (n > buf.length - count) push();
    System.arraycopy(b, off, buf, count, n);
    count += n;
  }
  public synchronized void flush() throws IOException { push(); out.flush(); }
}
