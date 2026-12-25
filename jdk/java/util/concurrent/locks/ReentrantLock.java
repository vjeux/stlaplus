package java.util.concurrent.locks;

import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

public class ReentrantLock implements Lock, java.io.Serializable {
  /** 0 is free, 1 taken, and 2 taken while others may wait in the monitor. */
  private final AtomicInteger state = new AtomicInteger();
  private Thread owner;
  private int holds;
  public ReentrantLock() {}
  public ReentrantLock(boolean fair) {}
  private boolean attempt(Thread t) {
    if (owner == t) { holds++; return true; }
    if (state.get() != 0 || !state.compareAndSet(0, 1)) return false;
    owner = t;
    holds = 1;
    return true;
  }
  private boolean await(Thread t, long limit, boolean stop) throws InterruptedException {
    long end = limit > 0 ? System.nanoTime() + limit : 0;
    for (int i = 0; i < 60; i++) if (attempt(t)) return true;
    boolean stopped = false;
    synchronized (this) {
      while (state.getAndSet(2) != 0) {
        long left = 0;
        if (limit > 0) { left = end - System.nanoTime(); if (left <= 0) return false; }
        // One that is called and gives up calls the next one.
        try { wait(limit > 0 ? left / 1000000 + 1 : 0); } catch (InterruptedException e) { if (stop) { notify(); throw e; } stopped = true; }
      }
    }
    owner = t;
    holds = 1;
    if (stopped) t.interrupt();
    return true;
  }
  public void lock() {
    Thread t = Thread.currentThread();
    if (attempt(t)) return;
    try { await(t, 0, false); } catch (InterruptedException e) { throw new Error(e); }
  }
  public void lockInterruptibly() throws InterruptedException {
    if (Thread.interrupted()) throw new InterruptedException();
    Thread t = Thread.currentThread();
    if (!attempt(t)) await(t, 0, true);
  }
  public boolean tryLock() { return attempt(Thread.currentThread()); }
  public boolean tryLock(long n, TimeUnit unit) throws InterruptedException {
    if (Thread.interrupted()) throw new InterruptedException();
    Thread t = Thread.currentThread();
    long limit = unit.toNanos(n);
    return attempt(t) || limit > 0 && await(t, limit, true);
  }
  /** The monitor first: if that fails, nothing has happened yet. */
  private void free() {
    if (state.get() == 1) { owner = null; if (state.compareAndSet(1, 0)) return; owner = Thread.currentThread(); }
    synchronized (this) { owner = null; state.set(0); notify(); }
  }
  public void unlock() { if (owner != Thread.currentThread()) throw new IllegalMonitorStateException(); if (holds == 1) free(); else holds--; }
  public boolean isLocked() { return state.get() != 0; }
  public boolean isHeldByCurrentThread() { return owner == Thread.currentThread(); }
  public int getHoldCount() { return owner == Thread.currentThread() ? holds : 0; }
  @Override public String toString() { Thread o = owner; return super.toString() + (o == null ? "[Unlocked]" : "[Locked by thread " + o.getName() + "]"); }

  public Condition newCondition() { return new Cond(this); }
  private static final class Cond implements Condition {
    private final ReentrantLock l;
    private long signals, waits;  // numbers of waiters let go and arrived
    Cond(ReentrantLock l) { this.l = l; }
    public void await() throws InterruptedException { awaitNanos(Long.MAX_VALUE); }
    public boolean await(long n, TimeUnit u) throws InterruptedException { return awaitNanos(u.toNanos(n)) > 0; }
    public long awaitNanos(long n) throws InterruptedException {
      if (!l.isHeldByCurrentThread()) throw new IllegalMonitorStateException();
      long start = System.nanoTime(), left = n;
      int holds;
      holds = l.holds;
      // Who is interrupted gets the lock back, too, before that shows.
      try {
        synchronized (this) {
          long me = waits++;
          l.free();
          try { while (signals <= me && left > 0) { wait(n == Long.MAX_VALUE ? 0 : left / 1000000 + 1); left = n == Long.MAX_VALUE ? n : n - (System.nanoTime() - start); } }
          finally { if (signals <= me) signals++; }
        }
      } finally { l.lock(); l.holds = holds; }
      return left;
    }
    public synchronized void signal() { if (!l.isHeldByCurrentThread()) throw new IllegalMonitorStateException(); if (signals < waits) { signals++; notifyAll(); } }
    public synchronized void signalAll() { if (!l.isHeldByCurrentThread()) throw new IllegalMonitorStateException(); signals = waits; notifyAll(); }
  }
}
