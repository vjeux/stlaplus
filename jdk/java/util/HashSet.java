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
  @SuppressWarnings("unchecked") public Object clone() { return new HashSet<>((HashMap<E, Object>) map.clone()); }
  private void writeObject(java.io.ObjectOutputStream o) throws java.io.IOException {
    o.defaultWriteObject();
    o.writeInt(map.table != null ? map.table.length : map.threshold > 0 ? map.threshold : 16);
    o.writeFloat(map.loadFactor);
    o.writeInt(map.size());
    for (E e : map.keySet()) o.writeObject(e);
  }
  @SuppressWarnings("unchecked") private void readObject(java.io.ObjectInputStream i) throws java.io.IOException, ClassNotFoundException {
    i.defaultReadObject();
    int cap = i.readInt();
    float l = i.readFloat();
    int n = i.readInt();
    cap = (int) Math.min(n * Math.min(1 / l, 4f), 1 << 30);
    map = this instanceof LinkedHashSet ? new LinkedHashMap<>(cap, l) : new HashMap<>(cap, l);
    for (; n > 0; n--) map.put((E) i.readObject(), PRESENT);
  }
}
