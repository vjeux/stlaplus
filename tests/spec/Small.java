import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.stream.*;

/**
 * `java -Djobs=N Small.java JAR PROGRAM "HEAPS" MODEL...`: models with many more states than there is memory for, with heaps of so many megabytes, one and four workers. The end has to be that of Java's TLC with enough memory: exit code, generated and distinct states. PROGRAM is the built one: in Java the
 * objects of TLC need more memory than here, and a heap that is full there shows nothing about this one.
 *
 * An option for tests can say that the memory is full (`-Dstla.compile.memory=N`), but then there still is some. Here there is none: whoever hands the states over to TLC has to get along with what is left in pieces between the others. `ManyWaitInLittleMemory` is for that: up to version 1.12.0 it ended with
 * "Java ran out of memory" for 16 to 24 MB and four workers. `-Doften=N`: each of them so many times.
 */
public class Small {
  record End(int exit, String states, String error) { }
  static End run(List<String> c, Path f) throws Exception {
    String n = f.getFileName().toString().replace(".tla", ""); Path d = Files.createTempDirectory("small"); for (String x : new String[] {".tla", ".cfg"}) Files.copy(f.resolveSibling(n + x), d.resolve(n + x)); List<String> l = new ArrayList<>(c); l.addAll(List.of("-fp", "1", "-seed", "1", "-noTE", "-metadir", "" + d.resolve("m"), n));
    Path o = d.resolve("out"); Process p = new ProcessBuilder(l).directory(d.toFile()).redirectErrorStream(true).redirectOutput(o.toFile()).start(); int x = -1; if (p.waitFor(300, TimeUnit.SECONDS)) x = p.exitValue(); else p.destroyForcibly().waitFor(); String s = Files.readString(o, java.nio.charset.StandardCharsets.ISO_8859_1);
    try (Stream<Path> w = Files.walk(d)) { w.sorted(Comparator.reverseOrder()).forEach(y -> y.toFile().delete()); }
    return new End(x, s.lines().filter(y -> y.contains(" states generated, ") && !y.startsWith("Progress")).reduce((u, v) -> v).orElse("").replaceAll(", [0-9]* states left.*", ""), s.lines().filter(y -> y.startsWith("Error")).findFirst().orElse(""));
  }
  public static void main(String[] a) throws Exception {
    int bad = 0, all = 0; ExecutorService x = Executors.newFixedThreadPool(Integer.getInteger("jobs", 4)); Map<String, Future<End>> f = new LinkedHashMap<>(), g = new HashMap<>();
    for (int i = 3; i < a.length; i++) {
      Path m = Path.of(a[i]); g.put(a[i], x.submit(() -> run(List.of(System.getProperty("java.home") + "/bin/java", "-XX:+UseParallelGC", "-cp", a[0], "tlc2.TLC", "-workers", "1"), m)));
      for (String h : a[2].trim().split(" +")) for (int k : new int[] {1, 4}) for (int j = 0; j < Integer.getInteger("often", 1); j++) f.put(a[i] + "\t" + h + " MB, " + k + " workers" + (j == 0 ? "" : ", once more " + j), x.submit(() -> run(List.of(a[1], "-Xmx" + h + "m", "-Dstla.compile.first=0", "tlc2.TLC", "-workers", "" + k), m)));
    }
    for (String s : f.keySet()) { String[] w = s.split("\t"); End t = g.get(w[0]).get(), e = f.get(s).get(); all++; if (t.exit != e.exit || !t.states.equals(e.states)) { bad++; System.out.println(Path.of(w[0]).getFileName() + ", " + w[1] + ": " + (e.exit < 0 ? "too long" : "exit " + e.exit + " " + e.states + " " + e.error) + " <> exit " + t.exit + " " + t.states); } }
    x.shutdown(); System.out.println(all + " runs, " + bad + " different"); if (bad > 0) System.exit(1);
  }
}
