package java.util;

/** Keeps its keys: the collector has no weak references. */
public class WeakHashMap<K, V> extends HashMap<K, V> {
  public WeakHashMap() {}
  public WeakHashMap(int n) { super(n); }
  public WeakHashMap(int n, float f) { super(n, f); }
  public WeakHashMap(Map<? extends K, ? extends V> m) { super(m); }
}
