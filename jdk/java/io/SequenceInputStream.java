package java.io;

import java.util.Enumeration;

public class SequenceInputStream extends InputStream {
  private final Enumeration<? extends InputStream> e;
  private InputStream in;
  public SequenceInputStream(Enumeration<? extends InputStream> e) { this.e = e; in = e.hasMoreElements() ? e.nextElement() : null; }
  public SequenceInputStream(InputStream a, InputStream b) { this(java.util.Collections.enumeration(java.util.Arrays.asList(a, b))); }
  private void next() throws IOException { if (in != null) in.close(); in = e.hasMoreElements() ? e.nextElement() : null; }
  public int available() throws IOException { return in == null ? 0 : in.available(); }
  public int read() throws IOException { while (in != null) { int c = in.read(); if (c >= 0) return c; next(); } return -1; }
  public int read(byte[] b, int off, int n) throws IOException { check(off, n, b.length); if (in == null) return -1; if (n == 0) return 0; while (in != null) { int k = in.read(b, off, n); if (k > 0) return k; next(); } return -1; }
  public void close() throws IOException { while (in != null) next(); }
}
