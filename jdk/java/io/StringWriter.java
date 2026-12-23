package java.io;

public class StringWriter extends Writer {
  private final StringBuffer b;
  public StringWriter() { b = new StringBuffer(); }
  public StringWriter(int n) { b = new StringBuffer(n); }
  public void write(int c) { b.append((char) c); }
  public void write(char[] c, int off, int n) { b.append(c, off, n); }
  public void write(String s) { b.append(s); }
  public void write(String s, int off, int n) { b.append(s, off, off + n); }
  public StringWriter append(CharSequence s) { write(String.valueOf(s)); return this; }
  public StringWriter append(char c) { write(c); return this; }
  public String toString() { return b.toString(); }
  public StringBuffer getBuffer() { return b; }
  public void flush() {}
  public void close() throws IOException {}
}
