package java.util.stream;

import java.util.*;
import java.util.function.*;

public final class IntStream implements BaseStream<Integer> {
  private final BooleanSupplier more;
  private final IntSupplier get;
  private boolean used;
  /** How many numbers come, if that is known without looking at them: see `count`. */
  private LongSupplier size;
  IntStream sized(LongSupplier n) { size = n; return this; }
  IntStream(BooleanSupplier more, IntSupplier get) { this.more = more; this.get = get; }
  private void take() { if (used) throw new IllegalStateException("stream has already been operated upon or closed"); used = true; }
  public void close() {}
  private static final class At { int i; long l; long n; int v; boolean ready, on; }
  public static IntStream of(int... values) { At s = new At(); return new IntStream(() -> s.i < values.length, () -> values[s.i++]).sized(() -> values.length); }
  public static IntStream empty() { return of(new int[0]); }
  public static IntStream generate(IntSupplier s) { return new IntStream(() -> true, s); }
  public static IntStream iterate(int a, IntUnaryOperator f) { At s = new At(); return new IntStream(() -> true, () -> { s.v = s.on ? f.applyAsInt(s.v) : a; s.on = true; return s.v; }); }
  public static IntStream concat(IntStream a, IntStream b) { a.take(); b.take(); return new IntStream(() -> a.more.getAsBoolean() || b.more.getAsBoolean(), () -> a.more.getAsBoolean() ? a.get.getAsInt() : b.get.getAsInt()); }
  public static IntStream range(int a, int b) { At s = new At(); s.l = a; return new IntStream(() -> s.l < b, () -> (int) s.l++).sized(() -> Math.max(0, (long) b - a)); }
  public static IntStream rangeClosed(int a, int b) { At s = new At(); s.l = a; s.on = a <= b; return new IntStream(() -> s.on, () -> { long v = s.l; if (v == b) s.on = false; else s.l++; return (int) v; }).sized(() -> a > b ? 0 : (long) b - a + 1); }
  /** Looks ahead for the next element that passes. */
  private IntStream pull(BooleanSupplier advance, At s) { return new IntStream(() -> { if (!s.ready) s.ready = advance.getAsBoolean(); return s.ready; }, () -> { if (!s.ready && !advance.getAsBoolean()) throw new NoSuchElementException(); s.ready = false; return s.v; }); }
  public IntStream filter(IntPredicate f) { take(); At s = new At(); return pull(() -> { while (more.getAsBoolean()) { s.v = get.getAsInt(); if (f.test(s.v)) return true; } return false; }, s); }
  public IntStream limit(long n) { take(); At s = new At(); return new IntStream(() -> s.n < n && more.getAsBoolean(), () -> { s.n++; return get.getAsInt(); }); }
  public IntStream skip(long n) { take(); At s = new At(); return new IntStream(() -> { while (s.n < n && more.getAsBoolean()) { get.getAsInt(); s.n++; } return more.getAsBoolean(); }, get); }
  public IntStream takeWhile(IntPredicate predicate) { take(); At s = new At(); return pull(() -> { if (s.on || !more.getAsBoolean()) return false; s.v = get.getAsInt(); s.on = !predicate.test(s.v); return !s.on; }, s); }
  public IntStream peek(IntConsumer f) { return map(v -> { f.accept(v); return v; }); }
  public IntStream map(IntUnaryOperator f) { take(); return new IntStream(more, () -> f.applyAsInt(get.getAsInt())).sized(size); }
  public LongStream mapToLong(IntToLongFunction f) { take(); return new LongStream(more, () -> f.applyAsLong(get.getAsInt())).sized(size); }
  public DoubleStream mapToDouble(IntToDoubleFunction f) { take(); return new DoubleStream(more, () -> f.applyAsDouble(get.getAsInt())).sized(size); }
  public LongStream asLongStream() { take(); return new LongStream(more, () -> get.getAsInt()).sized(size); }
  public DoubleStream asDoubleStream() { take(); return new DoubleStream(more, () -> get.getAsInt()).sized(size); }
  public <U> Stream<U> mapToObj(IntFunction<? extends U> f) { take(); return Stream.over(new Iterator<U>() { public boolean hasNext() { return more.getAsBoolean(); } public U next() { return f.apply(get.getAsInt()); } }).sized(size); }
  public Stream<Integer> boxed() { return mapToObj(v -> v); }
  public IntStream sorted() { take(); IntStream from = new IntStream(more, get); int[][] a = {null}; At s = new At(); return new IntStream(() -> { if (a[0] == null) { a[0] = from.toArray(); Arrays.sort(a[0]); } return s.i < a[0].length; }, () -> { if (a[0] == null) { a[0] = from.toArray(); Arrays.sort(a[0]); } return a[0][s.i++]; }).sized(size); }
  public IntStream distinct() { Set<Integer> seen = new HashSet<>(); return filter(v -> seen.add(v)); }
  public IntStream parallel() { return this; }
  public IntStream sequential() { return this; }
  public IntStream unordered() { return this; }
  public void forEach(IntConsumer f) { take(); while (more.getAsBoolean()) f.accept(get.getAsInt()); }
  public void forEachOrdered(IntConsumer f) { forEach(f); }
  public int[] toArray() { take(); int[] a = new int[16]; int n = 0; while (more.getAsBoolean()) { if (n == a.length) a = Arrays.copyOf(a, n * 2); a[n++] = get.getAsInt(); } return Arrays.copyOf(a, n); }
  public int reduce(int z, IntBinaryOperator f) { take(); int r = z; while (more.getAsBoolean()) r = f.applyAsInt(r, get.getAsInt()); return r; }
  public OptionalInt reduce(IntBinaryOperator f) { take(); if (!more.getAsBoolean()) return OptionalInt.empty(); int r = get.getAsInt(); while (more.getAsBoolean()) r = f.applyAsInt(r, get.getAsInt()); return OptionalInt.of(r); }
  public int sum() { return reduce(0, (x, y) -> x + y); }
  public OptionalInt min() { return reduce((x, y) -> Math.min(x, y)); }
  public OptionalInt max() { return reduce((x, y) -> Math.max(x, y)); }
  public long count() { long n = size == null ? -1 : size.getAsLong(); take(); if (n >= 0) return n; n = 0; while (more.getAsBoolean()) { get.getAsInt(); n++; } return n; }
  public OptionalDouble average() { take(); double s = 0; long n = 0; while (more.getAsBoolean()) { s += get.getAsInt(); n++; } return n == 0 ? OptionalDouble.empty() : OptionalDouble.of(s / n); }
  public boolean anyMatch(IntPredicate f) { take(); while (more.getAsBoolean()) if (f.test(get.getAsInt())) return true; return false; }
  public boolean allMatch(IntPredicate f) { take(); while (more.getAsBoolean()) if (!f.test(get.getAsInt())) return false; return true; }
  public boolean noneMatch(IntPredicate f) { return !anyMatch(f); }
  public OptionalInt findFirst() { take(); return more.getAsBoolean() ? OptionalInt.of(get.getAsInt()) : OptionalInt.empty(); }
  public OptionalInt findAny() { return findFirst(); }
  public IntSummaryStatistics summaryStatistics() { IntSummaryStatistics s = new IntSummaryStatistics(); forEach(v -> s.accept(v)); return s; }
  public Iterator<Integer> iterator() { return boxed().iterator(); }
  public <R> R collect(Supplier<R> s, ObjIntConsumer<R> a, BiConsumer<R, R> c) { R r = s.get(); forEach(v -> a.accept(r, v)); return r; }
}
