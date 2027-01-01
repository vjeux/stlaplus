package java.util;

public class TreeSet<E> extends AbstractSet<E> implements NavigableSet<E>, Cloneable, java.io.Serializable {
  private transient NavigableMap<E, Object> m;

  private TreeSet(NavigableMap<E, Object> m) { this.m = m; }
  public TreeSet() { m = new TreeMap<>(); }
  public TreeSet(Comparator<? super E> comparator) { m = new TreeMap<>(comparator); }
  public TreeSet(Collection<? extends E> c) { m = new TreeMap<>(); addAll(c); }
  public TreeSet(SortedSet<E> s) { m = new TreeMap<>(s.comparator()); addAll(s); }
  public boolean addAll(Collection<? extends E> c) {
    // An empty set asks every collection for its size first, as in Java.
    if (m.isEmpty() && c.size() > 0 && c instanceof SortedSet && m instanceof TreeMap && Objects.equals(((SortedSet<?>) c).comparator(), m.comparator())) { ((TreeMap<E, Object>) m).names(c); return true; }
    return super.addAll(c);
  }
  public Comparator<? super E> comparator() { return m.comparator(); }
  public int size() { return m.size(); }
  public boolean isEmpty() { return m.isEmpty(); }
  public boolean contains(Object o) { return m.containsKey(o); }
  public boolean add(E e) { return m.put(e, Boolean.TRUE) == null; }
  public boolean remove(Object o) { return m.remove(o) != null; }
  public void clear() { m.clear(); }
  public Iterator<E> iterator() { return m.navigableKeySet().iterator(); }
  public Iterator<E> descendingIterator() { return m.navigableKeySet().descendingIterator(); }
  public NavigableSet<E> descendingSet() { return new TreeSet<>(m.descendingMap()); }
  public E first() { return m.firstKey(); }
  public E last() { return m.lastKey(); }
  public E lower(E e) { return m.lowerKey(e); }
  public E floor(E e) { return m.floorKey(e); }
  public E ceiling(E e) { return m.ceilingKey(e); }
  public E higher(E e) { return m.higherKey(e); }
  public E pollFirst() { Map.Entry<E, ?> e = m.pollFirstEntry(); return e == null ? null : e.getKey(); }
  public E pollLast() { Map.Entry<E, ?> e = m.pollLastEntry(); return e == null ? null : e.getKey(); }
  public NavigableSet<E> subSet(E fromElement, boolean ai, E toElement, boolean bi) { return new TreeSet<>(m.subMap(fromElement, ai, toElement, bi)); }
  public NavigableSet<E> headSet(E toElement, boolean bi) { return new TreeSet<>(m.headMap(toElement, bi)); }
  public NavigableSet<E> tailSet(E fromElement, boolean ai) { return new TreeSet<>(m.tailMap(fromElement, ai)); }
  public SortedSet<E> subSet(E fromElement, E toElement) { return subSet(fromElement, true, toElement, false); }
  public SortedSet<E> headSet(E toElement) { return headSet(toElement, false); }
  public SortedSet<E> tailSet(E fromElement) { return tailSet(fromElement, true); }
  @SuppressWarnings("unchecked") public Object clone() {
    try { TreeSet<E> s = (TreeSet<E>) super.clone(); s.m = new TreeMap<>((SortedMap<E, Object>) m); return s; } catch (CloneNotSupportedException e) { throw new InternalError(e); }
  }
  private void writeObject(java.io.ObjectOutputStream s) throws java.io.IOException { s.defaultWriteObject(); s.writeObject(m.comparator()); s.writeInt(m.size()); for (E e : m.keySet()) s.writeObject(e); }
  @SuppressWarnings("unchecked") private void readObject(java.io.ObjectInputStream s) throws java.io.IOException, ClassNotFoundException { s.defaultReadObject(); m = new TreeMap<>((Comparator<? super E>) s.readObject()); for (int n = s.readInt(); n > 0; n--) add((E) s.readObject()); }
}
