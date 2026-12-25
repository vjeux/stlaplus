package java.util;

/** Compares keys with ==. */
public class IdentityHashMap<K, V> extends AbstractMap<K, V> implements java.io.Serializable, Cloneable {
  private static final class Key { final Object o; Key(Object o) { this.o = o; } public int hashCode() { return System.identityHashCode(o); } public boolean equals(Object x) { return x instanceof Key && ((Key) x).o == o; } }
  private HashMap<Key, V> m = new HashMap<>();
  @SuppressWarnings("unchecked") public Object clone() { try { IdentityHashMap<K, V> c = (IdentityHashMap<K, V>) super.clone(); c.m = (HashMap<Key, V>) m.clone(); return c; } catch (CloneNotSupportedException e) { throw new InternalError(e); } }
  public IdentityHashMap() {}
  public IdentityHashMap(int n) {}
  public int size() { return m.size(); }
  public boolean containsKey(Object key) { return m.containsKey(new Key(key)); }
  public V get(Object key) { return m.get(new Key(key)); }
  public V put(K key, V value) { return m.put(new Key(key), value); }
  public V remove(Object key) { return m.remove(new Key(key)); }
  public void clear() { m.clear(); }
  public Set<Map.Entry<K, V>> entrySet() {
    return new AbstractSet<Map.Entry<K, V>>() {
      public int size() { return m.size(); }
      public Iterator<Map.Entry<K, V>> iterator() {
        Iterator<Map.Entry<Key, V>> i = m.entrySet().iterator();
        return new Iterator<Map.Entry<K, V>>() {
          public boolean hasNext() { return i.hasNext(); }
          @SuppressWarnings("unchecked") public Map.Entry<K, V> next() { Map.Entry<Key, V> e = i.next(); return new Map.Entry<K, V>() { public K getKey() { return (K) e.getKey().o; } public V getValue() { return e.getValue(); } public V setValue(V v) { return e.setValue(v); } }; }
          public void remove() { i.remove(); }
        };
      }
    };
  }
}
