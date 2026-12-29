package stla.http;

import java.io.*;

/** The part of a connection that is the text of one question: so many bytes, or pieces with their lengths. */
final class Body extends InputStream {
  private final InputStream in; private long left; private final boolean pieces; private final Runnable before; private boolean end, asked;
  /** `before` runs once, before the first byte is waited for. */
  Body(InputStream in, long length, boolean pieces, Runnable before) { this.in = in; left = pieces ? 0 : length; this.pieces = pieces; this.before = before; end = !pieces && length == 0; }
  @Override public int read() throws IOException { byte[] b = new byte[1]; return read(b, 0, 1) < 0 ? -1 : b[0] & 255; }
  @Override public int read(byte[] b, int at, int n) throws IOException {
    if (n == 0) return 0; if (end) return -1; if (!asked) { asked = true; if (before != null && in.available() == 0) before.run(); }
    if (pieces && left == 0) { left = length(); if (left == 0) { while (!line().isEmpty()) { } end = true; return -1; } }
    int k = in.read(b, at, (int) Math.min(n, left)); if (k < 0) throw new EOFException("Early EOF"); left -= k; if (left == 0) { if (pieces) { if (!line().isEmpty()) throw new IOException("bad chunk"); } else end = true; } return k;
  }
  private String line() throws IOException { StringBuilder s = new StringBuilder(); for (int c; (c = in.read()) != '\n'; ) { if (c < 0) throw new EOFException("Early EOF"); if (c != '\r') s.append((char) c); if (s.length() > 8192) throw new IOException("bad chunk"); } return s.toString(); }
  private long length() throws IOException { String s = line(); int i = s.indexOf(';'); if (i >= 0) s = s.substring(0, i); s = s.trim(); if (s.isEmpty() || s.length() > 15) throw new IOException("bad chunk"); long r = 0; for (int k = 0; k < s.length(); k++) { int d = Character.digit(s.charAt(k), 16); if (d < 0) throw new IOException("bad chunk"); r = r * 16 + d; } return r; }
  /** Whether the next question can come behind this one: the rest of the text goes, as far as it is there. */
  boolean rest() { byte[] b = new byte[8192]; try { while (!end) { if (in.available() == 0) return false; if (read(b, 0, b.length) < 0) break; } return true; } catch (IOException e) { return false; } }
}
