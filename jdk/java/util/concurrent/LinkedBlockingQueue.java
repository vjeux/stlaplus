package java.util.concurrent;

import java.util.*;

public class LinkedBlockingQueue<E> extends AbstractQueue<E> implements BlockingQueue<E>, java.io.Serializable {
  private final ArrayDeque<E> q = new ArrayDeque<>();
  private final int cap;
  public LinkedBlockingQueue() { this(Integer.MAX_VALUE); }
  public LinkedBlockingQueue(int cap) { if (cap <= 0) throw new IllegalArgumentException(); this.cap = cap; }
  public LinkedBlockingQueue(Collection<? extends E> c) { this(); addAll(c); }
  public synchronized int size() { return q.size(); }
  public synchronized int remainingCapacity() { return cap - q.size(); }
  public synchronized boolean offer(E e) { Objects.requireNonNull(e); if (q.size() >= cap) return false; q.add(e); notifyAll(); return true; }
  public synchronized boolean offer(E e, long n, TimeUnit unit) throws InterruptedException { long end = System.nanoTime() + unit.toNanos(n); while (!offer(e)) { long left = end - System.nanoTime(); if (left <= 0) return false; wait(left / 1000000 + 1); } return true; }
  public synchronized void put(E e) throws InterruptedException { while (!offer(e)) wait(); }
  public synchronized E poll() { E e = q.poll(); if (e != null) notifyAll(); return e; }
  public synchronized E poll(long n, TimeUnit unit) throws InterruptedException { long end = System.nanoTime() + unit.toNanos(n); E e; while ((e = poll()) == null) { long left = end - System.nanoTime(); if (left <= 0) return null; wait(left / 1000000 + 1); } return e; }
  public synchronized E take() throws InterruptedException { E e; while ((e = poll()) == null) wait(); return e; }
  public synchronized E peek() { return q.peek(); }
  public synchronized boolean remove(Object o) { boolean r = q.remove(o); if (r) notifyAll(); return r; }
  public synchronized boolean contains(Object o) { return q.contains(o); }
  public synchronized Object[] toArray() { return q.toArray(); }
  public synchronized void clear() { q.clear(); notifyAll(); }
  public int drainTo(Collection<? super E> c) { return drainTo(c, Integer.MAX_VALUE); }
  public synchronized int drainTo(Collection<? super E> c, int max) { int n = 0; for (E e; n < max && (e = poll()) != null; n++) c.add(e); return n; }
  @SuppressWarnings("unchecked") public Iterator<E> iterator() { Iterator<Object> i = Arrays.asList(toArray()).iterator(); return new Iterator<E>() { E last; public boolean hasNext() { return i.hasNext(); } public E next() { return last = (E) i.next(); } public void remove() { LinkedBlockingQueue.this.remove(last); } }; }
}
