package java.nio.charset;

import java.nio.*;

public final class CharsetEncoder {
  private final Charset c;
  private boolean malformed = true, unmappable = true; // whether these are reported
  CharsetEncoder(Charset c) { this.c = c; }
  public Charset charset() { return c; }
  public CharsetEncoder onMalformedInput(CodingErrorAction a) { malformed = a == CodingErrorAction.REPORT; return this; }
  public CharsetEncoder onUnmappableCharacter(CodingErrorAction a) { unmappable = a == CodingErrorAction.REPORT; return this; }
  public ByteBuffer encode(CharBuffer b) throws CharacterCodingException {
    String s = b.toString();
    for (int i = 0; i < s.length(); i++) {
      char ch = s.charAt(i);
      if (Character.isHighSurrogate(ch) && i + 1 < s.length() && Character.isLowSurrogate(s.charAt(i + 1))) { if (c.last() < 0xffff && unmappable) throw new UnmappableCharacterException(2); i++; }
      else if (Character.isSurrogate(ch)) { if (malformed) throw new MalformedInputException(1); }
      else if (ch > c.last() && unmappable) throw new UnmappableCharacterException(1);
    }
    return ByteBuffer.wrap(s.getBytes(c));
  }
  public boolean canEncode(CharSequence s) { try { new CharsetEncoder(c).encode(CharBuffer.wrap(s)); return true; } catch (CharacterCodingException e) { return false; } }
  public boolean canEncode(char ch) { return !Character.isSurrogate(ch) && ch <= c.last(); }
}
