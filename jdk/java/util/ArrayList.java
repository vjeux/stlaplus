package java.util;

import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.UnaryOperator;

public class ArrayList<E> extends AbstractList<E> implements List<E>, RandomAccess, Cloneable, java.io.Serializable {
  private static final Object[] NONE = {};
  Object[] a;
  int n;

  public ArrayList() { a = NONE; }
  public ArrayList(int cap) { if (cap < 0) throw new IllegalArgumentException("Illegal Capacity: " + cap); a = cap == 0 ? NONE : new Object[cap]; }
  public ArrayList(Collection<? extends E> c) { Object[] v = c.toArray(); n = v.length; a = v.getClass() == Object[].class ? v : Arrays.copyOf(v, n, Object[].class); }

  private void room(int need) {
    if (need - a.length > 0) a = Arrays.copyOf(a, Math.max(need, a.length == 0 ? 10 : a.length + (a.length >> 1)), Object[].class);
  }
  private void check(int i) { if (i < 0 || i >= n) throw new IndexOutOfBoundsException("Index " + i + " out of bounds for length " + n); }
  private void checkAdd(int i) { if (i < 0 || i > n) throw new IndexOutOfBoundsException("Index: " + i + ", Size: " + n); }
  public void ensureCapacity(int need) { modCount++; room(need); }
  public void trimToSize() { modCount++; if (n < a.length) a = Arrays.copyOf(a, n); }
  public int size() { return n; }
  public boolean isEmpty() { return n == 0; }
  public boolean contains(Object o) { return indexOf(o) >= 0; }
  public int indexOf(Object o) {
    if (o == null) { for (int i = 0; i < n; i++) if (a[i] == null) return i; }
    else for (int i = 0; i < n; i++) if (o.equals(a[i])) return i;
    return -1;
  }
  public int lastIndexOf(Object o) {
    if (o == null) { for (int i = n - 1; i >= 0; i--) if (a[i] == null) return i; }
    else for (int i = n - 1; i >= 0; i--) if (o.equals(a[i])) return i;
    return -1;
  }
  /** Of the same class as this one, which can be one of a user. */
  public Object clone() {
    ArrayList<?> l;
    try { l = (ArrayList<?>) super.clone(); } catch (CloneNotSupportedException e) { throw new InternalError(e); }
    l.a = Arrays.copyOf(a, n);
    l.modCount = 0;
    return l;
  }
  public Object[] toArray() { return Arrays.copyOf(a, n, Object[].class); }
  @SuppressWarnings("unchecked") public <T> T[] toArray(T[] t) {
    if (t.length < n) return (T[]) Arrays.copyOf(a, n, t.getClass());
    System.arraycopy(a, 0, t, 0, n);
    if (t.length > n) t[n] = null;
    return t;
  }
  @SuppressWarnings("unchecked") public E get(int i) { check(i); return (E) a[i]; }
  public E set(int i, E element) { E old = get(i); a[i] = element; return old; }
  public boolean add(E e) { modCount++; room(n + 1); a[n++] = e; return true; }
  public void add(int i, E element) { checkAdd(i); modCount++; room(n + 1); System.arraycopy(a, i, a, i + 1, n - i); a[i] = element; n++; }
  public E remove(int i) { E old = get(i); drop(i); return old; }
  private void drop(int i) { modCount++; System.arraycopy(a, i + 1, a, i, n - i - 1); a[--n] = null; }
  public boolean remove(Object o) { int i = indexOf(o); if (i < 0) return false; drop(i); return true; }
  public void clear() { modCount++; for (int i = 0; i < n; i++) a[i] = null; n = 0; }
  public boolean addAll(Collection<? extends E> c) {
    Object[] v = c.toArray();
    modCount++;
    if (v.length == 0) return false;
    room(n + v.length);
    System.arraycopy(v, 0, a, n, v.length);
    n += v.length;
    return true;
  }
  public boolean addAll(int i, Collection<? extends E> c) {
    checkAdd(i);
    Object[] v = c.toArray();
    modCount++;
    if (v.length == 0) return false;
    room(n + v.length);
    System.arraycopy(a, i, a, i + v.length, n - i);
    System.arraycopy(v, 0, a, i, v.length);
    n += v.length;
    return true;
  }
  protected void removeRange(int x, int y) {
    if (x > y) throw new IndexOutOfBoundsException("From Index: " + x + " > To Index: " + y);
    modCount++;
    System.arraycopy(a, y, a, x, n - y);
    for (int k = n - (y - x); k < n; k++) a[k] = null;
    n -= y - x;
  }
  @SuppressWarnings("unchecked") public boolean removeIf(Predicate<? super E> filter) {
    Objects.requireNonNull(filter);
    int expected = modCount, k = 0, m = n;
    boolean[] gone = new boolean[m];
    for (int i = 0; i < m; i++) gone[i] = filter.test((E) a[i]);
    if (modCount != expected) throw new ConcurrentModificationException();
    for (int i = 0; i < m; i++) if (!gone[i]) a[k++] = a[i];
    if (k == m) return false;
    modCount++;
    for (int i = k; i < m; i++) a[i] = null;
    n = k;
    return true;
  }
  public boolean removeAll(Collection<?> c) { Objects.requireNonNull(c); return removeIf(e -> c.contains(e)); }
  public boolean retainAll(Collection<?> c) { Objects.requireNonNull(c); return removeIf(e -> !c.contains(e)); }
  @SuppressWarnings("unchecked") public void forEach(Consumer<? super E> action) {
    Objects.requireNonNull(action);
    int expected = modCount, m = n;
    for (int i = 0; modCount == expected && i < m; i++) action.accept((E) a[i]);
    if (modCount != expected) throw new ConcurrentModificationException();
  }
  @SuppressWarnings("unchecked") public void replaceAll(UnaryOperator<E> operator) { Objects.requireNonNull(operator); for (int i = 0; i < n; i++) a[i] = operator.apply((E) a[i]); }
  @SuppressWarnings("unchecked") public void sort(Comparator<? super E> c) {
    int expected = modCount;
    Arrays.sort((E[]) a, 0, n, c);
    if (modCount != expected) throw new ConcurrentModificationException();
    modCount++;
  }
  NoSuchElementException end(IndexOutOfBoundsException e) { return new NoSuchElementException(); }

  public Iterator<E> iterator() { return new Itr(); }
  private final class Itr implements Iterator<E> {
    private int at, last = -1, expected = modCount;
    public boolean hasNext() { return at != n; }
    @SuppressWarnings("unchecked") public E next() {
      if (modCount != expected) throw new ConcurrentModificationException();
      if (at >= n) throw new NoSuchElementException();
      return (E) a[last = at++];
    }
    public void remove() {
      if (last < 0) throw new IllegalStateException();
      if (modCount != expected) throw new ConcurrentModificationException();
      drop(last);
      at = last;
      last = -1;
      expected = modCount;
    }
  }
  private void writeObject(java.io.ObjectOutputStream s) throws java.io.IOException { s.putFields().put("size", n); s.writeFields(); s.writeInt(n); for (int k = 0; k < n; k++) s.writeObject(a[k]); }
  private void readObject(java.io.ObjectInputStream s) throws java.io.IOException, ClassNotFoundException { n = s.readFields().get("size", 0); s.readInt(); a = new Object[n]; for (int k = 0; k < n; k++) a[k] = s.readObject(); }
}
