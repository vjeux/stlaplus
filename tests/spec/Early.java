import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.regex.*;
import java.util.stream.*;

/**
 * The first check of temporal properties, for which the search goes back to an earlier place, see `Live.early`: `java -Djobs=16 Early.java JAR LIBRARY N CLASSES|bin:PROGRAM DIR...`, for all models in these folders. JAR is TLC, LIBRARY is `machine.c`.
 *
 * Each model runs with `-Dstla.compile.early=N`, and once more without the compiler, so with TLC's own code. That one never checks by the clock: if the first run had a check on the way, it says itself after how many states that was, and TLC's code checks after as many (`-Dstla.compile.peek=-K`), else only at the end. The run also has to go back to the first place at which it has seen a counterexample, and TLC has to find one there. The exit
 * code and all that is printed have to be the same, but for the time. With `-Dany=true` the search goes back also without a counterexample: TLC finds nothing there and goes on alone from that place, so in the end it has to have found all states. `-Dwith="OPTION..."` gives more options to both runs. The models in `early/` are made by hand: in `Warned` and `Named` something would be noticed if the search went back, and in `Later` there is no counterexample yet at the places where it looks. With a small N, such as 16 or 1000, many models of `Temporal.java` go back; how many is said at the end, because a run where none does would look good, too.
 */
public class Early {
  static final Pattern CLOCK = Pattern.compile("\\d{4}-\\d\\d-\\d\\d \\d\\d:\\d\\d:\\d\\d"), TOOK = Pattern.compile("(Finished checking temporal properties in) .*? at"), CHECK = Pattern.compile("(current|complete) state space with"), AT = Pattern.compile("a check after (\\d+) states that are done"), SEEN = Pattern.compile("a look at the first (\\d+) states: a counterexample"), SIZE = Pattern.compile("(?m)^\\d+ states generated, (\\d+) distinct states found, (\\d+) states left");
  static final List<String> LEFT = List.of("Starting", "Finished in", "Running", "Parsing", "Semantic", "Linting", "Progress");
  static final String WITH = System.getProperty("with", ""); static final boolean ANY = Boolean.getBoolean("any");
  /** The exit code, or -1 if it took too long; the output without the time; and what the compiler says about its work. */
  record End(int exit, String text, String count) { }

  static End run(String[] a, Path f, List<String> options, List<String> last) throws Exception {
    Path d = Files.createTempDirectory("early"), o = d.resolve("out"), k = d.resolve("count"); String n = f.getFileName().toString().replace(".cfg", "");
    try {
      boolean built = a[3].startsWith("bin:"); List<String> c = new ArrayList<>(built ? List.of(a[3].substring(4), "-Xmx2g", "-Xss16m") : List.of(System.getProperty("java.home") + "/bin/java", "-XX:+UseSerialGC", "-Xmx2g", "-Xss16m", "-Dstla.compile=true"));
      if (!WITH.isEmpty()) c.addAll(List.of(WITH.split(" "))); c.addAll(List.of("-Dstla.compile.estimate=true", "-Dstla.compile.count=" + k)); c.addAll(options); if (built) c.add("tlc2.TLC"); else c.addAll(List.of("-cp", a[3] + ":" + a[0], "InJava", a[1]));
      c.addAll(List.of("-workers", "1", "-fp", "1", "-seed", "1", "-noTE", "-metadir", d.resolve("m").toString())); c.addAll(last); c.addAll(List.of("-config", n + ".cfg", n));
      Process p = new ProcessBuilder(c).directory(f.getParent().toFile()).redirectErrorStream(true).redirectOutput(o.toFile()).start(); int x = -1; if (p.waitFor(Integer.getInteger("limit", 60), TimeUnit.SECONDS)) x = p.exitValue(); else p.destroyForcibly().waitFor();
      String s = Files.readString(o, StandardCharsets.ISO_8859_1).lines().filter(l -> LEFT.stream().noneMatch(l::startsWith)).map(l -> TOOK.matcher(CLOCK.matcher(l).replaceAll("T")).replaceAll("$1 T at")).collect(Collectors.joining("\n"));
      return new End(x, s, Files.exists(k) ? Files.readString(k) : "");
    } finally { try (Stream<Path> w = Files.walk(d)) { w.sorted(Comparator.reverseOrder()).forEach(y -> y.toFile().delete()); } }
  }
  static String first(String a, String b) { String[] x = a.split("\n"), y = b.split("\n"); for (int i = 0; i < Math.max(x.length, y.length); i++) { String u = i < x.length ? x[i] : "(end)", v = i < y.length ? y[i] : "(end)"; if (!u.equals(v)) return u + " | TLC " + v; } return "the exit code"; }

  public static void main(String[] a) throws Exception {
    a[0] = Path.of(a[0]).toAbsolutePath().toString(); a[1] = Path.of(a[1]).toAbsolutePath().toString(); a[3] = a[3].startsWith("bin:") ? "bin:" + Path.of(a[3].substring(4)).toAbsolutePath() : Path.of(a[3]).toAbsolutePath().toString();
    List<Path> l = new ArrayList<>(); for (int i = 4; i < a.length; i++) try (Stream<Path> s = Files.list(Path.of(a[i]).toAbsolutePath())) { l.addAll(s.filter(p -> p.toString().endsWith(".cfg")).sorted().toList()); }
    ExecutorService x = Executors.newFixedThreadPool(Integer.getInteger("jobs", 8)); List<Future<String>> f = new ArrayList<>(); Map<String, Integer> all = new TreeMap<>(); int bad = 0;
    for (Path p : l) f.add(x.submit(() -> {
      End e = run(a, p, ANY ? List.of("-Dstla.compile.early=" + a[2], "-Dstla.compile.early.any=true") : List.of("-Dstla.compile.early=" + a[2]), List.of()); if (e.exit < 0) return "too long"; if (!e.text.contains("Computing initial states")) return "it does not get to the first state, not compared"; boolean back = e.count.contains(": gone back"), looked = e.count.contains("a look at the first ");
      List<String> checks = CHECK.matcher(e.text).results().map(m -> m.group(1)).toList(); int n = 0; if (back && !ANY && (checks.size() > 1 || !e.text.contains("Error: Temporal propert"))) return "DIFFERENT " + p.getFileName() + ": gone back, and there was nothing"; if (checks.stream().filter("current"::equals).count() > 1) return "several checks on the way, not compared";
      Matcher b = AT.matcher(e.count); if (b.find()) { n = Integer.parseInt(b.group(1)); if (n == 0) return "DIFFERENT " + p.getFileName() + ": a place before the first state is done"; int first = SEEN.matcher(e.count).results().mapToInt(m -> Integer.parseInt(m.group(1))).min().orElse(n); if (back && first != n) return "DIFFERENT " + p.getFileName() + ": gone back to " + n + " states, but " + first + " have a counterexample"; }
      else if (checks.contains("current")) { if (!checks.get(checks.size() - 1).equals("current")) return "it went on after a check by the clock, not compared"; Matcher m = SIZE.matcher(e.text); while (m.find()) n = Integer.parseInt(m.group(1)) - Integer.parseInt(m.group(2)); }
      if (n == 0 && checks.contains("current")) return "a check by the clock, and nobody says where, not compared";
      End t = run(a, p, n > 0 ? List.of("-Dstla.compile=false", "-Dstla.compile.peek=-" + n) : List.of("-Dstla.compile=false"), List.of("-lncheck", "final")); if (t.exit < 0) return "too long with TLC's code";
      if (e.exit != t.exit || !e.text.equals(t.text)) return "DIFFERENT " + p.getFileName() + (n > 0 ? " after " + n + " states" : "") + ": exit " + e.exit + ", TLC " + t.exit + "; " + first(e.text, t.text);
      return "the same: " + (back ? "gone back" : n > 0 ? "a check on the way" : looked ? "a look, and no check on the way" : "no look");
    }));
    for (Future<String> r : f) { String s = r.get(); if (s.startsWith("DIFFERENT")) { bad++; System.out.println(s); s = "DIFFERENT"; } all.merge(s, 1, Integer::sum); }
    x.shutdown(); System.out.println(l.size() + " models: " + all); System.exit(bad == 0 && all.getOrDefault("the same: gone back", 0) > 0 ? 0 : 1);
  }
}
