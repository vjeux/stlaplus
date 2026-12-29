package tojava;

import java.util.NoSuchElementException;

/** `java.lang.ScopedValue`, which Java 21 only has as a preview: a value for the time that one call takes, in one thread. */
public final class Scoped<T> {
  private final ThreadLocal<Object[]> now = new ThreadLocal<>();
  private Scoped() { }
  public static <T> Scoped<T> newInstance() { return new Scoped<>(); }
  public static <T> Carrier where(Scoped<T> k, T v) { return new Carrier(null, k, v); }
  @SuppressWarnings("unchecked") public T get() { Object[] v = now.get(); if (v == null) throw new NoSuchElementException(); return (T) v[0]; }
  public boolean isBound() { return now.get() != null; }
  @SuppressWarnings("unchecked") public T orElse(T d) { Object[] v = now.get(); return v == null ? d : (T) v[0]; }

  /** Values that a call is going to get. */
  public static final class Carrier {
    private final Carrier up;
    private final Scoped<?> key;
    private final Object value;
    private Carrier(Carrier u, Scoped<?> k, Object v) { up = u; key = k; value = v; }
    public <T> Carrier where(Scoped<T> k, T v) { return new Carrier(this, k, v); }
    public void run(Runnable r) {
      Object[] old = key.now.get(); key.now.set(new Object[] {value});
      try { if (up == null) r.run(); else up.run(r); } finally { if (old == null) key.now.remove(); else key.now.set(old); }
    }
  }
}
