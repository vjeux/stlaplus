package java.util.concurrent;

public class CountDownLatch {
  private long n;
  public CountDownLatch(int n) { if (n < 0) throw new IllegalArgumentException("count < 0"); this.n = n; }
  public synchronized void await() throws InterruptedException { if (Thread.interrupted()) throw new InterruptedException(); while (n > 0) wait(); }
  public synchronized boolean await(long d, TimeUnit unit) throws InterruptedException { long end = System.nanoTime() + unit.toNanos(d); while (n > 0) { long left = end - System.nanoTime(); if (left <= 0) return false; wait(left / 1000000 + 1); } return true; }
  public synchronized void countDown() { if (n > 0 && --n == 0) notifyAll(); }
  public synchronized long getCount() { return n; }
  public String toString() { return super.toString() + "[Count = " + getCount() + "]"; }
}
