package java.util;

public interface Enumeration<E> {
  boolean hasMoreElements();
  E nextElement();
  default Iterator<E> asIterator() {
    Enumeration<E> e = this;
    return new Iterator<E>() {
      public boolean hasNext() { return e.hasMoreElements(); }
      public E next() { return e.nextElement(); }
    };
  }
}
