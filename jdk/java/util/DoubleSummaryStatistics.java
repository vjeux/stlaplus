package java.util;

import java.util.function.DoubleConsumer;

public class DoubleSummaryStatistics implements DoubleConsumer {
  private long count;
  // Kahan's summation: the sum, what it lost, and a plain sum for infinities.
  private double sum, lost, plain, min = Double.POSITIVE_INFINITY, max = Double.NEGATIVE_INFINITY;
  public DoubleSummaryStatistics() {}
  public DoubleSummaryStatistics(long count, double min, double max, double sum) {
    if (count < 0) throw new IllegalArgumentException("Negative count value");
    if (count == 0) return;
    if (min > max) throw new IllegalArgumentException("Minimum greater than maximum");
    this.count = count; this.min = min; this.max = max; this.sum = sum; plain = sum;
  }
  public void accept(double v) { count++; plain += v; add(v); min = Math.min(min, v); max = Math.max(max, v); }
  private void add(double v) { double t = v - lost, w = sum + t; lost = w - sum - t; sum = w; }
  public void combine(DoubleSummaryStatistics other) { count += other.count; plain += other.plain; add(other.sum); add(-other.lost); min = Math.min(min, other.min); max = Math.max(max, other.max); }
  public final double getSum() { double t = sum - lost; return Double.isNaN(t) && Double.isInfinite(plain) ? plain : t; }
  public final long getCount() { return count; }
  public final double getMin() { return min; }
  public final double getMax() { return max; }
  public final double getAverage() { return count > 0 ? getSum() / count : 0; }
  public String toString() { return String.format("%s{count=%d, sum=%f, min=%f, average=%f, max=%f}", getClass().getSimpleName(), count, getSum(), min, getAverage(), max); }
}
