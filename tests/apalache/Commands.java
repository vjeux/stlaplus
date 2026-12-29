import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.*;
import java.util.concurrent.*;
import java.util.regex.*;
import java.util.stream.*;

/**
 * Apalache's own command line tests with the original and with the port: the same exit code, the same output, and the same files.
 *
 * `java tests/apalache/Commands.java APALACHE ORIGINAL PROGRAM [WORD...]`. APALACHE is a checkout of Apalache v0.63.0, whose `test/tla/cli-integration-tests.md` has the commands. ORIGINAL is `bin/apalache-mc` of its release, PROGRAM the one from here. With WORDs only the commands that have one of them, or whose number it is.
 * `-Djobs=N`: so many at a time, each takes up to 3 GB with the original. `-Dkeep=DIR`: both outputs of those that differ.
 *
 * Each command runs in a copy of the directory with the specifications and in a home of its own (Java asks the system for the home and not HOME, so `JVM_ARGS` says it, too). Left out of the comparison is what is different in each run: times, dates, names of temporary directories, memory, how often Z3 has asked for some, and the lines `at ...` of Java's stack. What the tests expect does not count, only whether both say the same.
 * The solver can find another counterexample than the original if there is more than one, see `apalache/README.md`. So a command that differs runs a second time with both, and only counts if the original says the same twice.
 */
public class Commands {
  static Path specs, base, keep; static final long LIMIT = Long.getLong("limit", 300);
  record Command(int no, String title, String line) {}
  record Run(String exit, String text, SortedMap<String, String> files, double time) {}

  /** The lines that begin with `$ ` and start apalache-mc, with their next lines after a \ at the end. */
  static List<Command> commands() throws IOException {
    List<String> l = Files.readAllLines(specs.resolve("cli-integration-tests.md")); List<Command> r = new ArrayList<>(); String title = "";
    for (int i = 0; i < l.size(); i++) {
      if (l.get(i).startsWith("#")) title = l.get(i).replaceFirst("^#+ *", ""); if (!l.get(i).startsWith("$ ") || !l.get(i).contains("apalache-mc")) continue; String c = l.get(i).substring(2);
      for (int k = i + 1; c.stripTrailing().endsWith("\\") && k < l.size(); k++) { c = c.stripTrailing(); c = c.substring(0, c.length() - 1) + " " + l.get(k).replaceFirst("^\\s*>\\s?", ""); } r.add(new Command(r.size(), title, c));
    }
    return r;
  }
  static final String[][] SAME = {{"\\nFailed to find a usable hardware address from the network interfaces; using random bytes: [0-9a-f:]*", ""}, {"(# Tool home: )\\S*", "$1HOME"}, {"(# Package:   )\\S*/\\.\\./lib", "$1HOME/../lib"}, {"SANY[A-Za-z0-9]{10}\\b", "SANYX"}, {" *[IWED]@\\d\\d:\\d\\d:\\d\\d\\.\\d+", ""},
    {"\\d{4}-\\d\\d-\\d\\dT[\\d:_,.\\-]+", "DATE"}, {"build:? \\S+", "build"}, {"Total time.*|It took me.*|picocli.*", ""}, {"elapsed[^\\n]*", ""}, {"\\$\\$Lambda[^ )\\n]*", "LAMBDA"}, {"\\n\\s+at [^\\n]*", ""}, {"\\n\\s+\\.\\.\\. \\d+ more", ""}, {"(Created by Apalache on|\"timestamp\": ?|on) [^\\n\"]*20\\d\\d", "$1 DATE"},
    {"randomSeed=\\d+", "randomSeed"}, {"num allocs=\\d+", "num allocs"}, {"(max )?memory=[\\d.]+", "memory"}, {"kill: \\(\\d+\\)", "kill: (PID)"}};
  static String tidy(String s, Path d) { s = s.replace(d.toString(), "DIR").replace(d.getParent().toString(), "RUN"); for (String[] x : SAME) s = s.replaceAll(x[0], x[1]); return s; }
  static void copy(Path from, Path to) throws IOException { try (Stream<Path> s = Files.walk(from)) { for (Path x : s.toList()) { Path t = to.resolve(from.relativize(x).toString()); if (x.toString().contains("_apalache-out")) continue; if (Files.isDirectory(x)) Files.createDirectories(t); else Files.copy(x, t, LinkOption.NOFOLLOW_LINKS); } } }
  static void clean(Path p) throws IOException { try (Stream<Path> s = Files.walk(p)) { for (Path x : s.sorted(Comparator.reverseOrder()).toList()) Files.delete(x); } }

  static Run run(Command c, Path program) throws Exception {
    Path w = Files.createTempDirectory(base, "c"), d = w.resolve("tla"), bin = w.resolve("bin"), out = w.resolve("printed"); copy(specs, d); Files.createDirectories(bin); Files.createDirectories(w.resolve("home"));
    Path x = bin.resolve("apalache-mc"); Files.writeString(x, "#!/bin/sh\nexec '" + program + "' \"$@\"\n"); Files.setPosixFilePermissions(x, PosixFilePermissions.fromString("rwxr-xr-x"));
    ProcessBuilder b = new ProcessBuilder("sh", "-c", line(c)).directory(d.toFile()).redirectErrorStream(false).redirectOutput(out.toFile()).redirectError(w.resolve("errors").toFile()).redirectInput(ProcessBuilder.Redirect.from(new File("/dev/null")));
    b.environment().keySet().removeIf(k -> !Set.of("PATH", "JAVA_HOME", "LANG").contains(k)); b.environment().put("PATH", bin + ":" + System.getenv("PATH")); b.environment().put("HOME", w.resolve("home").toString()); b.environment().put("JVM_ARGS", "-Duser.home=" + w.resolve("home")); b.environment().put("OUT_DIR", "_apalache-out"); b.environment().put("TMPDIR", Files.createDirectories(w.resolve("tmp")).toString());
    long t = System.nanoTime(); Process p = b.start(); boolean done = p.waitFor(LIMIT, TimeUnit.SECONDS); if (!done) { p.descendants().forEach(ProcessHandle::destroyForcibly); p.destroyForcibly().waitFor(); } double s = (System.nanoTime() - t) / 1e9;
    // A test that starts a server ends its shell, and with the original Java goes on alone and keeps the port. All processes of this run have its directory in their command line.
    for (ProcessHandle h : ProcessHandle.allProcesses().filter(h -> !h.equals(ProcessHandle.current()) && h.info().commandLine().orElse("").contains(w.toString())).toList()) { h.destroyForcibly(); h.onExit().get(20, TimeUnit.SECONDS); }
    String text = tidy(read(out) + "\n=== errors\n" + read(w.resolve("errors")), d); SortedMap<String, String> f = new TreeMap<>(); Path o = d.resolve("_apalache-out");
    if (Files.exists(o)) try (Stream<Path> l = Files.walk(o)) { for (Path y : l.filter(Files::isRegularFile).toList()) { String n = y.getFileName().toString(); if (n.endsWith(".log") || n.equals("run.txt") || n.startsWith("log")) continue; f.put(tidy(d.relativize(y).toString(), d), tidy(read(y), d)); } }
    clean(w); return new Run(done ? "" + p.exitValue() : "late", text, f, s);
  }
  static String line(Command c) { return c.line; }
  static String read(Path p) throws IOException { return new String(Files.readAllBytes(p), StandardCharsets.UTF_8); }

  /** What is different, or an empty text. */
  static String difference(Run a, Run b) {
    if (!a.exit.equals(b.exit)) return "exit " + a.exit + " and " + b.exit; if (!a.text.equals(b.text)) return first(a.text, b.text); if (!a.files.keySet().equals(b.files.keySet())) return "files " + a.files.keySet() + " and " + b.files.keySet();
    for (String k : a.files.keySet()) if (!a.files.get(k).equals(b.files.get(k))) return k + ": " + first(a.files.get(k), b.files.get(k)); return "";
  }
  static String first(String a, String b) { String[] p = a.split("\n"), q = b.split("\n"); int k = 0; while (k < p.length && k < q.length && p[k].equals(q[k])) k++; return "line " + (k + 1) + ": " + (k < p.length ? p[k] : "(end)") + " <> " + (k < q.length ? q[k] : "(end)"); }

  public static void main(String[] a) throws Exception {
    specs = Path.of(a[0]).toAbsolutePath().resolve("test/tla"); Path original = Path.of(a[1]).toAbsolutePath(), program = Path.of(a[2]).toAbsolutePath(); base = Files.createTempDirectory("apalache").toRealPath(); keep = System.getProperty("keep") == null ? null : Files.createDirectories(Path.of(System.getProperty("keep")));
    List<String> words = Arrays.asList(a).subList(3, a.length); List<Command> todo = commands().stream().filter(c -> words.isEmpty() || words.stream().anyMatch(w -> w.equals("" + c.no) || c.line.contains(w))).toList(); int same = 0, own = 0; double ta = 0, tb = 0;
    try (ExecutorService x = Executors.newFixedThreadPool(Integer.getInteger("jobs", 4))) {
      List<Future<String[]>> f = new ArrayList<>(); for (Command c : todo) f.add(x.submit(() -> {
        Run o = run(c, original), p = run(c, program); String d = difference(o, p), twice = ""; if (!d.isEmpty()) { Run o2 = run(c, original); twice = difference(o, o2); if (difference(o2, p).isEmpty()) d = ""; }
        if (!d.isEmpty() && keep != null) { Files.writeString(keep.resolve(c.no + ".original"), o.exit + "\n" + o.text + o.files); Files.writeString(keep.resolve(c.no + ".port"), p.exit + "\n" + p.text + p.files); } return new String[] {d, twice, "" + o.time, "" + p.time};
      }));
      for (int i = 0; i < f.size(); i++) { String[] r = f.get(i).get(); ta += Double.parseDouble(r[2]); tb += Double.parseDouble(r[3]); Command c = todo.get(i); if (r[0].isEmpty()) same++; else { if (!r[1].isEmpty()) own++; System.out.println((r[1].isEmpty() ? "DIFFERENT " : "the original isn't the same twice, ") + c.no + " " + c.title + "\n  " + c.line + "\n  " + r[0]); } }
    }
    clean(base); System.out.printf(Locale.ROOT, "%d commands: %d the same, %d different, %d where the original isn't the same twice; the original took %.0f s, the program %.0f s%n", todo.size(), same, todo.size() - same - own, own, ta, tb); System.exit(same + own == todo.size() ? 0 : 1);
  }
}
