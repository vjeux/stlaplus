package java.util.function;

@FunctionalInterface
public interface DoublePredicate {
  boolean test(double v);
  default DoublePredicate and(DoublePredicate other) { java.util.Objects.requireNonNull(other); return v -> test(v) && other.test(v); }
  default DoublePredicate or(DoublePredicate other) { java.util.Objects.requireNonNull(other); return v -> test(v) || other.test(v); }
  default DoublePredicate negate() { return v -> !test(v); }
}
