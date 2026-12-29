package java.util.concurrent.atomic;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.function.BinaryOperator;
import java.util.function.UnaryOperator;

/** One field with an object, in all objects of a class. */
public abstract class AtomicReferenceFieldUpdater<T, V> {
  protected AtomicReferenceFieldUpdater() { }
  public static <U, W> AtomicReferenceFieldUpdater<U, W> newUpdater(Class<U> c, Class<W> type, String name) { return new Named<>(field(c, type, name)); }
  static Field field(Class<?> c, Class<?> type, String name) {
    Field f; try { f = c.getDeclaredField(name); } catch (Exception e) { throw new RuntimeException(e); }
    if (f.getType() != type) throw new ClassCastException(); if (type.isPrimitive() != (type == int.class || type == long.class)) throw new IllegalArgumentException("Must be reference type"); if (!Modifier.isVolatile(f.getModifiers())) throw new IllegalArgumentException("Must be volatile type"); f.setAccessible(true); return f;
  }
  public abstract boolean compareAndSet(T o, V expected, V v);
  public abstract boolean weakCompareAndSet(T o, V expected, V v);
  public abstract void set(T o, V v);
  public abstract void lazySet(T o, V v);
  public abstract V get(T o);
  public V getAndSet(T o, V v) { V p; do p = get(o); while (!compareAndSet(o, p, v)); return p; }
  public final V getAndUpdate(T o, UnaryOperator<V> f) { V p, n; do { p = get(o); n = f.apply(p); } while (!compareAndSet(o, p, n)); return p; }
  public final V updateAndGet(T o, UnaryOperator<V> f) { V p, n; do { p = get(o); n = f.apply(p); } while (!compareAndSet(o, p, n)); return n; }
  public final V getAndAccumulate(T o, V x, BinaryOperator<V> f) { V p, n; do { p = get(o); n = f.apply(p, x); } while (!compareAndSet(o, p, n)); return p; }
  public final V accumulateAndGet(T o, V x, BinaryOperator<V> f) { V p, n; do { p = get(o); n = f.apply(p, x); } while (!compareAndSet(o, p, n)); return n; }

  /** All changes through it wait for each other. */
  private static final class Named<T, V> extends AtomicReferenceFieldUpdater<T, V> {
    private final Field f;
    Named(Field f) { this.f = f; }
    private Object read(T o) { try { return f.get(o); } catch (IllegalAccessException e) { throw new RuntimeException(e); } }
    @Override public synchronized boolean compareAndSet(T o, V expected, V v) { if (read(o) != expected) return false; set(o, v); return true; }
    @Override public boolean weakCompareAndSet(T o, V expected, V v) { return compareAndSet(o, expected, v); }
    @Override public synchronized void set(T o, V v) { try { f.set(o, v); } catch (IllegalAccessException e) { throw new RuntimeException(e); } }
    @Override public void lazySet(T o, V v) { set(o, v); }
    @SuppressWarnings("unchecked") @Override public V get(T o) { return (V) read(o); }
  }
}
