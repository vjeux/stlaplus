import java.util.concurrent.atomic.AtomicLong;

/**
 * Many threads that ask for one lock all the time, each for a moment.
 *
 * `java Crowded check`: 16 threads must not take more than three times as long as 4 for the same number of calls, each thread has to get the lock again and again, and no call may get lost. Then threads hand numbers over with `wait` and `notifyAll`: all have to arrive, and nobody may wait for ever. It ends with 1 if one of that isn't so. On a machine with fewer than 16 processors it proves little.
 * `java Crowded hand ROUNDS`: only the last one.
 *
 * `java Crowded KIND THREADS MILLIONS [WORK]`: how long it takes. KIND is `static` (a synchronized static method that reads), `block` (a block on an object), `count` (a method that writes), `own` (each thread has a lock of its own), `none` (the same without a lock). WORK: how many rounds of a small loop lie between two calls.
 */
public class Crowded {
  static int n = 7; static long total; static final Object ONE = new Object(); static volatile boolean on;
  static synchronized int get() { return n; }
  static int plain() { return n; }
  static synchronized void count() { total++; }

  /** Milliseconds, or -1 if a call got lost. */
  static long time(String kind, int threads, long all, int work) throws Exception {
    long each = all / threads; AtomicLong sum = new AtomicLong(); Thread[] t = new Thread[threads]; total = 0; long start = System.nanoTime();
    for (int i = 0; i < threads; i++) {
      final int id = i;
      t[i] = new Thread(() -> {
        long s = 0; int x = id + 1; Object own = new Object();
        for (long k = 0; k < each; k++) {
          for (int w = 0; w < work; w++) x = x * 1103515245 + 12345;
          switch (kind) { case "static": s += get(); break; case "block": synchronized (ONE) { s += n; } break; case "count": count(); s += 7; break; case "own": synchronized (own) { s += n; } break; default: s += plain(); }
        }
        sum.addAndGet(x == 0 && id < 0 ? 0 : s);
      });
      t[i].start();
    }
    for (Thread x : t) x.join(); long ms = (System.nanoTime() - start) / 1000000; return sum.get() == each * threads * 7 && (!kind.equals("count") || total == each * threads) ? ms : -1;
  }

  /** The fewest and the most times that one of the threads had the lock, and whether all of them together are as many as there were. */
  static long[] fair(int threads, double seconds) throws Exception {
    long[] got = new long[threads * 16]; Thread[] t = new Thread[threads]; total = 0; on = true;
    for (int i = 0; i < threads; i++) { final int at = i * 16; t[i] = new Thread(() -> { long g = 0; while (on) { count(); g++; } got[at] = g; }); t[i].start(); }
    Thread.sleep((long) (seconds * 1000)); on = false; for (Thread x : t) x.join(); long lo = Long.MAX_VALUE, hi = 0, all = 0; for (int i = 0; i < got.length; i += 16) { lo = Math.min(lo, got[i]); hi = Math.max(hi, got[i]); all += got[i]; }
    return new long[] {lo, hi, all == total ? 1 : 0};
  }

  static class Buffer {
    private final int[] a = new int[8]; private int n, in, out;
    synchronized void put(int v) throws InterruptedException { while (n == a.length) wait(); a[in] = v; in = (in + 1) % a.length; n++; notifyAll(); }
    synchronized int take() throws InterruptedException { while (n == 0) wait(); int v = a[out]; out = (out + 1) % a.length; n--; notifyAll(); return v; }
  }
  static volatile long steps;
  /** In each round four threads hand 2,000 numbers each to four others. Whether all have arrived. If nobody gets on for ten seconds, it says so and ends with 1. */
  static boolean hand(int rounds) throws Exception {
    int half = 4, each = 2000; boolean good = true;
    Thread w = new Thread(() -> { int same = 0; try { for (long was = -1; same < 10; was = steps) { Thread.sleep(1000); same = steps == was ? same + 1 : 0; } } catch (InterruptedException e) { return; } System.out.println("WRONG: they all stand still after " + steps + " numbers"); System.out.flush(); Runtime.getRuntime().halt(1); });
    w.setDaemon(true); w.start();
    for (int r = 0; r < rounds; r++) {
      Buffer b = new Buffer(); AtomicLong sum = new AtomicLong(); Thread[] t = new Thread[2 * half];
      for (int i = 0; i < 2 * half; i++) { boolean gives = i < half; t[i] = new Thread(() -> { try { long s = 0; for (int k = 0; k < each; k++) if (gives) b.put(k); else { s += b.take(); steps++; } sum.addAndGet(s); } catch (InterruptedException e) { } }); t[i].start(); }
      for (Thread x : t) x.join(); good &= sum.get() == (long) half * each * (each - 1) / 2;
    }
    w.interrupt(); System.out.println(rounds + " rounds in which 4 threads hand numbers to 4 others: " + (good ? "all have arrived" : "WRONG, some are lost")); return good;
  }

  public static void main(String[] a) throws Exception {
    if (a[0].equals("hand")) { System.exit(hand(Integer.parseInt(a[1])) ? 0 : 1); }
    if (!a[0].equals("check")) { int k = Integer.parseInt(a[1]); long ms = time(a[0], k, (long) (Double.parseDouble(a[2]) * 1e6), a.length > 3 ? Integer.parseInt(a[3]) : 20); System.out.println(a[0] + " " + k + " threads: " + (ms < 0 ? "WRONG, a call got lost" : ms + " ms")); System.exit(ms < 0 ? 1 : 0); }
    boolean good = true;
    for (String k : new String[] {"static", "block", "count"}) { long[] few = new long[5], many = new long[5]; for (int i = 0; i < 5; i++) { few[i] = time(k, 4, 2000000, 0); many[i] = time(k, 16, 2000000, 0); } java.util.Arrays.sort(few); java.util.Arrays.sort(many); boolean ok = few[0] >= 0 && many[0] >= 0 && many[2] <= 3 * few[2]; good &= ok; System.out.println(k + ": 4 threads " + few[2] + " ms, 16 threads " + many[2] + " ms" + (few[0] < 0 || many[0] < 0 ? ", A CALL GOT LOST" : ok ? "" : ", TOO LONG")); }
    for (int k : new int[] {4, 16, 64}) { long[] f = fair(k, 1); boolean ok = f[2] == 1 && f[0] >= 100; good &= ok; System.out.println(k + " threads for a second: each had the lock " + f[0] + " to " + f[1] + " times" + (f[2] == 0 ? ", A CALL GOT LOST" : ok ? "" : ", TOO FEW")); }
    good &= hand(200);
    System.out.println(good ? "all right" : "WRONG"); System.exit(good ? 0 : 1);
  }
}
