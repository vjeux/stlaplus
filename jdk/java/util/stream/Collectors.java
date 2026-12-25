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

  public static <T, C extends Collection<T>> Collector<T, ?, C> toCollection(Supplier<C> collectionFactory) { return of(collectionFactory, (c, t) -> c.add(t), c -> c); }
  public static <T> Collector<T, ?, List<T>> toList() { return Collectors.<T, List<T>, List<T>>of(() -> new ArrayList<T>(), (c, t) -> c.add(t), c -> c); }
  public static <T> Collector<T, ?, Set<T>> toSet() { return Collectors.<T, Set<T>, Set<T>>of(() -> new HashSet<T>(), (c, t) -> c.add(t), c -> c); }
  public static <T> Collector<T, ?, List<T>> toUnmodifiableList() { return Collectors.<T, List<T>, List<T>>of(() -> new ArrayList<T>(), (c, t) -> c.add(Objects.requireNonNull(t)), c -> Collections.unmodifiableList(c)); }
  public static <T> Collector<T, ?, Set<T>> toUnmodifiableSet() { return Collectors.<T, Set<T>, Set<T>>of(() -> new HashSet<T>(), (c, t) -> c.add(Objects.requireNonNull(t)), c -> Collections.unmodifiableSet(c)); }
  public static Collector<CharSequence, ?, String> joining() { return joining("", "", ""); }
  public static Collector<CharSequence, ?, String> joining(CharSequence delimiter) { return joining(delimiter, "", ""); }
  public static Collector<CharSequence, ?, String> joining(CharSequence delimiter, CharSequence prefix, CharSequence suffix) { return Collectors.<CharSequence, StringJoiner, String>of(() -> new StringJoiner(delimiter, prefix, suffix), (j, s) -> j.add(s), j -> j.toString()); }
  public static <T, U, A, R> Collector<T, ?, R> mapping(Function<? super T, ? extends U> mapper, Collector<? super U, A, R> downstream) { BiConsumer<A, ? super U> a = downstream.accumulator(); return of(downstream.supplier(), (r, t) -> a.accept(r, mapper.apply(t)), downstream.finisher()); }
  public static <T, A, R> Collector<T, ?, R> filtering(Predicate<? super T> predicate, Collector<? super T, A, R> downstream) { BiConsumer<A, ? super T> a = downstream.accumulator(); return of(downstream.supplier(), (r, t) -> { if (predicate.test(t)) a.accept(r, t); }, downstream.finisher()); }
  public static <T, U, A, R> Collector<T, ?, R> flatMapping(Function<? super T, ? extends Stream<? extends U>> mapper, Collector<? super U, A, R> downstream) { BiConsumer<A, ? super U> a = downstream.accumulator(); return of(downstream.supplier(), (r, t) -> { Stream<? extends U> s = mapper.apply(t); if (s != null) s.forEach(u -> a.accept(r, u)); }, downstream.finisher()); }
  public static <T, A, R, S> Collector<T, A, S> collectingAndThen(Collector<T, A, R> downstream, Function<R, S> finisher) { return of(downstream.supplier(), downstream.accumulator(), downstream.finisher().andThen(finisher)); }
  public static <T> Collector<T, ?, Long> counting() { return Collectors.<T, Box<T>, Long>of(() -> new Box<T>(), (b, t) -> b.n++, b -> b.n); }
  public static <T> Collector<T, ?, Integer> summingInt(ToIntFunction<? super T> mapper) { return Collectors.<T, Box<T>, Integer>of(() -> new Box<T>(), (b, t) -> b.n += mapper.applyAsInt(t), b -> (int) b.n); }
  public static <T> Collector<T, ?, Long> summingLong(ToLongFunction<? super T> mapper) { return Collectors.<T, Box<T>, Long>of(() -> new Box<T>(), (b, t) -> b.n += mapper.applyAsLong(t), b -> b.n); }
  public static <T> Collector<T, ?, Double> averagingInt(ToIntFunction<? super T> mapper) { return Collectors.<T, Box<T>, Double>of(() -> new Box<T>(), (b, t) -> { b.n++; b.d += mapper.applyAsInt(t); }, b -> b.n == 0 ? 0.0 : b.d / b.n); }
  public static <T> Collector<T, ?, Optional<T>> minBy(Comparator<? super T> comparator) { return reducing(BinaryOperator.minBy(comparator)); }
  public static <T> Collector<T, ?, Optional<T>> maxBy(Comparator<? super T> comparator) { return reducing(BinaryOperator.maxBy(comparator)); }
  public static <T> Collector<T, ?, Optional<T>> reducing(BinaryOperator<T> op) { return Collectors.<T, Box<T>, Optional<T>>of(() -> new Box<T>(), (b, t) -> { b.v = b.set ? op.apply(b.v, t) : t; b.set = true; }, b -> Optional.ofNullable(b.v)); }
  public static <T> Collector<T, ?, T> reducing(T identity, BinaryOperator<T> op) { return Collectors.<T, Box<T>, T>of(() -> { Box<T> b = new Box<T>(); b.v = identity; return b; }, (b, t) -> b.v = op.apply(b.v, t), b -> b.v); }
  public static <T, K> Collector<T, ?, Map<K, List<T>>> groupingBy(Function<? super T, ? extends K> classifier) { return groupingBy(classifier, toList()); }
  public static <T, K, A, D> Collector<T, ?, Map<K, D>> groupingBy(Function<? super T, ? extends K> classifier, Collector<? super T, A, D> downstream) { return Collectors.<T, K, D, A, Map<K, D>>groupingBy(classifier, () -> new HashMap<K, D>(), downstream); }
  @SuppressWarnings("unchecked") public static <T, K, D, A, M extends Map<K, D>> Collector<T, ?, M> groupingBy(Function<? super T, ? extends K> classifier, Supplier<M> mapFactory, Collector<? super T, A, D> downstream) {
    BiConsumer<A, ? super T> a = downstream.accumulator();
    return Collectors.<T, Map<K, A>, M>of((Supplier<Map<K, A>>) (Supplier<?>) mapFactory, (r, t) -> { K key = Objects.requireNonNull(classifier.apply(t), "element cannot be mapped to a null key"); a.accept(r.computeIfAbsent(key, x -> downstream.supplier().get()), t); },
        r -> { r.replaceAll((x, v) -> (A) downstream.finisher().apply(v)); return (M) r; });
  }
  public static <T> Collector<T, ?, Map<Boolean, List<T>>> partitioningBy(Predicate<? super T> predicate) { return partitioningBy(predicate, toList()); }
  public static <T, A, D> Collector<T, ?, Map<Boolean, D>> partitioningBy(Predicate<? super T> predicate, Collector<? super T, A, D> downstream) {
    BiConsumer<A, ? super T> a = downstream.accumulator();
    return Collectors.<T, List<A>, Map<Boolean, D>>of(() -> new ArrayList<A>(Arrays.asList(downstream.supplier().get(), downstream.supplier().get())), (r, t) -> a.accept(r.get(predicate.test(t) ? 1 : 0), t),
        r -> { Map<Boolean, D> m = new LinkedHashMap<>(); m.put(false, downstream.finisher().apply(r.get(0))); m.put(true, downstream.finisher().apply(r.get(1))); return m; });
  }
  public static <T, K, U> Collector<T, ?, Map<K, U>> toMap(Function<? super T, ? extends K> keyMapper, Function<? super T, ? extends U> valueMapper) {
    return Collectors.<T, Map<K, U>, Map<K, U>>of(() -> new HashMap<K, U>(), (m, t) -> { K x = keyMapper.apply(t); U y = Objects.requireNonNull(valueMapper.apply(t)), o = m.putIfAbsent(x, y); if (o != null) throw new IllegalStateException("Duplicate key " + x + " (attempted merging values " + o + " and " + y + ")"); }, m -> m);
  }
  public static <T, K, U> Collector<T, ?, Map<K, U>> toMap(Function<? super T, ? extends K> keyMapper, Function<? super T, ? extends U> valueMapper, BinaryOperator<U> mergeFunction) { return Collectors.<T, K, U, Map<K, U>>toMap(keyMapper, valueMapper, mergeFunction, () -> new HashMap<K, U>()); }
  public static <T, K, U, M extends Map<K, U>> Collector<T, ?, M> toMap(Function<? super T, ? extends K> keyMapper, Function<? super T, ? extends U> valueMapper, BinaryOperator<U> mergeFunction, Supplier<M> mapFactory) { return Collectors.<T, M, M>of(mapFactory, (m, t) -> m.merge(keyMapper.apply(t), valueMapper.apply(t), mergeFunction), m -> m); }
}
