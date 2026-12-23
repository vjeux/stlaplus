package java.lang;

import java.util.Iterator;
import java.util.Spliterator;
import java.util.function.Consumer;

public interface Iterable<T> {
  Iterator<T> iterator();
  default void forEach(Consumer<? super T> f) { java.util.Objects.requireNonNull(f); for (T t : this) f.accept(t); }
  default Spliterator<T> spliterator() { return new Spliterator<T>(iterator()); }
}
