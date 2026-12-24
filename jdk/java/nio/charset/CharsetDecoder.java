package java.nio.charset;

import java.nio.*;

public final class CharsetDecoder {
  private final Charset c;
  private int bad = Charset.REPORT;
  CharsetDecoder(Charset c) { this.c = c; }
  public Charset charset() { return c; }
  /** What it does with a broken part, as `Charset.decode` wants it. */
  public int malformed() { return bad; }
  public CharsetDecoder onMalformedInput(CodingErrorAction a) { if (a == null) throw new IllegalArgumentException("Null action"); bad = a.kind; return this; }
  /** Each byte that a character set of ours can't read counts as broken. */
  public CharsetDecoder onUnmappableCharacter(CodingErrorAction a) { if (a == null) throw new IllegalArgumentException("Null action"); return this; }
  public CharBuffer decode(ByteBuffer b) throws CharacterCodingException {
    byte[] in = new byte[b.remaining()];
    b.get(in);
    char[] v = new char[c.chars(in.length)];
    int[] at = {0, 0, 0};
    int n = c.decode(in, in.length, v, v.length, at, true, bad);
    if (n > 0) throw new MalformedInputException(n);
    return CharBuffer.wrap(v, 0, at[1]);
  }
}
