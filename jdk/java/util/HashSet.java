package java.util;

public class HashSet<E> extends AbstractSet<E> implements Set<E>, Cloneable, java.io.Serializable {
  private static final Object PRESENT = new Object();
  HashMap<E, Object> map;

  public HashSet() { map = new HashMap<>(); }
  public HashSet(Collection<? extends E> c) { map = HashMap.newHashMap(Math.max(c.size(), 12)); addAll(c); }
  public HashSet(int cap) { map = new HashMap<>(cap); }
  public HashSet(int cap, float load) { map = new HashMap<>(cap, load); }
  HashSet(HashMap<E, Object> m) { map = m; }

  public Iterator<E> iterator() { return map.keys(); }
  public int size() { return map.size; }
  public boolean isEmpty() { return map.size == 0; }
  public boolean contains(Object o) { return map.containsKey(o); }
  public boolean add(E e) { return map.put(e, PRESENT) == null; }
  public boolean remove(Object o) { return map.remove(o) == PRESENT; }
  public void clear() { map.clear(); }
  @SuppressWarnings("unchecked") public Object clone() {
    HashSet<E> s;
    try { s = (HashSet<E>) super.clone(); } catch (CloneNotSupportedException e) { throw new InternalError(e); }
    s.map = (HashMap<E, Object>) map.clone();
    return s;
  }
  private void writeObject(java.io.ObjectOutputStream s) throws java.io.IOException {
    s.defaultWriteObject();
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
