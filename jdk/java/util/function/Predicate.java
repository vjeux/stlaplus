package java.util.function;

@FunctionalInterface
public interface Predicate<T> {
  boolean test(T t);
  default Predicate<T> and(Predicate<? super T> o) { return t -> test(t) && o.test(t); }
  default Predicate<T> or(Predicate<? super T> o) { return t -> test(t) || o.test(t); }
  default Predicate<T> negate() { return t -> !test(t); }
  static <T> Predicate<T> isEqual(Object o) { return t -> java.util.Objects.equals(o, t); }
  @SuppressWarnings("unchecked") static <T> Predicate<T> not(Predicate<? super T> o) { return (Predicate<T>) o.negate(); }
}
