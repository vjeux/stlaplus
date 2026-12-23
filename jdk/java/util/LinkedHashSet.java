package java.util;

public class LinkedHashSet<E> extends HashSet<E> implements Set<E> {
  public LinkedHashSet() { super(new LinkedHashMap<E, Object>()); }
  public LinkedHashSet(int cap) { super(new LinkedHashMap<E, Object>(cap)); }
  public LinkedHashSet(int cap, float load) { super(new LinkedHashMap<E, Object>(cap, load)); }
  public LinkedHashSet(Collection<? extends E> c) { super(new LinkedHashMap<E, Object>(HashMap.capacityFor(Math.max(c.size(), 12)))); addAll(c); }
  @SuppressWarnings("unchecked") public Object clone() { LinkedHashSet<E> s = new LinkedHashSet<>(); s.map = (HashMap<E, Object>) map.clone(); return s; }
}
