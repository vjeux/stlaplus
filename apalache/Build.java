import java.io.*;
import java.net.*;
import java.net.http.*;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.*;
import java.util.regex.*;
import java.util.stream.*;
import java.util.zip.*;

/**
 * Makes `apalache-mc` as a native program: Apalache and its libraries from Scala to Java, only what can be reached of it and of the TLA+ tools, from Java to Blood, and with the port of Z3 to a program.
 *
 *     java apalache/Build.java WORK TLAPLUS APALACHE [java|blood|program [OPTIONS of `blood build`]]
 *
 * WORK is an empty directory, or that of an earlier run. TLAPLUS is a checkout of tlaplus at the commit that the README names, APALACHE one of Apalache's v0.63.0. All libraries come from Maven Central, their checksums are in sums.txt. `java` stops when the
 * Java sources are compiled: `java -cp WORK/classes... tojava.Main` is Apalache in Java then, for comparisons. `blood` stops after the translation. It takes about 60 GB of memory, and the last step up to 130 GB.
 *
 * It builds for other systems too, with `--target` linux-arm64, macos-arm64, macos-x64 or windows-x64 among the options, and with BLOOD_CC as a Clang that has the headers and libraries of that system. The translated sources are the same for all of them:
 * what is different on Windows and on a Mac, the program finds out when it runs.
 */
public class Build {
  static final String APALACHE = "0.63.0", COMMIT = "67b8ec6", SCALA = "2.13.18", MAVEN = "https://repo1.maven.org/maven2/";
  /** What the compilers need besides sources: the jars that Apalache is built with. Group, name, version. */
  static final String[] JARS = JARS();
  /** Sources: the directory in WORK/lib, group, name, version. */
  static final String[][] SOURCES = {{"scala-library", "org.scala-lang", "scala-library", SCALA}, {"scala-parser-combinators", "org.scala-lang.modules", "scala-parser-combinators_2.13", "2.4.0"}, {"scala-collection-contrib", "org.scala-lang.modules", "scala-collection-contrib_2.13", "0.3.0"},
    {"geny", "com.lihaoyi", "geny_2.13", "1.1.1"}, {"upickle-core", "com.lihaoyi", "upickle-core_2.13", "4.3.2"}, {"ujson", "com.lihaoyi", "ujson_2.13", "4.3.2"}, {"upack", "com.lihaoyi", "upack_2.13", "4.3.2"}, {"upickle-implicits", "com.lihaoyi", "upickle-implicits_2.13", "4.3.2"}, {"upickle", "com.lihaoyi", "upickle_2.13", "4.3.2"},
    {"scalaz-core", "org.scalaz", "scalaz-core_2.13", "7.3.5"}, {"kiama", "org.bitbucket.inkytonik.kiama", "kiama_2.13", "2.5.1"}, {"ansi-interpolator", "org.backuity", "ansi-interpolator_2.13", "1.1.0"}, {"clist-core", "org.backuity.clist", "clist-core_2.13", "3.5.1"}, {"scala-logging", "com.typesafe.scala-logging", "scala-logging_2.13", "3.9.6"}};
  /** Apalache's modules, and what is not taken from them: files in `scala/` stand for them. */
  static final String[] MODULES = {"mod-infra", "tlair", "tla-io", "tla-typechecker", "tla-parser", "tla-pp", "tla-assignments", "tla-bmcmt", "passes", "mod-tool"};
  static final Pattern OURS = Pattern.compile(".*(ServerCmd|Cvc5SolverContext|SolverContextFactory|/lir/src/(SourcePosition|SourceRegion|RegionTree)).*");

  static Path root, work, tlaplus, apalache, here;

  public static void main(String[] a) throws Exception {
    root = Path.of("").toAbsolutePath(); here = root.resolve("apalache"); if (!Files.exists(here.resolve("Build.java"))) throw new IllegalArgumentException("Run it in the root of the repository"); work = Path.of(a[0]).toAbsolutePath(); tlaplus = Path.of(a[1]).toAbsolutePath(); apalache = Path.of(a[2]).toAbsolutePath(); String to = a.length > 3 ? a[3] : "program"; Files.createDirectories(work);
    step("sources", Build::sources); step("the TLA+ tools", Build::tools); step("scala to java", Build::java); step("what can be reached", Build::reached); if (to.equals("java")) return; step("java to blood", Build::blood); if (to.equals("blood")) return; List<String> o = Arrays.asList(a).subList(Math.min(4, a.length), a.length); step("program", () -> program(o));
  }
  interface Step { void run() throws Exception; }
  static void step(String name, Step s) throws Exception { long t = System.nanoTime(); s.run(); System.out.printf("%-20s %5d s%n", name, (System.nanoTime() - t) / 1000000000); }

  // ---------------------------------------------------------------- files

  static void clean(Path p) throws IOException { if (!Files.exists(p)) return; try (Stream<Path> s = Files.walk(p)) { for (Path x : s.sorted(Comparator.reverseOrder()).toList()) Files.delete(x); } }
  static void copy(Path from, Path to) throws IOException { copy(from, to, p -> true); }
  static void copy(Path from, Path to, Predicate<Path> which) throws IOException {
    try (Stream<Path> s = Files.walk(from)) { for (Path x : s.filter(Files::isRegularFile).filter(which).toList()) { Path t = to.resolve(from.relativize(x).toString()); Files.createDirectories(t.getParent()); Files.copy(x, t, StandardCopyOption.REPLACE_EXISTING); } }
  }
  static List<String> files(Path dir, String... ends) throws IOException { if (!Files.exists(dir)) return List.of(); try (Stream<Path> s = Files.walk(dir)) { return s.filter(p -> Arrays.stream(ends).anyMatch(e -> p.toString().endsWith(e))).map(Path::toString).sorted().toList(); } }
  static void unzip(Path jar, Path to, String below, String into) throws IOException {
    try (ZipInputStream z = new ZipInputStream(Files.newInputStream(jar))) { for (ZipEntry e; (e = z.getNextEntry()) != null; ) if (!e.isDirectory() && e.getName().startsWith(below)) { Path t = to.resolve(into + e.getName().substring(below.length())).normalize(); if (!t.startsWith(to)) throw new IOException(e.getName()); Files.createDirectories(t.getParent()); Files.copy(z, t, StandardCopyOption.REPLACE_EXISTING); } }
  }
  static void replace(Path p, String a, String b) throws IOException { String s = Files.readString(p); if (s.indexOf(a) < 0 || s.indexOf(a) != s.lastIndexOf(a)) throw new IOException(p + ": not once: " + a); Files.writeString(p, s.replace(a, b)); }

  private static final HttpClient http = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NORMAL).proxy(ProxySelector.getDefault()).build();
  /** A file from the network, once; its checksum has to be right. */
  static Path fetch(String url, String sum) throws Exception {
    Path p = work.resolve("cache").resolve(url.substring(url.indexOf("//") + 2)); if (!Files.exists(p)) { Files.createDirectories(p.getParent()); Path t = Files.createTempFile(p.getParent(), "load", ""); int s = http.send(HttpRequest.newBuilder(URI.create(url)).build(), HttpResponse.BodyHandlers.ofFile(t)).statusCode(); if (s != 200) throw new IOException(s + " " + url); Files.move(t, p, StandardCopyOption.REPLACE_EXISTING); }
    String h = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(p))); if (sum == null) System.out.println("no checksum for " + url + ": " + h); else if (!h.equals(sum)) throw new IOException("wrong checksum: " + url + " " + h); return p;
  }
  static final Map<String, String> SUMS = new HashMap<>();
  static Path maven(String group, String name, String version, String kind) throws Exception { String u = group.replace('.', '/') + "/" + name + "/" + version + "/" + name + "-" + version + kind + ".jar"; return fetch(MAVEN + u, SUMS.get(name + "-" + version + kind)); }

  // ---------------------------------------------------------------- other programs

  static void run(Path dir, Path log, List<String> c) throws Exception {
    ProcessBuilder b = new ProcessBuilder(c).directory(dir.toFile()).redirectErrorStream(true); if (log != null) { Files.createDirectories(log.getParent()); b.redirectOutput(log.toFile()); } else b.inheritIO(); int r = b.start().waitFor(); if (r != 0) throw new IOException("exit code " + r + ", see " + log + ": " + String.join(" ", c.subList(0, Math.min(12, c.size()))));
  }
  static final String TOOL = Path.of(System.getProperty("java.home"), "bin", "java").toString();
  static final List<String> JAVAC = Stream.of("api", "code", "comp", "file", "main", "tree", "util").map(p -> "--add-exports=jdk.compiler/com.sun.tools.javac." + p + "=ALL-UNNAMED").toList();
  static List<String> args(Object... l) { List<String> r = new ArrayList<>(); for (Object o : l) if (o instanceof Collection<?> c) c.forEach(x -> r.add(x.toString())); else r.add(o.toString()); return r; }
  /** A long list of arguments goes through a file. */
  static String file(Path p, List<String> l) throws IOException { Files.createDirectories(p.getParent()); Files.write(p, l); return "@" + p; }

  // ---------------------------------------------------------------- the steps

  static List<Path> jars = new ArrayList<>(); static String cp, compiler;

  static void sources() throws Exception {
    for (String l : Files.readAllLines(here.resolve("sums.txt"))) { String[] x = l.split("\\s+"); SUMS.put(x[1], x[0]); }
    for (String j : JARS) { String[] x = j.split(":"); jars.add(maven(x[0], x[1], x[2], "")); } cp = jars.stream().map(Path::toString).collect(Collectors.joining(File.pathSeparator));
    compiler = Stream.of("scala-compiler", "scala-reflect", "scala-library").map(n -> { try { return maven("org.scala-lang", n, SCALA, "").toString(); } catch (Exception e) { throw new RuntimeException(e); } }).collect(Collectors.joining(File.pathSeparator));
    clean(work.resolve("lib"));
    for (String[] s : SOURCES) { Path d = work.resolve("lib").resolve(s[0]); unzip(maven(s[1], s[2], s[3], "-sources"), d, "", ""); if (Files.exists(here.resolve("library").resolve(s[0]))) copy(here.resolve("library").resolve(s[0]), d); }
    // Only for the documentation, the compiler knows them.
    for (String n : new String[] {"Any", "AnyRef", "Nothing", "Null", "Singleton"}) Files.delete(work.resolve("lib/scala-library/scala/" + n + ".scala"));
    unzip(maven("com.fasterxml.jackson.core", "jackson-core", "2.22.3", "-sources"), work.resolve("lib/jackson-core"), "com/", "com/"); copy(here.resolve("library/jackson-core"), work.resolve("lib/jackson-core"));
    unzip(maven("tools.aqua", "z3-turnkey", "4.14.1", "-sources"), work.resolve("lib/z3"), "com/", "com/"); Path n = work.resolve("lib/z3/com/microsoft/z3/Native.java"); Files.copy(here.resolve("z3/Native.java"), n, StandardCopyOption.REPLACE_EXISTING);
    // The original makes this file while it is built.
    Files.writeString(work.resolve("BuildInfo.scala"), "package apalache\n\ncase object BuildInfo {\n  val version = \"" + APALACHE + "\"\n  val build: String = \"" + COMMIT + "\"\n  override val toString: String = \"version: %s, build: %s\".format(version, build)\n}\n");
  }

  /** The Scala and Java files of one part. */
  static List<String> part(String p) throws IOException {
    if (!p.equals("apalache")) return files(work.resolve("lib").resolve(p), ".scala", ".java"); List<String> r = new ArrayList<>();
    for (String m : MODULES) for (String f : files(apalache.resolve(m).resolve("src/main/scala"), ".scala")) if (!OURS.matcher(f).matches()) r.add(f); r.add(work.resolve("BuildInfo.scala").toString()); r.addAll(files(here.resolve("scala"), ".scala")); r.addAll(files(here.resolve("java/stla"), ".java")); r.addAll(files(here.resolve("java/com/fasterxml/jackson/databind"), ".java")); return r;
  }
  static String libs() throws IOException { return files(tlaplus.resolve("tlatools/org.lamport.tlatools/lib"), ".jar").stream().collect(Collectors.joining(File.pathSeparator)); }
  /** WORK/tools: the TLA+ tools as this repository has them. */
  static void tools() throws Exception {
    javac(work.resolve("tojava/run"), JAVAC, here.resolve("tojava/Javac.java")); Path t = work.resolve("tools"); clean(t); copy(tlaplus.resolve("tlatools/org.lamport.tlatools/src"), t); copy(root.resolve("overlay"), t); copy(root.resolve("spec"), t); Files.deleteIfExists(t.resolve("tlc2/REPL.java")); compile(work.resolve("classes/tools"), libs(), args(t), "tools");
  }
  /** Everything as Java, in WORK/out: first the names of all methods, because two of them can only differ in what they give, then the sources. */
  static void java() throws Exception {
    Path plugin = work.resolve("tojava"); clean(plugin.resolve("classes")); clean(plugin.resolve("cls")); Files.createDirectories(plugin.resolve("classes")); scalac(work.resolve("log/tojava.txt"), args("-classpath", compiler, "-d", plugin.resolve("classes"), here.resolve("tojava/ToJava.scala"))); Files.copy(here.resolve("tojava/scalac-plugin.xml"), plugin.resolve("classes/scalac-plugin.xml")); run(work, null, args(TOOL.replaceAll("java$", "jar"), "cf", plugin.resolve("tojava.jar"), "-C", plugin.resolve("classes"), "."));
    List<String> parts = new ArrayList<>(); for (String[] s : SOURCES) parts.add(s[0]); parts.add("apalache"); clean(work.resolve("out")); clean(work.resolve("names")); Files.createDirectories(work.resolve("names")); Files.createDirectories(work.resolve("out"));
    each(parts, p -> scala(p, "collect:" + work.resolve("names").resolve(p + ".txt"), null)); Set<String> names = new TreeSet<>(); for (String p : parts) names.addAll(Files.readAllLines(work.resolve("names").resolve(p + ".txt"))); Files.write(work.resolve("names.txt"), names);
    each(parts, p -> scala(p, "out:" + work.resolve("out").resolve(p), "names:" + work.resolve("names.txt")));
    // Of kiama only its printer is used, and the rest wants other libraries.
    run(work, work.resolve("log/named.txt"), args(TOOL, here.resolve("shake/Named.java"), work.resolve("out/kiama"), "org.bitbucket.inkytonik.kiama", "org.bitbucket.inkytonik.kiama.output.PrettyPrinter"));
    List<String> dirs = new ArrayList<>(); for (String p : parts) dirs.add(work.resolve("out").resolve(p).toString()); dirs.addAll(ownJava());
    compile(work.resolve("classes/apalache"), work.resolve("classes/tools").toString(), dirs, "classes");
  }
  static List<String> ownJava() { return args(work.resolve("lib/scala-library"), work.resolve("lib/ujson"), here.resolve("java"), work.resolve("lib/jackson-core"), work.resolve("lib/z3")); }
  interface Each { void run(String p) throws Exception; }
  static void each(List<String> l, Each e) throws Exception { try (ExecutorService x = Executors.newFixedThreadPool(l.size())) { List<Future<?>> r = new ArrayList<>(); for (String p : l) r.add(x.submit(() -> { e.run(p); return null; })); for (Future<?> f : r) f.get(); } }
  static void scala(String p, String a, String b) throws Exception {
    Path c = work.resolve("tojava/cls").resolve(p); Files.createDirectories(c); List<String> l = args("-Xplugin:" + maven("org.typelevel", "kind-projector_2.13.18", "0.13.4", ""), "-language:experimental.macros,higherKinds,implicitConversions,existentials", "-classpath", work.resolve("classes/tools") + File.pathSeparator + cp, "-Xplugin:" + work.resolve("tojava/tojava.jar"), "-P:tojava:" + a); if (b != null) l.add("-P:tojava:" + b); l.addAll(args("-d", c, "-nowarn")); l.addAll(part(p)); scalac(work.resolve("log").resolve(p + (b == null ? ".names" : "") + ".txt"), l);
  }
  static void scalac(Path log, List<String> l) throws Exception { Files.createDirectories(log.getParent()); String f = file(Path.of(log + ".args"), l); run(work, log, args(TOOL, "-Xss16m", "-Xmx12g", "-cp", compiler, "scala.tools.nsc.Main", f)); }
  static void javac(Path to, List<String> options, Path... f) throws Exception { Files.createDirectories(to); run(work, work.resolve("log/javac.txt"), args(TOOL.replaceAll("java$", "javac"), options, "-nowarn", "-d", to, Arrays.asList(f))); }
  /** Compiles without javac's look at exceptions, which Scala does not have. */
  static void compile(Path to, String cp, List<String> dirs, String log) throws Exception { clean(to); run(work, work.resolve("log").resolve(log + ".txt"), args(TOOL, "-Xss16m", "-Xmx12g", JAVAC, "--add-opens=jdk.compiler/com.sun.tools.javac.main=ALL-UNNAMED", "-cp", work.resolve("tojava/run"), "Javac", to, cp, dirs)); }

  /** WORK/tree: of Apalache, its libraries and the TLA+ tools only what `apalache-mc` can reach. */
  static void reached() throws Exception {
    String libs = libs(); Path all = work.resolve("classes/all"); clean(all); copy(work.resolve("classes/apalache"), all); copy(work.resolve("classes/tools"), all);
    Path s = work.resolve("shake"); clean(s); javac(s.resolve("classes"), args(JAVAC, "--add-exports=java.base/jdk.internal.org.objectweb.asm=ALL-UNNAMED"), here.resolve("shake/Shake.java"), here.resolve("shake/Prune.java")); List<String> from = new ArrayList<>(); for (String[] x : SOURCES) from.add(work.resolve("out").resolve(x[0]).toString()); from.add(work.resolve("out/apalache").toString()); from.addAll(ownJava()); from.add(work.resolve("tools").toString()); Collections.sort(from.subList(0, SOURCES.length + 1));
    for (int n = 0; n < 5; n++) {
      run(work, s.resolve("shake" + n + ".txt"), args(TOOL, "--add-exports=java.base/jdk.internal.org.objectweb.asm=ALL-UNNAMED", "-Xmx8g", "-Xss64m", "--enable-preview", "-cp", s.resolve("classes") + File.pathSeparator + libs, "Shake", all, "tojava/Main.main([Ljava/lang/String;)V", "--", s)); clean(work.resolve("tree"));
      run(work, s.resolve("prune" + n + ".txt"), args(TOOL, JAVAC, "-Xss64m", "-Xmx12g", "-cp", s.resolve("classes"), "Prune", s.resolve("keep.txt"), work.resolve("tree"), libs, from)); if (!Files.readString(s.resolve("prune" + n + ".txt")).contains(": again")) break;
    }
    clean(work.resolve("classes/tree")); compile(work.resolve("classes/tree"), libs, args(work.resolve("tree")), "tree");
  }

  /** WORK/blood: the sources of the program, with the runtime and the port of Z3. */
  static void blood() throws Exception {
    Path r = work.resolve("resources"); clean(r); copy(root.resolve("resources"), r, p -> !p.endsWith("overrides.txt") && !p.endsWith("stand-ins.txt") && !p.endsWith("known.txt")); copy(apalache.resolve("src/tla"), r.resolve("tla2sany/StandardModules"), p -> p.toString().endsWith(".tla"));
    List<String> l = Files.readAllLines(root.resolve("translator/java.txt")).stream().map(String::trim).filter(x -> !x.isEmpty() && !x.startsWith("#")).flatMap(x -> Stream.of(x.split("\\s+"))).toList(), e = new ArrayList<>(); for (int i = 0; i + 1 < l.size(); i++) if (l.get(i).equals("--add-exports")) e.addAll(l.subList(i, i + 2)); javac(work.resolve("translator"), e, files(root.resolve("translator/src"), ".java").stream().map(Path::of).toArray(Path[]::new)); Path b = work.resolve("blood"); clean(b.resolve("runtime")); copy(root.resolve("runtime"), b.resolve("runtime"));
    String ext = Stream.of("annotations", "gson", "jline", "lsp4j", "mail", "prettier4j").map(x -> root.resolve("ext").resolve(x).toString()).collect(Collectors.joining(",")), libs = libs();
    run(root, work.resolve("log/translator.txt"), args(TOOL, "-Xmx40g", l, "-cp", work.resolve("translator"), "stla.Main", "--unchecked", "true", "--lib", root.resolve("jdk"), "--ext", ext, "--src", here.resolve("native"), "--src", work.resolve("tree"), "--nameless", root.resolve("ext/community"), "--cp", libs, "--resources", r, "--suids", root.resolve("translator/suids.txt"), "--reflect", "org.backuity.clist.Command!,at.forsyte.apalache.tla.tooling.opt.!", "--starts", "tojava.Main", "--out", b));
    for (String x : Files.readAllLines(work.resolve("log/translator.txt"))) if (x.startsWith("LOST") || x.startsWith("BUG") || x.contains("error:")) throw new IOException("see log/translator.txt: " + x);
    clean(b.resolve("z3")); copy(root.resolve("cpp/z3-4.14"), b.resolve("z3")); Files.copy(here.resolve("z3/z3native.txt"), b.resolve("runtime/z3native.blood"), StandardCopyOption.REPLACE_EXISTING); Files.copy(root.resolve("package.blood"), b.resolve("package.blood"), StandardCopyOption.REPLACE_EXISTING); Files.writeString(b.resolve("workspace.blood"), "Workspace { members: [\".\", \"z3\"] }\n");
    String service = Files.readString(here.resolve("z3/service.txt")), os = Files.readString(b.resolve("runtime/native/os.blood")); int i = os.indexOf("}\n", os.indexOf("service Os {")); Files.writeString(b.resolve("runtime/native/os.blood"), os.substring(0, i) + service + os.substring(i)); StringBuilder s = new StringBuilder("symbols: ["); for (Matcher m = Pattern.compile("\"(z3b_\\w+)\"").matcher(service); m.find(); ) s.append('"').append(m.group(1)).append("\", ");
    replace(b.resolve("package.blood"), "symbols: [", s.toString()); replace(b.resolve("package.blood"), "    entry: \"stla.main\"\n", "    entry: \"stla.main\"\n    deps: [Dep { name: \"z3\", source: .Path { path: \"z3\" }, allow_ffi: true }]\n");
    // More than 16,383 classes: one bit more for the number of the class, one fewer for how often a thread entered a monitor again.
    Matcher m = Pattern.compile("CLASS_COUNT: u32 = (\\d+)").matcher(Files.readString(b.resolve("gen/classes.blood"))); if (!m.find()) throw new IOException("no classes");
    if (Integer.parseInt(m.group(1)) > 16383) { Path h = b.resolve("runtime/heap.blood"), y = b.resolve("runtime/thread.blood"); String[][] c = {{"CLASS_MASK: u32 = 0x3fff", "CLASS_MASK: u32 = 0x7fff"}, {"COLOR_BIT: u32 = 0x4000", "COLOR_BIT: u32 = 0x8000"}}, d = {{"M_ALL: u32 = 0xffff8000", "M_ALL: u32 = 0xffff0000"}, {"M_OWNER: u32 = 0x03ff8000", "M_OWNER: u32 = 0x07ff0000"}, {"M_AT: u32 = 15", "M_AT: u32 = 16"}, {"M_AGAIN: u32 = 0x7c000000", "M_AGAIN: u32 = 0x78000000"}, {"M_ONE: u32 = 0x04000000", "M_ONE: u32 = 0x08000000"}}; for (String[] x : c) replace(h, "pub const " + x[0] + "\n", "pub const " + x[1] + "\n"); for (String[] x : d) replace(y, "pub const " + x[0] + "\n", "pub const " + x[1] + "\n"); }
  }

  static void program(List<String> options) throws Exception { Path b = work.resolve("blood"); clean(b.resolve(".blood")); run(b, null, args("blood", "build", options, "-o", work.resolve("apalache-mc" + (options.contains("windows-x64") ? ".exe" : "")))); }

  static String[] JARS() { return ("""
      org.scala-lang:scala-library:2.13.18 org.scala-lang:scala-reflect:2.13.18 org.scala-lang.modules:scala-parser-combinators_2.13:2.4.0 org.scala-lang.modules:scala-collection-contrib_2.13:0.3.0
      com.lihaoyi:geny_2.13:1.1.1 com.lihaoyi:upickle-core_2.13:4.3.2 com.lihaoyi:ujson_2.13:4.3.2 com.lihaoyi:upack_2.13:4.3.2
      com.lihaoyi:upickle-implicits_2.13:4.3.2 com.lihaoyi:upickle_2.13:4.3.2 org.scalaz:scalaz-core_2.13:7.3.5 org.bitbucket.inkytonik.kiama:kiama_2.13:2.5.1
      org.backuity.clist:clist-core_2.13:3.5.1 org.backuity.clist:clist-macros_2.13:3.5.1 com.typesafe.scala-logging:scala-logging_2.13:3.9.6 org.slf4j:slf4j-api:2.0.18
      ch.qos.logback:logback-classic:1.5.32 ch.qos.logback:logback-core:1.5.32 com.google.inject:guice:7.0.0 jakarta.inject:jakarta.inject-api:2.0.1
      com.fasterxml.jackson.core:jackson-core:2.22.3 com.fasterxml.jackson.core:jackson-databind:2.22.3 com.fasterxml.jackson.core:jackson-annotations:2.22 commons-io:commons-io:2.22.0
      org.apache.commons:commons-configuration2:2.15.0 org.apache.commons:commons-lang3:3.20.0 org.apache.commons:commons-text:1.15.0 commons-logging:commons-logging:1.3.6
      tools.aqua:z3-turnkey:4.14.1 org.backuity:ansi-interpolator_2.13:1.1.0
      aopalliance:aopalliance:1.0 com.google.guava:guava:33.3.1-android
      """).trim().split("\\s+"); }
}
