package java.util;

import java.util.function.*;

public final class OptionalInt {
  private static final OptionalInt EMPTY = new OptionalInt(false, 0);
  private final boolean present;
  private final int value;
  private OptionalInt(boolean p, int v) { present = p; value = v; }
  public static OptionalInt empty() { return EMPTY; }
  public static OptionalInt of(int v) { return new OptionalInt(true, v); }
  public int getAsInt() { if (!present) throw new NoSuchElementException("No value present"); return value; }
  public int orElseThrow() { return getAsInt(); }
  public <X extends Throwable> int orElseThrow(Supplier<? extends X> f) throws X { if (!present) throw f.get(); return value; }
  public boolean isPresent() { return present; }
  public boolean isEmpty() { return !present; }
  public void ifPresent(IntConsumer f) { if (present) f.accept(value); }
  public int orElse(int d) { return present ? value : d; }
  public int orElseGet(IntSupplier f) { return present ? value : f.getAsInt(); }
  public boolean equals(Object o) { return o instanceof OptionalInt && present == ((OptionalInt) o).present && Integer.compare(value, ((OptionalInt) o).value) == 0; }
  public int hashCode() { return present ? Integer.hashCode(value) : 0; }
  public String toString() { return present ? "OptionalInt[" + value + "]" : "OptionalInt.empty"; }
  public void ifPresentOrElse(java.util.function.IntConsumer f, Runnable r) { if (isPresent()) f.accept(getAsInt()); else r.run(); }
  public java.util.stream.IntStream stream() { return isPresent() ? java.util.stream.IntStream.of(getAsInt()) : java.util.stream.IntStream.empty(); }
}
