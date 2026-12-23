package java.util.concurrent;

import java.util.*;

public interface ExecutorService extends Executor, AutoCloseable {
  void shutdown();
  List<Runnable> shutdownNow();
  boolean isShutdown();
  boolean isTerminated();
  boolean awaitTermination(long n, TimeUnit u) throws InterruptedException;
  <T> Future<T> submit(Callable<T> c);
  <T> Future<T> submit(Runnable r, T v);
  Future<?> submit(Runnable r);
  <T> List<Future<T>> invokeAll(Collection<? extends Callable<T>> c) throws InterruptedException;
  default void close() { shutdown(); try { awaitTermination(1, TimeUnit.DAYS); } catch (InterruptedException e) { shutdownNow(); Thread.currentThread().interrupt(); } }
}
