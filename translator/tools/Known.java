import java.io.*; import java.nio.file.*; import java.security.MessageDigest; import java.util.*; import java.util.spi.ToolProvider; import java.util.stream.*; import java.util.zip.*;
/**
 * Known REPOSITORY OUT CLASSPATH JAR...: writes resources/known.txt, the class files of older releases of the CommunityModules whose operators the compiler for specifications knows (jdk/java/lang/StandIns.java, `knows`). REPOSITORY is a checkout with all versions, CLASSPATH has tla2tools.jar and the libraries that the modules need, and each JAR is a release, whose file has the name of its tag.
 *
 * These classes are not those that the program has compiled (translator/tools/StandIns.java), because something in their sources has changed since. So the user's class runs. But the compiler has code of its own for eleven operators, and leaves calls of others out if they only look at their arguments. That is right for a version of a source if somebody
 * has read it: `READ` has the number that Git gives it, and what is different from the version that the program has. All of them have the same text as today for the eleven: FoldSet, Quantify, FoldFunction, FoldFunctionOnSet, FoldSeq, FoldLeft, FoldRight, FoldLeftDomain, FoldRightDomain, SelectInSeq, SelectLastInSeq. None of them has a field that changes, prints, or asks for the time or for chance.
 * The source at the tag of a release is not always the one that its classes are made of. So each version in `READ` is compiled here, and a class file counts if all of its methods have the same instructions.
 * Older ones than of November 2023 are not here: their folds call TLC in a way that it does not have any more.
 *
 * Where the program has all files of a class itself (`stand-ins.txt`, in the folder of OUT), the user's doesn't run, and there is no line for that release.
 *
 * A line has the class, the SHA-256 of the file, the classes of the CommunityModules that it calls (`-` for none), the first and the last release that has it, and what is different.
 */
public class Known {
  static final Map<String, Map<String, String>> READ = new LinkedHashMap<>(); static final Map<String, String> CALLS = Map.of("SequencesExt", "Functions"); /** The classes inside of these, which stand in files of their own. */ static final Map<String, List<String>> INSIDE = Map.of("SVG", List.of("JUngraph"), "CBOR", List.of("Encoder", "Decoder"));
  static void read(String c, String... v) { Map<String, String> m = new LinkedHashMap<>(); for (int i = 0; i < v.length; i += 2) m.put(v[i], v[i + 1]); READ.put(c, m); }
  static {
    read("FiniteSetsExt", "33c04cf1ec", "kSubset lists the set first, and has another text for an error", "5b07df5743", "kSubset lists the set first");
    read("Functions", "106c00f257", "IsInjective takes no function that is kept without a list, AntiFunction none with equal values", "34d573fc32", "AntiFunction takes no function with equal values", "7f0f4c4c6b", "IsInjective reads the values of a function where they are, without a copy");
    read("SequencesExt", "4c6cb1989e", "no AllSubSeqs and no folds over the domain in Java, another text for an error of Suffixes", "d3d85e248e", "no AllSubSeqs and no folds over the domain in Java, another text for an error of Suffixes", "ef4d81065b", "ReplaceFirstSubSeq needs a library for strings", "3ccc28a5ae", "LongestCommonPrefix asks for the members of its set twice");
    read("BagsExt", "97d387aa82", "FoldBag reads the values of a bag where they are, without a copy");
    // These four have no code here, and nobody leaves a call of theirs out. But what a class of the user's gives is something that nobody knows, and TLC works out everything itself then (`Harmless`), as with those that get its evaluator (`IOUtils`). Json of before February 2024 isn't here: it gives a null for a null in the file.
    read("IOUtils", "7439b0412a", "getEnv reads a record where it is, without a copy");
    read("Json", "2c32751d9c", "reads records and functions where they are, without a copy");
    read("SVG", "a0f8d3c9f8", "reads records and functions where they are, without a copy, and has no class for the graphs", "8fad6653d7", "reads records and functions where they are, without a copy");
    read("CBOR", "8eb39c6578", "writes a function where it is, without a copy");
  }
  static byte[] git(String repo, String... c) throws Exception { List<String> l = new ArrayList<>(List.of("git", "-C", repo)); l.addAll(List.of(c)); Process p = new ProcessBuilder(l).redirectError(ProcessBuilder.Redirect.DISCARD).start(); byte[] b = p.getInputStream().readAllBytes(); return p.waitFor() == 0 ? b : null; }
  /** The instructions of all methods: what they do, without the numbers of constants, and with the number of an instruction in place of its address. A constant with a large number takes a byte more (`ldc_w`), and then all addresses behind it are others. Java compilers write `Value[]::new` with a method of its own or without one, and since Java 18 they call `getClass` of an interface by its name. Older ones keep a place among the variables for a constant, too, so each variable has the number in which it got its first value here. An argument is read first, and keeps its own. */
  static String code(Path f) {
    StringWriter w = new StringWriter(); ToolProvider.findFirst("javap").get().run(new PrintWriter(w), new PrintWriter(w), "-c", "-p", f.toString()); List<String> all = new ArrayList<>();
    for (String m : w.toString().split("\n\\s*\n")) {
      if (m.contains("lambda$") && m.contains("anewarray") && m.lines().count() <= 5) continue; List<String> l = m.lines().filter(x -> !x.startsWith("Compiled from") && !x.isBlank() && !x.trim().equals("}")).map(x -> x.replaceAll("\\s+", " ").trim()).toList(); Map<String, String> at = new HashMap<>(); int n = 0; for (String x : l) if (x.matches("\\d+: [a-z].*")) at.put(x.substring(0, x.indexOf(':')), "@" + n++); Map<String, String> vars = new HashMap<>();
      for (String x : l) {
        String y = x.matches("\\d+: [a-z].*") ? x.substring(x.indexOf(':') + 2) : x; y = y.replaceAll("#\\d+(,\\s*\\d+)?", "#").replaceAll("lambda\\$\\w+\\$\\d+", "lambda").replaceFirst("^ldc_w ", "ldc ").replaceFirst("^invokeinterface (.*)InterfaceMethod [\\w/]+\\.getClass:", "invokevirtual $1Method java/lang/Object.getClass:"); y = y.replaceFirst("^([aildf](?:load|store))_(\\d)$", "$1 $2"); String[] q = y.split(" ");
        if (q[0].matches("[aildf](load|store)|iinc")) { String v = q[1].replace(",", ""); y = q[0] + " " + vars.computeIfAbsent(v, k -> q[0].endsWith("store") ? "v" + vars.size() : k) + (q.length > 2 ? " " + q[2] : ""); }
        if (q[0].matches("if\\w*|goto|goto_w")) y = q[0] + " " + at.getOrDefault(q[1], "?"); else if (y.matches("(-?\\d+|default): \\d+")) y = q[0] + " " + at.getOrDefault(q[1], "?"); else if (y.matches("\\d+ \\d+ \\d+ (Class|any).*")) y = at.getOrDefault(q[0], "end") + " " + at.getOrDefault(q[1], "end") + " " + at.getOrDefault(q[2], "end") + " " + y.substring(y.indexOf(q[3], q[0].length() + q[1].length() + q[2].length())); all.add(y);
      }
    }
    return String.join("\n", all);
  }
  /** What the compiler makes of this version of a source, for Java 8 and for Java 11: they put strings together in different ways. And with and without the numbers of lines: without them, equal lambdas become one method. The releases have used what the library of a later Java has, also for Java 8, so `--release` can't be used for that. */
  static Map<String, Set<String>> made(String repo, String c, String version, String cp, Path t) throws Exception {
    Path s = t.resolve(version).resolve("tlc2/overrides/" + c + ".java"); Files.createDirectories(s.getParent()); Files.write(s, git(repo, "cat-file", "blob", version)); Map<String, Set<String>> r = new HashMap<>();
    for (String v : new String[] {"8", "11"}) for (String g : new String[] {"-g:none", "-g:source,lines"}) { Path o = t.resolve(version + "-" + v + g.replaceAll("\\W", "-")); int x = ToolProvider.findFirst("javac").get().run(new PrintWriter(new StringWriter()), new PrintWriter(new StringWriter()), "-nowarn", "-Xlint:-options", g, "-source", v, "-target", v, "-cp", cp, "-sourcepath", t.resolve(version) + File.pathSeparator + Path.of(repo, "modules"), "-d", o.toString(), s.toString()); if (x == 0) for (String i : files(c)) { Path q = o.resolve("tlc2/overrides/" + i + ".class"); if (Files.exists(q)) r.computeIfAbsent(i, k -> new HashSet<>()).add(code(q)); } }
    if (r.isEmpty()) throw new IllegalStateException(c + " from " + version + " can't be compiled with this TLC"); return r;
  }
  /** The names of the files of a class: its own, and those of the classes inside. */
  static List<String> files(String c) { List<String> l = new ArrayList<>(List.of(c)); for (String i : INSIDE.getOrDefault(c, List.of())) l.add(c + "$" + i); return l; }
  static String digest(byte[] b) throws Exception { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(b)); }
  public static void main(String[] a) throws Exception {
    StringBuilder s = new StringBuilder(); int n = 0; Path t = Files.createTempDirectory("known"); String[] jars = Arrays.copyOfRange(a, 3, a.length); Arrays.sort(jars, Comparator.comparing(x -> Path.of(x).getFileName().toString()));
    String own = Files.readString(Path.of(a[1]).toAbsolutePath().resolveSibling("stand-ins.txt"));
    for (String c : READ.keySet()) {
      Map<String, Map<String, Set<String>>> made = new LinkedHashMap<>(); for (String k : READ.get(c).keySet()) made.put(k, made(a[0], c, k, a[2], t)); Set<String> met = new HashSet<>();
      List<String> with = new ArrayList<>(); for (String j : jars) try (ZipFile z = new ZipFile(j)) { boolean all = true; for (String of : files(c)) { ZipEntry e = z.getEntry("tlc2/overrides/" + of + ".class"); if (e != null) all &= own.contains(digest(z.getInputStream(e).readAllBytes())); } if (!all) with.add(j); }
      for (String of : files(c)) {
        Map<String, String[]> files = new LinkedHashMap<>();
        for (String j : with) try (ZipFile z = new ZipFile(j)) {
          String tag = Path.of(j).getFileName().toString().replace(".jar", ""); ZipEntry e = z.getEntry("tlc2/overrides/" + of + ".class"); if (e == null) continue; byte[] b = z.getInputStream(e).readAllBytes(); String d = digest(b); if (files.containsKey(d)) { files.get(d)[1] = tag; continue; }
          String q = code(Files.write(t.resolve("x.class"), b)), k = made.entrySet().stream().filter(y -> y.getValue().getOrDefault(of, Set.of()).contains(q)).map(Map.Entry::getKey).findFirst().orElse(null); files.put(d, new String[] {tag, tag, k}); if (k != null) met.add(k);
        }
        // which classes it calls: those inside of it only if its version has them
        for (Map.Entry<String, String[]> f : files.entrySet()) { String[] w = f.getValue(); if (w[2] == null) continue; n++; Set<String> has = made.get(w[2]).keySet(); String calls = !of.equals(c) ? "-" : has.size() > 1 ? files(c).stream().filter(x -> !x.equals(c) && has.contains(x)).collect(Collectors.joining(",")) : CALLS.getOrDefault(c, "-"); s.append(of).append(' ').append(f.getKey()).append(' ').append(calls).append(' ').append(w[0]).append(' ').append(w[1]).append(' ').append(READ.get(c).get(w[2])).append('\n'); }
      }
      for (String k : made.keySet()) if (!met.contains(k)) throw new IllegalStateException("no release has " + c + " from " + k);
    }
    try (Stream<Path> w = Files.walk(t)) { w.sorted(Comparator.reverseOrder()).forEach(x -> x.toFile().delete()); } Files.writeString(Path.of(a[1]), s); System.out.println(n + " class files");
  }
}
