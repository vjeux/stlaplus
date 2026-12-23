import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

/** Threads, monitors and collections. The output does not depend on timing. */
public class Threads {
  static int shared;
  static volatile boolean flag;
  static final Object LOCK = new Object();
  static class Buffer {
    private final int[] a = new int[8];
    private int n, in, out;
    synchronized void put(int v) throws InterruptedException { while (n == a.length) wait(); a[in] = v; in = (in + 1) % a.length; n++; notifyAll(); }
    synchronized int take() throws InterruptedException { while (n == 0) wait(); int v = a[out]; out = (out + 1) % a.length; n--; notifyAll(); return v; }
  }
  static synchronized int deep(int n) { return n == 0 ? 0 : 1 + deep(n - 1); }
  static class Node { Node left, right; int v; Node(int d) { v = d; if (d > 0) { left = new Node(d - 1); right = new Node(d - 1); } } int sum() { return v + (left == null ? 0 : left.sum() + right.sum()); } }

  public static void main(String[] args) throws Exception {
    Thread[] t = new Thread[8];
    for (int i = 0; i < t.length; i++) { t[i] = new Thread(() -> { for (int k = 0; k < 20000; k++) synchronized (LOCK) { shared++; } }, "adder-" + i); t[i].start(); }
    for (Thread x : t) x.join();
    System.out.println("shared " + shared + " " + t[3].getName() + " " + t[3].isAlive() + " " + t[3].getState());

    Buffer b = new Buffer();
    long[] sums = new long[4];
    Thread[] c = new Thread[8];
    for (int i = 0; i < 4; i++) {
      int id = i;
      c[i] = new Thread(() -> { try { for (int k = 0; k < 5000; k++) b.put(k); } catch (InterruptedException e) { throw new Error(e); } });
      c[4 + i] = new Thread(() -> { try { for (int k = 0; k < 5000; k++) sums[id] += b.take(); } catch (InterruptedException e) { throw new Error(e); } });
    }
    for (Thread x : c) x.start();
    for (Thread x : c) x.join();
    System.out.println("sum " + (sums[0] + sums[1] + sums[2] + sums[3]) + " deep " + deep(100));

    Thread sleeper = new Thread(() -> { try { Thread.sleep(100000); System.out.println("woke?"); } catch (InterruptedException e) { System.out.println("interrupted " + e.getMessage() + " " + Thread.currentThread().isInterrupted()); } });
    sleeper.start(); Thread.sleep(20); sleeper.interrupt(); sleeper.join();
    Thread waiter = new Thread(() -> { synchronized (LOCK) { try { LOCK.wait(); } catch (InterruptedException e) { System.out.println("wait interrupted " + e.getMessage()); } } });
    waiter.start(); Thread.sleep(20); waiter.interrupt(); waiter.join();
    try { LOCK.notify(); } catch (IllegalMonitorStateException e) { System.out.println(e.getMessage()); }
    long t0 = System.nanoTime();
    synchronized (LOCK) { LOCK.wait(30); }
    long ms = (System.nanoTime() - t0) / 1000000;
    System.out.println("timed " + (ms >= 29 && ms < 2000));

    Thread spin = new Thread(() -> { while (!flag) { } System.out.println("saw the flag"); });
    spin.start(); Thread.sleep(10); flag = true; spin.join();

    AtomicLong sum = new AtomicLong(); AtomicInteger n = new AtomicInteger();
    ExecutorService x = Executors.newFixedThreadPool(5);
    List<Future<Integer>> fs = new ArrayList<>();
    for (int i = 0; i < 100; i++) { int k = i; fs.add(x.submit(() -> { sum.addAndGet(k); n.incrementAndGet(); return k * k; })); }
    long sq = 0; for (Future<Integer> f : fs) sq += f.get();
    x.shutdown(); System.out.println(x.awaitTermination(5, TimeUnit.SECONDS) + " " + sum + " " + n + " " + sq);
    CountDownLatch latch = new CountDownLatch(3); CyclicBarrier bar = new CyclicBarrier(3, () -> System.out.println("barrier"));
    for (int i = 0; i < 3; i++) new Thread(() -> { try { bar.await(); latch.countDown(); } catch (Exception e) { e.printStackTrace(); } }).start();
    latch.await(); System.out.println("latch " + latch.getCount());

    // More garbage than the heap holds, with a tree that stays, in several threads.
    Node keep = new Node(16);
    long[] r = new long[6];
    Thread[] g = new Thread[6];
    for (int i = 0; i < g.length; i++) { int id = i; g[i] = new Thread(() -> { Map<Integer, String> m = new HashMap<>(); for (int k = 0; k < 60; k++) { Node d = new Node(14); r[id] += d.sum(); m.put(k, "v" + k); String[] a = new String[5000 + k]; a[k] = m.get(k / 2); r[id] += a[k].length(); } r[id] += m.size(); }); g[i].start(); }
    for (Thread y : g) y.join();
    System.out.println(keep.sum() + " " + Arrays.toString(r));
    Thread d = new Thread(() -> { throw new IllegalStateException("in a thread"); }, "thrower");
    d.setUncaughtExceptionHandler((th, e) -> System.out.println(th.getName() + ": " + e)); d.start(); d.join();
    ThreadLocal<Integer> l = ThreadLocal.withInitial(() -> 7); l.set(8);
    Thread q = new Thread(() -> System.out.println("local " + l.get())); q.start(); q.join(); System.out.println(l.get());
    Runtime.getRuntime().addShutdownHook(new Thread(() -> System.out.println("hook")));
    new Thread(() -> { try { Thread.sleep(50); } catch (InterruptedException e) { } System.out.println("last one"); }).start();
    System.out.println("main ends");
  }
}
