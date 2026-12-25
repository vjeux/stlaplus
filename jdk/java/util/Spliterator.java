package java.util;

/** Only a carrier for an iterator, to make a stream from. */
public final class Spliterator<T> {
  public static final int ORDERED = 16;
  public final Iterator<T> it;
  public Spliterator(Iterator<T> it) { this.it = it; }
}
