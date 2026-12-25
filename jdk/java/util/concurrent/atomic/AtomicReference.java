package java.util.concurrent.atomic;

import java.util.function.*;

public class AtomicReference<V> implements java.io.Serializable {
  private volatile V value; // the runtime expects it to be the first field
  public AtomicReference() {}
  public AtomicReference(V initialValue) { value = initialValue; }
  @Fx("vm spin") private native boolean cas(Object a, Object b);
  public final V get() { return value; }
  public final void set(V newValue) { value = newValue; }
  public final void lazySet(V newValue) { value = newValue; }
  public final boolean compareAndSet(V expectedValue, V newValue) { return cas(expectedValue, newValue); }
  public final V getAndSet(V newValue) { while (true) { V a = value; if (cas(a, newValue)) return a; } }
  public final V updateAndGet(UnaryOperator<V> updateFunction) { while (true) { V a = value, b = updateFunction.apply(a); if (cas(a, b)) return b; } }
  public final V getAndUpdate(UnaryOperator<V> updateFunction) { while (true) { V a = value; if (cas(a, updateFunction.apply(a))) return a; } }
  public final V accumulateAndGet(V x, BinaryOperator<V> accumulatorFunction) { while (true) { V a = value, b = accumulatorFunction.apply(a, x); if (cas(a, b)) return b; } }
  public String toString() { return String.valueOf(value); }
}
