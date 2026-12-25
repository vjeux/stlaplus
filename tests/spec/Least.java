import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;

/**
 * `java Least.java PROGRAM WORKERS MODULE.tla...`: the least heap in MB with which a model runs to its end three times: without the compiler for specifications, with it, and with it
 * after three states. It should need about the same. What it keeps besides its code has to be small however large the states are: see `memory/`.
 */
public class Least {
  static boolean ends(String program, List<String> options, Path m, int mb, int workers) throws Exception {
    for (int r = 0; r < 3; r++) {
      Path t = Files.createTempDirectory("least"), out = t.resolve("out");
      List<String> c = new ArrayList<>(List.of(program, "-Xmx" + mb + "m", "-Xss16m"));
      c.addAll(options);
      c.addAll(List.of("tlc2.TLC", "-nowarning", "-fp", "1", "-seed", "1", "-workers", "" + workers, "-noTE", "-metadir", t + "/m", m.getFileName().toString().replace(".tla", "")));
      Process p = new ProcessBuilder(c).directory(m.toAbsolutePath().getParent().toFile()).redirectErrorStream(true).redirectOutput(out.toFile()).start();
      boolean in = p.waitFor(300, TimeUnit.SECONDS);
      if (!in) p.destroyForcibly().waitFor();
      String s = Files.readString(out, StandardCharsets.ISO_8859_1);
      try (var x = Files.walk(t)) { x.sorted(Comparator.reverseOrder()).forEach(q -> q.toFile().delete()); }
      if (!in || p.exitValue() == 1 || p.exitValue() == 255 || s.contains("ran out of memory")) return false;
    }
    return true;
  }
  static int least(String program, List<String> options, Path m, int workers) throws Exception {
    int low = 3, high = 16;
    while (!ends(program, options, m, high, workers)) { low = high; high *= 2; if (high > 4096) return -1; }
    while (high - low > Math.max(1, high / 20)) { int k = (low + high) / 2; if (ends(program, options, m, k, workers)) high = k; else low = k; }
    return high;
  }
  public static void main(String[] a) throws Exception {
    int workers = Integer.parseInt(a[1]), more = 0;
    ExecutorService x = Executors.newFixedThreadPool(12);
    List<Future<int[]>> l = new ArrayList<>();
    for (int i = 2; i < a.length; i++) { Path m = Path.of(a[i]); l.add(x.submit(() -> new int[] {least(a[0], List.of(), m, workers), least(a[0], List.of("-Dstla.compile=true"), m, workers), least(a[0], List.of("-Dstla.compile=true", "-Dstla.compile.after=3"), m, workers)})); }
    for (int i = 0; i < l.size(); i++) {
      int[] r = l.get(i).get();
      boolean bad = r[1] < 0 || r[2] < 0 || Math.max(r[1], r[2]) > r[0] * 1.1 + 1;
      if (bad) more++;
      System.out.printf("%-30s %5d %5d %5d%s%n", Path.of(a[i + 2]).getFileName(), r[0], r[1], r[2], bad ? "   MORE" : "");
    }
    System.out.println(l.size() + " models with " + workers + " workers, " + more + " need more with the compiler");
    x.shutdown();
  }
}
