package java.util;

/** A hash table whose iteration order is that of OpenJDK's: from the last bin to the first, newest entry of a bin first. */
public class Hashtable<K, V> extends Dictionary<K, V> implements Map<K, V>, Cloneable, java.io.Serializable {
  private static final class Node<K, V> extends AbstractMap.BaseEntry<K, V> {
    final int hash;
    final K key;
    V value;
    Node<K, V> next;
    Node(int h, K k, V v, Node<K, V> n) { hash = h; key = k; value = v; next = n; }
    public K getKey() { return key; }
    public V getValue() { return value; }
    public V setValue(V v) { if (v == null) throw new NullPointerException(); V o = value; value = v; return o; }
  }
  private Node<K, V>[] table;
  private int count, threshold, modCount;
  private float loadFactor;

  public Hashtable() { this(11, 0.75f); }
  public Hashtable(int cap) { this(cap, 0.75f); }
  public Hashtable(int cap, float load) {
    if (cap < 0) throw new IllegalArgumentException("Illegal Capacity: " + cap);
    if (load <= 0 || Float.isNaN(load)) throw new IllegalArgumentException("Illegal Load: " + load);
    if (cap == 0) cap = 1;
    loadFactor = load;
    table = array(cap);
    threshold = limit(cap);
  }
  public Hashtable(Map<? extends K, ? extends V> t) { this(Math.max(2 * t.size(), 11), 0.75f); putAll(t); }
  @SuppressWarnings("unchecked") private static <K, V> Node<K, V>[] array(int n) { return (Node<K, V>[]) new Node<?, ?>[n]; }
  private int limit(int cap) { return (int) Math.min(cap * loadFactor, Integer.MAX_VALUE - 8 + 1); }

  public synchronized int size() { return count; }
  public synchronized boolean isEmpty() { return count == 0; }
  public synchronized Enumeration<K> keys() { Iterator<K> i = new Walk<K>(0); return new Enumeration<K>() { public boolean hasMoreElements() { return i.hasNext(); } public K nextElement() { return i.next(); } }; }
  public synchronized Enumeration<V> elements() { Iterator<V> i = new Walk<V>(1); return new Enumeration<V>() { public boolean hasMoreElements() { return i.hasNext(); } public V nextElement() { return i.next(); } }; }
  public synchronized boolean contains(Object value) {
    if (value == null) throw new NullPointerException();
    for (Node<K, V> b : table) for (Node<K, V> e = b; e != null; e = e.next) if (e.value.equals(value)) return true;
    return false;
  }
  public boolean containsValue(Object value) { return contains(value); }
  // `key`: the names of arguments are in the texts of exceptions.
  private Node<K, V> find(Object key) {
    int h = key.hashCode();
    for (Node<K, V> e = table[(h & 0x7fffffff) % table.length]; e != null; e = e.next) if (e.hash == h && e.key.equals(key)) return e;
    return null;
  }
  public synchronized boolean containsKey(Object key) { return find(key) != null; }
  public synchronized V get(Object key) { Node<K, V> e = find(key); return e == null ? null : e.value; }
  public synchronized V getOrDefault(Object key, V defaultValue) { V r = get(key); return r == null ? defaultValue : r; }
  protected void rehash() {
    Node<K, V>[] old = table;
    int cap = old.length * 2 + 1;
    Node<K, V>[] t = array(cap);
    modCount++;
    threshold = limit(cap);
    table = t;
    for (int i = old.length - 1; i >= 0; i--) for (Node<K, V> e = old[i], next; e != null; e = next) {
      next = e.next;
      int k = (e.hash & 0x7fffffff) % cap;
      e.next = t[k];
      t[k] = e;
    }
  }
  public synchronized V put(K key, V value) {
    if (value == null) throw new NullPointerException();
    Node<K, V> e = find(key);
    if (e != null) { V o = e.value; e.value = value; return o; }
    if (count >= threshold) rehash();
    int h = key.hashCode(), i = (h & 0x7fffffff) % table.length;
    table[i] = new Node<>(h, key, value, table[i]);
    count++;
    modCount++;
    return null;
  }
  public synchronized V remove(Object key) {
    Object k = key;
    int h = key.hashCode(), i = (h & 0x7fffffff) % table.length;
    for (Node<K, V> e = table[i], last = null; e != null; last = e, e = e.next) {
      if (e.hash != h || !e.key.equals(k)) continue;
      if (last == null) table[i] = e.next; else last.next = e.next;
      modCount++;
      count--;
      return e.value;
    }
    return null;
  }
  public synchronized void putAll(Map<? extends K, ? extends V> t) { for (Entry<? extends K, ? extends V> e : t.entrySet()) put(e.getKey(), e.getValue()); }
  public synchronized void clear() { modCount++; for (int i = 0; i < table.length; i++) table[i] = null; count = 0; }
  @SuppressWarnings("unchecked") public synchronized Object clone() {
    Hashtable<K, V> t;
    try { t = (Hashtable<K, V>) super.clone(); } catch (CloneNotSupportedException e) { throw new InternalError(e); }
    t.table = array(table.length);
    t.modCount = 0;
    for (int i = 0; i < table.length; i++) {
      Node<K, V> last = null;
      for (Node<K, V> e = table[i]; e != null; e = e.next) { Node<K, V> n = new Node<>(e.hash, e.key, e.value, null); if (last == null) t.table[i] = n; else last.next = n; last = n; }
    }
    return t;
  }

  private final class Walk<T> implements Iterator<T> {
    private final Node<K, V>[] t = table;
    private final int what;
    private int at = t.length, expected = modCount;
    private Node<K, V> next, last;
    Walk(int what) { this.what = what; }
    public boolean hasNext() { while (next == null && at > 0) next = t[--at]; return next != null; }
    @SuppressWarnings("unchecked") public T next() {
      if (modCount != expected && what >= 2) throw new ConcurrentModificationException();
      if (!hasNext()) throw new NoSuchElementException("Hashtable Enumerator");
      last = next;
      next = last.next;
      return what % 4 == 0 ? (T) last.key : what % 4 == 1 ? (T) last.value : (T) last;
    }
    public void remove() {
      if (last == null) throw new IllegalStateException("Hashtable Enumerator");
      if (modCount != expected) throw new ConcurrentModificationException();
      Hashtable.this.remove(last.key);
      expected = modCount;
      last = null;
    }
  }
  public Set<K> keySet() {
    return new AbstractSet<K>() {
      public Iterator<K> iterator() { return new Walk<K>(4); }
      public int size() { return count; }
      public boolean contains(Object o) { return containsKey(o); }
      public boolean remove(Object o) { return Hashtable.this.remove(o) != null; }
      public void clear() { Hashtable.this.clear(); }
    };
  }
  public Collection<V> values() {
    return new AbstractCollection<V>() {
      public Iterator<V> iterator() { return new Walk<V>(5); }
      public int size() { return count; }
      public boolean contains(Object o) { return containsValue(o); }
      public void clear() { Hashtable.this.clear(); }
    };
  }
  public Set<Entry<K, V>> entrySet() {
    return new AbstractSet<Entry<K, V>>() {
      public Iterator<Entry<K, V>> iterator() { return new Walk<Entry<K, V>>(6); }
      public int size() { return count; }
      public void clear() { Hashtable.this.clear(); }
    };
  }
  public synchronized boolean equals(Object o) {
    if (o == this) return true;
    if (!(o instanceof Map) || ((Map<?, ?>) o).size() != count) return false;
    for (Entry<K, V> e : entrySet()) if (!e.getValue().equals(((Map<?, ?>) o).get(e.getKey()))) return false;
    return true;
  }
  public synchronized int hashCode() { int h = 0; for (Entry<K, V> e : entrySet()) h += e.hashCode(); return h; }
  public synchronized String toString() {
    StringBuilder b = new StringBuilder("{");
    String sep = "";
    for (Entry<K, V> e : entrySet()) { b.append(sep).append(e.getKey() == this ? "(this Map)" : e.getKey()).append('=').append(e.getValue() == this ? "(this Map)" : e.getValue()); sep = ", "; }
    return b.append('}').toString();
  }
  // Properties keeps its entries elsewhere, but writes them as if they were here.
  private void writeObject(java.io.ObjectOutputStream s) throws java.io.IOException {
    if (this instanceof Properties) { ((Properties) this).write(s); return; }
    s.defaultWriteObject();
    s.writeInt(table.length);
    s.writeInt(count);
    // The last entries come first.
    Deque<Node<K, V>> l = new ArrayDeque<>();
    for (Node<K, V> x : table) for (Node<K, V> e = x; e != null; e = e.next) l.push(e);
    for (Node<K, V> e : l) { s.writeObject(e.key); s.writeObject(e.value); }
  }
  @SuppressWarnings("unchecked") private void readObject(java.io.ObjectInputStream s) throws java.io.IOException, ClassNotFoundException {
    java.io.ObjectInputStream.GetField f = s.readFields();
    loadFactor = Math.min(Math.max(0.25f, f.get("loadFactor", 0.75f)), 4f);
    int old = s.readInt(), n = s.readInt();
    if (this instanceof Properties) { table = array(1); ((Properties) this).read(s, n); return; }
    old = Math.max(old, (int) (n / loadFactor) + 1);
    int cap = (int) ((n + n / 20) / loadFactor) + 3;
    if (cap > n && (cap & 1) == 0) cap--;
    cap = Math.min(cap, old);
    table = array(cap);
    threshold = limit(cap);
    for (; n > 0; n--) { K k = (K) s.readObject(); put(k, (V) s.readObject()); }
  }
}
