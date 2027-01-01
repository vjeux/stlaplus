package java.util.stream;

import java.util.*;
import java.util.function.*;

public final class DoubleStream implements BaseStream<Double> {
  private final BooleanSupplier more;
  private final DoubleSupplier get;
  private boolean used;
  /** How many numbers come, if that is known without looking at them: see `count`. */
  private LongSupplier size;
  DoubleStream sized(LongSupplier n) { size = n; return this; }
  DoubleStream(BooleanSupplier more, DoubleSupplier get) { this.more = more; this.get = get; }
  private void take() { if (used) throw new IllegalStateException("stream has already been operated upon or closed"); used = true; }
  public void close() {}
  private static final class At { int i; long l; long n; double v; boolean ready, on; }
  public static DoubleStream of(double... values) { At s = new At(); return new DoubleStream(() -> s.i < values.length, () -> values[s.i++]).sized(() -> values.length); }
  public static DoubleStream empty() { return of(new double[0]); }
  public static DoubleStream generate(DoubleSupplier s) { return new DoubleStream(() -> true, s); }
  public static DoubleStream iterate(double a, DoubleUnaryOperator f) { At s = new At(); return new DoubleStream(() -> true, () -> { s.v = s.on ? f.applyAsDouble(s.v) : a; s.on = true; return s.v; }); }
  public static DoubleStream concat(DoubleStream a, DoubleStream b) { a.take(); b.take(); return new DoubleStream(() -> a.more.getAsBoolean() || b.more.getAsBoolean(), () -> a.more.getAsBoolean() ? a.get.getAsDouble() : b.get.getAsDouble()); }
  /** Looks ahead for the next element that passes. */
  private DoubleStream pull(BooleanSupplier advance, At s) { return new DoubleStream(() -> { if (!s.ready) s.ready = advance.getAsBoolean(); return s.ready; }, () -> { if (!s.ready && !advance.getAsBoolean()) throw new NoSuchElementException(); s.ready = false; return s.v; }); }
  public DoubleStream filter(DoublePredicate f) { take(); At s = new At(); return pull(() -> { while (more.getAsBoolean()) { s.v = get.getAsDouble(); if (f.test(s.v)) return true; } return false; }, s); }
  public DoubleStream limit(long n) { take(); At s = new At(); return new DoubleStream(() -> s.n < n && more.getAsBoolean(), () -> { s.n++; return get.getAsDouble(); }); }
  public DoubleStream skip(long n) { take(); At s = new At(); return new DoubleStream(() -> { while (s.n < n && more.getAsBoolean()) { get.getAsDouble(); s.n++; } return more.getAsBoolean(); }, get); }
  public DoubleStream takeWhile(DoublePredicate predicate) { take(); At s = new At(); return pull(() -> { if (s.on || !more.getAsBoolean()) return false; s.v = get.getAsDouble(); s.on = !predicate.test(s.v); return !s.on; }, s); }
  public DoubleStream peek(DoubleConsumer f) { return map(v -> { f.accept(v); return v; }); }
  public DoubleStream map(DoubleUnaryOperator f) { take(); return new DoubleStream(more, () -> f.applyAsDouble(get.getAsDouble())).sized(size); }
  public <U> Stream<U> mapToObj(DoubleFunction<? extends U> f) { take(); return Stream.over(new Iterator<U>() { public boolean hasNext() { return more.getAsBoolean(); } public U next() { return f.apply(get.getAsDouble()); } }).sized(size); }
  public Stream<Double> boxed() { return mapToObj(v -> v); }
  public DoubleStream sorted() { take(); DoubleStream from = new DoubleStream(more, get); double[][] a = {null}; At s = new At(); return new DoubleStream(() -> { if (a[0] == null) { a[0] = from.toArray(); Arrays.sort(a[0]); } return s.i < a[0].length; }, () -> { if (a[0] == null) { a[0] = from.toArray(); Arrays.sort(a[0]); } return a[0][s.i++]; }).sized(size); }
  public DoubleStream distinct() { Set<Double> seen = new HashSet<>(); return filter(v -> seen.add(v)); }
  public DoubleStream parallel() { return this; }
  public DoubleStream sequential() { return this; }
  public DoubleStream unordered() { return this; }
  public void forEach(DoubleConsumer f) { take(); while (more.getAsBoolean()) f.accept(get.getAsDouble()); }
  public void forEachOrdered(DoubleConsumer f) { forEach(f); }
  public double[] toArray() { take(); double[] a = new double[16]; int n = 0; while (more.getAsBoolean()) { if (n == a.length) a = Arrays.copyOf(a, n * 2); a[n++] = get.getAsDouble(); } return Arrays.copyOf(a, n); }
  public double reduce(double z, DoubleBinaryOperator f) { take(); double r = z; while (more.getAsBoolean()) r = f.applyAsDouble(r, get.getAsDouble()); return r; }
  public OptionalDouble reduce(DoubleBinaryOperator f) { take(); if (!more.getAsBoolean()) return OptionalDouble.empty(); double r = get.getAsDouble(); while (more.getAsBoolean()) r = f.applyAsDouble(r, get.getAsDouble()); return OptionalDouble.of(r); }
  public double sum() { return reduce(0, (x, y) -> x + y); }
  public OptionalDouble min() { return reduce((x, y) -> Math.min(x, y)); }
  public OptionalDouble max() { return reduce((x, y) -> Math.max(x, y)); }
  public long count() { long n = size == null ? -1 : size.getAsLong(); take(); if (n >= 0) return n; n = 0; while (more.getAsBoolean()) { get.getAsDouble(); n++; } return n; }
  public OptionalDouble average() { take(); double s = 0; long n = 0; while (more.getAsBoolean()) { s += get.getAsDouble(); n++; } return n == 0 ? OptionalDouble.empty() : OptionalDouble.of(s / n); }
  public boolean anyMatch(DoublePredicate f) { take(); while (more.getAsBoolean()) if (f.test(get.getAsDouble())) return true; return false; }
  public boolean allMatch(DoublePredicate f) { take(); while (more.getAsBoolean()) if (!f.test(get.getAsDouble())) return false; return true; }
  public boolean noneMatch(DoublePredicate f) { return !anyMatch(f); }
  public OptionalDouble findFirst() { take(); return more.getAsBoolean() ? OptionalDouble.of(get.getAsDouble()) : OptionalDouble.empty(); }
  public OptionalDouble findAny() { return findFirst(); }
  public DoubleSummaryStatistics summaryStatistics() { DoubleSummaryStatistics s = new DoubleSummaryStatistics(); forEach(v -> s.accept(v)); return s; }
  public Iterator<Double> iterator() { return boxed().iterator(); }
  public <R> R collect(Supplier<R> s, ObjDoubleConsumer<R> a, BiConsumer<R, R> c) { R r = s.get(); forEach(v -> a.accept(r, v)); return r; }
}
