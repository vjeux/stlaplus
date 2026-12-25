package java.util;

import java.util.function.BiFunction;
import java.util.function.Function;

public final class Collections {
  @SuppressWarnings("rawtypes") public static final List EMPTY_LIST = new EmptyList<>();
  @SuppressWarnings("rawtypes") public static final Set EMPTY_SET = new EmptySet<>();
  @SuppressWarnings("rawtypes") public static final Map EMPTY_MAP = new EmptyMap<>();

  @SuppressWarnings("unchecked") public static <T> List<T> emptyList() { return EMPTY_LIST; }
  @SuppressWarnings("unchecked") public static <T> Set<T> emptySet() { return EMPTY_SET; }
  @SuppressWarnings("unchecked") public static <K, V> Map<K, V> emptyMap() { return EMPTY_MAP; }
  public static <T> Iterator<T> emptyIterator() { return Collections.<T>emptyList().iterator(); }
  public static <T> Enumeration<T> emptyEnumeration() { return enumeration(Collections.<T>emptyList()); }

  public static <T extends Comparable<? super T>> void sort(List<T> list) { list.sort(null); }
  public static <T> void sort(List<T> list, Comparator<? super T> c) { list.sort(c); }
  public static <T> int binarySearch(List<? extends Comparable<? super T>> list, T key) {
    int lo = 0, hi = list.size() - 1;
    while (lo <= hi) { int m = lo + hi >>> 1, r = list.get(m).compareTo(key); if (r < 0) lo = m + 1; else if (r > 0) hi = m - 1; else return m; }
    return -(lo + 1);
  }
  public static <T> int binarySearch(List<? extends T> list, T key, Comparator<? super T> c) {
    int lo = 0, hi = list.size() - 1;
    while (lo <= hi) { int m = lo + hi >>> 1, r = c.compare(list.get(m), key); if (r < 0) lo = m + 1; else if (r > 0) hi = m - 1; else return m; }
    return -(lo + 1);
  }
  public static void reverse(List<?> list) { @SuppressWarnings("unchecked") List<Object> x = (List<Object>) list; for (int i = 0, j = x.size() - 1; i < j; i++, j--) swap(x, i, j); }
  public static void swap(List<?> list, int i, int j) { @SuppressWarnings("unchecked") List<Object> x = (List<Object>) list; x.set(i, x.set(j, x.get(i))); }
  public static void shuffle(List<?> list) { shuffle(list, new Random()); }
  public static void shuffle(List<?> list, Random rnd) {
    int n = list.size();
    if (n < 5 || list instanceof RandomAccess) { for (int i = n; i > 1; i--) swap(list, i - 1, rnd.nextInt(i)); return; }
    Object[] a = list.toArray();
    for (int i = n; i > 1; i--) { int j = rnd.nextInt(i); Object t = a[i - 1]; a[i - 1] = a[j]; a[j] = t; }
    @SuppressWarnings("unchecked") ListIterator<Object> it = (ListIterator<Object>) list.listIterator();
    for (Object e : a) { it.next(); it.set(e); }
  }
  public static <T> void fill(List<? super T> list, T obj) { for (int i = 0; i < list.size(); i++) list.set(i, obj); }
  public static <T extends Object & Comparable<? super T>> T min(Collection<? extends T> coll) { Iterator<? extends T> i = coll.iterator(); T r = i.next(); while (i.hasNext()) { T e = i.next(); if (e.compareTo(r) < 0) r = e; } return r; }
  public static <T> T min(Collection<? extends T> coll, Comparator<? super T> comp) { Iterator<? extends T> i = coll.iterator(); T r = i.next(); while (i.hasNext()) { T e = i.next(); if (comp.compare(e, r) < 0) r = e; } return r; }
  public static <T extends Object & Comparable<? super T>> T max(Collection<? extends T> coll) { Iterator<? extends T> i = coll.iterator(); T r = i.next(); while (i.hasNext()) { T e = i.next(); if (e.compareTo(r) > 0) r = e; } return r; }
  public static <T> T max(Collection<? extends T> coll, Comparator<? super T> comp) { Iterator<? extends T> i = coll.iterator(); T r = i.next(); while (i.hasNext()) { T e = i.next(); if (comp.compare(e, r) > 0) r = e; } return r; }
  public static int frequency(Collection<?> c, Object o) { int n = 0; for (Object e : c) if (Objects.equals(o, e)) n++; return n; }
  public static boolean disjoint(Collection<?> c1, Collection<?> c2) { for (Object e : c1) if (c2.contains(e)) return false; return true; }
  @SafeVarargs public static <T> boolean addAll(Collection<? super T> c, T... elements) { boolean r = false; for (T e : elements) r |= c.add(e); return r; }
  public static <T> List<T> nCopies(int n, T o) {
    if (n < 0) throw new IllegalArgumentException("List length = " + n);
    return new AbstractList<T>() { public int size() { return n; } public T get(int i) { if (i < 0 || i >= n) throw new IndexOutOfBoundsException("Index: " + i + ", Size: " + n); return o; } };
  }
  @SuppressWarnings("unchecked") public static <T> Comparator<T> reverseOrder() { return (Comparator<T>) ReverseComparator.REVERSE_ORDER; }
  @SuppressWarnings("unchecked") public static <T> Comparator<T> reverseOrder(Comparator<T> cmp) { return cmp == null ? reverseOrder() : cmp == ReverseComparator.REVERSE_ORDER ? (Comparator<T>) Comparators.NaturalOrderComparator.INSTANCE : cmp == Comparators.NaturalOrderComparator.INSTANCE ? reverseOrder() : cmp instanceof ReverseComparator2 ? ((ReverseComparator2<T>) cmp).cmp : new ReverseComparator2<>(cmp); }
  public static <T> Enumeration<T> enumeration(Collection<T> c) { Iterator<T> i = c.iterator(); return new Enumeration<T>() { public boolean hasMoreElements() { return i.hasNext(); } public T nextElement() { return i.next(); } }; }
  public static <T> ArrayList<T> list(Enumeration<T> e) { ArrayList<T> l = new ArrayList<>(); while (e.hasMoreElements()) l.add(e.nextElement()); return l; }

  public static <T> List<T> singletonList(T o) { return new SingletonList<>(o); }
  public static <T> Set<T> singleton(T o) { return new SingletonSet<>(o); }
  public static <K, V> Map<K, V> singletonMap(K key, V value) { return new SingletonMap<>(key, value); }
  @SuppressWarnings("unchecked") public static <T> Collection<T> unmodifiableCollection(Collection<? extends T> c) { return new UnmodifiableCollection<>((Collection<T>) c); }
  @SuppressWarnings("unchecked") public static <T> Set<T> unmodifiableSet(Set<? extends T> s) { return new UnmodifiableSet<>((Set<T>) s); }
  @SuppressWarnings("unchecked") public static <T> List<T> unmodifiableList(List<? extends T> list) { return UnmodifiableList.of((List<T>) list); }
  @SuppressWarnings("unchecked") public static <K, V> Map<K, V> unmodifiableMap(Map<? extends K, ? extends V> m) { return new UnmodifiableMap<>((Map<K, V>) m); }
  @SuppressWarnings("unchecked") public static <K, V> SortedMap<K, V> unmodifiableSortedMap(SortedMap<K, ? extends V> m) { return new TreeMap<>((SortedMap<K, V>) m); }
  public static <T> Collection<T> synchronizedCollection(Collection<T> c) { return new SynchronizedCollection<>(c, null); }
  public static <T> Set<T> synchronizedSet(Set<T> s) { return new SynchronizedSet<>(s); }
  public static <T> List<T> synchronizedList(List<T> list) { return SynchronizedList.of(list, null); }
  public static <K, V> Map<K, V> synchronizedMap(Map<K, V> m) { return new SynchronizedMap<>(m); }
  public static <E> Set<E> newSetFromMap(Map<E, Boolean> map) {
    return new AbstractSet<E>() {
      public Iterator<E> iterator() { return map.keySet().iterator(); }
      public int size() { return map.size(); }
      public boolean contains(Object o) { return map.containsKey(o); }
      public boolean add(E e) { return map.put(e, Boolean.TRUE) == null; }
      public boolean remove(Object o) { return map.remove(o) != null; }
      public void clear() { map.clear(); }
    };
  }

  /** The maps of `Map.of`. Java shuffles their order from run to run; here it is the order given. */
  @SuppressWarnings("unchecked") static <K, V> Map<K, V> fixed(Object[] a) {
    LinkedHashMap<K, V> m = new LinkedHashMap<>();
    for (int i = 0; i < a.length; i += 2) if (m.put((K) Objects.requireNonNull(a[i]), (V) Objects.requireNonNull(a[i + 1])) != null) throw new IllegalArgumentException("duplicate key: " + a[i]);
    return new FixedMap<>(m);
  }
  @SafeVarargs static <E> Set<E> fixedSet(E... a) {
    LinkedHashSet<E> s = new LinkedHashSet<>();
    for (E e : a) if (!s.add(Objects.requireNonNull(e))) throw new IllegalArgumentException("duplicate element: " + e);
    return new FixedSet<>(s);
  }

/** `Set.copyOf`. Several equal elements are one. */
@SuppressWarnings("unchecked") static <E> Set<E> copy(Collection<? extends E> c) {
  if (c instanceof FixedSet) return (Set<E>) c;
  LinkedHashSet<E> s = new LinkedHashSet<>();
  for (Object pe : c.toArray()) { pe.hashCode(); s.add((E) pe); }
  return new FixedSet<>(s);
}

// ---------------------------------------------------------------- the classes behind these methods. Their names are part of the format of serialization.

  private static UnsupportedOperationException no() { return new UnsupportedOperationException(); }

  static final class ReverseComparator implements Comparator<Comparable<Object>>, java.io.Serializable {
    static final ReverseComparator REVERSE_ORDER = new ReverseComparator();
    public int compare(Comparable<Object> c1, Comparable<Object> c2) { return c2.compareTo(c1); }
    public Comparator<Comparable<Object>> reversed() { return Comparator.naturalOrder(); }
    private Object readResolve() { return REVERSE_ORDER; }
  }
  static final class ReverseComparator2<T> implements Comparator<T>, java.io.Serializable {
    final Comparator<T> cmp;
    ReverseComparator2(Comparator<T> c) { cmp = c; }
    public int compare(T a, T b) { return cmp.compare(b, a); }
    public boolean equals(Object o) { return o == this || o instanceof ReverseComparator2 && cmp.equals(((ReverseComparator2<?>) o).cmp); }
    public int hashCode() { return cmp.hashCode() ^ Integer.MIN_VALUE; }
    public Comparator<T> reversed() { return cmp; }
  }
  static final class EmptyList<E> extends AbstractList<E> implements RandomAccess, java.io.Serializable {
    public int size() { return 0; }
    public E get(int i) { throw new IndexOutOfBoundsException("Index: " + i); }
    NoSuchElementException end(IndexOutOfBoundsException e) { return new NoSuchElementException(); }
    private Object readResolve() { return EMPTY_LIST; }
  }
  static final class EmptySet<E> extends AbstractSet<E> implements java.io.Serializable {
    public int size() { return 0; }
    public Iterator<E> iterator() { return Collections.<E>emptyList().iterator(); }
    private Object readResolve() { return EMPTY_SET; }
  }
  static final class EmptyMap<K, V> extends AbstractMap<K, V> implements java.io.Serializable {
    public Set<Entry<K, V>> entrySet() { return Collections.emptySet(); }
    public V getOrDefault(Object k, V d) { return d; }
    private Object readResolve() { return EMPTY_MAP; }
  }
  static final class SingletonList<E> extends AbstractList<E> implements RandomAccess, java.io.Serializable {
    private final E element;
    SingletonList(E e) { element = e; }
    public int size() { return 1; }
    public E get(int i) { if (i != 0) throw new IndexOutOfBoundsException("Index: " + i + ", Size: 1"); return element; }
    NoSuchElementException end(IndexOutOfBoundsException e) { return new NoSuchElementException(); }
  }
  static final class SingletonSet<E> extends AbstractSet<E> implements java.io.Serializable {
    private final E element;
    SingletonSet(E e) { element = e; }
    public int size() { return 1; }
    public boolean contains(Object o) { return Objects.equals(o, element); }
    public Iterator<E> iterator() { return new UnmodifiableIterator<>(new SingletonList<>(element).iterator()); }
  }
  static final class SingletonMap<K, V> extends AbstractMap<K, V> implements java.io.Serializable {
    private final K k;
    private final V v;
    SingletonMap(K k, V v) { this.k = k; this.v = v; }
    public Set<Entry<K, V>> entrySet() { return singleton(new SimpleImmutableEntry<>(k, v)); }
  }
  static final class UnmodifiableIterator<E> implements Iterator<E> {
    private final Iterator<E> i;
    UnmodifiableIterator(Iterator<E> i) { this.i = i; }
    public boolean hasNext() { return i.hasNext(); }
    public E next() { return i.next(); }
  }
  static class UnmodifiableCollection<E> implements Collection<E>, java.io.Serializable {
    final Collection<E> c;
    UnmodifiableCollection(Collection<E> c) { this.c = Objects.requireNonNull(c); }
    public int size() { return c.size(); }
    public boolean isEmpty() { return c.isEmpty(); }
    public boolean contains(Object o) { return c.contains(o); }
    public Object[] toArray() { return c.toArray(); }
    public <T> T[] toArray(T[] a) { return c.toArray(a); }
    public String toString() { return c.toString(); }
    public Iterator<E> iterator() { return new UnmodifiableIterator<>(c.iterator()); }
    public boolean add(E e) { throw no(); }
    public boolean remove(Object o) { throw no(); }
    public boolean containsAll(Collection<?> o) { return c.containsAll(o); }
    public boolean addAll(Collection<? extends E> o) { throw no(); }
    public boolean removeAll(Collection<?> o) { throw no(); }
    public boolean retainAll(Collection<?> o) { throw no(); }
    public boolean removeIf(java.util.function.Predicate<? super E> f) { throw no(); }
    public void clear() { throw no(); }
  }
  static final class UnmodifiableSet<E> extends UnmodifiableCollection<E> implements Set<E> {
    UnmodifiableSet(Set<E> c) { super(c); }
    public boolean equals(Object o) { return o == this || c.equals(o); }
    public int hashCode() { return c.hashCode(); }
  }
  static class UnmodifiableList<E> extends UnmodifiableCollection<E> implements List<E> {
    private final List<E> list;
    UnmodifiableList(List<E> c) { super(c); list = c; }
    final List<E> list() { return list; }
    private Object readResolve() { return list instanceof RandomAccess ? new UnmodifiableRandomAccessList<>(list) : this; }
    static <E> List<E> of(List<E> c) { return c instanceof RandomAccess ? new UnmodifiableRandomAccessList<>(c) : new UnmodifiableList<>(c); }
    public boolean equals(Object o) { return o == this || list.equals(o); }
    public int hashCode() { return list.hashCode(); }
    public E get(int i) { return list.get(i); }
    public E set(int i, E e) { throw no(); }
    public void add(int i, E e) { throw no(); }
    public E remove(int i) { throw no(); }
    public int indexOf(Object o) { return list.indexOf(o); }
    public int lastIndexOf(Object o) { return list.lastIndexOf(o); }
    public boolean addAll(int i, Collection<? extends E> o) { throw no(); }
    public void sort(Comparator<? super E> c) { throw no(); }
    public ListIterator<E> listIterator() { return listIterator(0); }
    public ListIterator<E> listIterator(int at) {
      ListIterator<E> i = list.listIterator(at);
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
    public List<E> subList(int a, int b) { return of(list.subList(a, b)); }
  }
  static class UnmodifiableMap<K, V> extends AbstractMap<K, V> implements java.io.Serializable {
    private final Map<K, V> m;
    UnmodifiableMap(Map<K, V> m) { this.m = Objects.requireNonNull(m); }
    public int size() { return m.size(); }
    public boolean containsKey(Object k) { return m.containsKey(k); }
    public boolean containsValue(Object v) { return m.containsValue(v); }
    public V get(Object k) { return m.get(k); }
    public V put(K k, V v) { throw no(); }
    public V remove(Object k) { throw no(); }
    public void putAll(Map<? extends K, ? extends V> o) { throw no(); }
    public void clear() { throw no(); }
    public V getOrDefault(Object k, V d) { return m.getOrDefault(k, d); }
    public void forEach(java.util.function.BiConsumer<? super K, ? super V> f) { m.forEach(f); }
    public void replaceAll(BiFunction<? super K, ? super V, ? extends V> f) { throw no(); }
    public V putIfAbsent(K k, V v) { throw no(); }
    public boolean remove(Object k, Object v) { throw no(); }
    public boolean replace(K k, V a, V b) { throw no(); }
    public V replace(K k, V v) { throw no(); }
    public V computeIfAbsent(K k, Function<? super K, ? extends V> f) { throw no(); }
    public V computeIfPresent(K k, BiFunction<? super K, ? super V, ? extends V> f) { throw no(); }
    public V compute(K k, BiFunction<? super K, ? super V, ? extends V> f) { throw no(); }
    public V merge(K k, V v, BiFunction<? super V, ? super V, ? extends V> f) { throw no(); }
    public Set<K> keySet() { return new UnmodifiableSet<>(m.keySet()); }
    public Collection<V> values() { return new UnmodifiableCollection<>(m.values()); }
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
  static class SynchronizedCollection<E> implements Collection<E>, java.io.Serializable {
    final Collection<E> c;
    final Object mutex;
    SynchronizedCollection(Collection<E> c, Object mutex) { this.c = Objects.requireNonNull(c); this.mutex = mutex == null ? this : mutex; }
    private void writeObject(java.io.ObjectOutputStream o) throws java.io.IOException { synchronized (mutex) { o.defaultWriteObject(); } }
    public int size() { synchronized (mutex) { return c.size(); } }
    public boolean isEmpty() { synchronized (mutex) { return c.isEmpty(); } }
    public boolean contains(Object o) { synchronized (mutex) { return c.contains(o); } }
    public Object[] toArray() { synchronized (mutex) { return c.toArray(); } }
    public <T> T[] toArray(T[] a) { synchronized (mutex) { return c.toArray(a); } }
    public Iterator<E> iterator() { return c.iterator(); }
    public boolean add(E e) { synchronized (mutex) { return c.add(e); } }
    public boolean remove(Object o) { synchronized (mutex) { return c.remove(o); } }
    public boolean containsAll(Collection<?> o) { synchronized (mutex) { return c.containsAll(o); } }
    public boolean addAll(Collection<? extends E> o) { synchronized (mutex) { return c.addAll(o); } }
    public boolean removeAll(Collection<?> o) { synchronized (mutex) { return c.removeAll(o); } }
    public boolean retainAll(Collection<?> o) { synchronized (mutex) { return c.retainAll(o); } }
    public void clear() { synchronized (mutex) { c.clear(); } }
    public String toString() { synchronized (mutex) { return c.toString(); } }
  }
  static final class SynchronizedSet<E> extends SynchronizedCollection<E> implements Set<E> {
    SynchronizedSet(Set<E> c) { super(c, null); }
    public boolean equals(Object o) { if (o == this) return true; synchronized (mutex) { return c.equals(o); } }
    public int hashCode() { synchronized (mutex) { return c.hashCode(); } }
  }
  static class SynchronizedList<E> extends SynchronizedCollection<E> implements List<E> {
    private final List<E> list;
    SynchronizedList(List<E> c, Object mutex) { super(c, mutex); list = c; }
    final List<E> list() { return list; }
    private Object readResolve() { return list instanceof RandomAccess ? new SynchronizedRandomAccessList<>(list, null) : this; }
    static <E> List<E> of(List<E> c, Object mutex) { return c instanceof RandomAccess ? new SynchronizedRandomAccessList<>(c, mutex) : new SynchronizedList<>(c, mutex); }
    public boolean equals(Object o) { if (o == this) return true; synchronized (mutex) { return c.equals(o); } }
    public int hashCode() { synchronized (mutex) { return c.hashCode(); } }
    public E get(int i) { synchronized (mutex) { return list.get(i); } }
    public E set(int i, E e) { synchronized (mutex) { return list.set(i, e); } }
    public void add(int i, E e) { synchronized (mutex) { list.add(i, e); } }
    public E remove(int i) { synchronized (mutex) { return list.remove(i); } }
    public int indexOf(Object o) { synchronized (mutex) { return list.indexOf(o); } }
    public int lastIndexOf(Object o) { synchronized (mutex) { return list.lastIndexOf(o); } }
    public boolean addAll(int i, Collection<? extends E> o) { synchronized (mutex) { return list.addAll(i, o); } }
    public void sort(Comparator<? super E> k) { synchronized (mutex) { list.sort(k); } }
    public ListIterator<E> listIterator() { return list.listIterator(); }
    public ListIterator<E> listIterator(int i) { return list.listIterator(i); }
    public List<E> subList(int a, int b) { synchronized (mutex) { return of(list.subList(a, b), mutex); } }
  }
  static final class SynchronizedMap<K, V> implements Map<K, V>, java.io.Serializable {
    private final Map<K, V> m;
    final Object mutex = this;
    SynchronizedMap(Map<K, V> m) { this.m = Objects.requireNonNull(m); }
    private synchronized void writeObject(java.io.ObjectOutputStream o) throws java.io.IOException { o.defaultWriteObject(); }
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
  static final class UnmodifiableRandomAccessList<E> extends UnmodifiableList<E> implements RandomAccess { UnmodifiableRandomAccessList(List<E> c) { super(c); } private Object writeReplace() { return new UnmodifiableList<>(list()); } }
  static final class SynchronizedRandomAccessList<E> extends SynchronizedList<E> implements RandomAccess { SynchronizedRandomAccessList(List<E> c, Object mutex) { super(c, mutex); } private Object writeReplace() { return new SynchronizedList<>(list(), null); } }
  /** The collections of `Set.of` and `Map.of`. */
  static final class FixedSet<E> extends UnmodifiableCollection<E> implements Set<E> {
    FixedSet(Set<E> c) { super(c); }
    public boolean equals(Object o) { return o == this || c.equals(o); }
    public int hashCode() { return c.hashCode(); }
    private Object writeReplace() { return new CollSer(CollSer.SET, c.toArray()); }
  }
  static final class FixedMap<K, V> extends UnmodifiableMap<K, V> {
    FixedMap(Map<K, V> m) { super(m); }
    private Object writeReplace() { Object[] l = new Object[2 * size()]; int n = 0; for (Entry<K, V> e : entrySet()) { l[n++] = e.getKey(); l[n++] = e.getValue(); } return new CollSer(CollSer.MAP, l); }
  }
}
