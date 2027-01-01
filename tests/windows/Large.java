import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.zip.CRC32;

/**
 * Files that are read into arrays that nobody has touched yet, and written from such arrays, by six threads while memory is given back and taken again: `java -Xmx900m Large SEED ROUNDS`. With `-Dself=PROGRAM -Dclasses=CLASSES` it also sends something through pipes to another run of itself and back.
 * With less memory a run of the port can end with "Java heap space" where Java's does not: its collector never moves an array to make room for a longer one.
 * What it prints depends on the two numbers alone, so Java can say on any system what is right. The program lets the system read right into its heap, and on Windows a part of that has no memory before somebody touches it.
 */
public class Large {
  /** By the library, because the program interprets the loops of this class. */
  static long sum(byte[] b, int from, int to) { CRC32 c = new CRC32(); c.update(b, from, to - from); return c.getValue(); }
  static boolean empty(byte[] b, int from, int to) { return sum(b, from, to) == sum(new byte[to - from], 0, to - from); }
  /** Copies its input to its output, in pieces and with pauses. */
  static void copy() throws Exception {
    byte[] b = new byte[70001];
    Random q = new Random(5);
    for (int n; (n = System.in.read(b, 0, 1 + q.nextInt(b.length - 1))) > 0; ) { System.out.write(b, 0, n); System.out.flush(); if (q.nextInt(20) == 0) Thread.sleep(20); }
  }
  static void pipes(Random r, String program, String classes) throws Exception {
    // How often `read` is asked depends on the pipe, so the places have random numbers of their own.
    for (int i = 0; i < 6; i++) {
      byte[] b = new byte[1 + r.nextInt(3000000)];
      r.nextBytes(b);
      Process p = new ProcessBuilder(program, "-cp", classes, "Large").start();
      Thread w = new Thread(() -> { try (OutputStream o = p.getOutputStream()) { for (int k = 0; k < b.length; ) { int n = Math.min(b.length - k, 100000); o.write(b, k, n); k += n; } } catch (IOException e) { System.out.println(e); } });
      w.start();
      ByteArrayOutputStream g = new ByteArrayOutputStream();
      try (InputStream in = p.getInputStream()) { byte[] c = new byte[50000]; Random q = new Random(i); while (true) { int off = q.nextInt(c.length - 1), n = in.read(c, off, c.length - off); if (n < 0) break; g.write(c, off, n); } }
      w.join();
      System.out.println(b.length + " bytes through a pipe and back: " + (Arrays.equals(g.toByteArray(), b) ? "right" : "WRONG") + ", exit code " + p.waitFor());
    }
  }

  public static void main(String[] a) throws Exception {
    if (a.length == 0) { copy(); return; }
    long seed = Long.parseLong(a[0]);
    int rounds = Integer.parseInt(a[1]);
    File d = Files.createTempDirectory("large").toFile();
    int[] sizes = {1, 4095, 70000, 1 << 20, 9000001, 30000000};
    File[] f = new File[sizes.length];
    long[] want = new long[sizes.length];
    Random r = new Random(seed);
    for (int i = 0; i < f.length; i++) {
      byte[] b = new byte[sizes[i]];
      r.nextBytes(b);
      f[i] = new File(d, "f" + i);
      try (FileOutputStream o = new FileOutputStream(f[i])) { o.write(b); }
      want[i] = sum(b, 0, b.length);
      System.out.println(sizes[i] + " bytes " + Long.toHexString(want[i]));
    }
    ExecutorService x = Executors.newFixedThreadPool(6, t -> { Thread z = new Thread(t); z.setDaemon(true); return z; });
    List<Future<String>> l = new ArrayList<>();
    for (int t = 0; t < 6; t++) {
      int no = t;
      l.add(x.submit(() -> {
        Random q = new Random((seed * 100L + no) * 0x9E3779B97F4A7C15L);
        int wrong = 0;
        for (int i = 0; i < rounds; i++) {
          int k = q.nextInt(f.length), n = sizes[k], way = q.nextInt(5);
          byte[] b;
          int from = 0;
          if (way == 0) b = Files.readAllBytes(f[k].toPath());
          else if (way == 1) { try (InputStream in = new FileInputStream(f[k])) { b = in.readAllBytes(); } }
          else if (way == 2) { b = new byte[n]; try (RandomAccessFile s = new RandomAccessFile(f[k], "r")) { s.readFully(b); } }
          else if (way == 3) {
            from = q.nextInt(5000);
            b = new byte[from + n + q.nextInt(5000)];
            try (InputStream in = new FileInputStream(f[k])) { int at = from, got; while (at < from + n && (got = in.read(b, at, from + n - at)) > 0) at += got; }
            if (!empty(b, 0, from) || !empty(b, from + n, b.length)) wrong++;
          } else {
            // An array that has nothing but zeros, because nobody has written into it.
            File g = new File(d, "g" + no);
            try (FileOutputStream o = new FileOutputStream(g)) { o.write(new byte[n]); }
            byte[] z = Files.readAllBytes(g.toPath());
            if (z.length != n || !empty(z, 0, n)) wrong++;
            g.delete();
            continue;
          }
          if (b.length < from + n || sum(b, from, from + n) != want[k]) wrong++;
          byte[] garbage = new byte[q.nextInt(3000000)];
          if (garbage.length > 0) garbage[q.nextInt(garbage.length)] = 1;
        }
        return "thread " + no + ": " + wrong + " wrong";
      }));
    }
    for (Future<String> s : l) System.out.println(s.get());
    if (System.getProperty("self") != null) pipes(r, System.getProperty("self"), System.getProperty("classes"));
    x.shutdown();
    for (File g : d.listFiles()) g.delete();
    d.delete();
  }
}
