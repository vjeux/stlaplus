package java.util.concurrent.atomic;

public class LongAdder extends Number {
  private final AtomicLong v = new AtomicLong();
  public LongAdder() {}
  public void add(long d) { v.getAndAdd(d); }
  public void increment() { v.getAndAdd(1); }
  public void decrement() { v.getAndAdd(-1); }
  public long sum() { return v.get(); }
  public void reset() { v.set(0); }
  public long sumThenReset() { return v.getAndSet(0); }
  public int intValue() { return (int) sum(); }
  public long longValue() { return sum(); }
  public float floatValue() { return sum(); }
  public double doubleValue() { return sum(); }
  public String toString() { return Long.toString(sum()); }
}
