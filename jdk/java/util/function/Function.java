package java.util.function;

@FunctionalInterface
public interface Function<T, R> {
  R apply(T t);
  default <V> Function<V, R> compose(Function<? super V, ? extends T> o) { return v -> apply(o.apply(v)); }
  default <V> Function<T, V> andThen(Function<? super R, ? extends V> o) { return t -> o.apply(apply(t)); }
  static <T> Function<T, T> identity() { return t -> t; }
}
