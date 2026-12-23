package java.util;

public class TreeSet<E> extends AbstractSet<E> implements NavigableSet<E>, Cloneable, java.io.Serializable {
  private TreeMap<E, Object> m;

  private TreeSet(TreeMap<E, Object> m) { this.m = m; }
  public TreeSet() { m = new TreeMap<>(); }
  public TreeSet(Comparator<? super E> c) { m = new TreeMap<>(c); }
  public TreeSet(Collection<? extends E> c) { m = new TreeMap<>(); addAll(c); }
  public TreeSet(SortedSet<E> s) { m = new TreeMap<>(s.comparator()); addAll(s); }
  public Comparator<? super E> comparator() { return m.comparator(); }
  public int size() { return m.size(); }
  public boolean isEmpty() { return m.isEmpty(); }
  public boolean contains(Object o) { return m.containsKey(o); }
  public boolean add(E e) { return m.put(e, Boolean.TRUE) == null; }
  public boolean remove(Object o) { return m.remove(o) != null; }
  public void clear() { m.clear(); }
  public Iterator<E> iterator() { return new HashMap.Keys<>(m.walk(true)); }
  public Iterator<E> descendingIterator() { return new HashMap.Keys<>(m.walk(false)); }
  public NavigableSet<E> descendingSet() { return new TreeSet<>((TreeMap<E, Object>) m.descendingMap()); }
  public E first() { return m.firstKey(); }
  public E last() { return m.lastKey(); }
  public E lower(E e) { return m.lowerKey(e); }
  public E floor(E e) { return m.floorKey(e); }
  public E ceiling(E e) { return m.ceilingKey(e); }
  public E higher(E e) { return m.higherKey(e); }
  public E pollFirst() { Map.Entry<E, ?> e = m.pollFirstEntry(); return e == null ? null : e.getKey(); }
  public E pollLast() { Map.Entry<E, ?> e = m.pollLastEntry(); return e == null ? null : e.getKey(); }
  public SortedSet<E> subSet(E a, E b) { return new TreeSet<>((TreeMap<E, Object>) m.subMap(a, true, b, false)); }
  public SortedSet<E> headSet(E b) { return new TreeSet<>((TreeMap<E, Object>) m.headMap(b, false)); }
  public SortedSet<E> tailSet(E a) { return new TreeSet<>((TreeMap<E, Object>) m.tailMap(a, true)); }
  public Object clone() { return new TreeSet<>(this); }
  private void writeObject(java.io.ObjectOutputStream o) throws java.io.IOException { o.defaultWriteObject(); o.writeObject(m.comparator()); o.writeInt(m.size()); for (E e : m.keySet()) o.writeObject(e); }
  @SuppressWarnings("unchecked") private void readObject(java.io.ObjectInputStream i) throws java.io.IOException, ClassNotFoundException { i.defaultReadObject(); m = new TreeMap<>((Comparator<? super E>) i.readObject()); for (int n = i.readInt(); n > 0; n--) add((E) i.readObject()); }
}
