package java.nio;

public final class ByteBuffer extends Buffer {
  private final byte[] b;
  private ByteBuffer(byte[] b, int pos, int limit) { super(b.length, pos, limit); this.b = b; }
  public static ByteBuffer allocate(int n) { if (n < 0) throw new IllegalArgumentException("capacity < 0: (" + n + " < 0)"); return new ByteBuffer(new byte[n], 0, n); }
  public static ByteBuffer wrap(byte[] array) { return new ByteBuffer(array, 0, array.length); }
  public static ByteBuffer wrap(byte[] array, int off, int n) { if (off < 0 || n < 0 || n > array.length - off) throw new IndexOutOfBoundsException(); return new ByteBuffer(array, off, off + n); }
  public boolean hasArray() { return true; }
  public byte[] array() { return b; }
  public int arrayOffset() { return 0; }
  public byte get() { if (pos >= limit) throw new BufferUnderflowException(); return b[pos++]; }
  public byte get(int i) { return b[java.util.Objects.checkIndex(i, limit)]; }
  public ByteBuffer get(byte[] dst) { return get(dst, 0, dst.length); }
  public ByteBuffer get(byte[] dst, int off, int n) { if (n > remaining()) throw new BufferUnderflowException(); System.arraycopy(b, pos, dst, off, n); pos += n; return this; }
  public ByteBuffer put(byte v) { if (pos >= limit) throw new BufferOverflowException(); b[pos++] = v; return this; }
  public ByteBuffer put(byte[] src) { if (src.length > remaining()) throw new BufferOverflowException(); System.arraycopy(src, 0, b, pos, src.length); pos += src.length; return this; }
  public ByteBuffer put(byte[] src, int off, int n) { if (n > remaining()) throw new BufferOverflowException(); System.arraycopy(src, off, b, pos, n); pos += n; return this; }
  public ByteBuffer compact() { int n = remaining(); System.arraycopy(b, pos, b, 0, n); pos = n; limit = b.length; return this; }
  @Override public ByteBuffer limit(int n) { super.limit(n); return this; }
  public int getInt() { return (get() & 255) << 24 | (get() & 255) << 16 | (get() & 255) << 8 | get() & 255; }
  public long getLong() { return (long) getInt() << 32 | getInt() & 0xffffffffL; }
  public ByteBuffer putInt(int v) { if (remaining() < 4) throw new BufferOverflowException(); return put((byte) (v >> 24)).put((byte) (v >> 16)).put((byte) (v >> 8)).put((byte) v); }
  public ByteBuffer putLong(long v) { if (remaining() < 8) throw new BufferOverflowException(); return putInt((int) (v >> 32)).putInt((int) v); }
  @Override public String toString() { return "java.nio.HeapByteBuffer[pos=" + pos + " lim=" + limit + " cap=" + b.length + "]"; }
  @Override public ByteBuffer flip() { super.flip(); return this; }
  @Override public ByteBuffer rewind() { super.rewind(); return this; }
  @Override public ByteBuffer clear() { super.clear(); return this; }
  @Override public ByteBuffer position(int p) { super.position(p); return this; }
}
