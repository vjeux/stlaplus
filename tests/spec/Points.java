import java.io.File;
import java.util.*;
import tlc2.TLCGlobals;
import tlc2.tool.ModelChecker;

/**
 * Points LIBRARY MODULE STATES WORKERS TIMES SEED [OPTIONS]: checkpoints of a search that has STATES states at the end, each written at a random moment by a process that ends at once, as if somebody had killed it. Then TLC goes on from there, without
 * the compiler for specifications. It has to find all states. `java -cp CLASSES Points tests/spec/found/... `; the options, separated by commas, are for the first process.
 *
 * With `-Dpoints.on=true` the first process is not ended: it writes its checkpoint and goes on until the model comes to its end with an error. STATES are then those that TLC has found by that time. Going on from the checkpoint, TLC has to end with the same exit code, the same
 * error and the same trace, and it has to have found as many states: what the program leaves out of the files after an error must not touch the checkpoint before it.
 *
 * A search can also end while its checkpoint is written, and then some of its files are missing. That happens without the compiler, too, and counts as a run without a checkpoint.
 */
public class Points {
  public static void main(String[] a) throws Throwable {
    if (a[0].equals("write")) { write(a); return; }
    int states = Integer.parseInt(a[2]), times = Integer.parseInt(a[4]), all = 0, none = 0, lost = 0; Random r = new Random(Long.parseLong(a[5])); File spec = new File(a[1]); String name = spec.getName().replace(".tla", "");
    boolean on = Boolean.getBoolean("points.on");
    for (int i = 0; i < times; i++) {
      File d = java.nio.file.Files.createTempDirectory("points").toFile(); int at = states * (5 + r.nextInt(90)) / 100;
      List<String> l = new ArrayList<>(List.of(java(), "-XX:TieredStopAtLevel=1", "-Xss16m", "-Dpoints.at=" + at, "-Dpoints.on=" + on)); if (a.length > 6) l.addAll(List.of(a[6].split(","))); l.addAll(List.of("-cp", System.getProperty("java.class.path"), "Points", "write", new File(a[0]).getAbsolutePath()));
      int x = run(l, spec, name, a[3], new File(d, "a"), new File(d, "out"), null); File[] f = new File(d, "a").listFiles();
      String first = on ? end(new File(d, "out")) : "";
      if (f == null || f.length == 0 || (on ? x == 78 || x == 79 : x != 77) || !new File(f[0], "queue.chkpt").exists() || !new File(f[0], name + "-0.chkpt").exists()) none++; else {
        int y = x; x = run(new ArrayList<>(List.of(java(), "-XX:TieredStopAtLevel=1", "-Xss16m", "-Dstla.compile=false", "-cp", System.getProperty("java.class.path"), "tlc2.TLC")), spec, name, a[3], new File(d, "b"), new File(d, "out"), f[0]);
        String o = java.nio.file.Files.readString(new File(d, "out").toPath()); if (on ? x == y && end(new File(d, "out")).equals(first) && o.contains(states + " distinct states found") : o.contains(states + " distinct states found, 0 states left")) all++; else { lost++; System.out.println("asked at " + at + ": exit " + x + "\n" + o.lines().filter(s -> s.contains("states") || s.contains("rror") || s.contains("xception")).reduce("", (p, q) -> p + "  " + q + "\n")); }
      }
      delete(d);
    }
    System.out.println(times + " runs: " + all + (on ? " with the same end, " : " with all states, ") + none + " without a checkpoint, " + lost + " WRONG"); if (lost > 0) System.exit(1);
  }
  /** The error, the trace, and how many states were found and wait. */
  private static String end(File f) throws Exception { return java.nio.file.Files.readString(f.toPath(), java.nio.charset.StandardCharsets.ISO_8859_1).lines().filter(s -> s.startsWith("Error") || s.startsWith("State ") || s.startsWith("/\\") || s.contains(" distinct states found") && !s.startsWith("Progress") && !s.contains("Checking")).map(s -> s.replaceAll("^\\d+ states generated, ", "")).reduce("", (x, y) -> x + y + "\n"); }
  private static String java() { return System.getProperty("java.home") + "/bin/java"; }
  private static int run(List<String> l, File spec, String name, String workers, File meta, File out, File from) throws Exception {
    l.addAll(List.of("-noTE", "-fp", "1", "-seed", "1", "-workers", workers, "-metadir", meta.getPath())); if (from != null) l.addAll(List.of("-recover", from.getPath())); l.add(name);
    return new ProcessBuilder(l).directory(spec.getAbsoluteFile().getParentFile()).redirectErrorStream(true).redirectOutput(out).start().waitFor();
  }
  private static void delete(File d) { File[] l = d.listFiles(); if (l != null) for (File f : l) delete(f); d.delete(); }

  /** The first process: a second thread does what TLC's main thread does for a checkpoint, as soon as there are enough states. */
  private static void write(String[] a) throws Throwable {
    System.load(a[1]); long at = Long.getLong("points.at");
    Thread t = new Thread(() -> {
      try {
        while (true) {
          Thread.onSpinWait(); if (!(TLCGlobals.mainChecker instanceof ModelChecker)) continue; ModelChecker m = (ModelChecker) TLCGlobals.mainChecker; long n; try { n = m.getDistinctStatesGenerated(); } catch (NullPointerException e) { continue; }
          if (n < at) continue; TLCGlobals.forceChkpt(); m.doPeriodicWork(); if (Boolean.getBoolean("points.on")) return; Runtime.getRuntime().halt(new File(m.metadir, "queue.chkpt").exists() ? 77 : 78);
        }
      } catch (Throwable e) { Runtime.getRuntime().halt(79); }
    });
    t.setDaemon(true); t.start(); tlc2.TLC.main(Arrays.copyOfRange(a, 2, a.length));
  }
}
