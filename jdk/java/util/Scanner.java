package java.util;

import java.io.*;

/** Tokens between white space, and lines. */
public final class Scanner implements Iterator<String>, Closeable {
  private final Reader in;
  private final StringBuilder b = new StringBuilder();
  private int at;
  private boolean ended, closed;
  private String delim;
  public Scanner(InputStream source) { this(new InputStreamReader(Objects.requireNonNull(source, "source"))); }
  public Scanner(InputStream source, String charsetName) { this(new InputStreamReader(Objects.requireNonNull(source, "source"), charset(charsetName))); }
  /** Unlike a stream, a file ends for a Scanner where it is not valid in its character set. */
  public Scanner(File source) throws FileNotFoundException { this(new InputStreamReader(new Whole(source), java.nio.charset.Charset.defaultCharset().newDecoder())); }
  /** Java reads the file through a channel, which always has more to give until its end has been seen. */
  private static final class Whole extends FileInputStream { Whole(File f) throws FileNotFoundException { super(f); } public int available() { return 1; } }
  private static java.nio.charset.Charset charset(String s) { Objects.requireNonNull(s, "charsetName"); try { return java.nio.charset.Charset.forName(s); } catch (java.nio.charset.IllegalCharsetNameException | java.nio.charset.UnsupportedCharsetException e) { throw new IllegalArgumentException(e); } }
  public Scanner(String source) { this(new StringReader(source)); }
  public Scanner(Reader r) { in = r; }
  private void open() { if (closed) throw new IllegalStateException("Scanner closed"); }
  private IOException last;
  public IOException ioException() { return last; }
  private boolean more() {
    if (ended) return false;
    char[] c = new char[1024];
    try { int n = in.read(c, 0, c.length); if (n < 0) { ended = true; return false; } if (at > 4096) { b.delete(0, at); at = 0; } b.append(c, 0, n); return true; } catch (IOException e) { last = e; ended = true; return false; }
  }
  /** Start and end of the next token, or null. */
  private int[] token() {
    open();
    if (delim != null) { while (more()) { } int e = delim.equals("\\A") ? b.length() : b.indexOf(delim, at); return at >= b.length() ? null : new int[] {at, e < 0 ? b.length() : e}; }
    int i = at;
    while (true) { while (i < b.length() && Character.isWhitespace(b.charAt(i))) i++; if (i < b.length()) break; int d = at; if (!more()) return null; i -= d - at; }
    int e = i;
    while (true) { while (e < b.length() && !Character.isWhitespace(b.charAt(e))) e++; if (e < b.length()) break; int d = at; if (!more()) break; i -= d - at; e -= d - at; }
    return new int[] {i, e};
  }
  public Scanner useDelimiter(String pattern) { delim = pattern; return this; }
  public boolean hasNext() { return token() != null; }
  public String next() { int[] t = token(); if (t == null) throw new NoSuchElementException(); at = t[1]; return b.substring(t[0], t[1]); }
  public boolean hasNextInt() { int[] t = token(); if (t == null) return false; try { Integer.parseInt(b.substring(t[0], t[1])); return true; } catch (NumberFormatException e) { return false; } }
  public int nextInt() { int[] t = token(); if (t == null) throw new NoSuchElementException(); String s = b.substring(t[0], t[1]); try { int v = Integer.parseInt(s); at = t[1]; return v; } catch (NumberFormatException e) { throw new InputMismatchException("For input string: \"" + s + "\""); } }
  public long nextLong() { String s = next(); try { return Long.parseLong(s); } catch (NumberFormatException e) { throw new InputMismatchException("For input string: \"" + s + "\""); } }
  private int lineEnd() { int i = at; while (true) { while (i < b.length() && b.charAt(i) != '\n' && b.charAt(i) != '\r') i++; if (i < b.length()) return i; int d = at; if (!more()) return i; i -= d - at; } }
  public boolean hasNextLine() { open(); return at < b.length() || more(); }
  public String nextLine() {
    open();
    if (!hasNextLine()) throw new NoSuchElementException("No line found");
    int e = lineEnd();
    String s = b.substring(at, e);
    at = e < b.length() ? e + 1 : e;
    if (e < b.length() && b.charAt(e) == '\r') { if (at == b.length()) more(); if (at < b.length() && b.charAt(at) == '\n') at++; }
    return s;
  }
  public void close() { if (closed) return; closed = true; try { in.close(); } catch (IOException e) { } }
}
