package java.util.concurrent;

import java.util.*;
import java.util.function.*;

/** A sorted map under one lock. Iterators see what is there when they come by, and never fail. */
public class ConcurrentSkipListMap<K, V> extends TreeMap<K, V> implements ConcurrentNavigableMap<K, V> {
  public ConcurrentSkipListMap() { super(null, true); }
  public ConcurrentSkipListMap(Comparator<? super K> c) { super(c, true); }
  public ConcurrentSkipListMap(Map<? extends K, ? extends V> m) { super(null, true); putAll(m); }
  public synchronized int size() { return super.size(); }
  public synchronized V get(Object k) { return super.get(Objects.requireNonNull(k)); }
  public synchronized boolean containsKey(Object k) { return super.containsKey(Objects.requireNonNull(k)); }
  public synchronized V put(K k, V v) { Objects.requireNonNull(v); return super.put(Objects.requireNonNull(k), v); }
  public synchronized V remove(Object k) { return super.remove(Objects.requireNonNull(k)); }
  public synchronized void clear() { super.clear(); }
  public synchronized V putIfAbsent(K k, V v) { Objects.requireNonNull(v); V o = super.get(Objects.requireNonNull(k)); if (o == null) super.put(k, v); return o; }
  public synchronized V computeIfAbsent(K k, Function<? super K, ? extends V> f) { if (k == null || f == null) throw new NullPointerException(); V o = super.get(k); if (o == null && (o = f.apply(k)) != null) super.put(k, o); return o; }
  public synchronized V merge(K k, V v, BiFunction<? super V, ? super V, ? extends V> f) { if (k == null || v == null || f == null) throw new NullPointerException(); V o = super.get(k), r = o == null ? v : f.apply(o, v); if (r == null) super.remove(k); else super.put(k, r); return r; }
  public synchronized V computeIfPresent(K k, BiFunction<? super K, ? super V, ? extends V> f) { if (k == null || f == null) throw new NullPointerException(); V o = super.get(k); if (o == null) return null; V v = f.apply(k, o); if (v == null) super.remove(k); else super.put(k, v); return v; }
  public synchronized V compute(K k, BiFunction<? super K, ? super V, ? extends V> f) { if (k == null || f == null) throw new NullPointerException(); V o = super.get(k), v = f.apply(k, o); if (v != null) super.put(k, v); else if (o != null) super.remove(k); return v; }
  public synchronized boolean remove(Object k, Object v) { if (k == null) throw new NullPointerException(); if (v == null || !v.equals(super.get(k))) return false; super.remove(k); return true; }
  public synchronized boolean replace(K k, V a, V b) { if (k == null || a == null || b == null) throw new NullPointerException(); if (!a.equals(super.get(k))) return false; super.put(k, b); return true; }
  public synchronized V replace(K k, V v) { if (k == null || v == null) throw new NullPointerException(); return super.get(k) == null ? null : super.put(k, v); }
  public synchronized Object clone() { return new ConcurrentSkipListMap<>(this, comparator()); }
  private ConcurrentSkipListMap(Map<K, V> m, Comparator<? super K> c) { super(c, true); putAll(m); }
  public synchronized void replaceAll(BiFunction<? super K, ? super V, ? extends V> f) { if (f == null) throw new NullPointerException(); for (Map.Entry<K, V> e : entrySet()) put(e.getKey(), Objects.requireNonNull(f.apply(e.getKey(), e.getValue()))); }
  public synchronized K firstKey() { return super.firstKey(); }
  public synchronized K lastKey() { return super.lastKey(); }
  public synchronized Map.Entry<K, V> pollFirstEntry() { return super.pollFirstEntry(); }
  public synchronized Map.Entry<K, V> pollLastEntry() { return super.pollLastEntry(); }
}
