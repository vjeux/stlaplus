package java.util.concurrent;

import java.util.*;
import java.util.function.*;

/**
 * A map for many threads, guarded by one lock, with weakly consistent iterators. Its iteration order is that of OpenJDK's: tables double at three quarters, a bin that is split comes out partly
 * reversed, and a bin with many entries gets a tree, after which new entries come first in it.
 */
public class ConcurrentHashMap<K, V> extends AbstractMap<K, V> implements ConcurrentMap<K, V>, java.io.Serializable {
  private static class Node<K, V> implements Map.Entry<K, V> {
    final int hash; final K key; volatile V value; volatile Node<K, V> next;
    Node(int h, K k, V v, Node<K, V> n) { hash = h; key = k; value = v; next = n; }
    public K getKey() { return key; }
    public V getValue() { return value; }
    public V setValue(V v) { throw new UnsupportedOperationException(); }
    public boolean equals(Object o) { return o instanceof Map.Entry && key.equals(((Map.Entry<?, ?>) o).getKey()) && value.equals(((Map.Entry<?, ?>) o).getValue()); }
    public int hashCode() { return key.hashCode() ^ value.hashCode(); }
    public String toString() { return key + "=" + value; }
  }
  /** An entry of a bin with a tree. */
  private static final class Treed<K, V> extends Node<K, V> {
    final Branch b;
    Treed<K, V> prev;
    Treed(Node<K, V> e, Treed<K, V> last) { this(e.hash, e.key, e.value, null); prev = last; if (last != null) last.next = this; }
    Treed(int h, K k, V v, Node<K, V> n) { super(h, k, v, n); b = new Branch(h, k, this); }
  }
  /** A table, and the one twice as large that has taken its place. */
  private static final class Stage<K, V> { final Node<K, V>[] bins; volatile Stage<K, V> next; Stage(Node<K, V>[] t) { bins = t; } }
  private volatile Node<K, V>[] table;
  private volatile Stage<K, V> stage;
  private volatile int size;
  private int initial; // how large the first table will be, 0 if nobody has said it

  public ConcurrentHashMap() {}
  public ConcurrentHashMap(int cap) { this(cap, 0.75f, 1); }
  public ConcurrentHashMap(int cap, float load) { this(cap, load, 1); }
  public ConcurrentHashMap(int cap, float load, int threads) {
    if (!(load > 0) || cap < 0 || threads <= 0) throw new IllegalArgumentException();
    long w = (long) (1.0 + (long) Math.max(cap, threads) / load);
    initial = w >= 1 << 30 ? 1 << 30 : tableSize((int) w);
  }
  public ConcurrentHashMap(Map<? extends K, ? extends V> m) { initial = 16; putAll(m); }
  private static int tableSize(int c) { int n = -1 >>> Integer.numberOfLeadingZeros(c - 1); return n < 0 ? 1 : n >= 1 << 30 ? 1 << 30 : n + 1; }
  private static int spread(Object key) { int h = key.hashCode(); return (h ^ h >>> 16) & 0x7fffffff; }
  @SuppressWarnings("unchecked") private static <K, V> Node<K, V>[] array(int n) { return (Node<K, V>[]) new Node<?, ?>[n]; }
  private static int limit(Node<?, ?>[] t) { return t.length - (t.length >>> 2); }

  private void use(Node<K, V>[] t) { Stage<K, V> s = new Stage<>(t), old = stage; stage = s; table = t; if (old != null) old.next = s; }
  private Node<K, V>[] ready() { if (table == null) use(array(initial == 0 ? 16 : initial)); return table; }
  private static boolean is(Node<?, ?> e, int h, Object k) { return e.hash == h && (e.key == k || k.equals(e.key)); }
  private Node<K, V> find(Object k) {
    int h = spread(k);
    Node<K, V>[] t = table;
    if (t == null) return null;
    for (Node<K, V> e = t[h & t.length - 1]; e != null; e = e.next) if (is(e, h, k)) return e;
    return null;
  }

  private void twice() {
    Node<K, V>[] old = table;
    int n = old.length;
    Node<K, V>[] t = array(n * 2);
    for (int i = 0; i < n; i++) {
      Node<K, V> f = old[i], run = f, lo = null, hi = null;
      if (f == null) continue;
      if (f instanceof Treed) {
        Treed<K, V> a = null, b = null;
        int an = 0, bn = 0;
        for (Node<K, V> p = f; p != null; p = p.next) if ((p.hash & n) == 0) { a = new Treed<>(p, a); if (an++ == 0) lo = a; } else { b = new Treed<>(p, b); if (bn++ == 0) hi = b; }
        t[i] = an <= 6 ? plain(lo) : bn == 0 ? f : grown(lo);
        t[i + n] = bn <= 6 ? plain(hi) : an == 0 ? f : grown(hi);
        continue;
      }
      // The longest tail that stays together is kept as it is; the nodes before it are copied in front, one by one.
      for (Node<K, V> p = f.next; p != null; p = p.next) if ((p.hash & n) != (run.hash & n)) run = p;
      if ((run.hash & n) == 0) lo = run; else hi = run;
      for (Node<K, V> p = f; p != run; p = p.next) if ((p.hash & n) == 0) lo = new Node<>(p.hash, p.key, p.value, lo); else hi = new Node<>(p.hash, p.key, p.value, hi);
      t[i] = lo;
      t[i + n] = hi;
    }
    use(t);
  }
  /** Makes room for so many entries at once, which is often more than they need. */
  private void room(int entries) {
    int c = entries >= 1 << 29 ? 1 << 30 : tableSize(entries + (entries >>> 1) + 1);
    if (table == null) use(array(Math.max(initial, c)));
    while (c > limit(table) && table.length < 1 << 30) twice();
  }
  /** One entry more: grows the table if it is time. */
  private void more() { size++; while (table.length < 1 << 30 && size >= limit(table)) twice(); }

  private static <K, V> Node<K, V> plain(Node<K, V> e) {
    Node<K, V> first = null, last = null;
    for (; e != null; e = e.next) { Node<K, V> n = new Node<>(e.hash, e.key, e.value, null); if (last == null) first = n; else last.next = n; last = n; }
    return first;
  }
  /** Builds the tree of a bin from its entries, in their order. */
  private static <K, V> Node<K, V> grown(Node<K, V> first) {
    Branch root = null;
    for (Node<K, V> e = first; e != null; e = e.next) { Branch b = ((Treed<K, V>) e).b; if (root == null) root = b; else { Branch.add(root, b); root = root.root(); } }
    return first;
  }
  /** Bin i has become long. A small table grows instead. */
  private void plant(int i) {
    Node<K, V>[] t = table;
    if (t.length < 64) { room(t.length << 1); return; }
    if (t[i] == null || t[i] instanceof Treed) return;
    Treed<K, V> first = null, last = null;
    for (Node<K, V> e = t[i]; e != null; e = e.next) { last = new Treed<>(e, last); if (first == null) first = last; }
    t[i] = grown(first);
  }
  private void append(K k, V v) {
    int h = spread(k);
    Node<K, V>[] t = ready();
    int i = h & t.length - 1, n = 1;
    Node<K, V> e = t[i];
    if (e == null) t[i] = new Node<>(h, k, v, null);
    else if (e instanceof Treed) {
      Treed<K, V> f = (Treed<K, V>) e, x = new Treed<>(h, k, v, f);
      Branch.add(f.b.root(), x.b);
      f.prev = x;
      t[i] = x;
    } else {
      for (; e.next != null; e = e.next) n++;
      e.next = new Node<>(h, k, v, null);
      if (n >= 8) plant(i);
    }
    more();
  }
  /** Somebody has gone through a bin until this entry. Java then also looks whether the bin has become long. */
  private void passed(Node<K, V> to, boolean first) {
    Node<K, V>[] t = table;
    int i = to.hash & t.length - 1, n = 1;
    if (t[i] instanceof Treed || first && t[i] == to) return;
    for (Node<K, V> e = t[i]; e != null && e != to; e = e.next) n++;
    if (n >= 8) plant(i);
  }
  /** A new value for a key that is not there: null adds nothing, but Java looks at the bin all the same. */
  private V added(K k, V v) {
    if (v != null) { append(k, v); return v; }
    Node<K, V>[] t = table;
    int i = spread(k) & t.length - 1, n = 0;
    if (t[i] instanceof Treed) return null;
    for (Node<K, V> e = t[i]; e != null; e = e.next) n++;
    if (n >= 8) plant(i);
    return null;
  }
  private void drop(Node<K, V> x) {
    Node<K, V>[] t = table;
    int i = x.hash & t.length - 1;
    size--;
    if (x instanceof Treed) {
      Treed<K, V> e = (Treed<K, V>) x, n = (Treed<K, V>) e.next;
      Branch root = e.b.root();
      if (e.prev == null) t[i] = n; else e.prev.next = n;
      if (n != null) n.prev = e.prev;
      if (t[i] != null) if (root.small()) t[i] = plain(t[i]); else e.b.drop();
      return;
    }
    for (Node<K, V> e = t[i], last = null; e != null; last = e, e = e.next) if (e == x) { if (last == null) t[i] = e.next; else last.next = e.next; return; }
  }

  public int size() { return size; }
  public boolean isEmpty() { return size <= 0; }
  public long mappingCount() { return size; }
  public V get(Object key) { Node<K, V> e = find(key); return e == null ? null : e.value; }
  public V getOrDefault(Object key, V defaultValue) { Node<K, V> e = find(key); return e == null ? defaultValue : e.value; }
  public boolean containsKey(Object key) { return find(key) != null; }
  public boolean containsValue(Object value) { Objects.requireNonNull(value); for (Walk<K, V> i = new Walk<>(this); i.hasNext(); ) if (value.equals(i.entry().value)) return true; return false; }
  public boolean contains(Object value) { return containsValue(value); }
  private synchronized V store(K k, V v, boolean keep) {
    if (k == null || v == null) throw new NullPointerException();
    Node<K, V> e = find(k);
    if (e == null) { append(k, v); return null; }
    V o = e.value;
    if (!keep) e.value = v;
    passed(e, keep);
    return o;
  }
  public V put(K key, V value) { return store(key, value, false); }
  public V putIfAbsent(K key, V value) { return store(key, value, true); }
  public synchronized void putAll(Map<? extends K, ? extends V> m) { room(m.size()); for (Map.Entry<? extends K, ? extends V> e : m.entrySet()) store(e.getKey(), e.getValue(), false); }
  public synchronized V remove(Object key) { Node<K, V> e = find(key); if (e == null) return null; drop(e); return e.value; }
  public synchronized boolean remove(Object key, Object value) { if (key == null) throw new NullPointerException(); if (value == null) return false; Node<K, V> e = find(key); if (e == null || e.value != value && !value.equals(e.value)) return false; drop(e); return true; }
  public synchronized boolean replace(K key, V oldValue, V newValue) { if (key == null || oldValue == null || newValue == null) throw new NullPointerException(); Node<K, V> e = find(key); if (e == null || oldValue != e.value && !oldValue.equals(e.value)) return false; e.value = newValue; return true; }
  public synchronized V replace(K key, V value) { if (key == null || value == null) throw new NullPointerException(); Node<K, V> e = find(key); if (e == null) return null; V o = e.value; e.value = value; return o; }
  public synchronized void replaceAll(BiFunction<? super K, ? super V, ? extends V> function) {
    if (function == null) throw new NullPointerException();
    for (Walk<K, V> i = new Walk<>(this); i.hasNext(); ) { Node<K, V> e = i.entry(); e.value = Objects.requireNonNull(function.apply(e.key, e.value)); }
  }
  public synchronized void clear() { Node<K, V>[] t = table; if (t != null) for (int i = 0; i < t.length; i++) t[i] = null; size = 0; }
  public synchronized V computeIfAbsent(K key, Function<? super K, ? extends V> mappingFunction) {
    if (key == null || mappingFunction == null) throw new NullPointerException();
    Node<K, V> e = find(key);
    if (e != null) { V v = e.value; passed(e, true); return v; }
    ready();
    return added(key, mappingFunction.apply(key));
  }
  public synchronized V computeIfPresent(K key, BiFunction<? super K, ? super V, ? extends V> remappingFunction) {
    if (key == null || remappingFunction == null) throw new NullPointerException();
    ready();
    Node<K, V> e = find(key);
    if (e == null) return null;
    V v = remappingFunction.apply(key, e.value);
    if (v == null) drop(e); else e.value = v;
    return v;
  }
  /** The new value of an entry. Null takes it away. */
  private V change(Node<K, V> e, V v) {
    if (v != null) { e.value = v; passed(e, false); return v; }
    Node<K, V>[] t = table;
    int i = e.hash & t.length - 1, n = 1;
    for (Node<K, V> p = t[i]; p != null && p != e; p = p.next) n++;
    boolean tree = e instanceof Treed;
    drop(e);
    if (!tree && n >= 8) plant(i);
    return null;
  }
  public synchronized V compute(K key, BiFunction<? super K, ? super V, ? extends V> remappingFunction) {
    if (key == null || remappingFunction == null) throw new NullPointerException();
    ready();
    Node<K, V> e = find(key);
    V v = remappingFunction.apply(key, e == null ? null : e.value);
    return e != null ? change(e, v) : added(key, v);
  }
  public synchronized V merge(K key, V value, BiFunction<? super V, ? super V, ? extends V> remappingFunction) {
    if (key == null || value == null || remappingFunction == null) throw new NullPointerException();
    Node<K, V> e = find(key);
    if (e != null) return change(e, remappingFunction.apply(e.value, value));
    append(key, value);
    return value;
  }
  public void forEach(BiConsumer<? super K, ? super V> action) { if (action == null) throw new NullPointerException(); for (Walk<K, V> i = new Walk<>(this); i.hasNext(); ) { Node<K, V> e = i.entry(); action.accept(e.key, e.value); } }

  /** Goes over the table that was there at the start. Where it has grown since, the two bins of the next table that have taken the place of one come right behind each other. */
  private static final class Walk<K, V> {
    private final ConcurrentHashMap<K, V> m;
    private final Stage<K, V> base;
    private int at;
    private Stage<K, V>[] open;
    private int[] bin;
    private int n;
    private Node<K, V> next, last;
    Walk(ConcurrentHashMap<K, V> m) { this.m = m; base = m.stage; advance(); }
    boolean hasNext() { return next != null; }
    Node<K, V> entry() { Node<K, V> e = next; if (e == null) throw new NoSuchElementException(); last = e; advance(); return e; }
    void remove() { if (last == null) throw new IllegalStateException(); m.remove(last.key); last = null; }
    @SuppressWarnings("unchecked") private void advance() {
      Node<K, V> e = next == null ? null : next.next;
      while (e == null) {
        Stage<K, V> s = base;
        int i;
        if (n > 0) { s = open[--n]; i = bin[n]; } else { if (s == null || at == s.bins.length) break; i = at++; }
        for (Stage<K, V> t; (t = s.next) != null; s = t) {
          if (open == null) { open = (Stage<K, V>[]) new Stage<?, ?>[32]; bin = new int[32]; }
          open[n] = t;
          bin[n++] = i + s.bins.length;
        }
        e = s.bins[i];
      }
      next = e;
    }
  }
  private static abstract class Views<K, V, T> implements Iterator<T>, Enumeration<T> {
    final Walk<K, V> w;
    Views(ConcurrentHashMap<K, V> m) { w = new Walk<>(m); }
    public final boolean hasNext() { return w.hasNext(); }
    public final boolean hasMoreElements() { return w.hasNext(); }
    public final T nextElement() { return next(); }
    public final void remove() { w.remove(); }
  }
  private static final class Keys<K, V> extends Views<K, V, K> { Keys(ConcurrentHashMap<K, V> m) { super(m); } public K next() { return w.entry().key; } }
  private static final class Vals<K, V> extends Views<K, V, V> { Vals(ConcurrentHashMap<K, V> m) { super(m); } public V next() { return w.entry().value; } }
  private static final class Entries<K, V> extends Views<K, V, Map.Entry<K, V>> {
    Entries(ConcurrentHashMap<K, V> m) { super(m); }
    public Map.Entry<K, V> next() { Node<K, V> e = w.entry(); return new SimpleEntry<K, V>(e.key, e.value) { public V setValue(V v) { if (v == null) throw new NullPointerException(); w.m.put(e.key, v); return super.setValue(v); } }; }
  }
  public Enumeration<K> keys() { return new Keys<>(this); }
  public Enumeration<V> elements() { return new Vals<>(this); }

  public Set<Map.Entry<K, V>> entrySet() {
    return new AbstractSet<Map.Entry<K, V>>() {
      public int size() { return size; }
      public Iterator<Map.Entry<K, V>> iterator() { return new Entries<>(ConcurrentHashMap.this); }
      public void clear() { ConcurrentHashMap.this.clear(); }
      public boolean contains(Object o) { if (!(o instanceof Map.Entry)) return false; Map.Entry<?, ?> e = (Map.Entry<?, ?>) o; if (e.getKey() == null || e.getValue() == null) return false; V v = get(e.getKey()); return v != null && v.equals(e.getValue()); }
      public boolean remove(Object o) { if (!(o instanceof Map.Entry)) return false; Map.Entry<?, ?> e = (Map.Entry<?, ?>) o; return e.getKey() != null && e.getValue() != null && ConcurrentHashMap.this.remove(e.getKey(), e.getValue()); }
      public boolean add(Map.Entry<K, V> e) { return store(e.getKey(), e.getValue(), false) == null; }
    };
  }
  public Collection<V> values() {
    return new AbstractCollection<V>() {
      public int size() { return size; }
      public Iterator<V> iterator() { return new Vals<>(ConcurrentHashMap.this); }
      public void clear() { ConcurrentHashMap.this.clear(); }
      public boolean contains(Object o) { return containsValue(o); }
    };
  }
  public KeySetView<K, V> keySet() { return new KeySetView<>(this, null); }
  public KeySetView<K, V> keySet(V mappedValue) { if (mappedValue == null) throw new NullPointerException(); return new KeySetView<>(this, mappedValue); }
  public static <T> KeySetView<T, Boolean> newKeySet() { return new KeySetView<>(new ConcurrentHashMap<>(), Boolean.TRUE); }
  public static <T> KeySetView<T, Boolean> newKeySet(int cap) { return new KeySetView<>(new ConcurrentHashMap<>(cap), Boolean.TRUE); }
  /** The keys. Where a value is given for them, one can add some. */
  public static final class KeySetView<K, V> extends AbstractSet<K> implements Set<K>, java.io.Serializable {
    private final ConcurrentHashMap<K, V> map;
    private final V value;
    KeySetView(ConcurrentHashMap<K, V> m, V v) { map = m; value = v; }
    public ConcurrentHashMap<K, V> getMap() { return map; }
    public V getMappedValue() { return value; }
    public int size() { return map.size(); }
    public boolean isEmpty() { return map.isEmpty(); }
    public void clear() { map.clear(); }
    public Iterator<K> iterator() { return new Keys<>(map); }
    public boolean contains(Object o) { return map.containsKey(o); }
    public boolean remove(Object o) { return map.remove(o) != null; }
    public boolean add(K k) { if (value == null) throw new UnsupportedOperationException(); return map.store(k, value, true) == null; }
    public boolean addAll(Collection<? extends K> c) { if (value == null) throw new UnsupportedOperationException(); boolean r = false; for (K k : c) if (map.store(k, value, true) == null) r = true; return r; }
  }
}
