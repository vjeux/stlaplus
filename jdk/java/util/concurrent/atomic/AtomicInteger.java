package java.util.concurrent.atomic;

import java.util.function.*;

public class AtomicInteger extends Number {
  private volatile int value; // the runtime expects it to be the first field
  public AtomicInteger() {}
  public AtomicInteger(int v) { value = v; }
  @Fx("vm spin") public final native boolean compareAndSet(int a, int b);
  @Fx("vm spin") public final native int getAndAdd(int d);
  @Fx("vm spin") public final native int getAndSet(int v);
  public final boolean weakCompareAndSet(int a, int b) { return compareAndSet(a, b); }
  public final int get() { return value; }
  public final void set(int v) { value = v; }
  public final void lazySet(int v) { value = v; }
  public final int addAndGet(int d) { return getAndAdd(d) + d; }
  public final int getAndIncrement() { return getAndAdd(1); }
  public final int getAndDecrement() { return getAndAdd(-1); }
  public final int incrementAndGet() { return getAndAdd(1) + 1; }
  public final int decrementAndGet() { return getAndAdd(-1) - 1; }
  public final int updateAndGet(IntUnaryOperator updateFunction) { while (true) { int a = value, b = updateFunction.applyAsInt(a); if (compareAndSet(a, b)) return b; } }
  public final int getAndUpdate(IntUnaryOperator updateFunction) { while (true) { int a = value; if (compareAndSet(a, updateFunction.applyAsInt(a))) return a; } }
  public final int accumulateAndGet(int x, IntBinaryOperator accumulatorFunction) { while (true) { int a = value, b = accumulatorFunction.applyAsInt(a, x); if (compareAndSet(a, b)) return b; } }
  public int intValue() { return value; }
  public long longValue() { return value; }
  public float floatValue() { return value; }
  public double doubleValue() { return value; }
  public String toString() { return Integer.toString(value); }
}
