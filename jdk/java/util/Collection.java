package java.util;

import java.util.function.IntFunction;
import java.util.function.Predicate;
import java.util.stream.Stream;

public interface Collection<E> extends Iterable<E> {
  int size();
  boolean isEmpty();
  boolean contains(Object o);
  Object[] toArray();
  <T> T[] toArray(T[] a);
  default <T> T[] toArray(IntFunction<T[]> generator) { return toArray(generator.apply(0)); }
  boolean add(E e);
  boolean remove(Object o);
  boolean containsAll(Collection<?> c);
  boolean addAll(Collection<? extends E> c);
  boolean removeAll(Collection<?> c);
  boolean retainAll(Collection<?> c);
  default boolean removeIf(Predicate<? super E> filter) {
    boolean r = false;
    for (Iterator<E> i = iterator(); i.hasNext(); ) if (filter.test(i.next())) { i.remove(); r = true; }
    return r;
  }
  void clear();
  boolean equals(Object o);
  int hashCode();
  default Stream<E> stream() { return Stream.over(iterator()); }
  default Stream<E> parallelStream() { return stream(); }
}
