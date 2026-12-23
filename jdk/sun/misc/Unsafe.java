package sun.misc;

/** Memory outside of the heap: an address counts bytes, and only whole 64-bit words are used. */
public final class Unsafe {
  private static final Unsafe theUnsafe = new Unsafe();
  public static Unsafe getUnsafe() { return theUnsafe; }
  public int addressSize() { return 8; }
  @Fx("vm spin") private static native long allocate(long words);
  @Fx("vm spin") private static native void free(long word);
  public long allocateMemory(long bytes) { long a = allocate(bytes + 7 >>> 3); if (a == 0) throw new OutOfMemoryError("Unable to allocate " + bytes + " bytes"); return a << 3; }
  public void freeMemory(long a) { free(a >>> 3); }
  @Fx("vm spin") private static native long load(long word);
  @Fx("vm spin") private static native void store(long word, long v);
  @Fx("vm spin") private static native boolean cas(long word, long a, long b);
  public long getAddress(long a) { return load(a >>> 3); }
  public void putAddress(long a, long v) { store(a >>> 3, v); }
  public long getLong(long a) { return load(a >>> 3); }
  public void putLong(long a, long v) { store(a >>> 3, v); }
  public boolean compareAndSwapLong(Object o, long a, long x, long y) { return cas(a >>> 3, x, y); }
  public void setMemory(long a, long n, byte v) { long w = (v & 0xffL) * 0x0101010101010101L; for (long i = 0; i < n >>> 3; i++) store((a >>> 3) + i, w); }
  public void copyMemory(long a, long b, long n) { if (a >= b) for (long i = 0; i < n >>> 3; i++) store((b >>> 3) + i, load((a >>> 3) + i)); else for (long i = (n >>> 3) - 1; i >= 0; i--) store((b >>> 3) + i, load((a >>> 3) + i)); }
}
