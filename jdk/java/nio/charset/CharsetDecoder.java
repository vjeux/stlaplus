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
  public CharsetDecoder onMalformedInput(CodingErrorAction newAction) { if (newAction == null) throw new IllegalArgumentException("Null action"); bad = newAction.kind; return this; }
  public CharsetDecoder onUnmappableCharacter(CodingErrorAction newAction) { if (newAction == null) throw new IllegalArgumentException("Null action"); none = newAction.kind; return this; }
  /** How many characters a byte gives at most and mostly. */
  public float maxCharsPerByte() { return 1; }
  public float averageCharsPerByte() { return c.utf8() || c.most() < 2 ? 1 : c.most() == 4 && !c.utf8() ? 0.25f : 0.5f; }
  // What the bytes before mean for the next ones: see Charset.decode.
  private int state;
  public CharsetDecoder reset() { state = 0; return this; }
  public java.nio.charset.CoderResult flush(CharBuffer out) { return CoderResult.UNDERFLOW; }
  /** Decodes what is there; bytes that begin a character stay in `in`, unless this is the end. */
  public CoderResult decode(ByteBuffer in, CharBuffer out, boolean end) {
    byte[] b = in.array();
    int[] at = {in.position(), out.position(), state};
    int n = c.decode(b, in.limit(), out.array(), out.limit(), at, end, bad, none);
    in.position(at[0]);
    out.position(at[1]);
    state = at[2];
    return n == 0 ? CoderResult.UNDERFLOW : n < 0 ? CoderResult.OVERFLOW : n >= 16 ? CoderResult.unmappableForLength(n - 16) : CoderResult.malformedForLength(n);
  }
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
