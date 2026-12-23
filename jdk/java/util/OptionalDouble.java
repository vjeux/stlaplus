package java.util;

import java.util.function.*;

public final class OptionalDouble {
  private static final OptionalDouble EMPTY = new OptionalDouble(false, 0);
  private final boolean present;
  private final double value;
  private OptionalDouble(boolean p, double v) { present = p; value = v; }
  public static OptionalDouble empty() { return EMPTY; }
  public static OptionalDouble of(double v) { return new OptionalDouble(true, v); }
  public double getAsDouble() { if (!present) throw new NoSuchElementException("No value present"); return value; }
  public double orElseThrow() { return getAsDouble(); }
  public <X extends Throwable> double orElseThrow(Supplier<? extends X> f) throws X { if (!present) throw f.get(); return value; }
  public boolean isPresent() { return present; }
  public boolean isEmpty() { return !present; }
  public void ifPresent(DoubleConsumer f) { if (present) f.accept(value); }
  public double orElse(double d) { return present ? value : d; }
  public double orElseGet(DoubleSupplier f) { return present ? value : f.getAsDouble(); }
  public boolean equals(Object o) { return o instanceof OptionalDouble && present == ((OptionalDouble) o).present && Double.compare(value, ((OptionalDouble) o).value) == 0; }
  public int hashCode() { return present ? Double.hashCode(value) : 0; }
  public String toString() { return present ? "OptionalDouble[" + value + "]" : "OptionalDouble.empty"; }
  public void ifPresentOrElse(java.util.function.DoubleConsumer f, Runnable r) { if (isPresent()) f.accept(getAsDouble()); else r.run(); }
  public java.util.stream.DoubleStream stream() { return isPresent() ? java.util.stream.DoubleStream.of(getAsDouble()) : java.util.stream.DoubleStream.empty(); }
}
