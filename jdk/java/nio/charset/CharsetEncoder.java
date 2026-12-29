package java.nio.charset;

import java.nio.*;

public final class CharsetEncoder {
  private final Charset c;
  private int bad = Charset.REPORT, none = Charset.REPORT;
  CharsetEncoder(Charset c) { this.c = c; }
  public Charset charset() { return c; }
  public int malformed() { return bad; }
  public int unmappable() { return none; }
  public CharsetEncoder onMalformedInput(CodingErrorAction newAction) { if (newAction == null) throw new IllegalArgumentException("Null action"); bad = newAction.kind; return this; }
  public CharsetEncoder onUnmappableCharacter(CodingErrorAction newAction) { if (newAction == null) throw new IllegalArgumentException("Null action"); none = newAction.kind; return this; }
  public float maxBytesPerChar() { return c.utf8() ? 3 : c.most(); }
  public float averageBytesPerChar() { return c.utf8() ? 1.1f : c.most() < 2 ? 1 : c.most() == 4 ? 4 : 2; }
  /** What came before: whether there was something, and for a set with several states which one it is in. */
  private int state;
  public CharsetEncoder reset() { state = 0; return this; }
  /** What the end of the text needs, such as the way back to ASCII. */
  public CoderResult flush(ByteBuffer out) {
    byte[] b = new byte[out.remaining()];
    int[] at = {0, state, 0};
    c.encode(new char[0], 0, 0, b, at, true, bad, none);
    out.put(b, 0, at[0]);
    state = at[1];
    return c.unfinished(at) ? CoderResult.OVERFLOW : CoderResult.UNDERFLOW;
  }
  /** Encodes what is there; half of a pair stays in `in`, unless this is the end. */
  public CoderResult encode(CharBuffer in, ByteBuffer out, boolean end) {
    int from = in.position(), room = out.remaining();
    char[] v = new char[in.remaining()];
    in.get(v, 0, v.length);
    byte[] b = new byte[room];
    int[] at = {0, state, 0};
    int n = c.encode(v, 0, v.length, b, at, end, false, bad, none);
    state = at[1];
    in.position(from + n);
    out.put(b, 0, at[0]);
    if (at[2] != 0) return at[2] < 0 ? CoderResult.unmappableForLength(-at[2]) : CoderResult.malformedForLength(at[2]);
    return n == v.length || n == v.length - 1 && !end && Character.isHighSurrogate(v[n]) ? CoderResult.UNDERFLOW : CoderResult.OVERFLOW;
  }
  public ByteBuffer encode(CharBuffer in) throws CharacterCodingException {
    char[] v = new char[in.remaining()];
    in.get(v, 0, v.length);
    byte[] out = new byte[(int) Math.min((long) v.length * c.most() + 8, Integer.MAX_VALUE - 8)];
    int[] at = new int[3];
    c.encode(v, 0, v.length, out, at, true, bad, none);
    if (at[2] != 0) throw Charset.failure(at[2]);
    return ByteBuffer.wrap(out, 0, at[0]);
  }
  public boolean canEncode(CharSequence cs) { try { new CharsetEncoder(c).encode(CharBuffer.wrap(cs)); return true; } catch (CharacterCodingException e) { return false; } }
  public boolean canEncode(char ch) { return !Character.isSurrogate(ch) && c.has(ch); }
}
