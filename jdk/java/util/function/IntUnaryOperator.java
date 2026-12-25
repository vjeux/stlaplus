package java.util.function;

@FunctionalInterface
public interface IntUnaryOperator {
  int applyAsInt(int v);
  default IntUnaryOperator compose(IntUnaryOperator before) { java.util.Objects.requireNonNull(before); return v -> applyAsInt(before.applyAsInt(v)); }
  default IntUnaryOperator andThen(IntUnaryOperator after) { java.util.Objects.requireNonNull(after); return v -> after.applyAsInt(applyAsInt(v)); }
  static IntUnaryOperator identity() { return v -> v; }
}
