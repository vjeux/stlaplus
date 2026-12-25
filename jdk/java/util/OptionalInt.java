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
  public <X extends Throwable> int orElseThrow(Supplier<? extends X> exceptionSupplier) throws X { if (!present) throw exceptionSupplier.get(); return value; }
  public boolean isPresent() { return present; }
  public boolean isEmpty() { return !present; }
  public void ifPresent(IntConsumer action) { if (present) action.accept(value); }
  public int orElse(int d) { return present ? value : d; }
  public int orElseGet(IntSupplier supplier) { return present ? value : supplier.getAsInt(); }
  public boolean equals(Object obj) { return obj instanceof OptionalInt && present == ((OptionalInt) obj).present && Integer.compare(value, ((OptionalInt) obj).value) == 0; }
  public int hashCode() { return present ? Integer.hashCode(value) : 0; }
  public String toString() { return present ? "OptionalInt[" + value + "]" : "OptionalInt.empty"; }
  public void ifPresentOrElse(java.util.function.IntConsumer action, Runnable emptyAction) { if (isPresent()) action.accept(getAsInt()); else emptyAction.run(); }
  public java.util.stream.IntStream stream() { return isPresent() ? java.util.stream.IntStream.of(getAsInt()) : java.util.stream.IntStream.empty(); }
}
