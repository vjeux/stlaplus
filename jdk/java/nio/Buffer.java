package java.nio;

public abstract class Buffer {
  /** Where the next element is, and where the last one ends. */
  int pos, limit;
  private final int size;
  Buffer(int size, int pos, int limit) { this.size = size; this.pos = pos; this.limit = limit; }
  public final int position() { return pos; }
  public final int limit() { return limit; }
  public final int capacity() { return size; }
  public final int remaining() { return Math.max(limit - pos, 0); }
  public final boolean hasRemaining() { return pos < limit; }
  public Buffer position(int p) { if (p < 0 || p > limit) throw new IllegalArgumentException("newPosition " + (p < 0 ? "< 0" : "> limit") + ": (" + p + (p < 0 ? " < 0)" : " > " + limit + ")")); pos = p; return this; }
  public Buffer limit(int n) { if (n < 0 || n > size) throw new IllegalArgumentException("newLimit " + (n < 0 ? "< 0" : "> capacity") + ": (" + n + (n < 0 ? " < 0)" : " > " + size + ")")); limit = n; if (pos > n) pos = n; return this; }
  public Buffer flip() { limit = pos; pos = 0; return this; }
  public Buffer rewind() { pos = 0; return this; }
  public Buffer clear() { limit = size; pos = 0; return this; }
  public abstract boolean hasArray();
  public abstract Object array();
  public abstract int arrayOffset();
}
