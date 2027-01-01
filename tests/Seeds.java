import java.nio.file.*;
import java.util.*;
import java.util.regex.*;
import java.util.stream.*;

/**
 * Seeds [DIR]: looks over the programs in tests/ that write random cases, whether two cases in a row can begin with the same number. `java tests/Seeds.java`
 * Seeds run [-cp PATH] FILE ARGUMENTS...: runs one of them, such as `tests/spec/Gen.java /tmp/random 1 600`, and says what the first number decided (`-Dgen.NAME=VALUE` before it is `-DNAME=VALUE` for that one): for each place how often, with which bound, how many different numbers came out, and how often the most frequent one.
 *
 * If a seed is larger by n than another one, the first number of Java's Random is further on by n * 0.0000896 of its range. So with `new Random(seed * 1000003 + i)`, hundreds of cases in a row have the same one below 2, 4 or 8, and what it decides is the same in all of them: half of what a program could write was never there,
 * and the list still said that nothing differs. All later numbers are fine, and so are first ones below 3, 5, 6, 7 or 10. But who changes such a program doesn't think of that.
 *
 * Each of these programs stands for itself (`java tests/spec/Gen.java` compiles one file), so there is no class that all of them could use. A seed that counts up has to be one of these:
 *   new Random((seed * 1000003L + i) * 0x9E3779B97F4A7C15L)     spread over all of its range
 *   new Random(seed * 1000003L + i * 7919L)                     a step of at least 1000
 *   new Random(seed * 1000003 + i); r.nextInt();                the first number is thrown away
 */
public class Seeds {
  private static final Pattern PLUS = Pattern.compile("\\+ *([a-z]\\w*)( *\\* *(\\d+)L?)?$"), THROWN = Pattern.compile("^ *; *\\w+\\.nextInt\\(\\);.*", Pattern.DOTALL);
  /** What stands in the brackets behind `at`. */
  private static String inside(String s, int at) { int d = 1, i = at; while (d > 0) { char c = s.charAt(i++); d += c == '(' ? 1 : c == ')' ? -1 : 0; } return s.substring(at, i - 1); }
  /** What is wrong with a seed, or null. `behind`: the text after it. */
  static String wrong(String seed, String behind) {
    Matcher m = PLUS.matcher(seed.trim()); if (!m.find() || m.group(3) != null && Long.parseLong(m.group(3)) >= 1000 || THROWN.matcher(behind).matches()) return null; return "counts up by " + (m.group(3) == null ? "1" : m.group(3));
  }
  /** A Random that writes down its first number. It stands in place of Java's in the program that runs. */
  static final String FIRST = """
      import java.util.*;
      public class FirstNumber extends Random {
        private static final Map<String, Map<Object, Integer>> all = new TreeMap<>(); private boolean asked, in; private final String made = place();
        static { Runtime.getRuntime().addShutdownHook(new Thread(() -> { synchronized (all) { all.forEach((k, m) -> { int n = 0, most = 0; for (int x : m.values()) { n += x; most = Math.max(most, x); } if (n > 1) System.err.println("FIRST " + k + ": " + n + " times, " + m.size() + " different ones, the most frequent one " + most + " times" + (m.size() == 1 && n > 9 ? "  ALWAYS THE SAME" : "")); }); } })); }
        public FirstNumber(long s) { super(s); } public FirstNumber() { }
        private static String place() { for (StackTraceElement x : new Throwable().getStackTrace()) if (!x.getClassName().equals("FirstNumber") && !x.getClassName().startsWith("java")) return x.getFileName() + ":" + x.getLineNumber(); return "?"; }
        private <T> T first(String how, T v) { if (!asked) { asked = true; synchronized (all) { all.computeIfAbsent("new Random in " + made + ", asked for " + how + " in " + place(), k -> new HashMap<>()).merge(v, 1, Integer::sum); } } return v; }
        @Override public int nextInt(int b) { if (in) return super.nextInt(b); in = true; int v = super.nextInt(b); in = false; return first("nextInt(" + b + ")", v); }
        @Override public int nextInt() { return super.nextInt(); } // one that is thrown away, or is used whole: the next one counts
        @Override public boolean nextBoolean() { boolean v = super.nextBoolean(); return first("nextBoolean()", v); }
        @Override public double nextDouble() { double v = super.nextDouble(); first("nextDouble(), in 16 parts", (int) (v * 16)); return v; }
      }
      """;
  private static int run(String[] a) throws Exception {
    int i = 1; String cp = null; if (a[i].equals("-cp")) { cp = a[i + 1]; i += 2; } Path f = Path.of(a[i]), t = Files.createTempDirectory("seeds"), c = Files.createDirectories(t.resolve("first")), s = t.resolve(f.getFileName()); Files.writeString(t.resolve("FirstNumber.java"), FIRST);
    Files.writeString(s, Files.readString(f).replace("new Random(", "new FirstNumber(").replace("new java.util.Random(", "new FirstNumber(")); Path bin = Path.of(System.getProperty("java.home"), "bin"); new ProcessBuilder(bin.resolve("javac").toString(), "-d", c.toString(), t.resolve("FirstNumber.java").toString()).inheritIO().start().waitFor();
    List<String> l = new ArrayList<>(List.of(bin.resolve("java").toString())); for (String k : System.getProperties().stringPropertyNames()) if (k.startsWith("gen.")) l.add("-D" + k.substring(4) + "=" + System.getProperty(k)); l.addAll(List.of("-cp", c + (cp == null ? "" : java.io.File.pathSeparator + cp), s.toString())); l.addAll(List.of(a).subList(i + 1, a.length)); int e = new ProcessBuilder(l).inheritIO().start().waitFor();
    try (Stream<Path> w = Files.walk(t)) { w.sorted(Comparator.reverseOrder()).forEach(p -> p.toFile().delete()); } return e;
  }
  public static void main(String[] a) throws Exception {
    if (a.length > 1 && a[0].equals("run")) System.exit(run(a));
    // It has to see the wrong ones, and to leave the others alone.
    String[] bad = {"seed * 1000003 + i", "seed + k", "s * 64L + me"}, good = {"seed", "(seed * 1000003L + i) * 0x9E3779B97F4A7C15L", "seed * 1000003L + k * 7919L", "7919L * s + 131", "seed * 31 + 5"};
    for (String s : bad) if (wrong(s, ");") == null) throw new IllegalStateException("doesn't see " + s); for (String s : good) if (wrong(s, ");") != null) throw new IllegalStateException("sees " + s); if (wrong(bad[0], "; r.nextInt(); more") != null) throw new IllegalStateException("sees one that throws its first number away");
    Path d = Path.of(a.length > 0 ? a[0] : "tests"); int n = 0, no = 0; List<Path> l; try (Stream<Path> w = Files.walk(d)) { l = w.filter(f -> f.toString().endsWith(".java") && !f.endsWith("Seeds.java")).sorted().toList(); }
    for (Path f : l) { String s = Files.readString(f); for (int i = s.indexOf("new Random("); i >= 0; i = s.indexOf("new Random(", i + 1)) { String x = inside(s, i + 11), w = wrong(x, s.substring(i + 12 + x.length())); n++; if (w != null) { no++; System.out.println(f + ":" + (s.substring(0, i).lines().count()) + ": new Random(" + x + ") " + w); } } }
    System.out.println(l.size() + " files, " + n + " times new Random, " + no + " of them with neighbouring seeds"); if (no > 0 || n == 0) System.exit(1);
  }
}
