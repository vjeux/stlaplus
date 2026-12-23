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

  default V getOrDefault(Object k, V d) { V v = get(k); return v != null || containsKey(k) ? v : d; }
  default void forEach(BiConsumer<? super K, ? super V> f) { for (Entry<K, V> e : entrySet()) f.accept(e.getKey(), e.getValue()); }
  default void replaceAll(BiFunction<? super K, ? super V, ? extends V> f) { for (Entry<K, V> e : entrySet()) e.setValue(f.apply(e.getKey(), e.getValue())); }
  default V putIfAbsent(K k, V v) { V o = get(k); if (o == null) o = put(k, v); return o; }
  default boolean remove(Object k, Object v) {
    Object o = get(k);
    if (!Objects.equals(o, v) || o == null && !containsKey(k)) return false;
    remove(k);
    return true;
  }
  default boolean replace(K k, V a, V b) {
    Object o = get(k);
    if (!Objects.equals(o, a) || o == null && !containsKey(k)) return false;
    put(k, b);
    return true;
  }
  default V replace(K k, V v) { V o = get(k); return o != null || containsKey(k) ? put(k, v) : null; }
  default V computeIfAbsent(K k, Function<? super K, ? extends V> f) {
    V v = get(k);
    if (v == null && (v = f.apply(k)) != null) put(k, v);
    return v;
  }
  default V computeIfPresent(K k, BiFunction<? super K, ? super V, ? extends V> f) {
    V o = get(k);
    if (o == null) return null;
    V v = f.apply(k, o);
    if (v != null) put(k, v); else remove(k);
    return v;
  }
  default V compute(K k, BiFunction<? super K, ? super V, ? extends V> f) {
    V o = get(k), v = f.apply(k, o);
    if (v != null) put(k, v); else if (o != null || containsKey(k)) remove(k);
    return v;
  }
  default V merge(K k, V v, BiFunction<? super V, ? super V, ? extends V> f) {
    Objects.requireNonNull(v);
    V o = get(k), r = o == null ? v : f.apply(o, v);
    if (r == null) remove(k); else put(k, r);
    return r;
  }

  static <K, V> Entry<K, V> entry(K k, V v) { return new AbstractMap.SimpleImmutableEntry<>(Objects.requireNonNull(k), Objects.requireNonNull(v)); }
  static <K, V> Map<K, V> of() { return Collections.fixed(new Object[0]); }
  static <K, V> Map<K, V> of(K a, V b) { return Collections.fixed(new Object[] {a, b}); }
  static <K, V> Map<K, V> of(K a, V b, K c, V d) { return Collections.fixed(new Object[] {a, b, c, d}); }
  static <K, V> Map<K, V> of(K a, V b, K c, V d, K e, V f) { return Collections.fixed(new Object[] {a, b, c, d, e, f}); }
  static <K, V> Map<K, V> of(K a, V b, K c, V d, K e, V f, K g, V h) { return Collections.fixed(new Object[] {a, b, c, d, e, f, g, h}); }
  static <K, V> Map<K, V> of(K a, V b, K c, V d, K e, V f, K g, V h, K i, V j) { return Collections.fixed(new Object[] {a, b, c, d, e, f, g, h, i, j}); }
  static <K, V> Map<K, V> of(K k0, V v0, K k1, V v1, K k2, V v2, K k3, V v3, K k4, V v4, K k5, V v5) { return Collections.fixed(new Object[] {k0, v0, k1, v1, k2, v2, k3, v3, k4, v4, k5, v5}); }
  static <K, V> Map<K, V> of(K k0, V v0, K k1, V v1, K k2, V v2, K k3, V v3, K k4, V v4, K k5, V v5, K k6, V v6) { return Collections.fixed(new Object[] {k0, v0, k1, v1, k2, v2, k3, v3, k4, v4, k5, v5, k6, v6}); }
  static <K, V> Map<K, V> of(K k0, V v0, K k1, V v1, K k2, V v2, K k3, V v3, K k4, V v4, K k5, V v5, K k6, V v6, K k7, V v7) { return Collections.fixed(new Object[] {k0, v0, k1, v1, k2, v2, k3, v3, k4, v4, k5, v5, k6, v6, k7, v7}); }
  static <K, V> Map<K, V> of(K k0, V v0, K k1, V v1, K k2, V v2, K k3, V v3, K k4, V v4, K k5, V v5, K k6, V v6, K k7, V v7, K k8, V v8) { return Collections.fixed(new Object[] {k0, v0, k1, v1, k2, v2, k3, v3, k4, v4, k5, v5, k6, v6, k7, v7, k8, v8}); }
  static <K, V> Map<K, V> of(K k0, V v0, K k1, V v1, K k2, V v2, K k3, V v3, K k4, V v4, K k5, V v5, K k6, V v6, K k7, V v7, K k8, V v8, K k9, V v9) { return Collections.fixed(new Object[] {k0, v0, k1, v1, k2, v2, k3, v3, k4, v4, k5, v5, k6, v6, k7, v7, k8, v8, k9, v9}); }
  @SafeVarargs static <K, V> Map<K, V> ofEntries(Entry<? extends K, ? extends V>... es) {
    Object[] a = new Object[es.length * 2];
    for (int i = 0; i < es.length; i++) { a[2 * i] = es[i].getKey(); a[2 * i + 1] = es[i].getValue(); }
    return Collections.fixed(a);
  }
  static <K, V> Map<K, V> copyOf(Map<? extends K, ? extends V> m) {
    Object[] a = new Object[m.size() * 2];
    int i = 0;
    for (Entry<? extends K, ? extends V> e : m.entrySet()) { a[i++] = e.getKey(); a[i++] = e.getValue(); }
    return Collections.fixed(a);
  }
}
