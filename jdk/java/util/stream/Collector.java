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
  static <T, A, R> Collector<T, A, R> of(Supplier<A> supplier, BiConsumer<A, T> accumulator, BinaryOperator<A> combiner, Function<A, R> finisher, Characteristics... characteristics) { if (supplier == null || accumulator == null || combiner == null || finisher == null || characteristics == null) throw new NullPointerException(); return new Collectors.Simple<>(supplier, accumulator, combiner, finisher); }
  @SuppressWarnings("unchecked") static <T, R> Collector<T, R, R> of(Supplier<R> supplier, BiConsumer<R, T> accumulator, BinaryOperator<R> combiner, Characteristics... characteristics) { if (supplier == null || accumulator == null || combiner == null || characteristics == null) throw new NullPointerException(); return new Collectors.Simple<>(supplier, accumulator, combiner, r -> r); }
}
