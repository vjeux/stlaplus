package java.io;

import java.nio.charset.Charset;
import java.util.Arrays;

public class ByteArrayOutputStream extends OutputStream {
  protected byte[] buf;
  protected int count;
  public ByteArrayOutputStream() { this(32); }
  public ByteArrayOutputStream(int n) { if (n < 0) throw new IllegalArgumentException("Negative initial size: " + n); buf = new byte[n]; }
  private void room(int n) { if (count + n > buf.length) buf = Arrays.copyOf(buf, Math.max(count + n, buf.length * 2)); }
  public synchronized void write(int b) { room(1); buf[count++] = (byte) b; }
  public synchronized void write(byte[] b, int off, int n) { InputStream.check(off, n, b.length); room(n); System.arraycopy(b, off, buf, count, n); count += n; }
  public void writeBytes(byte[] b) { write(b, 0, b.length); }
  public synchronized void writeTo(OutputStream out) throws IOException { out.write(buf, 0, count); }
  public synchronized void reset() { count = 0; }
  public synchronized byte[] toByteArray() { return Arrays.copyOf(buf, count); }
  public synchronized int size() { return count; }
  public synchronized String toString() { return new String(buf, 0, count); }
  public synchronized String toString(String charsetName) throws UnsupportedEncodingException { return new String(buf, 0, count, Charset.named(charsetName)); }
  public synchronized String toString(Charset charset) { if (charset == null) throw new NullPointerException(); return new String(buf, 0, count, charset); }
  public void close() throws IOException {}
}
