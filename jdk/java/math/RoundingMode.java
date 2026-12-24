package java.math;

public enum RoundingMode { UP, DOWN, CEILING, FLOOR, HALF_UP, HALF_DOWN, HALF_EVEN, UNNECESSARY;
  public static RoundingMode valueOf(int m) { if (m < 0 || m > 7) throw new IllegalArgumentException("Invalid rounding mode"); return values()[m]; }
}
