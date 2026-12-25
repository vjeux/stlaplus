package java.util.function;

@FunctionalInterface
public interface LongUnaryOperator {
  long applyAsLong(long v);
  default LongUnaryOperator compose(LongUnaryOperator before) { java.util.Objects.requireNonNull(before); return v -> applyAsLong(before.applyAsLong(v)); }
  default LongUnaryOperator andThen(LongUnaryOperator after) { java.util.Objects.requireNonNull(after); return v -> after.applyAsLong(applyAsLong(v)); }
  static LongUnaryOperator identity() { return v -> v; }
}
