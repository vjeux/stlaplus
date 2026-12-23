package java.util.stream;

import java.util.*;
import java.util.function.*;

public final class Collectors {
  static final class Simple<T, A, R> implements Collector<T, A, R> {
    private final Supplier<A> s; private final BiConsumer<A, T> a; private final BinaryOperator<A> c; private final Function<A, R> f;
    Simple(Supplier<A> s, BiConsumer<A, T> a, BinaryOperator<A> c, Function<A, R> f) { this.s = s; this.a = a; this.c = c; this.f = f; }
    public Supplier<A> supplier() { return s; }
    public BiConsumer<A, T> accumulator() { return a; }
    public BinaryOperator<A> combiner() { return c; }
    public Function<A, R> finisher() { return f; }
    public Set<Characteristics> characteristics() { return Collections.emptySet(); }
  }
  private static final class Box<T> { T v; boolean set; long n; double d; }
  private static <T, A, R> Collector<T, A, R> of(Supplier<A> s, BiConsumer<A, T> a, Function<A, R> f) { return new Simple<>(s, a, (x, y) -> { throw new UnsupportedOperationException(); }, f); }

  public static <T, C extends Collection<T>> Collector<T, ?, C> toCollection(Supplier<C> s) { return of(s, (c, t) -> c.add(t), c -> c); }
  public static <T> Collector<T, ?, List<T>> toList() { return Collectors.<T, List<T>, List<T>>of(() -> new ArrayList<T>(), (c, t) -> c.add(t), c -> c); }
  public static <T> Collector<T, ?, Set<T>> toSet() { return Collectors.<T, Set<T>, Set<T>>of(() -> new HashSet<T>(), (c, t) -> c.add(t), c -> c); }
  public static <T> Collector<T, ?, List<T>> toUnmodifiableList() { return Collectors.<T, List<T>, List<T>>of(() -> new ArrayList<T>(), (c, t) -> c.add(Objects.requireNonNull(t)), c -> Collections.unmodifiableList(c)); }
  public static <T> Collector<T, ?, Set<T>> toUnmodifiableSet() { return Collectors.<T, Set<T>, Set<T>>of(() -> new HashSet<T>(), (c, t) -> c.add(Objects.requireNonNull(t)), c -> Collections.unmodifiableSet(c)); }
  public static Collector<CharSequence, ?, String> joining() { return joining("", "", ""); }
  public static Collector<CharSequence, ?, String> joining(CharSequence sep) { return joining(sep, "", ""); }
  public static Collector<CharSequence, ?, String> joining(CharSequence sep, CharSequence a, CharSequence z) { return Collectors.<CharSequence, StringJoiner, String>of(() -> new StringJoiner(sep, a, z), (j, s) -> j.add(s), j -> j.toString()); }
  public static <T, U, A, R> Collector<T, ?, R> mapping(Function<? super T, ? extends U> f, Collector<? super U, A, R> d) { BiConsumer<A, ? super U> a = d.accumulator(); return of(d.supplier(), (r, t) -> a.accept(r, f.apply(t)), d.finisher()); }
  public static <T, A, R> Collector<T, ?, R> filtering(Predicate<? super T> f, Collector<? super T, A, R> d) { BiConsumer<A, ? super T> a = d.accumulator(); return of(d.supplier(), (r, t) -> { if (f.test(t)) a.accept(r, t); }, d.finisher()); }
  public static <T, U, A, R> Collector<T, ?, R> flatMapping(Function<? super T, ? extends Stream<? extends U>> f, Collector<? super U, A, R> d) { BiConsumer<A, ? super U> a = d.accumulator(); return of(d.supplier(), (r, t) -> { Stream<? extends U> s = f.apply(t); if (s != null) s.forEach(u -> a.accept(r, u)); }, d.finisher()); }
  public static <T, A, R, S> Collector<T, A, S> collectingAndThen(Collector<T, A, R> d, Function<R, S> f) { return of(d.supplier(), d.accumulator(), d.finisher().andThen(f)); }
  public static <T> Collector<T, ?, Long> counting() { return Collectors.<T, Box<T>, Long>of(() -> new Box<T>(), (b, t) -> b.n++, b -> b.n); }
  public static <T> Collector<T, ?, Integer> summingInt(ToIntFunction<? super T> f) { return Collectors.<T, Box<T>, Integer>of(() -> new Box<T>(), (b, t) -> b.n += f.applyAsInt(t), b -> (int) b.n); }
  public static <T> Collector<T, ?, Long> summingLong(ToLongFunction<? super T> f) { return Collectors.<T, Box<T>, Long>of(() -> new Box<T>(), (b, t) -> b.n += f.applyAsLong(t), b -> b.n); }
  public static <T> Collector<T, ?, Double> averagingInt(ToIntFunction<? super T> f) { return Collectors.<T, Box<T>, Double>of(() -> new Box<T>(), (b, t) -> { b.n++; b.d += f.applyAsInt(t); }, b -> b.n == 0 ? 0.0 : b.d / b.n); }
  public static <T> Collector<T, ?, Optional<T>> minBy(Comparator<? super T> c) { return reducing(BinaryOperator.minBy(c)); }
  public static <T> Collector<T, ?, Optional<T>> maxBy(Comparator<? super T> c) { return reducing(BinaryOperator.maxBy(c)); }
  public static <T> Collector<T, ?, Optional<T>> reducing(BinaryOperator<T> f) { return Collectors.<T, Box<T>, Optional<T>>of(() -> new Box<T>(), (b, t) -> { b.v = b.set ? f.apply(b.v, t) : t; b.set = true; }, b -> Optional.ofNullable(b.v)); }
  public static <T> Collector<T, ?, T> reducing(T z, BinaryOperator<T> f) { return Collectors.<T, Box<T>, T>of(() -> { Box<T> b = new Box<T>(); b.v = z; return b; }, (b, t) -> b.v = f.apply(b.v, t), b -> b.v); }
  public static <T, K> Collector<T, ?, Map<K, List<T>>> groupingBy(Function<? super T, ? extends K> k) { return groupingBy(k, toList()); }
  public static <T, K, A, D> Collector<T, ?, Map<K, D>> groupingBy(Function<? super T, ? extends K> k, Collector<? super T, A, D> d) { return Collectors.<T, K, D, A, Map<K, D>>groupingBy(k, () -> new HashMap<K, D>(), d); }
  @SuppressWarnings("unchecked") public static <T, K, D, A, M extends Map<K, D>> Collector<T, ?, M> groupingBy(Function<? super T, ? extends K> k, Supplier<M> m, Collector<? super T, A, D> d) {
    BiConsumer<A, ? super T> a = d.accumulator();
    return Collectors.<T, Map<K, A>, M>of((Supplier<Map<K, A>>) (Supplier<?>) m, (r, t) -> { K key = Objects.requireNonNull(k.apply(t), "element cannot be mapped to a null key"); a.accept(r.computeIfAbsent(key, x -> d.supplier().get()), t); },
        r -> { r.replaceAll((x, v) -> (A) d.finisher().apply(v)); return (M) r; });
  }
  public static <T> Collector<T, ?, Map<Boolean, List<T>>> partitioningBy(Predicate<? super T> f) { return partitioningBy(f, toList()); }
  public static <T, A, D> Collector<T, ?, Map<Boolean, D>> partitioningBy(Predicate<? super T> f, Collector<? super T, A, D> d) {
    BiConsumer<A, ? super T> a = d.accumulator();
    return Collectors.<T, List<A>, Map<Boolean, D>>of(() -> new ArrayList<A>(Arrays.asList(d.supplier().get(), d.supplier().get())), (r, t) -> a.accept(r.get(f.test(t) ? 1 : 0), t),
        r -> { Map<Boolean, D> m = new LinkedHashMap<>(); m.put(false, d.finisher().apply(r.get(0))); m.put(true, d.finisher().apply(r.get(1))); return m; });
  }
  public static <T, K, U> Collector<T, ?, Map<K, U>> toMap(Function<? super T, ? extends K> k, Function<? super T, ? extends U> v) {
    return Collectors.<T, Map<K, U>, Map<K, U>>of(() -> new HashMap<K, U>(), (m, t) -> { K x = k.apply(t); U y = Objects.requireNonNull(v.apply(t)), o = m.putIfAbsent(x, y); if (o != null) throw new IllegalStateException("Duplicate key " + x + " (attempted merging values " + o + " and " + y + ")"); }, m -> m);
  }
  public static <T, K, U> Collector<T, ?, Map<K, U>> toMap(Function<? super T, ? extends K> k, Function<? super T, ? extends U> v, BinaryOperator<U> f) { return Collectors.<T, K, U, Map<K, U>>toMap(k, v, f, () -> new HashMap<K, U>()); }
  public static <T, K, U, M extends Map<K, U>> Collector<T, ?, M> toMap(Function<? super T, ? extends K> k, Function<? super T, ? extends U> v, BinaryOperator<U> f, Supplier<M> s) { return Collectors.<T, M, M>of(s, (m, t) -> m.merge(k.apply(t), v.apply(t), f), m -> m); }
}
