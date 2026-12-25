package java.util;

/** A set of the constants of an enum, in their order. */
public abstract class EnumSet<E extends Enum<E>> extends AbstractSet<E> implements Cloneable, java.io.Serializable {
  private final Class<E> type;
  private final E[] all;
  private boolean[] in;
  private int size;
  EnumSet(Class<E> c, E[] l) { type = c; all = l; in = new boolean[l.length]; }
  /** Java has two of them, for up to 64 constants and for more. */
  private static <E extends Enum<E>> EnumSet<E> make(Class<E> c) {
    E[] l = c.getEnumConstants();
    if (l == null) throw new ClassCastException(c + " not an enum");
    return l.length > 64 ? new JumboEnumSet<>(c, l) : new RegularEnumSet<>(c, l);
  }
  public static <E extends Enum<E>> EnumSet<E> noneOf(Class<E> elementType) { return make(elementType); }
  public static <E extends Enum<E>> EnumSet<E> allOf(Class<E> elementType) { EnumSet<E> s = make(elementType); for (E e : s.all) s.add(e); return s; }
  @SafeVarargs public static <E extends Enum<E>> EnumSet<E> of(E first, E... rest) { EnumSet<E> s = make(first.getDeclaringClass()); s.add(first); for (E e : rest) s.add(e); return s; }
  public static <E extends Enum<E>> EnumSet<E> copyOf(EnumSet<E> s) { return s.clone(); }
  public static <E extends Enum<E>> EnumSet<E> copyOf(Collection<E> c) {
    if (c instanceof EnumSet) return ((EnumSet<E>) c).clone();
    if (c.isEmpty()) throw new IllegalArgumentException("Collection is empty");
    EnumSet<E> s = make(c.iterator().next().getDeclaringClass());
    s.addAll(c);
    return s;
  }
  public static <E extends Enum<E>> EnumSet<E> complementOf(EnumSet<E> o) { EnumSet<E> s = make(o.type); for (E e : s.all) if (!o.contains(e)) s.add(e); return s; }
  public static <E extends Enum<E>> EnumSet<E> range(E from, E to) {
    if (from.compareTo(to) > 0) throw new IllegalArgumentException(from + " > " + to);
    EnumSet<E> s = make(from.getDeclaringClass());
    for (int i = from.ordinal(); i <= to.ordinal(); i++) s.add(s.all[i]);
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
  @SuppressWarnings("unchecked") @Override public EnumSet<E> clone() { try { EnumSet<E> s = (EnumSet<E>) super.clone(); s.in = in.clone(); return s; } catch (CloneNotSupportedException e) { throw new InternalError(e); } }
  public static <E extends Enum<E>> EnumSet<E> of(E e) { EnumSet<E> s = make(e.getDeclaringClass()); s.add(e); return s; }
  public static <E extends Enum<E>> EnumSet<E> of(E e1, E e2) { EnumSet<E> s = make(e1.getDeclaringClass()); s.add(e1); s.add(e2); return s; }
  public static <E extends Enum<E>> EnumSet<E> of(E e1, E e2, E e3) { EnumSet<E> s = make(e1.getDeclaringClass()); s.add(e1); s.add(e2); s.add(e3); return s; }
  public static <E extends Enum<E>> EnumSet<E> of(E e1, E e2, E e3, E e4) { EnumSet<E> s = make(e1.getDeclaringClass()); s.add(e1); s.add(e2); s.add(e3); s.add(e4); return s; }
  public static <E extends Enum<E>> EnumSet<E> of(E e1, E e2, E e3, E e4, E e5) { EnumSet<E> s = make(e1.getDeclaringClass()); s.add(e1); s.add(e2); s.add(e3); s.add(e4); s.add(e5); return s; }
  private Object writeReplace() { return new SerializationProxy<>(this); }
  private static final class SerializationProxy<E extends Enum<E>> implements java.io.Serializable {
    private final Class<E> elementType;
    private final Enum<?>[] elements;
    SerializationProxy(EnumSet<E> s) { elementType = s.type; elements = s.toArray(new Enum<?>[0]); }
    @SuppressWarnings("unchecked") private Object readResolve() { EnumSet<E> r = EnumSet.noneOf(elementType); for (Enum<?> x : elements) r.add((E) x); return r; }
  }
}
