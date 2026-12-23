package java.util;

import java.util.function.*;

public interface Comparator<T> {
  int compare(T a, T b);
  boolean equals(Object o);
  default Comparator<T> reversed() { return Collections.reverseOrder(this); }
  default Comparator<T> thenComparing(Comparator<? super T> o) { return (a, b) -> { int r = compare(a, b); return r != 0 ? r : o.compare(a, b); }; }
  default <U> Comparator<T> thenComparing(Function<? super T, ? extends U> k, Comparator<? super U> c) { return thenComparing(comparing(k, c)); }
  default <U extends Comparable<? super U>> Comparator<T> thenComparing(Function<? super T, ? extends U> k) { return thenComparing(comparing(k)); }
  default Comparator<T> thenComparingInt(ToIntFunction<? super T> k) { return thenComparing(comparingInt(k)); }
  default Comparator<T> thenComparingLong(ToLongFunction<? super T> k) { return thenComparing(comparingLong(k)); }
  static <T extends Comparable<? super T>> Comparator<T> naturalOrder() { @SuppressWarnings("unchecked") Comparator<T> c = (Comparator<T>) (Comparator<?>) Comparators.NaturalOrderComparator.INSTANCE; return c; }
  static <T extends Comparable<? super T>> Comparator<T> reverseOrder() { return Collections.reverseOrder(); }
  static <T, U> Comparator<T> comparing(Function<? super T, ? extends U> k, Comparator<? super U> c) { return (a, b) -> c.compare(k.apply(a), k.apply(b)); }
  static <T, U extends Comparable<? super U>> Comparator<T> comparing(Function<? super T, ? extends U> k) { return (a, b) -> k.apply(a).compareTo(k.apply(b)); }
  static <T> Comparator<T> comparingInt(ToIntFunction<? super T> k) { return (a, b) -> Integer.compare(k.applyAsInt(a), k.applyAsInt(b)); }
  static <T> Comparator<T> comparingLong(ToLongFunction<? super T> k) { return (a, b) -> Long.compare(k.applyAsLong(a), k.applyAsLong(b)); }
  static <T> Comparator<T> comparingDouble(ToDoubleFunction<? super T> k) { return (a, b) -> Double.compare(k.applyAsDouble(a), k.applyAsDouble(b)); }
  static <T> Comparator<T> nullsFirst(Comparator<? super T> c) { return (a, b) -> a == null ? (b == null ? 0 : -1) : b == null ? 1 : c.compare(a, b); }
  static <T> Comparator<T> nullsLast(Comparator<? super T> c) { return (a, b) -> a == null ? (b == null ? 0 : 1) : b == null ? -1 : c.compare(a, b); }
  default Comparator<T> thenComparingDouble(java.util.function.ToDoubleFunction<? super T> f) { return thenComparing(comparingDouble(f)); }
}
