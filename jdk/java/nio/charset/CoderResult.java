package java.nio.charset;

import java.nio.*;

/** How an encoder or a decoder came to its end. */
public class CoderResult {
  private final int kind, n; // 0 no more input, 1 no more room, 2 broken, 3 not in the character set
  private CoderResult(int kind, int n) { this.kind = kind; this.n = n; }
  public static final CoderResult UNDERFLOW = new CoderResult(0, 0), OVERFLOW = new CoderResult(1, 0);
  private static final java.util.Map<Integer, CoderResult> ALL = new java.util.HashMap<>();
  private static CoderResult of(int kind, int n) { if (n <= 0) throw new IllegalArgumentException("Non-positive length"); synchronized (ALL) { return ALL.computeIfAbsent(kind << 28 | n, k -> new CoderResult(kind, n)); } }
  public static CoderResult malformedForLength(int n) { return of(2, n); }
  public static CoderResult unmappableForLength(int n) { return of(3, n); }
  public boolean isUnderflow() { return kind == 0; }
  public boolean isOverflow() { return kind == 1; }
  public boolean isError() { return kind >= 2; }
  public boolean isMalformed() { return kind == 2; }
  public boolean isUnmappable() { return kind == 3; }
  public int length() { if (!isError()) throw new UnsupportedOperationException(); return n; }
  public void throwException() throws CharacterCodingException { switch (kind) { case 0: throw new BufferUnderflowException(); case 1: throw new BufferOverflowException(); case 2: throw new MalformedInputException(n); default: throw new UnmappableCharacterException(n); } }
  @Override public String toString() { String s = new String[] {"UNDERFLOW", "OVERFLOW", "MALFORMED", "UNMAPPABLE"}[kind]; return isError() ? s + "[" + n + "]" : s; }
}
