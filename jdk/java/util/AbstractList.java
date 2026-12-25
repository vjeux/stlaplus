package java.util;

public abstract class AbstractList<E> extends AbstractCollection<E> implements List<E> {
  protected transient int modCount;

  protected AbstractList() {}
  public boolean add(E e) { add(size(), e); return true; }
  public abstract E get(int i);
  public E set(int i, E element) { throw new UnsupportedOperationException(); }
  public void add(int i, E element) { throw new UnsupportedOperationException(); }
  public E remove(int i) { throw new UnsupportedOperationException(); }
  public int indexOf(Object o) {
    for (ListIterator<E> i = listIterator(); i.hasNext(); ) { E e = i.next(); if (o == null ? e == null : o.equals(e)) return i.previousIndex(); }
    return -1;
  }
  public int lastIndexOf(Object o) {
    for (ListIterator<E> i = listIterator(size()); i.hasPrevious(); ) { E e = i.previous(); if (o == null ? e == null : o.equals(e)) return i.nextIndex(); }
    return -1;
  }
  public void clear() { removeRange(0, size()); }
  public boolean addAll(int at, Collection<? extends E> c) {
    if (at < 0 || at > size()) throw new IndexOutOfBoundsException("Index: " + at + ", Size: " + size());
    boolean r = false;
    for (E e : c) { add(at++, e); r = true; }
    return r;
  }
  protected void removeRange(int a, int b) { ListIterator<E> i = listIterator(a); for (int k = a; k < b; k++) { i.next(); i.remove(); } }
  public Iterator<E> iterator() { return new Walk<>(this, 0); }
  public ListIterator<E> listIterator() { return listIterator(0); }
  public ListIterator<E> listIterator(int at) {
    if (at < 0 || at > size()) throw new IndexOutOfBoundsException("Index: " + at);
    return new Walk<>(this, at);
  }

  static final class Walk<E> implements ListIterator<E> {
    private final AbstractList<E> l;
    private int at, last = -1, expected;
    Walk(AbstractList<E> l, int at) { this.l = l; this.at = at; expected = l.modCount; }
    private void check() { if (l.modCount != expected) throw new ConcurrentModificationException(); }
    public boolean hasNext() { return at != l.size(); }
    public E next() {
      check();
      if (at >= l.size()) throw new NoSuchElementException();
      E e = l.get(at);
      last = at++;
      return e;
    }
    public boolean hasPrevious() { return at != 0; }
    public E previous() {
      check();
      if (at <= 0) throw new NoSuchElementException();
      E e = l.get(at - 1);
      last = --at;
      return e;
    }
    public int nextIndex() { return at; }
    public int previousIndex() { return at - 1; }
    public void remove() {
      if (last < 0) throw new IllegalStateException();
      check();
      l.remove(last);
      if (last < at) at--;
      last = -1;
      expected = l.modCount;
    }
    public void set(E e) { if (last < 0) throw new IllegalStateException(); check(); l.set(last, e); expected = l.modCount; }
    public void add(E e) { check(); l.add(at++, e); last = -1; expected = l.modCount; }
  }

  public List<E> subList(int a, int b) {
    if (a < 0) throw new IndexOutOfBoundsException("fromIndex = " + a);
    if (b > size()) throw new IndexOutOfBoundsException("toIndex = " + b);
    if (a > b) throw new IllegalArgumentException("fromIndex(" + a + ") > toIndex(" + b + ")");
    return new Sub<>(this, a, b - a);
  }
  static final class Sub<E> extends AbstractList<E> implements RandomAccess {
    private final AbstractList<E> l;
    private final int off;
    private int n;
    Sub(AbstractList<E> l, int off, int n) { this.l = l; this.off = off; this.n = n; modCount = l.modCount; }
    private void check(int i, int n) { if (i < 0 || i >= n) throw new IndexOutOfBoundsException("Index " + i + " out of bounds for length " + n); }
    private void same() { if (l.modCount != modCount) throw new ConcurrentModificationException(); }
    public int size() { same(); return n; }
    public E get(int i) { check(i, n); same(); return l.get(off + i); }
    public E set(int i, E e) { check(i, n); same(); return l.set(off + i, e); }
    public void add(int i, E e) { check(i, n + 1); same(); l.add(off + i, e); modCount = l.modCount; n++; }
    public E remove(int i) { check(i, n); same(); E e = l.remove(off + i); modCount = l.modCount; n--; return e; }
    protected void removeRange(int a, int b) { same(); l.removeRange(off + a, off + b); modCount = l.modCount; n -= b - a; }
  }

  public boolean equals(Object o) {
    if (o == this) return true;
    if (!(o instanceof List)) return false;
    Iterator<E> i = iterator();
    Iterator<?> k = ((List<?>) o).iterator();
    while (i.hasNext() && k.hasNext()) { E a = i.next(); Object b = k.next(); if (!(a == null ? b == null : a.equals(b))) return false; }
    return !i.hasNext() && !k.hasNext();
  }
  public int hashCode() { int h = 1; for (E e : this) h = 31 * h + (e == null ? 0 : e.hashCode()); return h; }
}
