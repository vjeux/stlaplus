package java.util.concurrent.atomic;

import java.io.Raw;
import java.util.Arrays;
import java.util.function.*;

public class AtomicIntegerArray implements java.io.Serializable {
  private final int[] array;
  public AtomicIntegerArray(int n) { array = new int[n]; }
  public AtomicIntegerArray(int[] a) { array = a.clone(); }
  /** The word of an element. */
  private int at(int i) { if (i < 0 || i >= array.length) throw new ArrayIndexOutOfBoundsException("Index " + i + " out of bounds for length " + array.length); return 2 + i; }
  public final int length() { return array.length; }
  public final int get(int i) { return Raw.getIntV(array, at(i)); }
  public final void set(int i, int v) { Raw.putIntV(array, at(i), v); }
  public final void lazySet(int i, int v) { set(i, v); }
  public final boolean compareAndSet(int i, int a, int b) { return Raw.cas(array, at(i), a, b); }
  public final int getAndAdd(int i, int d) { while (true) { int o = get(i); if (compareAndSet(i, o, o + d)) return o; } }
  public final int addAndGet(int i, int d) { return getAndAdd(i, d) + d; }
  public final int getAndSet(int i, int v) { while (true) { int o = get(i); if (compareAndSet(i, o, v)) return o; } }
  public final int getAndIncrement(int i) { return getAndAdd(i, 1); }
  public final int getAndDecrement(int i) { return getAndAdd(i, -1); }
  public final int incrementAndGet(int i) { return getAndAdd(i, 1) + 1; }
  public final int decrementAndGet(int i) { return getAndAdd(i, -1) - 1; }
  public final int getAndUpdate(int i, IntUnaryOperator updateFunction) { while (true) { int o = get(i); if (compareAndSet(i, o, updateFunction.applyAsInt(o))) return o; } }
  public final int updateAndGet(int i, IntUnaryOperator updateFunction) { while (true) { int o = get(i), n = updateFunction.applyAsInt(o); if (compareAndSet(i, o, n)) return n; } }
  public final int getAndAccumulate(int i, int x, IntBinaryOperator accumulatorFunction) { while (true) { int o = get(i); if (compareAndSet(i, o, accumulatorFunction.applyAsInt(o, x))) return o; } }
  public final int accumulateAndGet(int i, int x, IntBinaryOperator accumulatorFunction) { while (true) { int o = get(i), n = accumulatorFunction.applyAsInt(o, x); if (compareAndSet(i, o, n)) return n; } }
  @Override public String toString() { StringBuilder b = new StringBuilder("["); for (int i = 0; i < array.length; i++) b.append(i > 0 ? ", " : "").append(get(i)); return b.append(']').toString(); }
}
