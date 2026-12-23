package java.nio;

public final class CharBuffer extends Buffer implements CharSequence, Readable {
  private final char[] b;
  private CharBuffer(char[] b, int pos, int limit) { super(b.length, pos, limit); this.b = b; }
  public CharBuffer(String s) { this(s.toCharArray(), 0, s.length()); }
  public static CharBuffer allocate(int n) { return new CharBuffer(new char[n], 0, n); }
  public static CharBuffer wrap(CharSequence s) { return new CharBuffer(s.toString()); }
  public static CharBuffer wrap(char[] c) { return new CharBuffer(c, 0, c.length); }
  public static CharBuffer wrap(char[] c, int off, int n) { java.util.Objects.checkFromIndexSize(off, n, c.length); return new CharBuffer(c, off, off + n); }
  public boolean hasArray() { return true; }
  public char[] array() { return b; }
  public int arrayOffset() { return 0; }
  @Override public CharBuffer flip() { super.flip(); return this; }
  @Override public CharBuffer rewind() { super.rewind(); return this; }
  @Override public CharBuffer clear() { super.clear(); return this; }
  @Override public CharBuffer position(int p) { super.position(p); return this; }
  public char get() { if (pos >= limit) throw new BufferUnderflowException(); return b[pos++]; }
  public CharBuffer get(char[] to, int off, int n) { if (n > remaining()) throw new BufferUnderflowException(); System.arraycopy(b, pos, to, off, n); pos += n; return this; }
  public CharBuffer put(char c) { if (pos >= limit) throw new BufferOverflowException(); b[pos++] = c; return this; }
  public CharBuffer put(char[] from, int off, int n) { if (n > remaining()) throw new BufferOverflowException(); System.arraycopy(from, off, b, pos, n); pos += n; return this; }
  public int read(CharBuffer to) { if (!hasRemaining()) return -1; int n = Math.min(remaining(), to.remaining()); to.put(b, pos, n); pos += n; return n; }
  public int length() { return remaining(); }
  public char charAt(int i) { if (i < 0 || i >= remaining()) throw new IndexOutOfBoundsException(); return b[pos + i]; }
  public CharSequence subSequence(int from, int to) { return new CharBuffer(b, pos + from, pos + to); }
  public String toString() { return new String(b, pos, remaining()); }
}
