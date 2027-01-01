import java.util.*;
import java.util.concurrent.atomic.*;

/**
 * Numbers with 64 bits that many threads use without a lock: nobody may see half of one, and no addition may get lost. `java Torn [SECONDS]` prints the same with Java and with the port.
 *
 * Each kind of place gets values whose two halves belong together, from several threads, and others read them all the time: a field of an object at an even and at an odd word, a static one, doubles, elements of arrays, an `AtomicLong` and a class that extends it, a field by reflection.
 */
public class Torn {
  static volatile long fixed; static int one; static volatile long second; static volatile double number;
  static class Even { volatile long v; volatile double d; } static class Odd { int i; volatile long v; volatile double d; } static class Under extends Odd { volatile long w; int k; volatile long x; }
  static class Mine extends AtomicLong { int k; volatile long more; Mine(long v) { super(v); } }
  static volatile boolean on; static final AtomicInteger bad = new AtomicInteger();
  /** Both halves are the same, and as a double it's never a NaN, whose bits could change. */
  static long make(int x) { long h = (x * 0x9E3779B9 >>> 2) & 0x3fffffffL; return h << 32 | h; }
  static boolean whole(long v) { return (v >>> 32) == (v & 0xffffffffL); }
  interface Place { void set(long v); long get(); }

  static void torn(String name, double seconds, Place... places) throws Exception {
    on = true; bad.set(0); AtomicLong reads = new AtomicLong(), changes = new AtomicLong(); List<Thread> l = new ArrayList<>(); for (Place p : places) p.set(make(1));
    for (int t = 0; t < 3; t++) { int id = t; Thread w = new Thread(() -> { int x = id * 1000003; while (on) for (Place p : places) p.set(make(x++)); }); l.add(w); }
    for (int t = 0; t < 3; t++) { Thread r = new Thread(() -> { long n = 0, c = 0, last = 0; while (on) for (Place p : places) { long v = p.get(); n++; if (v != last) c++; last = v; if (!whole(v)) bad.incrementAndGet(); } reads.addAndGet(n); changes.addAndGet(c); }); l.add(r); }
    for (Thread t : l) t.start(); Thread.sleep((long) (seconds * 1000)); on = false; for (Thread t : l) t.join();
    System.out.println(name + ": " + (bad.get() == 0 ? "never half of a number" : "HALVES") + (reads.get() > 1000 && changes.get() > 100 ? "" : ", but hardly a read: " + reads + " " + changes));
  }
  static void sums(String name, AtomicLong a, int threads, int each) throws Exception {
    a.set(0); Thread[] t = new Thread[threads]; for (int i = 0; i < threads; i++) { int id = i; t[i] = new Thread(() -> { for (int k = 0; k < each; k++) switch ((k + id) % 4) { case 0: a.getAndAdd(0x100000001L); break; case 1: a.addAndGet(0x100000001L); break; case 2: { long v; do v = a.get(); while (!a.compareAndSet(v, v + 0x100000001L)); break; } default: a.updateAndGet(x -> x + 0x100000001L); } }); t[i].start(); }
    for (Thread x : t) x.join(); long want = 0x100000001L * threads * each; System.out.println(name + ": " + (a.get() == want ? "no addition lost" : "LOST " + (want - a.get())) + ", " + a.getAndSet(-1) + " " + a.getAndIncrement() + " " + a.decrementAndGet() + " " + a.compareAndSet(5, 6) + " " + a.compareAndSet(-1, 1L << 40) + " " + a.get());
  }

  public static void main(String[] a) throws Exception {
    double s = a.length > 0 ? Double.parseDouble(a[0]) : .3; Place[] even = new Place[40], odd = new Place[40], deep = new Place[40], twice = new Place[40], atoms = new Place[40], mine = new Place[40], byName = new Place[8]; Object[] gap = new Object[200];
    for (int i = 0; i < 40; i++) {
      Even e = new Even(); gap[i] = new int[i % 3]; Odd o = new Odd(); gap[40 + i] = new Object(); Under u = new Under(); AtomicLong n = new AtomicLong(i); gap[80 + i] = new int[i % 2]; Mine m = new Mine(i);
      even[i] = new Place() { public void set(long v) { e.v = v; } public long get() { return e.v; } }; odd[i] = new Place() { public void set(long v) { o.v = v; } public long get() { return o.v; } };
      deep[i] = new Place() { public void set(long v) { u.w = v; u.x = v; } public long get() { long x = u.x; return whole(x) ? u.w : x; } }; twice[i] = new Place() { public void set(long v) { e.d = Double.longBitsToDouble(v); o.d = Double.longBitsToDouble(v); } public long get() { long x = Double.doubleToRawLongBits(e.d), y = Double.doubleToRawLongBits(o.d); return whole(x) ? y : x; } };
      atoms[i] = new Place() { public void set(long v) { if ((v & 1) == 0) n.set(v); else n.getAndSet(v); } public long get() { return n.get(); } }; mine[i] = new Place() { public void set(long v) { m.set(v); m.more = v; } public long get() { long x = m.more; return whole(x) ? m.get() : x; } };
    }
    java.lang.reflect.Field f = Odd.class.getDeclaredField("v"); for (int i = 0; i < 8; i++) { Odd o = new Odd(); gap[160 + i] = new int[i % 3]; byName[i] = new Place() { public void set(long v) { try { if ((v & 1) == 0) f.setLong(o, v); else o.v = v; } catch (ReflectiveOperationException e) { throw new AssertionError(e); } } public long get() { try { return f.getLong(o); } catch (ReflectiveOperationException e) { throw new AssertionError(e); } } }; }
    torn("fields", s, even); torn("fields behind an int", s, odd); torn("fields of a subclass", s, deep); torn("doubles", s, twice); torn("AtomicLong", s, atoms); torn("a class that extends it", s, mine); torn("fields by reflection", s, byName);
    torn("static", s, new Place() { public void set(long v) { fixed = v; } public long get() { return fixed; } }, new Place() { public void set(long v) { second = v; } public long get() { return second; } }, new Place() { public void set(long v) { number = Double.longBitsToDouble(v); } public long get() { return Double.doubleToRawLongBits(number); } });
    AtomicLongArray l = new AtomicLongArray(5); Place[] cells = new Place[5]; for (int i = 0; i < 5; i++) { int k = i; cells[i] = new Place() { public void set(long v) { if ((v & 1) == 0) l.set(k, v); else { long o; do o = l.get(k); while (!l.compareAndSet(k, o, v)); } } public long get() { return l.get(k); } }; } torn("AtomicLongArray", s, cells);
    for (int i = 0; i < 4; i++) { gap[i] = new int[i]; sums("AtomicLong " + i, new AtomicLong(), 8, 50000); gap[i] = new int[i]; sums("Mine " + i, new Mine(3), 8, 50000); }
  }
}
