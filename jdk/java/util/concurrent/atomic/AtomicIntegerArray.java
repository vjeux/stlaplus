package java.util.concurrent.atomic;

public class AtomicIntegerArray implements java.io.Serializable {
  private final AtomicInteger[] a;
  public AtomicIntegerArray(int n) { a = new AtomicInteger[n]; for (int i = 0; i < n; i++) a[i] = new AtomicInteger(); }
  public AtomicIntegerArray(int[] v) { this(v.length); for (int i = 0; i < v.length; i++) a[i].set(v[i]); }
  public final int length() { return a.length; }
  public final int get(int i) { return a[i].get(); }
  public final void set(int i, int v) { a[i].set(v); }
  public final boolean compareAndSet(int i, int x, int y) { return a[i].compareAndSet(x, y); }
  public final int addAndGet(int i, int d) { return a[i].addAndGet(d); }
  public final int getAndAdd(int i, int d) { return a[i].getAndAdd(d); }
  public final int incrementAndGet(int i) { return a[i].incrementAndGet(); }
  public final int getAndIncrement(int i) { return a[i].getAndIncrement(); }
  public final int decrementAndGet(int i) { return a[i].decrementAndGet(); }
  public String toString() { StringBuilder b = new StringBuilder("["); for (int i = 0; i < a.length; i++) b.append(i > 0 ? ", " : "").append(a[i]); return b.append(']').toString(); }
}
