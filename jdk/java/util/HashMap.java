package java.util;

import java.util.function.BiConsumer;
import java.util.function.BiFunction;
import java.util.function.Function;

/**
 * A hash table whose iteration order is that of OpenJDK's HashMap: power-of-two tables, bins in order of
 * insertion, except that computeIfAbsent, compute and merge add at the front, and grow before they add.
 * A bin with more than eight entries gets a tree beside it. Its root is the first entry, and new ones come behind the one that they hang on.
 */
public class HashMap<K, V> extends AbstractMap<K, V> implements Map<K, V>, Cloneable, java.io.Serializable {
  static class Node<K, V> extends BaseEntry<K, V> {
    final int hash;
    final K key;
    V value;
    Node<K, V> next;
    Node(int hash, K key, V value, Node<K, V> next) { this.hash = hash; this.key = key; this.value = value; this.next = next; }
    public final K getKey() { return key; }
    public final V getValue() { return value; }
    public final V setValue(V v) { V o = value; value = v; return o; }
  }

  /** An entry of a bin with a tree. */
  static final class Treed<K, V> extends Node<K, V> {
    final Branch b;
    Treed<K, V> prev;
    Treed(int hash, K key, V value, Node<K, V> next) { super(hash, key, value, next); b = new Branch(hash, key, this); }
  }
  /** Whether bins get trees: they only change the order, so a map with an order of its own does without. */
  boolean trees() { return true; }
  /** The bin has become long. A small table grows instead. */
  private void plant(int i) {
    if (table.length < 64) { resize(); return; }
    if (!trees()) return;
    Treed<K, V> first = null, last = null;
    for (Node<K, V> e = table[i]; e != null; e = e.next) {
      Treed<K, V> t = new Treed<>(e.hash, e.key, e.value, null);
      if (last == null) first = t; else { last.next = t; t.prev = last; }
      last = t;
    }
    table[i] = first;
    grown(i);
  }
  /** Builds the tree of a bin from its entries, in their order. */
  private void grown(int i) {
    Branch root = null;
    for (Node<K, V> e = table[i]; e != null; e = e.next) { Branch b = ((Treed<K, V>) e).b; b.up = b.left = b.right = null; b.red = false; if (root == null) root = b; else { Branch.add(root, b); root = root.root(); } }
    first(i, root);
  }
  @SuppressWarnings("unchecked") private void first(int i, Branch root) {
    Treed<K, V> r = (Treed<K, V>) root.node, f = (Treed<K, V>) table[i], n = (Treed<K, V>) r.next;
    if (r == f) return;
    if (n != null) n.prev = r.prev;
    if (r.prev != null) r.prev.next = n;
    f.prev = r;
    r.next = f;
    r.prev = null;
    table[i] = r;
  }
  @SuppressWarnings("unchecked") private void hang(int i, int h, K k, V v) {
    Treed<K, V> x = new Treed<>(h, k, v, null), p = (Treed<K, V>) Branch.add(((Treed<K, V>) table[i]).b.root(), x.b).node, n = (Treed<K, V>) p.next;
    x.next = n;
    x.prev = p;
    p.next = x;
    if (n != null) n.prev = x;
    first(i, x.b.root());
  }
  private void cut(int i, Treed<K, V> e, boolean move) {
    Branch root = e.b.root();
    Treed<K, V> n = (Treed<K, V>) e.next;
    if (e.prev == null) table[i] = n; else e.prev.next = n;
    if (n != null) n.prev = e.prev;
    if (table[i] == null) return;
    if (move && root.small()) { table[i] = plain(table[i]); return; }
    root = e.b.drop();
    if (move) first(i, root);
  }
  private static <K, V> Node<K, V> plain(Node<K, V> e) {
    Node<K, V> first = null, last = null;
    for (; e != null; e = e.next) { Node<K, V> n = new Node<>(e.hash, e.key, e.value, null); if (last == null) first = n; else last.next = n; last = n; }
    return first;
  }

  Node<K, V>[] table;
  int size, modCount, threshold;
  float loadFactor;

  public HashMap() { loadFactor = 0.75f; }
  public HashMap(int cap) { this(cap, 0.75f); }
  public HashMap(int cap, float load) {
    if (cap < 0) throw new IllegalArgumentException("Illegal initial capacity: " + cap);
    if (load <= 0 || Float.isNaN(load)) throw new IllegalArgumentException("Illegal load factor: " + load);
    loadFactor = load;
    threshold = sizeFor(Math.min(cap, 1 << 30));
  }
  public HashMap(Map<? extends K, ? extends V> m) { loadFactor = 0.75f; fill(m); }
  public static <K, V> HashMap<K, V> newHashMap(int n) { return new HashMap<>(capacityFor(n)); }
  static int capacityFor(int n) { return (int) Math.ceil(n / 0.75); }

  static int hash(Object k) { int h; return k == null ? 0 : (h = k.hashCode()) ^ h >>> 16; }
  static int sizeFor(int cap) { int n = -1 >>> Integer.numberOfLeadingZeros(cap - 1); return n < 0 ? 1 : n >= 1 << 30 ? 1 << 30 : n + 1; }

  final void fill(Map<? extends K, ? extends V> m) {
    int s = m.size();
    if (s <= 0) return;
    if (table == null) {
      double want = Math.ceil(s / (double) loadFactor);
      int t = want < 1 << 30 ? (int) want : 1 << 30;
      if (t > threshold) threshold = sizeFor(t);
    } else while (s > threshold && table.length < 1 << 30) resize();
    for (Entry<? extends K, ? extends V> e : m.entrySet()) store(hash(e.getKey()), e.getKey(), e.getValue(), false);
  }

  public int size() { return size; }
  public boolean isEmpty() { return size == 0; }
  final Node<K, V> find(Object k) {
    Node<K, V>[] t = table;
    if (t == null) return null;
    int h = hash(k);
    for (Node<K, V> e = t[h & t.length - 1]; e != null; e = e.next) if (e.hash == h && (e.key == k || k != null && k.equals(e.key))) return e;
    return null;
  }
  public V get(Object k) { Node<K, V> e = find(k); if (e == null) return null; touched(e); return e.value; }
  public V getOrDefault(Object k, V d) { Node<K, V> e = find(k); if (e == null) return d; touched(e); return e.value; }
  public boolean containsKey(Object k) { return find(k) != null; }
  public V put(K k, V v) { return store(hash(k), k, v, false); }
  public V putIfAbsent(K k, V v) { return store(hash(k), k, v, true); }

  final V store(int h, K k, V v, boolean keep) {
    Node<K, V>[] t = table;
    if (t == null) t = resize();
    int i = h & t.length - 1;
    Node<K, V> last = null;
    int n = 0;
    for (Node<K, V> e = t[i]; e != null; last = e, e = e.next, n++) {
      if (e.hash != h || e.key != k && (k == null || !k.equals(e.key))) continue;
      V o = e.value;
      if (!keep || o == null) e.value = v;
      touched(e);
      return o;
    }
    if (last instanceof Treed) hang(i, h, k, v);
    else { Node<K, V> x = make(h, k, v, null); if (last == null) t[i] = x; else last.next = x; if (n > 7) plant(i); }
    modCount++;
    if (++size > threshold) resize();
    added();
    return null;
  }

  @SuppressWarnings("unchecked") final Node<K, V>[] resize() {
    Node<K, V>[] old = table;
    int cap = old == null ? 0 : old.length, limit = threshold, newCap, newLimit = 0;
    if (cap > 0) {
      if (cap >= 1 << 30) { threshold = Integer.MAX_VALUE; return old; }
      newCap = cap << 1;
      if (newCap < 1 << 30 && cap >= 16) newLimit = limit << 1;
    } else if (limit > 0) newCap = limit;
    else { newCap = 16; newLimit = 12; }
    if (newLimit == 0) { float f = newCap * loadFactor; newLimit = newCap < 1 << 30 && f < 1 << 30 ? (int) f : Integer.MAX_VALUE; }
    threshold = newLimit;
    Node<K, V>[] t = (Node<K, V>[]) new Node<?, ?>[newCap];
    table = t;
    // Both halves of a bin keep their order.
    for (int i = 0; i < cap; i++) {
      Node<K, V> lo = null, hi = null, next;
      int a = 0, b = 0;
      for (Node<K, V> e = old[i]; e != null; e = next) {
        next = e.next;
        e.next = null;
        if ((e.hash & cap) == 0) { if (lo == null) t[i] = e; else lo.next = e; lo = e; a++; }
        else { if (hi == null) t[i + cap] = e; else hi.next = e; hi = e; b++; }
      }
      // A single one moves as it is, also if it has a tree.
      if (old[i] instanceof Treed && a + b > 1) { half(i, a, b); half(i + cap, b, a); }
    }
    return t;
  }

  /** One half of a bin with a tree, with `n` entries, and `other` in the other half. */
  private void half(int i, int n, int other) {
    if (n == 0) return;
    if (n <= 6) { table[i] = plain(table[i]); return; }
    Treed<K, V> last = null;
    for (Node<K, V> e = table[i]; e != null; e = e.next) { Treed<K, V> t = (Treed<K, V>) e; t.prev = last; last = t; }
    if (other > 0) grown(i);
  }

  public void putAll(Map<? extends K, ? extends V> m) { fill(m); }
  public V remove(Object k) { Node<K, V> e = drop(hash(k), k, null, false); return e == null ? null : e.value; }
  public boolean remove(Object k, Object v) { return drop(hash(k), k, v, true) != null; }
  final Node<K, V> drop(int h, Object k, Object v, boolean match) { return drop(h, k, v, match, true); }
  /** An iterator must not `move` the entries that are left. */
  final Node<K, V> drop(int h, Object k, Object v, boolean match, boolean move) {
    Node<K, V>[] t = table;
    if (t == null) return null;
    int i = h & t.length - 1;
    Node<K, V> last = null;
    for (Node<K, V> e = t[i]; e != null; last = e, e = e.next) {
      if (e.hash != h || e.key != k && (k == null || !k.equals(e.key))) continue;
      if (match && e.value != v && (v == null || !v.equals(e.value))) return null;
      if (e instanceof Treed) cut(i, (Treed<K, V>) e, move); else if (last == null) t[i] = e.next; else last.next = e.next;
      modCount++;
      size--;
      dropped(e);
      return e;
    }
    return null;
  }
  public void clear() { modCount++; if (table != null && size > 0) { size = 0; for (int i = 0; i < table.length; i++) table[i] = null; } }
  public boolean containsValue(Object v) { if (table != null) for (Node<K, V> b : table) for (Node<K, V> e = b; e != null; e = e.next) if (e.value == v || v != null && v.equals(e.value)) return true; return false; }

  /** Adds in front of the bin, after growing the table if it is already too full. */
  private void addFirst(int h, K k, V v) {
    int i = h & table.length - 1;
    if (table[i] instanceof Treed) hang(i, h, k, v);
    else {
      Node<K, V> x = table[i] = make(h, k, v, table[i]);
      int n = 0;
      while ((x = x.next) != null) n++;
      if (n > 6) plant(i);
    }
    modCount++;
    size++;
    added();
  }
  public V computeIfAbsent(K k, Function<? super K, ? extends V> f) {
    Objects.requireNonNull(f);
    if (size > threshold || table == null) resize();
    Node<K, V> e = find(k);
    if (e != null && e.value != null) { touched(e); return e.value; }
    int mc = modCount;
    V v = f.apply(k);
    if (mc != modCount) throw new ConcurrentModificationException();
    if (v == null) return null;
    if (e != null) { e.value = v; touched(e); return v; }
    addFirst(hash(k), k, v);
    return v;
  }
  public V computeIfPresent(K k, BiFunction<? super K, ? super V, ? extends V> f) {
    Objects.requireNonNull(f);
    Node<K, V> e = find(k);
    if (e == null || e.value == null) return null;
    int mc = modCount;
    V v = f.apply(k, e.value);
    if (mc != modCount) throw new ConcurrentModificationException();
    if (v != null) { e.value = v; touched(e); } else drop(e.hash, k, null, false);
    return v;
  }
  public V compute(K k, BiFunction<? super K, ? super V, ? extends V> f) {
    Objects.requireNonNull(f);
    if (size > threshold || table == null) resize();
    Node<K, V> e = find(k);
    int mc = modCount;
    V v = f.apply(k, e == null ? null : e.value);
    if (mc != modCount) throw new ConcurrentModificationException();
    if (e != null) { if (v != null) { e.value = v; touched(e); } else drop(e.hash, k, null, false); }
    else if (v != null) addFirst(hash(k), k, v);
    return v;
  }
  public V merge(K k, V v, BiFunction<? super V, ? super V, ? extends V> f) {
    if (v == null || f == null) throw new NullPointerException();
    if (size > threshold || table == null) resize();
    Node<K, V> e = find(k);
    if (e == null) { addFirst(hash(k), k, v); return v; }
    V r = v;
    if (e.value != null) {
      int mc = modCount;
      r = f.apply(e.value, v);
      if (mc != modCount) throw new ConcurrentModificationException();
    }
    if (r != null) { e.value = r; touched(e); } else drop(e.hash, k, null, false);
    return r;
  }
  public boolean replace(K k, V a, V b) { Node<K, V> e = find(k); if (e == null || e.value != a && (e.value == null || !e.value.equals(a))) return false; e.value = b; touched(e); return true; }
  public V replace(K k, V v) { Node<K, V> e = find(k); if (e == null) return null; V o = e.value; e.value = v; touched(e); return o; }
  public void forEach(BiConsumer<? super K, ? super V> f) {
    Objects.requireNonNull(f);
    int mc = modCount;
    for (Iterator<Entry<K, V>> i = entries(); i.hasNext(); ) { Entry<K, V> e = i.next(); f.accept(e.getKey(), e.getValue()); }
    if (modCount != mc) throw new ConcurrentModificationException();
  }

  // What LinkedHashMap adds.
  Node<K, V> make(int h, K k, V v, Node<K, V> next) { return new Node<>(h, k, v, next); }
  void touched(Node<K, V> e) {}
  void added() {}
  void dropped(Node<K, V> e) {}
  Iterator<Entry<K, V>> entries() { return new Walk<>(this); }
  Iterator<K> keys() { return new Keys<>(entries()); }
  Iterator<V> vals() { return new Vals<>(entries()); }

  public Object clone() { HashMap<K, V> m = new HashMap<>(16, loadFactor); m.threshold = 0; m.fill(this); return m; }

  static final class Walk<K, V> implements Iterator<Entry<K, V>> {
    private final HashMap<K, V> m;
    private Node<K, V> next, last;
    private int expected, at;
    Walk(HashMap<K, V> m) { this.m = m; expected = m.modCount; if (m.table != null && m.size > 0) advance(); }
    private void advance() { Node<K, V>[] t = m.table; while (at < t.length && (next = t[at++]) == null) { } }
    public boolean hasNext() { return next != null; }
    public Entry<K, V> next() {
      if (m.modCount != expected) throw new ConcurrentModificationException();
      Node<K, V> e = next;
      if (e == null) throw new NoSuchElementException();
      last = e;
      if ((next = e.next) == null) advance();
      return e;
    }
    public void remove() {
      if (last == null) throw new IllegalStateException();
      if (m.modCount != expected) throw new ConcurrentModificationException();
      m.drop(last.hash, last.key, null, false, false);
      last = null;
      expected = m.modCount;
    }
  }
  static final class Keys<K, V> implements Iterator<K> {
    private final Iterator<Entry<K, V>> i;
    Keys(Iterator<Entry<K, V>> i) { this.i = i; }
    public boolean hasNext() { return i.hasNext(); }
    public K next() { return i.next().getKey(); }
    public void remove() { i.remove(); }
  }
  static final class Vals<K, V> implements Iterator<V> {
    private final Iterator<Entry<K, V>> i;
    Vals(Iterator<Entry<K, V>> i) { this.i = i; }
    public boolean hasNext() { return i.hasNext(); }
    public V next() { return i.next().getValue(); }
    public void remove() { i.remove(); }
  }

  public Set<K> keySet() {
    return new AbstractSet<K>() {
      public int size() { return size; }
      public void clear() { HashMap.this.clear(); }
      public Iterator<K> iterator() { return keys(); }
      public boolean contains(Object o) { return containsKey(o); }
      public boolean remove(Object k) { return drop(hash(k), k, null, false) != null; }
    };
  }
  public Collection<V> values() {
    return new AbstractCollection<V>() {
      public int size() { return size; }
      public void clear() { HashMap.this.clear(); }
      public Iterator<V> iterator() { return vals(); }
      public boolean contains(Object o) { return containsValue(o); }
    };
  }
  public Set<Entry<K, V>> entrySet() {
    return new AbstractSet<Entry<K, V>>() {
      public int size() { return size; }
      public void clear() { HashMap.this.clear(); }
      public Iterator<Entry<K, V>> iterator() { return entries(); }
      public boolean contains(Object o) { if (!(o instanceof Entry)) return false; Node<K, V> e = find(((Entry<?, ?>) o).getKey()); return e != null && e.equals(o); }
      public boolean remove(Object o) { if (!(o instanceof Entry)) return false; Entry<?, ?> e = (Entry<?, ?>) o; return drop(hash(e.getKey()), e.getKey(), e.getValue(), true) != null; }
    };
  }
  private void writeObject(java.io.ObjectOutputStream o) throws java.io.IOException {
    o.defaultWriteObject();
    o.writeInt(table != null ? table.length : threshold > 0 ? threshold : 16);
    o.writeInt(size);
    for (Entry<K, V> e : entrySet()) { o.writeObject(e.getKey()); o.writeObject(e.getValue()); }
  }
  @SuppressWarnings("unchecked") private void readObject(java.io.ObjectInputStream i) throws java.io.IOException, ClassNotFoundException {
    java.io.ObjectInputStream.GetField f = i.readFields();
    float l = f.get("loadFactor", 0.75f);
    if (l <= 0 || Float.isNaN(l)) throw new java.io.InvalidObjectException("Illegal load factor: " + l);
    loadFactor = Math.min(Math.max(0.25f, l), 4f);
    i.readInt();
    int n = i.readInt();
    if (n < 0) throw new java.io.InvalidObjectException("Illegal mappings count: " + n);
    if (n == 0) return;
    float want = n / loadFactor + 1f;
    threshold = want < 16 ? 16 : want >= 1 << 30 ? 1 << 30 : sizeFor((int) want);
    for (; n > 0; n--) { K k = (K) i.readObject(); V v = (V) i.readObject(); store(hash(k), k, v, false); }
  }
}
