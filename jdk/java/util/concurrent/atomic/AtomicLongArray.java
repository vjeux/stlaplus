package java.util.concurrent.atomic;

import java.io.Raw;
import java.util.Arrays;
import java.util.function.*;

public class AtomicLongArray implements java.io.Serializable {
  private final long[] array;
  public AtomicLongArray(int n) { array = new long[n]; }
  public AtomicLongArray(long[] a) { array = a.clone(); }
  /** The word of an element. */
  private int at(int i) { if (i < 0 || i >= array.length) throw new ArrayIndexOutOfBoundsException("Index " + i + " out of bounds for length " + array.length); return 2 + 2 * i; }
  public final int length() { return array.length; }
  public final long get(int i) { return Raw.getLongV(array, at(i)); }
  public final void set(int i, long v) { Raw.putLongV(array, at(i), v); }
  public final void lazySet(int i, long v) { set(i, v); }
  public final boolean compareAndSet(int i, long a, long b) { return Raw.casLong(array, at(i), a, b); }
  public final long getAndAdd(int i, long d) { while (true) { long o = get(i); if (compareAndSet(i, o, o + d)) return o; } }
  public final long addAndGet(int i, long d) { return getAndAdd(i, d) + d; }
  public final long getAndSet(int i, long v) { while (true) { long o = get(i); if (compareAndSet(i, o, v)) return o; } }
  public final long getAndIncrement(int i) { return getAndAdd(i, 1); }
  public final long getAndDecrement(int i) { return getAndAdd(i, -1); }
  public final long incrementAndGet(int i) { return getAndAdd(i, 1) + 1; }
  public final long decrementAndGet(int i) { return getAndAdd(i, -1) - 1; }
  public final long getAndUpdate(int i, LongUnaryOperator updateFunction) { while (true) { long o = get(i); if (compareAndSet(i, o, updateFunction.applyAsLong(o))) return o; } }
  public final long updateAndGet(int i, LongUnaryOperator updateFunction) { while (true) { long o = get(i), n = updateFunction.applyAsLong(o); if (compareAndSet(i, o, n)) return n; } }
  public final long getAndAccumulate(int i, long x, LongBinaryOperator accumulatorFunction) { while (true) { long o = get(i); if (compareAndSet(i, o, accumulatorFunction.applyAsLong(o, x))) return o; } }
  public final long accumulateAndGet(int i, long x, LongBinaryOperator accumulatorFunction) { while (true) { long o = get(i), n = accumulatorFunction.applyAsLong(o, x); if (compareAndSet(i, o, n)) return n; } }
  @Override public String toString() { StringBuilder b = new StringBuilder("["); for (int i = 0; i < array.length; i++) b.append(i > 0 ? ", " : "").append(get(i)); return b.append(']').toString(); }
}
