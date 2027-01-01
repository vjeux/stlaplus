package java.util;

public class ArrayDeque<E> extends AbstractCollection<E> implements Deque<E>, Cloneable, java.io.Serializable {
  private Object[] a;
  private int head, n;

  public ArrayDeque() { this(16); }
  public ArrayDeque(int cap) { a = new Object[Math.max(cap, 1)]; }
  public ArrayDeque(Collection<? extends E> c) { this(c.size()); all(c); }
  private void all(Collection<? extends E> c) { c.forEach(this::addLast); }
  public boolean addAll(Collection<? extends E> c) { int had = n; c.size(); all(c); return n > had; } // Java asks for the size first, too
  private int slot(int i) { int k = head + i; return k >= a.length ? k - a.length : k; }
  @SuppressWarnings("unchecked") private E at(int i) { return (E) a[slot(i)]; }
  private void room() {
    if (n < a.length) return;
    Object[] b = new Object[n * 2 + 2];
    for (int i = 0; i < n; i++) b[i] = a[slot(i)];
    a = b;
    head = 0;
  }
  public int size() { return n; }
  public boolean isEmpty() { return n == 0; }
  public void addFirst(E e) { Objects.requireNonNull(e); room(); head = head == 0 ? a.length - 1 : head - 1; a[head] = e; n++; }
  public void addLast(E e) { Objects.requireNonNull(e); room(); a[slot(n)] = e; n++; }
  public boolean offerFirst(E e) { addFirst(e); return true; }
  public boolean offerLast(E e) { addLast(e); return true; }
  public E pollFirst() { if (n == 0) return null; E e = at(0); a[head] = null; head = slot(1); n--; return e; }
  public E pollLast() { if (n == 0) return null; E e = at(n - 1); a[slot(n - 1)] = null; n--; return e; }
  public E removeFirst() { E e = pollFirst(); if (e == null) throw new NoSuchElementException(); return e; }
  public E removeLast() { E e = pollLast(); if (e == null) throw new NoSuchElementException(); return e; }
  public E peekFirst() { return n == 0 ? null : at(0); }
  public E peekLast() { return n == 0 ? null : at(n - 1); }
  public E getFirst() { E e = peekFirst(); if (e == null) throw new NoSuchElementException(); return e; }
  public E getLast() { E e = peekLast(); if (e == null) throw new NoSuchElementException(); return e; }
  public boolean add(E e) { addLast(e); return true; }
  public boolean offer(E e) { addLast(e); return true; }
  public E remove() { return removeFirst(); }
  public E poll() { return pollFirst(); }
  public E element() { return getFirst(); }
  public E peek() { return peekFirst(); }
  public void push(E e) { addFirst(e); }
  public E pop() { return removeFirst(); }
  private void drop(int i) { for (; i < n - 1; i++) a[slot(i)] = a[slot(i + 1)]; a[slot(n - 1)] = null; n--; }
  public boolean removeFirstOccurrence(Object o) { for (int i = 0; i < n; i++) if (a[slot(i)].equals(o)) { drop(i); return true; } return false; }
  public boolean removeLastOccurrence(Object o) { for (int i = n - 1; i >= 0; i--) if (a[slot(i)].equals(o)) { drop(i); return true; } return false; }
  public boolean remove(Object o) { return removeFirstOccurrence(o); }
  public boolean contains(Object o) { for (int i = 0; i < n; i++) if (a[slot(i)].equals(o)) return true; return false; }
  public void clear() { while (n > 0) pollFirst(); head = 0; }
  @SuppressWarnings("unchecked") public ArrayDeque<E> clone() {
    try { ArrayDeque<E> d = (ArrayDeque<E>) super.clone(); d.a = a.clone(); return d; } catch (CloneNotSupportedException e) { throw new InternalError(e); }
  }
  /** All that is there at the beginning, also if this changes meanwhile. If something came or went behind the last one, it says so at the end. */
  @Override public void forEach(java.util.function.Consumer<? super E> f) {
    Objects.requireNonNull(f); final Object[] b = a; final int from = head, k = n, end = slot(n);
    for (int i = 0; i < k; i++) { int j = from + i; @SuppressWarnings("unchecked") E e = (E) b[j >= b.length ? j - b.length : j]; f.accept(e); }
    if (a != b || slot(n) != end) throw new ConcurrentModificationException();
  }
  public Iterator<E> iterator() {
    return new Iterator<E>() {
      int i;
      public boolean hasNext() { return i < n; }
      public E next() { if (i >= n) throw new NoSuchElementException(); return at(i++); }
      public void remove() { drop(--i); }
    };
  }
  public Iterator<E> descendingIterator() {
    return new Iterator<E>() {
      int i = n - 1;
      public boolean hasNext() { return i >= 0; }
      public E next() { if (i < 0) throw new NoSuchElementException(); return at(i--); }
      public void remove() { drop(i + 1); }
    };
  }
  private void writeObject(java.io.ObjectOutputStream s) throws java.io.IOException { s.defaultWriteObject(); s.writeInt(n); for (E e : this) s.writeObject(e); }
  @SuppressWarnings("unchecked") private void readObject(java.io.ObjectInputStream s) throws java.io.IOException, ClassNotFoundException { s.defaultReadObject(); int k = s.readInt(); a = new Object[Math.max(k, 1)]; for (; k > 0; k--) add((E) s.readObject()); }
}
