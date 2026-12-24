package java.nio.charset;

import java.nio.*;

public final class CharsetDecoder {
  private final Charset c;
  private int bad = Charset.REPORT, none = Charset.REPORT;
  CharsetDecoder(Charset c) { this.c = c; }
  public Charset charset() { return c; }
  /** What it does with a broken part and with bytes that stand for no character, as `Charset.decode` wants it. */
  public int malformed() { return bad; }
  public int unmappable() { return none; }
  public CharsetDecoder onMalformedInput(CodingErrorAction a) { if (a == null) throw new IllegalArgumentException("Null action"); bad = a.kind; return this; }
  public CharsetDecoder onUnmappableCharacter(CodingErrorAction a) { if (a == null) throw new IllegalArgumentException("Null action"); none = a.kind; return this; }
  public CharBuffer decode(ByteBuffer b) throws CharacterCodingException {
    byte[] in = new byte[b.remaining()];
    b.get(in);
    char[] v = new char[c.chars(in.length)];
    int[] at = {0, 0, 0};
    int n = c.decode(in, in.length, v, v.length, at, true, bad, none);
    if (n > 0) throw Charset.broken(n);
    return CharBuffer.wrap(v, 0, at[1]);
  }
}
