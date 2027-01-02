import java.nio.file.*; import java.util.*; import java.util.concurrent.*; import java.util.regex.*; import java.util.stream.*;
/**
 * Prints TLC PROGRAM DEPS MODEL...: each model with each of TLC's 131 fingerprint functions (`-fp 0` to `-fp 130`), against Java's TLC. Everything that is printed has to be the same, but for times.
 *
 * TLC goes through the next states of a state in the order of their fingerprints. So a VIEW that leaves a value out and a temporal formula that can see whether somebody has sorted it give another verdict with another function: the model `found/FairnessSortsWhatItShows` has a violated property with 72 of them and none with 59. With one function, half of all wrong repairs look right.
 *
 * It says how many of them TLC ends in which way. A model for which that's the same each time says nothing about the order, and this ends with 1.
 *
 *   java tests/spec/Prints.java tla2tools.jar ./stla CommunityModules-deps.jar tests/spec/found/FairnessSortsWhatItShows
 */
public class Prints {
  private static final Pattern DROPPED = Pattern.compile("TLC2 Version.*|Running .*|Parsing file.*|Semantic processing.*|Linting .*|Starting\\.\\.\\..*|Finished .*|Progress.*|\\(Use the -nowarning.*|  .*|The average outdegree.*|Comput.*|Checking .*");
  private static String run(List<String> how, Path model, int fp) throws Exception {
    String n = model.getFileName().toString(); Path t = Files.createTempDirectory("prints"); try {
      for (String e : List.of(".tla", ".cfg")) Files.copy(model.resolveSibling(n + e), t.resolve(n + e)); List<String> c = new ArrayList<>(how); c.addAll(List.of("tlc2.TLC", "-workers", "1", "-seed", "1", "-noTE", "-fp", "" + fp, "-metadir", t.resolve("m").toString(), n));
      Process p = new ProcessBuilder(c).directory(t.toFile()).redirectErrorStream(true).redirectOutput(t.resolve("out").toFile()).start(); if (!p.waitFor(120, TimeUnit.SECONDS)) { p.destroyForcibly().waitFor(); return "late"; }
      return p.exitValue() + "\n" + Files.readString(t.resolve("out"), java.nio.charset.StandardCharsets.ISO_8859_1).lines().filter(l -> !l.isBlank() && !DROPPED.matcher(l).matches()).map(l -> l.replaceAll(" at \\(?\\d{4}-\\d\\d-\\d\\d \\d\\d:\\d\\d:\\d\\d\\)?", "")).collect(Collectors.joining("\n"));
    } finally { try (Stream<Path> w = Files.walk(t)) { w.sorted(Comparator.reverseOrder()).forEach(p -> p.toFile().delete()); } }
  }
  public static void main(String[] a) throws Exception {
    String tlc = Path.of(a[0]).toAbsolutePath().toString(), deps = Path.of(a[2]).toAbsolutePath().toString(), sep = System.getProperty("path.separator"); Path program = Path.of(a[1]).toAbsolutePath(); ExecutorService x = Executors.newFixedThreadPool(Integer.getInteger("jobs", Math.max(1, Runtime.getRuntime().availableProcessors() / 2))); boolean bad = false;
    List<String> java = List.of(System.getProperty("java.home") + "/bin/java", "-XX:+UseParallelGC", "-XX:ParallelGCThreads=1", "-XX:TieredStopAtLevel=1", "-Xmx1g", "-cp", tlc + sep + deps); List<List<String>> ours = List.of(List.of(program.toString(), "-Xmx1g", "-cp", deps), List.of(program.toString(), "-Xmx1g", "-Dstla.compile=false", "-cp", deps));
    for (int i = 3; i < a.length; i++) {
      Path m = Path.of(a[i]).toAbsolutePath(); List<List<Future<String>>> r = new ArrayList<>(); for (List<String> h : List.of(java, ours.get(0), ours.get(1))) { List<Future<String>> l = new ArrayList<>(); for (int fp = 0; fp < 131; fp++) { int f = fp; l.add(x.submit(() -> run(h, m, f))); } r.add(l); }
      Map<String, Integer> ends = new TreeMap<>(); int[] other = new int[2]; for (int fp = 0; fp < 131; fp++) { String t = r.get(0).get(fp).get(); ends.merge("exit " + t.lines().findFirst().get(), 1, Integer::sum); for (int k = 0; k < 2; k++) if (!r.get(k + 1).get(fp).get().equals(t)) other[k]++; }
      System.out.println(m.getFileName() + ": TLC ends with " + ends + "; different with " + other[0] + " of 131 functions, without the compiler " + other[1] + (ends.size() < 2 ? "; the order doesn't matter to TLC here, so this says nothing about it" : "")); bad |= other[0] + other[1] > 0 || ends.size() < 2;
    }
    x.shutdown(); System.exit(bad ? 1 : 0);
  }
}
