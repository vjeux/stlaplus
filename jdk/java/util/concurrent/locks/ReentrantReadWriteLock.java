package java.util.concurrent.locks;

import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * One number says who has the lock: a bit for a writer, and how many times it is held for reading. Who does not get it waits in the
 * monitor of the lock, and leaves a bit that tells the others to wake it. As in Java, a new reader lets a writer that waits go first.
 */
public class ReentrantReadWriteLock implements ReadWriteLock, java.io.Serializable {
  private static final int WRITER = 1 << 30, WAITING = 1 << 29, WANTED = 1 << 28, READS = WANTED - 1;
  /** So often a thread looks at a lock before it waits. */
  private static final int SPINS = 60;

  private final AtomicInteger state = new AtomicInteger();
  private Thread writer;
  private int holds;
  // How many threads wait, and how many of them want to write. Only changed in the monitor.
  private int waiting, wanting;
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
   * Takes the lock if that is possible now. `off` are bits to clear in the same step. Whatever can fail comes before that step, here
   * and where the lock is given back: a StackOverflowError must not leave the lock taken, or let a thread sleep on.
   */
  private boolean attempt(Thread t, boolean toWrite, int off, boolean barge) {
    Held h = toWrite ? null : Held.of(t).room();
    while (true) {
      int x = state.get();
      if (toWrite) {
        if (writer == t) { holds++; return off == 0 || clear(off); }
        if ((x & (WRITER | READS)) != 0) return false;
        if (state.compareAndSet(x, (x | WRITER) & ~off)) { writer = t; holds = 1; return true; }
      } else {
        if (writer != t && ((x & WRITER) != 0 || !barge && (x & WANTED) != 0 && h.times(this) == 0)) return false;
        if ((x & READS) == READS) throw new Error("Maximum lock count exceeded");
        if (state.compareAndSet(x, x + 1 & ~off)) { h.add(this); return true; }
      }
    }
  }
  private boolean clear(int off) { int x; do x = state.get(); while (!state.compareAndSet(x, x & ~off)); return true; }
  /** Waits for the lock, at most so many nanoseconds if `limit` is above zero. Answers false if the time was over. */
  private boolean await(Thread t, boolean toWrite, long limit, boolean stop) throws InterruptedException {
    long end = limit > 0 ? System.nanoTime() + limit : 0;
    for (int i = 0; i < SPINS; i++) if (attempt(t, toWrite, 0, false)) return true;
    boolean stopped = false, done = false;
    synchronized (this) {
      waiting++;
      if (toWrite) wanting++;
      try {
        while (true) {
          // Who gets the lock takes the bits away that stood for it alone. A writer in the monitor is not kept back by its own wish.
          int off = waiting == 1 ? WAITING | WANTED : wanting == (toWrite ? 1 : 0) ? WANTED : 0;
          if (attempt(t, toWrite, off, false)) { done = true; break; }
          int x = state.get(), y = x | WAITING | (wanting > 0 ? WANTED : 0);
          if (x != y) { state.compareAndSet(x, y); continue; }
          long left = 0;
          if (limit > 0) { left = end - System.nanoTime(); if (left <= 0) break; }
          try { wait(limit > 0 ? left / 1000000 + 1 : 0); } catch (InterruptedException e) { if (stop) throw e; stopped = true; }
        }
      } finally {
        waiting--;
        if (toWrite) wanting--;
        if (!done) { int off = waiting == 0 ? WAITING | WANTED : wanting == 0 ? WANTED : 0; if (off != 0) clear(off); if (toWrite) notifyAll(); }
      }
    }
    if (stopped) t.interrupt();
    return done;
  }
  /** Gives back what one call took, and wakes those who wait if the lock is free then. */
  private void free(Held h) {
    while (true) {
      int x = state.get(), y = h == null ? x & ~WRITER : x - 1;
      if ((x & WAITING) != 0 && (y & (WRITER | READS)) == 0) {
        synchronized (this) {
          give(h);
          do x = state.get(); while (!state.compareAndSet(x, h == null ? x & ~WRITER : x - 1));
          notifyAll();
          return;
        }
      }
      if (h == null) writer = null;
      if (state.compareAndSet(x, y)) { if (h != null) h.remove(this); return; }
      if (h == null) writer = Thread.currentThread();
    }
  }
  private void give(Held h) { if (h == null) writer = null; else h.remove(this); }

  private static abstract class Half implements Lock {
    final ReentrantReadWriteLock l;
    Half(ReentrantReadWriteLock l) { this.l = l; }
    abstract boolean toWrite();
    public void lock() {
      Thread t = Thread.currentThread();
      if (l.attempt(t, toWrite(), 0, false)) return;
      try { l.await(t, toWrite(), 0, false); } catch (InterruptedException e) { throw new Error(e); }
    }
    public void lockInterruptibly() throws InterruptedException {
      Thread t = Thread.currentThread();
      if (Thread.interrupted()) throw new InterruptedException();
      if (!l.attempt(t, toWrite(), 0, false)) l.await(t, toWrite(), 0, true);
    }
    /** Does not care who waits. */
    public boolean tryLock() { return l.attempt(Thread.currentThread(), toWrite(), 0, true); }
    public boolean tryLock(long n, TimeUnit u) throws InterruptedException {
      Thread t = Thread.currentThread();
      long limit = u.toNanos(n);
      if (Thread.interrupted()) throw new InterruptedException();
      return l.attempt(t, toWrite(), 0, false) || limit > 0 && l.await(t, toWrite(), limit, true);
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
