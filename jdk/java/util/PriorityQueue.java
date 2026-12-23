package java.util;

public class PriorityQueue<E> extends AbstractQueue<E> implements java.io.Serializable {
  private Object[] a;
  private int n;
  private Comparator<? super E> c;
  public PriorityQueue() { this(11, null); }
  public PriorityQueue(int cap) { this(cap, null); }
  public PriorityQueue(Comparator<? super E> c) { this(11, c); }
  public PriorityQueue(int cap, Comparator<? super E> c) { if (cap < 1) throw new IllegalArgumentException(); a = new Object[cap]; this.c = c; }
  public PriorityQueue(Collection<? extends E> x) { this(Math.max(x.size(), 1), null); addAll(x); }
  @SuppressWarnings("unchecked") private boolean less(Object x, Object y) { return (c == null ? ((Comparable<Object>) x).compareTo(y) : ((Comparator<Object>) c).compare(x, y)) < 0; }
  private void up(int k, Object x) { while (k > 0) { int p = k - 1 >>> 1; if (!less(x, a[p])) break; a[k] = a[p]; k = p; } a[k] = x; }
  private void down(int k, Object x) { while (k < n >>> 1) { int i = 2 * k + 1; if (i + 1 < n && less(a[i + 1], a[i])) i++; if (!less(a[i], x)) break; a[k] = a[i]; k = i; } a[k] = x; }
  public int size() { return n; }
  public boolean offer(E e) { Objects.requireNonNull(e); if (n == a.length) a = Arrays.copyOf(a, n * 2 + 1); up(n++, e); return true; }
  @SuppressWarnings("unchecked") public E peek() { return (E) a[0]; }
  @SuppressWarnings("unchecked") public E poll() { if (n == 0) return null; E r = (E) a[0]; Object x = a[--n]; a[n] = null; if (n > 0) down(0, x); return r; }
  private void removeAt(int i) { Object x = a[--n]; a[n] = null; if (i == n) return; down(i, x); if (a[i] == x) up(i, x); }
  public boolean remove(Object o) { for (int i = 0; i < n; i++) if (o.equals(a[i])) { removeAt(i); return true; } return false; }
  public void clear() { Arrays.fill(a, 0, n, null); n = 0; }
  public Comparator<? super E> comparator() { return c; }
  public Iterator<E> iterator() { return new Iterator<E>() { int i; public boolean hasNext() { return i < n; } @SuppressWarnings("unchecked") public E next() { if (i >= n) throw new NoSuchElementException(); return (E) a[i++]; } public void remove() { removeAt(--i); } }; }
  private void writeObject(java.io.ObjectOutputStream o) throws java.io.IOException { java.io.ObjectOutputStream.PutField f = o.putFields(); f.put("size", n); f.put("comparator", (Object) c); o.writeFields(); o.writeInt(Math.max(2, n + 1)); for (int k = 0; k < n; k++) o.writeObject(a[k]); }
  @SuppressWarnings("unchecked") private void readObject(java.io.ObjectInputStream i) throws java.io.IOException, ClassNotFoundException { java.io.ObjectInputStream.GetField f = i.readFields(); n = f.get("size", 0); c = (Comparator<? super E>) f.get("comparator", (Object) null); i.readInt(); a = new Object[Math.max(n, 1)]; for (int k = 0; k < n; k++) a[k] = i.readObject(); }
}
