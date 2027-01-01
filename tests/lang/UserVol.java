import java.util.concurrent.atomic.*;
/** A user's class that extends one of the library's with such a number, is cloned, and has static volatile fields of its own: all of them the interpreter reads, and the program's own code too. */
public class UserVol {
  static class C extends AtomicLong implements Cloneable { volatile long a; int i; volatile long b; C(long v) { super(v); } C twin() throws Exception { C c = (C) clone(); c.a = a + 1; return c; } }
  static class D extends C { volatile double d = 1.5; D() { super(40); } }
  static volatile Object ref; static volatile int num; static volatile long big; static volatile float fl; static volatile boolean flag;
  public static void main(String[] x) throws Exception {
    for (int i = 0; i < 4; i++) { Object gap = new int[i]; D d = new D(); d.a = 1L << 40 | i; d.b = -i; C t = d.twin(); t.addAndGet(2); d.decrementAndGet(); System.out.println(d + " " + d.a + " " + d.b + " " + d.d + " | " + t + " " + t.a + " " + t.b + " " + ((D) t).d + " " + d.compareAndSet(39, 7) + " " + d.get() + " " + d.longValue() + " " + d.intValue()); }
    Thread w = new Thread(() -> { big = 1L << 33; fl = 2.5f; num = 3; ref = new int[] {1, 2, 3}; flag = true; }); w.start(); while (!flag) Thread.onSpinWait(); System.out.println(big + " " + fl + " " + num + " " + ((int[]) ref).length); w.join();
    java.io.ByteArrayOutputStream o = new java.io.ByteArrayOutputStream(); try (java.io.ObjectOutputStream s = new java.io.ObjectOutputStream(o)) { for (int i = 0; i < 3; i++) s.writeObject(new AtomicLong(1L << 50 | i)); } java.io.ObjectInputStream in = new java.io.ObjectInputStream(new java.io.ByteArrayInputStream(o.toByteArray())); for (int i = 0; i < 3; i++) { AtomicLong n = (AtomicLong) in.readObject(); System.out.println(n.incrementAndGet() + " " + n.getAndSet(5) + " " + n); }
  }
}
