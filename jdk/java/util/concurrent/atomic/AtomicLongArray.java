package java.util.concurrent.atomic;

public class AtomicLongArray implements java.io.Serializable {
  private final AtomicLong[] a;
  public AtomicLongArray(int n) { a = new AtomicLong[n]; for (int i = 0; i < n; i++) a[i] = new AtomicLong(); }
  public AtomicLongArray(long[] v) { this(v.length); for (int i = 0; i < v.length; i++) a[i].set(v[i]); }
  public final int length() { return a.length; }
  public final long get(int i) { return a[i].get(); }
  public final void set(int i, long v) { a[i].set(v); }
  public final boolean compareAndSet(int i, long x, long y) { return a[i].compareAndSet(x, y); }
  public final long addAndGet(int i, long d) { return a[i].addAndGet(d); }
  public final long getAndAdd(int i, long d) { return a[i].getAndAdd(d); }
  public final long incrementAndGet(int i) { return a[i].incrementAndGet(); }
  public final long getAndIncrement(int i) { return a[i].getAndIncrement(); }
  public final long decrementAndGet(int i) { return a[i].decrementAndGet(); }
  public String toString() { StringBuilder b = new StringBuilder("["); for (int i = 0; i < a.length; i++) b.append(i > 0 ? ", " : "").append(a[i]); return b.append(']').toString(); }
}
