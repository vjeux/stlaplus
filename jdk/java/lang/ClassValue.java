package java.lang;

import java.util.IdentityHashMap;
import java.util.Map;

/** One value for each class, worked out when somebody asks for it. */
public abstract class ClassValue<T> {
  private final Map<Class<?>, Object[]> map = new IdentityHashMap<>();
  protected ClassValue() { }
  protected abstract T computeValue(Class<?> type);
  @SuppressWarnings("unchecked") public T get(Class<?> type) {
    synchronized (map) { Object[] v = map.get(type); if (v != null) return (T) v[0]; }
    T r = computeValue(type);
    synchronized (map) { Object[] v = map.get(type); if (v == null) map.put(type, v = new Object[] {r}); return (T) v[0]; }
  }
  public void remove(Class<?> type) { synchronized (map) { map.remove(type); } }
}
