package java.util.concurrent.locks;

import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * One number says who has the lock: a bit for a writer, and how many times it is held for reading. Who does not get it stands in a
 * queue, and a bit says that there is one. Who gives the lock back wakes the first in the queue only, and a reader that gets it wakes
 * the reader behind it. As in Java, who comes at the right moment may get the lock before the queue, but a new reader lets a writer
 * at the head of the queue go first.
 */
public class ReentrantReadWriteLock implements ReadWriteLock, java.io.Serializable {
  private static final int WRITER = 1 << 30, WAITING = 1 << 29, WANTED = 1 << 28, READS = WANTED - 1;
  /** So often a thread looks at a lock before it waits. */
  private static final int SPINS = 60;

  private final AtomicInteger state = new AtomicInteger();
  private Thread writer;
  private int holds;
  private Node head, tail; // only changed in the monitor
  private final ReadLock read = new ReadLock(this);
  private final WriteLock write = new WriteLock(this);
  public ReentrantReadWriteLock() {}
  public ReentrantReadWriteLock(boolean fair) {}
  public ReadLock readLock() { return read; }
  public WriteLock writeLock() { return write; }
  public boolean isWriteLocked() { return (state.get() & WRITER) != 0; }
  public boolean isWriteLockedByCurrentThread() { return writer == Thread.currentThread(); }
  public int getWriteHoldCount() { return isWriteLockedByCurrentThread() ? holds : 0; }
  public int getReadLockCount() { return state.get() & READS; }
  public int getReadHoldCount() { return Held.of(Thread.currentThread()).times(this); }

  /**
   * Takes the lock if that is possible now. Whatever can fail comes before that step, here
   * and where the lock is given back: a StackOverflowError must not leave the lock taken, or let a thread sleep on.
   */
  private boolean attempt(Thread t, boolean toWrite, boolean first) {
    Held h = toWrite ? null : Held.of(t).room();
    while (true) {
      int x = state.get();
      if (toWrite) {
        if (writer == t) { holds++; return true; }
        if ((x & (WRITER | READS)) != 0) return false;
        if (state.compareAndSet(x, x | WRITER)) { writer = t; holds = 1; return true; }
      } else {
        if (writer != t && ((x & WRITER) != 0 || !first && (x & WANTED) != 0 && h.times(this) == 0)) return false;
        if ((x & READS) == READS) throw new Error("Maximum lock count exceeded");
        if (state.compareAndSet(x, x + 1)) { h.add(this); return true; }
      }
    }
  }
  private void change(int off, int on) { int x; do x = state.get(); while (!state.compareAndSet(x, x & ~off | on)); }

  /** A thread that waits. */
  private static final class Node {
    final boolean toWrite;
    Node before, next;
    private boolean called;
    Node(boolean w) { toWrite = w; }
    synchronized void call() { called = true; notify(); }
    /** Waits until it is called. Answers false if the time was over before. */
    synchronized boolean sit(long end) throws InterruptedException {
      while (!called) {
        long left = 0;
        if (end != 0) { left = end - System.nanoTime(); if (left <= 0) return false; }
        wait(end != 0 ? left / 1000000 + 1 : 0);
      }
      called = false;
      return true;
    }
    int await(long end) { try { return sit(end) ? 0 : LATE; } catch (InterruptedException e) { return STOPPED; } }
  }
  /** Says in the state who is first in the queue. */
  private void mark() { change(WAITING | WANTED, head == null ? 0 : head.toWrite ? WAITING | WANTED : WAITING); }
  private synchronized void join(Node n) { if (tail == null) head = n; else { tail.next = n; n.before = tail; } tail = n; mark(); }
  private synchronized Node leave(Node n) {
    if (n.before == null) head = n.next; else n.before.next = n.next;
    if (n.next == null) tail = n.before; else n.next.before = n.before;
    mark();
    return head;
  }
  private static final int GOT = 1, LATE = 2, STOPPED = 4;
  /** Waits for the lock, until `end` if that is not 0. Answers false if the time was over. */
  private boolean await(Thread t, boolean toWrite, long end, boolean stop) throws InterruptedException {
    for (int i = 0; i < SPINS; i++) if (attempt(t, toWrite, false)) return true;
    Node n = new Node(toWrite);
    join(n);
    int r = 0;
    try { r = queued(t, n, end, stop); } finally { pass(leave(n), (r & GOT) != 0, toWrite); }
    if ((r & STOPPED) != 0) t.interrupt();
    return (r & GOT) != 0;
  }
  private int queued(Thread t, Node n, long end, boolean stop) throws InterruptedException {
    int r = 0;
    while (true) {
      // The first one looks again after it stands in the queue: nobody may have seen it there.
      if (n.before == null && attempt(t, n.toWrite, true)) return r | GOT;
      int k = n.await(end);
      if (k == LATE) return r | LATE;
      if (k == STOPPED) { if (stop) throw new InterruptedException(); r |= STOPPED; }
    }
  }
  /** A reader lets the next one in. One that gives up may have been called, or have kept others back. */
  private void pass(Node first, boolean done, boolean toWrite) {
    if (first == null) return;
    if (done ? !toWrite && !first.toWrite : (state.get() & WRITER) == 0) first.call();
  }

  /** Gives back what one call took, and wakes the first who waits if the lock is free then. */
  private void free(Held h) {
    while (true) {
      int x = state.get(), y = h == null ? x & ~WRITER : x - 1;
      if ((x & WAITING) != 0 && (y & (WRITER | READS)) == 0) {
        synchronized (this) {
          Node first = head;
          if (h == null) writer = null; else h.remove(this);
          do x = state.get(); while (!state.compareAndSet(x, h == null ? x & ~WRITER : x - 1));
          if (first != null) first.call();
          return;
        }
      }
      if (h == null) writer = null;
      if (state.compareAndSet(x, y)) { if (h != null) h.remove(this); return; }
      if (h == null) writer = Thread.currentThread();
    }
  }

  private static abstract class Half implements Lock {
    final ReentrantReadWriteLock l;
    Half(ReentrantReadWriteLock l) { this.l = l; }
    abstract boolean toWrite();
    public void lock() {
      Thread t = Thread.currentThread();
      if (l.attempt(t, toWrite(), false)) return;
      try { l.await(t, toWrite(), 0, false); } catch (InterruptedException e) { throw new Error(e); }
    }
    public void lockInterruptibly() throws InterruptedException {
      Thread t = Thread.currentThread();
      if (Thread.interrupted()) throw new InterruptedException();
      if (!l.attempt(t, toWrite(), false)) l.await(t, toWrite(), 0, true);
    }
    /** Does not care who waits. */
    public boolean tryLock() { return l.attempt(Thread.currentThread(), toWrite(), true); }
    public boolean tryLock(long n, TimeUnit u) throws InterruptedException {
      Thread t = Thread.currentThread();
      long limit = u.toNanos(n);
      if (Thread.interrupted()) throw new InterruptedException();
      return l.attempt(t, toWrite(), false) || limit > 0 && l.await(t, toWrite(), System.nanoTime() + limit | 1, true);
    }
  }
  public static class ReadLock extends Half {
    protected ReadLock(ReentrantReadWriteLock l) { super(l); }
    boolean toWrite() { return false; }
    public void unlock() {
      Held h = Held.of(Thread.currentThread());
      if (h.times(l) == 0) throw new IllegalMonitorStateException("attempt to unlock read lock, not locked by current thread");
      l.free(h);
    }
    public Condition newCondition() { throw new UnsupportedOperationException(); }
    @Override public String toString() { return super.toString() + "[Read locks = " + l.getReadLockCount() + "]"; }
  }
  public static class WriteLock extends Half {
    protected WriteLock(ReentrantReadWriteLock l) { super(l); }
    boolean toWrite() { return true; }
    public void unlock() {
      if (l.writer != Thread.currentThread()) throw new IllegalMonitorStateException();
      if (l.holds == 1) l.free(null); else l.holds--;
    }
    public Condition newCondition() { throw new UnsupportedOperationException(); }
    public boolean isHeldByCurrentThread() { return l.isWriteLockedByCurrentThread(); }
    public int getHoldCount() { return l.getWriteHoldCount(); }
    @Override public String toString() { Thread o = l.writer; return super.toString() + (o == null ? "[Unlocked]" : "[Locked by thread " + o.getName() + "]"); }
  }
  @Override public String toString() { int x = state.get(); return super.toString() + "[Write locks = " + ((x & WRITER) != 0 ? holds : 0) + ", Read locks = " + (x & READS) + "]"; }
}
