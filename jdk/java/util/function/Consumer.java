package java.util.function;

@FunctionalInterface
public interface Consumer<T> {
  void accept(T t);
  default Consumer<T> andThen(Consumer<? super T> o) { return t -> { accept(t); o.accept(t); }; }
}
