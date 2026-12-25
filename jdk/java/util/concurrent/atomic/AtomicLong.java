package java.util.concurrent.atomic;

import java.util.function.*;

public class AtomicLong extends Number {
  private volatile long value; // the runtime expects it to be the first field
  public AtomicLong() {}
  public AtomicLong(long v) { value = v; }
  @Fx("vm spin") public final native boolean compareAndSet(long a, long b);
  @Fx("vm spin") public final native long getAndAdd(long d);
  @Fx("vm spin") public final native long getAndSet(long v);
  public final boolean weakCompareAndSet(long a, long b) { return compareAndSet(a, b); }
  public final long get() { return value; }
  public final void set(long v) { value = v; }
  public final void lazySet(long v) { value = v; }
  public final long addAndGet(long d) { return getAndAdd(d) + d; }
  public final long getAndIncrement() { return getAndAdd(1); }
  public final long getAndDecrement() { return getAndAdd(-1); }
  public final long incrementAndGet() { return getAndAdd(1) + 1; }
  public final long decrementAndGet() { return getAndAdd(-1) - 1; }
  public final long updateAndGet(LongUnaryOperator updateFunction) { while (true) { long a = value, b = updateFunction.applyAsLong(a); if (compareAndSet(a, b)) return b; } }
  public final long getAndUpdate(LongUnaryOperator updateFunction) { while (true) { long a = value; if (compareAndSet(a, updateFunction.applyAsLong(a))) return a; } }
  public final long accumulateAndGet(long x, LongBinaryOperator accumulatorFunction) { while (true) { long a = value, b = accumulatorFunction.applyAsLong(a, x); if (compareAndSet(a, b)) return b; } }
  public final long getAndAccumulate(long x, LongBinaryOperator accumulatorFunction) { while (true) { long a = value; if (compareAndSet(a, accumulatorFunction.applyAsLong(a, x))) return a; } }
  public int intValue() { return (int) value; }
  public long longValue() { return value; }
  public float floatValue() { return value; }
  public double doubleValue() { return value; }
  public String toString() { return Long.toString(value); }
}
