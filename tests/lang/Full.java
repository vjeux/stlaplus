import java.io.*;
import java.util.*;
import java.util.concurrent.*;

/**
 * What happens at the end when the memory is full, or when a handler for exceptions fails itself. Java is the measure.
 *
 * `java Full handler` prints what Java says if there is an exception while somebody says something about an exception that nobody catches. Compare the output and the error output with Java's.
 * `java Full test JAVA PROGRAM...` starts `Full run HOW FILE` with JAVA and some sizes of memory, and with `PROGRAM...` and 45 sizes, where PROGRAM is `./stla -cp CLASSES`. Each run fills the memory, has another thread that waits for ever, something to do at the end and a file to delete, and
 * then ends by the exception or by `System.exit`, or somebody sends it a signal. The exit code has to be Java's, and the file has to be gone if it is gone there. One thing is better here on purpose: Java needs memory for one more thread to end by a signal, says that it "may need to be forcibly terminated",
 * and stays. The program ends with 143.
 */
public class Full {
  static final List<Object> all = new ArrayList<>(1 << 16);
  static final Object lock = new Object();

  public static void main(String[] a) throws Exception {
    if (a[0].equals("handler")) handler(); else if (a[0].equals("run")) run(a[1], new File(a[2])); else test(a[1], Arrays.asList(a).subList(2, a.length));
  }
  static void handler() throws Exception {
    for (String n : new String[] {"h\u00e4lper", "\ud835\udc00x", "\ud800alone", "a\u0000b", "\u20ac\u00ff", "x".repeat(300), "y".repeat(3000)}) {
      Thread t = new Thread(() -> { throw new IllegalStateException("one"); }, n);
      t.setUncaughtExceptionHandler((x, e) -> { throw new IllegalArgumentException("two"); });
      t.start();
      t.join();
      System.out.println("alive " + t.isAlive());
    }
    Thread.currentThread().setUncaughtExceptionHandler((x, e) -> { throw new NoSuchElementException("three"); });
    Runtime.getRuntime().addShutdownHook(new Thread(() -> System.out.println("at the end")));
    throw new RuntimeException("four");
  }
  /**
   * Once the memory is full, nothing here may need any: else the run ends before it does what it is for, also with Java. Only before `System.exit` 512 KB are free again: this class is one of a user, so the program runs its bytecode, and there a call takes memory for its
   * arguments, which Java does not need. Without them Java ends with 7 as well, but the program with 1.
   */
  static byte[] room = new byte[1 << 19];
  static void run(String how, File f) throws Exception {
    boolean fails = how.equals("throw"), exits = how.equals("exit");
    f.createNewFile();
    f.deleteOnExit();
    Runtime.getRuntime().addShutdownHook(new Thread(() -> { }));
    Thread d = new Thread(() -> { synchronized (lock) { while (true) try { lock.wait(); } catch (InterruptedException | OutOfMemoryError e) { } } });
    d.setDaemon(true);
    d.start();
    System.out.println("begins");
    OutOfMemoryError last = null;
    for (int n = 1 << 18; n > 0; ) try { all.add(new byte[n]); } catch (OutOfMemoryError e) { last = e; n /= 2; }
    if (fails) throw last;
    if (exits) { room = null; System.exit(7); }
    synchronized (lock) { while (true) try { lock.wait(); } catch (OutOfMemoryError e) { } }
  }
  /** The exit code, or that it does not end, and whether the file is left. Then a space and what was said. */
  static String end(List<String> program, String how, int k) throws Exception {
    File f = File.createTempFile("full", ".txt"), o = File.createTempFile("full", ".out");
    f.delete();
    List<String> c = new ArrayList<>(program);
    c.addAll(List.of("-Xmx" + k + "k", "Full", "run", how, f.getPath()));
    Process p = new ProcessBuilder(c).redirectErrorStream(true).redirectOutput(o).start();
    if (how.equals("signal")) {
      for (int i = 0; i < 200 && o.length() == 0 && p.isAlive(); i++) Thread.sleep(50);
      Thread.sleep(1000);
      if (p.isAlive()) p.destroy(); else return "ended-before-the-signal " + p.exitValue();
    }
    boolean ends = p.waitFor(10, TimeUnit.SECONDS);
    if (!ends) p.destroyForcibly().waitFor();
    String s; try (InputStream in = new FileInputStream(o)) { s = new String(in.readAllBytes(), "ISO-8859-1").strip().replace('\n', '|'); }
    String r = (ends ? "" + p.exitValue() : "does-not-end") + (f.exists() ? ",file-left" : ",file-gone") + (how.equals("throw") && !s.contains("OutOfMemoryError") ? ",no-reason" : "");
    f.delete();
    o.delete();
    return r + " " + s;
  }
  static void test(String java, List<String> program) throws Exception {
    List<String> j = List.of(java, "-XX:+UseSerialGC", "-cp", System.getProperty("java.class.path"));
    int bad = 0, runs = 0;
    for (String how : new String[] {"throw", "exit", "signal"}) {
      Set<String> want = new TreeSet<>();
      for (int k : new int[] {6144, 7168, 8192, 10240, 16384}) want.add(end(j, how, k).split(" ")[0]);
      System.out.println("Java, " + how + ": " + want);
      if (how.equals("signal") && want.equals(Set.of("does-not-end,file-left"))) want = Set.of("143,file-gone");
      ExecutorService x = Executors.newFixedThreadPool(8);
      Map<Integer, Future<String>> f = new TreeMap<>();
      for (int k = 2304; k <= 5120; k += 64) { int n = k; f.put(k, x.submit(() -> end(program, how, n))); }
      for (var e : f.entrySet()) { String s = e.getValue().get(); runs++; if (want.size() != 1 || !want.contains(s.split(" ")[0])) { bad++; System.out.println(how + " with " + e.getKey() + " kB: " + s); } }
      x.shutdown();
    }
    System.out.println(runs + " runs, " + bad + " others than with Java");
    System.exit(bad == 0 && runs > 0 ? 0 : 1);
  }
}
