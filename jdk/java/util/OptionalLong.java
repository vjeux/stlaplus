package java.util;

import java.util.function.*;

public final class OptionalLong {
  private static final OptionalLong EMPTY = new OptionalLong(false, 0);
  private final boolean present;
  private final long value;
  private OptionalLong(boolean p, long v) { present = p; value = v; }
  public static OptionalLong empty() { return EMPTY; }
  public static OptionalLong of(long v) { return new OptionalLong(true, v); }
  public long getAsLong() { if (!present) throw new NoSuchElementException("No value present"); return value; }
  public long orElseThrow() { return getAsLong(); }
  public <X extends Throwable> long orElseThrow(Supplier<? extends X> exceptionSupplier) throws X { if (!present) throw exceptionSupplier.get(); return value; }
  public boolean isPresent() { return present; }
  public boolean isEmpty() { return !present; }
  public void ifPresent(LongConsumer action) { if (present) action.accept(value); }
  public long orElse(long d) { return present ? value : d; }
  public long orElseGet(LongSupplier supplier) { return present ? value : supplier.getAsLong(); }
  public boolean equals(Object obj) { return obj instanceof OptionalLong && present == ((OptionalLong) obj).present && Long.compare(value, ((OptionalLong) obj).value) == 0; }
  public int hashCode() { return present ? Long.hashCode(value) : 0; }
  public String toString() { return present ? "OptionalLong[" + value + "]" : "OptionalLong.empty"; }
  public void ifPresentOrElse(java.util.function.LongConsumer action, Runnable emptyAction) { if (isPresent()) action.accept(getAsLong()); else emptyAction.run(); }
  public java.util.stream.LongStream stream() { return isPresent() ? java.util.stream.LongStream.of(getAsLong()) : java.util.stream.LongStream.empty(); }
}
