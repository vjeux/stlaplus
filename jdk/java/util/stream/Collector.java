package java.util.stream;

import java.util.*;
import java.util.function.*;

public interface Collector<T, A, R> {
  enum Characteristics { CONCURRENT, UNORDERED, IDENTITY_FINISH }
  Supplier<A> supplier();
  BiConsumer<A, T> accumulator();
  BinaryOperator<A> combiner();
  Function<A, R> finisher();
  Set<Characteristics> characteristics();
  static <T, A, R> Collector<T, A, R> of(Supplier<A> s, BiConsumer<A, T> a, BinaryOperator<A> c, Function<A, R> f, Characteristics... k) { if (s == null || a == null || c == null || f == null || k == null) throw new NullPointerException(); return new Collectors.Simple<>(s, a, c, f); }
  @SuppressWarnings("unchecked") static <T, R> Collector<T, R, R> of(Supplier<R> s, BiConsumer<R, T> a, BinaryOperator<R> c, Characteristics... k) { if (s == null || a == null || c == null || k == null) throw new NullPointerException(); return new Collectors.Simple<>(s, a, c, r -> r); }
}
