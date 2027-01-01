package java.util;

public class LinkedList<E> extends AbstractSequentialList<E> implements List<E>, Deque<E>, Cloneable, java.io.Serializable {
  private static final class Node<E> { E item; Node<E> prev, next; Node(Node<E> p, E e, Node<E> n) { item = e; prev = p; next = n; } }
  private Node<E> first, last;
  private int n;

  public LinkedList() {}
  public LinkedList(Collection<? extends E> c) { addAll(c); }
  private void before(Node<E> at, E e) {
    Node<E> p = at == null ? last : at.prev, x = new Node<>(p, e, at);
    if (p == null) first = x; else p.next = x;
    if (at == null) last = x; else at.prev = x;
    n++;
    modCount++;
  }
  private E unlink(Node<E> x) {
    if (x.prev == null) first = x.next; else x.prev.next = x.next;
    if (x.next == null) last = x.prev; else x.next.prev = x.prev;
    n--;
    modCount++;
    return x.item;
  }
  private Node<E> node(int i) {
    if (i < n >> 1) { Node<E> x = first; while (i-- > 0) x = x.next; return x; }
    Node<E> x = last;
    for (int k = n - 1; k > i; k--) x = x.prev;
    return x;
  }
  private void check(int i) { if (i < 0 || i >= n) throw new IndexOutOfBoundsException("Index: " + i + ", Size: " + n); }
  public int size() { return n; }
  public E getFirst() { if (first == null) throw new NoSuchElementException(); return first.item; }
  public E getLast() { if (last == null) throw new NoSuchElementException(); return last.item; }
  public E removeFirst() { if (first == null) throw new NoSuchElementException(); return unlink(first); }
  public E removeLast() { if (last == null) throw new NoSuchElementException(); return unlink(last); }
  public void addFirst(E e) { before(first, e); }
  public void addLast(E e) { before(null, e); }
  public boolean add(E e) { before(null, e); return true; }
  public boolean contains(Object o) { return indexOf(o) >= 0; }
  public int indexOf(Object o) { int i = 0; for (Node<E> x = first; x != null; x = x.next, i++) if (Objects.equals(o, x.item)) return i; return -1; }
  public boolean remove(Object o) { return removeFirstOccurrence(o); }
  public boolean removeFirstOccurrence(Object o) { for (Node<E> x = first; x != null; x = x.next) if (Objects.equals(o, x.item)) { unlink(x); return true; } return false; }
  public boolean removeLastOccurrence(Object o) { for (Node<E> x = last; x != null; x = x.prev) if (Objects.equals(o, x.item)) { unlink(x); return true; } return false; }
  public boolean addAll(Collection<? extends E> c) { return addAll(n, c); }
  /** The array comes first: the other list can be this one. */
  @SuppressWarnings("unchecked") public boolean addAll(int i, Collection<? extends E> c) {
    if (i < 0 || i > n) throw new IndexOutOfBoundsException("Index: " + i + ", Size: " + n);
    Object[] a = c.toArray(); int k = a.length; Node<E> at = i == n ? null : node(i); for (int j = 0; j < k; j++) before(at, (E) a[j]); return k > 0;
  }
  public void clear() { first = last = null; n = 0; modCount++; }
  public E get(int i) { check(i); return node(i).item; }
  public E set(int i, E element) { check(i); Node<E> x = node(i); E o = x.item; x.item = element; return o; }
  public void add(int i, E element) { if (i < 0 || i > n) throw new IndexOutOfBoundsException("Index: " + i + ", Size: " + n); before(i == n ? null : node(i), element); }
  public E remove(int i) { check(i); return unlink(node(i)); }
  public E peek() { return first == null ? null : first.item; }
  public E element() { return getFirst(); }
  public E poll() { return first == null ? null : unlink(first); }
  public E remove() { return removeFirst(); }
  public boolean offer(E e) { return add(e); }
  public boolean offerFirst(E e) { addFirst(e); return true; }
  public boolean offerLast(E e) { addLast(e); return true; }
  public E peekFirst() { return peek(); }
  public E peekLast() { return last == null ? null : last.item; }
  public E pollFirst() { return poll(); }
  public E pollLast() { return last == null ? null : unlink(last); }
  public void push(E e) { addFirst(e); }
  public E pop() { return removeFirst(); }
  @SuppressWarnings("unchecked") public Object clone() {
    LinkedList<E> l;
    try { l = (LinkedList<E>) super.clone(); } catch (CloneNotSupportedException e) { throw new InternalError(e); }
    l.first = l.last = null;
    l.n = l.modCount = 0;
    for (Node<E> x = first; x != null; x = x.next) l.add(x.item);
    return l;
  }
  public ListIterator<E> listIterator(int at) {
    if (at < 0 || at > n) throw new IndexOutOfBoundsException("Index: " + at + ", Size: " + n);
    return new ListIterator<E>() {
      private Node<E> next = at == n ? null : node(at), last0;
      private int i = at, expected = modCount;
      private void check() { if (modCount != expected) throw new ConcurrentModificationException(); }
      public boolean hasNext() { return i < n; }
      public E next() { check(); if (i >= n) throw new NoSuchElementException(); last0 = next; next = next.next; i++; return last0.item; }
      public boolean hasPrevious() { return i > 0; }
      public E previous() { check(); if (i <= 0) throw new NoSuchElementException(); last0 = next = next == null ? last : next.prev; i--; return last0.item; }
      public int nextIndex() { return i; }
      public int previousIndex() { return i - 1; }
      public void remove() { check(); if (last0 == null) throw new IllegalStateException(); if (next == last0) next = last0.next; else i--; unlink(last0); last0 = null; expected++; }
      public void set(E e) { if (last0 == null) throw new IllegalStateException(); check(); last0.item = e; }
      public void add(E e) { check(); last0 = null; before(next, e); i++; expected++; }
    };
  }
  public Iterator<E> descendingIterator() {
    ListIterator<E> i = listIterator(n);
    return new Iterator<E>() { public boolean hasNext() { return i.hasPrevious(); } public E next() { return i.previous(); } public void remove() { i.remove(); } };
  }
  private void writeObject(java.io.ObjectOutputStream s) throws java.io.IOException { s.defaultWriteObject(); s.writeInt(n); for (Object x : this) s.writeObject(x); }
  @SuppressWarnings("unchecked") private void readObject(java.io.ObjectInputStream s) throws java.io.IOException, ClassNotFoundException { s.defaultReadObject(); for (int k = s.readInt(); k > 0; k--) before(null, (E) s.readObject()); }
}
