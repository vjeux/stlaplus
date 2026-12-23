package java.util.concurrent;

public interface CompletionService<V> {
  Future<V> submit(Callable<V> c);
  Future<V> submit(Runnable r, V v);
  Future<V> take() throws InterruptedException;
  Future<V> poll();
}
