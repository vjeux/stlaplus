import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.regex.*;
import java.util.stream.*;

/**
 * `java -Djobs=N Untimely.java JAR PROGRAM "HEAPS" MODEL...`: whether the store ends as late with collections that leave out what is old as with those that go through everything (`-Xwhole`). After one of the first kind, objects that nobody needs any more still count as alive. Whoever took that number for the memory
 * that is left would end the store too early, and TLC's evaluator would have to do the rest: the results are the same then, only the time is not. So this compares how many states the store has done by code when it ended for the first time, and at the end, one worker, with heaps of so many megabytes. It may be more, because
 * whoever asks for a collection gets a new one, and `-Xwhole` can have an old number. It may be a twentieth less: when a collection comes depends on the time, too.
 */
public class Untimely {
  static String run(String program, String jar, String heap, boolean whole, Path f) throws Exception {
    String n = f.getFileName().toString().replace(".tla", ""); Path d = Files.createTempDirectory("untimely"); for (String x : new String[] {".tla", ".cfg"}) Files.copy(f.resolveSibling(n + x), d.resolve(n + x));
    Path c = d.resolve("count"); List<String> l = new ArrayList<>(List.of(program)); if (whole) l.add("-Xwhole"); l.addAll(List.of("-Xmx" + heap + "m", "-Dstla.compile.count=" + c, "-cp", jar, "tlc2.TLC", "-workers", "1", "-fp", "1", "-seed", "1", "-deadlock", "-noTE", "-metadir", d.resolve("m").toString(), n));
    Process p = new ProcessBuilder(l).directory(d.toFile()).redirectErrorStream(true).redirectOutput(d.resolve("out").toFile()).start(); String r = p.waitFor(300, TimeUnit.SECONDS) ? "exit " + p.exitValue() : "no end"; if (p.isAlive()) p.destroyForcibly().waitFor();
    if (Files.exists(c)) for (String s : Files.readAllLines(c)) { Matcher m = Pattern.compile("^(?:once more: after|total:) (\\d+) (?:states )?by code").matcher(s); if (m.find()) r += ", " + m.group(1); }
    try (Stream<Path> w = Files.walk(d)) { w.sorted(Comparator.reverseOrder()).forEach(y -> y.toFile().delete()); } return r;
  }
  public static void main(String[] a) throws Exception {
    ExecutorService x = Executors.newFixedThreadPool(Integer.getInteger("jobs", 4)); Map<String, List<Future<String>>> all = new LinkedHashMap<>(); int bad = 0, more = 0;
    for (int i = 3; i < a.length; i++) for (String h : a[2].trim().split(" +")) { Path f = Path.of(a[i]); all.put(f.getFileName() + ", " + h + " MB", List.of(x.submit(() -> run(a[1], a[0], h, false, f)), x.submit(() -> run(a[1], a[0], h, true, f)))); }
    for (String k : all.keySet()) { String s = all.get(k).get(0).get(), w = all.get(k).get(1).get(); if (s.split(", ").length > 2) more++; String[] p = s.split(", "), q = w.split(", "); boolean ok = p[0].equals(q[0]) && p.length > 1 && q.length > 1 && Long.parseLong(p[1]) >= Long.parseLong(q[1]) * .95 && Long.parseLong(p[p.length - 1]) >= Long.parseLong(q[q.length - 1]) * .95;
      if (!ok) bad++; if (!ok || Boolean.getBoolean("all")) System.out.println(k + ": " + s + ", and with -Xwhole " + w + (ok ? "" : ": LESS")); }
    x.shutdown(); System.out.println(all.size() + " pairs, " + more + " with more than one store, " + bad + " with less"); if (bad > 0) System.exit(1);
  }
}
