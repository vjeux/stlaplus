package java.util.function;

@FunctionalInterface
public interface DoubleUnaryOperator {
  double applyAsDouble(double v);
  default DoubleUnaryOperator compose(DoubleUnaryOperator before) { java.util.Objects.requireNonNull(before); return v -> applyAsDouble(before.applyAsDouble(v)); }
  default DoubleUnaryOperator andThen(DoubleUnaryOperator after) { java.util.Objects.requireNonNull(after); return v -> after.applyAsDouble(applyAsDouble(v)); }
  static DoubleUnaryOperator identity() { return v -> v; }
}
