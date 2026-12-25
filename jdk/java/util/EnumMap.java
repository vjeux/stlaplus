package java.util;

import java.io.Serializable;

/** A map from the constants of an enum, in their order. */
public class EnumMap<K extends Enum<K>, V> extends AbstractMap<K, V> implements Serializable, Cloneable {
  private final Class<K> type;
  private final K[] keys;
  private Object[] vals;
  private boolean[] there;
  private int size;

  public EnumMap(Class<K> c) { type = c; keys = c.getEnumConstants(); if (keys == null) throw new NullPointerException(); vals = new Object[keys.length]; there = new boolean[keys.length]; }
  public EnumMap(EnumMap<K, ? extends V> m) { this(m.type); putAll(m); }
  public EnumMap(Map<K, ? extends V> m) { this(first(m)); putAll(m); }
  @SuppressWarnings("unchecked") private static <K extends Enum<K>> Class<K> first(Map<K, ?> m) { if (m instanceof EnumMap) return ((EnumMap<K, ?>) m).type; if (m.isEmpty()) throw new IllegalArgumentException("Specified map is empty"); return m.keySet().iterator().next().getDeclaringClass(); }
  private int at(Object k) { if (!(k instanceof Enum)) return -1; Enum<?> e = (Enum<?>) k; return e.getDeclaringClass() == type && there[e.ordinal()] ? e.ordinal() : -1; }
  @Override public int size() { return size; }
  @Override public boolean containsKey(Object k) { return at(k) >= 0; }
  @Override public boolean containsValue(Object v) { for (int i = 0; i < vals.length; i++) if (there[i] && Objects.equals(v, vals[i])) return true; return false; }
  @SuppressWarnings("unchecked") @Override public V get(Object k) { int i = at(k); return i < 0 ? null : (V) vals[i]; }
  @SuppressWarnings("unchecked") @Override public V put(K k, V v) {
    if (k.getDeclaringClass() != type) throw new ClassCastException(k.getClass() + " != " + type);
    int i = k.ordinal();
    Object old = vals[i];
    if (!there[i]) { there[i] = true; size++; }
    vals[i] = v;
    return (V) old;
  }
  @SuppressWarnings("unchecked") @Override public V remove(Object k) { int i = at(k); if (i < 0) return null; Object old = vals[i]; vals[i] = null; there[i] = false; size--; return (V) old; }
  @Override public void putAll(Map<? extends K, ? extends V> m) { for (Map.Entry<? extends K, ? extends V> e : m.entrySet()) put(e.getKey(), e.getValue()); }
  @Override public void clear() { Arrays.fill(vals, null); Arrays.fill(there, false); size = 0; }
  @SuppressWarnings("unchecked") @Override public EnumMap<K, V> clone() {
    try { EnumMap<K, V> m = (EnumMap<K, V>) super.clone(); m.vals = vals.clone(); m.there = there.clone(); return m; } catch (CloneNotSupportedException e) { throw new InternalError(e); }
  }
  @Override public Set<Map.Entry<K, V>> entrySet() {
    return new AbstractSet<Map.Entry<K, V>>() {
      @Override public int size() { return size; }
      @Override public Iterator<Map.Entry<K, V>> iterator() {
        return new Iterator<Map.Entry<K, V>>() {
          private int next, last = -1;
          @Override public boolean hasNext() { while (next < vals.length && !there[next]) next++; return next < vals.length; }
          @Override public Map.Entry<K, V> next() { if (!hasNext()) throw new NoSuchElementException(); last = next++; return new Entry(last); }
          @Override public void remove() { if (last < 0) throw new IllegalStateException(); if (there[last]) { there[last] = false; vals[last] = null; size--; } last = -1; }
        };
      }
    };
  }
  private final class Entry implements Map.Entry<K, V> {
    private final int i;
    Entry(int i) { this.i = i; }
    @Override public K getKey() { return keys[i]; }
    @SuppressWarnings("unchecked") @Override public V getValue() { return (V) vals[i]; }
    @SuppressWarnings("unchecked") @Override public V setValue(V v) { V old = (V) vals[i]; vals[i] = v; return old; }
    @Override public boolean equals(Object o) { return o instanceof Map.Entry && keys[i] == ((Map.Entry<?, ?>) o).getKey() && Objects.equals(vals[i], ((Map.Entry<?, ?>) o).getValue()); }
    @Override public int hashCode() { return keys[i].hashCode() ^ Objects.hashCode(vals[i]); }
    @Override public String toString() { return keys[i] + "=" + vals[i]; }
  }
}
