package java.util;

/** A sorted map, kept as a red-black tree of the same shape as in Java: that decides what is compared with what, and so what comes out if a comparator contradicts itself. */
public class TreeMap<K, V> extends AbstractMap<K, V> implements NavigableMap<K, V>, Cloneable, java.io.Serializable {
  private static final class Node<K, V> extends BaseEntry<K, V> {
    K key;
    V value;
    Node<K, V> left, right, up;
    boolean red;
    Node(K k, V v, Node<K, V> up) { key = k; value = v; this.up = up; }
    public K getKey() { return key; }
    public V getValue() { return value; }
    public V setValue(V v) { V o = value; value = v; return o; }
  }
  private final Comparator<? super K> comparator;
  private Node<K, V> root;
  private int size, modCount;

  /** Several threads use this map: see ConcurrentSkipListMap. */
  private final boolean shared;
  protected TreeMap(Comparator<? super K> c, boolean shared) { comparator = c; this.shared = shared; }

  public TreeMap() { comparator = null; shared = false; }
  public TreeMap(Comparator<? super K> c) { comparator = c; shared = false; }
  public TreeMap(Map<? extends K, ? extends V> m) { comparator = null; shared = false; putAll(m); }
  public TreeMap(SortedMap<K, ? extends V> m) { comparator = m.comparator(); shared = false; build(m.size(), m.entrySet().iterator()); }

  @SuppressWarnings("unchecked") private int compare(Object k1, Object k2) { return comparator == null ? ((Comparable<Object>) k1).compareTo(k2) : ((Comparator<Object>) comparator).compare(k1, k2); }
  public Comparator<? super K> comparator() { return comparator; }
  public int size() { return size; }
  private Node<K, V> find(Object k) { if (shared) synchronized (this) { return seek(k); } return seek(k); }
  private Node<K, V> seek(Object k) {
    if (comparator == null) Objects.requireNonNull(k);
    Node<K, V> n = root;
    while (n != null) { int c = compare(k, n.key); if (c == 0) return n; n = c < 0 ? n.left : n.right; }
    return null;
  }
  public boolean containsKey(Object key) { return find(key) != null; }
  public V get(Object key) { Node<K, V> n = find(key); return n == null ? null : n.value; }

  // Where the last search for a new key ended: at this node, on which side of it.
  private transient Node<K, V> spot;
  private transient boolean before;
  /** The node with this key. If there is none, `hang` can put it there. */
  private Node<K, V> place(K k) {
    Node<K, V> n = root;
    spot = null;
    if (n != null && comparator == null) Objects.requireNonNull(k);
    while (n != null) { int c = compare(k, n.key); if (c == 0) return n; spot = n; before = c < 0; n = before ? n.left : n.right; }
    return null;
  }
  private void hang(K k, V v) {
    Node<K, V> up = spot;
    spot = null;
    if (up == null) compare(k, k);
    Node<K, V> n = new Node<>(k, v, up);
    if (up == null) root = n; else { if (before) up.left = n; else up.right = n; grown(n); }
    size++;
    modCount++;
  }
  public V put(K key, V value) { Node<K, V> n = place(key); if (n != null) return n.setValue(value); hang(key, value); return null; }
  public V putIfAbsent(K key, V value) { Node<K, V> n = place(key); if (n == null) { hang(key, value); return null; } V o = n.value; if (o == null) n.value = value; return o; }
  /** A function of the user must leave the map alone. */
  private void same(int mc) { if (mc != modCount) throw new ConcurrentModificationException(); }
  private V change(Node<K, V> n, V v) { if (v == null) delete(n); else n.value = v; return v; }
  public V computeIfAbsent(K key, java.util.function.Function<? super K, ? extends V> mappingFunction) {
    Objects.requireNonNull(mappingFunction);
    Node<K, V> n = place(key), at = spot;
    boolean side = before;
    if (n != null && n.value != null) return n.value;
    int mc = modCount;
    V v = mappingFunction.apply(key);
    same(mc);
    if (n != null) n.value = v; else if (v != null) { spot = at; before = side; hang(key, v); }
    return v;
  }
  public V computeIfPresent(K key, java.util.function.BiFunction<? super K, ? super V, ? extends V> remappingFunction) {
    Objects.requireNonNull(remappingFunction);
    Node<K, V> n = seek(key);
    if (n == null || n.value == null) return null;
    int mc = modCount;
    V v = remappingFunction.apply(key, n.value);
    same(mc);
    return change(n, v);
  }
  public V compute(K key, java.util.function.BiFunction<? super K, ? super V, ? extends V> remappingFunction) {
    Objects.requireNonNull(remappingFunction);
    Node<K, V> n = place(key), at = spot;
    boolean side = before;
    int mc = modCount;
    V v = remappingFunction.apply(key, n == null ? null : n.value);
    same(mc);
    if (n != null) return change(n, v);
    if (v != null) { spot = at; before = side; hang(key, v); }
    return v;
  }
  public V merge(K key, V value, java.util.function.BiFunction<? super V, ? super V, ? extends V> remappingFunction) {
    Objects.requireNonNull(remappingFunction);
    Objects.requireNonNull(value);
    Node<K, V> n = place(key);
    if (n == null) { hang(key, value); return value; }
    if (n.value == null) return n.value = value;
    int mc = modCount;
    V r = remappingFunction.apply(n.value, value);
    same(mc);
    return change(n, r);
  }
  private static boolean red(Node<?, ?> n) { return n != null && n.red; }
  /** The child on the other side comes up. */
  private void turn(Node<K, V> n, boolean toLeft) {
    Node<K, V> c = toLeft ? n.right : n.left, p = n.up;
    if (toLeft) { n.right = c.left; if (c.left != null) c.left.up = n; c.left = n; } else { n.left = c.right; if (c.right != null) c.right.up = n; c.right = n; }
    c.up = p;
    if (p == null) root = c; else if (p.left == n) p.left = c; else p.right = c;
    n.up = c;
  }
  private void grown(Node<K, V> x) {
    x.red = true;
    while (x != root && x.up.red) {
      Node<K, V> p = x.up, g = p.up;
      boolean l = p == g.left;
      Node<K, V> other = l ? g.right : g.left;
      if (red(other)) { p.red = other.red = false; g.red = true; x = g; continue; }
      if (x == (l ? p.right : p.left)) { x = p; turn(x, l); }
      x.up.red = false;
      x.up.up.red = true;
      turn(x.up.up, !l);
    }
    root.red = false;
  }
  /** Takes a node out. If it has two children, it gets the key and the value of the next one, and that one goes. */
  private void delete(Node<K, V> n) {
    modCount++;
    size--;
    if (n.left != null && n.right != null) { Node<K, V> s = next(n, true); n.key = s.key; n.value = s.value; n = s; }
    Node<K, V> c = n.left != null ? n.left : n.right, p = n.up;
    if (c == null) {
      if (p == null) { root = null; return; }
      if (!n.red) shrunk(n);
      p = n.up;
      if (p.left == n) p.left = null; else p.right = null;
      n.up = null;
      return;
    }
    c.up = p;
    if (p == null) root = c; else if (p.left == n) p.left = c; else p.right = c;
    n.left = n.right = n.up = null;
    if (!n.red) shrunk(c);
  }
  /** One black is missing on all ways through this node. */
  private void shrunk(Node<K, V> x) {
    while (x != root && !x.red) {
      Node<K, V> p = x.up;
      boolean l = p.left == x;
      Node<K, V> s = l ? p.right : p.left;
      if (s.red) { s.red = false; p.red = true; turn(p, l); s = l ? p.right : p.left; }
      if (!red(s.left) && !red(s.right)) { s.red = true; x = p; continue; }
      if (!red(l ? s.right : s.left)) { (l ? s.left : s.right).red = false; s.red = true; turn(s, !l); s = l ? p.right : p.left; }
      s.red = p.red;
      p.red = false;
      (l ? s.right : s.left).red = false;
      turn(p, l);
      x = root;
    }
    x.red = false;
  }
  /** The node behind this one, or before it. */
  private static <K, V> Node<K, V> next(Node<K, V> n, boolean up) {
    Node<K, V> r = up ? n.right : n.left;
    if (r != null) { while ((up ? r.left : r.right) != null) r = up ? r.left : r.right; return r; }
    for (r = n.up; r != null && n == (up ? r.right : r.left); r = r.up) n = r;
    return r;
  }
  public V remove(Object key) { Node<K, V> n = seek(key); if (n == null) return null; V v = n.value; delete(n); return v; }
  /** All entries at once, in order: a tree that is full except for its last level, which is red. */
  private void build(int n, Iterator<? extends Entry<? extends K, ? extends V>> it) { size = n; root = build(it, 0, 0, n - 1, 31 - Integer.numberOfLeadingZeros(n + 1), null); }
  private static <K, V> Node<K, V> build(Iterator<? extends Entry<? extends K, ? extends V>> it, int level, int a, int b, int last, Node<K, V> up) {
    if (b < a) return null;
    int mid = a + b >>> 1;
    Node<K, V> n = new Node<>(null, null, up);
    n.left = build(it, level + 1, a, mid - 1, last, n);
    Entry<? extends K, ? extends V> e = it.next();
    n.key = e.getKey();
    n.value = e.getValue();
    n.red = level == last;
    n.right = build(it, level + 1, mid + 1, b, last, n);
    return n;
  }
  /** The same for the elements of a set. */
  @SuppressWarnings("unchecked") void names(Collection<? extends K> c) {
    Iterator<? extends K> i = c.iterator();
    modCount++;
    build(c.size(), new Iterator<Entry<K, V>>() { public boolean hasNext() { return i.hasNext(); } public Entry<K, V> next() { return new SimpleEntry<>(i.next(), (V) Boolean.TRUE); } });
  }
  public void putAll(Map<? extends K, ? extends V> map) {
    if (size == 0 && map instanceof SortedMap && map.size() > 0 && Objects.equals(comparator, ((SortedMap<?, ?>) map).comparator())) { modCount++; build(map.size(), map.entrySet().iterator()); } else super.putAll(map);
  }
  public void forEach(java.util.function.BiConsumer<? super K, ? super V> action) { Objects.requireNonNull(action); int mc = modCount; for (Entry<K, V> e : entrySet()) { action.accept(e.getKey(), e.getValue()); if (!shared && mc != modCount) throw new ConcurrentModificationException(); } }
  public void replaceAll(java.util.function.BiFunction<? super K, ? super V, ? extends V> function) { Objects.requireNonNull(function); int mc = modCount; for (Entry<K, V> e : entrySet()) { e.setValue(function.apply(e.getKey(), e.getValue())); if (mc != modCount) throw new ConcurrentModificationException(); } }
  public void clear() { root = null; size = 0; modCount++; }
  @SuppressWarnings("unchecked") public Object clone() {
    TreeMap<K, V> m;
    try { m = (TreeMap<K, V>) super.clone(); } catch (CloneNotSupportedException e) { throw new InternalError(e); }
    m.root = m.spot = null;
    m.turned = null;
    m.modCount = 0;
    m.build(size, entrySet().iterator());
    return m;
  }

  /** The nearest node below (or above) `k`, or `k` itself if `same`. */
  private Node<K, V> near(Object k, boolean below, boolean same) { if (shared) synchronized (this) { return nearest(k, below, same); } return nearest(k, below, same); }
  private Node<K, V> nearest(Object k, boolean below, boolean same) {
    Node<K, V> n = root, r = null;
    while (n != null) {
      int c = compare(k, n.key);
      if (c == 0 && same) return n;
      if (below ? c > 0 : c < 0) { r = n; n = below ? n.right : n.left; } else n = below ? n.left : n.right;
    }
    return r;
  }
  private Node<K, V> end(boolean first) { if (shared) synchronized (this) { return outermost(first); } return outermost(first); }
  private Node<K, V> outermost(boolean first) { Node<K, V> n = root; if (n != null) while ((first ? n.left : n.right) != null) n = first ? n.left : n.right; return n; }
  private static <K, V> Map.Entry<K, V> export(Node<K, V> n) { return n == null ? null : new SimpleImmutableEntry<>(n); }
  private static <K> K key(Node<K, ?> n) { return n == null ? null : n.key; }
  public Map.Entry<K, V> lowerEntry(K key) { return export(near(key, true, false)); }
  public K lowerKey(K k) { return key(near(k, true, false)); }
  public Map.Entry<K, V> floorEntry(K key) { return export(near(key, true, true)); }
  public K floorKey(K k) { return key(near(k, true, true)); }
  public Map.Entry<K, V> ceilingEntry(K key) { return export(near(key, false, true)); }
  public K ceilingKey(K k) { return key(near(k, false, true)); }
  public Map.Entry<K, V> higherEntry(K key) { return export(near(key, false, false)); }
  public K higherKey(K k) { return key(near(k, false, false)); }
  public Map.Entry<K, V> firstEntry() { return export(end(true)); }
  public Map.Entry<K, V> lastEntry() { return export(end(false)); }
  public K firstKey() { Node<K, V> n = end(true); if (n == null) throw new NoSuchElementException(); return n.key; }
  public K lastKey() { Node<K, V> n = end(false); if (n == null) throw new NoSuchElementException(); return n.key; }
  public Map.Entry<K, V> pollFirstEntry() { return poll(end(true)); }
  public Map.Entry<K, V> pollLastEntry() { return poll(end(false)); }
  private Map.Entry<K, V> poll(Node<K, V> n) { Map.Entry<K, V> e = export(n); if (n != null) delete(n); return e; }

  /** Java's views: what one does to them, one does to the map. `down` turns the order around. */
  private static final class Part<K, V> extends AbstractMap<K, V> implements NavigableMap<K, V>, java.io.Serializable {
    final TreeMap<K, V> m;
    final boolean lows, lowIn, highs, highIn, down; // whether there is a lower limit, and whether it belongs to the view; the same above
    final K low, high;
    Part(TreeMap<K, V> m, boolean lows, K low, boolean lowIn, boolean highs, K high, boolean highIn, boolean down) {
      if (lows && highs) { if (m.compare(low, high) > 0) throw new IllegalArgumentException(m.shared ? "inconsistent range" : "fromKey > toKey"); }
      else { if (lows) m.compare(low, low); if (highs) m.compare(high, high); }
      this.m = m; this.lows = lows; this.low = low; this.lowIn = lowIn; this.highs = highs; this.high = high; this.highIn = highIn; this.down = down;
    }
    private boolean above(Object k) { if (!highs) return false; int c = m.compare(k, high); return c > 0 || c == 0 && !highIn; }
    private boolean below(Object k) { if (!lows) return false; int c = m.compare(k, low); return c < 0 || c == 0 && !lowIn; }
    private boolean in(Object k) { if (m.shared) Objects.requireNonNull(k); return !below(k) && !above(k); }
    private boolean in(Object k, boolean itself) { return itself ? in(k) : (!lows || m.compare(k, low) >= 0) && (!highs || m.compare(high, k) >= 0); }
    private Node<K, V> inside(Node<K, V> n, boolean smaller) { return n == null || (smaller ? below(n.key) : above(n.key)) ? null : n; }
    private Node<K, V> lowest() { return inside(lows ? m.near(low, false, lowIn) : m.end(true), false); }
    private Node<K, V> highest() { return inside(highs ? m.near(high, true, highIn) : m.end(false), true); }
    /** The first one behind the view, or null. */
    private Node<K, V> fence(boolean up) { return up ? highs ? m.near(high, false, !highIn) : null : lows ? m.near(low, true, !lowIn) : null; }
    private Node<K, V> first(boolean up) { return up == down ? highest() : lowest(); }
    private Node<K, V> next(Object k, boolean up, boolean same) {
      boolean smaller = up == down;
      if (smaller ? above(k) : below(k)) return smaller ? highest() : lowest();
      return inside(m.near(k, smaller, same), smaller);
    }
    private transient int count = -1, counted;
    /** Counted again only after the map has changed. */
    public int size() {
      if (!lows && !highs) return m.size();
      if (count >= 0 && counted == m.modCount && !m.shared) return count;
      int n = 0;
      for (Iterator<Entry<K, V>> i = walk(true); i.hasNext(); i.next()) n++;
      counted = m.modCount;
      return count = n;
    }
    public boolean isEmpty() { if (!lows && !highs) return m.size() == 0; Node<K, V> n = lowest(); return n == null || !m.shared && above(n.key); }
    public boolean containsKey(Object k) { return in(k) && m.containsKey(k); }
    public V get(Object k) { return in(k) ? m.get(k) : null; }
    public V put(K k, V v) { if (!in(k)) throw new IllegalArgumentException("key out of range"); return m.put(k, v); }
    public V putIfAbsent(K k, V v) { if (!in(k)) throw new IllegalArgumentException("key out of range"); return m.putIfAbsent(k, v); }
    public V remove(Object k) { return in(k) ? m.remove(k) : null; }
    public void replaceAll(java.util.function.BiFunction<? super K, ? super V, ? extends V> f) {
      if (m.shared) for (Entry<K, V> e : entrySet()) m.put(e.getKey(), Objects.requireNonNull(f.apply(e.getKey(), e.getValue()))); else super.replaceAll(f);
    }
    /** For a key outside of the view the function runs all the same, and only a value is an error. */
    private V outside(V v) { if (v != null) throw new IllegalArgumentException("key out of range"); return null; }
    public V computeIfAbsent(K k, java.util.function.Function<? super K, ? extends V> f) { return in(k) ? m.computeIfAbsent(k, f) : outside(f.apply(k)); }
    public V compute(K k, java.util.function.BiFunction<? super K, ? super V, ? extends V> f) { return in(k) ? m.compute(k, f) : outside(f.apply(k, null)); }
    public V computeIfPresent(K k, java.util.function.BiFunction<? super K, ? super V, ? extends V> f) { return in(k) ? m.computeIfPresent(k, f) : null; }
    public V merge(K k, V v, java.util.function.BiFunction<? super V, ? super V, ? extends V> f) { if (!in(k)) throw new IllegalArgumentException("key out of range"); return m.merge(k, v, f); }
    public Comparator<? super K> comparator() { return down ? Collections.reverseOrder(m.comparator) : m.comparator; }
    private NavigableMap<K, V> part(boolean from, K a, boolean ai, boolean to, K b, boolean bi) {
      if (!m.shared && from && !in(a, ai)) throw new IllegalArgumentException("fromKey out of range");
      if (!m.shared && to && !in(b, bi)) throw new IllegalArgumentException("toKey out of range");
      if (down) { boolean x = from; from = to; to = x; K k = a; a = b; b = k; x = ai; ai = bi; bi = x; }
      if (m.shared) {
        if (from && lows) { int c = m.compare(a, low); if (c < 0 || c == 0 && !lowIn && ai) throw new IllegalArgumentException("key out of range"); }
        if (to && highs) { int c = m.compare(b, high); if (c > 0 || c == 0 && !highIn && bi) throw new IllegalArgumentException("key out of range"); }
      }
      return new Part<>(m, from || lows, from ? a : low, from ? ai : lowIn, to || highs, to ? b : high, to ? bi : highIn, down);
    }
    public NavigableMap<K, V> subMap(K a, boolean ai, K b, boolean bi) { return part(true, a, ai, true, b, bi); }
    public NavigableMap<K, V> headMap(K b, boolean bi) { return part(false, null, false, true, b, bi); }
    public NavigableMap<K, V> tailMap(K a, boolean ai) { return part(true, a, ai, false, null, false); }
    public SortedMap<K, V> subMap(K a, K b) { return subMap(a, true, b, false); }
    public SortedMap<K, V> headMap(K b) { return headMap(b, false); }
    public SortedMap<K, V> tailMap(K a) { return tailMap(a, true); }
    private transient NavigableMap<K, V> turned;
    public NavigableMap<K, V> descendingMap() { if (turned == null) turned = new Part<>(m, lows, low, lowIn, highs, high, highIn, !down); return turned; }
    public Entry<K, V> lowerEntry(K k) { return export(next(k, false, false)); }
    public K lowerKey(K k) { return key(next(k, false, false)); }
    public Entry<K, V> floorEntry(K k) { return export(next(k, false, true)); }
    public K floorKey(K k) { return key(next(k, false, true)); }
    public Entry<K, V> ceilingEntry(K k) { return export(next(k, true, true)); }
    public K ceilingKey(K k) { return key(next(k, true, true)); }
    public Entry<K, V> higherEntry(K k) { return export(next(k, true, false)); }
    public K higherKey(K k) { return key(next(k, true, false)); }
    public Entry<K, V> firstEntry() { return export(first(true)); }
    public Entry<K, V> lastEntry() { return export(first(false)); }
    public K firstKey() { Node<K, V> n = first(true); if (n == null) throw new NoSuchElementException(); return n.key; }
    public K lastKey() { Node<K, V> n = first(false); if (n == null) throw new NoSuchElementException(); return n.key; }
    public Entry<K, V> pollFirstEntry() { return poll(first(true)); }
    public Entry<K, V> pollLastEntry() { return poll(first(false)); }
    private Entry<K, V> poll(Node<K, V> n) { if (!m.shared) return m.poll(n); Entry<K, V> e = export(n); if (n != null) m.remove(n.key); return e; }
    Iterator<Entry<K, V>> walk(boolean up) { return new Walk<>(m, this, up != down); }
    public Set<Entry<K, V>> entrySet() { return new Entries<>(m, this); }
    public NavigableSet<K> navigableKeySet() { return new Names<>(this); }
    public NavigableSet<K> keySet() { return navigableKeySet(); }
    public NavigableSet<K> descendingKeySet() { return descendingMap().navigableKeySet(); }
  }
  /** Goes over a map, or over a view of it, from node to node. If several threads use the map, it looks for the next key instead. */
  private static final class Walk<K, V> implements Iterator<Entry<K, V>> {
    private final TreeMap<K, V> m;
    private final Part<K, V> in;
    private final boolean up;
    private Node<K, V> next, last;
    private final boolean fenced;
    private K fence;
    private int expected;
    Walk(TreeMap<K, V> m, Part<K, V> in, boolean up) {
      this.m = m; this.in = in; this.up = up;
      expected = m.modCount;
      next = in == null ? m.end(up) : up ? in.lowest() : in.highest();
      if (m.shared) next = copy(next);
      Node<K, V> f = in == null || m.shared ? null : in.fence(up);
      fenced = f != null;
      if (fenced) fence = f.key;
    }
    private static <K, V> Node<K, V> copy(Node<K, V> n) { return n == null ? null : new Node<>(n.key, n.value, null); }
    public boolean hasNext() { return next != null && !(fenced && next.key == fence); }
    public Entry<K, V> next() {
      if (!hasNext()) throw new NoSuchElementException();
      last = next;
      if (m.shared) { next = m.near(last.key, !up, false); next = copy(in == null ? next : in.inside(next, !up)); return export(last); }
      if (m.modCount != expected) throw new ConcurrentModificationException();
      next = TreeMap.next(last, up);
      return last;
    }
    public void remove() {
      if (last == null) throw new IllegalStateException();
      if (m.shared) { m.remove(last.key); last = null; return; }
      if (m.modCount != expected) throw new ConcurrentModificationException();
      // Then the next one will be in the node of this one.
      if (up && last.left != null && last.right != null) next = last;
      m.delete(last);
      last = null;
      expected = m.modCount;
    }
  }
  private static final class Entries<K, V> extends AbstractSet<Entry<K, V>> {
    private final TreeMap<K, V> m;
    private final Part<K, V> in;
    Entries(TreeMap<K, V> m, Part<K, V> in) { this.m = m; this.in = in; }
    public int size() { return in == null ? m.size() : in.size(); }
    public boolean isEmpty() { return in == null ? m.size() == 0 : in.isEmpty(); }
    public Iterator<Entry<K, V>> iterator() { return in == null ? new Walk<>(m, null, true) : in.walk(true); }
    public void clear() { if (in == null) m.clear(); else super.clear(); }
    public boolean contains(Object o) { return o instanceof Entry && has((Entry<?, ?>) o); }
    private boolean has(Entry<?, ?> e) { Object k = e.getKey(); if (in != null && !in.in(k)) return false; Node<K, V> n = m.find(k); return n != null && Objects.equals(n.value, e.getValue()); }
    public boolean remove(Object o) {
      if (!(o instanceof Entry)) return false;
      Entry<?, ?> e = (Entry<?, ?>) o;
      if (in != null && !in.in(e.getKey())) return false;
      Node<K, V> n = m.find(e.getKey());
      if (n == null || !Objects.equals(n.value, e.getValue())) return false;
      if (m.shared) m.remove(e.getKey()); else m.delete(n);
      return true;
    }
  }
  /** The keys of a sorted map. */
  private static final class Names<K> extends AbstractSet<K> implements NavigableSet<K> {
    private final NavigableMap<K, ?> m;
    Names(NavigableMap<K, ?> m) { this.m = m; }
    private static <K, V> Iterator<K> names(NavigableMap<K, V> m, boolean up) { return new HashMap.Keys<>(m instanceof TreeMap ? ((TreeMap<K, V>) m).walk(up) : ((Part<K, V>) m).walk(up)); }
    public Iterator<K> iterator() { return names(m, true); }
    public Iterator<K> descendingIterator() { return names(m, false); }
    public int size() { return m.size(); }
    public boolean isEmpty() { return m.isEmpty(); }
    public boolean contains(Object o) { return m.containsKey(o); }
    public void clear() { m.clear(); }
    public boolean remove(Object o) { int n = m.size(); m.remove(o); return m.size() != n; }
    public Comparator<? super K> comparator() { return m.comparator(); }
    public K lower(K k) { return m.lowerKey(k); }
    public K floor(K k) { return m.floorKey(k); }
    public K ceiling(K k) { return m.ceilingKey(k); }
    public K higher(K k) { return m.higherKey(k); }
    public K first() { return m.firstKey(); }
    public K last() { return m.lastKey(); }
    public K pollFirst() { Entry<K, ?> e = m.pollFirstEntry(); return e == null ? null : e.getKey(); }
    public K pollLast() { Entry<K, ?> e = m.pollLastEntry(); return e == null ? null : e.getKey(); }
    public NavigableSet<K> descendingSet() { return new Names<>(m.descendingMap()); }
    public NavigableSet<K> subSet(K a, boolean ai, K b, boolean bi) { return new Names<>(m.subMap(a, ai, b, bi)); }
    public NavigableSet<K> headSet(K b, boolean bi) { return new Names<>(m.headMap(b, bi)); }
    public NavigableSet<K> tailSet(K a, boolean ai) { return new Names<>(m.tailMap(a, ai)); }
    public SortedSet<K> subSet(K a, K b) { return subSet(a, true, b, false); }
    public SortedSet<K> headSet(K b) { return headSet(b, false); }
    public SortedSet<K> tailSet(K a) { return tailSet(a, true); }
  }
  public NavigableMap<K, V> subMap(K fromKey, boolean ai, K toKey, boolean bi) { return new Part<>(this, true, fromKey, ai, true, toKey, bi, false); }
  public NavigableMap<K, V> headMap(K toKey, boolean bi) { return new Part<>(this, false, null, true, true, toKey, bi, false); }
  public NavigableMap<K, V> tailMap(K fromKey, boolean ai) { return new Part<>(this, true, fromKey, ai, false, null, true, false); }
  public SortedMap<K, V> subMap(K fromKey, K toKey) { return subMap(fromKey, true, toKey, false); }
  public SortedMap<K, V> headMap(K toKey) { return headMap(toKey, false); }
  public SortedMap<K, V> tailMap(K fromKey) { return tailMap(fromKey, true); }
  private transient NavigableMap<K, V> turned;
  public NavigableMap<K, V> descendingMap() { if (turned == null) turned = new Part<>(this, false, null, true, false, null, true, true); return turned; }
  public NavigableSet<K> navigableKeySet() { return new Names<>(this); }
  public NavigableSet<K> keySet() { return navigableKeySet(); }
  public NavigableSet<K> descendingKeySet() { return descendingMap().navigableKeySet(); }

  Iterator<Entry<K, V>> walk(boolean up) { return new Walk<>(this, null, up); }
  public Set<Entry<K, V>> entrySet() { return new Entries<>(this, null); }
  private void writeObject(java.io.ObjectOutputStream s) throws java.io.IOException { s.defaultWriteObject(); s.writeInt(size); for (Entry<K, V> e : entrySet()) { s.writeObject(e.getKey()); s.writeObject(e.getValue()); } }
  @SuppressWarnings("unchecked") private void readObject(java.io.ObjectInputStream s) throws java.io.IOException, ClassNotFoundException { s.defaultReadObject(); for (int n = s.readInt(); n > 0; n--) { K k = (K) s.readObject(); put(k, (V) s.readObject()); } }
}
