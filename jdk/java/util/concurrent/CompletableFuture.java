package java.util.concurrent;

import java.util.*;
import java.util.function.*;

public class CompletableFuture<T> implements Future<T> {
  private boolean done, cancelled;
  private T value;
  private Throwable error;
  private List<Runnable> then = new ArrayList<>();
  public CompletableFuture() {}
  private static void async(Runnable r) { Thread t = new Thread(r, "ForkJoinPool.commonPool-worker-1"); t.setDaemon(true); t.start(); }
  public static <U> CompletableFuture<U> completedFuture(U value) { CompletableFuture<U> f = new CompletableFuture<>(); f.complete(value); return f; }
  public static <U> CompletableFuture<U> failedFuture(Throwable ex) { CompletableFuture<U> f = new CompletableFuture<>(); f.completeExceptionally(ex); return f; }
  public static <U> CompletableFuture<U> supplyAsync(Supplier<U> supplier) { return supplyAsync(supplier, r -> async(r)); }
  public static <U> CompletableFuture<U> supplyAsync(Supplier<U> supplier, Executor executor) { CompletableFuture<U> f = new CompletableFuture<>(); executor.execute(() -> { try { f.complete(supplier.get()); } catch (Throwable t) { f.completeExceptionally(new CompletionException(t)); } }); return f; }
  public static CompletableFuture<Void> runAsync(Runnable runnable) { return supplyAsync(() -> { runnable.run(); return null; }); }
  public static CompletableFuture<Void> runAsync(Runnable runnable, Executor executor) { return supplyAsync(() -> { runnable.run(); return null; }, executor); }
  public static CompletableFuture<Void> allOf(CompletableFuture<?>... cfs) { return runAsync(() -> { for (CompletableFuture<?> f : cfs) f.join(); }); }
  private boolean finish(T v, Throwable e) { List<Runnable> l; synchronized (this) { if (done) return false; done = true; value = v; error = e; l = then; then = null; notifyAll(); } for (Runnable r : l) r.run(); return true; }
  public boolean complete(T value) { return finish(value, null); }
  public boolean completeExceptionally(Throwable ex) { return finish(null, Objects.requireNonNull(ex)); }
  public boolean cancel(boolean b) { cancelled = finish(null, new CancellationException()) || cancelled; return cancelled; }
  public synchronized boolean isDone() { return done; }
  public synchronized boolean isCancelled() { return done && error instanceof CancellationException; }
  public synchronized boolean isCompletedExceptionally() { return done && error != null; }
  private T report() throws ExecutionException { if (error == null) return value; if (error instanceof CancellationException) throw (CancellationException) error; throw new ExecutionException(error instanceof CompletionException && error.getCause() != null ? error.getCause() : error); }
  public synchronized T get() throws InterruptedException, ExecutionException { while (!done) wait(); return report(); }
  public synchronized T get(long n, TimeUnit unit) throws InterruptedException, ExecutionException, TimeoutException { long end = System.nanoTime() + unit.toNanos(n); while (!done) { long left = end - System.nanoTime(); if (left <= 0) throw new TimeoutException(); wait(left / 1000000 + 1); } return report(); }
  public synchronized T join() { while (!done) try { wait(); } catch (InterruptedException e) { } if (error == null) return value; if (error instanceof CompletionException) throw (CompletionException) error; if (error instanceof CancellationException) throw (CancellationException) error; throw new CompletionException(error); }
  public synchronized T getNow(T valueIfAbsent) { return done ? join() : valueIfAbsent; }
  private void when(Runnable r) { synchronized (this) { if (!done) { then.add(r); return; } } r.run(); }
  public <U> CompletableFuture<U> handle(BiFunction<? super T, Throwable, ? extends U> f) { CompletableFuture<U> r = new CompletableFuture<>(); when(() -> { try { r.complete(f.apply(value, error)); } catch (Throwable t) { r.completeExceptionally(new CompletionException(t)); } }); return r; }
  private static Throwable wrap(Throwable e) { return e instanceof CompletionException ? e : new CompletionException(e); }
  public <U> CompletableFuture<U> thenApply(Function<? super T, ? extends U> f) { CompletableFuture<U> r = new CompletableFuture<>(); when(() -> { if (error != null) { r.completeExceptionally(wrap(error)); return; } try { r.complete(f.apply(value)); } catch (Throwable t) { r.completeExceptionally(wrap(t)); } }); return r; }
  public CompletableFuture<Void> thenAccept(Consumer<? super T> f) { return thenApply(v -> { f.accept(v); return null; }); }
  public CompletableFuture<Void> thenRun(Runnable f) { return thenApply(v -> { f.run(); return null; }); }
  public CompletableFuture<T> whenComplete(BiConsumer<? super T, ? super Throwable> f) { CompletableFuture<T> r = new CompletableFuture<>(); when(() -> { try { f.accept(value, error); } catch (Throwable t) { r.completeExceptionally(wrap(t)); return; } r.finish(value, error == null ? null : wrap(error)); }); return r; }
  public CompletableFuture<T> exceptionally(Function<Throwable, ? extends T> f) { CompletableFuture<T> r = new CompletableFuture<>(); when(() -> { try { r.complete(error == null ? value : f.apply(error)); } catch (Throwable t) { r.completeExceptionally(wrap(t)); } }); return r; }
}
