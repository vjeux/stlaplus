import java.util.ArrayList;
import java.util.List;

/** Fills the memory, and goes on after the OutOfMemoryError: what only the code that failed could reach is free again. Run it with -Xmx64m. */
public class Recover {
  static int fill(int kind) {
    int n = 0;
    try {
      Object[][] all = new Object[100000][];
      while (true) {
        Object[] page = new Object[256];
        all[n++] = page;
        for (int i = 0; i < page.length; i++) page[i] = kind == 0 ? new long[4] : kind == 1 ? new byte[3000] : (Object) new int[20000];
      }
    } catch (OutOfMemoryError e) { return use(e.getMessage()); }
  }
  /** Needs some memory of its own. */
  static int use(String s) { List<int[]> l = new ArrayList<>(); for (int i = 0; i < 1000; i++) l.add(new int[1000]); System.out.println(s + ", then " + l.size() + " arrays"); return l.size(); }
  static void nested() {
    List<Object> l = new ArrayList<>();
    try {
      try { while (true) l.add(new long[100]); } finally { l = null; System.out.println("in finally: " + new int[100000].length); }
    } catch (OutOfMemoryError e) { System.out.println("caught " + e); }
  }
  public static void main(String[] a) throws Exception {
    for (int round = 0; round < 3; round++) for (int kind = 0; kind < 3; kind++) fill(kind);
    nested();
    Thread[] t = new Thread[4];
    int[] done = new int[1];
    for (int i = 0; i < t.length; i++) { t[i] = new Thread(() -> { List<Object> l = new ArrayList<>(); try { while (true) l.add(new long[50]); } catch (OutOfMemoryError e) { l = null; } synchronized (done) { done[0]++; } }); t[i].start(); }
    for (Thread x : t) x.join();
    System.out.println("threads that went on: " + done[0]);
  }
}
