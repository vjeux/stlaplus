package java.util.function;

@FunctionalInterface
public interface IntPredicate {
  boolean test(int v);
  default IntPredicate negate() { return v -> !test(v); }
}
