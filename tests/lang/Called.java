import java.io.*;
import java.lang.invoke.*;
import java.lang.reflect.*;
import java.net.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import java.util.function.*;

/**
 * Many threads in one class of the user's.
 *
 * `java Called first ROUNDS THREADS`: each round loads the class once more with a loader of its own, and all threads use it for the first time at the same moment: methods by reflection and through handles, lambdas that keep nothing and some that keep a number,
 * references to methods, interfaces with a default method, constants, static initializers. All have to get the same answers, a lambda that keeps nothing has to be one object for all, and an initializer runs once. It prints the same with Java and with the port.
 *
 * `java Called speed KIND THREADS MILLIONS`: how long calls take, in Java code that needs no lock. KIND: `handle` (a method through a MethodHandle, as TLC calls an operator written in Java), `reflect`, `lambda` (one that keeps nothing), `captured` (one that keeps a number), `reference` (to a static method), `virtual` (one of an interface), `plain` (a static method).
 */
public class Called {
  interface Shape { int sides(); default String text() { return getClass().getSimpleName() + " " + sides(); } }
  static class Square implements Shape { public int sides() { return 4; } }
  static class Triangle implements Shape { public int sides() { return 3; } @Override public String text() { return "tri" + Shape.super.text(); } }
  static class Once { static final AtomicInteger RUNS = new AtomicInteger(); static final long AT; static { RUNS.incrementAndGet(); long x = 7; for (int i = 0; i < 1000; i++) x = x * 31 + i; AT = x; } }

  /** What one thread does with a class that nobody has used before. */
  public static class Work implements Callable<Object[]> {
    static final AtomicInteger CALLS = new AtomicInteger();
    public static Integer one(Integer x) { return x + 1; }
    public static String two(String a, String b) { return a + "-" + b; }
    public long field = 5;
    public Object[] call() throws Exception {
      List<Object> l = new ArrayList<>();
      try {
        for (Method m : new TreeMap<String, Method>() {{ for (Method k : Work.class.getDeclaredMethods()) if (k.getName().equals("one") || k.getName().equals("two")) put(k.getName(), k); }}.values()) l.add(m.getName() + "=" + (m.getName().equals("one") ? m.invoke(null, 41) : m.invoke(null, "a", "b")));
        MethodHandle h = MethodHandles.publicLookup().unreflect(Work.class.getMethod("one", Integer.class)); Object o = h.invoke((Integer) 6); l.add(o);
        Field f = Work.class.getField("field"); l.add(f.get(this)); f.set(this, 9L); l.add(field);
        int n = l.size(); IntSupplier keeps = () -> n * 2; l.add(keeps.getAsInt()); Function<String, Integer> length = String::length; l.add(length.apply("seven77")); BinaryOperator<String> join = Work::two; l.add(join.apply("x", "y"));
        for (Shape s : new Shape[] {new Square(), new Triangle(), new Shape() { public int sides() { return 1; } @Override public String text() { return "one"; } }}) l.add(s.text());
        l.add(Once.AT); l.add(Once.RUNS.get()); l.add("constant" + 3.5 + 7L + 'c'); CALLS.incrementAndGet();
      } catch (Throwable t) { StringWriter w = new StringWriter(); t.printStackTrace(new PrintWriter(w)); l.add(w.toString()); }
      Supplier<String> same = () -> "same"; // one object for all threads
      return new Object[] {l.toString(), same, Work.class};
    }
  }

  public static void main(String[] a) throws Exception { if (a[0].equals("first")) first(Integer.parseInt(a[1]), Integer.parseInt(a[2])); else speed(a[1], Integer.parseInt(a[2]), Double.parseDouble(a[3])); }

  static void first(int rounds, int threads) throws Exception {
    URL[] path = {new File(System.getProperty("java.class.path")).toURI().toURL()}; Map<String, Integer> seen = new TreeMap<>(); int others = 0, classes = 0, runs = 0;
    ExecutorService pool = Executors.newFixedThreadPool(threads);
    for (int r = 0; r < rounds; r++) {
      try (URLClassLoader l = new URLClassLoader(path, null)) {
        Class<?> c = Class.forName("Called$Work", true, l); CyclicBarrier all = new CyclicBarrier(threads); List<Future<Object[]>> f = new ArrayList<>();
        for (int i = 0; i < threads; i++) { Callable<?> w = (Callable<?>) c.getDeclaredConstructor().newInstance(); f.add(pool.submit(() -> { all.await(); return (Object[]) w.call(); })); }
        Object same = null; for (Future<Object[]> x : f) { Object[] o = x.get(); seen.merge((String) o[0], 1, Integer::sum); if (same == null) same = o[1]; else if (same != o[1]) others++; if (o[2] != c) classes++; }
        Field calls = c.getDeclaredField("CALLS"); calls.setAccessible(true); runs += ((Number) calls.get(null)).intValue();
      }
    }
    pool.shutdown();
    for (Map.Entry<String, Integer> e : seen.entrySet()) System.out.println(e.getValue() + " times: " + e.getKey());
    System.out.println(others + " lambdas that should have been the same object, " + classes + " wrong classes, " + runs + " of " + rounds * threads + " came to the end"); System.exit(seen.size() == 1 && others + classes == 0 && runs == rounds * threads ? 0 : 1);
  }

  public static Integer one(Integer x) { return x + 1; }
  static int more(int x) { return x + 1; }
  static int ask(IntSupplier s) { return s.getAsInt(); }
  static int apply(IntUnaryOperator f, int x) { return f.applyAsInt(x); }
  static void speed(String kind, int threads, double millions) throws Exception {
    long each = (long) (millions * 1e6) / threads; AtomicLong sum = new AtomicLong(); Method m = Called.class.getMethod("one", Integer.class); MethodHandle h = MethodHandles.publicLookup().unreflect(m); Thread[] t = new Thread[threads]; Shape[] shapes = {new Square(), new Triangle()}; long start = System.nanoTime();
    for (int i = 0; i < threads; i++) {
      t[i] = new Thread(() -> {
        long s = 0;
        try { for (long k = 0; k < each; k++) { int j = (int) (k & 7); switch (kind) { case "handle": s += (Integer) h.invoke((Integer) 6); break; case "reflect": s += (Integer) m.invoke(null, 6); break; case "lambda": s += ask(() -> 7); break; case "captured": s += ask(() -> j) - j + 7; break; case "reference": s += apply(Called::more, 6); break; case "virtual": s += shapes[j & 1].sides() + 3 + (j & 1); break; default: s += more(6); } } } catch (Throwable e) { s = -1; }
        sum.addAndGet(s);
      });
      t[i].start();
    }
    for (Thread x : t) x.join(); boolean right = sum.get() == each * threads * 7; System.out.println(kind + " " + threads + " threads: " + (System.nanoTime() - start) / 1000000 + " ms" + (right ? "" : "  WRONG " + sum.get())); System.exit(right ? 0 : 1);
  }
}
