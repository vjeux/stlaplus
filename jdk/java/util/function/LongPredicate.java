package java.util.function;

@FunctionalInterface
public interface LongPredicate {
  boolean test(long v);
  default LongPredicate and(LongPredicate other) { java.util.Objects.requireNonNull(other); return v -> test(v) && other.test(v); }
  default LongPredicate or(LongPredicate other) { java.util.Objects.requireNonNull(other); return v -> test(v) || other.test(v); }
  default LongPredicate negate() { return v -> !test(v); }
}
