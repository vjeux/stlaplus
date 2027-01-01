package java.util;

import java.util.function.Consumer;

/** The elements that are left, one after the other. Nobody works on parts of them at the same time here, so it never splits. */
public final class Spliterator<T> {
  public static final int DISTINCT = 1, SORTED = 4, ORDERED = 16, SIZED = 64, NONNULL = 256, IMMUTABLE = 1024, CONCURRENT = 4096, SUBSIZED = 16384;
  public final Iterator<T> it;
  private final int kind;
  public Spliterator(Iterator<T> it) { this(it, 0); }
  Spliterator(Iterator<T> it, int kind) { this.it = Objects.requireNonNull(it); this.kind = kind; }
  public boolean tryAdvance(Consumer<? super T> action) { Objects.requireNonNull(action); if (!it.hasNext()) return false; action.accept(it.next()); return true; }
  public void forEachRemaining(Consumer<? super T> action) { Objects.requireNonNull(action); while (it.hasNext()) action.accept(it.next()); }
  public Spliterator<T> trySplit() { return null; }
  public long estimateSize() { return Long.MAX_VALUE; }
  public long getExactSizeIfKnown() { return -1; }
  public int characteristics() { return kind; }
  public boolean hasCharacteristics(int characteristics) { return (kind & characteristics) == characteristics; }
}
