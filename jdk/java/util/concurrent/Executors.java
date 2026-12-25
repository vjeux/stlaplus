package java.util.concurrent;

import java.util.concurrent.atomic.AtomicInteger;

public class Executors {
  private static final AtomicInteger POOLS = new AtomicInteger(1);
  public static ThreadFactory defaultThreadFactory() { int p = POOLS.getAndIncrement(); AtomicInteger n = new AtomicInteger(1); return r -> { Thread t = new Thread(r, "pool-" + p + "-thread-" + n.getAndIncrement()); if (t.isDaemon()) t.setDaemon(false); return t; }; }
  public static ExecutorService newFixedThreadPool(int n) { return newFixedThreadPool(n, defaultThreadFactory()); }
  public static ExecutorService newFixedThreadPool(int n, ThreadFactory threadFactory) { if (n <= 0) throw new IllegalArgumentException(); return new ThreadPoolExecutor(n, n, 0, TimeUnit.MILLISECONDS, null, threadFactory); }
  public static ExecutorService newSingleThreadExecutor() { return newFixedThreadPool(1); }
  public static ExecutorService newSingleThreadExecutor(ThreadFactory threadFactory) { return newFixedThreadPool(1, threadFactory); }
  public static ExecutorService newCachedThreadPool() { return newCachedThreadPool(defaultThreadFactory()); }
  public static ExecutorService newCachedThreadPool(ThreadFactory threadFactory) { return new ThreadPoolExecutor(0, Integer.MAX_VALUE, 60, TimeUnit.SECONDS, null, threadFactory); }
  public static ExecutorService newWorkStealingPool() { return newFixedThreadPool(Runtime.getRuntime().availableProcessors()); }
  public static <T> Callable<T> callable(Runnable task, T result) { return () -> { task.run(); return result; }; }
}
