import java.io.*; import java.nio.file.*; import java.security.MessageDigest; import java.util.*; import java.util.spi.ToolProvider; import java.util.stream.*; import java.util.zip.*;
/**
 * Known REPOSITORY OUT CLASSPATH JAR...: writes resources/known.txt, the class files of older releases of the CommunityModules whose operators the compiler for specifications knows (jdk/java/lang/StandIns.java, `knows`). REPOSITORY is a checkout with all versions, CLASSPATH has tla2tools.jar and the libraries that the modules need, and each JAR is a release, whose file has the name of its tag.
 *
 * These classes are not those that the program has compiled (translator/tools/StandIns.java), because something in their sources has changed since. So the user's class runs. But the compiler has code of its own for eleven operators, and leaves calls of others out if they only look at their arguments. That is right for a version of a source if somebody
 * has read it: `READ` has the number that Git gives it, and what is different from the version that the program has. All of them have the same text as today for the eleven: FoldSet, Quantify, FoldFunction, FoldFunctionOnSet, FoldSeq, FoldLeft, FoldRight, FoldLeftDomain, FoldRightDomain, SelectInSeq, SelectLastInSeq. None of them has a field that changes, prints, or asks for the time or for chance.
 * The source at the tag of a release is not always the one that its classes are made of. So each version in `READ` is compiled here, and a class file counts if all of its methods have the same instructions.
 * Older ones than of November 2023 are not here: their folds call TLC in a way that it does not have any more.
 *
 * A line has the class, the SHA-256 of the file, the classes of the CommunityModules that it calls (`-` for none), the first and the last release that has it, and what is different.
 */
public class Known {
  static final Map<String, Map<String, String>> READ = new LinkedHashMap<>(); static final Map<String, String> CALLS = Map.of("SequencesExt", "Functions");
  static void read(String c, String... v) { Map<String, String> m = new LinkedHashMap<>(); for (int i = 0; i < v.length; i += 2) m.put(v[i], v[i + 1]); READ.put(c, m); }
  static {
    read("FiniteSetsExt", "33c04cf1ec", "kSubset lists the set first, and has another text for an error", "5b07df5743", "kSubset lists the set first");
    read("Functions", "106c00f257", "IsInjective takes no function that is kept without a list, AntiFunction none with equal values", "34d573fc32", "AntiFunction takes no function with equal values", "7f0f4c4c6b", "IsInjective reads the values of a function where they are, without a copy");
    read("SequencesExt", "4c6cb1989e", "no AllSubSeqs and no folds over the domain in Java, another text for an error of Suffixes", "d3d85e248e", "no AllSubSeqs and no folds over the domain in Java, another text for an error of Suffixes", "ef4d81065b", "ReplaceFirstSubSeq needs a library for strings", "3ccc28a5ae", "LongestCommonPrefix asks for the members of its set twice");
    read("BagsExt", "97d387aa82", "FoldBag reads the values of a bag where they are, without a copy");
  }
  static byte[] git(String repo, String... c) throws Exception { List<String> l = new ArrayList<>(List.of("git", "-C", repo)); l.addAll(List.of(c)); Process p = new ProcessBuilder(l).redirectError(ProcessBuilder.Redirect.DISCARD).start(); byte[] b = p.getInputStream().readAllBytes(); return p.waitFor() == 0 ? b : null; }
  /** The instructions of all methods: what they do, without the numbers of constants, and with the number of an instruction in place of its address. A constant with a large number takes a byte more (`ldc_w`), and then all addresses behind it are others. Java compilers write `Value[]::new` with a method of its own or without one. */
  static String code(Path f) {
    StringWriter w = new StringWriter(); ToolProvider.findFirst("javap").get().run(new PrintWriter(w), new PrintWriter(w), "-c", "-p", f.toString()); List<String> all = new ArrayList<>();
    for (String m : w.toString().split("\n\\s*\n")) {
      if (m.contains("lambda$") && m.contains("anewarray") && m.lines().count() <= 5) continue; List<String> l = m.lines().filter(x -> !x.startsWith("Compiled from") && !x.isBlank() && !x.trim().equals("}")).map(x -> x.replaceAll("\\s+", " ").trim()).toList(); Map<String, String> at = new HashMap<>(); int n = 0; for (String x : l) if (x.matches("\\d+: [a-z].*")) at.put(x.substring(0, x.indexOf(':')), "@" + n++);
      for (String x : l) {
        String y = x.matches("\\d+: [a-z].*") ? x.substring(x.indexOf(':') + 2) : x; y = y.replaceAll("#\\d+(,\\s*\\d+)?", "#").replaceAll("lambda\\$\\w+\\$\\d+", "lambda").replaceFirst("^ldc_w ", "ldc "); String[] q = y.split(" ");
        if (q[0].matches("if\\w*|goto|goto_w")) y = q[0] + " " + at.getOrDefault(q[1], "?"); else if (y.matches("(-?\\d+|default): \\d+")) y = q[0] + " " + at.getOrDefault(q[1], "?"); else if (y.matches("\\d+ \\d+ \\d+ (Class|any).*")) y = at.getOrDefault(q[0], "end") + " " + at.getOrDefault(q[1], "end") + " " + at.getOrDefault(q[2], "end") + " " + y.substring(y.indexOf(q[3], q[0].length() + q[1].length() + q[2].length())); all.add(y);
      }
    }
    return String.join("\n", all);
  }
  /** What the compiler makes of this version of a source, for Java 8 and for Java 11: they put strings together in different ways. The releases have used what the library of a later Java has, also for Java 8, so `--release` can't be used for that. */
  static Set<String> made(String repo, String c, String version, String cp, Path t) throws Exception {
    Path s = t.resolve(version).resolve("tlc2/overrides/" + c + ".java"); Files.createDirectories(s.getParent()); Files.write(s, git(repo, "cat-file", "blob", version)); Set<String> r = new HashSet<>();
    for (String v : new String[] {"8", "11"}) { Path o = t.resolve(version + "-" + v); int x = ToolProvider.findFirst("javac").get().run(new PrintWriter(new StringWriter()), new PrintWriter(new StringWriter()), "-nowarn", "-Xlint:-options", "-source", v, "-target", v, "-cp", cp, "-sourcepath", t.resolve(version) + File.pathSeparator + Path.of(repo, "modules"), "-d", o.toString(), s.toString()); if (x == 0) r.add(code(o.resolve("tlc2/overrides/" + c + ".class"))); }
    if (r.isEmpty()) throw new IllegalStateException(c + " from " + version + " can't be compiled with this TLC"); return r;
  }
  public static void main(String[] a) throws Exception {
    StringBuilder s = new StringBuilder(); int n = 0; Path t = Files.createTempDirectory("known"); String[] jars = Arrays.copyOfRange(a, 3, a.length); Arrays.sort(jars, Comparator.comparing(x -> Path.of(x).getFileName().toString()));
    for (String c : READ.keySet()) {
      Map<String, Set<String>> made = new LinkedHashMap<>(); for (String k : READ.get(c).keySet()) made.put(k, made(a[0], c, k, a[2], t)); Map<String, String[]> files = new LinkedHashMap<>(); Set<String> met = new HashSet<>();
      for (String j : jars) try (ZipFile z = new ZipFile(j)) {
        String tag = Path.of(j).getFileName().toString().replace(".jar", ""); ZipEntry e = z.getEntry("tlc2/overrides/" + c + ".class"); if (e == null) continue; byte[] b = z.getInputStream(e).readAllBytes(); String d = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(b)); if (files.containsKey(d)) { files.get(d)[1] = tag; continue; }
        String q = code(Files.write(t.resolve("x.class"), b)), k = made.entrySet().stream().filter(y -> y.getValue().contains(q)).map(Map.Entry::getKey).findFirst().orElse(null); files.put(d, new String[] {tag, tag, k}); if (k != null) met.add(k);
      }
      for (String k : made.keySet()) if (!met.contains(k)) throw new IllegalStateException("no release has " + c + " from " + k); for (Map.Entry<String, String[]> f : files.entrySet()) { String[] w = f.getValue(); if (w[2] == null) continue; n++; s.append(c).append(' ').append(f.getKey()).append(' ').append(CALLS.getOrDefault(c, "-")).append(' ').append(w[0]).append(' ').append(w[1]).append(' ').append(READ.get(c).get(w[2])).append('\n'); }
    }
    try (Stream<Path> w = Files.walk(t)) { w.sorted(Comparator.reverseOrder()).forEach(x -> x.toFile().delete()); } Files.writeString(Path.of(a[1]), s); System.out.println(n + " class files");
  }
}
