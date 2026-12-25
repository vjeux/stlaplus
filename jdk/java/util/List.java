package java.util;

import java.util.function.UnaryOperator;

public interface List<E> extends Collection<E> {
  E get(int i);
  E set(int i, E e);
  void add(int i, E e);
  E remove(int i);
  boolean add(E e);
  boolean remove(Object o);
  int indexOf(Object o);
  int lastIndexOf(Object o);
  boolean addAll(int i, Collection<? extends E> c);
  ListIterator<E> listIterator();
  ListIterator<E> listIterator(int i);
  List<E> subList(int a, int b);
  default void replaceAll(UnaryOperator<E> operator) { for (ListIterator<E> i = listIterator(); i.hasNext(); ) i.set(operator.apply(i.next())); }
  @SuppressWarnings("unchecked") default void sort(Comparator<? super E> c) {
    Object[] a = toArray();
    Arrays.sort(a, (Comparator<Object>) c);
    ListIterator<E> i = listIterator();
    for (Object e : a) { i.next(); i.set((E) e); }
  }
  default E getFirst() { if (isEmpty()) throw new NoSuchElementException(); return get(0); }
  default E getLast() { if (isEmpty()) throw new NoSuchElementException(); return get(size() - 1); }

  static <E> List<E> of() { return new Fixed<>(); }
  static <E> List<E> of(E e1) { return new Fixed<>(e1); }
  static <E> List<E> of(E e1, E e2) { return new Fixed<>(e1, e2); }
  static <E> List<E> of(E e1, E e2, E e3) { return new Fixed<>(e1, e2, e3); }
  static <E> List<E> of(E e1, E e2, E e3, E e4) { return new Fixed<>(e1, e2, e3, e4); }
  static <E> List<E> of(E e1, E e2, E e3, E e4, E e5) { return new Fixed<>(e1, e2, e3, e4, e5); }
  static <E> List<E> of(E e1, E e2, E e3, E e4, E e5, E e6) { return new Fixed<>(e1, e2, e3, e4, e5, e6); }
  static <E> List<E> of(E e1, E e2, E e3, E e4, E e5, E e6, E e7) { return new Fixed<>(e1, e2, e3, e4, e5, e6, e7); }
  static <E> List<E> of(E e1, E e2, E e3, E e4, E e5, E e6, E e7, E e8) { return new Fixed<>(e1, e2, e3, e4, e5, e6, e7, e8); }
  static <E> List<E> of(E e1, E e2, E e3, E e4, E e5, E e6, E e7, E e8, E e9) { return new Fixed<>(e1, e2, e3, e4, e5, e6, e7, e8, e9); }
  static <E> List<E> of(E e1, E e2, E e3, E e4, E e5, E e6, E e7, E e8, E e9, E e10) { return new Fixed<>(e1, e2, e3, e4, e5, e6, e7, e8, e9, e10); }
  @SafeVarargs static <E> List<E> of(E... elements) { return elements.length == 0 ? new Fixed<>() : new Fixed<>(elements.clone()); }
  @SuppressWarnings("unchecked") static <E> List<E> copyOf(Collection<? extends E> coll) { return coll instanceof Fixed ? (List<E>) coll : new Fixed<>((E[]) coll.toArray()); }

  /** The immutable lists of `List.of`. They hold no nulls. */
  final class Fixed<E> extends AbstractList<E> implements RandomAccess, java.io.Serializable {
    private final E[] a;
    @SafeVarargs Fixed(E... a) { this.a = a; for (E e : a) Objects.requireNonNull(e); }
    public E get(int i) { return a[i]; }
    public int size() { return a.length; }
    public boolean contains(Object o) { return indexOf(Objects.requireNonNull(o)) >= 0; }
    NoSuchElementException end(IndexOutOfBoundsException e) { return new NoSuchElementException(); }
    private static UnsupportedOperationException no() { return new UnsupportedOperationException(); }
    public boolean add(E e) { throw no(); }
    public boolean addAll(Collection<? extends E> c) { throw no(); }
    public void clear() { throw no(); }
    public boolean remove(Object o) { throw no(); }
    public boolean removeAll(Collection<?> c) { throw no(); }
    public boolean retainAll(Collection<?> c) { throw no(); }
    public void sort(Comparator<? super E> c) { throw no(); }
    private Object writeReplace() { return new CollSer(CollSer.LIST, (Object[]) a); }
  }
}
