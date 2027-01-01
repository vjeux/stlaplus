import java.util.*;
/**
 * `Memory.soft` from Java: a table of answers for each thread, which loses its elements whenever the collector goes through everything. Each answer that is there is right, whoever has collected; and with a table that alone would fill
 * the heap the program ends well.
 *
 *   Softly THREADS SECONDS
 */
public class Softly {
  static final class Answer { final int of; final String[] is; Answer(int of) { this.of = of; is = new String[1 + of % 9]; for (int i = 0; i < is.length; i++) is[i] = of + "/" + i; } boolean right() { for (int i = 0; i < is.length; i++) if (!is[i].equals(of + "/" + i)) return false; return true; } }
  static volatile long found, made, gone, ended; static volatile boolean bad;
  static synchronized void sum(long f, long m, long g) { found += f; made += m; gone += g; ended++; }
  public static void main(String[] a) throws Exception {
    int threads = Integer.parseInt(a[0]); long end = System.nanoTime() + Long.parseLong(a[1]) * 1000000000L; List<Thread> l = new ArrayList<>();
    for (int t = 0; t < threads; t++) { int me = t; Thread x = new Thread(() -> {
      Object[] table = new Object[2048]; if (!stla.Memory.soft(table) || !stla.Memory.soft(table)) bad = true; Random r = new Random(me); long f = 0, m = 0, g = 0; boolean[] had = new boolean[table.length]; List<Object> junk = new ArrayList<>();
      while (System.nanoTime() < end) for (int i = 0; i < 1000; i++) {
        int k = r.nextInt(200000), at = k % table.length; Answer v = (Answer) table[at];
        if (v == null && had[at]) { g++; had[at] = false; }
        if (v != null && v.of == k) { f++; if (!v.right()) bad = true; } else { v = new Answer(k); table[at] = v; had[at] = true; m++; if (!v.right()) bad = true; }
        junk.add(new int[r.nextInt(300)]); if (junk.size() > 3000) junk.clear();
      }
      // A table with more than the heap has room for.
      Object[] all = new Object[1000]; stla.Memory.soft(all); for (int i = 0; i < 20000; i++) { long[] big = new long[20000]; big[7] = i; all[i % all.length] = big; long[] b = (long[]) all[r.nextInt(all.length)]; if (b != null && b.length != 20000) bad = true; }
      sum(f, m, g); }); l.add(x); x.start(); }
    for (Thread x : l) x.join();
    // A thread that ends with an exception has shown nothing.
    if (ended != threads || made == 0) { System.out.println("WRONG: only " + ended + " of " + threads + " threads came to their end"); return; }
    System.out.println(bad ? "WRONG" : "all answers are right"); System.err.println(found + " found, " + made + " made, " + gone + " places were empty again");
  }
}
