package java.util;

/** The unmodifiable, synchronized and empty collections of java.util.Collections. */
final class Views {
  static UnsupportedOperationException no() { return new UnsupportedOperationException(); }

  static final class EmptyList<E> extends AbstractList<E> implements RandomAccess, java.io.Serializable {
    public int size() { return 0; }
    public E get(int i) { throw new IndexOutOfBoundsException("Index: " + i); }
  }
  static final class EmptySet<E> extends AbstractSet<E> implements java.io.Serializable {
    public int size() { return 0; }
    public Iterator<E> iterator() { return Collections.<E>emptyList().iterator(); }
  }
  static final class EmptyMap<K, V> extends AbstractMap<K, V> implements java.io.Serializable {
    public Set<Entry<K, V>> entrySet() { return Collections.emptySet(); }
    public V getOrDefault(Object k, V d) { return d; }
  }
  static final class OneList<E> extends AbstractList<E> implements RandomAccess, java.io.Serializable {
    private final E e;
    OneList(E e) { this.e = e; }
    public int size() { return 1; }
    public E get(int i) { if (i != 0) throw new IndexOutOfBoundsException("Index: " + i + ", Size: 1"); return e; }
  }
  static final class OneSet<E> extends AbstractSet<E> implements java.io.Serializable {
    private final E e;
    OneSet(E e) { this.e = e; }
    public int size() { return 1; }
    public boolean contains(Object o) { return Objects.equals(o, e); }
    public Iterator<E> iterator() { return new FixedWalk<>(new OneList<>(e).iterator()); }
  }
  static final class FixedWalk<E> implements Iterator<E> {
    private final Iterator<E> i;
    FixedWalk(Iterator<E> i) { this.i = i; }
    public boolean hasNext() { return i.hasNext(); }
    public E next() { return i.next(); }
  }
  static class Fixed<E> implements Collection<E>, java.io.Serializable {
    final Collection<E> c;
    Fixed(Collection<E> c) { this.c = Objects.requireNonNull(c); }
    public int size() { return c.size(); }
    public boolean isEmpty() { return c.isEmpty(); }
    public boolean contains(Object o) { return c.contains(o); }
    public Object[] toArray() { return c.toArray(); }
    public <T> T[] toArray(T[] a) { return c.toArray(a); }
    public String toString() { return c.toString(); }
    public Iterator<E> iterator() { return new FixedWalk<>(c.iterator()); }
    public boolean add(E e) { throw no(); }
    public boolean remove(Object o) { throw no(); }
    public boolean containsAll(Collection<?> o) { return c.containsAll(o); }
    public boolean addAll(Collection<? extends E> o) { throw no(); }
    public boolean removeAll(Collection<?> o) { throw no(); }
    public boolean retainAll(Collection<?> o) { throw no(); }
    public boolean removeIf(java.util.function.Predicate<? super E> f) { throw no(); }
    public void clear() { throw no(); }
  }
  static final class FixedSet<E> extends Fixed<E> implements Set<E> {
    FixedSet(Set<E> c) { super(c); }
    public boolean equals(Object o) { return o == this || c.equals(o); }
    public int hashCode() { return c.hashCode(); }
  }
  static final class FixedList<E> extends Fixed<E> implements List<E>, RandomAccess {
    private final List<E> l;
    FixedList(List<E> c) { super(c); l = c; }
    public boolean equals(Object o) { return o == this || l.equals(o); }
    public int hashCode() { return l.hashCode(); }
    public E get(int i) { return l.get(i); }
    public E set(int i, E e) { throw no(); }
    public void add(int i, E e) { throw no(); }
    public E remove(int i) { throw no(); }
    public int indexOf(Object o) { return l.indexOf(o); }
    public int lastIndexOf(Object o) { return l.lastIndexOf(o); }
    public boolean addAll(int i, Collection<? extends E> o) { throw no(); }
    public void sort(Comparator<? super E> c) { throw no(); }
    public ListIterator<E> listIterator() { return listIterator(0); }
    public ListIterator<E> listIterator(int at) {
      ListIterator<E> i = l.listIterator(at);
      return new ListIterator<E>() {
        public boolean hasNext() { return i.hasNext(); }
        public E next() { return i.next(); }
        public boolean hasPrevious() { return i.hasPrevious(); }
        public E previous() { return i.previous(); }
        public int nextIndex() { return i.nextIndex(); }
        public int previousIndex() { return i.previousIndex(); }
        public void remove() { throw no(); }
        public void set(E e) { throw no(); }
        public void add(E e) { throw no(); }
      };
    }
    public List<E> subList(int a, int b) { return new FixedList<>(l.subList(a, b)); }
  }
  static final class FixedMap<K, V> extends AbstractMap<K, V> implements java.io.Serializable {
    private final Map<K, V> m;
    FixedMap(Map<K, V> m) { this.m = Objects.requireNonNull(m); }
    public int size() { return m.size(); }
    public boolean containsKey(Object k) { return m.containsKey(k); }
    public boolean containsValue(Object v) { return m.containsValue(v); }
    public V get(Object k) { return m.get(k); }
    public V put(K k, V v) { throw no(); }
    public V remove(Object k) { throw no(); }
    public void putAll(Map<? extends K, ? extends V> o) { throw no(); }
    public void clear() { throw no(); }
    public Set<K> keySet() { return new FixedSet<>(m.keySet()); }
    public Collection<V> values() { return new Fixed<>(m.values()); }
    public Set<Entry<K, V>> entrySet() {
      return new AbstractSet<Entry<K, V>>() {
        public int size() { return m.size(); }
        public Iterator<Entry<K, V>> iterator() {
          Iterator<Entry<K, V>> i = m.entrySet().iterator();
          return new Iterator<Entry<K, V>>() { public boolean hasNext() { return i.hasNext(); } public Entry<K, V> next() { return new SimpleImmutableEntry<>(i.next()); } };
        }
        public void clear() { throw no(); }
      };
    }
  }
  static class Locked<E> implements Collection<E>, java.io.Serializable {
    final Collection<E> c;
    final Object lock;
    Locked(Collection<E> c) { this.c = Objects.requireNonNull(c); lock = this; }
    public int size() { synchronized (lock) { return c.size(); } }
    public boolean isEmpty() { synchronized (lock) { return c.isEmpty(); } }
    public boolean contains(Object o) { synchronized (lock) { return c.contains(o); } }
    public Object[] toArray() { synchronized (lock) { return c.toArray(); } }
    public <T> T[] toArray(T[] a) { synchronized (lock) { return c.toArray(a); } }
    public Iterator<E> iterator() { return c.iterator(); }
    public boolean add(E e) { synchronized (lock) { return c.add(e); } }
    public boolean remove(Object o) { synchronized (lock) { return c.remove(o); } }
    public boolean containsAll(Collection<?> o) { synchronized (lock) { return c.containsAll(o); } }
    public boolean addAll(Collection<? extends E> o) { synchronized (lock) { return c.addAll(o); } }
    public boolean removeAll(Collection<?> o) { synchronized (lock) { return c.removeAll(o); } }
    public boolean retainAll(Collection<?> o) { synchronized (lock) { return c.retainAll(o); } }
    public void clear() { synchronized (lock) { c.clear(); } }
    public String toString() { synchronized (lock) { return c.toString(); } }
  }
  static final class LockedSet<E> extends Locked<E> implements Set<E> {
    LockedSet(Set<E> c) { super(c); }
    public boolean equals(Object o) { if (o == this) return true; synchronized (lock) { return c.equals(o); } }
    public int hashCode() { synchronized (lock) { return c.hashCode(); } }
  }
  static final class LockedList<E> extends Locked<E> implements List<E>, RandomAccess {
    private final List<E> l;
    LockedList(List<E> c) { super(c); l = c; }
    public boolean equals(Object o) { if (o == this) return true; synchronized (lock) { return c.equals(o); } }
    public int hashCode() { synchronized (lock) { return c.hashCode(); } }
    public E get(int i) { synchronized (lock) { return l.get(i); } }
    public E set(int i, E e) { synchronized (lock) { return l.set(i, e); } }
    public void add(int i, E e) { synchronized (lock) { l.add(i, e); } }
    public E remove(int i) { synchronized (lock) { return l.remove(i); } }
    public int indexOf(Object o) { synchronized (lock) { return l.indexOf(o); } }
    public int lastIndexOf(Object o) { synchronized (lock) { return l.lastIndexOf(o); } }
    public boolean addAll(int i, Collection<? extends E> o) { synchronized (lock) { return l.addAll(i, o); } }
    public void sort(Comparator<? super E> k) { synchronized (lock) { l.sort(k); } }
    public ListIterator<E> listIterator() { return l.listIterator(); }
    public ListIterator<E> listIterator(int i) { return l.listIterator(i); }
    public List<E> subList(int a, int b) { synchronized (lock) { return new LockedList<>(l.subList(a, b)); } }
  }
  static final class LockedMap<K, V> implements Map<K, V>, java.io.Serializable {
    private final Map<K, V> m;
    LockedMap(Map<K, V> m) { this.m = Objects.requireNonNull(m); }
    public synchronized int size() { return m.size(); }
    public synchronized boolean isEmpty() { return m.isEmpty(); }
    public synchronized boolean containsKey(Object k) { return m.containsKey(k); }
    public synchronized boolean containsValue(Object v) { return m.containsValue(v); }
    public synchronized V get(Object k) { return m.get(k); }
    public synchronized V put(K k, V v) { return m.put(k, v); }
    public synchronized V remove(Object k) { return m.remove(k); }
    public synchronized void putAll(Map<? extends K, ? extends V> o) { m.putAll(o); }
    public synchronized void clear() { m.clear(); }
    public synchronized Set<K> keySet() { return m.keySet(); }
    public synchronized Collection<V> values() { return m.values(); }
    public synchronized Set<Entry<K, V>> entrySet() { return m.entrySet(); }
    public synchronized V putIfAbsent(K k, V v) { return m.putIfAbsent(k, v); }
    public synchronized V computeIfAbsent(K k, java.util.function.Function<? super K, ? extends V> f) { return m.computeIfAbsent(k, f); }
    public synchronized V merge(K k, V v, java.util.function.BiFunction<? super V, ? super V, ? extends V> f) { return m.merge(k, v, f); }
    public synchronized boolean equals(Object o) { return o == this || m.equals(o); }
    public synchronized int hashCode() { return m.hashCode(); }
    public synchronized String toString() { return m.toString(); }
  }
}
