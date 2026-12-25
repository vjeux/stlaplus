import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.regex.*;

/**
 * `java Options FILE`: the options `-XX:` of the Java that runs this, for `resources/tables/options.txt`. Asks that Java for its list, for the ranges, and for each other word in
 * its library that looks like a name what it says to `-XX:+NAME`.
 *
 * One option in a line: name, type, kind and, where there is one, the range. Kinds: `p` for everybody, `d` diagnostic and `e` experimental (each needs an option before it), `v` only
 * in debug versions (the type is then `develop` or `notproduct`), `i` ignored with a warning (the type is the version in which it went), `o` and `w` work, with the warning behind it.
 */
public class Options {
  static final String HOME = System.getProperty("java.home"), JAVA = HOME + "/bin/java";
  static String run(String... a) throws Exception { List<String> c = new ArrayList<>(List.of(JAVA)); c.addAll(List.of(a)); Process p = new ProcessBuilder(c).redirectErrorStream(true).start(); String s = new String(p.getInputStream().readAllBytes(), "ISO-8859-1"); p.waitFor(); return s; }
  public static void main(String[] a) throws Exception {
    Map<String, String> all = new TreeMap<>();
    String[] unlock = {"-XX:+UnlockDiagnosticVMOptions", "-XX:+UnlockExperimentalVMOptions"};
    for (String l : run(unlock[0], unlock[1], "-XX:+PrintFlagsFinal", "-version").split("\n")) {
      Matcher m = Pattern.compile("^\\s*(\\w+) (\\w+)\\s+= .*\\{([^{}]*)\\} \\{[^{}]*\\}\\s*$").matcher(l);
      if (m.find()) all.put(m.group(2), m.group(1) + " " + (m.group(3).contains("diagnostic") ? "d" : m.group(3).contains("experimental") ? "e" : "p"));
    }
    for (String l : run(unlock[0], unlock[1], "-XX:+PrintFlagsRanges", "-version").split("\n")) {
      Matcher m = Pattern.compile("^\\s*\\w+ (\\w+)\\s+\\[ *([-0-9.]+) *\\.\\.\\. *([-0-9.]+) *\\]").matcher(l);
      if (m.find()) all.merge(m.group(1), " " + m.group(2) + " " + m.group(3), String::concat);
    }
    int listed = all.size();
    // Some of those that work print a warning. The text stands behind everything else.
    ExecutorService y = Executors.newFixedThreadPool(24);
    Map<String, Future<String>> old = new TreeMap<>();
    for (String n : all.keySet()) if (all.get(n).split(" ")[1].equals("p")) old.put(n, y.submit(() -> run(all.get(n).startsWith("bool ") ? "-XX:-" + n : "-XX:" + n + "=1", "-XX:TieredStopAtLevel=1", "--dry-run", "java.lang.Object")));
    for (Map.Entry<String, Future<String>> e : old.entrySet()) { Matcher m = Pattern.compile("warning: (Option " + e.getKey() + " was deprecated[^\\n]*)").matcher(e.getValue().get()); if (m.find()) all.put(e.getKey(), all.get(e.getKey()).replaceFirst(" p", " w") + " " + m.group(1)); }
    y.shutdown();
    Set<String> words = new TreeSet<>();
    String lib = Files.readString(Path.of(HOME, "lib/server/libjvm.so"), java.nio.charset.StandardCharsets.ISO_8859_1);
    for (Matcher m = Pattern.compile("(?<![\\x20-\\x7e])[A-Z][A-Za-z0-9_]{3,60}(?=\\x00)").matcher(lib); m.find(); ) if (!all.containsKey(m.group())) words.add(m.group());
    Path d = Files.createTempDirectory("options");
    Files.writeString(d.resolve("Q.java"), "public class Q { public static void main(String[] a) {} }");
    ExecutorService x = Executors.newFixedThreadPool(24);
    Map<String, Future<String>> f = new TreeMap<>();
    for (String w : words) f.put(w, x.submit(() -> run("-XX:TieredStopAtLevel=1", "-XX:+UseSerialGC", "-Xmx64m", "-XX:+" + w, "-Xshare:auto", "-cp", d.toString(), "--dry-run", "java.lang.Object")));
    for (Map.Entry<String, Future<String>> e : f.entrySet()) {
      String s = e.getValue().get(), w = e.getKey();
      Matcher m;
      if ((m = Pattern.compile("VM option '" + w + "' is (develop|notproduct) and is available only in debug").matcher(s)).find()) all.put(w, m.group(1) + " v");
      else if ((m = Pattern.compile("Ignoring option " + w + "; support was removed in ([0-9.]+)").matcher(s)).find()) all.put(w, m.group(1) + " i");
      else if ((m = Pattern.compile("warning: (Option " + w + " was deprecated[^\\n]*)").matcher(s)).find()) all.put(w, "deprecated o " + m.group(1));
      else if (!s.startsWith("Unrecognized VM option '" + w + "'")) System.err.println("? " + w + ": " + s.replace('\n', '|'));
    }
    x.shutdown();
    StringBuilder b = new StringBuilder("# The options -XX: of Java 21. Written by tests/lang/tables/Options.java, which says what the columns are.\n");
    for (Map.Entry<String, String> e : all.entrySet()) b.append(e.getKey()).append(' ').append(e.getValue()).append('\n');
    Files.writeString(Path.of(a[0]), b);
    System.out.println(listed + " options that work, " + (all.size() - listed) + " others, " + words.size() + " words asked");
  }
}
