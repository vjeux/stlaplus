package java.util;

/** A sorted map, kept as a balanced (AVL) tree. */
public class TreeMap<K, V> extends AbstractMap<K, V> implements NavigableMap<K, V>, Cloneable, java.io.Serializable {
  private static final class Node<K, V> extends BaseEntry<K, V> {
    K key;
    V value;
    Node<K, V> left, right;
    int height = 1;
    Node(K k, V v) { key = k; value = v; }
    public K getKey() { return key; }
    public V getValue() { return value; }
    public V setValue(V v) { V o = value; value = v; return o; }
  }
  private final Comparator<? super K> comparator;
  private Node<K, V> root;
  private int size, modCount;
  private Node<K, V> found; // the node put, remove or poll was about

  public TreeMap() { comparator = null; }
  public TreeMap(Comparator<? super K> c) { comparator = c; }
  public TreeMap(Map<? extends K, ? extends V> m) { comparator = null; putAll(m); }
  public TreeMap(SortedMap<K, ? extends V> m) { comparator = m.comparator(); putAll(m); }

  @SuppressWarnings("unchecked") private int compare(Object a, Object b) { return comparator == null ? ((Comparable<Object>) a).compareTo(b) : ((Comparator<Object>) comparator).compare(a, b); }
  public Comparator<? super K> comparator() { return comparator; }
  public int size() { return size; }
  private Node<K, V> find(Object k) {
    if (comparator == null) Objects.requireNonNull(k);
    Node<K, V> n = root;
    while (n != null) { int c = compare(k, n.key); if (c == 0) return n; n = c < 0 ? n.left : n.right; }
    return null;
  }
  public boolean containsKey(Object k) { return find(k) != null; }
  public V get(Object k) { Node<K, V> n = find(k); return n == null ? null : n.value; }

  private static int height(Node<?, ?> n) { return n == null ? 0 : n.height; }
  private static <K, V> Node<K, V> left(Node<K, V> n) { Node<K, V> r = n.right; n.right = r.left; r.left = n; update(n); update(r); return r; }
  private static <K, V> Node<K, V> right(Node<K, V> n) { Node<K, V> l = n.left; n.left = l.right; l.right = n; update(n); update(l); return l; }
  private static void update(Node<?, ?> n) { n.height = Math.max(height(n.left), height(n.right)) + 1; }
  private static <K, V> Node<K, V> balance(Node<K, V> n) {
    update(n);
    int d = height(n.left) - height(n.right);
    if (d > 1) { if (height(n.left.left) < height(n.left.right)) n.left = left(n.left); return right(n); }
    if (d < -1) { if (height(n.right.right) < height(n.right.left)) n.right = right(n.right); return left(n); }
    return n;
  }
  private Node<K, V> insert(Node<K, V> n, K k, V v) {
    if (n == null) { found = null; size++; modCount++; return new Node<>(k, v); }
    int c = compare(k, n.key);
    if (c == 0) { found = n; return n; }
    if (c < 0) n.left = insert(n.left, k, v); else n.right = insert(n.right, k, v);
    return found == null ? balance(n) : n;
  }
  public V put(K k, V v) {
    if (root == null) compare(k, k);
    if (comparator == null) Objects.requireNonNull(k);
    root = insert(root, k, v);
    Node<K, V> n = found;
    found = null;
    return n == null ? null : n.setValue(v);
  }
  private Node<K, V> delete(Node<K, V> n, Object k) {
    if (n == null) return null;
    int c = compare(k, n.key);
    if (c < 0) n.left = delete(n.left, k);
    else if (c > 0) n.right = delete(n.right, k);
    else {
      found = n;
      if (n.left == null) return n.right;
      if (n.right == null) return n.left;
      Node<K, V> s = n.right;
      while (s.left != null) s = s.left;
      s.right = deleteFirst(n.right);
      s.left = n.left;
      return balance(s);
    }
    return found == null ? n : balance(n);
  }
  private Node<K, V> deleteFirst(Node<K, V> n) { if (n.left == null) return n.right; n.left = deleteFirst(n.left); return balance(n); }
  public V remove(Object k) {
    if (comparator == null) Objects.requireNonNull(k);
    found = null;
    root = delete(root, k);
    Node<K, V> n = found;
    found = null;
    if (n == null) return null;
    size--;
    modCount++;
    return n.value;
  }
  public void clear() { root = null; size = 0; modCount++; }
  public Object clone() { TreeMap<K, V> m = new TreeMap<>(comparator); m.putAll(this); return m; }

  /** The nearest node below (or above) `k`, or `k` itself if `same`. */
  private Node<K, V> near(Object k, boolean below, boolean same) {
    Node<K, V> n = root, r = null;
    while (n != null) {
      int c = compare(k, n.key);
      if (c == 0 && same) return n;
      if (below ? c > 0 : c < 0) { r = n; n = below ? n.right : n.left; } else n = below ? n.left : n.right;
    }
    return r;
  }
  private Node<K, V> end(boolean first) { Node<K, V> n = root; if (n != null) while ((first ? n.left : n.right) != null) n = first ? n.left : n.right; return n; }
  private static <K, V> Map.Entry<K, V> export(Node<K, V> n) { return n == null ? null : new SimpleImmutableEntry<>(n); }
  private static <K> K key(Node<K, ?> n) { return n == null ? null : n.key; }
  public Map.Entry<K, V> lowerEntry(K k) { return export(near(k, true, false)); }
  public K lowerKey(K k) { return key(near(k, true, false)); }
  public Map.Entry<K, V> floorEntry(K k) { return export(near(k, true, true)); }
  public K floorKey(K k) { return key(near(k, true, true)); }
  public Map.Entry<K, V> ceilingEntry(K k) { return export(near(k, false, true)); }
  public K ceilingKey(K k) { return key(near(k, false, true)); }
  public Map.Entry<K, V> higherEntry(K k) { return export(near(k, false, false)); }
  public K higherKey(K k) { return key(near(k, false, false)); }
  public Map.Entry<K, V> firstEntry() { return export(end(true)); }
  public Map.Entry<K, V> lastEntry() { return export(end(false)); }
  public K firstKey() { Node<K, V> n = end(true); if (n == null) throw new NoSuchElementException(); return n.key; }
  public K lastKey() { Node<K, V> n = end(false); if (n == null) throw new NoSuchElementException(); return n.key; }
  public Map.Entry<K, V> pollFirstEntry() { Map.Entry<K, V> e = firstEntry(); if (e != null) remove(e.getKey()); return e; }
  public Map.Entry<K, V> pollLastEntry() { Map.Entry<K, V> e = lastEntry(); if (e != null) remove(e.getKey()); return e; }

  /** Copies, not views: nothing in the tools writes through them. */
  private NavigableMap<K, V> part(boolean from, K a, boolean ai, boolean to, K b, boolean bi) {
    TreeMap<K, V> m = new TreeMap<>(comparator);
    for (Node<K, V> n = from ? near(a, false, ai) : end(true); n != null; n = near(n.key, false, false)) {
      if (to) { int c = compare(n.key, b); if (c > 0 || c == 0 && !bi) break; }
      m.put(n.key, n.value);
    }
    return m;
  }
  public NavigableMap<K, V> subMap(K a, boolean ai, K b, boolean bi) { if (compare(a, b) > 0) throw new IllegalArgumentException("fromKey > toKey"); return part(true, a, ai, true, b, bi); }
  public NavigableMap<K, V> headMap(K b, boolean bi) { return part(false, null, false, true, b, bi); }
  public NavigableMap<K, V> tailMap(K a, boolean ai) { return part(true, a, ai, false, null, false); }
  public SortedMap<K, V> subMap(K a, K b) { return subMap(a, true, b, false); }
  public SortedMap<K, V> headMap(K b) { return headMap(b, false); }
  public SortedMap<K, V> tailMap(K a) { return tailMap(a, true); }
  public NavigableMap<K, V> descendingMap() { TreeMap<K, V> m = new TreeMap<>((a, b) -> compare(b, a)); m.putAll(this); return m; }

  Iterator<Entry<K, V>> walk(boolean up) {
    return new Iterator<Entry<K, V>>() {
      private Node<K, V> next = end(up), last;
      private int expected = modCount;
      public boolean hasNext() { return next != null; }
      public Entry<K, V> next() {
        if (next == null) throw new NoSuchElementException();
        if (modCount != expected) throw new ConcurrentModificationException();
        last = next;
        next = near(last.key, !up, false);
        return last;
      }
      public void remove() {
        if (last == null) throw new IllegalStateException();
        if (modCount != expected) throw new ConcurrentModificationException();
        TreeMap.this.remove(last.key);
        last = null;
        expected = modCount;
      }
    };
  }
  public Set<Entry<K, V>> entrySet() {
    return new AbstractSet<Entry<K, V>>() {
      public int size() { return size; }
      public Iterator<Entry<K, V>> iterator() { return walk(true); }
      public void clear() { TreeMap.this.clear(); }
    };
  }
  private void writeObject(java.io.ObjectOutputStream o) throws java.io.IOException { o.defaultWriteObject(); o.writeInt(size); for (Entry<K, V> e : entrySet()) { o.writeObject(e.getKey()); o.writeObject(e.getValue()); } }
  @SuppressWarnings("unchecked") private void readObject(java.io.ObjectInputStream i) throws java.io.IOException, ClassNotFoundException { i.defaultReadObject(); for (int n = i.readInt(); n > 0; n--) { K k = (K) i.readObject(); put(k, (V) i.readObject()); } }
}
