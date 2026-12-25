import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.regex.*;
import java.util.stream.*;

/**
 * Stops JAR CLASSES LIBRARY DIR SPEC SECONDS...: the compiler inside of Java's TLC (see InJava) is stopped by a time limit and writes a checkpoint. Java's
 * TLC goes on from there, and its end has to be the one of a run without a stop. The model needs more states than fit into the time limits.
 */
public class Stops {
  static final Pattern N = Pattern.compile("(\\d+) distinct states found, (\\d+) states left"), D = Pattern.compile("depth of the complete state graph search is (\\d+)");
  static String counts(String s) { Matcher m = N.matcher(s); String r = ""; while (m.find()) r = m.group(1) + " distinct, " + m.group(2) + " left"; m = D.matcher(s); while (m.find()) r += ", depth " + m.group(1); return r; }
  static Object[] run(Path dir, List<String> cmd) throws Exception { Path o = Files.createTempFile("stops", ".txt"); int e = new ProcessBuilder(cmd).directory(dir.toFile()).redirectErrorStream(true).redirectOutput(o.toFile()).start().waitFor(); String s = Files.readString(o, java.nio.charset.StandardCharsets.ISO_8859_1); Files.delete(o); return new Object[] {e, s}; }
  static void clear(Path p) throws Exception { if (Files.exists(p)) try (Stream<Path> w = Files.walk(p)) { w.sorted(Comparator.reverseOrder()).forEach(x -> x.toFile().delete()); } }
  public static void main(String[] a) throws Exception {
    Path dir = Path.of(a[3]), t = Files.createTempDirectory("stops"); String java = System.getProperty("java.home") + "/bin/java"; int bad = 0;
    List<String> plain = List.of(java, "-Xmx4g", "-Xss16m", "-cp", a[0], "tlc2.TLC", "-fp", "1", "-seed", "1", "-noTE", "-metadir", t + "/full", a[4]); Object[] full = run(dir, plain); String want = counts((String) full[1]);
    System.out.println("without a stop: " + want);
    for (int i = 5; i < a.length; i++) {
      Path m = t.resolve("m" + i), r = t.resolve("r" + i);
      Object[] x = run(dir, List.of(java, "-Xmx4g", "-Xss16m", "-Dstla.compile=true", "-Dtlc2.TLC.stopAfter=" + a[i], "-cp", a[1] + ":" + a[0], "InJava", a[2], "-fp", "1", "-seed", "1", "-workers", "1", "-noTE", "-checkpoint", "1", "-metadir", m.toString(), a[4]));
      Path st; try (Stream<Path> w = Files.list(m)) { st = w.filter(Files::isDirectory).findFirst().orElse(null); } catch (NoSuchFileException e) { st = null; }
      if (st == null || !Files.exists(st.resolve("queue.chkpt"))) { System.out.println(a[i] + " s: it came to its end before"); continue; }
      Object[] y = run(dir, List.of(java, "-Xmx4g", "-Xss16m", "-cp", a[0], "tlc2.TLC", "-fp", "1", "-seed", "1", "-noTE", "-recover", st.toString(), "-metadir", r.toString(), a[4])); boolean ok = counts((String) y[1]).equals(want) && y[0].equals(full[0]); if (!ok) bad++;
      System.out.println(a[i] + " s: " + counts((String) x[1]) + ", then " + counts((String) y[1]) + (ok ? "" : "  DIFFERENT")); clear(m); clear(r);
    }
    clear(t); System.out.println(bad + " different"); System.exit(bad == 0 ? 0 : 1);
  }
}
