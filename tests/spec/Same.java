import java.nio.file.*; import java.util.*; import java.util.concurrent.*; import java.util.stream.*;
/**
 * Same JAR A B WHAT...: whether two versions of the compiler make the same code, but for the numbers of registers, questions and values (`Meaning`): for changes that should only make the compiler itself faster. A and B are directories with
 * its classes and `libmachine.so`. WHAT: directories with models, or files with lines `DIR CONFIG MODULE`. What the compiler does depends on the time in one place, and
 * that is fixed here: when a question gets code of its own (`Mach.seen`). Where the two still differ, A runs once more, to see whether it gives another code each time.
 * `-Djobs=N`: so many models at once. `-Dlimit=SECONDS` for each run. `-Doptions=...` for TLC's Java, separated by commas. `-Dlibrary=...`: more directories with modules.
 */
public class Same {
  static String jar; static final int LIMIT = Integer.getInteger("limit", 60);
  record R(List<String> pieces, String end) {}
  static R run(String cp, String[] m) throws Exception {
    Path t = Files.createTempDirectory("same"), w = t.resolve("w"), p = t.resolve("pieces"), o = t.resolve("out"); copy(Path.of(m[0]), w);
    List<String> c = new ArrayList<>(List.of(System.getProperty("java.home") + "/bin/java", "-XX:+UseSerialGC", "-Xmx2g", "-Xss16m", "-cp", cp + ":" + jar, "-Dstla.compile=true")); if (!System.getProperty("library", "").isEmpty()) c.add("-DTLA-Library=" + System.getProperty("library")); for (String x : System.getProperty("options", "").split(",")) if (!x.isEmpty()) c.add(x);
    c.addAll(List.of("stla.spec.Pieces", "" + p, cp + "/libmachine.so", "-workers", "1", "-fp", "1", "-seed", "1", "-noTE", "-metadir", t + "/m", "-config", m[1], m[2]));
    Process q = new ProcessBuilder(c).directory(w.toFile()).redirectErrorStream(true).redirectOutput(o.toFile()).start(); boolean late = !q.waitFor(LIMIT, TimeUnit.SECONDS); if (late) q.destroyForcibly().waitFor();
    List<String> l = Files.exists(p) ? Files.readAllLines(p) : List.of(); String last = Files.readString(o).lines().filter(s -> s.contains("distinct states found") && !s.startsWith("Progress")).reduce((a, b) -> b).orElse(""); clear(t); return new R(l, late ? "late" : "exit " + q.exitValue() + " " + last);
  }
  static void copy(Path from, Path to) throws Exception { try (Stream<Path> s = Files.walk(from)) { for (Path p : (Iterable<Path>) s.filter(x -> !x.toString().contains("/states/"))::iterator) { Path q = to.resolve(from.relativize(p).toString()); if (Files.isDirectory(p)) Files.createDirectories(q); else if (Files.size(p) < 1 << 24) Files.copy(p, q); } } }
  static void clear(Path t) throws Exception { try (Stream<Path> s = Files.walk(t)) { s.sorted(Comparator.reverseOrder()).forEach(p -> p.toFile().delete()); } }
  /** Of a run that was stopped there may only be the first pieces. */
  static int differ(R a, R b) { int n = Math.min(a.pieces.size(), b.pieces.size()); for (int i = 0; i < n; i++) if (!a.pieces.get(i).equals(b.pieces.get(i))) return i; return a.pieces.size() == b.pieces.size() || a.end.equals("late") || b.end.equals("late") ? -1 : n; }
  public static void main(String[] a) throws Exception {
    jar = a[0]; List<String[]> l = new ArrayList<>();
    for (int i = 3; i < a.length; i++) { Path p = Path.of(a[i]); if (Files.isRegularFile(p)) { for (String s : Files.readAllLines(p)) if (s.trim().split("\\s+").length == 3) l.add(s.trim().split("\\s+")); continue; }
      try (Stream<Path> s = Files.list(p)) { for (Path c : (Iterable<Path>) s.filter(x -> x.toString().endsWith(".cfg")).sorted()::iterator) { String n = c.getFileName().toString().replace(".cfg", ""); if (Files.exists(p.resolve(n + ".tla"))) l.add(new String[] {p.toString(), n + ".cfg", n}); } } }
    ExecutorService x = Executors.newFixedThreadPool(Integer.getInteger("jobs", 4)); List<Future<String>> f = new ArrayList<>(); int[] pieces = {0}, none = {0}, late = {0};
    for (String[] m : l) f.add(x.submit(() -> {
      R p = run(a[1], m), q = run(a[2], m); int k = differ(p, q); synchronized (pieces) { pieces[0] += Math.min(p.pieces.size(), q.pieces.size()); if (p.pieces.isEmpty()) none[0]++; if (p.end.equals("late")) late[0]++; } if (k < 0) return p.end.equals(q.end) || p.end.equals("late") || q.end.equals("late") ? "" : "ANOTHER END " + m[2] + ": " + p.end + " and " + q.end;
      R r = run(a[1], m); if (differ(p, r) >= 0) return "FROM RUN TO RUN " + m[2]; return "DIFFERENT " + m[2] + " " + m[1] + ": piece " + (k + 1) + " of " + p.pieces.size() + " and " + q.pieces.size() + ": " + (k < p.pieces.size() ? p.pieces.get(k) : "-") + " and " + (k < q.pieces.size() ? q.pieces.get(k) : "-") + " (instructions, number)"; }));
    int same = 0, other = 0, each = 0; for (int i = 0; i < f.size(); i++) { String s; try { s = f.get(i).get(); } catch (ExecutionException e) { s = "FAILED " + l.get(i)[2] + ": " + e.getCause(); } if (s.isEmpty()) { same++; continue; } if (s.startsWith("FROM")) each++; else other++; System.out.println(s); }
    x.shutdown(); System.out.println(l.size() + " models: the same code in " + same + ", another one in " + other + ", another one from run to run in " + each + "; " + pieces[0] + " pieces, none in " + none[0] + " models, " + late[0] + " models stopped by the limit"); System.exit(other > 0 ? 1 : 0);
  }
}
