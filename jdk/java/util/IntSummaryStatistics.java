package java.util;

import java.util.function.IntConsumer;

public class IntSummaryStatistics implements IntConsumer {
  private long count;
  private long sum;
  private int min = Integer.MAX_VALUE, max = Integer.MIN_VALUE;
  public IntSummaryStatistics() {}
  public IntSummaryStatistics(long count, int min, int max, long sum) {
    if (count < 0) throw new IllegalArgumentException("Negative count value");
    if (count == 0) return;
    if (min > max) throw new IllegalArgumentException("Minimum greater than maximum");
    this.count = count; this.min = min; this.max = max; this.sum = sum;
  }
  public void accept(int v) { count++; sum += v; min = Math.min(min, v); max = Math.max(max, v); }
  public void combine(IntSummaryStatistics other) { count += other.count; sum += other.sum; min = Math.min(min, other.min); max = Math.max(max, other.max); }
  public final long getSum() { return sum; }
  public final long getCount() { return count; }
  public final int getMin() { return min; }
  public final int getMax() { return max; }
  public final double getAverage() { return count > 0 ? (double) getSum() / count : 0; }
  public String toString() { return String.format("%s{count=%d, sum=%d, min=%d, average=%f, max=%d}", getClass().getSimpleName(), count, getSum(), min, getAverage(), max); }
}
