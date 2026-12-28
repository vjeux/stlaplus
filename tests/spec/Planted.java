import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.stream.*;

/**
 * Something fails in the middle of a search: `java -Djobs=8 Planted.java JAR LIBRARY DIR CLASSES|bin:PROGRAM`, for all models in DIR. JAR is TLC, LIBRARY is `machine.c`.
 *
 * `-Dstla.compile.fail=N` plants it at the N-th place at which the store makes code or goes on with a state. If memory ends or the compiler finds a mistake of its own while code is made, the run goes on without it, and has the same result as always. Anything else ends the run with an error and exit
 * code 255. In no case may "No error has been found" stand below an error: TLC only looks for a state to report, and a worker that fails in the store has none.
 */
public class Planted {
  static final String[] WITH = {"memory", "mistake", "other"}; static final int[] AT = {1, 2, 3, 4, 6, 9};
  /** Exit code, numbers of states, whether there is an unexpected error, and whether it says that there is none. */
  record End(int exit, String states, boolean error, boolean fine) { }
  static End run(String[] a, Path f, int workers, String with, int at) throws Exception {
    String n = f.getFileName().toString().replace(".cfg", ""); Path d = Files.createTempDirectory("planted"); for (String x : new String[] {".tla", ".cfg"}) Files.copy(f.resolveSibling(n + x), d.resolve(n + x));
    List<String> c = new ArrayList<>(a[3].startsWith("bin:") ? List.of(a[3].substring(4), "-Xmx2g", "-Xss16m") : List.of(System.getProperty("java.home") + "/bin/java", "-XX:+UseSerialGC", "-Xmx2g", "-Xss16m"));
    c.addAll(List.of("-Dstla.compile=true", "-Dstla.compile.first=0")); if (at > 0) c.addAll(List.of("-Dstla.compile.fail=" + at, "-Dstla.compile.fail.with=" + with));
    if (a[3].startsWith("bin:")) c.add("tlc2.TLC"); else c.addAll(List.of("-cp", a[3] + ":" + a[0], "InJava", a[1])); c.addAll(List.of("-workers", "" + workers, "-fp", "1", "-seed", "1", "-noTE", "-lncheck", "final", "-metadir", "" + d.resolve("m"), n));
    Path o = d.resolve("out"); Process p = new ProcessBuilder(c).directory(d.toFile()).redirectErrorStream(true).redirectOutput(o.toFile()).start(); int x = -1; if (p.waitFor(60, TimeUnit.SECONDS)) x = p.exitValue(); else p.destroyForcibly().waitFor(); String s = Files.readString(o, java.nio.charset.StandardCharsets.ISO_8859_1);
    try (Stream<Path> w = Files.walk(d)) { w.sorted(Comparator.reverseOrder()).forEach(y -> y.toFile().delete()); }
    return new End(x, s.lines().filter(l -> l.contains(" states generated, ") && !l.startsWith("Progress")).reduce((u, v) -> v).orElse("").replaceAll(", [0-9]* states left.*", ""), s.contains("TLC threw an unexpected exception") || s.contains("ran out of memory") || s.contains("MACHINE CODE GIVEN BACK"), s.contains("No error has been found"));
  }
  public static void main(String[] a) throws Exception {
    List<Path> l; try (Stream<Path> s = Files.list(Path.of(a[2]))) { l = s.filter(p -> p.toString().endsWith(".cfg")).sorted().toList(); } ExecutorService x = Executors.newFixedThreadPool(Integer.getInteger("jobs", 8)); Map<String, Integer> many = new TreeMap<>(); List<Future<List<String>>> f = new ArrayList<>();
    for (Path p : l) for (int k : new int[] {1, 4}) f.add(x.submit(() -> {
      List<String> r = new ArrayList<>(); End as = run(a, p, k, "", 0); if (as.exit < 0) return List.of("too long");
      for (String w : WITH) for (int at : AT) {
        End e = run(a, p, k, w, at); String t = e.exit < 0 ? "too long" : e.error && !as.error && e.fine ? "BAD: an error, and no error" : e.exit == as.exit && e.error == as.error && (e.states.equals(as.states) || k > 1) ? "the same result" : e.error && e.exit == 255 ? "ends with the error" : "BAD: another result, " + e.exit + " " + e.states;
        r.add(w + ": " + (t.startsWith("BAD") ? t.replaceAll(", [0-9-]+ .*", "") : t)); if (t.startsWith("BAD")) System.out.println(p.getFileName() + ", " + k + " workers, " + w + " at " + at + ": " + t);
      } return r;
    }));
    for (Future<List<String>> q : f) for (String s : q.get()) many.merge(s, 1, Integer::sum); x.shutdown(); many.forEach((s, n) -> System.out.printf("%6d %s%n", n, s)); boolean bad = many.keySet().stream().anyMatch(s -> s.contains("BAD")); System.out.println(l.size() + " models, " + (bad ? "SOMETHING IS WRONG" : "fine")); if (bad) System.exit(1);
  }
}
