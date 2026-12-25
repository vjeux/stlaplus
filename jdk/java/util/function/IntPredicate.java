package java.util.function;

@FunctionalInterface
public interface IntPredicate {
  boolean test(int v);
  default IntPredicate negate() { return v -> !test(v); }
  default IntPredicate and(IntPredicate other) { java.util.Objects.requireNonNull(other); return v -> test(v) && other.test(v); }
  default IntPredicate or(IntPredicate other) { java.util.Objects.requireNonNull(other); return v -> test(v) || other.test(v); }
}
