package java.util.stream;

import java.util.*;
import java.util.function.*;

/** A lazy sequence, on top of an iterator. Parallel streams run in order too. */
public final class Stream<T> implements BaseStream<T> {
  private final Iterator<T> it;
  private boolean used;
  private Runnable onClose;
  /** How many elements come, if that is known without looking at them: see `count`. */
  private LongSupplier size;
  private Stream(Iterator<T> i) { it = i; }

  /** An iterator that only has to say how to get the next element: `advance` sets `next` or answers false. */
  static abstract class Pull<T> implements Iterator<T> {
    T next;
    private boolean ready, done;
    abstract boolean advance();
    public final boolean hasNext() { if (!ready && !done) { if (advance()) ready = true; else done = true; } return ready; }
    public final T next() { if (!hasNext()) throw new NoSuchElementException(); ready = false; T t = next; next = null; return t; }
  }
  /** The elements of a collection. As in Java, nobody asks it before the stream comes to its end: until then it can change. A list that gives its elements by their places is asked for its size once, any other collection for an iterator and then for its size. */
  private static final class Late<T> implements Iterator<T> {
    private Collection<T> c; private Iterator<T> it; private List<T> l; private int i, n;
    Late(Collection<T> c) { this.c = c; }
    private void begin() { if (c instanceof RandomAccess && c instanceof List && !(c instanceof ArrayList) && !(c instanceof Vector)) { l = (List<T>) c; n = l.size(); } else { it = c.iterator(); c.size(); } c = null; }
    // Who asks for the next one without asking whether there is one makes it ask, and it asks once for each, as Java's does.
    private boolean asked;
    public boolean hasNext() { if (c != null) begin(); if (it == null) return i < n; asked = it.hasNext(); return asked; }
    /** As in Java, `count` asks a list for its size only, and any other collection or a list without places for an iterator, too. */
    long size() { if (c == null) return -1; if (!(c instanceof List) || c instanceof AbstractSequentialList) c.iterator(); return c.size(); }
    public T next() { if (!asked && !hasNext()) throw new NoSuchElementException(); asked = false; return it != null ? it.next() : l.get(i++); }
  }
  /** See `Late`. */
  public static <T> Stream<T> late(Collection<T> c) { Late<T> l = new Late<>(Objects.requireNonNull(c)); return new Stream<>(l).sized(() -> l.size()); }
  /** The same for a spliterator. */
  public static <T> Iterator<T> later(Collection<T> c) { return new Late<>(c); }
  Stream<T> sized(LongSupplier n) { size = n; return this; }
  private Iterator<T> take() { if (used) throw new IllegalStateException("stream has already been operated upon or closed"); used = true; return it; }

  public static <T> Stream<T> over(Iterator<T> i) { return new Stream<>(i); }
  public static <T> Stream<T> over(Iterator<T> i, LongSupplier n) { return new Stream<>(i).sized(n); }
  public static <T> Stream<T> empty() { return over(Collections.<T>emptyIterator(), () -> 0); }
  public static <T> Stream<T> of(T t) { return over(Collections.singletonList(t).iterator(), () -> 1); }
  @SafeVarargs public static <T> Stream<T> of(T... values) { return Arrays.stream(values); }
  public static <T> Stream<T> ofNullable(T t) { return t == null ? empty() : of(t); }
  public static <T> Stream<T> iterate(T seed, UnaryOperator<T> f) { return over(new Pull<T>() { T at; boolean first = true; boolean advance() { at = first ? seed : f.apply(at); first = false; next = at; return true; } }); }
  public static <T> Stream<T> iterate(T seed, Predicate<? super T> hasNext, UnaryOperator<T> f) { return over(new Pull<T>() { T at; boolean first = true; boolean advance() { at = first ? seed : f.apply(at); first = false; next = at; return hasNext.test(at); } }); }
  public static <T> Stream<T> generate(Supplier<? extends T> s) { return over(new Pull<T>() { boolean advance() { next = s.get(); return true; } }); }
  public static <T> Stream<T> concat(Stream<? extends T> a, Stream<? extends T> b) { if (a == null || b == null) throw new NullPointerException(); Iterator<? extends T> x = a.take(), y = b.take(); return over(new Pull<T>() { boolean second; boolean advance() { if (!second) { if (x.hasNext()) { next = x.next(); return true; } second = true; } if (!y.hasNext()) return false; next = y.next(); return true; } }, () -> { long n = a.size == null ? -1 : a.size.getAsLong(), m = n < 0 || b.size == null ? -1 : b.size.getAsLong(); return m < 0 || n + m < 0 ? -1 : n + m; }); }

  public Iterator<T> iterator() { return take(); }
  public Spliterator<T> spliterator() { return new Spliterator<>(take()); }
  public Stream<T> parallel() { return this; }
  public Stream<T> sequential() { return this; }
  public Stream<T> unordered() { return this; }
  public boolean isParallel() { return false; }
  public Stream<T> onClose(Runnable r) { onClose = r; return this; }
  public void close() { if (onClose != null) { Runnable r = onClose; onClose = null; r.run(); } }
  private <R> Stream<R> on(Iterator<R> i) { Stream<R> s = over(i); if (onClose != null) s.onClose(() -> close()); return s; }

  public Stream<T> filter(Predicate<? super T> f) { Iterator<T> i = take(); return on(new Pull<T>() { boolean advance() { while (i.hasNext()) { next = i.next(); if (f.test(next)) return true; } return false; } }); }
  public <R> Stream<R> map(Function<? super T, ? extends R> f) { Iterator<T> i = take(); return on(new Pull<R>() { boolean advance() { if (!i.hasNext()) return false; next = f.apply(i.next()); return true; } }).sized(size); }
  public IntStream mapToInt(ToIntFunction<? super T> f) { Iterator<T> i = take(); return new IntStream(() -> i.hasNext(), () -> f.applyAsInt(i.next())).sized(size); }
  public LongStream mapToLong(ToLongFunction<? super T> f) { Iterator<T> i = take(); return new LongStream(() -> i.hasNext(), () -> f.applyAsLong(i.next())).sized(size); }
  public DoubleStream mapToDouble(ToDoubleFunction<? super T> f) { Iterator<T> i = take(); return new DoubleStream(() -> i.hasNext(), () -> f.applyAsDouble(i.next())).sized(size); }
  public <R> Stream<R> flatMap(Function<? super T, ? extends Stream<? extends R>> f) {
    Iterator<T> i = take();
    return on(new Pull<R>() {
      Iterator<? extends R> in = Collections.<R>emptyIterator();
      boolean advance() { while (!in.hasNext()) { if (!i.hasNext()) return false; Stream<? extends R> s = f.apply(i.next()); if (s != null) in = s.take(); } next = in.next(); return true; }
    });
  }
  public Stream<T> distinct() { Set<T> seen = new HashSet<>(); return filter(t -> seen.add(t)); }
  public Stream<T> sorted() { return sorted(null); }
  @SuppressWarnings("unchecked") public Stream<T> sorted(Comparator<? super T> c) {
    Iterator<T> i = take();
    return on(new Pull<T>() {
      Object[] a; int at;
      boolean advance() { if (a == null) { List<T> l = new ArrayList<>(); while (i.hasNext()) l.add(i.next()); a = l.toArray(); Arrays.sort((T[]) a, c); } if (at == a.length) return false; next = (T) a[at++]; return true; }
    }).sized(size);
  }
  public Stream<T> peek(Consumer<? super T> f) { return map(t -> { f.accept(t); return t; }); }
  public Stream<T> limit(long n) { if (n < 0) throw new IllegalArgumentException(Long.toString(n)); Iterator<T> i = take(); return on(new Pull<T>() { long k = n; boolean advance() { if (k <= 0 || !i.hasNext()) return false; k--; next = i.next(); return true; } }); }
  public Stream<T> skip(long n) { if (n < 0) throw new IllegalArgumentException(Long.toString(n)); Iterator<T> i = take(); return on(new Pull<T>() { long k = n; boolean advance() { while (k > 0 && i.hasNext()) { i.next(); k--; } if (!i.hasNext()) return false; next = i.next(); return true; } }); }
  public Stream<T> takeWhile(Predicate<? super T> predicate) { Iterator<T> i = take(); return on(new Pull<T>() { boolean advance() { if (!i.hasNext()) return false; next = i.next(); return predicate.test(next); } }); }
  public Stream<T> dropWhile(Predicate<? super T> predicate) { Iterator<T> i = take(); return on(new Pull<T>() { boolean on; boolean advance() { while (i.hasNext()) { next = i.next(); if (on || !predicate.test(next)) return on = true; } return false; } }); }

  public void forEach(Consumer<? super T> f) { for (Iterator<T> i = take(); i.hasNext(); ) f.accept(i.next()); }
  public void forEachOrdered(Consumer<? super T> f) { forEach(f); }
  private List<T> all() { List<T> l = new ArrayList<>(); forEach(t -> l.add(t)); return l; }
  public Object[] toArray() { return all().toArray(); }
  @SuppressWarnings("unchecked") public <A> A[] toArray(IntFunction<A[]> f) { Object[] a = toArray(); A[] r = f.apply(a.length); System.arraycopy(a, 0, r, 0, a.length); return r; }
  public List<T> toList() { return Collections.unmodifiableList(all()); }
  public T reduce(T z, BinaryOperator<T> f) { T r = z; for (Iterator<T> i = take(); i.hasNext(); ) r = f.apply(r, i.next()); return r; }
  public Optional<T> reduce(BinaryOperator<T> f) { Iterator<T> i = take(); if (!i.hasNext()) return Optional.empty(); T r = i.next(); while (i.hasNext()) r = f.apply(r, i.next()); return Optional.of(r); }
  public <U> U reduce(U z, BiFunction<U, ? super T, U> f, BinaryOperator<U> c) { U r = z; for (Iterator<T> i = take(); i.hasNext(); ) r = f.apply(r, i.next()); return r; }
  public <R> R collect(Supplier<R> s, BiConsumer<R, ? super T> a, BiConsumer<R, R> c) { R r = s.get(); forEach(t -> a.accept(r, t)); return r; }
  public <R, A> R collect(Collector<? super T, A, R> c) { A a = c.supplier().get(); BiConsumer<A, ? super T> f = c.accumulator(); forEach(t -> f.accept(a, t)); return c.finisher().apply(a); }
  public Optional<T> min(Comparator<? super T> c) { if (c == null) throw new NullPointerException(); return reduce(BinaryOperator.minBy(c)); }
  public Optional<T> max(Comparator<? super T> c) { if (c == null) throw new NullPointerException(); return reduce(BinaryOperator.maxBy(c)); }
  public long count() { long n = size == null ? -1 : size.getAsLong(); if (n >= 0) { take(); return n; } n = 0; for (Iterator<T> i = take(); i.hasNext(); i.next()) n++; return n; }
  public boolean anyMatch(Predicate<? super T> f) { for (Iterator<T> i = take(); i.hasNext(); ) if (f.test(i.next())) return true; return false; }
  public boolean allMatch(Predicate<? super T> f) { for (Iterator<T> i = take(); i.hasNext(); ) if (!f.test(i.next())) return false; return true; }
  public boolean noneMatch(Predicate<? super T> f) { return !anyMatch(f); }
  public Optional<T> findFirst() { Iterator<T> i = take(); return i.hasNext() ? Optional.of(i.next()) : Optional.empty(); }
  public Optional<T> findAny() { return findFirst(); }
}
