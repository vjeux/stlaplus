package java.util.concurrent.locks;

import java.util.concurrent.TimeUnit;

public class ReentrantLock implements Lock, java.io.Serializable {
  private Thread owner;
  private int holds, waiting;
  public ReentrantLock() {}
  public ReentrantLock(boolean fair) {}
  public synchronized void lock() {
    Thread t = Thread.currentThread();
    boolean stopped = false;
    if (owner != t) { waiting++; while (owner != null) try { wait(); } catch (InterruptedException e) { stopped = true; } waiting--; owner = t; }
    holds++;
    if (stopped) t.interrupt();
  }
  public synchronized void lockInterruptibly() throws InterruptedException {
    Thread t = Thread.currentThread();
    if (Thread.interrupted()) throw new InterruptedException();
    if (owner != t) { waiting++; try { while (owner != null) wait(); } finally { waiting--; } owner = t; }
    holds++;
  }
  public synchronized boolean tryLock() { Thread t = Thread.currentThread(); if (owner != null && owner != t) return false; owner = t; holds++; return true; }
  public synchronized boolean tryLock(long n, TimeUnit u) throws InterruptedException {
    long end = System.nanoTime() + u.toNanos(n);
    waiting++;
    try { while (!tryLock()) { long left = end - System.nanoTime(); if (left <= 0) return false; wait(left / 1000000 + 1); } return true; } finally { waiting--; }
  }
  public synchronized void unlock() { if (owner != Thread.currentThread()) throw new IllegalMonitorStateException(); if (--holds == 0) { owner = null; if (waiting > 0) notify(); } }
  public synchronized boolean isLocked() { return owner != null; }
  public synchronized boolean isHeldByCurrentThread() { return owner == Thread.currentThread(); }
  public synchronized int getHoldCount() { return owner == Thread.currentThread() ? holds : 0; }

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
      synchronized (this) {
        long me = waits++;
        synchronized (l) { holds = l.holds; l.holds = 0; l.owner = null; if (l.waiting > 0) l.notify(); }
        try { while (signals <= me && left > 0) { wait(n == Long.MAX_VALUE ? 0 : left / 1000000 + 1); left = n == Long.MAX_VALUE ? n : n - (System.nanoTime() - start); } }
        finally { if (signals <= me) signals++; }
      }
      l.lock();
      synchronized (l) { l.holds = holds; }
      return left;
    }
    public synchronized void signal() { if (!l.isHeldByCurrentThread()) throw new IllegalMonitorStateException(); if (signals < waits) { signals++; notifyAll(); } }
    public synchronized void signalAll() { if (!l.isHeldByCurrentThread()) throw new IllegalMonitorStateException(); signals = waits; notifyAll(); }
  }
}
