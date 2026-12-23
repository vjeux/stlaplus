package java.util;

import java.util.function.BiFunction;
import java.util.function.Function;

public final class Collections {
  @SuppressWarnings("rawtypes") public static final List EMPTY_LIST = new Views.EmptyList<>();
  @SuppressWarnings("rawtypes") public static final Set EMPTY_SET = new Views.EmptySet<>();
  @SuppressWarnings("rawtypes") public static final Map EMPTY_MAP = new Views.EmptyMap<>();

  @SuppressWarnings("unchecked") public static <T> List<T> emptyList() { return EMPTY_LIST; }
  @SuppressWarnings("unchecked") public static <T> Set<T> emptySet() { return EMPTY_SET; }
  @SuppressWarnings("unchecked") public static <K, V> Map<K, V> emptyMap() { return EMPTY_MAP; }
  public static <T> Iterator<T> emptyIterator() { return Collections.<T>emptyList().iterator(); }
  public static <T> Enumeration<T> emptyEnumeration() { return enumeration(Collections.<T>emptyList()); }

  public static <T extends Comparable<? super T>> void sort(List<T> l) { l.sort(null); }
  public static <T> void sort(List<T> l, Comparator<? super T> c) { l.sort(c); }
  public static <T> int binarySearch(List<? extends Comparable<? super T>> l, T k) {
    int lo = 0, hi = l.size() - 1;
    while (lo <= hi) { int m = lo + hi >>> 1, r = l.get(m).compareTo(k); if (r < 0) lo = m + 1; else if (r > 0) hi = m - 1; else return m; }
    return -(lo + 1);
  }
  public static <T> int binarySearch(List<? extends T> l, T k, Comparator<? super T> c) {
    int lo = 0, hi = l.size() - 1;
    while (lo <= hi) { int m = lo + hi >>> 1, r = c.compare(l.get(m), k); if (r < 0) lo = m + 1; else if (r > 0) hi = m - 1; else return m; }
    return -(lo + 1);
  }
  public static void reverse(List<?> l) { @SuppressWarnings("unchecked") List<Object> x = (List<Object>) l; for (int i = 0, j = x.size() - 1; i < j; i++, j--) swap(x, i, j); }
  public static void swap(List<?> l, int i, int j) { @SuppressWarnings("unchecked") List<Object> x = (List<Object>) l; x.set(i, x.set(j, x.get(i))); }
  public static void shuffle(List<?> l) { shuffle(l, new Random()); }
  public static void shuffle(List<?> l, Random r) {
    int n = l.size();
    if (n < 5 || l instanceof RandomAccess) { for (int i = n; i > 1; i--) swap(l, i - 1, r.nextInt(i)); return; }
    Object[] a = l.toArray();
    for (int i = n; i > 1; i--) { int j = r.nextInt(i); Object t = a[i - 1]; a[i - 1] = a[j]; a[j] = t; }
    @SuppressWarnings("unchecked") ListIterator<Object> it = (ListIterator<Object>) l.listIterator();
    for (Object e : a) { it.next(); it.set(e); }
  }
  public static <T> void fill(List<? super T> l, T v) { for (int i = 0; i < l.size(); i++) l.set(i, v); }
  public static <T extends Object & Comparable<? super T>> T min(Collection<? extends T> c) { Iterator<? extends T> i = c.iterator(); T r = i.next(); while (i.hasNext()) { T e = i.next(); if (e.compareTo(r) < 0) r = e; } return r; }
  public static <T> T min(Collection<? extends T> c, Comparator<? super T> k) { Iterator<? extends T> i = c.iterator(); T r = i.next(); while (i.hasNext()) { T e = i.next(); if (k.compare(e, r) < 0) r = e; } return r; }
  public static <T extends Object & Comparable<? super T>> T max(Collection<? extends T> c) { Iterator<? extends T> i = c.iterator(); T r = i.next(); while (i.hasNext()) { T e = i.next(); if (e.compareTo(r) > 0) r = e; } return r; }
  public static <T> T max(Collection<? extends T> c, Comparator<? super T> k) { Iterator<? extends T> i = c.iterator(); T r = i.next(); while (i.hasNext()) { T e = i.next(); if (k.compare(e, r) > 0) r = e; } return r; }
  public static int frequency(Collection<?> c, Object o) { int n = 0; for (Object e : c) if (Objects.equals(o, e)) n++; return n; }
  public static boolean disjoint(Collection<?> a, Collection<?> b) { for (Object e : a) if (b.contains(e)) return false; return true; }
  @SafeVarargs public static <T> boolean addAll(Collection<? super T> c, T... a) { boolean r = false; for (T e : a) r |= c.add(e); return r; }
  public static <T> List<T> nCopies(int n, T v) {
    if (n < 0) throw new IllegalArgumentException("List length = " + n);
    return new AbstractList<T>() { public int size() { return n; } public T get(int i) { if (i < 0 || i >= n) throw new IndexOutOfBoundsException("Index: " + i + ", Size: " + n); return v; } };
  }
  public static <T> Comparator<T> reverseOrder() { return (a, b) -> { @SuppressWarnings("unchecked") Comparable<T> x = (Comparable<T>) b; return x.compareTo(a); }; }
  public static <T> Comparator<T> reverseOrder(Comparator<T> c) { return c == null ? reverseOrder() : (a, b) -> c.compare(b, a); }
  public static <T> Enumeration<T> enumeration(Collection<T> c) { Iterator<T> i = c.iterator(); return new Enumeration<T>() { public boolean hasMoreElements() { return i.hasNext(); } public T nextElement() { return i.next(); } }; }
  public static <T> ArrayList<T> list(Enumeration<T> e) { ArrayList<T> l = new ArrayList<>(); while (e.hasMoreElements()) l.add(e.nextElement()); return l; }

  public static <T> List<T> singletonList(T o) { return new Views.OneList<>(o); }
  public static <T> Set<T> singleton(T o) { return new Views.OneSet<>(o); }
  public static <K, V> Map<K, V> singletonMap(K k, V v) { LinkedHashMap<K, V> m = new LinkedHashMap<>(); m.put(k, v); return unmodifiableMap(m); }
  @SuppressWarnings("unchecked") public static <T> Collection<T> unmodifiableCollection(Collection<? extends T> c) { return new Views.Fixed<>((Collection<T>) c); }
  @SuppressWarnings("unchecked") public static <T> Set<T> unmodifiableSet(Set<? extends T> c) { return new Views.FixedSet<>((Set<T>) c); }
  @SuppressWarnings("unchecked") public static <T> List<T> unmodifiableList(List<? extends T> c) { return new Views.FixedList<>((List<T>) c); }
  @SuppressWarnings("unchecked") public static <K, V> Map<K, V> unmodifiableMap(Map<? extends K, ? extends V> m) { return new Views.FixedMap<>((Map<K, V>) m); }
  @SuppressWarnings("unchecked") public static <K, V> SortedMap<K, V> unmodifiableSortedMap(SortedMap<K, ? extends V> m) { return new TreeMap<>((SortedMap<K, V>) m); }
  public static <T> Collection<T> synchronizedCollection(Collection<T> c) { return new Views.Locked<>(c); }
  public static <T> Set<T> synchronizedSet(Set<T> c) { return new Views.LockedSet<>(c); }
  public static <T> List<T> synchronizedList(List<T> c) { return new Views.LockedList<>(c); }
  public static <K, V> Map<K, V> synchronizedMap(Map<K, V> m) { return new Views.LockedMap<>(m); }
  public static <E> Set<E> newSetFromMap(Map<E, Boolean> m) {
    return new AbstractSet<E>() {
      public Iterator<E> iterator() { return m.keySet().iterator(); }
      public int size() { return m.size(); }
      public boolean contains(Object o) { return m.containsKey(o); }
      public boolean add(E e) { return m.put(e, Boolean.TRUE) == null; }
      public boolean remove(Object o) { return m.remove(o) != null; }
      public void clear() { m.clear(); }
    };
  }

  /** The maps of `Map.of`. Java shuffles their order from run to run; here it is the order given. */
  @SuppressWarnings("unchecked") static <K, V> Map<K, V> fixed(Object[] a) {
    LinkedHashMap<K, V> m = new LinkedHashMap<>();
    for (int i = 0; i < a.length; i += 2) if (m.put((K) Objects.requireNonNull(a[i]), (V) Objects.requireNonNull(a[i + 1])) != null) throw new IllegalArgumentException("duplicate key: " + a[i]);
    return new Views.FixedMap<>(m);
  }
  @SafeVarargs static <E> Set<E> fixedSet(E... a) {
    LinkedHashSet<E> s = new LinkedHashSet<>();
    for (E e : a) if (!s.add(Objects.requireNonNull(e))) throw new IllegalArgumentException("duplicate element: " + e);
    return new Views.FixedSet<>(s);
  }
}
