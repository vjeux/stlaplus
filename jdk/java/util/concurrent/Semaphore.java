package java.util.concurrent;

public class Semaphore implements java.io.Serializable {
  private int n;
  public Semaphore(int n) { this.n = n; }
  public Semaphore(int n, boolean fair) { this.n = n; }
  public void acquire() throws InterruptedException { acquire(1); }
  public synchronized void acquire(int k) throws InterruptedException { if (Thread.interrupted()) throw new InterruptedException(); while (n < k) wait(); n -= k; }
  public synchronized void acquireUninterruptibly() { boolean stopped = false; while (n < 1) try { wait(); } catch (InterruptedException e) { stopped = true; } n--; if (stopped) Thread.currentThread().interrupt(); }
  public synchronized boolean tryAcquire() { if (n < 1) return false; n--; return true; }
  public synchronized boolean tryAcquire(long d, TimeUnit unit) throws InterruptedException { long end = System.nanoTime() + unit.toNanos(d); while (n < 1) { long left = end - System.nanoTime(); if (left <= 0) return false; wait(left / 1000000 + 1); } n--; return true; }
  public void release() { release(1); }
  public synchronized void release(int k) { n += k; notifyAll(); }
  public synchronized int availablePermits() { return n; }
}
