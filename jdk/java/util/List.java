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
  default void replaceAll(UnaryOperator<E> f) { for (ListIterator<E> i = listIterator(); i.hasNext(); ) i.set(f.apply(i.next())); }
  @SuppressWarnings("unchecked") default void sort(Comparator<? super E> c) {
    Object[] a = toArray();
    Arrays.sort(a, (Comparator<Object>) c);
    ListIterator<E> i = listIterator();
    for (Object e : a) { i.next(); i.set((E) e); }
  }
  default E getFirst() { if (isEmpty()) throw new NoSuchElementException(); return get(0); }
  default E getLast() { if (isEmpty()) throw new NoSuchElementException(); return get(size() - 1); }

  static <E> List<E> of() { return new Fixed<>(); }
  static <E> List<E> of(E a) { return new Fixed<>(a); }
  static <E> List<E> of(E a, E b) { return new Fixed<>(a, b); }
  static <E> List<E> of(E a, E b, E c) { return new Fixed<>(a, b, c); }
  static <E> List<E> of(E a, E b, E c, E d) { return new Fixed<>(a, b, c, d); }
  static <E> List<E> of(E a, E b, E c, E d, E e) { return new Fixed<>(a, b, c, d, e); }
  static <E> List<E> of(E a, E b, E c, E d, E e, E f) { return new Fixed<>(a, b, c, d, e, f); }
  static <E> List<E> of(E a, E b, E c, E d, E e, E f, E g) { return new Fixed<>(a, b, c, d, e, f, g); }
  static <E> List<E> of(E a, E b, E c, E d, E e, E f, E g, E h) { return new Fixed<>(a, b, c, d, e, f, g, h); }
  static <E> List<E> of(E a, E b, E c, E d, E e, E f, E g, E h, E i) { return new Fixed<>(a, b, c, d, e, f, g, h, i); }
  static <E> List<E> of(E a, E b, E c, E d, E e, E f, E g, E h, E i, E j) { return new Fixed<>(a, b, c, d, e, f, g, h, i, j); }
  @SafeVarargs static <E> List<E> of(E... elements) { return elements.length == 0 ? new Fixed<>() : new Fixed<>(elements.clone()); }
  @SuppressWarnings("unchecked") static <E> List<E> copyOf(Collection<? extends E> c) { return c instanceof Fixed ? (List<E>) c : new Fixed<>((E[]) c.toArray()); }

  /** The immutable lists of `List.of`. They hold no nulls. */
  final class Fixed<E> extends AbstractList<E> implements RandomAccess, java.io.Serializable {
    private final E[] a;
    @SafeVarargs Fixed(E... a) { this.a = a; for (E e : a) Objects.requireNonNull(e); }
    public E get(int i) { return a[i]; }
    public int size() { return a.length; }
    public boolean contains(Object o) { return indexOf(Objects.requireNonNull(o)) >= 0; }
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
