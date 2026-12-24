package java.nio.charset;

import java.nio.*;

public final class CharsetEncoder {
  private final Charset c;
  private int bad = Charset.REPORT, none = Charset.REPORT;
  CharsetEncoder(Charset c) { this.c = c; }
  public Charset charset() { return c; }
  public int malformed() { return bad; }
  public int unmappable() { return none; }
  public CharsetEncoder onMalformedInput(CodingErrorAction a) { if (a == null) throw new IllegalArgumentException("Null action"); bad = a.kind; return this; }
  public CharsetEncoder onUnmappableCharacter(CodingErrorAction a) { if (a == null) throw new IllegalArgumentException("Null action"); none = a.kind; return this; }
  public ByteBuffer encode(CharBuffer b) throws CharacterCodingException {
    char[] v = new char[b.remaining()];
    b.get(v, 0, v.length);
    byte[] out = new byte[(int) Math.min((long) v.length * c.most() + 8, Integer.MAX_VALUE - 8)];
    int[] at = new int[3];
    c.encode(v, 0, v.length, out, at, true, bad, none);
    if (at[2] != 0) throw Charset.failure(at[2]);
    return ByteBuffer.wrap(out, 0, at[0]);
  }
  public boolean canEncode(CharSequence s) { try { new CharsetEncoder(c).encode(CharBuffer.wrap(s)); return true; } catch (CharacterCodingException e) { return false; } }
  public boolean canEncode(char ch) { return !Character.isSurrogate(ch) && c.has(ch); }
}
