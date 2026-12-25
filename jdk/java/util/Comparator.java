package java.util;

import java.util.function.*;

public interface Comparator<T> {
  int compare(T a, T b);
  boolean equals(Object o);
  default Comparator<T> reversed() { return Collections.reverseOrder(this); }
  default Comparator<T> thenComparing(Comparator<? super T> other) { return (a, b) -> { int r = compare(a, b); return r != 0 ? r : other.compare(a, b); }; }
  default <U> Comparator<T> thenComparing(Function<? super T, ? extends U> keyExtractor, Comparator<? super U> keyComparator) { return thenComparing(comparing(keyExtractor, keyComparator)); }
  default <U extends Comparable<? super U>> Comparator<T> thenComparing(Function<? super T, ? extends U> keyExtractor) { return thenComparing(comparing(keyExtractor)); }
  default Comparator<T> thenComparingInt(ToIntFunction<? super T> keyExtractor) { return thenComparing(comparingInt(keyExtractor)); }
  default Comparator<T> thenComparingLong(ToLongFunction<? super T> keyExtractor) { return thenComparing(comparingLong(keyExtractor)); }
  static <T extends Comparable<? super T>> Comparator<T> naturalOrder() { @SuppressWarnings("unchecked") Comparator<T> c = (Comparator<T>) (Comparator<?>) Comparators.NaturalOrderComparator.INSTANCE; return c; }
  static <T extends Comparable<? super T>> Comparator<T> reverseOrder() { return Collections.reverseOrder(); }
  static <T, U> Comparator<T> comparing(Function<? super T, ? extends U> keyExtractor, Comparator<? super U> keyComparator) { return (a, b) -> keyComparator.compare(keyExtractor.apply(a), keyExtractor.apply(b)); }
  static <T, U extends Comparable<? super U>> Comparator<T> comparing(Function<? super T, ? extends U> keyExtractor) { return (a, b) -> keyExtractor.apply(a).compareTo(keyExtractor.apply(b)); }
  static <T> Comparator<T> comparingInt(ToIntFunction<? super T> keyExtractor) { return (a, b) -> Integer.compare(keyExtractor.applyAsInt(a), keyExtractor.applyAsInt(b)); }
  static <T> Comparator<T> comparingLong(ToLongFunction<? super T> keyExtractor) { return (a, b) -> Long.compare(keyExtractor.applyAsLong(a), keyExtractor.applyAsLong(b)); }
  static <T> Comparator<T> comparingDouble(ToDoubleFunction<? super T> keyExtractor) { return (a, b) -> Double.compare(keyExtractor.applyAsDouble(a), keyExtractor.applyAsDouble(b)); }
  static <T> Comparator<T> nullsFirst(Comparator<? super T> comparator) { return (a, b) -> a == null ? (b == null ? 0 : -1) : b == null ? 1 : comparator.compare(a, b); }
  static <T> Comparator<T> nullsLast(Comparator<? super T> comparator) { return (a, b) -> a == null ? (b == null ? 0 : 1) : b == null ? -1 : comparator.compare(a, b); }
  default Comparator<T> thenComparingDouble(java.util.function.ToDoubleFunction<? super T> keyExtractor) { return thenComparing(comparingDouble(keyExtractor)); }
}
