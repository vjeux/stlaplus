import java.nio.file.*; import java.util.*; import java.util.concurrent.*; import java.util.stream.*;
/**
 * Worked CLASSES DIR [COUNT]: runs the models of a directory twice, as they are and with `-Dstla.plain=false`, where SANY makes nodes for all parts of a tuple, a set or a record at once (`tla2sany.parser.Plain`). TLC has to print the same, and has to have counted as many expressions. That number only decides when the compiler begins, so a mistake in it makes a run slower or faster, and no other test shows it. Here TLC's evaluator does everything: with the compiler, somebody else has asked for most of these values before.
 * With `-Dstla.plain.check=true`: no file may be read twice if it has no error. For specifications from `compare/Data.java DIR COUNT FIRST typed`. -Djar=tla2tools.jar has the other classes of TLC, -Djobs=N.
 */
public class Worked {
  /** -Dswitch=NAME=ON:OFF: another property, and what it is the first and the second time. */
  static final String[] HOW = System.getProperty("switch", "stla.plain=true:false").split("[=:]"); static final String SWITCH = HOW[0], ON = HOW[1], OFF = HOW[2];
  /** Exit code, all lines without times and places, and how many expressions were counted. */
  static String[] run(String[] a, Path d, String m, boolean plain) throws Exception {
    Path t = Files.createTempDirectory("worked"), o = t.resolve("out"), k = t.resolve("count");
    Process p = new ProcessBuilder(System.getProperty("java.home") + "/bin/java", "-XX:+UseSerialGC", "-XX:TieredStopAtLevel=1", "-Xmx1g", "-Xss16m", "-D" + SWITCH + "=" + (plain ? ON : OFF), "-Dstla.plain.check=true", "-Dstla.compile.count=" + k, "-cp", a[0] + ":" + System.getProperty("jar"), "tlc2.TLC",
        "-nowarning", "-workers", "1", "-fp", "1", "-seed", "1", "-noTE", "-metadir", t.resolve("m").toString(), m).directory(d.toFile()).redirectErrorStream(true).redirectOutput(o.toFile()).start(); boolean ok = p.waitFor(300, TimeUnit.SECONDS); if (!ok) p.destroyForcibly().waitFor();
    String text = Files.readAllLines(o, java.nio.charset.StandardCharsets.ISO_8859_1).stream().filter(l -> !l.matches("^(Parsing|Running|Starting|Finished|Computing|Semantic|Progress|TLC2 V|Computed).*")).map(l -> l.replaceAll(" at \\(?20[-0-9: ]+\\)?", "")).collect(Collectors.joining("\n"));
    String n = Files.exists(k) ? Files.readAllLines(k).stream().filter(l -> l.startsWith("work: ")).map(l -> l.replaceAll(" expressions.*", "").substring(6)).collect(Collectors.joining(" ")) : ""; try (Stream<Path> w = Files.walk(t)) { w.sorted(Comparator.reverseOrder()).forEach(x -> x.toFile().delete()); }
    return new String[] {ok ? "exit " + p.exitValue() : "too long", text, n};
  }
  public static void main(String[] a) throws Exception {
    if (System.getProperty("jar") == null) throw new IllegalArgumentException("-Djar=tla2tools.jar"); Path d = Path.of(a[1]).toAbsolutePath(); int most = a.length > 2 ? Integer.parseInt(a[2]) : Integer.MAX_VALUE, bad = 0, counted = 0; List<String> names;
    try (Stream<Path> w = Files.list(d)) { names = w.map(p -> p.getFileName().toString()).filter(x -> x.endsWith(".cfg")).map(x -> x.replace(".cfg", "")).sorted().limit(most).toList(); }
    ExecutorService x = Executors.newFixedThreadPool(Integer.getInteger("jobs", 8)); List<Future<String[][]>> f = new ArrayList<>(); for (String m : names) f.add(x.submit(() -> new String[][] {run(a, d, m, true), run(a, d, m, false)}));
    for (int i = 0; i < names.size(); i++) {
      String[][] r = f.get(i).get(); if (!r[1][2].isEmpty() && !r[1][2].equals("0")) counted++; if (Arrays.equals(r[0], r[1])) continue; bad++;
      System.out.println(names.get(i) + ": " + (!r[0][0].equals(r[1][0]) ? r[0][0] + ", with " + SWITCH + "=" + OFF + " " + r[1][0] : !r[0][1].equals(r[1][1]) ? "it doesn't print the same" : r[0][2] + " expressions, with " + SWITCH + "=" + OFF + " " + r[1][2]) + r[0][1].lines().filter(l -> l.contains("read once more for nothing")).findFirst().map(l -> ". A file was read twice for nothing").orElse(""));
    }
    x.shutdown(); System.out.println(names.size() + " models, " + bad + " different; in " + counted + " some expressions were counted"); if (bad > 0 || counted == 0) System.exit(1);
  }
}
