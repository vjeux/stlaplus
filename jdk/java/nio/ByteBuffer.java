package java.nio;

public final class ByteBuffer extends Buffer {
  private final byte[] b;
  private ByteBuffer(byte[] b, int pos, int limit) { super(b.length, pos, limit); this.b = b; }
  public static ByteBuffer allocate(int n) { if (n < 0) throw new IllegalArgumentException("capacity < 0: (" + n + " < 0)"); return new ByteBuffer(new byte[n], 0, n); }
  public static ByteBuffer wrap(byte[] b) { return new ByteBuffer(b, 0, b.length); }
  public static ByteBuffer wrap(byte[] b, int off, int n) { if (off < 0 || n < 0 || n > b.length - off) throw new IndexOutOfBoundsException(); return new ByteBuffer(b, off, off + n); }
  public boolean hasArray() { return true; }
  public byte[] array() { return b; }
  public int arrayOffset() { return 0; }
  public byte get() { if (pos >= limit) throw new BufferUnderflowException(); return b[pos++]; }
  public byte get(int i) { return b[java.util.Objects.checkIndex(i, limit)]; }
  public ByteBuffer get(byte[] to) { return get(to, 0, to.length); }
  public ByteBuffer get(byte[] to, int off, int n) { if (n > remaining()) throw new BufferUnderflowException(); System.arraycopy(b, pos, to, off, n); pos += n; return this; }
  public ByteBuffer put(byte v) { if (pos >= limit) throw new BufferOverflowException(); b[pos++] = v; return this; }
  public ByteBuffer put(byte[] v) { if (v.length > remaining()) throw new BufferOverflowException(); System.arraycopy(v, 0, b, pos, v.length); pos += v.length; return this; }
  public ByteBuffer put(byte[] v, int off, int n) { if (n > remaining()) throw new BufferOverflowException(); System.arraycopy(v, off, b, pos, n); pos += n; return this; }
  public ByteBuffer compact() { int n = remaining(); System.arraycopy(b, pos, b, 0, n); pos = n; limit = b.length; return this; }
  @Override public ByteBuffer limit(int n) { super.limit(n); return this; }
  public int getInt() { return (get() & 255) << 24 | (get() & 255) << 16 | (get() & 255) << 8 | get() & 255; }
  public long getLong() { return (long) getInt() << 32 | getInt() & 0xffffffffL; }
  public ByteBuffer putInt(int v) { if (remaining() < 4) throw new BufferOverflowException(); return put((byte) (v >> 24)).put((byte) (v >> 16)).put((byte) (v >> 8)).put((byte) v); }
  public ByteBuffer putLong(long v) { if (remaining() < 8) throw new BufferOverflowException(); return putInt((int) (v >> 32)).putInt((int) v); }
  @Override public ByteBuffer flip() { super.flip(); return this; }
  @Override public ByteBuffer rewind() { super.rewind(); return this; }
  @Override public ByteBuffer clear() { super.clear(); return this; }
  @Override public ByteBuffer position(int p) { super.position(p); return this; }
}
