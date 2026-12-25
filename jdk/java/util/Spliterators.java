package java.util;

public final class Spliterators {
  private Spliterators() {}
  public static <T> Spliterator<T> spliteratorUnknownSize(Iterator<? extends T> iterator, int kind) { return new Spliterator<T>(new Iterator<T>() { @Override public boolean hasNext() { return iterator.hasNext(); } @Override public T next() { return iterator.next(); } }); }
}
