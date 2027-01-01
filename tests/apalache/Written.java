import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.regex.*;
import java.util.stream.*;

/**
 * Apalache's own command line tests, against the output that is written beside them: no original and no OCaml is needed, so this is what a release can run.
 *
 * `java [-Djobs=16] tests/apalache/Written.java APALACHE PROGRAM [WORD...]`. APALACHE is a checkout of Apalache v0.63.0, whose `test/tla/cli-integration-tests.md` has blocks of commands (`$ ...`) with what they print, `...` for any lines, and `[12]` for an exit code. With WORDs only the blocks whose title or commands have one of them.
 *
 * Each block runs in a copy of the directory with the specifications and in a home of its own, where all blocks before it under the same heading have run. Left out is what Apalache itself skips, and what asks for cvc5, which the port does not have, with all that comes behind it under the same heading. Colours do not count. Three blocks run Apalache's `script/explorer.py`, which needs Python with `requests`; without it they are left out, and the last line says so.
 */
public class Written {
  record Step(String line, List<String> want, String exit) {}
  record Block(int no, String title, List<Step> steps) {}
  /** The port stands for Java 21, and Apalache's script only has an argument for newer versions. What is written there was made with one of these. */
  static final String NEWER = "# JVM compatibility args: --sun-misc-unsafe-memory-access=allow", OLDER = "# JVM compatibility args:";
  static Path specs, scripts, program, base; static final long LIMIT = Long.getLong("limit", 900);

  static List<Block> blocks() throws IOException {
    List<Block> r = new ArrayList<>(); String title = ""; boolean in = false, skip = false; List<Step> steps = null; String line = null; List<String> want = null;
    for (String l : Files.readAllLines(specs.resolve("cli-integration-tests.md"))) {
      if (!in) { if (l.startsWith("#")) { title = l.replaceFirst("^#+ *", ""); skip = false; } if (l.contains("$MDX skip")) skip = true; if (l.startsWith("```sh")) { in = true; steps = new ArrayList<>(); line = null; } continue; }
      if (l.startsWith("```")) { if (line != null) steps.add(step(line, want)); if (!skip) r.add(new Block(r.size(), title, steps)); in = false; skip = false; continue; }
      if (l.startsWith("$ ")) { if (line != null) steps.add(step(line, want)); line = l.substring(2); want = new ArrayList<>(); }
      else if (line != null && want.isEmpty() && line.stripTrailing().endsWith("\\")) line = line.stripTrailing().replaceFirst("\\\\$", "") + " " + l.replaceFirst("^\\s*>\\s?", "").strip();
      else if (line != null) want.add(l.equals(NEWER) ? OLDER : l);
    }
    return r;
  }
  static Step step(String line, List<String> want) { String e = "0"; int n = want.size(); if (n > 0 && want.get(n - 1).matches("\\[\\d+\\]")) { e = want.get(n - 1).replaceAll("\\D", ""); want = want.subList(0, n - 1); } return new Step(line, want, e); }
  /** Whether the lines are what is written: `...` stands for any lines, blanks at the end and empty lines at both ends do not count. */
  static boolean fits(List<String> w, List<String> g) {
    boolean[][] ok = new boolean[w.size() + 1][g.size() + 1]; ok[w.size()][g.size()] = true;
    for (int i = w.size() - 1; i >= 0; i--) for (int k = g.size(); k >= 0; k--) ok[i][k] = w.get(i).strip().equals("...") ? ok[i + 1][k] || k < g.size() && ok[i][k + 1] : k < g.size() && w.get(i).stripTrailing().equals(g.get(k).stripTrailing()) && ok[i + 1][k + 1];
    return ok[0][0];
  }
  static List<String> trim(List<String> l) { int a = 0, b = l.size(); while (a < b && l.get(a).isBlank()) a++; while (b > a && l.get(b - 1).isBlank()) b--; return l.subList(a, b); }
  static void copy(Path from, Path to) throws IOException { try (Stream<Path> s = Files.walk(from)) { for (Path x : (Iterable<Path>) s::iterator) { Path t = to.resolve(from.relativize(x).toString()); if (Files.isDirectory(x)) Files.createDirectories(t); else Files.copy(x, t); } } }
  static void clean(Path p) throws IOException { try (Stream<Path> s = Files.walk(p)) { for (Path x : s.sorted(Comparator.reverseOrder()).toList()) Files.deleteIfExists(x); } }

  /** What is wrong, or an empty text. */
  static String run(Block b, List<Block> before) throws Exception {
    Path w = Files.createTempDirectory(base, "b"), d = w.resolve("test/tla"), bin = Files.createDirectories(w.resolve("bin")), home = Files.createDirectories(w.resolve("home")); copy(specs, d); copy(scripts, w.resolve("script"));
    Path x = bin.resolve("apalache-mc"); Files.writeString(x, "#!/bin/sh\nexec '" + program + "' \"$@\"\n"); x.toFile().setExecutable(true); StringBuilder bad = new StringBuilder();
    for (Block o : before) for (Step s : o.steps) one(s, d, bin, home);
    for (Step s : b.steps) { String[] r = one(s, d, bin, home); List<String> got = trim(r[1].replaceAll("\u001b\\[\\d+m", "").lines().toList()); if (!r[0].equals(s.exit)) bad.append("\n    $ ").append(s.line).append("\n      exit ").append(r[0]).append(", and ").append(s.exit).append(" is written"); if (!fits(trim(s.want), got)) { bad.append("\n    $ ").append(s.line).append("\n      written: ").append(String.join(" | ", s.want)).append("\n      printed: ").append(String.join(" | ", got)); } }
    clean(w); return bad.toString();
  }
  static String[] one(Step s, Path d, Path bin, Path home) throws Exception {
    Path out = Files.createTempFile(base, "o", ""); ProcessBuilder p = new ProcessBuilder("sh", "-c", s.line).directory(d.toFile()).redirectErrorStream(true).redirectOutput(out.toFile()).redirectInput(new File("/dev/null"));
    Map<String, String> e = p.environment(); e.keySet().removeIf(k -> !Set.of("PATH", "LANG", "JAVA_HOME").contains(k)); e.put("PATH", bin + ":" + System.getenv("PATH")); e.put("HOME", home.toString()); e.put("JVM_ARGS", "-Duser.home=" + home); e.put("TMPDIR", Files.createDirectories(home.resolve("tmp")).toString());
    Process q = p.start(); boolean done = q.waitFor(LIMIT, TimeUnit.SECONDS); if (!done) { q.descendants().forEach(ProcessHandle::destroyForcibly); q.destroyForcibly().waitFor(); } String t = new String(Files.readAllBytes(out), StandardCharsets.UTF_8); Files.delete(out); return new String[] {done ? "" + q.exitValue() : "no end in " + LIMIT + " s", t};
  }

  public static void main(String[] a) throws Exception {
    specs = Path.of(a[0]).toAbsolutePath().resolve("test/tla"); scripts = specs.resolve("../../script").normalize(); program = Path.of(a[1]).toAbsolutePath(); base = Files.createTempDirectory("written"); List<String> words = Arrays.asList(a).subList(2, a.length); List<Block> all = blocks(); int cvc = 0, python = 0, steps = 0, wrong = 0; boolean requests = new ProcessBuilder("python3", "-c", "import requests").redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.DISCARD).start().waitFor() == 0; Map<Block, Future<String>> f = new LinkedHashMap<>(); long t = System.nanoTime();
    try (ExecutorService x = Executors.newFixedThreadPool(Integer.getInteger("jobs", Math.max(1, Runtime.getRuntime().availableProcessors() / 4)))) {
      for (Block b : all) {
        if (all.stream().anyMatch(o -> o.no <= b.no && o.title.equals(b.title) && o.steps.stream().anyMatch(s -> s.line.contains("cvc5")))) { cvc++; continue; } if (!requests && b.steps.stream().anyMatch(s -> s.line.contains("explorer.py"))) { python++; continue; } if (!words.isEmpty() && words.stream().noneMatch(w -> b.title.contains(w) || b.steps.stream().anyMatch(s -> s.line.contains(w)))) continue;
        List<Block> before = all.stream().filter(o -> o.no < b.no && o.title.equals(b.title)).toList(); f.put(b, x.submit(() -> run(b, before)));
      }
      for (Map.Entry<Block, Future<String>> e : f.entrySet()) { String r = e.getValue().get(); steps += e.getKey().steps.size(); if (!r.isEmpty()) { wrong++; System.out.println("WRONG " + e.getKey().no + " \"" + e.getKey().title + "\"" + r); } }
    } finally { clean(base); }
    System.out.printf(Locale.ROOT, "%d blocks with %d commands, %d wrong; %d left out because of cvc5, %d because Python has no `requests`; %.0f s%n", f.size(), steps, wrong, cvc, python, (System.nanoTime() - t) / 1e9); System.exit(wrong == 0 && f.size() > 0 ? 0 : 1);
  }
}
