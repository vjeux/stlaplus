import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.regex.Pattern;

/**
 * Whether an archive for Windows may be published. It is unpacked with the commands that the README gives, in PowerShell and in the command prompt, and then its program has to say the same as TLC in Java did, for all models of a folder.
 *
 *     java Release.java stla-windows-x86_64.zip VERSION MODELS ANSWERS OUT [JOBS]
 *
 * With an address in place of the archive, it is downloaded as the README says it: for right after a release. With a program, only the models are run. ANSWERS is what `Ref.java` wrote with Java on Windows. What may differ: lines about progress and times, the files of the queue that Java leaves behind, and `RecDeep`, where Java's stack is full. A model that Java was not through with is left out, and named. The exit code is 0 only if everything is right: a failure of this program is wrong, too, and so is everything that takes longer than 45 minutes.
 *
 * A model that is wrong, or not through after `-Dlimit=60` seconds (and four times as long as Java, if `Ref.java` wrote how long that was), is named at once, and every five minutes a line says how many are through and which ones are running, and for how long. So if the 45 minutes are over, the last lines say where it was.
 */
public class Release {
  static final java.nio.charset.Charset BYTES = StandardCharsets.ISO_8859_1;
  static int bad;
  /** What runs at the moment, and since when; how many are through, of how many. */
  static final Map<String, Long> running = new ConcurrentHashMap<>(); static final java.util.concurrent.atomic.AtomicInteger through = new java.util.concurrent.atomic.AtomicInteger(); static volatile int all; static final long BEGIN = System.nanoTime(); static final int LIMIT = Integer.getInteger("limit", 60);
  static String where() { long now = System.nanoTime(); StringJoiner j = new StringJoiner(", "); new TreeMap<>(running).forEach((n, t) -> j.add(n + " for " + (now - t) / 1000000000L + " s")); return through + " of " + all + " models are through after " + (now - BEGIN) / 1000000000L + " s, running: " + (running.isEmpty() ? "none" : j); }
  static void say(boolean right, String what) { if (!right) bad++; System.out.println((right ? "right: " : "WRONG: ") + what); }
  static String run(Path dir, int limit, int[] code, String... c) throws Exception {
    Path o = Files.createTempFile("out", ".txt");
    Process p = new ProcessBuilder(c).directory(dir.toFile()).redirectErrorStream(true).redirectOutput(o.toFile()).redirectInput(new File(System.getProperty("os.name").startsWith("Win") ? "NUL" : "/dev/null")).start();
    boolean end = p.waitFor(limit, TimeUnit.SECONDS);
    if (!end) p.destroyForcibly().waitFor();
    code[0] = end ? p.exitValue() : Integer.MIN_VALUE;
    String s = Files.readString(o, BYTES);
    Files.delete(o);
    return s;
  }
  static void copy(Path a, Path b, Pattern which) throws IOException { try (var s = Files.list(a)) { for (Path p : (Iterable<Path>) s::iterator) if (Files.isRegularFile(p) && which.matcher(p.getFileName().toString()).matches()) Files.copy(p, b.resolve(p.getFileName().toString()), StandardCopyOption.REPLACE_EXISTING); } }
  /** For each thread a folder with all modules, and their names. To copy them for each model took most of the time of this check. */
  static final ThreadLocal<Path> FOLDER = new ThreadLocal<>(); static final Set<String> modules = new HashSet<>(); static final List<Path> folders = Collections.synchronizedList(new ArrayList<>());
  static Path folder(Path models) throws IOException { Path d = FOLDER.get(); if (d == null) { d = Files.createTempDirectory("rel"); folders.add(d); copy(models, d, MODULES); FOLDER.set(d); } return d; }
  static final Pattern MODULES = Pattern.compile(".*\\.(tla|class)");
  /** Only the modules stay. */
  static void clean(Path d) { File[] l = d.toFile().listFiles(); if (l != null) for (File g : l) if (!modules.contains(g.getName())) kill(g); }
  static void kill(File f) { File[] l = f.listFiles(); if (l != null) for (File g : l) kill(g); f.delete(); }

  /** The lines that do not depend on the time, the machine or the folder. */
  static List<String> plain(String text, String dir) {
    List<String> l = new ArrayList<>();
    for (String s : text.replace("\r\n", "\n").split("\n", -1)) {
      if (s.matches("(Progress\\(|Checking temporal properties|Finished checking temporal|Running |Starting\\.\\.\\.|Finished in|TLC2 Version|\tat |Warning: Please run the Java|\\(Use the -nowarning|\\s*\\.\\.\\. \\d+ more).*")) continue;
      s = s.replace(dir, "DIR").replaceAll("^Parsing file .*?([^\\\\/ ]+\\.tla).*", "Parsing file $1").replaceAll("^(Loading .* operator override from )file:.*/([^/ ]+\\.class)", "$1$2").replaceAll("20\\d\\d-\\d\\d-\\d\\d \\d\\d:\\d\\d:\\d\\d", "TIME").replaceAll("\\d\\d-\\d\\d-\\d\\d-\\d\\d-\\d\\d-\\d\\d(\\.\\d+)?", "STAMP").replaceAll("[\\d,]+(\\.\\d+)?\\s*(ms|s/min|ds/min)", "N $2").replaceAll("_TTrace_\\d+", "_TTrace_N").replaceAll("__DebuggerExpr__\\d+", "__DebuggerExpr__N");
      l.add(s);
    }
    // Java lists the methods of a class in any order, and TLC says a line for each that stands for an operator: lines of that kind that follow each other are sorted.
    for (int i = 0; i < l.size(); ) { int j = i; while (j < l.size() && l.get(j).matches("Loading .* operator override from .*")) j++; Collections.sort(l.subList(i, j)); i = Math.max(j, i + 1); }
    return l;
  }

  /** The program out of the archive, after all that a user would do first. */
  static Path unpacked(String from, String version, Path out) throws Exception {
    int[] code = new int[1];
    boolean far = from.startsWith("https://");
    String zip = far ? from.substring(from.lastIndexOf('/') + 1) : Path.of(from).getFileName().toString();

    // As the README says it. If the file is here already, without the download.
    Path program = null;
    String model = "---- MODULE MySpec ----\nEXTENDS Naturals\nVARIABLE x\nInit == x = 0\nNext == x < 5 /\\ x' = x + 1\n====\n";
    for (String shell : new String[] {"powershell", "pwsh", "cmd"}) {
      Path d = Files.createTempDirectory("release");
      if (!far) Files.copy(Path.of(from), d.resolve(zip));
      Files.writeString(d.resolve("MySpec.tla"), model);
      Files.writeString(d.resolve("MySpec.cfg"), "INIT Init\nNEXT Next\nCHECK_DEADLOCK FALSE\n");
      List<String> line = new ArrayList<>(List.of("tar -xf " + zip, ".\\stla\\stla tlc MySpec"));
      if (far) line.add(0, "curl.exe -LO " + from);
      String t = "";
      for (String s : line) t += shell.equals("cmd") ? run(d, 300, code, "cmd", "/c", s) : run(d, 300, code, shell, "-NoProfile", "-Command", s + "; exit $LASTEXITCODE");
      Files.writeString(out.resolve("readme-" + shell + ".txt"), t, BYTES);
      say(code[0] == 0 && t.contains("6 states generated, 6 distinct states found, 0 states left on queue."), "the commands of the README in " + shell + ", exit code " + code[0]);
      program = d.resolve("stla").resolve("stla.exe");
      if (shell.equals("cmd") && Files.exists(d.resolve(zip))) System.out.println(zip + ": " + Files.size(d.resolve(zip)) + " bytes, SHA-256 " + HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(d.resolve(zip)))));
    }
    if (!Files.exists(program)) { say(false, "there is no stla\\stla.exe in the archive"); System.exit(1); }
    List<String> there = new ArrayList<>();
    try (var s = Files.walk(program.getParent())) { s.filter(Files::isRegularFile).forEach(p -> there.add(p.getFileName().toString())); }
    Collections.sort(there);
    say(there.containsAll(List.of("LICENSE", "README.md", "stla.exe")) && there.size() == 14 && new File(program.getParent().toFile(), "licenses").list().length == 11, "what is in the archive: " + there);
    String said = run(program.getParent(), 30, code, program.toString(), "--version");
    say(code[0] == 0 && said.contains("elease " + version + " "), "the version: " + said.trim().replaceAll("\\s+", " "));
    // In the place of java, with the words of a script.
    Path java = Files.createDirectories(program.getParent().resolveSibling("java").resolve("bin")).resolve("java.exe");
    Files.copy(program, java);
    String t = run(java.getParent().getParent().getParent(), 60, code, java.toString(), "-XX:+UseParallelGC", "-cp", "tla2tools.jar;other.jar", "tlc2.TLC", "-workers", "2", "MySpec");
    say(code[0] == 0 && t.contains("6 distinct states found, 0 states left on queue."), "a copy with the name java.exe, exit code " + code[0]);
    return program;
  }

  public static void main(String[] a) {
    Thread end = new Thread(() -> { try { for (int i = 1; i <= 9; i++) { Thread.sleep(5 * 60000L); System.out.println(where()); } } catch (InterruptedException e) { return; } System.out.println("THIS ARCHIVE MUST NOT BE PUBLISHED: not through after 45 minutes"); System.out.flush(); Runtime.getRuntime().halt(1); });
    end.setDaemon(true);
    end.start();
    try { check(a); } catch (Throwable e) { e.printStackTrace(System.out); System.out.println("THIS ARCHIVE MUST NOT BE PUBLISHED: the check itself failed"); System.exit(1); }
  }

  static void check(String[] a) throws Exception {
    Path models = Path.of(a[2]).toAbsolutePath(), answers = Path.of(a[3]).toAbsolutePath(), out = Path.of(a[4]).toAbsolutePath();
    Files.createDirectories(out);
    Path exe = a[0].endsWith(".zip") ? unpacked(a[0], a[1], out) : Path.of(a[0]).toAbsolutePath();
    ExecutorService x = Executors.newFixedThreadPool(a.length > 5 ? Integer.parseInt(a[5]) : 4);
    Map<String, Future<String>> f = new TreeMap<>();
    Set<String> without = new TreeSet<>();
    try (var s = Files.list(models)) { for (Path p : (Iterable<Path>) s::iterator) if (Files.isRegularFile(p) && MODULES.matcher(p.getFileName().toString()).matches()) modules.add(p.getFileName().toString()); }
    try (var s = Files.list(models)) {
      for (Path p : (Iterable<Path>) s.filter(q -> q.toString().endsWith(".cfg"))::iterator) {
        String n = p.getFileName().toString().replace(".cfg", "");
        if (n.equals("RecDeep")) continue;
        if (!Files.exists(answers.resolve(n + ".end")) || Files.readAllLines(answers.resolve(n + ".end"), BYTES).get(1).equals("LATE")) { without.add(n); continue; }
        f.put(n, x.submit(() -> {
          Path d = folder(models); running.put(n, System.nanoTime()); String said = "the check failed"; // a class of the user's own stands beside the module
          try { return said = judged(exe, p, n, d, answers, out); } finally { running.remove(n); through.incrementAndGet(); if (said != null) synchronized (Release.class) { System.out.println("  " + n + ": " + said.split("\n")[0]); } clean(d); }
        }));
      }
    }
    all = f.size();
    int same = 0;
    for (var e : f.entrySet()) {
      String r;
      try { r = e.getValue().get(); } catch (ExecutionException z) { r = "the check failed: " + z.getCause(); }
      if (r == null) same++; else say(false, e.getKey() + ": " + r);
    }
    if (!without.isEmpty()) System.out.println("without an answer from Java, not looked at: " + String.join(" ", without));
    x.shutdown(); for (Path d : folders) kill(d.toFile());
    say(same == f.size() && same > 0, same + " of " + f.size() + " models as TLC in Java on Windows");
    System.out.println(bad == 0 ? "This archive is right." : "THIS ARCHIVE MUST NOT BE PUBLISHED: " + bad + " wrong");
    System.exit(bad == 0 ? 0 : 1);
  }

  /** Null if the program says the same for this model as TLC in Java did, and ends in time; else what is different. */
  static String judged(Path exe, Path p, String n, Path d, Path answers, Path out) throws Exception {
    Files.copy(p, d.resolve(n + ".cfg"));
    int[] c = new int[1];
    // The options that the answers were made with.
    String[] words = Files.readAllLines(answers.resolve(n + ".end"), BYTES).get(0).split(" ");
    // The estimate of TLC's probability costs time, so the program only prints it if somebody asks.
    List<String> l = new ArrayList<>(List.of(exe.toString(), "-XX:+UseSerialGC", "-Xmx1g", "-Xss8m", "-Dstla.compile.estimate=true"));
    l.addAll(List.of(words));
    List<String> head = Files.readAllLines(answers.resolve(n + ".end"), BYTES);
    int limit = LIMIT; for (String h : head) if (h.matches("ms \\d+")) limit = Math.max(limit, (int) (4 * Long.parseLong(h.substring(3)) / 1000));
    String o = run(d, limit, c, l.toArray(new String[0]));
    Files.writeString(out.resolve(n + ".txt"), o, BYTES);
    int want = Integer.parseInt(head.get(1).replaceAll("[^-0-9]", ""));
    if (c[0] == Integer.MIN_VALUE) return "not through after " + limit + " seconds";
    if ((c[0] & 255) != (want & 255)) return "exit code " + c[0] + " and not " + want;
    List<String> u = plain(Files.readString(answers.resolve(n + ".out"), BYTES), head.get(2).substring(3)), v = plain(o, d.toString());
    for (int i = 0; i < Math.max(u.size(), v.size()); i++) { String q = i < u.size() ? u.get(i) : "(end)", r = i < v.size() ? v.get(i) : "(end)"; if (!q.equals(r)) return "line " + (i + 1) + " is\n    " + r + "\n  and not\n    " + q; }
    Files.delete(out.resolve(n + ".txt"));
    return null;
  }
}
