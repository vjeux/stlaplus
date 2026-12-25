package java.util;

import java.util.function.BiConsumer;
import java.util.function.BiFunction;
import java.util.function.Function;

public interface Map<K, V> {
  int size();
  boolean isEmpty();
  boolean containsKey(Object k);
  boolean containsValue(Object v);
  V get(Object k);
  V put(K k, V v);
  V remove(Object k);
  void putAll(Map<? extends K, ? extends V> m);
  void clear();
  Set<K> keySet();
  Collection<V> values();
  Set<Entry<K, V>> entrySet();
  boolean equals(Object o);
  int hashCode();

  interface Entry<K, V> {
    K getKey();
    V getValue();
    V setValue(V v);
    boolean equals(Object o);
    int hashCode();
    static <K extends Comparable<? super K>, V> Comparator<Entry<K, V>> comparingByKey() { return (a, b) -> a.getKey().compareTo(b.getKey()); }
    static <K, V extends Comparable<? super V>> Comparator<Entry<K, V>> comparingByValue() { return (a, b) -> a.getValue().compareTo(b.getValue()); }
    static <K, V> Comparator<Entry<K, V>> comparingByKey(Comparator<? super K> c) { return (a, b) -> c.compare(a.getKey(), b.getKey()); }
    static <K, V> Comparator<Entry<K, V>> comparingByValue(Comparator<? super V> c) { return (a, b) -> c.compare(a.getValue(), b.getValue()); }
  }

  default V getOrDefault(Object key, V defaultValue) { V v = get(key); return v != null || containsKey(key) ? v : defaultValue; }
  default void forEach(BiConsumer<? super K, ? super V> action) { for (Entry<K, V> e : entrySet()) action.accept(e.getKey(), e.getValue()); }
  default void replaceAll(BiFunction<? super K, ? super V, ? extends V> function) { for (Entry<K, V> e : entrySet()) e.setValue(function.apply(e.getKey(), e.getValue())); }
  default V putIfAbsent(K key, V value) { V o = get(key); if (o == null) o = put(key, value); return o; }
  default boolean remove(Object key, Object value) {
    Object o = get(key);
    if (!Objects.equals(o, value) || o == null && !containsKey(key)) return false;
    remove(key);
    return true;
  }
  default boolean replace(K key, V oldValue, V newValue) {
    Object o = get(key);
    if (!Objects.equals(o, oldValue) || o == null && !containsKey(key)) return false;
    put(key, newValue);
    return true;
  }
  default V replace(K key, V value) { V o = get(key); return o != null || containsKey(key) ? put(key, value) : null; }
  default V computeIfAbsent(K key, Function<? super K, ? extends V> mappingFunction) {
    V v = get(key);
    if (v == null && (v = mappingFunction.apply(key)) != null) put(key, v);
    return v;
  }
  default V computeIfPresent(K key, BiFunction<? super K, ? super V, ? extends V> remappingFunction) {
    V o = get(key);
    if (o == null) return null;
    V v = remappingFunction.apply(key, o);
    if (v != null) put(key, v); else remove(key);
    return v;
  }
  default V compute(K key, BiFunction<? super K, ? super V, ? extends V> remappingFunction) {
    V o = get(key), v = remappingFunction.apply(key, o);
    if (v != null) put(key, v); else if (o != null || containsKey(key)) remove(key);
    return v;
  }
  default V merge(K key, V value, BiFunction<? super V, ? super V, ? extends V> remappingFunction) {
    Objects.requireNonNull(value);
    V o = get(key), r = o == null ? value : remappingFunction.apply(o, value);
    if (r == null) remove(key); else put(key, r);
    return r;
  }

  static <K, V> Entry<K, V> entry(K k, V v) { return new AbstractMap.SimpleImmutableEntry<>(Objects.requireNonNull(k), Objects.requireNonNull(v)); }
  static <K, V> Map<K, V> of() { return Collections.fixed(new Object[0]); }
  static <K, V> Map<K, V> of(K k1, V v1) { return Collections.fixed(new Object[] {k1, v1}); }
  static <K, V> Map<K, V> of(K k1, V v1, K k2, V v2) { return Collections.fixed(new Object[] {k1, v1, k2, v2}); }
  static <K, V> Map<K, V> of(K k1, V v1, K k2, V v2, K k3, V v3) { return Collections.fixed(new Object[] {k1, v1, k2, v2, k3, v3}); }
  static <K, V> Map<K, V> of(K k1, V v1, K k2, V v2, K k3, V v3, K k4, V v4) { return Collections.fixed(new Object[] {k1, v1, k2, v2, k3, v3, k4, v4}); }
  static <K, V> Map<K, V> of(K k1, V v1, K k2, V v2, K k3, V v3, K k4, V v4, K k5, V v5) { return Collections.fixed(new Object[] {k1, v1, k2, v2, k3, v3, k4, v4, k5, v5}); }
  static <K, V> Map<K, V> of(K k0, V v0, K k1, V v1, K k2, V v2, K k3, V v3, K k4, V v4, K k6, V v6) { return Collections.fixed(new Object[] {k0, v0, k1, v1, k2, v2, k3, v3, k4, v4, k6, v6}); }
  static <K, V> Map<K, V> of(K k0, V v0, K k1, V v1, K k2, V v2, K k3, V v3, K k4, V v4, K k5, V v5, K k7, V v7) { return Collections.fixed(new Object[] {k0, v0, k1, v1, k2, v2, k3, v3, k4, v4, k5, v5, k7, v7}); }
  static <K, V> Map<K, V> of(K k0, V v0, K k1, V v1, K k2, V v2, K k3, V v3, K k4, V v4, K k5, V v5, K k6, V v6, K k8, V v8) { return Collections.fixed(new Object[] {k0, v0, k1, v1, k2, v2, k3, v3, k4, v4, k5, v5, k6, v6, k8, v8}); }
  static <K, V> Map<K, V> of(K k0, V v0, K k1, V v1, K k2, V v2, K k3, V v3, K k4, V v4, K k5, V v5, K k6, V v6, K k7, V v7, K k9, V v9) { return Collections.fixed(new Object[] {k0, v0, k1, v1, k2, v2, k3, v3, k4, v4, k5, v5, k6, v6, k7, v7, k9, v9}); }
  static <K, V> Map<K, V> of(K k0, V v0, K k1, V v1, K k2, V v2, K k3, V v3, K k4, V v4, K k5, V v5, K k6, V v6, K k7, V v7, K k8, V v8, K k10, V v10) { return Collections.fixed(new Object[] {k0, v0, k1, v1, k2, v2, k3, v3, k4, v4, k5, v5, k6, v6, k7, v7, k8, v8, k10, v10}); }
  @SafeVarargs static <K, V> Map<K, V> ofEntries(Entry<? extends K, ? extends V>... entries) {
    Object[] a = new Object[entries.length * 2];
    for (int i = 0; i < entries.length; i++) { a[2 * i] = entries[i].getKey(); a[2 * i + 1] = entries[i].getValue(); }
    return Collections.fixed(a);
  }
  static <K, V> Map<K, V> copyOf(Map<? extends K, ? extends V> map) {
    Object[] a = new Object[map.size() * 2];
    int i = 0;
    for (Entry<? extends K, ? extends V> e : map.entrySet()) { a[i++] = e.getKey(); a[i++] = e.getValue(); }
    return Collections.fixed(a);
  }
}
