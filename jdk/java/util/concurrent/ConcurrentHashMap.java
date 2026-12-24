package java.util.concurrent;

import java.util.*;
import java.util.function.*;

/**
 * A map for many threads, guarded by one lock, with weakly consistent iterators. Its iteration order is that of OpenJDK's:
 * tables double at three quarters, and a bin that is split comes out partly reversed.
 */
public class ConcurrentHashMap<K, V> extends AbstractMap<K, V> implements ConcurrentMap<K, V>, java.io.Serializable {
  private static final class Node<K, V> implements Map.Entry<K, V> {
    final int hash; final K key; volatile V value; volatile Node<K, V> next;
    Node(int h, K k, V v, Node<K, V> n) { hash = h; key = k; value = v; next = n; }
    public K getKey() { return key; }
    public V getValue() { return value; }
    public V setValue(V v) { throw new UnsupportedOperationException(); }
    public boolean equals(Object o) { return o instanceof Map.Entry && key.equals(((Map.Entry<?, ?>) o).getKey()) && value.equals(((Map.Entry<?, ?>) o).getValue()); }
    public int hashCode() { return key.hashCode() ^ value.hashCode(); }
    public String toString() { return key + "=" + value; }
  }
  private volatile Node<K, V>[] table;
  private volatile int size;
  private int initial;

  public ConcurrentHashMap() { this(-1, 0); }
  public ConcurrentHashMap(int cap) { this(sizeFor(1.0 + cap / 0.75), 0); if (cap < 0) throw new IllegalArgumentException(); }
  public ConcurrentHashMap(int cap, float load) { this(cap, load, 1); }
  public ConcurrentHashMap(int cap, float load, int threads) { this(sizeFor(1.0 + Math.max(cap, threads) / load), 0); }
  private ConcurrentHashMap(int size, long unused) { initial = size < 0 ? 16 : size; }
  public ConcurrentHashMap(Map<? extends K, ? extends V> m) { this(-1, 0); putAll(m); }
  public static <T> Set<T> newKeySet() { return Collections.newSetFromMap(new ConcurrentHashMap<T, Boolean>()); }
  private static int sizeFor(double want) { long w = (long) want; return w >= 1 << 30 ? 1 << 30 : tableSize((int) w); }
  private static int tableSize(int c) { int n = -1 >>> Integer.numberOfLeadingZeros(c - 1); return n < 0 ? 1 : n + 1; }
  private static int spread(Object key) { int h = key.hashCode(); return (h ^ h >>> 16) & 0x7fffffff; }
  @SuppressWarnings("unchecked") private static <K, V> Node<K, V>[] array(int n) { return (Node<K, V>[]) new Node<?, ?>[n]; }

  private Node<K, V> find(Object k) {
    int h = spread(k);
    Node<K, V>[] t = table;
    if (t == null) return null;
    for (Node<K, V> e = t[h & t.length - 1]; e != null; e = e.next) if (e.hash == h && (e.key == k || k.equals(e.key))) return e;
    return null;
  }
  private Node<K, V>[] ready() { if (table == null) table = array(initial); return table; }
  private void grow() {
    Node<K, V>[] old = table;
    while (old.length < 1 << 30 && size >= old.length - (old.length >>> 2)) {
      int n = old.length;
      Node<K, V>[] t = array(n * 2);
      for (int i = 0; i < n; i++) {
        Node<K, V> f = old[i], run = f, lo = null, hi = null;
        if (f == null) continue;
        // The longest tail that stays together is kept as it is; the nodes before it are copied in front, one by one.
        for (Node<K, V> p = f.next; p != null; p = p.next) if ((p.hash & n) != (run.hash & n)) run = p;
        if ((run.hash & n) == 0) lo = run; else hi = run;
        for (Node<K, V> p = f; p != run; p = p.next) if ((p.hash & n) == 0) lo = new Node<>(p.hash, p.key, p.value, lo); else hi = new Node<>(p.hash, p.key, p.value, hi);
        t[i] = lo;
        t[i + n] = hi;
      }
      table = old = t;
    }
  }
  private void append(K k, V v) {
    int h = spread(k);
    Node<K, V>[] t = ready();
    int i = h & t.length - 1;
    Node<K, V> n = new Node<>(h, k, v, null), e = t[i];
    if (e == null) t[i] = n; else { while (e.next != null) e = e.next; e.next = n; }
    size++;
    grow();
  }
  private V drop(Object k, Object match) {
    Node<K, V>[] t = table;
    if (t == null) return null;
    int h = spread(k), i = h & t.length - 1;
    for (Node<K, V> e = t[i], last = null; e != null; last = e, e = e.next) {
      if (e.hash != h || !k.equals(e.key)) continue;
      if (match != null && !match.equals(e.value)) return null;
      if (last == null) t[i] = e.next; else last.next = e.next;
      size--;
      return e.value;
    }
    return null;
  }

  public int size() { return size; }
  public long mappingCount() { return size; }
  public V get(Object k) { Node<K, V> e = find(k); return e == null ? null : e.value; }
  public V getOrDefault(Object k, V d) { Node<K, V> e = find(k); return e == null ? d : e.value; }
  public boolean containsKey(Object k) { return find(k) != null; }
  public boolean containsValue(Object v) { Objects.requireNonNull(v); for (Iterator<Map.Entry<K, V>> i = walk(); i.hasNext(); ) if (v.equals(i.next().getValue())) return true; return false; }
  public boolean contains(Object v) { return containsValue(v); }
  public synchronized V put(K k, V v) { if (k == null || v == null) throw new NullPointerException(); Node<K, V> e = find(k); if (e != null) { V o = e.value; e.value = v; return o; } append(k, v); return null; }
  public synchronized V putIfAbsent(K k, V v) { if (k == null || v == null) throw new NullPointerException(); Node<K, V> e = find(k); if (e != null) return e.value; append(k, v); return null; }
  public synchronized V remove(Object k) { spread(k); return drop(k, null); }
  public synchronized boolean remove(Object k, Object v) { if (k == null) throw new NullPointerException(); return v != null && drop(k, v) != null; }
  public synchronized boolean replace(K k, V a, V b) { if (k == null || a == null || b == null) throw new NullPointerException(); Node<K, V> e = find(k); if (e == null || !a.equals(e.value)) return false; e.value = b; return true; }
  public synchronized V replace(K k, V v) { if (k == null || v == null) throw new NullPointerException(); Node<K, V> e = find(k); if (e == null) return null; V o = e.value; e.value = v; return o; }
  public synchronized void clear() { if (table != null) for (int i = 0; i < table.length; i++) table[i] = null; size = 0; }
  public synchronized V computeIfAbsent(K k, Function<? super K, ? extends V> f) { if (k == null || f == null) throw new NullPointerException(); Node<K, V> e = find(k); if (e != null) return e.value; V v = f.apply(k); if (v != null) append(k, v); return v; }
  public synchronized V computeIfPresent(K k, BiFunction<? super K, ? super V, ? extends V> f) { if (k == null || f == null) throw new NullPointerException(); Node<K, V> e = find(k); if (e == null) return null; V v = f.apply(k, e.value); if (v == null) drop(k, null); else e.value = v; return v; }
  public synchronized V compute(K k, BiFunction<? super K, ? super V, ? extends V> f) { if (k == null || f == null) throw new NullPointerException(); Node<K, V> e = find(k); V v = f.apply(k, e == null ? null : e.value); if (v == null) { if (e != null) drop(k, null); } else if (e == null) append(k, v); else e.value = v; return v; }
  public synchronized V merge(K k, V v, BiFunction<? super V, ? super V, ? extends V> f) { if (k == null || v == null || f == null) throw new NullPointerException(); Node<K, V> e = find(k); if (e == null) { append(k, v); return v; } V r = f.apply(e.value, v); if (r == null) drop(k, null); else e.value = r; return r; }
  public void forEach(BiConsumer<? super K, ? super V> f) { if (f == null) throw new NullPointerException(); for (Iterator<Map.Entry<K, V>> i = walk(); i.hasNext(); ) { Map.Entry<K, V> e = i.next(); f.accept(e.getKey(), e.getValue()); } }

  private Iterator<Map.Entry<K, V>> walk() {
    Node<K, V>[] t = table;
    return new Iterator<Map.Entry<K, V>>() {
      private int at;
      private Node<K, V> next, last;
      public boolean hasNext() { while (next == null && t != null && at < t.length) next = t[at++]; return next != null; }
      public Map.Entry<K, V> next() {
        if (!hasNext()) throw new NoSuchElementException();
        last = next;
        next = last.next;
        Node<K, V> e = last;
        return new SimpleEntry<K, V>(e.key, e.value) { public V setValue(V v) { put(e.key, v); return super.setValue(v); } };
      }
      public void remove() { if (last == null) throw new IllegalStateException(); ConcurrentHashMap.this.remove(last.key); last = null; }
    };
  }
  public Set<Map.Entry<K, V>> entrySet() {
    return new AbstractSet<Map.Entry<K, V>>() {
      public int size() { return size; }
      public Iterator<Map.Entry<K, V>> iterator() { return walk(); }
      public void clear() { ConcurrentHashMap.this.clear(); }
    };
  }
  public Set<K> keySet() {
    Set<K> s = super.keySet();
    return new AbstractSet<K>() {
      public int size() { return size; }
      public Iterator<K> iterator() { return s.iterator(); }
      public boolean contains(Object o) { return containsKey(o); }
      public boolean remove(Object o) { return ConcurrentHashMap.this.remove(o) != null; }
      public void clear() { ConcurrentHashMap.this.clear(); }
    };
  }
  public Enumeration<K> keys() { return Collections.enumeration(keySet()); }
  public Enumeration<V> elements() { return Collections.enumeration(values()); }
}
