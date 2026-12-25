package java.util.concurrent.atomic;

import java.io.Raw;
import java.util.Arrays;
import java.util.function.*;

public class AtomicReferenceArray<E> implements java.io.Serializable {
  private Object[] array;
  public AtomicReferenceArray(int n) { array = new Object[n]; }
  public AtomicReferenceArray(E[] a) { array = Arrays.copyOf(a, a.length, Object[].class); }
  /** The word of an element. */
  private int at(int i) { if (i < 0 || i >= array.length) throw new ArrayIndexOutOfBoundsException("Index " + i + " out of bounds for length " + array.length); return 3 + i; }
  public final int length() { return array.length; }
  @SuppressWarnings("unchecked") public final E get(int i) { return (E) Raw.getObjectV(array, at(i)); }
  public final void set(int i, E newValue) { Raw.putObjectV(array, at(i), newValue); }
  public final void lazySet(int i, E newValue) { set(i, newValue); }
  public final boolean compareAndSet(int i, E expectedValue, E newValue) { return Raw.casObject(array, at(i), expectedValue, newValue); }
  public final E getAndSet(int i, E newValue) { while (true) { E o = get(i); if (compareAndSet(i, o, newValue)) return o; } }
  public final E getAndUpdate(int i, UnaryOperator<E> updateFunction) { while (true) { E o = get(i); if (compareAndSet(i, o, updateFunction.apply(o))) return o; } }
  public final E updateAndGet(int i, UnaryOperator<E> updateFunction) { while (true) { E o = get(i), n = updateFunction.apply(o); if (compareAndSet(i, o, n)) return n; } }
  public final E getAndAccumulate(int i, E x, BinaryOperator<E> accumulatorFunction) { while (true) { E o = get(i); if (compareAndSet(i, o, accumulatorFunction.apply(o, x))) return o; } }
  public final E accumulateAndGet(int i, E x, BinaryOperator<E> accumulatorFunction) { while (true) { E o = get(i), n = accumulatorFunction.apply(o, x); if (compareAndSet(i, o, n)) return n; } }
  @Override public String toString() { StringBuilder b = new StringBuilder("["); for (int i = 0; i < array.length; i++) b.append(i > 0 ? ", " : "").append(get(i)); return b.append(']').toString(); }
  private void readObject(java.io.ObjectInputStream s) throws java.io.IOException, ClassNotFoundException { Object[] a = (Object[]) s.readFields().get("array", (Object) null); array = Arrays.copyOf(a, a.length, Object[].class); }
}
