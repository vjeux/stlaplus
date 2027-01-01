package java.io;

/** Counts the lines that were read. `read` gives `\n` for each end of a line. A last line without an end counts when the end of the text was read, once. */
public class LineNumberReader extends BufferedReader {
  private int line, markedLine;
  /** The letter before was a `\r`: a `\n` that comes now belongs to it. */
  private boolean cr, markedCr;
  /** The letter before was one of a line. `mark` does not keep that, and nobody knows it behind a `skip`, as in Java. */
  private boolean inside;
  public LineNumberReader(Reader in) { super(in); }
  public LineNumberReader(Reader in, int sz) { super(in, sz); }
  public void setLineNumber(int lineNumber) { line = lineNumber; }
  public int getLineNumber() { return line; }
  private void end() { if (inside) line++; inside = false; }
  public int read() throws IOException {
    synchronized (lock) { int c = super.read(); if (cr) { if (c == '\n') c = super.read(); cr = false; } if (c < 0) { end(); return c; } inside = c != '\r' && c != '\n'; if (inside) return c; cr = c == '\r'; line++; return '\n'; }
  }
  public int read(char[] cbuf, int off, int len) throws IOException {
    synchronized (lock) { int n = super.read(cbuf, off, len); if (n < 0) end(); for (int i = off; i < off + n; i++) { char c = cbuf[i]; inside = c != '\r' && c != '\n'; if (c == '\r' || c == '\n' && !cr) line++; cr = c == '\r'; } return n; }
  }
  public String readLine() throws IOException { synchronized (lock) { String l = line(cr); cr = false; if (l == null) end(); else { line++; inside = false; } return l; } }
  public long skip(long n) throws IOException { if (n < 0) throw new IllegalArgumentException("skip() value is negative"); synchronized (lock) { char[] c = new char[(int) Math.min(n, 8192)]; long left = n; while (left > 0) { int k = read(c, 0, (int) Math.min(left, c.length)); if (k < 0) break; left -= k; } if (left < n) inside = false; return n - left; } }
  public void mark(int readAheadLimit) throws IOException { synchronized (lock) { super.mark(cr && readAheadLimit >= 0 && readAheadLimit < Integer.MAX_VALUE ? readAheadLimit + 1 : readAheadLimit); markedLine = line; markedCr = cr; } }
  public void reset() throws IOException { synchronized (lock) { super.reset(); line = markedLine; cr = markedCr; } }
}
