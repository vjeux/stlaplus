import java.util.concurrent.atomic.*;

/** Many threads count together; no count gets lost, and no reader sees half of a number. */
public class Adders {
  public static void main(String[] a) throws Exception {
    LongAdder n = new LongAdder();
    AtomicLong m = new AtomicLong();
    Thread[] ts = new Thread[12];
    for (int round = 0; round < 3; round++) {
      for (int i = 0; i < ts.length; i++) {
        int k = i;
        ts[i] = new Thread(() -> { for (int j = 0; j < 200000; j++) { n.add(k % 2 == 0 ? 0x7fffffffL : 3); if (j % 16 == 0) m.incrementAndGet(); } });
        ts[i].start();
      }
      long last = 0;
      for (int j = 0; j < 20000; j++) { long s = n.sum(); if (s < last) { System.out.println("went back from " + last + " to " + s); break; } last = s; }
      for (Thread t : ts) t.join();
      System.out.println(n + " " + n.intValue() + " " + n.doubleValue() + " " + m);
    }
    System.out.println(n.sumThenReset() + " " + n.sum());
    n.decrement(); n.increment(); n.add(-5);
    System.out.println(n);
    n.reset();
    System.out.println(n);
  }
}
