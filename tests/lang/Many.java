import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

/**
 * Threads that begin and end all the time, and many at once: `java Many 1500` prints the same with Java and with the port. A thread of the system takes the next one of the program when one has ended, so what was meant for the one before must not get to it: an interrupt, a notification, or that somebody has woken it.
 *
 * `Many refused` starts threads until the system gives no more, and goes on afterwards. Run it with a low limit, on Linux `unshare -U --map-current-user prlimit --nproc=200:200 ./stla -cp CLASSES Many refused`. It says how many there were, and ends with 1 if the limit never came or something is wrong after it.
 */
public class Many {
  static final AtomicLong sum = new AtomicLong(), wrong = new AtomicLong();
  static void join(Thread t) { try { t.join(); } catch (InterruptedException e) { wrong.incrementAndGet(); } }

  public static void main(String[] a) throws Exception {
    if (a[0].equals("refused")) { refused(); return; }
    // One after the other, and some at the same moment. Every third one is interrupted, and every seventh ends with its own interrupt: no other one may find one.
    for (int k = 0; k < 20000; k++) {
      int n = k; Thread t = new Thread(() -> { if (Thread.interrupted() && n % 3 != 0) wrong.incrementAndGet(); sum.addAndGet(n); if (n % 7 == 0) Thread.currentThread().interrupt(); });
      t.start(); if (n % 3 == 0) t.interrupt(); if (n % 5 == 0) join(t); else if (n % 11 == 0) Thread.sleep(0, 1000);
    }
    while (sum.get() < 20000L * 19999 / 2) Thread.sleep(1); System.out.println("one by one " + sum.get()); sum.set(0);
    Thread[] s = new Thread[8]; for (int i = 0; i < 8; i++) { s[i] = new Thread(() -> { for (int k = 0; k < 1500; k++) { Thread t = new Thread(() -> sum.incrementAndGet()); t.start(); if (k % 4 == 0) join(t); } }); s[i].start(); }
    for (Thread t : s) join(t); while (sum.get() < 12000) Thread.sleep(1); System.out.println("from eight threads " + sum.get());
    // Many at once, all waiting for the same moment.
    int n = Integer.parseInt(a[0]); CountDownLatch go = new CountDownLatch(1), up = new CountDownLatch(n), down = new CountDownLatch(n);
    for (int i = 0; i < n; i++) { Thread t = new Thread(() -> { up.countDown(); try { go.await(); } catch (InterruptedException e) { wrong.incrementAndGet(); } down.countDown(); }); t.setDaemon(i % 2 == 0); t.start(); }
    up.await(); System.out.println("all " + n + " are there"); go.countDown(); down.await(); System.out.println("and gone");
    // A third of them sleep until somebody interrupts them, a third wait until somebody calls them, and a third for 20 ms.
    Object lock = new Object(); int[] got = new int[4]; List<Thread> l = new ArrayList<>();
    for (int i = 0; i < 300; i++) { int k = i % 3; Thread t = new Thread(() -> { int r = k; try { if (k == 0) Thread.sleep(100000); else synchronized (lock) { if (k == 1) lock.wait(); else lock.wait(20); } } catch (InterruptedException e) { r = 3; } synchronized (got) { got[r]++; } }); t.start(); l.add(t); }
    Thread.sleep(200); for (int i = 0; i < 300; i += 3) l.get(i).interrupt(); boolean more = true; while (more) { synchronized (lock) { lock.notifyAll(); } more = false; for (Thread t : l) more |= t.isAlive(); Thread.sleep(1); }
    System.out.println("slept, called, over, interrupted " + Arrays.toString(got));
    // Collections while threads come and go.
    Thread[] w = new Thread[6]; long[] r = new long[6];
    for (int i = 0; i < 6; i++) { int k = i; w[i] = new Thread(() -> { for (int j = 0; j < 400; j++) { long[][] x = new long[60][]; for (int q = 0; q < 60; q++) { x[q] = new long[500]; x[q][q] = q; } for (int q = 0; q < 60; q++) r[k] += x[q][q]; if (j % 40 == 0) { Thread t = new Thread(() -> System.gc()); t.start(); join(t); } } }); w[i].start(); }
    for (Thread t : w) join(t); System.out.println("sums " + Arrays.toString(r)); System.out.println("wrong " + wrong);
    // Daemons that never end don't keep the program, and the last of the others does.
    Thread d = new Thread(() -> { while (true) try { Thread.sleep(1000); } catch (InterruptedException e) { } }); d.setDaemon(true); d.start();
    new Thread(() -> { try { Thread.sleep(50); } catch (InterruptedException e) { } System.out.println("the last one"); }).start();
  }

  static void refused() throws Exception {
    List<Thread> l = new ArrayList<>(); boolean[] go = new boolean[1]; Set<String> texts = new TreeSet<>(); AtomicInteger ran = new AtomicInteger(); int no = 0, odd = 0;
    for (int i = 0; i < 1900 && no < 5; i++) {
      Thread t = new Thread(() -> { ran.incrementAndGet(); synchronized (go) { while (!go[0]) try { go.wait(); } catch (InterruptedException e) { } } });
      try { t.start(); l.add(t); } catch (OutOfMemoryError e) { no++; texts.add(e.getMessage()); if (t.isAlive()) odd++; }
    }
    synchronized (go) { go[0] = true; go.notifyAll(); } for (Thread t : l) t.join(); int all = ran.get(), after = 0;
    for (int i = 0; i < 50; i++) { int[] x = new int[1]; Thread t = new Thread(() -> x[0] = 1); t.start(); t.join(); after += x[0]; }
    System.out.println(l.size() + " threads, " + all + " of them ran; refused " + no + " times: " + texts + "; then 50 more, " + after + " ran"); System.exit(no > 0 && odd == 0 && all == l.size() && after == 50 ? 0 : 1);
  }
}
