package java.util.concurrent.locks;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;

public class ReentrantReadWriteLock implements ReadWriteLock, java.io.Serializable {
  private final Map<Thread, Integer> readers = new HashMap<>();
  private Thread writer;
  private int holds, wanting;
  private final ReadLock read = new ReadLock(this);
  private final WriteLock write = new WriteLock(this);
  public ReentrantReadWriteLock() {}
  public ReentrantReadWriteLock(boolean fair) {}
  public ReadLock readLock() { return read; }
  public WriteLock writeLock() { return write; }
  public synchronized boolean isWriteLocked() { return writer != null; }
  public synchronized boolean isWriteLockedByCurrentThread() { return writer == Thread.currentThread(); }
  public synchronized int getReadLockCount() { int n = 0; for (int i : readers.values()) n += i; return n; }

  private boolean mayRead(Thread t) { return writer == t || writer == null && (wanting == 0 || readers.containsKey(t)); }
  private boolean mayWrite(Thread t) { return writer == t || writer == null && readers.isEmpty(); }

  private static abstract class Half implements Lock {
    final ReentrantReadWriteLock l;
    Half(ReentrantReadWriteLock l) { this.l = l; }
    abstract boolean attempt(Thread t);
    void want(int d) {}
    public void lock() {
      Thread t = Thread.currentThread();
      boolean stopped = false;
      synchronized (l) { want(1); while (!attempt(t)) try { l.wait(); } catch (InterruptedException e) { stopped = true; } want(-1); }
      if (stopped) t.interrupt();
    }
    public void lockInterruptibly() throws InterruptedException { if (Thread.interrupted()) throw new InterruptedException(); synchronized (l) { want(1); try { while (!attempt(Thread.currentThread())) l.wait(); } finally { want(-1); } } }
    public boolean tryLock() { synchronized (l) { return attempt(Thread.currentThread()); } }
    public boolean tryLock(long n, TimeUnit u) throws InterruptedException {
      long end = System.nanoTime() + u.toNanos(n);
      synchronized (l) { while (!attempt(Thread.currentThread())) { long left = end - System.nanoTime(); if (left <= 0) return false; l.wait(left / 1000000 + 1); } return true; }
    }
  }
  public static class ReadLock extends Half {
    protected ReadLock(ReentrantReadWriteLock l) { super(l); }
    boolean attempt(Thread t) { if (!l.mayRead(t)) return false; l.readers.merge(t, 1, Integer::sum); return true; }
    public void unlock() { synchronized (l) { Thread t = Thread.currentThread(); Integer n = l.readers.get(t); if (n == null) throw new IllegalMonitorStateException("attempt to unlock read lock, not locked by current thread"); if (n == 1) { l.readers.remove(t); l.notifyAll(); } else l.readers.put(t, n - 1); } }
    public Condition newCondition() { throw new UnsupportedOperationException(); }
  }
  public static class WriteLock extends Half {
    protected WriteLock(ReentrantReadWriteLock l) { super(l); }
    void want(int d) { l.wanting += d; }
    boolean attempt(Thread t) { if (!l.mayWrite(t)) return false; l.writer = t; l.holds++; return true; }
    public void unlock() { synchronized (l) { if (l.writer != Thread.currentThread()) throw new IllegalMonitorStateException(); if (--l.holds == 0) { l.writer = null; l.notifyAll(); } } }
    public Condition newCondition() { throw new UnsupportedOperationException(); }
    public boolean isHeldByCurrentThread() { return l.isWriteLockedByCurrentThread(); }
  }
}
