package java.util.concurrent;

import java.util.*;

public class ThreadPoolExecutor implements ExecutorService {
  private final Deque<Runnable> q = new ArrayDeque<>();
  private final Set<Thread> threads = new LinkedHashSet<>();
  private final int core, max;
  private final long keep;
  private final ThreadFactory factory;
  private int idle;
  private boolean down;

  public ThreadPoolExecutor(int core, int max, long keep, TimeUnit unit, BlockingQueue<Runnable> workQueue) { this(core, max, keep, unit, workQueue, Executors.defaultThreadFactory()); }
  public ThreadPoolExecutor(int core, int max, long keep, TimeUnit unit, BlockingQueue<Runnable> workQueue, ThreadFactory threadFactory) { this.core = core; this.max = max; this.keep = unit.toMillis(keep); factory = threadFactory; }
  public void execute(Runnable command) {
    Objects.requireNonNull(command);
    Thread t = null;
    synchronized (this) {
      if (down) throw new RejectedExecutionException("Task " + command + " rejected from " + this);
      q.add(command);
      if (threads.size() < core || idle < q.size() && threads.size() < max) { t = factory.newThread(() -> work()); threads.add(t); } else notify();
    }
    if (t != null) t.start();
  }
  protected void beforeExecute(Thread t, Runnable r) {}
  protected void afterExecute(Runnable r, Throwable t) {}
  private Runnable next() {
    synchronized (this) {
      while (true) {
        Runnable r = q.poll();
        if (r != null) return r;
        boolean extra = threads.size() > core;
        if (!down) { idle++; try { wait(extra ? Math.max(keep, 1) : 0); } catch (InterruptedException e) { } idle--; }
        if (q.isEmpty() && (down || extra)) { threads.remove(Thread.currentThread()); notifyAll(); return null; }
      }
    }
  }
  private void work() { for (Runnable r; (r = next()) != null; ) { Throwable e = null; beforeExecute(Thread.currentThread(), r); try { r.run(); } catch (Throwable t) { e = t; } afterExecute(r, e); if (e != null) { Thread t = Thread.currentThread(); t.getUncaughtExceptionHandler().uncaughtException(t, e); } } }
  public synchronized void shutdown() { down = true; notifyAll(); }
  public synchronized List<Runnable> shutdownNow() { down = true; List<Runnable> l = new ArrayList<>(q); q.clear(); for (Thread t : threads) t.interrupt(); notifyAll(); return l; }
  public synchronized boolean isShutdown() { return down; }
  public synchronized boolean isTerminated() { return down && threads.isEmpty(); }
  public synchronized int getActiveCount() { return threads.size() - idle; }
  public synchronized int getPoolSize() { return threads.size(); }
  public synchronized boolean awaitTermination(long n, TimeUnit unit) throws InterruptedException { long end = System.nanoTime() + unit.toNanos(n); while (!isTerminated()) { long left = end - System.nanoTime(); if (left <= 0) return false; wait(left / 1000000 + 1); } return true; }
  public <T> Future<T> submit(Callable<T> c) { FutureTask<T> t = new FutureTask<>(c); execute(t); return t; }
  public <T> Future<T> submit(Runnable r, T v) { FutureTask<T> t = new FutureTask<>(r, v); execute(t); return t; }
  public Future<?> submit(Runnable r) { return submit(r, null); }
  public <T> List<Future<T>> invokeAll(Collection<? extends Callable<T>> c) throws InterruptedException { List<Future<T>> l = new ArrayList<>(); for (Callable<T> x : c) l.add(submit(x)); for (Future<T> f : l) try { f.get(); } catch (CancellationException | ExecutionException e) { } return l; }
}
