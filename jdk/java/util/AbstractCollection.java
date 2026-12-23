package java.util;

import java.lang.reflect.Array;

public abstract class AbstractCollection<E> implements Collection<E> {
  protected AbstractCollection() {}
  public abstract Iterator<E> iterator();
  public abstract int size();
  public boolean isEmpty() { return size() == 0; }
  public boolean contains(Object o) {
    for (Iterator<E> i = iterator(); i.hasNext(); ) { E e = i.next(); if (o == null ? e == null : o.equals(e)) return true; }
    return false;
  }
  public Object[] toArray() {
    Object[] r = new Object[size()];
    int n = 0;
    for (Iterator<E> i = iterator(); i.hasNext(); ) { if (n == r.length) r = Arrays.copyOf(r, n * 2 + 1); r[n++] = i.next(); }
    return n == r.length ? r : Arrays.copyOf(r, n);
  }
  @SuppressWarnings("unchecked") public <T> T[] toArray(T[] a) {
    Object[] v = toArray();
    if (a.length < v.length) a = (T[]) Array.newInstance(a.getClass().getComponentType(), v.length);
    System.arraycopy(v, 0, a, 0, v.length);
    if (a.length > v.length) a[v.length] = null;
    return a;
  }
  public boolean add(E e) { throw new UnsupportedOperationException(); }
  public boolean remove(Object o) {
    for (Iterator<E> i = iterator(); i.hasNext(); ) { E e = i.next(); if (o == null ? e == null : o.equals(e)) { i.remove(); return true; } }
    return false;
  }
  public boolean containsAll(Collection<?> c) { for (Object o : c) if (!contains(o)) return false; return true; }
  public boolean addAll(Collection<? extends E> c) { boolean r = false; for (E e : c) if (add(e)) r = true; return r; }
  public boolean removeAll(Collection<?> c) {
    Objects.requireNonNull(c);
    boolean r = false;
    for (Iterator<E> i = iterator(); i.hasNext(); ) if (c.contains(i.next())) { i.remove(); r = true; }
    return r;
  }
  public boolean retainAll(Collection<?> c) {
    Objects.requireNonNull(c);
    boolean r = false;
    for (Iterator<E> i = iterator(); i.hasNext(); ) if (!c.contains(i.next())) { i.remove(); r = true; }
    return r;
  }
  public void clear() { for (Iterator<E> i = iterator(); i.hasNext(); ) { i.next(); i.remove(); } }
  public String toString() {
    Iterator<E> i = iterator();
    if (!i.hasNext()) return "[]";
    StringBuilder b = new StringBuilder("[");
    while (true) {
      E e = i.next();
      b.append(e == this ? "(this Collection)" : e);
      if (!i.hasNext()) return b.append(']').toString();
      b.append(", ");
    }
  }
}
