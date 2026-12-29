import java.io.*;
import java.nio.file.*;

/** How much one call reads from a file, for several sizes and classes: Java gives all that is wanted and there, also of a large file. */
public class ReadSizes {
  static String sum(byte[] b, int n) { long s = 0; for (int i = 0; i < n; i++) s = s * 31 + b[i]; return n + "/" + Long.toHexString(s); }

  public static void main(String[] a) throws Exception {
    Path p = Files.createTempFile("sizes", ".bin");
    String f = p.toString();
    byte[] all = new byte[5 << 20];
    for (int i = 0; i < all.length; i++) all[i] = (byte) (i * 31 >> 3);
    Files.write(p, all);
    for (int n : new int[] {0, 100, 65536, 1 << 20, (1 << 20) + 1, 3 << 20, 5 << 20, 6 << 20}) {
      byte[] b = new byte[n + 7];
      try (FileInputStream in = new FileInputStream(f)) { System.out.print(n + ": " + sum(b, Math.max(0, in.read(b, 7, n)))); System.out.print(", then " + in.read(b, 7, n) + ", " + in.available()); }
      try (RandomAccessFile in = new RandomAccessFile(f, "r")) { in.seek(9); System.out.print(", random " + sum(b, Math.max(0, in.read(b, 0, n))) + " to " + in.getFilePointer()); }
      try (InputStream in = Files.newInputStream(p)) { System.out.print(", Files " + in.read(b, 0, n)); }
      try (InputStream in = new BufferedInputStream(new FileInputStream(f))) { System.out.println(", buffered " + in.read(b, 0, n)); }
    }
    Files.delete(p);
  }
}
