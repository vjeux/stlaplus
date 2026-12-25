package java.io;

public class StringReader extends Reader {
  private String s;
  private int at, mark;
  public StringReader(String s) { this.s = java.util.Objects.requireNonNull(s); }
  private void open() throws IOException { if (s == null) throw new IOException("Stream closed"); }
  public int read() throws IOException { open(); return at < s.length() ? s.charAt(at++) : -1; }
  public int read(char[] cbuf, int off, int n) throws IOException { open(); InputStream.check(off, n, cbuf.length); if (n == 0) return 0; if (at >= s.length()) return -1; n = Math.min(n, s.length() - at); s.getChars(at, at + n, cbuf, off); at += n; return n; }
  public long skip(long n) throws IOException { open(); long k = Math.max(-at, Math.min(n, s.length() - at)); at += (int) k; return k; }
  public boolean ready() throws IOException { open(); return true; }
  public boolean markSupported() { return true; }
  public void mark(int n) throws IOException { open(); mark = at; }
  public void reset() throws IOException { open(); at = mark; }
  public void close() { s = null; }
}
