import java.nio.file.*; import java.util.*; import java.util.concurrent.*; import java.util.stream.*;
/**
 * HowOften JAR PROGRAM[,PROGRAM...] DIR TIMES [OPTION...]: how often each model in DIR ends in which way, with Java's TLC and with each PROGRAM: the path of sTLA+, or a directory with the classes of the compiler and `libmachine.so` (see `InJava`). With several workers it depends on the timing which error TLC reports first, whether another one comes behind it, and with which exit code it ends (see `Turns`). So one run says nothing, and the
 * shares are compared instead. An end is the exit code and the first line of each error, in order. OPTION goes to all programs.
 *
 * A model runs with the numbers of workers that it has in a line `\* workers: 2 4`, else with 4 and 8. For each of them the output has some lines if the most common end of a program is another one than TLC's, or if the shares are more than half apart: that is half the sum of all differences, so 0 for equal shares and 1 if no end comes in both. `-Dall=true` shows all of
 * them. "new" stands behind a program that had an end which TLC never had.
 * The last lines have the sums, one for each program. The exit code is 1 if a model ends in one way in at least nine of ten runs of TLC, and in at most half of those of PROGRAM.
 *
 * With `-Djobs=N` there are N runs at a time, 8 without it. Other work on the machine changes the shares, of TLC as well.
 */
public class HowOften {
  static String end(int code, String text) {
    List<String> l = new ArrayList<>(); for (String s : text.split("\n")) if (s.startsWith("Error: ") && !s.startsWith("Error: The behavior") && !s.startsWith("Error: The following behavior") && !s.startsWith("Error: TLC threw")) { s = s.substring(7).replaceAll("\\d+", "#"); l.add(s.length() > 48 ? s.substring(0, 48) : s); } return code + " " + String.join("; ", l);
  }
  static String run(List<String> c, Path dir, String name, int workers) throws Exception {
    Path t = Files.createTempDirectory("howoften"); try {
      List<String> a = new ArrayList<>(c); a.addAll(List.of("-workers", "" + workers, "-fp", "1", "-seed", "1", "-noTE", "-metadir", t.resolve("states").toString(), name)); Path o = t.resolve("out");
      Process p = new ProcessBuilder(a).directory(dir.toFile()).redirectErrorStream(true).redirectOutput(o.toFile()).start(); if (!p.waitFor(120, TimeUnit.SECONDS)) { p.destroyForcibly().waitFor(); return "too late"; } return end(p.exitValue(), Files.readString(o, java.nio.charset.StandardCharsets.ISO_8859_1));
    } finally { try (Stream<Path> w = Files.walk(t)) { w.sorted(Comparator.reverseOrder()).forEach(x -> x.toFile().delete()); } }
  }
  static String most(Map<String, Integer> m) { return m.entrySet().stream().max(Map.Entry.comparingByValue()).get().getKey(); }
  static String show(Map<String, Integer> m) { return m.entrySet().stream().sorted(Map.Entry.<String, Integer>comparingByValue().reversed()).map(e -> e.getValue() + " times " + e.getKey()).collect(Collectors.joining(", ")); }
  public static void main(String[] a) throws Exception {
    Path dir = Path.of(a[2]).toAbsolutePath(); int times = Integer.parseInt(a[3]); String jvm = System.getProperty("java.home") + "/bin/java"; List<String> who = new ArrayList<>(List.of("TLC")), options = Arrays.asList(a).subList(4, a.length); List<List<String>> runs = new ArrayList<>(List.of(List.of(jvm, "-XX:+UseParallelGC", "-cp", a[0], "tlc2.TLC")));
    for (String p : a[1].split(",")) { List<String> c = new ArrayList<>(); if (Files.isDirectory(Path.of(p))) { c.addAll(List.of(jvm, "-XX:+UseParallelGC", "-Dstla.compile=true")); c.addAll(options); c.addAll(List.of("-cp", p + java.io.File.pathSeparator + a[0], "InJava", p + "/libmachine.so")); } else { c.add(p); c.addAll(options); c.add("tlc2.TLC"); } runs.add(c); who.add(Path.of(p).getFileName().toString()); }
    List<String> names; try (Stream<Path> s = Files.list(dir)) { names = s.map(p -> p.getFileName().toString()).filter(n -> n.endsWith(".cfg")).map(n -> n.substring(0, n.length() - 4)).sorted().toList(); }
    ExecutorService x = Executors.newFixedThreadPool(Integer.getInteger("jobs", 8)); Map<String, List<List<Future<String>>>> all = new LinkedHashMap<>();
    for (String n : names) { String w = Files.readAllLines(dir.resolve(n + ".tla")).stream().filter(l -> l.startsWith("\\* workers: ")).map(l -> l.substring(12).trim()).findFirst().orElse("4 8"); for (String k : System.getProperty("workers", w).split(" ")) { List<List<Future<String>>> l = new ArrayList<>(); for (List<String> r : runs) l.add(new ArrayList<>()); all.put(n + ", " + k + " workers", l); } }
    // In turns, so that other work on the machine meets all of them.
    for (int i = 0; i < times; i++) for (var e : all.entrySet()) { String[] k = e.getKey().split("[ ,]+"); for (int j = 0; j < runs.size(); j++) { List<String> c = runs.get(j); e.getValue().get(j).add(x.submit(() -> run(c, dir, k[0], Integer.parseInt(k[1])))); } }
    int n = runs.size(), wrong = 0; int[] same = new int[n], bad = new int[n], fresh = new int[n]; double[] far = new double[n];
    for (var e : all.entrySet()) {
      List<Map<String, Integer>> m = new ArrayList<>(); for (List<Future<String>> l : e.getValue()) { Map<String, Integer> c = new TreeMap<>(); for (Future<String> f : l) c.merge(f.get(), 1, Integer::sum); m.add(c); }
      Map<String, Integer> p = m.get(0); String top = most(p); boolean show = Boolean.getBoolean("all"); StringBuilder b = new StringBuilder(e.getKey() + ":\n  TLC: " + show(p));
      for (int j = 1; j < n; j++) {
        Map<String, Integer> q = m.get(j); Set<String> ends = new TreeSet<>(p.keySet()); ends.addAll(q.keySet()); double d = 0; for (String s : ends) d += Math.abs(p.getOrDefault(s, 0) - q.getOrDefault(s, 0)) / 2. / times; far[j] += d; boolean eq = p.getOrDefault(most(q), 0).equals(p.get(top)), no = p.get(top) >= .9 * times && q.getOrDefault(top, 0) <= .5 * times, more = !p.keySet().containsAll(q.keySet());
        if (eq) same[j]++; if (no) bad[j]++; if (more) fresh[j]++; show |= !eq || d > .5; b.append(String.format("%n  %s: %s; %.2f apart%s%s", who.get(j), show(q), d, more ? ", new" : "", no ? ", WRONG" : ""));
      }
      if (show) System.out.println(b);
    }
    x.shutdown(); System.out.println(all.size() + " models and numbers of workers, " + times + " times each"); for (int j = 1; j < n; j++) { wrong += bad[j]; System.out.printf("%s: %d have TLC's most common end, the shares are %.3f apart, %d have an end that TLC never had, %d are wrong%n", who.get(j), same[j], far[j] / Math.max(1, all.size()), fresh[j], bad[j]); } System.exit(wrong > 0 ? 1 : 0);
  }
}
