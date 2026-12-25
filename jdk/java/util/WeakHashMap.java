package java.util;

/** Keeps its keys: the collector has no weak references. The order is that of OpenJDK: from the last bin to the first, with new entries in front. */
public class WeakHashMap<K, V> extends AbstractMap<K, V> implements Map<K, V> {
  private static final class Node<K, V> extends BaseEntry<K, V> {
    final int hash;
    final K key;
    V value;
    Node<K, V> next;
    Node(int h, K k, V v, Node<K, V> n) { hash = h; key = k; value = v; next = n; }
    public K getKey() { return key; }
    public V getValue() { return value; }
    public V setValue(V v) { V o = value; value = v; return o; }
  }
  private Node<K, V>[] table;
  private final float load;
  private int size, limit, changes;
  @SuppressWarnings("unchecked") private static <K, V> Node<K, V>[] array(int n) { return (Node<K, V>[]) new Node<?, ?>[n]; }

  public WeakHashMap() { this(16); }
  public WeakHashMap(int n) { this(n, 0.75f); }
  public WeakHashMap(int n, float f) {
    if (n < 0) throw new IllegalArgumentException("Illegal Initial Capacity: " + n);
    if (f <= 0 || Float.isNaN(f)) throw new IllegalArgumentException("Illegal Load factor: " + f);
    load = f;
    table = array(HashMap.sizeFor(Math.min(n, 1 << 30)));
    limit = (int) (table.length * f);
  }
  public WeakHashMap(Map<? extends K, ? extends V> m) { this(Math.max((int) Math.ceil(m.size() / 0.75), 16)); putAll(m); }

  private static int hash(Object k) { if (k == null) k = NONE; int h = k.hashCode(); h ^= h >>> 20 ^ h >>> 12; return h ^ h >>> 7 ^ h >>> 4; }
  private static final Object NONE = new Object();
  private Node<K, V> find(Object k) { int h = hash(k); for (Node<K, V> e = table[h & table.length - 1]; e != null; e = e.next) if (e.hash == h && Objects.equals(k, e.key)) return e; return null; }
  public int size() { return size; }
  public boolean containsKey(Object key) { return find(key) != null; }
  public V get(Object key) { Node<K, V> e = find(key); return e == null ? null : e.value; }
  public V put(K key, V value) {
    Node<K, V> e = find(key);
    if (e != null) return e.setValue(value);
    changes++;
    int h = hash(key), i = h & table.length - 1;
    table[i] = new Node<>(h, key, value, table[i]);
    if (++size > limit) resize(table.length * 2);
    return null;
  }
  private void resize(int n) {
    if (table.length == 1 << 30) { limit = Integer.MAX_VALUE; return; }
    Node<K, V>[] old = table;
    table = array(n);
    move(old, table);
    // With few entries Java goes back to the small table, because it thinks that many keys were lost.
    if (size >= limit / 2) limit = (int) (n * load); else { move(table, old); table = old; }
  }
  private static <K, V> void move(Node<K, V>[] a, Node<K, V>[] t) {
    for (int k = 0; k < a.length; k++) { Node<K, V> e = a[k]; a[k] = null; for (Node<K, V> next; e != null; e = next) { next = e.next; int i = e.hash & t.length - 1; e.next = t[i]; t[i] = e; } }
  }
  public void putAll(Map<? extends K, ? extends V> m) {
    if (m.isEmpty()) return;
    if (m.size() > limit) { int want = (int) Math.min((long) Math.ceil(m.size() / (double) load), 1 << 30), n = table.length; while (n < want) n <<= 1; if (n > table.length) resize(n); }
    for (Entry<? extends K, ? extends V> e : m.entrySet()) put(e.getKey(), e.getValue());
  }
  public V remove(Object key) {
    int h = hash(key), i = h & table.length - 1;
    for (Node<K, V> e = table[i], last = null; e != null; last = e, e = e.next) if (e.hash == h && Objects.equals(key, e.key)) { changes++; size--; if (last == null) table[i] = e.next; else last.next = e.next; return e.value; }
    return null;
  }
  public void clear() { changes++; Arrays.fill(table, null); size = 0; }
  public Set<Entry<K, V>> entrySet() {
    return new AbstractSet<Entry<K, V>>() {
      public int size() { return size; }
      public void clear() { WeakHashMap.this.clear(); }
      public Iterator<Entry<K, V>> iterator() {
        return new Iterator<Entry<K, V>>() {
          private Node<K, V>[] t = table;
          private int at = t.length, expected = changes;
          private Node<K, V> next, last;
          public boolean hasNext() { while (next == null && at > 0) next = t[--at]; return next != null; }
          public Entry<K, V> next() { if (changes != expected) throw new ConcurrentModificationException(); if (!hasNext()) throw new NoSuchElementException(); last = next; next = last.next; return last; }
          public void remove() { if (last == null) throw new IllegalStateException(); if (changes != expected) throw new ConcurrentModificationException(); WeakHashMap.this.remove(last.key); expected = changes; last = null; }
        };
      }
    };
  }
}
