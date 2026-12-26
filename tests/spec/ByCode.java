import java.nio.file.*; import java.util.*; import java.util.concurrent.*; import java.util.stream.*;
/**
 * ByCode LIBRARY CLASSES1 CLASSES2 DIR...: how many states the code does in each model of these directories, and how many it leaves to TLC, with two versions of the classes. A version that asks TLC more often is slower, but nothing that it
 * prints is wrong: no other test sees it. All models with clearly more states for TLC in the first version than in the second one are listed, and those whose initial states are not found by code any more. Options for both: `-Dwith="-Dstla.compile.after=5 ..."`.
 */
public class ByCode {
  static String S = System.getProperty("java.home") + "/bin/java";
  static long[] run(String jar, String library, String classes, Path d, String n) throws Exception {
    Path m = Files.createTempDirectory("byc"); String more = Files.readString(d.resolve(n + ".tla")).lines().filter(l -> l.startsWith("\\* options: ")).map(l -> l.substring(12)).findFirst().orElse("");
    List<String> c = new ArrayList<>(List.of(S, "-XX:+UseSerialGC", "-Xmx2g", "-Xss16m", "-Dstla.compile=true", "-Dstla.compile.count=" + m + "/count")); for (String o : System.getProperty("with", "-Dstla.compile.after=5 -Dstla.compile.start=3").split(" ")) if (!o.isEmpty()) c.add(o);
    c.addAll(List.of("-cp", classes + ":" + jar, "InJava", library, "-nowarning", "-fp", "1", "-seed", "1", "-workers", "1", "-noTE")); if (!more.isEmpty()) c.addAll(List.of(more.split(" "))); c.addAll(List.of("-metadir", m + "/m", n));
    Process p = new ProcessBuilder(c).directory(d.toFile()).redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.DISCARD).start(); boolean ok = p.waitFor(120, TimeUnit.SECONDS); if (!ok) p.destroyForcibly().waitFor(); long[] r = null;
    if (ok && Files.exists(m.resolve("count"))) for (String l : Files.readAllLines(m.resolve("count"))) { var x = java.util.regex.Pattern.compile("^total: (\\d+) by code, (\\d+) with TLC, entered \\d+ times, (\\d+) initial states by code").matcher(l); if (x.find()) r = new long[] {Long.parseLong(x.group(1)), Long.parseLong(x.group(2)), Long.parseLong(x.group(3))}; }
    try (Stream<Path> w = Files.walk(m)) { w.sorted(Comparator.reverseOrder()).forEach(y -> y.toFile().delete()); } return r;
  }
  public static void main(String[] a) throws Exception {
    String jar = System.getProperty("jar"); if (jar == null) throw new IllegalArgumentException("-Djar=tla2tools.jar"); ExecutorService x = Executors.newFixedThreadPool(Integer.getInteger("jobs", 12)); List<Future<Object[]>> f = new ArrayList<>();
    for (int i = 3; i < a.length; i++) { Path d = Path.of(a[i]); List<String> names; try (Stream<Path> w = Files.list(d)) { names = w.map(p -> p.getFileName().toString()).filter(n -> n.endsWith(".cfg")).map(n -> n.replace(".cfg", "")).sorted().toList(); } for (String n : names) f.add(x.submit(() -> new Object[] {d + "/" + n, run(jar, a[0], a[1], d, n), run(jar, a[0], a[2], d, n)})); }
    long n = 0, bad = 0; long[] s = new long[6];
    for (Future<Object[]> q : f) {
      Object[] o = q.get(); long[] p = (long[]) o[1], w = (long[]) o[2]; if (p == null || w == null) continue; n++; for (int i = 0; i < 3; i++) { s[i] += p[i]; s[3 + i] += w[i]; }
      if (p[1] > w[1] + 5 && p[1] > 1.3 * w[1] || w[2] > 0 && p[2] == 0) { bad++; System.out.println(o[0] + ": " + p[0] + " by code, " + p[1] + " with TLC, " + p[2] + " initial states by code; the other version: " + w[0] + ", " + w[1] + ", " + w[2]); }
    }
    x.shutdown(); System.out.println(n + " models, " + bad + " with more for TLC. All: " + s[0] + " by code, " + s[1] + " with TLC, " + s[2] + " initial states by code; the other version: " + s[3] + ", " + s[4] + ", " + s[5]);
  }
}
