package java.util.concurrent;

public interface Future<V> {
  boolean cancel(boolean interrupt);
  boolean isCancelled();
  boolean isDone();
  V get() throws InterruptedException, ExecutionException;
  V get(long n, TimeUnit u) throws InterruptedException, ExecutionException, TimeoutException;
}
