package java.util.concurrent;

public class ExecutorCompletionService<V> implements CompletionService<V> {
  private final Executor e;
  private final BlockingQueue<Future<V>> q = new LinkedBlockingQueue<>();
  public ExecutorCompletionService(Executor e) { this.e = java.util.Objects.requireNonNull(e); }
  private Future<V> start(Callable<V> c) { FutureTask<V> t = new FutureTask<V>(c) { protected void done() { q.add(this); } }; e.execute(t); return t; }
  public Future<V> submit(Callable<V> c) { return start(c); }
  public Future<V> submit(Runnable r, V v) { return start(Executors.callable(r, v)); }
  public Future<V> take() throws InterruptedException { return q.take(); }
  public Future<V> poll() { return q.poll(); }
}
