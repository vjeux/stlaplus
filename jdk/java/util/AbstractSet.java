package java.util;

public abstract class AbstractSet<E> extends AbstractCollection<E> implements Set<E> {
  protected AbstractSet() {}
  public boolean equals(Object o) {
    if (o == this) return true;
    if (!(o instanceof Set)) return false;
    Collection<?> c = (Collection<?>) o;
    if (c.size() != size()) return false;
    try { return containsAll(c); } catch (ClassCastException | NullPointerException x) { return false; }
  }
  public int hashCode() { int h = 0; for (E e : this) if (e != null) h += e.hashCode(); return h; }
  public boolean removeAll(Collection<?> c) {
    Objects.requireNonNull(c);
    boolean r = false;
    if (size() > c.size()) { for (Object e : c) r |= remove(e); }
    else for (Iterator<E> i = iterator(); i.hasNext(); ) if (c.contains(i.next())) { i.remove(); r = true; }
    return r;
  }
}
