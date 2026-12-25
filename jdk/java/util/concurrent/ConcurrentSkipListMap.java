package java.util.concurrent;

import java.util.*;
import java.util.function.*;

/** A sorted map under one lock. Iterators see what is there when they come by, and never fail. */
public class ConcurrentSkipListMap<K, V> extends TreeMap<K, V> implements ConcurrentNavigableMap<K, V> {
  public ConcurrentSkipListMap() { super(null, true); }
  public ConcurrentSkipListMap(Comparator<? super K> comparator) { super(comparator, true); }
  public ConcurrentSkipListMap(Map<? extends K, ? extends V> m) { super(null, true); putAll(m); }
  public synchronized int size() { return super.size(); }
  public synchronized V get(Object key) { return super.get(Objects.requireNonNull(key)); }
  public synchronized boolean containsKey(Object key) { return super.containsKey(Objects.requireNonNull(key)); }
  public synchronized V put(K key, V value) { Objects.requireNonNull(value); return super.put(Objects.requireNonNull(key), value); }
  public synchronized V remove(Object key) { return super.remove(Objects.requireNonNull(key)); }
  public synchronized void clear() { super.clear(); }
  public synchronized V putIfAbsent(K key, V value) { Objects.requireNonNull(value); V o = super.get(Objects.requireNonNull(key)); if (o == null) super.put(key, value); return o; }
  public synchronized V computeIfAbsent(K key, Function<? super K, ? extends V> mappingFunction) { if (key == null || mappingFunction == null) throw new NullPointerException(); V o = super.get(key); if (o == null && (o = mappingFunction.apply(key)) != null) super.put(key, o); return o; }
  public synchronized V merge(K key, V value, BiFunction<? super V, ? super V, ? extends V> remappingFunction) { if (key == null || value == null || remappingFunction == null) throw new NullPointerException(); V o = super.get(key), r = o == null ? value : remappingFunction.apply(o, value); if (r == null) super.remove(key); else super.put(key, r); return r; }
  public synchronized V computeIfPresent(K key, BiFunction<? super K, ? super V, ? extends V> remappingFunction) { if (key == null || remappingFunction == null) throw new NullPointerException(); V o = super.get(key); if (o == null) return null; V v = remappingFunction.apply(key, o); if (v == null) super.remove(key); else super.put(key, v); return v; }
  public synchronized V compute(K key, BiFunction<? super K, ? super V, ? extends V> remappingFunction) { if (key == null || remappingFunction == null) throw new NullPointerException(); V o = super.get(key), v = remappingFunction.apply(key, o); if (v != null) super.put(key, v); else if (o != null) super.remove(key); return v; }
  public synchronized boolean remove(Object key, Object value) { if (key == null) throw new NullPointerException(); if (value == null || !value.equals(super.get(key))) return false; super.remove(key); return true; }
  public synchronized boolean replace(K key, V oldValue, V newValue) { if (key == null || oldValue == null || newValue == null) throw new NullPointerException(); if (!oldValue.equals(super.get(key))) return false; super.put(key, newValue); return true; }
  public synchronized V replace(K key, V value) { if (key == null || value == null) throw new NullPointerException(); return super.get(key) == null ? null : super.put(key, value); }
  public synchronized Object clone() { return new ConcurrentSkipListMap<>(this, comparator()); }
  private ConcurrentSkipListMap(Map<K, V> m, Comparator<? super K> c) { super(c, true); putAll(m); }
  public synchronized void replaceAll(BiFunction<? super K, ? super V, ? extends V> function) { if (function == null) throw new NullPointerException(); for (Map.Entry<K, V> e : entrySet()) put(e.getKey(), Objects.requireNonNull(function.apply(e.getKey(), e.getValue()))); }
  public synchronized K firstKey() { return super.firstKey(); }
  public synchronized K lastKey() { return super.lastKey(); }
  public synchronized Map.Entry<K, V> pollFirstEntry() { return super.pollFirstEntry(); }
  public synchronized Map.Entry<K, V> pollLastEntry() { return super.pollLastEntry(); }
}
