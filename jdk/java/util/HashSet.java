package java.util;

public class HashSet<E> extends AbstractSet<E> implements Set<E>, Cloneable, java.io.Serializable {
  private static final Object PRESENT = new Object();
  /** Null until something is added or cleared: SANY's `LevelNode` has four sets for each expression. Whoever only reads the set never writes it here, because several threads may do that at the same time. */
  HashMap<E, Object> map;
  private HashMap<E, Object> made() { return map != null ? map : (map = new HashMap<>()); }

  public HashSet() { }
  public HashSet(Collection<? extends E> c) { map = HashMap.newHashMap(Math.max(c.size(), 12)); addAll(c); }
  public HashSet(int cap) { map = new HashMap<>(cap); }
  public HashSet(int cap, float load) { map = new HashMap<>(cap, load); }
  HashSet(HashMap<E, Object> m) { map = m; }

  public Iterator<E> iterator() { return map == null ? new None<>(this) : map.keys(); }
  /** Of a set without a map. If it has one later, it was changed. */
  private static final class None<E> implements Iterator<E> {
    private final HashSet<E> of; None(HashSet<E> s) { of = s; }
    public boolean hasNext() { return false; }
    public E next() { if (of.map != null) throw new ConcurrentModificationException(); throw new NoSuchElementException(); }
    public void remove() { throw new IllegalStateException(); }
  }
  public int size() { return map == null ? 0 : map.size; }
  public boolean isEmpty() { return map == null || map.size == 0; }
  public boolean contains(Object o) { return map != null && map.containsKey(o); }
  public boolean add(E e) { return made().put(e, PRESENT) == null; }
  /** The same for a set of this class, and not of one below it, without an iterator: in its order, and with its exception if somebody changes that set meanwhile. */
  @Override public boolean addAll(Collection<? extends E> c) {
    if (c == null || c.getClass() != HashSet.class) return super.addAll(c);
    @SuppressWarnings("unchecked") final HashMap<E, Object> m = ((HashSet<E>) c).map; if (m == null || m.size == 0) return false;
    final HashMap.Node<E, Object>[] t = m.table; final int was = m.modCount; int at = 0; boolean r = false; HashMap.Node<E, Object> n = null;
    while (true) {
      while (n == null) { if (at == t.length) return r; n = t[at++]; }
      if (m.modCount != was) throw new ConcurrentModificationException();
      final E e = n.key; if ((n = n.next) == null) while (at < t.length && (n = t[at++]) == null) { } if (add(e)) r = true;
    }
  }
  public boolean remove(Object o) { if (map == null) { HashMap.hash(o); return false; } return map.remove(o) == PRESENT; } // Java asks for the hash code of o, also here
  public void clear() { made().clear(); }
  @SuppressWarnings("unchecked") public Object clone() {
    HashSet<E> s;
    try { s = (HashSet<E>) super.clone(); } catch (CloneNotSupportedException e) { throw new InternalError(e); }
    if (map != null) s.map = (HashMap<E, Object>) map.clone();
    return s;
  }
  private void writeObject(java.io.ObjectOutputStream s) throws java.io.IOException {
    s.defaultWriteObject();
    HashMap<E, Object> map = this.map != null ? this.map : new HashMap<>();
    s.writeInt(map.table != null ? map.table.length : map.threshold > 0 ? map.threshold : 16);
    s.writeFloat(map.loadFactor);
    s.writeInt(map.size());
    for (E e : map.keySet()) s.writeObject(e);
  }
  @SuppressWarnings("unchecked") private void readObject(java.io.ObjectInputStream s) throws java.io.IOException, ClassNotFoundException {
    s.defaultReadObject();
    int cap = s.readInt();
    float l = s.readFloat();
    int n = s.readInt();
    cap = (int) Math.min(n * Math.min(1 / l, 4f), 1 << 30);
    map = this instanceof LinkedHashSet ? new LinkedHashMap<>(cap, l) : new HashMap<>(cap, l);
    for (; n > 0; n--) map.put((E) s.readObject(), PRESENT);
  }
}
