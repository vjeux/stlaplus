package java.util.concurrent.atomic;

import java.util.function.*;

public class AtomicReference<V> implements java.io.Serializable {
  private volatile V value; // the runtime expects it to be the first field
  public AtomicReference() {}
  public AtomicReference(V v) { value = v; }
  @Fx("vm spin") private native boolean cas(Object a, Object b);
  public final V get() { return value; }
  public final void set(V v) { value = v; }
  public final void lazySet(V v) { value = v; }
  public final boolean compareAndSet(V a, V b) { return cas(a, b); }
  public final V getAndSet(V v) { while (true) { V a = value; if (cas(a, v)) return a; } }
  public final V updateAndGet(UnaryOperator<V> f) { while (true) { V a = value, b = f.apply(a); if (cas(a, b)) return b; } }
  public final V getAndUpdate(UnaryOperator<V> f) { while (true) { V a = value; if (cas(a, f.apply(a))) return a; } }
  public final V accumulateAndGet(V x, BinaryOperator<V> f) { while (true) { V a = value, b = f.apply(a, x); if (cas(a, b)) return b; } }
  public String toString() { return String.valueOf(value); }
}
