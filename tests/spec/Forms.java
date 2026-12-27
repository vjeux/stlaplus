import java.nio.file.*; import java.util.*; import java.util.stream.*;
/**
 * Forms LIBRARY CLASSES DIR: whether the analysis before the search finds the forms that stand in the models of this directory, in lines like `\* form of x: 0..8`, and whether operators that use themselves become functions with the forms in lines like `\* function F: x 0..8 gives boolean`. A form that is too small or too wide only makes a run slower, so no other test sees it.
 * A line like `\* count: checked at the end, with a store` has to stand in the report that `-Dstla.compile.count` writes: what is given to TLC without need only takes longer, and nothing else shows it.
 * -Djar=tla2tools.jar has the other classes of TLC.
 */
public class Forms {
  public static void main(String[] a) throws Exception {
    String jar = System.getProperty("jar"); if (jar == null) throw new IllegalArgumentException("-Djar=tla2tools.jar"); Path d = Path.of(a[2]).toAbsolutePath(); List<String> names; int n = 0, bad = 0;
    try (Stream<Path> w = Files.list(d)) { names = w.map(p -> p.getFileName().toString()).filter(x -> x.endsWith(".cfg")).map(x -> x.replace(".cfg", "")).sorted().toList(); }
    for (String m : names) {
      List<String> want = Files.readString(d.resolve(m + ".tla")).lines().filter(l -> l.startsWith("\\* form of ") || l.startsWith("\\* function ") || l.startsWith("\\* no function ") || l.startsWith("\\* count: ")).map(l -> l.substring(3).trim()).toList(); if (want.isEmpty()) continue; Path t = Files.createTempDirectory("forms");
      Process p = new ProcessBuilder(System.getProperty("java.home") + "/bin/java", "-XX:+UseSerialGC", "-Xmx2g", "-Xss16m", "-Dstla.compile=true", "-Dstla.compile.after=5", "-Dstla.compile.shapes=true", "-Dstla.compile.count=" + t.resolve("count"), "-cp", a[1] + ":" + jar, "InJava", a[0], "-nowarning", "-workers", "1", "-noTE",
          "-metadir", t.toString(), m).directory(d.toFile()).redirectErrorStream(true).start(); List<String> out = new String(p.getInputStream().readAllBytes()).lines().map(String::trim).collect(Collectors.toList()); p.waitFor(); if (Files.exists(t.resolve("count"))) for (String l : Files.readAllLines(t.resolve("count"))) out.add("count: " + l.trim()); try (Stream<Path> w = Files.walk(t)) { w.sorted(Comparator.reverseOrder()).forEach(x -> x.toFile().delete()); }
      for (String l : want) { n++; if (!out.contains(l)) { bad++; String of = l.substring(0, l.indexOf(':') + 1); System.out.println(m + ": " + l + ", but the analysis says: " + out.stream().filter(x -> x.startsWith(of)).distinct().toList()); } }
    }
    System.out.println(n + " forms, " + bad + " others than written"); if (bad > 0 || n == 0) System.exit(1);
  }
}
