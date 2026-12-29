import java.io.*;
import java.nio.file.*;
import java.util.*;

/**
 * Files, pipes and devices, read and written in pieces of all sizes, at all places of an array, with streams and with RandomAccessFile: prints what came back. Java and the program have to print the same: `java InAndOut SEED ROUNDS` and `./stla -cp CLASSES InAndOut SEED ROUNDS`.
 * The program lets the system read right into its heap, so in between others need memory, too.
 */
public class InAndOut {
  static long sum(byte[] b) { long h = 1; for (byte x : b) h = h * 31 + x; return h; }
  static int size(Random r) { switch (r.nextInt(6)) { case 0: return r.nextInt(5); case 1: return r.nextInt(100); case 2: return 8192; case 3: return r.nextInt(70000); case 4: return 1 << r.nextInt(17); default: return r.nextInt(20) == 0 ? 1500000 + r.nextInt(3000000) : r.nextInt(9000); } }
  static String fails(Throwable e) { return e.getClass().getName() + (e instanceof FileNotFoundException ? "" : ": " + e.getMessage()); }
  public static void main(String[] a) throws Exception {
    Random r = new Random(Long.parseLong(a[0])); int rounds = Integer.parseInt(a[1]); Path d = Files.createTempDirectory("io"); File f = d.resolve("x").toFile(); long h = 0; byte[][] keep = new byte[40][];
    for (int i = 0; i < rounds; i++) {
      byte[] all = new byte[size(r)]; r.nextBytes(all); keep[i % 40] = new byte[r.nextInt(300000)];
      try (OutputStream o = i % 3 == 0 ? new BufferedOutputStream(new FileOutputStream(f)) : new FileOutputStream(f)) { for (int k = 0; k < all.length;) { int n = Math.min(all.length - k, 1 + size(r)); o.write(all, k, n); k += n; } }
      if (i % 5 == 0) try (OutputStream o = new FileOutputStream(f, true)) { o.write(all, 0, all.length / 2); }
      ByteArrayOutputStream got = new ByteArrayOutputStream(); byte[] b = new byte[size(r) + 1];
      try (InputStream in = i % 3 == 1 ? new BufferedInputStream(new FileInputStream(f)) : new FileInputStream(f)) { for (;;) { int off = r.nextInt(b.length), n = in.read(b, off, b.length - off); if (n < 0) break; got.write(b, off, n); } }
      h = h * 31 + sum(got.toByteArray()); h = h * 31 + sum(b);
      try (RandomAccessFile x = new RandomAccessFile(f, "rw")) {
        for (int k = 0; k < 20; k++) {
          long at = r.nextInt((int) x.length() + 10); x.seek(at); byte[] c = new byte[size(r) % 20000 + 1]; int off = r.nextInt(c.length);
          if (k % 3 == 0) { r.nextBytes(c); x.write(c, off, c.length - off); } else { int n = x.read(c, off, c.length - off); h = h * 31 + n; h = h * 31 + sum(c); } h = h * 31 + x.getFilePointer();
        }
        h = h * 31 + x.length();
      }
    }
    System.out.println("files " + Long.toHexString(h));
    String[] t = {"nothing", "folder", "closed", "outside", "null", "zero", "end"};
    for (String s : t) {
      byte[] b = new byte[10];
      try {
        switch (s) {
          case "nothing": new FileInputStream(d.resolve("nothing").toFile()); break;
          case "folder": new FileInputStream(d.toFile()).read(b); break;
          case "closed": { InputStream in = new FileInputStream(f); in.close(); in.read(b); break; }
          case "outside": new FileInputStream(f).read(b, 5, 6); break;
          case "null": new FileInputStream(f).read(null, 0, 1); break;
          case "zero": try (InputStream in = new FileInputStream("/dev/zero")) { b[3] = 1; System.out.println(in.read(b) + " " + Arrays.toString(b)); } break;
          default: try (InputStream in = new FileInputStream("/dev/null")) { System.out.println(in.read(b) + " " + in.read()); }
        }
        System.out.println(s + " done");
      } catch (Throwable e) { System.out.println(s + " " + fails(e)); }
    }
    // Pipes: whoever reads has to wait, while other threads work.
    long[] w = {0}; Thread z = new Thread(() -> { while (w[0] >= 0) { byte[] q = new byte[1000]; w[0] = Math.max(w[0], 0) + q.length; if (Thread.interrupted()) return; } }); z.setDaemon(true); z.start();
    Process p = new ProcessBuilder("sh", "-c", "for i in 1 2 3 4 5; do echo line $i; sleep 0.05; done; cat").start(); try (OutputStream o = p.getOutputStream()) { byte[] b = new byte[300000]; r.nextBytes(b); Thread g = new Thread(() -> { try { o.write(b); o.close(); } catch (IOException e) { System.out.println(fails(e)); } }); g.start(); System.out.println("pipe " + Long.toHexString(sum(p.getInputStream().readAllBytes())) + " " + p.waitFor()); g.join(); }
    z.interrupt(); z.join(); for (File x : d.toFile().listFiles()) x.delete(); Files.delete(d);
  }
}
