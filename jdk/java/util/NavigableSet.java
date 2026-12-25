package java.util;

public interface NavigableSet<E> extends SortedSet<E> {
  E lower(E e);
  E floor(E e);
  E ceiling(E e);
  E higher(E e);
  E pollFirst();
  E pollLast();
  Iterator<E> descendingIterator();
  NavigableSet<E> descendingSet();
  NavigableSet<E> subSet(E a, boolean ai, E b, boolean bi);
  NavigableSet<E> headSet(E b, boolean bi);
  NavigableSet<E> tailSet(E a, boolean ai);
}
