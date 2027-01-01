package java.io;

import java.util.NoSuchElementException;
import java.util.stream.Stream;

public class BufferedReader extends Reader {
  private Reader in;
  private char[] c;
  private int at, n, mark = -1, limit;
  private boolean skipLF, markedSkipLF;

  public BufferedReader(Reader in) { this(in, 8192); }
  public BufferedReader(Reader in, int size) { super(in.getClass() == null ? null : in); if (size <= 0) throw new IllegalArgumentException("Buffer size <= 0"); this.in = in; c = new char[size]; }
  private void open() throws IOException { if (in == null) throw new IOException("Stream closed"); }
  private boolean fill() throws IOException {
    int to = 0;
    if (mark >= 0) {
      if (at - mark >= limit) { mark = -2; limit = 0; }
      else { to = at - mark; if (limit <= c.length) System.arraycopy(c, mark, c, 0, to); else { char[] d = new char[Math.min(Math.max(c.length * 2, 16), limit)]; System.arraycopy(c, mark, d, 0, to); c = d; } mark = 0; at = n = to; }
    }
    int k;
    do k = in.read(c, to, c.length - to); while (k == 0);
    if (k <= 0) return false;
    n = to + k;
    at = to;
    return true;
  }
  public int read() throws IOException {
    synchronized (lock) {
      open();
      while (true) {
        if (at >= n && !fill()) return -1;
        if (skipLF) { skipLF = false; if (c[at] == '\n') { at++; continue; } }
        return c[at++];
      }
    }
  }
  public int read(char[] cbuf, int off, int len) throws IOException {
    synchronized (lock) {
      open();
      InputStream.check(off, len, cbuf.length);
      if (len == 0) return 0;
      int t = 0;
      while (t < len) {
        if (at >= n) {
          if (t > 0 && !in.ready()) break;
          // As its description says: if nobody wants to come back, so many letters go straight to the caller.
          if (len - t >= c.length && mark < 0 && !skipLF) { int k = in.read(cbuf, off + t, len - t); if (k <= 0) return t == 0 ? k : t; t += k; continue; }
          if (!fill()) return t == 0 ? -1 : t;
        }
        if (skipLF) { skipLF = false; if (c[at] == '\n') { at++; if (at >= n && !fill()) return t == 0 ? -1 : t; } }
        int k = Math.min(len - t, n - at);
        System.arraycopy(c, at, cbuf, off + t, k);
        at += k;
        t += k;
      }
      return t;
    }
  }
  public String readLine() throws IOException { return line(false); }
  /** `cr`: the letter before was a `\r`, and a `\n` that comes now belongs to it. */
  String line(boolean cr) throws IOException {
    synchronized (lock) {
      open();
      if (cr) skipLF = true;
      StringBuilder b = null;
      while (true) {
        if (at >= n && !fill()) return b != null && b.length() > 0 ? b.toString() : null;
        if (skipLF && c[at] == '\n') { skipLF = false; at++; if (at >= n) continue; }
        skipLF = false;
        int i = at;
        while (i < n && c[i] != '\n' && c[i] != '\r') i++;
        int from = at;
        at = i;
        if (i < n) {
          String s = b == null ? new String(c, from, i - from) : b.append(c, from, i - from).toString();
          at++;
          if (c[i] == '\r') skipLF = true;
          return s;
        }
        if (b == null) b = new StringBuilder(80);
        b.append(c, from, i - from);
      }
    }
  }
  public long skip(long count) throws IOException {
    if (count < 0) throw new IllegalArgumentException("skip value is negative");
    synchronized (lock) {
      open();
      long left = count;
      while (left > 0) { if (at >= n && !fill()) break; if (skipLF) { skipLF = false; if (c[at] == '\n') at++; } int k = (int) Math.min(left, n - at); at += k; left -= k; }
      return count - left;
    }
  }
  public boolean ready() throws IOException {
    synchronized (lock) {
      open();
      if (skipLF) { if (at >= n && in.ready()) fill(); if (at < n) { if (c[at] == '\n') at++; skipLF = false; } }
      return at < n || in.ready();
    }
  }
  public boolean markSupported() { return true; }
  public void mark(int k) throws IOException { if (k < 0) throw new IllegalArgumentException("Read-ahead limit < 0"); synchronized (lock) { open(); limit = k; mark = at; markedSkipLF = skipLF; } }
  public void reset() throws IOException { synchronized (lock) { open(); if (mark < 0) throw new IOException(mark == -2 ? "Mark invalid" : "Stream not marked"); at = mark; skipLF = markedSkipLF; } }
  public void close() throws IOException { synchronized (lock) { if (in == null) return; try { in.close(); } finally { in = null; } } }
  public Stream<String> lines() {
    return Stream.over(new java.util.Iterator<String>() {
      String next;
      public boolean hasNext() { if (next == null) try { next = readLine(); } catch (IOException e) { throw new UncheckedIOException(e); } return next != null; }
      public String next() { if (!hasNext()) throw new NoSuchElementException(); String s = next; next = null; return s; }
    });
  }
}
