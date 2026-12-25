package java.nio;

public final class CharBuffer extends Buffer implements CharSequence, Readable {
  private final char[] b;
  private final boolean fixed; // made from a text
  private CharBuffer(char[] b, int pos, int limit, boolean fixed) { super(b.length, pos, limit); this.b = b; this.fixed = fixed; }
  private void open() { if (fixed) throw new ReadOnlyBufferException(); }
  public static CharBuffer allocate(int n) { if (n < 0) throw new IllegalArgumentException("capacity < 0: (" + n + " < 0)"); return new CharBuffer(new char[n], 0, n, false); }
  public static CharBuffer wrap(CharSequence csq) { char[] c = csq.toString().toCharArray(); return new CharBuffer(c, 0, c.length, true); }
  public static CharBuffer wrap(char[] array) { return new CharBuffer(array, 0, array.length, false); }
  public static CharBuffer wrap(char[] array, int off, int n) { if (off < 0 || n < 0 || n > array.length - off) throw new IndexOutOfBoundsException(); return new CharBuffer(array, off, off + n, false); }
  public boolean hasArray() { return !fixed; }
  public char[] array() { if (fixed) throw new UnsupportedOperationException(); return b; }
  public int arrayOffset() { if (fixed) throw new UnsupportedOperationException(); return 0; }
  @Override public CharBuffer flip() { super.flip(); return this; }
  @Override public CharBuffer rewind() { super.rewind(); return this; }
  @Override public CharBuffer clear() { super.clear(); return this; }
  @Override public CharBuffer position(int p) { super.position(p); return this; }
  public char get() { if (pos >= limit) throw new BufferUnderflowException(); return b[pos++]; }
  public char get(int i) { return b[java.util.Objects.checkIndex(i, limit)]; }
  public CharBuffer compact() { open(); int n = remaining(); System.arraycopy(b, pos, b, 0, n); pos = n; limit = b.length; return this; }
  @Override public CharBuffer limit(int n) { super.limit(n); return this; }
  public CharBuffer get(char[] dst, int off, int n) { if (n > remaining()) throw new BufferUnderflowException(); System.arraycopy(b, pos, dst, off, n); pos += n; return this; }
  public CharBuffer put(char c) { open(); if (pos >= limit) throw new BufferOverflowException(); b[pos++] = c; return this; }
  public CharBuffer put(char[] src, int off, int n) { open(); if (n > remaining()) throw new BufferOverflowException(); System.arraycopy(src, off, b, pos, n); pos += n; return this; }
  public int read(CharBuffer target) { if (!hasRemaining()) return -1; int n = Math.min(remaining(), target.remaining()); target.put(b, pos, n); pos += n; return n; }
  public int length() { return remaining(); }
  public char charAt(int i) { if (i < 0 || i >= remaining()) throw new IndexOutOfBoundsException(); return b[pos + i]; }
  public CharSequence subSequence(int from, int to) { if (from < 0 || to < from || to > remaining()) throw new IndexOutOfBoundsException(); return new CharBuffer(b, pos + from, pos + to, fixed); }
  public String toString() { return new String(b, pos, remaining()); }
}
