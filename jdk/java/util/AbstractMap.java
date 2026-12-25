package java.util;

public abstract class AbstractMap<K, V> implements Map<K, V> {
  protected AbstractMap() {}
  public int size() { return entrySet().size(); }
  public boolean isEmpty() { return size() == 0; }
  public boolean containsValue(Object value) { for (Entry<K, V> e : entrySet()) if (Objects.equals(value, e.getValue())) return true; return false; }
  public boolean containsKey(Object key) { for (Entry<K, V> e : entrySet()) if (Objects.equals(key, e.getKey())) return true; return false; }
  public V get(Object key) { for (Entry<K, V> e : entrySet()) if (Objects.equals(key, e.getKey())) return e.getValue(); return null; }
  public V put(K key, V value) { throw new UnsupportedOperationException(); }
  public V remove(Object key) {
    for (Iterator<Entry<K, V>> i = entrySet().iterator(); i.hasNext(); ) { Entry<K, V> e = i.next(); if (Objects.equals(key, e.getKey())) { V v = e.getValue(); i.remove(); return v; } }
    return null;
  }
  public void putAll(Map<? extends K, ? extends V> m) { for (Entry<? extends K, ? extends V> e : m.entrySet()) put(e.getKey(), e.getValue()); }
  public void clear() { entrySet().clear(); }
  public abstract Set<Entry<K, V>> entrySet();
  public Set<K> keySet() {
    return new AbstractSet<K>() {
      public Iterator<K> iterator() {
        Iterator<Entry<K, V>> i = entrySet().iterator();
        return new Iterator<K>() { public boolean hasNext() { return i.hasNext(); } public K next() { return i.next().getKey(); } public void remove() { i.remove(); } };
      }
      public int size() { return AbstractMap.this.size(); }
      public void clear() { AbstractMap.this.clear(); }
      public boolean contains(Object k) { return containsKey(k); }
    };
  }
  public Collection<V> values() {
    return new AbstractCollection<V>() {
      public Iterator<V> iterator() {
        Iterator<Entry<K, V>> i = entrySet().iterator();
        return new Iterator<V>() { public boolean hasNext() { return i.hasNext(); } public V next() { return i.next().getValue(); } public void remove() { i.remove(); } };
      }
      public int size() { return AbstractMap.this.size(); }
      public void clear() { AbstractMap.this.clear(); }
      public boolean contains(Object v) { return containsValue(v); }
    };
  }
  public boolean equals(Object o) {
    if (o == this) return true;
    if (!(o instanceof Map)) return false;
    Map<?, ?> m = (Map<?, ?>) o;
    if (m.size() != size()) return false;
    try {
      for (Entry<K, V> e : entrySet()) {
        V v = e.getValue();
        if (v == null ? m.get(e.getKey()) != null || !m.containsKey(e.getKey()) : !v.equals(m.get(e.getKey()))) return false;
      }
    } catch (ClassCastException | NullPointerException x) { return false; }
    return true;
  }
  public int hashCode() { int h = 0; for (Entry<K, V> e : entrySet()) h += e.hashCode(); return h; }
  public String toString() {
    Iterator<Entry<K, V>> i = entrySet().iterator();
    if (!i.hasNext()) return "{}";
    StringBuilder b = new StringBuilder("{");
    while (true) {
      Entry<K, V> e = i.next();
      K k = e.getKey();
      V v = e.getValue();
      b.append(k == this ? "(this Map)" : k).append('=').append(v == this ? "(this Map)" : v);
      if (!i.hasNext()) return b.append('}').toString();
      b.append(", ");
    }
  }

  static abstract class BaseEntry<K, V> implements Entry<K, V> {
    public boolean equals(Object o) { return o instanceof Entry && Objects.equals(getKey(), ((Entry<?, ?>) o).getKey()) && Objects.equals(getValue(), ((Entry<?, ?>) o).getValue()); }
    public int hashCode() { return Objects.hashCode(getKey()) ^ Objects.hashCode(getValue()); }
    public String toString() { return getKey() + "=" + getValue(); }
  }
  public static class SimpleEntry<K, V> extends BaseEntry<K, V> implements java.io.Serializable {
    private final K key;
    private V value;
    public SimpleEntry(K k, V v) { key = k; value = v; }
    public SimpleEntry(Entry<? extends K, ? extends V> e) { key = e.getKey(); value = e.getValue(); }
    public K getKey() { return key; }
    public V getValue() { return value; }
    public V setValue(V v) { V o = value; value = v; return o; }
  }
  public static class SimpleImmutableEntry<K, V> extends BaseEntry<K, V> implements java.io.Serializable {
    private final K key;
    private final V value;
    public SimpleImmutableEntry(K k, V v) { key = k; value = v; }
    public SimpleImmutableEntry(Entry<? extends K, ? extends V> e) { key = e.getKey(); value = e.getValue(); }
    public K getKey() { return key; }
    public V getValue() { return value; }
    public V setValue(V v) { throw new UnsupportedOperationException(); }
  }
}
