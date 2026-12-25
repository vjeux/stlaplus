package java.util.concurrent;

public class ExecutorCompletionService<V> implements CompletionService<V> {
  private final Executor e;
  private final BlockingQueue<Future<V>> q = new LinkedBlockingQueue<>();
  public ExecutorCompletionService(Executor executor) { this.e = java.util.Objects.requireNonNull(executor); }
  private Future<V> start(Callable<V> c) { FutureTask<V> t = new FutureTask<V>(c) { protected void done() { q.add(this); } }; e.execute(t); return t; }
  public Future<V> submit(Callable<V> task) { return start(task); }
  public Future<V> submit(Runnable task, V result) { return start(Executors.callable(task, result)); }
  public Future<V> take() throws InterruptedException { return q.take(); }
  public Future<V> poll() { return q.poll(); }
}
