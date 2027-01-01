import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.regex.*;

/**
 * Builds and runs all tests that are written in C: `java -Xmx1g tests/CTests.java [-Dcc=COMPILER] [-Dclasses=CLASSES]`, in the root of the repository. It ends with 1 unless each of them says how many checks it has made, as many as here at least, and finds nothing. A file that can't be
 * built any more is a failure, too, and so is a C file under `tests` that this list doesn't know.
 *
 * Then each of them runs once more with a mistake that is put in on purpose, and has to find it: a test that finds nothing in any case is none.
 *
 * `-Dclasses`: the class path with the compiler and the tests (`stla.spec.MachT`), and tla2tools.jar. Without it, the two tests that run its machine code are left out, and the last line says so.
 */
public class CTests {
  /** The mistake: in a copy of this file, this text becomes that one. If the file is null, these are the arguments that switch it on. */
  record Mistake(String file, String from, String to) {}
  /** How it is built (after the compiler, with OUT for the program) and run; the lines that it has to print; how many checks its first group has to have at least. */
  record Test(String name, String build, String run, String says, long least, Mistake mistake) {}
  static final String CC = System.getProperty("cc", System.getenv().getOrDefault("CC", "cc")), CP = System.getProperty("classes"), MARCH = System.getProperty("os.arch").equals("aarch64") ? "" : "-march=native ", MEMORY = "runtime/native/memory.c";
  static final List<Test> TESTS = new ArrayList<>(List.of(
      new Test("tests/memory.c", MARCH + "tests/memory.c runtime/native/system.c -lm", "", "(\\d+) checks, all right", 1_451_145, new Mistake(MEMORY, "ONE(8, i); i += 8 / sizeof(T); }", "ONE(8, i); i += 4 / sizeof(T); }")),
      new Test("tests/memory.c", MARCH + "tests/memory.c runtime/native/system.c -lm", "", "(\\d+) checks, all right", 1_451_145, new Mistake(MEMORY, "const size_t end = n - m + 1;", "const size_t end = n - m;")),
      new Test("tests/room.c", "-pthread tests/room.c runtime/native/system.c -lm", "", "(\\d+) uses, 0 wrong", 2_880_000, new Mistake(MEMORY, "void stla_drop(size_t at, size_t bytes) { forget((char *) at, bytes); }", "void stla_drop(size_t at, size_t bytes) { }")),
      new Test("tests/order.c", "-pthread tests/order.c", "exchange 1000000", "(\\d+) rounds, in 0 of them neither saw the other", 1_000_000, new Mistake(null, "", "plain 1000000")),
      new Test("tests/spec/beside.c", "-pthread tests/spec/beside.c", "3 4", "4 threads, (\\d+) rounds of .*: 0 times .*, 0 rounds .*", 1_000, new Mistake(null, "", "3 4 both"))));
  /** Files that aren't tests of their own: libraries for the tests in Java, which say so if they are missing, and for measurements. */
  static final Set<String> LIBRARIES = Set.of("tests/spec/arm.c", "tests/spec/machine.c", "tests/spec/times.c", "tests/spec/review/ex.c");
  static Path root = Path.of("").toAbsolutePath(), work;
  static int bad;

  static String[] words(String s) { return s.isEmpty() ? new String[0] : s.trim().split("\\s+"); }
  /** What it printed, and its exit code in the last line. */
  static String run(Path in, List<String> c) throws Exception {
    Path o = Files.createTempFile(work, "out", ""); Process p = new ProcessBuilder(c).directory(in.toFile()).redirectErrorStream(true).redirectOutput(o.toFile()).start(); p.getOutputStream().close(); boolean ended = p.waitFor(300, TimeUnit.SECONDS); if (!ended) p.destroyForcibly().waitFor();
    return new String(Files.readAllBytes(o), java.nio.charset.StandardCharsets.ISO_8859_1) + "\n" + (ended ? p.exitValue() : "no end");
  }
  static String last(String s) { return s.substring(s.lastIndexOf('\n') + 1); }
  static void wrong(String s) { bad++; System.out.println("WRONG: " + s); }
  /** Builds and runs it in a directory with the sources. How many checks it says it has made, or -1 and why. */
  static long check(Test t, Path in, String args, StringBuilder why) throws Exception {
    Path out = work.resolve("p" + System.nanoTime()); List<String> c = new ArrayList<>(List.of(CC, "-O2", "-w")); c.addAll(List.of(words(t.build))); c.addAll(List.of("-o", out.toString())); String b = run(in, c);
    if (!last(b).equals("0") || !Files.exists(out)) { why.append("can't be built: ").append(b.lines().filter(l -> l.contains("error") || l.contains("undefined")).findFirst().orElse(b)); return -1; }
    List<String> r = new ArrayList<>(List.of(out.toString())); r.addAll(List.of(words(args))); String s = run(in, r); Matcher m = Pattern.compile(t.says).matcher(s); long n = -1; while (m.find()) n = Long.parseLong(m.group(1));
    if (n < 0 || !last(s).equals("0")) { why.append("exit code ").append(last(s)).append(": ").append(s.lines().filter(l -> !l.isBlank()).findFirst().orElse("it says nothing")); return -1; }
    return n;
  }
  static void copy(Path from, Path to) throws IOException { try (var s = Files.walk(from)) { for (Path p : (Iterable<Path>) s::iterator) { Path q = to.resolve(root.relativize(p).toString()); if (Files.isDirectory(p)) Files.createDirectories(q); else Files.copy(p, q); } } }

  public static void main(String[] a) throws Exception {
    work = Files.createTempDirectory("ctests");
    try {
      if (!Files.exists(root.resolve(MEMORY))) { System.out.println("this has to run in the root of the repository"); System.exit(2); }
      if (CP != null) {
        String j = Path.of(System.getProperty("java.home"), "bin", "java").toString(); String x = run(work, List.of(j, "-Xmx2g", "-cp", CP, "stla.spec.MachT", work.resolve("m").toString(), "1", "20000")); if (!last(x).equals("0")) wrong("MachT writes no code: " + x);
        x = run(work, List.of(j, "-Xmx2g", "-cp", CP, "stla.spec.CrowdT", "write", work.resolve("crowd.bin").toString())); if (!last(x).equals("0")) wrong("CrowdT writes no code: " + x);
        TESTS.add(new Test("tests/spec/macht.c", "tests/spec/macht.c", work.resolve("m/cases.bin").toString(), "\\d+ pieces, (\\d+) runs, 0 different, .*", 20_000, new Mistake("tests/spec/macht.c", "h[0] != want[t]", "h[0] != want[t] + (runs == 777)")));
        TESTS.add(new Test("tests/spec/crowd.c", "-pthread tests/spec/crowd.c", work.resolve("crowd.bin") + " 3 4", "4 threads, .*: (\\d+) questions asked, .*; 0 wrong results, .*", 1_000, new Mistake(null, "", work.resolve("crowd.bin") + " 3 4 early")));
      }
      Set<String> known = new TreeSet<>(LIBRARIES); for (Test t : TESTS) known.add(t.name); if (CP == null) known.addAll(List.of("tests/spec/macht.c", "tests/spec/crowd.c"));
      try (var s = Files.walk(root.resolve("tests"))) { for (Path p : (Iterable<Path>) s.filter(p -> p.toString().endsWith(".c"))::iterator) { String n = root.relativize(p).toString().replace('\\', '/'); if (!known.contains(n)) wrong(n + ": this program doesn't know how to run it"); } }
      Path other = work.resolve("other"); copy(root.resolve("tests"), other); copy(root.resolve("runtime"), other);
      for (Test t : TESTS) {
        StringBuilder why = new StringBuilder(); long n = check(t, root, t.run, why);
        if (n < 0) { wrong(t.name + ": " + why); continue; } if (n < t.least) { wrong(t.name + ": only " + n + " checks, and there have to be " + t.least); continue; }
        Mistake k = t.mistake; String args = t.run; Path f = k.file == null ? null : other.resolve(k.file); String was = null; if (f == null) args = k.to; else { was = Files.readString(f); if (was.indexOf(k.from) < 0) { wrong(t.name + ": the place for the mistake isn't there any more, in " + k.file); continue; } Files.writeString(f, was.replace(k.from, k.to)); }
        StringBuilder found = new StringBuilder(); long m = check(t, other, args, found); if (f != null) Files.writeString(f, was);
        if (m >= 0) wrong(t.name + " doesn't find the mistake that was put in"); else if (found.toString().startsWith("can't be built")) wrong(t.name + " with the mistake " + found); else System.out.println(t.name + ": " + n + " checks, all right; it finds the mistake that was put in");
      }
    } finally { try (var s = Files.walk(work)) { for (Path p : s.sorted(Comparator.reverseOrder()).toList()) Files.delete(p); } }
    System.out.println(bad == 0 ? TESTS.size() + " tests in C, all right" + (CP == null ? "; macht.c and crowd.c were left out: they need -Dclasses" : "") : bad + " wrong"); System.exit(bad == 0 ? 0 : 1);
  }
}
