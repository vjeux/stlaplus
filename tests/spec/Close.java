import java.nio.file.*; import java.util.*; import java.util.concurrent.*; import java.util.regex.*; import java.util.stream.*;
/**
 * Several errors that lie close to each other in the order of one worker, behind thousands of states: an invariant that is violated, a deadlock, an implied action, and something that can't be worked out. With several workers the first next states come in the order of one, and what is behind them in any order
 * (`-Dstla.compile.crew.first=N`). So the limit stands a few hundred or thousand next states in front of the first error here. What has to be so in each run: TLC works out everything again at the end and finds as many states and next states (`-Dstla.compile.proof=true`), a run with an error says so, and one without has the numbers of one worker.
 * What only is so mostly: the error and the length of its trace are those of one worker. This says how often, and in how many models several workers have searched in any order: without that a round proves nothing.
 * With `-Dnear=true` there are always two errors, close to each other, and the limit is right in front of them. There the order still is the one of one worker, so the first one has to come first (`Crew.until`). It shows with small pieces: with `-Dstla.compile.crew.piece=1`, `=2` and `=4`, 80 of 2,400 models reported the other one before there were places, and none does now.
 *
 * `java tests/spec/Close.java PROGRAM SEED COUNT [OPTION...]`: for example with `-Dstla.compile.crew.piece=2`, or with `-Dstla.compile.crew.least=8 -Dstla.compile.crew.piece=4 -Dstla.compile.crew.end=15 -Dstla.compile.crew.first=1` for many short phases from the first state on; with `-Dstla.compile.crew.while=20000` they measure how fast they are, and only then a worker takes a part of a piece. `-Djobs=8`, `-Dworkers=8`, `-Dlimit=60` (seconds for a run). `-Dkeep=FOLDER` keeps the models that are wrong.
 */
public class Close {
  record Model(String tla, String cfg) { }
  /** Two errors in the same level, not far from each other, and the limit is right in front of the first one. */ private static final boolean NEAR = Boolean.getBoolean("near");
  private static Model model(long seed) {
    Random r = new Random(seed * 7919 + 3); int[] sizes = {90, 140, 200}; int w = sizes[r.nextInt(3)], h = sizes[r.nextInt(3)], keys = 5 + r.nextInt(8), errors = NEAR ? 2 : new int[] {2, 2, 3, 1, 0}[r.nextInt(5)];
    List<String> steps = new ArrayList<>(List.of("Right == x < " + w + " /\\ x' = x + 1 /\\ k' \\in {k, (k + 1) % " + keys + "} /\\ y' = y", "Up == y < " + h + " /\\ y' = y + 1 /\\ UNCHANGED <<x, k>>",
      "Turn == k' = (k + " + (1 + r.nextInt(3)) + ") % " + keys + " /\\ (x + y) % " + (2 + r.nextInt(4)) + " # 1 /\\ UNCHANGED <<x, y>>"));
    if (r.nextInt(2) == 0) steps.add("Jump == x > 3 /\\ x' = x - 3 /\\ y < " + (h - 2) + " /\\ y' = y + 2 /\\ k' = k"); if (r.nextInt(5) < 2) steps.add("Many == x = " + r.nextInt(w / 2) + " /\\ k' \\in 0.." + (keys - 1) + " /\\ UNCHANGED <<x, y>>");
    List<String> kinds = new ArrayList<>(NEAR ? List.of("invariant", "deadlock", "step") : List.of("invariant", "deadlock", "fails", "step")), holds = new ArrayList<>(List.of("x <= " + w)), goes = new ArrayList<>(List.of("TRUE")), fails = new ArrayList<>(), step = new ArrayList<>(List.of("TRUE")); Collections.shuffle(kinds, r);
    int depth = (int) ((.35 + .45 * r.nextDouble()) * (w + h)); boolean dead = false;
    for (int i = 0, last = 0; i < errors; i++) {
      int d = NEAR ? depth : Math.max(1, depth + new int[] {0, 0, 0, 1, 1, -1}[r.nextInt(6)]), low = Math.max(0, d - h), x = NEAR && i > 0 ? Math.min(Math.min(w, d), last + 1 + r.nextInt(12)) : low + r.nextInt(Math.min(w, d) - low + 1), k = r.nextInt(keys); last = x; String at = "x = " + x + " /\\ y = " + (d - x) + " /\\ k = " + k;
      switch (kinds.get(i)) { case "invariant" -> holds.add("~(" + at + ")"); case "deadlock" -> { goes.add("~(" + at + ")"); dead = true; } case "fails" -> fails.add("(" + at + ")"); default -> step.add("~(" + at + " /\\ (x' # x \\/ y' # y))"); }
    }
    String names = steps.stream().map(s -> s.substring(0, s.indexOf(' '))).collect(Collectors.joining(" \\/ "));
    return new Model("---- MODULE Close ----\nEXTENDS Integers, Sequences\nVARIABLES x, y, k\nvars == <<x, y, k>>\n" + String.join("\n", steps) + "\nInit == x = 0 /\\ y = 0 /\\ k = 0\nNext == " + String.join(" /\\ ", goes) + (fails.isEmpty() ? "" : " /\\ (" + String.join(" \\/ ", fails) + " => Head(<<>>) = 1)") + " /\\ (" + names + ")\nInv == "
      + String.join(" /\\ ", holds) + "\nStep == [][" + String.join(" /\\ ", step) + "]_vars\nSpec == Init /\\ [][Next]_vars\n====\n", "SPECIFICATION Spec\nINVARIANT Inv\nPROPERTY Step\n" + (dead ? "" : "CHECK_DEADLOCK FALSE\n"));
  }
  /** The exit code, the first error, the length of its trace; the numbers of states; whether several workers have searched in any order; and what the program says about itself. */
  record End(int code, String error, long trace, String numbers, boolean free, String own) { boolean as(End e) { return code == e.code && error.equals(e.error) && trace == e.trace; } }
  private static End run(String program, Model m, int workers, List<String> options) throws Exception {
    Path d = Files.createTempDirectory("close"); try {
      Files.writeString(d.resolve("Close.tla"), m.tla); Files.writeString(d.resolve("Close.cfg"), m.cfg); Path o = d.resolve("out"), c = d.resolve("count"); List<String> l = new ArrayList<>(List.of(program)); l.addAll(options);
      l.addAll(List.of("-Dstla.compile.count=" + c, "tlc2.TLC", "-workers", "" + workers, "-fp", "1", "-seed", "1", "-noTE", "-metadir", d.resolve("states").toString(), "Close"));
      Process p = new ProcessBuilder(l).directory(d.toFile()).redirectErrorStream(true).redirectOutput(o.toFile()).start(); if (!p.waitFor(Integer.getInteger("limit", 60), TimeUnit.SECONDS)) { p.destroyForcibly().waitFor(); return new End(-1, "too long", 0, "", false, "too long"); }
      String s = Files.readString(o); Matcher n = Pattern.compile("^(\\d+ states generated, \\d+ distinct states found)", Pattern.MULTILINE).matcher(s); String numbers = ""; while (n.find()) numbers = n.group(1);
      return new End(p.exitValue(), s.lines().filter(x -> x.startsWith("Error: ") && !x.startsWith("Error: The behavior")).findFirst().orElse(""), s.lines().filter(x -> x.matches("State \\d+: .*")).count(), numbers, Files.exists(c) && Files.readString(c).contains("crew of " + workers + ", "),
        s.lines().filter(x -> x.contains("IllegalState") || x.contains("stla.spec.")).findFirst().orElse(""));
    } finally { try (Stream<Path> z = Files.walk(d)) { for (Path x : z.sorted(Comparator.reverseOrder()).toList()) Files.delete(x); } }
  }
  public static void main(String[] a) throws Exception {
    String program = Path.of(a[0]).toAbsolutePath().toString(), keep = System.getProperty("keep"); long seed = Long.parseLong(a[1]); int count = Integer.parseInt(a[2]), workers = Integer.getInteger("workers", 8); List<String> options = List.of(a).subList(3, a.length); boolean own = options.stream().anyMatch(o -> o.contains("crew.first="));
    ExecutorService x = Executors.newFixedThreadPool(Integer.getInteger("jobs", 8)); List<Future<String>> f = new ArrayList<>(); int[] free = {0};
    for (int i = 0; i < count; i++) {
      long s = seed * 1000003L + i; f.add(x.submit(() -> {
        Model m = model(s); End one = run(program, m, 1, List.of()); long all = one.numbers.isEmpty() ? 0 : Long.parseLong(one.numbers.substring(0, one.numbers.indexOf(' '))); List<String> l = new ArrayList<>(options); l.add("-Dstla.compile.proof=true"); if (options.stream().noneMatch(o -> o.contains("crew.while="))) l.add("-Dstla.compile.crew.while=0");
        if (!own) l.add("-Dstla.compile.crew.first=" + Math.max(1, all - (NEAR ? 100 + new Random(s).nextInt(400) : new int[] {200, 1000, 3000, 8000}[new Random(s).nextInt(4)]))); End e = run(program, m, workers, l); synchronized (free) { if (e.free) free[0]++; }
        boolean wrong = !e.own.isEmpty() || (e.code == 0) != (one.code == 0) || e.code == 0 && !e.numbers.equals(one.numbers); if (!wrong) return e.as(one) ? "the same" : "another of the errors, or another trace";
        if (keep != null) { Path d = Files.createDirectories(Path.of(keep, "" + s)); Files.writeString(d.resolve("Close.tla"), m.tla); Files.writeString(d.resolve("Close.cfg"), m.cfg); } System.out.println("WRONG " + s + ": one worker " + one + ", " + workers + " workers " + e); return "WRONG";
      }));
    }
    Map<String, Integer> all = new TreeMap<>(); for (Future<String> g : f) all.merge(g.get(), 1, Integer::sum); x.shutdown(); System.out.println(count + " models, " + workers + " workers: " + all + "; several have searched in any order in " + free[0]); if (all.containsKey("WRONG")) System.exit(1);
  }
}
