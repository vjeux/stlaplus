import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.regex.*;
import java.util.stream.*;

/**
 * Random Java programs, once in the JVM and once translated to Blood: `java tests/lang/fuzz/Translated.java WORK SEED [COUNT [OPTIONS of blood build]]`, in the root of the repository and with `blood` in the PATH. WORK is emptied first.
 *
 * `Programs.java` writes COUNT classes (20) full of side effects. The translator makes Blood of them, as of the tools, and both sides say for each class how much happened and a number made from all of it. Where these differ, both run again and say everything for that class, and the first line that differs is printed.
 * A class that the Blood compiler refuses is a mistake of the translator, too: it's named, left out, and the rest goes on.
 * And `Roots.java` reads the Blood code: what the collector could lose is a mistake that a run hardly ever shows.
 * 20 classes take three to six minutes with `--dev` (what stands for no options), nearly all of it for the compiler, and 100 at once far longer than five times that. So take several seeds.
 */
public class Translated {
  static Path work, bin = Path.of(System.getProperty("java.home"), "bin");
  static int run(Path dir, Path out, List<String> l) throws Exception { return new ProcessBuilder(l).directory(dir.toFile()).redirectErrorStream(true).redirectOutput(out.toFile()).start().waitFor(); }
  static List<String> of(Object... l) { List<String> r = new ArrayList<>(); for (Object o : l) if (o instanceof Collection) for (Object x : (Collection<?>) o) r.add(x.toString()); else r.add(o.toString()); return r; }
  static void clean(Path p) throws IOException { if (Files.exists(p)) try (Stream<Path> w = Files.walk(p)) { for (Path x : w.sorted(Comparator.reverseOrder()).toList()) Files.delete(x); } }
  static void copy(Path from, Path to) throws IOException { try (Stream<Path> w = Files.walk(from)) { for (Path x : w.toList()) { Path t = to.resolve(from.relativize(x).toString()); if (Files.isDirectory(x)) Files.createDirectories(t); else Files.copy(x, t, StandardCopyOption.REPLACE_EXISTING); } } }
  static List<String> files(Path d) throws IOException { try (Stream<Path> w = Files.walk(d)) { return w.map(Path::toString).filter(f -> f.endsWith(".java")).sorted().toList(); } }
  /** The lines of a program, as they come: some texts have characters that are no UTF-8. */
  static List<String> lines(Path p) throws IOException { return List.of(Files.readString(p, java.nio.charset.StandardCharsets.ISO_8859_1).split("\n")); }
  static void must(int e, String what, Path log) throws IOException { if (e == 0) return; List<String> l = lines(log); System.out.println(what); for (String s : l.subList(Math.max(0, l.size() - 12), l.size())) System.out.println("  " + s); System.exit(2); }

  public static void main(String[] a) throws Exception {
    work = Path.of(a[0]).toAbsolutePath(); int count = a.length > 2 ? Integer.parseInt(a[2]) : 20; Path root = Path.of("").toAbsolutePath(), src = work.resolve("src"), out = work.resolve("out"), cls = work.resolve("classes"), tr = work.resolve("translator"), program = work.resolve("program"), log = work.resolve("log.txt"); clean(work); Files.createDirectories(src); Files.createDirectories(cls);
    List<String> java = Files.readAllLines(root.resolve("translator/java.txt")).stream().map(String::trim).filter(x -> !x.isEmpty() && !x.startsWith("#")).flatMap(x -> Stream.of(x.split("\\s+"))).toList(), exports = new ArrayList<>(); for (int i = 0; i + 1 < java.size(); i++) if (java.get(i).equals("--add-exports")) exports.addAll(java.subList(i, i + 2));
    must(run(root, log, of(bin.resolve("javac"), exports, "-Xlint:-options", "-nowarn", "-d", tr, files(root.resolve("translator/src")))), "the translator isn't compiled", log); must(run(root, log, of(bin.resolve("java"), "tests/lang/fuzz/Programs.java", src, count, a[1])), "no programs", log);
    Map<String, String> refused = new LinkedHashMap<>(); Path build = work.resolve("build.txt"); List<String> how = a.length > 3 ? List.of(a).subList(3, a.length) : List.of("--dev");
    for (int round = 0; ; round++) {
      clean(out); copy(root.resolve("runtime"), out.resolve("runtime")); Files.copy(root.resolve("package.blood"), out.resolve("package.blood"));
      must(run(root, log, of(bin.resolve("java"), java, "-Xmx16g", "-cp", tr, "stla.Main", "--lib", "jdk", "--src", src, "--cp", work.resolve("none"), "--out", out, "--resources", "resources", "--suids", "translator/suids.txt", "--reflect", "T!")), "not translated", log);
      if (run(out, build, of("blood", "build", how, "-o", program)) == 0) break;
      Map<String, String> no = new LinkedHashMap<>(); for (String l : lines(build)) { Matcher m = Pattern.compile("rejected (.*)\\(stla\\.(R\\d+|Ends|Amid)\\b(.*)").matcher(l); if (m.find()) no.putIfAbsent(m.group(2), m.group(1) + m.group(2) + m.group(3)); } if (no.isEmpty() || round == 9) must(1, "not built", build);
      // Left out, also in `main`.
      for (String c : no.keySet()) { Files.move(src.resolve(c + ".java"), Files.createDirectories(work.resolve("refused")).resolve(c + ".java")); Path t = src.resolve("T.java"); Files.write(t, Files.readAllLines(t).stream().filter(l -> !l.contains("\"" + c + "\"")).toList()); } refused.putAll(no);
    }
    Path roots = work.resolve("roots.txt"); int lost = run(root, roots, of(bin.resolve("java"), "-Xss64m", "-Xmx8g", "tests/Roots.java", out)); if (lost != 0) for (String l : lines(roots)) if (l.matches(".*\\.blood:\\d+: .*|\\d+ mistakes.*|CANNOT READ.*|Exception.*")) System.out.println("LOST " + l);
    // With -g: Java names variables in its texts if the class files have the names, and the translator always does.
    must(run(root, log, of(bin.resolve("javac"), "-g", "-nowarn", "--release", "11", "-d", cls, files(src))), "the programs aren't compiled for the JVM", log); List<String> jvm = of(bin.resolve("java"), "-Xss16m", "-cp", cls, "T"), mine = of(program, "T"); Path one = work.resolve("java.txt"), two = work.resolve("blood.txt"); run(work, one, jvm); int e = run(work, two, mine);
    List<String> x = lines(one), y = lines(two); int bad = 0; long all = 0; for (int i = 0; i < x.size(); i++) {
      String s = x.get(i), t = i < y.size() ? y.get(i) : "nothing"; String[] p = s.split(" "); all += Long.parseLong(p[1]); if (s.equals(t)) continue; bad++; int k = p[0].equals("Ends") ? count : p[0].equals("Amid") ? count + 1 : Integer.parseInt(p[0].substring(1)); Path c = work.resolve(p[0] + "-java.txt"), d = work.resolve(p[0] + "-blood.txt"); run(work, c, of(jvm, k)); run(work, d, of(mine, k));
      List<String> q = lines(c), r = lines(d); int j = 0; while (j < q.size() && j < r.size() && q.get(j).equals(r.get(j))) j++; System.out.println("OTHER " + p[0] + ", line " + (j + 1) + " of " + q.size() + "\n  Java: " + (j < q.size() ? q.get(j) : "-") + "\n  here: " + (j < r.size() ? r.get(j) : "-"));
    }
    for (Map.Entry<String, String> r : refused.entrySet()) System.out.println("REFUSED " + r.getKey() + ": " + r.getValue());
    System.out.println("seed " + a[1] + ": " + x.size() + " programs, " + all + " things that happened, " + bad + " others, " + refused.size() + " refused by the compiler, exit code " + e + (lost == 0 ? ", and the collector finds everything" : ", AND THE COLLECTOR CAN LOSE SOMETHING")); if (bad > 0 || lost != 0 || !refused.isEmpty() || e != 0 || all == 0) System.exit(1);
  }
}
