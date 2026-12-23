/** Threads that write elements of one array side by side: none may lose what another one wrote. */
public class Neighbors {
  static final int THREADS = 8, ROUNDS = 200000;

  interface Work { void run(int thread) throws Exception; }
  static void all(Work w) throws Exception {
    Thread[] l = new Thread[THREADS];
    for (int i = 0; i < THREADS; i++) { int k = i; l[i] = new Thread(() -> { try { w.run(k); } catch (Exception e) { System.out.println(e); } }); }
    for (Thread t : l) t.start();
    for (Thread t : l) t.join();
  }

  public static void main(String[] args) throws Exception {
    byte[] bytes = new byte[THREADS];
    char[] chars = new char[THREADS];
    short[] shorts = new short[THREADS];
    boolean[] flags = new boolean[THREADS];
    int[] lost = new int[4 * THREADS];
    all(t -> {
      byte b = 0; char c = 0; short s = 0; boolean f = false;
      for (int i = 0; i < ROUNDS; i++) {
        if (bytes[t] != b) lost[t]++;
        if (chars[t] != c) lost[THREADS + t]++;
        if (shorts[t] != s) lost[2 * THREADS + t]++;
        if (flags[t] != f) lost[3 * THREADS + t]++;
        bytes[t] = b = (byte) (i * 7);
        chars[t] = c = (char) (i * 31);
        shorts[t] = s = (short) (i * 131);
        flags[t] = f = !f;
      }
    });
    int n = 0;
    for (int x : lost) n += x;
    System.out.println("elements: " + n + " lost");

    // Copies that end and begin in the middle of a word.
    byte[] to = new byte[THREADS * 5 + 3];
    char[] text = new char[THREADS * 3 + 1];
    int[] bad = new int[2 * THREADS];
    all(t -> {
      byte[] from = new byte[16], back = new byte[5];
      char[] part = new char[7], again = new char[3];
      for (int i = 0; i < ROUNDS / 4; i++) {
        int at = i % 11;
        for (int k = 0; k < 5; k++) from[at + k] = (byte) (i + k + t);
        System.arraycopy(from, at, to, 3 + 5 * t, 5);
        for (int k = 0; k < 3; k++) part[i % 5 + k] = (char) (i * 9 + k + t);
        System.arraycopy(part, i % 5, text, 1 + 3 * t, 3);
        System.arraycopy(to, 3 + 5 * t, back, 0, 5);
        System.arraycopy(text, 1 + 3 * t, again, 0, 3);
        for (int k = 0; k < 5; k++) if (back[k] != from[at + k]) bad[t]++;
        for (int k = 0; k < 3; k++) if (again[k] != part[i % 5 + k]) bad[THREADS + t]++;
      }
    });
    n = 0;
    for (int x : bad) n += x;
    System.out.println("copies: " + n + " lost");
  }
}
