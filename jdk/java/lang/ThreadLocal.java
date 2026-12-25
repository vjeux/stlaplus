package java.lang;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;

public class ThreadLocal<T> {
  public ThreadLocal() {}
  protected T initialValue() { return null; }
  public static <S> ThreadLocal<S> withInitial(Supplier<? extends S> supplier) { return new ThreadLocal<S>() { protected S initialValue() { return supplier.get(); } }; }
  @SuppressWarnings("unchecked") public T get() {
    Map<ThreadLocal<?>, Object> m = Thread.currentThread().locals;
    if (m != null && m.containsKey(this)) return (T) m.get(this);
    T v = initialValue();
    set(v);
    return v;
  }
  public void set(T value) { Thread t = Thread.currentThread(); if (t.locals == null) t.locals = new HashMap<>(); t.locals.put(this, value); }
  public void remove() { Map<ThreadLocal<?>, Object> m = Thread.currentThread().locals; if (m != null) m.remove(this); }
}
