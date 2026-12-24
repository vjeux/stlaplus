import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import java.util.regex.*;
import java.util.stream.*;

/**
 * Runs the TLA+ tools and sTLA+ on the same input and compares everything they print, their exit codes, and all files
 * that they write.
 *
 * <pre>
 * java Compare.java --java JAVA --jar tla2tools.jar --port stla --out DIR [--jobs N] [--timeout S] [--only REGEX] [--heap 8g]
 *      [--lib DIRS] [--java-option O]... [--port-option O]... [--arg A]... SUITE DIR...
 * </pre>
 *
 * Suites: `sany`, `xml`, `pcal`, `tex`, `fmt` take every module below the directories, `tlc` every configuration file
 * with a module of the same name, and `examples` the models that the manifests of the TLA+ examples list.
 * `junit` runs the test classes in DIR/test, DIR being a copy of the tools' directory where they may write; `--jar` is then
 * the whole class path. Only the lines about tests are compared.
 * `lines` takes files with command lines, one per line and without quotes; each runs in a copy of the directory that the file is in.
 * What Java printed is kept in DIR/java and used again. Differences are in DIR/diff.
 */
public final class Compare {
  static final class Case {
    String name;
    Path root, dir; // what to copy, and where to run
    String main;
    List<String> options = new ArrayList<>(), args = new ArrayList<>();
    boolean junit;
  }
  static final class Run { String text, all; double seconds; boolean late; }

  static String java, jar, port, lib = "";
  static Path out;
  static String heap = "8g";
  static int jobs = 8, timeout = 120;
  static Pattern only = Pattern.compile("");
  static final List<String> javaOptions = new ArrayList<>(), portOptions = new ArrayList<>(), extra = new ArrayList<>();
  static boolean both = true, details;

  public static void main(String[] a) throws Exception {
    int i = 0;
    for (; i < a.length && a[i].startsWith("--"); i++) {
      switch (a[i]) {
        case "--java": java = a[++i]; break;
        case "--jar": jar = a[++i]; break;
        case "--port": port = a[++i]; break;
        case "--out": out = Paths.get(a[++i]).toAbsolutePath(); break;
        case "--heap": heap = a[++i]; break;
      case "--jobs": jobs = Integer.parseInt(a[++i]); break;
        case "--timeout": timeout = Integer.parseInt(a[++i]); break;
        case "--only": only = Pattern.compile(a[++i]); break;
        case "--lib": lib = a[++i]; break;
        case "--java-option": javaOptions.add(a[++i]); break;
        case "--port-option": portOptions.add(a[++i]); break;
        case "--arg": extra.add(a[++i]); break;
        case "--details": details = true; break;
        default: throw new IllegalArgumentException(a[i]);
      }
    }
    String suite = a[i++];
    List<Case> cases = new ArrayList<>();
    for (; i < a.length; i++) {
      Path d = Paths.get(a[i]).toAbsolutePath().normalize();
      if (suite.equals("examples")) examples(d, cases); else if (suite.equals("lines")) lines(d, cases); else if (suite.equals("junit")) tests(d, cases); else modules(suite, d, cases);
    }
    cases.removeIf(c -> !only.matcher(c.name).find());
    for (String d : new String[] {"java", "port", "diff", "work"}) Files.createDirectories(out.resolve(d));
    AtomicInteger same = new AtomicInteger(), other = new AtomicInteger(), skipped = new AtomicInteger(), idle = new AtomicInteger();
    double[] sum = new double[2];
    List<String> bad = Collections.synchronizedList(new ArrayList<>());
    // Tests of trace specifications need what other tests write, so they come after all of those.
    for (boolean second : new boolean[] {false, true}) {
    ExecutorService x = Executors.newFixedThreadPool(jobs);
    List<Future<?>> all = new ArrayList<>();
    for (Case c : cases) if (c.name.endsWith("_TTraceTest") == second) all.add(x.submit(() -> {
      try {
        Run j = reference(c);
        if (j.late || j.text.contains("java.lang.OutOfMemoryError")) { skipped.incrementAndGet(); return; } // how much a JVM needs is its own business
        Run p = run(c, false);
        String diff = p.late ? "sTLA+ needed more than " + limit(j) + " s\n" : diff(normal(j.text), normal(p.text));
        Path f = out.resolve("diff").resolve(c.name + ".txt");
        Files.writeString(out.resolve("port").resolve(c.name + ".txt"), p.all != null ? p.all : p.text);
        synchronized (sum) { sum[0] += j.seconds; sum[1] += p.seconds; }
        if (details) System.out.printf("%8.2f %8.2f %s%n", j.seconds, p.seconds, c.name);
        if (diff.isEmpty() && c.junit && !j.text.contains("passed ") && !j.text.contains("FAILED ")) idle.incrementAndGet();
        if (diff.isEmpty()) { same.incrementAndGet(); Files.deleteIfExists(f); } else { other.incrementAndGet(); bad.add(c.name); Files.writeString(f, diff); }
      } catch (Throwable e) { bad.add(c.name + ": " + e); e.printStackTrace(); } // also when a file is too large for the memory
    }));
    for (Future<?> f : all) f.get();
    x.shutdown();
    }
    if (idle.get() > 0) System.out.println(idle.get() + " of the classes that are the same have no test that ran");
    Collections.sort(bad);
    for (String b : bad) System.out.println("DIFFERENT " + b);
    System.out.printf("%s: %d the same, %d different, %d skipped because Java took too long or ran out of memory; Java %.0f s, sTLA+ %.0f s%n", suite, same.get(), other.get(), skipped.get(), sum[0], sum[1]);
  }

  // -------------------------------------------------------------- cases

  static String id(Path base, Path f) { return base.getFileName() + "_" + base.relativize(f).toString().replaceAll("[^A-Za-z0-9._-]", "_"); }

  static void modules(String suite, Path base, List<Case> out) throws IOException {
    List<Path> files;
    try (Stream<Path> s = Files.walk(base)) { files = s.filter(Files::isRegularFile).sorted().collect(Collectors.toList()); }
    for (Path f : files) {
      String n = f.getFileName().toString();
      if (n.contains("_TTrace_")) continue;
      Case c = new Case();
      c.root = c.dir = f.getParent();
      if (suite.equals("tlc")) {
        if (!n.endsWith(".cfg")) continue;
        String m = n.substring(0, n.length() - 4);
        Path t = f.resolveSibling(m + ".tla");
        if (!Files.exists(t)) continue;
        c.main = "tlc2.TLC";
        c.args.addAll(List.of("-workers", "1", "-fp", "0", "-seed", "1", "-lncheck", "final")); // otherwise it also checks after some time
        c.args.addAll(extra);
        c.args.add(m);
        c.name = "tlc_" + id(base, f);
      } else {
        if (!n.endsWith(".tla")) continue;
        c.name = suite + "_" + id(base, f);
        String text = Files.readString(f, StandardCharsets.ISO_8859_1);
        switch (suite) {
          case "sany": c.main = "tla2sany.SANY"; break;
          case "xml": c.main = "tla2sany.xml.XMLExporter"; break;
          case "pcal": if (!text.contains("--algorithm") && !text.contains("--fair")) continue; c.main = "pcal.trans"; break;
          case "tex": c.main = "tla2tex.TLA"; break;
          case "fmt": c.main = "formatter.Main"; break;
          default: throw new IllegalArgumentException(suite);
        }
        c.args.addAll(extra);
        c.args.add(n);
      }
      out.add(c);
    }
  }

  static void lines(Path file, List<Case> out) throws IOException {
    int n = 0;
    for (String l : Files.readAllLines(file)) {
      if (l.isBlank() || l.startsWith("#")) continue;
      List<String> w = new ArrayList<>(Arrays.asList(l.trim().split("\\s+")));
      Case c = new Case();
      c.root = c.dir = file.getParent();
      while (w.get(0).startsWith("-")) c.options.add(w.remove(0));
      c.main = w.remove(0);
      // Without these TLC takes random numbers.
      if (c.main.equals("tlc2.TLC") && !w.isEmpty() && !w.get(w.size() - 1).startsWith("-")) for (String o : new String[] {"-fp", "-seed"}) if (!w.contains(o)) c.args.addAll(List.of(o, "1"));
      c.args.addAll(w);
      c.name = String.format("line%03d_", n++) + l.trim().replaceAll("[^A-Za-z0-9.-]+", "_");
      if (c.name.length() > 120) c.name = c.name.substring(0, 120);
      out.add(c);
    }
  }

  static void tests(Path base, List<Case> out) throws IOException {
    Path src = base.resolve("test");
    List<Path> files;
    try (Stream<Path> s = Files.walk(src)) { files = s.filter(f -> f.toString().endsWith(".java")).sorted().collect(Collectors.toList()); }
    for (Path f : files) {
      String t = Files.readString(f, StandardCharsets.ISO_8859_1), n = src.relativize(f).toString().replace(".java", "").replace('/', '.'), simple = n.substring(n.lastIndexOf('.') + 1);
      if (!Pattern.compile("public (?:final )?class " + simple + "\\b").matcher(t).find() || !t.contains("@Test") && !t.contains("extends TestCase") && !Pattern.compile("extends \\w*Test").matcher(t).find()) continue;
      Case c = new Case();
      c.junit = true;
      c.root = c.dir = base;
      c.main = "org.junit.runner.JUnitCore";
      c.name = n;
      c.options.addAll(List.of("-ea", "-Dbasedir=.", "-Dtlc2.tool.fp.FPSet.impl=tlc2.tool.fp.OffHeapDiskFPSet", "-Dutil.FileUtil.milliseconds=true", "-Dtlc2.overrides.TLCOverrides=tlc2.overrides.TLCOverrides:tlc2.overrides.TLCTestOverrides"));
      c.args.add(n);
      out.add(c);
    }
  }

  /** The models in the manifests. Only what is needed of JSON: these files are written by a script, one entry per line. */
  static void examples(Path base, List<Case> out) throws IOException {
    List<Path> files;
    try (Stream<Path> s = Files.walk(base.resolve("specifications"))) { files = s.filter(p -> p.endsWith("manifest.json")).sorted().collect(Collectors.toList()); }
    Pattern path = Pattern.compile("\"path\": \"([^\"]+)\""), features = Pattern.compile("\"features\": \\[([^]]*)\\]"), count = Pattern.compile("\"traceCount\": (\\d+)");
    for (Path f : files) {
      String s = Files.readString(f), module = "", feats = "";
      Matcher m = Pattern.compile("\"path\": \"[^\"]+\\.tla\"|\"features\": \\[[^]]*\\]|\\{\\s*\"path\": \"[^\"]+\\.cfg\"[^}]*(?:\\{[^}]*\\}[^}]*)?(?:\\{[^}]*\\}[^}]*)?\\}").matcher(s);
      while (m.find()) {
        String t = m.group();
        if (t.startsWith("\"path\"")) { Matcher q = path.matcher(t); q.find(); module = q.group(1); feats = ""; continue; }
        if (t.startsWith("\"features\"")) { Matcher q = features.matcher(t); q.find(); feats = q.group(1); continue; }
        if (t.contains("\"symbolic\"")) continue;
        Matcher q = path.matcher(t);
        q.find();
        Case c = new Case();
        Path mod = base.resolve(module), cfg = base.resolve(q.group(1));
        c.root = f.getParent();
        c.dir = mod.getParent();
        c.main = "tlc2.TLC";
        if (feats.contains("action composition")) c.options.add("-Dtlc2.tool.impl.Tool.cdot=true");
        c.args.addAll(List.of("-workers", "1", "-fp", "0", "-seed", "1", "-lncheck", "final"));
        Matcher k = count.matcher(t);
        if (k.find()) c.args.addAll(List.of("-simulate", "num=" + k.group(1))); else if (t.contains("\"generate\"")) c.args.add("-generate");
        if (t.contains("ignore deadlock")) c.args.add("-deadlock");
        c.args.addAll(extra);
        c.args.addAll(List.of("-config", c.dir.relativize(cfg).toString(), mod.getFileName().toString()));
        c.name = "ex_" + base.resolve("specifications").relativize(cfg).toString().replaceAll("[^A-Za-z0-9._-]", "_");
        out.add(c);
      }
    }
  }

  // -------------------------------------------------------------- runs

  static int limit(Run j) { return (int) Math.max(60, j.seconds * 20); }

  static Run reference(Case c) throws Exception {
    String key = c.name + "-" + Integer.toHexString((c.options + " " + c.args + " " + lib + javaOptions).hashCode());
    Path f = out.resolve("java").resolve(key + ".txt");
    Run r;
    if (Files.exists(f)) {
      r = new Run();
      String s = Files.readString(f);
      int e = s.indexOf('\n');
      r.seconds = Double.parseDouble(s.substring(0, e));
      r.late = r.seconds < 0;
      r.text = s.substring(e + 1);
      return r;
    }
    r = run(c, true);
    Files.writeString(f, (r.late ? -1 : r.seconds) + "\n" + r.text);
    return r;
  }

  static Run run(Case c, boolean reference) throws Exception {
    Path work = Files.createTempDirectory(out.resolve("work"), "w");
    try {
      Path root = c.junit ? out.resolve(reference ? "java-tree" : "port-tree") : work.resolve("d");
      if (c.junit) synchronized (Compare.class) { if (!Files.exists(root)) copy(c.root, root); } else copy(c.root, root);
      Path dir = root.resolve(c.root.relativize(c.dir)), text = work.resolve("text");
      Map<String, String> before = c.junit ? Map.of() : files(root);
      List<String> l = new ArrayList<>();
      if (reference) { l.addAll(List.of(java, "-XX:+UseParallelGC", "-Xmx" + heap, "-Xss16m", "-XX:ParallelGCThreads=4", "-XX:CICompilerCount=3")); l.addAll(javaOptions); l.addAll(List.of("-cp", jar)); } else { l.addAll(List.of(port, "-Xmx" + heap, "-cp", jar)); l.addAll(portOptions); }
      if (!lib.isEmpty()) l.add("-DTLA-Library=" + lib);
      l.addAll(c.options);
      l.add(c.main);
      l.addAll(c.args);
      if (c.junit && Files.exists(dir.resolve("test-model"))) dir = dir.toRealPath();
      ProcessBuilder b = new ProcessBuilder(l).directory(dir.toFile()).redirectErrorStream(true).redirectOutput(text.toFile());
      long t = System.nanoTime();
      Process p = b.start();
      p.getOutputStream().close();
      Run r = new Run();
      int most = reference ? timeout : limit(reference(c));
      r.late = !p.waitFor(most, TimeUnit.SECONDS);
      if (r.late) { p.destroyForcibly(); p.waitFor(); }
      r.seconds = (System.nanoTime() - t) / 1e9;
      StringBuilder s = new StringBuilder(new String(Files.readAllBytes(text), StandardCharsets.UTF_8));
      s.append("\nexit code ").append(r.late ? -1 : p.exitValue()).append('\n');
      if (c.junit) {
        r.all = s.toString();
        r.text = Arrays.stream(r.all.split("\n")).filter(x -> x.matches("(passed|FAILED|ignored|not applicable) .*|\\d+ tests, .*|exit code .*|Exception in .*")).collect(Collectors.joining("\n")).replace(root.toString(), "DIR") + "\n";
        return r;
      }
      Map<String, String> after = files(root);
      for (Map.Entry<String, String> e : after.entrySet()) if (!e.getValue().equals(before.get(e.getKey()))) s.append("---- file ").append(e.getKey()).append('\n').append(e.getValue()).append('\n');
      for (String e : before.keySet()) if (!after.containsKey(e)) s.append("---- removed ").append(e).append('\n');
      r.text = s.toString().replace(root.toString(), "DIR");
      return r;
    } finally { delete(work); }
  }

  static Map<String, String> files(Path root) throws IOException {
    Map<String, String> m = new TreeMap<>();
    try (Stream<Path> s = Files.walk(root)) {
      for (Path p : s.filter(Files::isRegularFile).collect(Collectors.toList())) {
        byte[] b = Files.readAllBytes(p);
        if (b.length > 18 && b[0] == 31 && b[1] == -117) b = new java.util.zip.GZIPInputStream(new ByteArrayInputStream(b)).readAllBytes(); // any compressor will do
        String t = b.length > 20000000 ? "a file with " + b.length + " bytes" : new String(b, StandardCharsets.ISO_8859_1);
        m.put(root.relativize(p).toString(), t);
      }
    }
    return m;
  }
  static void copy(Path a, Path b) throws IOException {
    try (Stream<Path> s = Files.walk(a)) { for (Path p : s.collect(Collectors.toList())) { Path q = b.resolve(a.relativize(p).toString()); if (Files.isDirectory(p)) Files.createDirectories(q); else Files.copy(p, q); } }
  }
  static void delete(Path d) throws IOException { try (Stream<Path> s = Files.walk(d)) { for (Path p : s.sorted(Comparator.reverseOrder()).collect(Collectors.toList())) Files.delete(p); } }

  // -------------------------------------------------------------- what may differ

  static final String[][] RULES = {
      // where the standard modules come from
      {"\\((?:jar:)?file:[^)\\s]*?/tla2sany/StandardModules/", "(JAR/"},
      {"/tmp/tlc-\\d+/|/\\S*/resources/tla2sany/StandardModules/", "MODULES/"},
      {"(?:jar:)?file:\\S*?(?:tla2tools[^/]*\\.jar!/|resources/)", "JAR/"},
      {"/tmp/([a-z-]*)\\d{8,}/", "/tmp/$1N/"},
      // the machine
      {"with \\d+MB heap and \\d+MB offheap memory", "with N heap and N offheap memory"},
      {"\\[pid: \\d+\\]", "[pid: N]"},
      {"\\((Linux [^,]*), .*? 64bit", "($1, JAVA 64bit"},
      // TLC makes these files on a thread that it does not wait for when it stops early. The JVM needs longer for that than the port.
      {"---- file [^\\n]*_\\d+\\.fp\\n\\n", ""},
      {"(?m)^\\t(?:at|\\.\\.\\. \\d+ more).*\\n", ""}, // sTLA+ has no stack traces
      // time
      {"Total execution time: [\\d.]+ seconds", "Total execution time: N seconds"},
      {"TeX output [\\d.:]+", "TeX output TIME"},
      {"\\d+ [A-Z]{3} \\d{4} \\d\\d:\\d\\d", "TIME"},
      {"\\d{4}-\\d\\d-\\d\\d \\d\\d:\\d\\d:\\d\\d(?:\\.\\d+)?", "TIME"},
      {"(?:Mon|Tue|Wed|Thu|Fri|Sat|Sun) [A-Z][a-z]{2} \\d\\d \\d\\d:\\d\\d:\\d\\d [A-Z]+ \\d{4}", "DATE"},
      {"Finished in [0-9hmins ]+ at", "Finished in N at"},
      {"(?m)^@!@!@STARTMSG 2200:0 @!@!@\\n(?:Progress\\(.*\\n)?@!@!@ENDMSG 2200 @!@!@\\n", ""}, // progress with -tool
      {"(?m)^Progress\\(.*\\n", ""},
      {"(_Possible\\w*?_)\\d{13}\\b", "$1N"}, // names of modules that TLC makes
      {"\\([\\d,]+ s/min\\)", "(N s/min)"},
      {"\\([\\d,]+ ds/min\\)", "(N ds/min)"},
      {"_TTrace_\\d+", "_TTrace_N"},
      {"\\bstates/\\d\\d-\\d\\d-\\d\\d-\\d\\d-\\d\\d-\\d\\d(?:\\.\\d+)?", "states/TIME"},
      {"(?m)^Finished (.*) in [\\d.]+ ?m?s", "Finished $1 in N"},
  };
  static final Pattern[] FROM = Arrays.stream(RULES).map(r -> Pattern.compile(r[0])).toArray(Pattern[]::new);

  static String normal(String s) {
    for (int i = 0; i < RULES.length; i++) s = FROM[i].matcher(s).replaceAll(RULES[i][1]);
    return s;
  }

  /** The first places where the texts differ. */
  static String diff(String a, String b) {
    if (a.equals(b)) return "";
    String[] x = a.split("\n", -1), y = b.split("\n", -1);
    StringBuilder s = new StringBuilder();
    int i = 0, j = 0, shown = 0;
    while ((i < x.length || j < y.length) && shown < 200) {
      if (i < x.length && j < y.length && x[i].equals(y[j])) { i++; j++; continue; }
      // the nearest place where both go on in the same way
      int best = -1, di = 0, dj = 0;
      for (int d = 1; d < 400 && best < 0; d++) for (int k = 0; k <= d; k++) if (i + k < x.length && j + d - k < y.length && x[i + k].equals(y[j + d - k]) && !x[i + k].isEmpty()) { best = d; di = k; dj = d - k; break; }
      if (best < 0) { di = Math.min(20, x.length - i); dj = Math.min(20, y.length - j); shown = 1000; }
      s.append("@@ ").append(i + 1).append(' ').append(j + 1).append('\n');
      for (int k = 0; k < di; k++) s.append("- ").append(x[i + k]).append('\n');
      for (int k = 0; k < dj; k++) s.append("+ ").append(y[j + k]).append('\n');
      i += di; j += dj; shown += di + dj;
    }
    return s.toString();
  }
}
