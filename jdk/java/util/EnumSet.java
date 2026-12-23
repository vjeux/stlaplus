package java.util;

/** A set of the constants of an enum, in their order. */
public final class EnumSet<E extends Enum<E>> extends AbstractSet<E> implements Cloneable, java.io.Serializable {
  private final Class<E> type;
  private final E[] all;
  private final boolean[] in;
  private int size;
  private EnumSet(Class<E> c) { type = c; all = c.getEnumConstants(); if (all == null) throw new ClassCastException(c + " not an enum"); in = new boolean[all.length]; }
  public static <E extends Enum<E>> EnumSet<E> noneOf(Class<E> c) { return new EnumSet<>(c); }
  public static <E extends Enum<E>> EnumSet<E> allOf(Class<E> c) { EnumSet<E> s = new EnumSet<>(c); for (E e : s.all) s.add(e); return s; }
  @SafeVarargs public static <E extends Enum<E>> EnumSet<E> of(E a, E... more) { EnumSet<E> s = new EnumSet<>(a.getDeclaringClass()); s.add(a); for (E e : more) s.add(e); return s; }
  public static <E extends Enum<E>> EnumSet<E> copyOf(EnumSet<E> o) { return o.clone(); }
  public static <E extends Enum<E>> EnumSet<E> copyOf(Collection<E> o) {
    if (o instanceof EnumSet) return ((EnumSet<E>) o).clone();
    if (o.isEmpty()) throw new IllegalArgumentException("Collection is empty");
    EnumSet<E> s = new EnumSet<>(o.iterator().next().getDeclaringClass());
    s.addAll(o);
    return s;
  }
  public static <E extends Enum<E>> EnumSet<E> complementOf(EnumSet<E> o) { EnumSet<E> s = new EnumSet<>(o.type); for (E e : s.all) if (!o.contains(e)) s.add(e); return s; }
  public static <E extends Enum<E>> EnumSet<E> range(E a, E b) {
    if (a.compareTo(b) > 0) throw new IllegalArgumentException(a + " > " + b);
    EnumSet<E> s = new EnumSet<>(a.getDeclaringClass());
    for (int i = a.ordinal(); i <= b.ordinal(); i++) s.add(s.all[i]);
    return s;
  }
  @Override public int size() { return size; }
  @Override public boolean contains(Object o) { return o instanceof Enum && ((Enum<?>) o).getDeclaringClass() == type && in[((Enum<?>) o).ordinal()]; }
  @Override public boolean add(E e) { if (e.getDeclaringClass() != type) throw new ClassCastException(e.getClass() + " != " + type); if (in[e.ordinal()]) return false; in[e.ordinal()] = true; size++; return true; }
  @Override public boolean remove(Object o) { if (!contains(o)) return false; in[((Enum<?>) o).ordinal()] = false; size--; return true; }
  @Override public void clear() { Arrays.fill(in, false); size = 0; }
  @Override public Iterator<E> iterator() {
    return new Iterator<E>() {
      private int next = -1, last = -1;
      { step(); }
      private void step() { do next++; while (next < in.length && !in[next]); }
      public boolean hasNext() { return next < in.length; }
      public E next() { if (next >= in.length) throw new NoSuchElementException(); last = next; step(); return all[last]; }
      public void remove() { if (last < 0) throw new IllegalStateException(); EnumSet.this.remove(all[last]); last = -1; }
    };
  }
  @Override public EnumSet<E> clone() { EnumSet<E> s = new EnumSet<>(type); for (E e : this) s.add(e); return s; }
  public static <E extends Enum<E>> EnumSet<E> of(E a) { EnumSet<E> s = new EnumSet<>(a.getDeclaringClass()); s.add(a); return s; }
  public static <E extends Enum<E>> EnumSet<E> of(E a, E b) { EnumSet<E> s = new EnumSet<>(a.getDeclaringClass()); s.add(a); s.add(b); return s; }
  public static <E extends Enum<E>> EnumSet<E> of(E a, E b, E c) { EnumSet<E> s = new EnumSet<>(a.getDeclaringClass()); s.add(a); s.add(b); s.add(c); return s; }
  public static <E extends Enum<E>> EnumSet<E> of(E a, E b, E c, E d) { EnumSet<E> s = new EnumSet<>(a.getDeclaringClass()); s.add(a); s.add(b); s.add(c); s.add(d); return s; }
  public static <E extends Enum<E>> EnumSet<E> of(E a, E b, E c, E d, E e) { EnumSet<E> s = new EnumSet<>(a.getDeclaringClass()); s.add(a); s.add(b); s.add(c); s.add(d); s.add(e); return s; }
  private Object writeReplace() { return new SerializationProxy<>(this); }
  private static final class SerializationProxy<E extends Enum<E>> implements java.io.Serializable {
    private final Class<E> elementType;
    private final Enum<?>[] elements;
    SerializationProxy(EnumSet<E> s) { elementType = s.type; elements = s.toArray(new Enum<?>[0]); }
    @SuppressWarnings("unchecked") private Object readResolve() { EnumSet<E> r = EnumSet.noneOf(elementType); for (Enum<?> x : elements) r.add((E) x); return r; }
  }
}
