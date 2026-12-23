package java.util;

import java.util.function.Consumer;

public interface Iterator<E> {
  boolean hasNext();
  E next();
  default void remove() { throw new UnsupportedOperationException("remove"); }
  default void forEachRemaining(Consumer<? super E> f) { while (hasNext()) f.accept(next()); }
}
