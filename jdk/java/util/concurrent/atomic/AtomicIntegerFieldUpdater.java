package java.util.concurrent.atomic;

import java.lang.reflect.Field;
import java.util.function.IntBinaryOperator;
import java.util.function.IntUnaryOperator;

/** One field with an `int`, in all objects of a class. */
public abstract class AtomicIntegerFieldUpdater<T> {
  protected AtomicIntegerFieldUpdater() { }
  public static <U> AtomicIntegerFieldUpdater<U> newUpdater(Class<U> c, String name) { return new Named<>(AtomicReferenceFieldUpdater.field(c, int.class, name)); }
  public abstract boolean compareAndSet(T o, int expected, int v);
  public abstract boolean weakCompareAndSet(T o, int expected, int v);
  public abstract void set(T o, int v);
  public abstract void lazySet(T o, int v);
  public abstract int get(T o);
  public int getAndSet(T o, int v) { int p; do p = get(o); while (!compareAndSet(o, p, v)); return p; }
  public int getAndIncrement(T o) { return getAndAdd(o, 1); }
  public int getAndDecrement(T o) { return getAndAdd(o, -1); }
  public int getAndAdd(T o, int d) { int p; do p = get(o); while (!compareAndSet(o, p, p + d)); return p; }
  public int incrementAndGet(T o) { return getAndAdd(o, 1) + 1; }
  public int decrementAndGet(T o) { return getAndAdd(o, -1) - 1; }
  public int addAndGet(T o, int d) { return getAndAdd(o, d) + d; }
  public final int getAndUpdate(T o, IntUnaryOperator f) { int p; do p = get(o); while (!compareAndSet(o, p, f.applyAsInt(p))); return p; }
  public final int updateAndGet(T o, IntUnaryOperator f) { int p, n; do { p = get(o); n = f.applyAsInt(p); } while (!compareAndSet(o, p, n)); return n; }
  public final int getAndAccumulate(T o, int x, IntBinaryOperator f) { int p; do p = get(o); while (!compareAndSet(o, p, f.applyAsInt(p, x))); return p; }
  public final int accumulateAndGet(T o, int x, IntBinaryOperator f) { int p, n; do { p = get(o); n = f.applyAsInt(p, x); } while (!compareAndSet(o, p, n)); return n; }

  /** All changes through it wait for each other. */
  private static final class Named<T> extends AtomicIntegerFieldUpdater<T> {
    private final Field f;
    Named(Field f) { this.f = f; }
    @Override public synchronized boolean compareAndSet(T o, int expected, int v) { if (get(o) != expected) return false; set(o, v); return true; }
    @Override public boolean weakCompareAndSet(T o, int expected, int v) { return compareAndSet(o, expected, v); }
    @Override public synchronized void set(T o, int v) { try { f.setInt(o, v); } catch (IllegalAccessException e) { throw new RuntimeException(e); } }
    @Override public void lazySet(T o, int v) { set(o, v); }
    @Override public int get(T o) { try { return f.getInt(o); } catch (IllegalAccessException e) { throw new RuntimeException(e); } }
  }
}
