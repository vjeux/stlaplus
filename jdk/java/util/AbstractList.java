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
    if (at < 0 || at > size()) throw new IndexOutOfBoundsException("Index: " + at + ", Size: " + size());
    return new Walk<>(this, at);
  }
  /** What an iterator says at the end. Lists that know their elements themselves say it without a cause. */
  NoSuchElementException end(IndexOutOfBoundsException e) { return new NoSuchElementException(e.toString(), e); }

  static final class Walk<E> implements ListIterator<E> {
    private final AbstractList<E> l;
    private int at, last = -1, expected;
    Walk(AbstractList<E> l, int at) { this.l = l; this.at = at; expected = l.modCount; }
    private void check() { if (l.modCount != expected) throw new ConcurrentModificationException(); }
    public boolean hasNext() { return at != l.size(); }
    // The list itself says where it ends, and may do so later than its size.
    public E next() {
      check();
      try { E e = l.get(at); last = at++; return e; } catch (IndexOutOfBoundsException e) { check(); throw l.end(e); }
    }
    public boolean hasPrevious() { return at != 0; }
    public E previous() {
      check();
      try { E e = l.get(at - 1); last = --at; return e; } catch (IndexOutOfBoundsException e) { check(); throw l.end(e); }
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
    int n = size();
    if (a < 0) throw new IndexOutOfBoundsException("fromIndex = " + a);
    if (b > n) throw new IndexOutOfBoundsException("toIndex = " + b);
    if (a > b) throw new IllegalArgumentException("fromIndex(" + a + ") > toIndex(" + b + ")");
    return this instanceof RandomAccess ? new RandomAccessSubList<>(this, null, a, b - a) : new SubList<>(this, null, a, b - a);
  }
  /** A part of a list. All calls go to the list itself, also from a part of a part; `up` is the part that this one is taken from. */
  static class SubList<E> extends AbstractList<E> {
    private final AbstractList<E> l;
    private final SubList<E> up;
    private final int off;
    private int n;
    SubList(AbstractList<E> l, SubList<E> up, int off, int n) { this.l = l; this.up = up; this.off = off; this.n = n; modCount = l.modCount; }
    private void add(int i) { if (i < 0 || i > n) throw new IndexOutOfBoundsException("Index: " + i + ", Size: " + n); }
    private void same() { if (l.modCount != modCount) throw new ConcurrentModificationException(); }
    private void grown(int by) { for (SubList<E> s = this; s != null; s = s.up) { s.n += by; s.modCount = l.modCount; } }
    public int size() { same(); return n; }
    public E get(int i) { Objects.checkIndex(i, n); same(); return l.get(off + i); }
    public E set(int i, E e) { Objects.checkIndex(i, n); same(); return l.set(off + i, e); }
    public void add(int i, E e) { add(i); same(); l.add(off + i, e); grown(1); }
    public E remove(int i) { Objects.checkIndex(i, n); same(); E e = l.remove(off + i); grown(-1); return e; }
    protected void removeRange(int a, int b) { same(); l.removeRange(off + a, off + b); grown(a - b); }
    public boolean addAll(Collection<? extends E> c) { return addAll(n, c); }
    public boolean addAll(int i, Collection<? extends E> c) { add(i); int k = c.size(); if (k == 0) return false; same(); l.addAll(off + i, c); grown(k); return true; }
    public List<E> subList(int a, int b) {
      if (a < 0) throw new IndexOutOfBoundsException("fromIndex = " + a);
      if (b > n) throw new IndexOutOfBoundsException("toIndex = " + b);
      if (a > b) throw new IllegalArgumentException("fromIndex(" + a + ") > toIndex(" + b + ")");
      return part(a, b);
    }
    List<E> part(int a, int b) { return this instanceof RandomAccess ? new RandomAccessSubList<>(l, this, off + a, b - a) : new SubList<>(l, this, off + a, b - a); }
    public Iterator<E> iterator() { return listIterator(); }
    public ListIterator<E> listIterator(int at) {
      same();
      add(at);
      ListIterator<E> i = l.listIterator(off + at);
      return new ListIterator<E>() {
        public boolean hasNext() { return nextIndex() < n; }
        public E next() { if (hasNext()) return i.next(); throw new NoSuchElementException(); }
        public boolean hasPrevious() { return previousIndex() >= 0; }
        public E previous() { if (hasPrevious()) return i.previous(); throw new NoSuchElementException(); }
        public int nextIndex() { return i.nextIndex() - off; }
        public int previousIndex() { return i.previousIndex() - off; }
        public void remove() { i.remove(); grown(-1); }
        public void set(E e) { i.set(e); }
        public void add(E e) { i.add(e); grown(1); }
      };
    }
  }
  static final class RandomAccessSubList<E> extends SubList<E> implements RandomAccess {
    RandomAccessSubList(AbstractList<E> l, SubList<E> up, int off, int n) { super(l, up, off, n); }
  }

  public boolean equals(Object o) {
    if (o == this) return true;
    if (!(o instanceof List)) return false;
    ListIterator<E> i = listIterator();
    ListIterator<?> k = ((List<?>) o).listIterator();
    while (i.hasNext() && k.hasNext()) { E a = i.next(); Object b = k.next(); if (!(a == null ? b == null : a.equals(b))) return false; }
    return !i.hasNext() && !k.hasNext();
  }
  public int hashCode() { int h = 1; for (E e : this) h = 31 * h + (e == null ? 0 : e.hashCode()); return h; }
}
