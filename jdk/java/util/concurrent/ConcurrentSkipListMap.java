package java.util.concurrent;

import java.util.*;
import java.util.function.*;

/** A sorted map under one lock; iterators walk over a copy. */
public class ConcurrentSkipListMap<K, V> extends TreeMap<K, V> implements ConcurrentNavigableMap<K, V> {
  public ConcurrentSkipListMap() {}
  public ConcurrentSkipListMap(Comparator<? super K> c) { super(c); }
  public ConcurrentSkipListMap(Map<? extends K, ? extends V> m) { putAll(m); }
  public synchronized int size() { return super.size(); }
  public synchronized V get(Object k) { return super.get(k); }
  public synchronized boolean containsKey(Object k) { return super.containsKey(k); }
  public synchronized V put(K k, V v) { return super.put(k, Objects.requireNonNull(v)); }
  public synchronized V remove(Object k) { return super.remove(k); }
  public synchronized void clear() { super.clear(); }
  public synchronized V putIfAbsent(K k, V v) { Objects.requireNonNull(v); V o = super.get(k); if (o == null) super.put(k, v); return o; }
  public synchronized V computeIfAbsent(K k, Function<? super K, ? extends V> f) { if (k == null || f == null) throw new NullPointerException(); V o = super.get(k); if (o == null && (o = f.apply(k)) != null) super.put(k, o); return o; }
  public synchronized V merge(K k, V v, BiFunction<? super V, ? super V, ? extends V> f) { if (k == null || v == null || f == null) throw new NullPointerException(); V o = super.get(k), r = o == null ? v : f.apply(o, v); if (r == null) super.remove(k); else super.put(k, r); return r; }
  private synchronized TreeMap<K, V> copy() { TreeMap<K, V> m = new TreeMap<>(comparator()); for (Map.Entry<K, V> e : super.entrySet()) m.put(e.getKey(), e.getValue()); return m; }
  public Set<Map.Entry<K, V>> entrySet() { return copy().entrySet(); }
  public synchronized K firstKey() { return super.firstKey(); }
  public synchronized K lastKey() { return super.lastKey(); }
  public synchronized Map.Entry<K, V> pollFirstEntry() { return super.pollFirstEntry(); }
  public synchronized Map.Entry<K, V> pollLastEntry() { return super.pollLastEntry(); }
}
