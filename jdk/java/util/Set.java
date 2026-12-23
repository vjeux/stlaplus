package java.util;

public interface Set<E> extends Collection<E> {
  static <E> Set<E> of() { return Collections.fixedSet(); }
  static <E> Set<E> of(E a) { return Collections.fixedSet(a); }
  static <E> Set<E> of(E a, E b) { return Collections.fixedSet(a, b); }
  static <E> Set<E> of(E a, E b, E c) { return Collections.fixedSet(a, b, c); }
  static <E> Set<E> of(E a, E b, E c, E d) { return Collections.fixedSet(a, b, c, d); }
  static <E> Set<E> of(E a, E b, E c, E d, E e) { return Collections.fixedSet(a, b, c, d, e); }
  static <E> Set<E> of(E a, E b, E c, E d, E e, E f) { return Collections.fixedSet(a, b, c, d, e, f); }
  @SafeVarargs static <E> Set<E> of(E... a) { return Collections.fixedSet(a); }
  static <E> Set<E> copyOf(Collection<? extends E> c) { return Collections.unmodifiableSet(new LinkedHashSet<>(c)); }
}
