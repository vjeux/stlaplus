package java.util.stream;

import java.util.*;
import java.util.function.*;

public final class LongStream implements BaseStream<Long> {
  private final BooleanSupplier more;
  private final LongSupplier get;
  private boolean used;
  /** How many numbers come, if that is known without looking at them: see `count`. */
  private LongSupplier size;
  LongStream sized(LongSupplier n) { size = n; return this; }
  LongStream(BooleanSupplier more, LongSupplier get) { this.more = more; this.get = get; }
  private void take() { if (used) throw new IllegalStateException("stream has already been operated upon or closed"); used = true; }
  public void close() {}
  private static final class At { int i; long l; long n; long v; boolean ready, on; }
  public static LongStream of(long... values) { At s = new At(); return new LongStream(() -> s.i < values.length, () -> values[s.i++]).sized(() -> values.length); }
  public static LongStream empty() { return of(new long[0]); }
  public static LongStream generate(LongSupplier s) { return new LongStream(() -> true, s); }
  public static LongStream iterate(long a, LongUnaryOperator f) { At s = new At(); return new LongStream(() -> true, () -> { s.v = s.on ? f.applyAsLong(s.v) : a; s.on = true; return s.v; }); }
  public static LongStream concat(LongStream a, LongStream b) { a.take(); b.take(); return new LongStream(() -> a.more.getAsBoolean() || b.more.getAsBoolean(), () -> a.more.getAsBoolean() ? a.get.getAsLong() : b.get.getAsLong()); }
  public static LongStream range(long a, long b) { At s = new At(); s.l = a; return new LongStream(() -> s.l < b, () -> (long) s.l++).sized(() -> a >= b ? 0 : b - a); }
  public static LongStream rangeClosed(long a, long b) { At s = new At(); s.l = a; s.on = a <= b; return new LongStream(() -> s.on, () -> { long v = s.l; if (v == b) s.on = false; else s.l++; return (long) v; }).sized(() -> a > b ? 0 : b - a + 1 <= 0 ? -1 : b - a + 1); }
  /** Looks ahead for the next element that passes. */
  private LongStream pull(BooleanSupplier advance, At s) { return new LongStream(() -> { if (!s.ready) s.ready = advance.getAsBoolean(); return s.ready; }, () -> { if (!s.ready && !advance.getAsBoolean()) throw new NoSuchElementException(); s.ready = false; return s.v; }); }
  public LongStream filter(LongPredicate f) { take(); At s = new At(); return pull(() -> { while (more.getAsBoolean()) { s.v = get.getAsLong(); if (f.test(s.v)) return true; } return false; }, s); }
  public LongStream limit(long n) { take(); At s = new At(); return new LongStream(() -> s.n < n && more.getAsBoolean(), () -> { s.n++; return get.getAsLong(); }); }
  public LongStream skip(long n) { take(); At s = new At(); return new LongStream(() -> { while (s.n < n && more.getAsBoolean()) { get.getAsLong(); s.n++; } return more.getAsBoolean(); }, get); }
  public LongStream takeWhile(LongPredicate predicate) { take(); At s = new At(); return pull(() -> { if (s.on || !more.getAsBoolean()) return false; s.v = get.getAsLong(); s.on = !predicate.test(s.v); return !s.on; }, s); }
  public LongStream peek(LongConsumer f) { return map(v -> { f.accept(v); return v; }); }
  public LongStream map(LongUnaryOperator f) { take(); return new LongStream(more, () -> f.applyAsLong(get.getAsLong())).sized(size); }
  public IntStream mapToInt(LongToIntFunction f) { take(); return new IntStream(more, () -> f.applyAsInt(get.getAsLong())).sized(size); }
  public DoubleStream mapToDouble(LongToDoubleFunction f) { take(); return new DoubleStream(more, () -> f.applyAsDouble(get.getAsLong())).sized(size); }
  public DoubleStream asDoubleStream() { take(); return new DoubleStream(more, () -> get.getAsLong()).sized(size); }
  public <U> Stream<U> mapToObj(LongFunction<? extends U> f) { take(); return Stream.over(new Iterator<U>() { public boolean hasNext() { return more.getAsBoolean(); } public U next() { return f.apply(get.getAsLong()); } }).sized(size); }
  public Stream<Long> boxed() { return mapToObj(v -> v); }
  public LongStream sorted() { take(); LongStream from = new LongStream(more, get); long[][] a = {null}; At s = new At(); return new LongStream(() -> { if (a[0] == null) { a[0] = from.toArray(); Arrays.sort(a[0]); } return s.i < a[0].length; }, () -> { if (a[0] == null) { a[0] = from.toArray(); Arrays.sort(a[0]); } return a[0][s.i++]; }).sized(size); }
  public LongStream distinct() { Set<Long> seen = new HashSet<>(); return filter(v -> seen.add(v)); }
  public LongStream parallel() { return this; }
  public LongStream sequential() { return this; }
  public LongStream unordered() { return this; }
  public void forEach(LongConsumer f) { take(); while (more.getAsBoolean()) f.accept(get.getAsLong()); }
  public void forEachOrdered(LongConsumer f) { forEach(f); }
  public long[] toArray() { take(); long[] a = new long[16]; int n = 0; while (more.getAsBoolean()) { if (n == a.length) a = Arrays.copyOf(a, n * 2); a[n++] = get.getAsLong(); } return Arrays.copyOf(a, n); }
  public long reduce(long z, LongBinaryOperator f) { take(); long r = z; while (more.getAsBoolean()) r = f.applyAsLong(r, get.getAsLong()); return r; }
  public OptionalLong reduce(LongBinaryOperator f) { take(); if (!more.getAsBoolean()) return OptionalLong.empty(); long r = get.getAsLong(); while (more.getAsBoolean()) r = f.applyAsLong(r, get.getAsLong()); return OptionalLong.of(r); }
  public long sum() { return reduce(0, (x, y) -> x + y); }
  public OptionalLong min() { return reduce((x, y) -> Math.min(x, y)); }
  public OptionalLong max() { return reduce((x, y) -> Math.max(x, y)); }
  public long count() { long n = size == null ? -1 : size.getAsLong(); take(); if (n >= 0) return n; n = 0; while (more.getAsBoolean()) { get.getAsLong(); n++; } return n; }
  public OptionalDouble average() { take(); double s = 0; long n = 0; while (more.getAsBoolean()) { s += get.getAsLong(); n++; } return n == 0 ? OptionalDouble.empty() : OptionalDouble.of(s / n); }
  public boolean anyMatch(LongPredicate f) { take(); while (more.getAsBoolean()) if (f.test(get.getAsLong())) return true; return false; }
  public boolean allMatch(LongPredicate f) { take(); while (more.getAsBoolean()) if (!f.test(get.getAsLong())) return false; return true; }
  public boolean noneMatch(LongPredicate f) { return !anyMatch(f); }
  public OptionalLong findFirst() { take(); return more.getAsBoolean() ? OptionalLong.of(get.getAsLong()) : OptionalLong.empty(); }
  public OptionalLong findAny() { return findFirst(); }
  public LongSummaryStatistics summaryStatistics() { LongSummaryStatistics s = new LongSummaryStatistics(); forEach(v -> s.accept(v)); return s; }
  public Iterator<Long> iterator() { return boxed().iterator(); }
  public <R> R collect(Supplier<R> s, ObjLongConsumer<R> a, BiConsumer<R, R> c) { R r = s.get(); forEach(v -> a.accept(r, v)); return r; }
}
