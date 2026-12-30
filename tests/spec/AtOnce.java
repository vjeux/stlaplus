import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.stream.*;

/**
 * With several workers, a small model that fails in its first states has to end at once. The program lets the others go on for a while before it reports an error (`spec/stla/spec/Turns.java`), and there are limits of 0.2 seconds for the case that somebody waits for something that never comes.
 * Nobody sees such a wait in what is printed, so this looks at the time: in 1.28.0 and 1.29.0 most runs of `ViolatedInTheSecondState` took 0.2 seconds in place of 0.01.
 *
 * `java tests/spec/AtOnce.java PROGRAM [tests/spec/atonce] [20]`: each model so many times with 2, 4 and 8 workers, without and with `-continue`, one run after the other. A run is late if it takes 0.15 seconds longer than the fastest one with one worker, where nobody waits for anybody: if all runs with several workers wait, they are all equally fast. One late run can come from the machine, so more than one in twenty is a mistake.
 */
public class AtOnce {
  static final int WORKERS[] = {2, 4, 8}; static final double LATE = .15;
  static double run(String program, Path dir, String name, int workers, boolean on) throws IOException, InterruptedException {
    Path t = Files.createTempDirectory("atonce"); List<String> c = new ArrayList<>(List.of(program, "tlc2.TLC")); if (on) c.add("-continue"); c.addAll(List.of("-workers", "" + workers, "-fp", "1", "-seed", "1", "-noTE", "-metadir", t.resolve("states").toString(), name));
    long b = System.nanoTime(); Process p = new ProcessBuilder(c).directory(dir.toFile()).redirectErrorStream(true).redirectOutput(t.resolve("out").toFile()).start(); if (!p.waitFor(60, TimeUnit.SECONDS)) p.destroyForcibly().waitFor(); double s = (System.nanoTime() - b) / 1e9;
    String o = Files.readString(t.resolve("out")); if (p.exitValue() == 0 && !on || !o.contains("Error:")) throw new IllegalStateException(name + " has to fail:\n" + o);
    try (Stream<Path> l = Files.walk(t)) { for (Path x : l.sorted(Comparator.reverseOrder()).toList()) Files.delete(x); } return s;
  }
  public static void main(String[] a) throws Exception {
    Path dir = Path.of(a.length > 1 ? a[1] : "tests/spec/atonce").toAbsolutePath(); int times = a.length > 2 ? Integer.parseInt(a[2]) : 20; String program = Path.of(a[0]).toAbsolutePath().toString(); List<String> names; int bad = 0, all = 0;
    try (Stream<Path> l = Files.list(dir)) { names = l.map(p -> p.getFileName().toString()).filter(n -> n.endsWith(".cfg")).map(n -> n.substring(0, n.length() - 4)).sorted().toList(); }
    for (String n : names) for (boolean on : new boolean[] {false, true}) {
      double[][] s = new double[WORKERS.length][times]; for (int k = 0; k < times; k++) for (int w = 0; w < WORKERS.length; w++) s[w][k] = run(program, dir, n, WORKERS[w], on); double best = Double.MAX_VALUE; for (int k = 0; k < times; k++) best = Math.min(best, run(program, dir, n, 1, on)); double limit = best + LATE;
      for (int w = 0; w < WORKERS.length; w++) { long late = Arrays.stream(s[w]).filter(x -> x > limit).count(); all++; if (late * 20 > times) { bad++; System.out.printf(Locale.ROOT, "%s, %d workers%s: LATE, %d of %d runs take more than %.2f s, the fastest one with one worker %.3f s%n", n, WORKERS[w], on ? ", -continue" : "", late, times, limit, best); } }
    }
    System.out.println(all + " models and numbers of workers, " + times + " runs each, " + bad + " late"); if (bad > 0) System.exit(1);
  }
}
