package java.math;

public final class MathContext implements java.io.Serializable {
  public static final MathContext UNLIMITED = new MathContext(0, RoundingMode.HALF_UP), DECIMAL32 = new MathContext(7, RoundingMode.HALF_EVEN), DECIMAL64 = new MathContext(16, RoundingMode.HALF_EVEN), DECIMAL128 = new MathContext(34, RoundingMode.HALF_EVEN);
  final int precision;
  final RoundingMode mode;
  public MathContext(int p) { this(p, RoundingMode.HALF_UP); }
  public MathContext(int p, RoundingMode setRoundingMode) { if (p < 0) throw new IllegalArgumentException("Digits < 0"); precision = p; mode = java.util.Objects.requireNonNull(setRoundingMode); }
  public int getPrecision() { return precision; }
  public RoundingMode getRoundingMode() { return mode; }
}
