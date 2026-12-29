package stla.grpc;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

/** Google's protocol buffers: a message field by field, `while (m.next()) switch (m.field)`, and the other way round. */
public final class Message {
  /** The bytes are no message. */
  public static final class Broken extends RuntimeException { Broken(String s) { super(s); } }
  private final byte[] b; private int i; private final int end; private int begin;
  /** The number of the field and how it is written: 0 a number, 2 bytes. */
  public int field, kind;

  public Message(byte[] b) { this.b = b; end = b.length; }
  private Message(byte[] b, int i, int end) { this.b = b; this.i = i; this.end = end; }
  public boolean next() { if (i >= end) return false; begin = i; long t = number(); field = (int) t >>> 3; kind = (int) t & 7; if (field == 0) throw new Broken("Protocol message contained an invalid tag (zero)."); return true; }
  public long number() { long r = 0; for (int s = 0; s < 64; s += 7) { if (i >= end) throw new Broken("While parsing a protocol message, the input ended unexpectedly"); int c = b[i++]; r |= (c & 127L) << s; if (c >= 0) return r; } throw new Broken("CodedInputStream encountered a malformed varint."); }
  private int length() { int n = (int) number(); if (n < 0 || n > end - i) throw new Broken("While parsing a protocol message, the input ended unexpectedly"); int at = i; i += n; return at; }
  public byte[] bytes() { int at = length(); return Arrays.copyOfRange(b, at, i); }
  public Message inner() { int at = length(); return new Message(b, at, i); }
  public String text() { int at = length(); check(at, i); return new String(b, at, i - at, StandardCharsets.UTF_8); }
  /** A field that nobody knows, whole. */
  public byte[] skip() { int at = begin; skip(kind, field); return Arrays.copyOfRange(b, at, i); }
  private void skip(int kind, int field) {
    switch (kind) {
      case 0: number(); break; case 1: i += 8; break; case 2: length(); break; case 5: i += 4; break;
      case 3: while (true) { if (i >= end) throw new Broken("While parsing a protocol message, the input ended unexpectedly"); long t = number(); int k = (int) t & 7, f = (int) t >>> 3; if (k == 4) { if (f != field) throw new Broken("Protocol message end-group tag did not match expected tag."); break; } skip(k, f); } break;
      default: throw new Broken("Protocol message tag had invalid wire type.");
    }
    if (i > end) throw new Broken("While parsing a protocol message, the input ended unexpectedly");
  }
  /** Texts have to be UTF-8. */
  private void check(int i, int end) {
    while (i < end) {
      int c = b[i++]; if (c >= 0) continue; int n = c >= -62 && c < -32 ? 1 : c >= -32 && c < -16 ? 2 : c >= -16 && c <= -12 ? 3 : 0; if (n == 0 || end - i < n) throw new Broken("Protocol message had invalid UTF-8."); int d = b[i];
      if (d >= -64 || c == -32 && d < -96 || c == -19 && d >= -96 || c == -16 && d < -112 || c == -12 && d >= -112) throw new Broken("Protocol message had invalid UTF-8."); for (int k = 1; k < n; k++) if (b[i + k] >= -64) throw new Broken("Protocol message had invalid UTF-8."); i += n;
    }
  }

  /** Writes a message. What is 0 or empty is left out by whoever calls. */
  public static final class Out {
    private final ByteArrayOutputStream o = new ByteArrayOutputStream();
    private void raw(long v) { while ((v & ~127L) != 0) { o.write((int) (v & 127 | 128)); v >>>= 7; } o.write((int) v); }
    public Out number(int field, long v) { raw((long) field << 3); raw(v); return this; }
    public Out bytes(int field, byte[] b) { raw((long) field << 3 | 2); raw(b.length); o.write(b, 0, b.length); return this; }
    public Out text(int field, String s) { return bytes(field, s.getBytes(StandardCharsets.UTF_8)); }
    public Out raw(byte[] b) { o.write(b, 0, b.length); return this; }
    public byte[] done() { return o.toByteArray(); }
  }
}
