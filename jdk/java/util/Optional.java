package java.util;

import java.util.function.*;
import java.util.stream.Stream;

public final class Optional<T> {
  private static final Optional<?> EMPTY = new Optional<>(null);
  private final T value;
  private Optional(T v) { value = v; }
  @SuppressWarnings("unchecked") public static <T> Optional<T> empty() { return (Optional<T>) EMPTY; }
  public static <T> Optional<T> of(T v) { return new Optional<>(Objects.requireNonNull(v)); }
  public static <T> Optional<T> ofNullable(T v) { return v == null ? empty() : new Optional<>(v); }
  public T get() { if (value == null) throw new NoSuchElementException("No value present"); return value; }
  public T orElseThrow() { return get(); }
  public <X extends Throwable> T orElseThrow(Supplier<? extends X> f) throws X { if (value == null) throw f.get(); return value; }
  public boolean isPresent() { return value != null; }
  public boolean isEmpty() { return value == null; }
  public void ifPresent(Consumer<? super T> f) { if (value != null) f.accept(value); }
  public void ifPresentOrElse(Consumer<? super T> f, Runnable r) { if (value != null) f.accept(value); else r.run(); }
  public Optional<T> filter(Predicate<? super T> f) { Objects.requireNonNull(f); return value == null || f.test(value) ? this : empty(); }
  public <U> Optional<U> map(Function<? super T, ? extends U> f) { Objects.requireNonNull(f); return value == null ? empty() : ofNullable(f.apply(value)); }
  @SuppressWarnings("unchecked") public <U> Optional<U> flatMap(Function<? super T, ? extends Optional<? extends U>> f) { Objects.requireNonNull(f); return value == null ? empty() : (Optional<U>) Objects.requireNonNull(f.apply(value)); }
  @SuppressWarnings("unchecked") public Optional<T> or(Supplier<? extends Optional<? extends T>> f) { Objects.requireNonNull(f); return value != null ? this : (Optional<T>) f.get(); }
  public Stream<T> stream() { return value == null ? Stream.empty() : Stream.of(value); }
  public T orElse(T d) { return value != null ? value : d; }
  public T orElseGet(Supplier<? extends T> f) { return value != null ? value : f.get(); }
  public boolean equals(Object o) { return o instanceof Optional && Objects.equals(value, ((Optional<?>) o).value); }
  public int hashCode() { return Objects.hashCode(value); }
  public String toString() { return value == null ? "Optional.empty" : "Optional[" + value + "]"; }
}
