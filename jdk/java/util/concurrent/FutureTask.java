package java.util.concurrent;

public class FutureTask<V> implements RunnableFuture<V> {
  private final Callable<V> c;
  private int state; // 0 new, 1 running, 2 done, 3 failed, 4 cancelled
  private V value;
  private Throwable error;
  private Thread runner;
  public FutureTask(Callable<V> callable) { this.c = java.util.Objects.requireNonNull(callable); }
  public FutureTask(Runnable runnable, V result) { this(() -> { runnable.run(); return result; }); }
  public synchronized boolean isDone() { return state >= 2; }
  public synchronized boolean isCancelled() { return state == 4; }
  protected void done() {}
  private void finish(int s, V v, Throwable e) { synchronized (this) { if (state >= 2) return; state = s; value = v; error = e; runner = null; notifyAll(); } done(); }
  public void run() {
    synchronized (this) { if (state != 0) return; state = 1; runner = Thread.currentThread(); }
    try { finish(2, c.call(), null); } catch (Throwable e) { finish(3, null, e); }
  }
  public boolean cancel(boolean interrupt) { synchronized (this) { if (state >= 2) return false; if (interrupt && runner != null) runner.interrupt(); state = 4; notifyAll(); } done(); return true; }
  private V report() throws ExecutionException { if (state == 4) throw new CancellationException(); if (state == 3) throw new ExecutionException(error); return value; }
  public synchronized V get() throws InterruptedException, ExecutionException { while (state < 2) wait(); return report(); }
  public synchronized V get(long n, TimeUnit unit) throws InterruptedException, ExecutionException, TimeoutException { long end = System.nanoTime() + unit.toNanos(n); while (state < 2) { long left = end - System.nanoTime(); if (left <= 0) throw new TimeoutException(); wait(left / 1000000 + 1); } return report(); }
}
