package java.util.stream;

import java.util.Spliterator;

public final class StreamSupport {
  public static <T> Stream<T> stream(Spliterator<T> spliterator, boolean parallel) { return Stream.over(spliterator.it); }
}
