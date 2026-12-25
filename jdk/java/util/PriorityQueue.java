package java.util;

public class PriorityQueue<E> extends AbstractQueue<E> implements java.io.Serializable {
  private Object[] a;
  private int n;
  private Comparator<? super E> c;
  public PriorityQueue() { this(11, null); }
  public PriorityQueue(int cap) { this(cap, null); }
  public PriorityQueue(Comparator<? super E> comparator) { this(11, comparator); }
  public PriorityQueue(int cap, Comparator<? super E> comparator) { if (cap < 1) throw new IllegalArgumentException(); a = new Object[cap]; this.c = comparator; }
  /** All elements at once: the parts of the heap are put in order from the last one to the first. */
  @SuppressWarnings("unchecked") public PriorityQueue(Collection<? extends E> x) {
    c = x instanceof SortedSet ? (Comparator<? super E>) ((SortedSet<?>) x).comparator() : x instanceof PriorityQueue ? (Comparator<? super E>) ((PriorityQueue<?>) x).c : null;
    a = x.toArray();
    n = a.length;
    for (Object e : a) Objects.requireNonNull(e);
    if (n == 0) a = new Object[1];
    if (!(x instanceof SortedSet || x instanceof PriorityQueue)) for (int i = (n >>> 1) - 1; i >= 0; i--) down(i, a[i]);
  }
  @SuppressWarnings("unchecked") private int compare(Object x, Object y) { return c == null ? ((Comparable<Object>) x).compareTo(y) : ((Comparator<Object>) c).compare(x, y); }
  private void up(int k, Object x) { while (k > 0) { int p = k - 1 >>> 1; if (compare(x, a[p]) >= 0) break; a[k] = a[p]; k = p; } a[k] = x; }
  private void down(int k, Object x) { while (k < n >>> 1) { int i = 2 * k + 1; if (i + 1 < n && compare(a[i], a[i + 1]) > 0) i++; if (compare(x, a[i]) <= 0) break; a[k] = a[i]; k = i; } a[k] = x; }
  public int size() { return n; }
  public boolean offer(E e) { Objects.requireNonNull(e); changes++; if (n == a.length) a = Arrays.copyOf(a, n * 2 + 1); up(n++, e); return true; }
  @SuppressWarnings("unchecked") public E peek() { return (E) a[0]; }
  @SuppressWarnings("unchecked") public E poll() { if (n == 0) return null; changes++; E r = (E) a[0]; Object x = a[--n]; a[n] = null; if (n > 0) down(0, x); return r; }
  /** Answers the element that was put in front of place i, if it was one. */
  private Object removeAt(int i) { changes++; Object x = a[--n]; a[n] = null; if (i == n) return null; down(i, x); if (a[i] != x) return null; up(i, x); return a[i] == x ? null : x; }
  private int changes;
  private void heapify() { for (int i = (n >>> 1) - 1; i >= 0; i--) down(i, a[i]); }
  /** Those that stay keep their places among each other, and then the heap is made again. */
  @SuppressWarnings("unchecked") public boolean removeIf(java.util.function.Predicate<? super E> filter) {
    Objects.requireNonNull(filter);
    int mc = ++changes, k = 0, old = n;
    boolean[] gone = new boolean[n];
    for (int i = 0; i < old; i++) gone[i] = filter.test((E) a[i]);
    if (mc != changes) throw new ConcurrentModificationException();
    for (int i = 0; i < old; i++) if (!gone[i]) a[k++] = a[i];
    if (k == old) return false;
    Arrays.fill(a, k, old, null);
    n = k;
    heapify();
    return true;
  }
  public boolean removeAll(Collection<?> c) { Objects.requireNonNull(c); return removeIf(e -> c.contains(e)); }
  public boolean retainAll(Collection<?> c) { Objects.requireNonNull(c); return removeIf(e -> !c.contains(e)); }
  public boolean remove(Object o) { if (o != null) for (int i = 0; i < n; i++) if (o.equals(a[i])) { removeAt(i); return true; } return false; }
  public void clear() { changes++; Arrays.fill(a, 0, n, null); n = 0; }
  public Comparator<? super E> comparator() { return c; }
  public Iterator<E> iterator() {
    return new Iterator<E>() {
      private int i, last = -1, expected = changes;
      private Object own;
      private ArrayDeque<Object> later; // those that a removal has put in front
      public boolean hasNext() { return i < n || later != null && !later.isEmpty(); }
      @SuppressWarnings("unchecked") public E next() {
        if (expected != changes) throw new ConcurrentModificationException();
        if (i < n) return (E) a[last = i++];
        last = -1;
        own = later == null ? null : later.poll();
        if (own == null) throw new NoSuchElementException();
        return (E) own;
      }
      public void remove() {
        if (expected != changes) throw new ConcurrentModificationException();
        if (last != -1) {
          Object x = removeAt(last);
          last = -1;
          if (x == null) i--; else { if (later == null) later = new ArrayDeque<>(); later.add(x); }
        } else if (own != null) { for (int k = 0; k < n; k++) if (a[k] == own) { removeAt(k); break; } own = null; }
        else throw new IllegalStateException();
        expected = changes;
      }
    };
  }
  private void writeObject(java.io.ObjectOutputStream s) throws java.io.IOException { java.io.ObjectOutputStream.PutField f = s.putFields(); f.put("size", n); f.put("comparator", (Object) c); s.writeFields(); s.writeInt(Math.max(2, n + 1)); for (int k = 0; k < n; k++) s.writeObject(a[k]); }
  @SuppressWarnings("unchecked") private void readObject(java.io.ObjectInputStream s) throws java.io.IOException, ClassNotFoundException { java.io.ObjectInputStream.GetField f = s.readFields(); n = f.get("size", 0); c = (Comparator<? super E>) f.get("comparator", (Object) null); s.readInt(); a = new Object[Math.max(n, 1)]; for (int k = 0; k < n; k++) a[k] = s.readObject(); }
}
