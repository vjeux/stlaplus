package java.util;

public final class Spliterators {
  private Spliterators() {}
  public static <T> Spliterator<T> spliteratorUnknownSize(Iterator<? extends T> i, int kind) { return new Spliterator<T>(new Iterator<T>() { @Override public boolean hasNext() { return i.hasNext(); } @Override public T next() { return i.next(); } }); }
}
