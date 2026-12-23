package java.nio.charset;

import java.nio.*;

public final class CharsetDecoder {
  private final Charset c;
  private boolean report = true;
  CharsetDecoder(Charset c) { this.c = c; }
  public CharsetDecoder onMalformedInput(CodingErrorAction a) { report = a == CodingErrorAction.REPORT; return this; }
  public CharsetDecoder onUnmappableCharacter(CodingErrorAction a) { return this; }
  public CharBuffer decode(ByteBuffer b) throws CharacterCodingException {
    String s = new String(b.b, b.off, b.n, c);
    // Text that does not encode back to the same bytes had a broken sequence in it.
    if (report && !java.util.Arrays.equals(s.getBytes(c), java.util.Arrays.copyOfRange(b.b, b.off, b.off + b.n))) throw new MalformedInputException(1);
    return new CharBuffer(s);
  }
}
