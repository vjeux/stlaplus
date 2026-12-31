import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.stream.Stream;
import java.util.zip.*;
import javax.tools.ToolProvider;

/**
 * Runs command lines with Java and with the port, and compares exit code, output and error output: the options of `java`, its variables, `@FILE`, class paths, `-jar`, memory, assertions,
 * and what the memory says when it is full.
 *
 *     java tests/lang/options/Lines.java JAVA PORT [REGEX]
 *
 * `lines.txt` has the command lines: words with blanks between, in quotes to keep them, and variables of the environment in front. `FILES=N` isn't one of these: it lets the program have only N open files at first. `files.txt` and `jars.txt` have the files that they name,
 * and `src` the classes. Everything lies in a new directory, which goes away at the end.
 */
public class Lines {
  public static void main(String[] a) throws Exception {
    Path here = Path.of("tests/lang/options"), dir = Files.createTempDirectory("lines");
    try {
      prepare(here, dir);
      ExecutorService x = Executors.newFixedThreadPool(Math.min(24, Runtime.getRuntime().availableProcessors()));
      Map<String, List<Future<String>>> all = new LinkedHashMap<>();
      for (String l : Files.readAllLines(here.resolve("lines.txt"))) if (!l.isBlank() && (a.length < 3 || l.matches(a[2]))) all.put(l, List.of(x.submit(() -> run(a[0], l, dir)), x.submit(() -> run(a[1], l, dir))));
      int same = 0;
      for (Map.Entry<String, List<Future<String>>> e : all.entrySet()) {
        String j = e.getValue().get(0).get(), p = e.getValue().get(1).get();
        if (clean(j).equals(clean(p))) same++; else System.out.println(e.getKey() + "\n  java " + j.replace("\n", "\n    ") + "\n  port " + p.replace("\n", "\n    "));
      }
      x.shutdown();
      System.out.println(all.size() + " command lines, " + same + " the same, " + (all.size() - same) + " different");
      System.exit(same == all.size() && same > 0 ? 0 : 1);
    } finally { try (Stream<Path> s = Files.walk(dir)) { s.sorted(Comparator.reverseOrder()).forEach(p -> { p.toFile().setReadable(true); p.toFile().delete(); }); } }
  }

  /** What each program calls by its own name. */
  static String clean(String s) {
    return s.replaceAll("(?s)[Uu]sage: (java|stla) \\[options\\].*?(?=\\nerr: |$)", "USAGE").replaceAll("(?s)\\s+-Xbatch .*?(?=\\nerr: |$)", " USAGE")
        .replaceAll("(openjdk|sTLA\\+) full version \"[^\"]*\"", "FULL").replaceAll("(?s)(openjdk|sTLA\\+) version \"[^\"]*\"( [^\n]*\nOpenJDK Runtime[^\n]*\nOpenJDK 64-Bit[^\n]*|\nRelease [^\n]*)?", "VERSION")
        .replaceAll("openjdk 21[^\n]*\nOpenJDK Runtime[^\n]*\nOpenJDK 64-Bit[^\n]*|openjdk 21[^\n]*LTS|sTLA\\+ 21\\.0\\.13(\nRelease [^\n]*)?", "SHORT")
        .replaceAll("heap=\\d+", "heap=N").replaceAll("\n\\s+at [\\w.$/]+[^\n]*", "").replaceAll("[A-Z][a-z]{2} \\d+, \\d{4} [\\d:]+ [AP]M", "DATE");
  }

  static List<String> words(String l) {
    List<String> w = new ArrayList<>();
    StringBuilder b = null;
    boolean q = false;
    for (char c : l.toCharArray()) {
      if (c == '\'') { q = !q; if (b == null) b = new StringBuilder(); }
      else if (c == ' ' && !q) { if (b != null) w.add(b.toString()); b = null; }
      else { if (b == null) b = new StringBuilder(); b.append(c == '~' && q ? '\n' : c); }
    }
    if (b != null) w.add(b.toString());
    return w;
  }
  static String run(String program, String line, Path dir) throws Exception {
    List<String> c = new ArrayList<>(List.of(program));
    Map<String, String> env = new HashMap<>();
    for (String w : words(line)) if (c.size() == 1 && w.matches("[A-Z_]+=(?s).*")) env.put(w.substring(0, w.indexOf('=')), w.substring(w.indexOf('=') + 1)); else c.add(w);
    // The shell sets the limit for itself, and then it becomes the program.
    String files = env.remove("FILES"); if (files != null) c.addAll(0, List.of("sh", "-c", "ulimit -S -n " + files + " && exec \"$@\"", "sh"));
    ProcessBuilder b = new ProcessBuilder(c).directory(dir.toFile()).redirectInput(new File("/dev/null"));
    b.environment().keySet().removeAll(List.of("CLASSPATH", "JAVA_TOOL_OPTIONS", "_JAVA_OPTIONS", "JDK_JAVA_OPTIONS"));
    b.environment().putAll(env);
    File o = File.createTempFile("lines", ".out"), e = File.createTempFile("lines", ".err");
    Process p = b.redirectOutput(o).redirectError(e).start();
    boolean ended = p.waitFor(60, TimeUnit.SECONDS);
    if (!ended) p.destroyForcibly().waitFor();
    String s = "exit " + (ended ? "" + p.exitValue() : "never") + "\nout: " + text(o) + "\nerr: " + text(e);
    o.delete();
    e.delete();
    return s;
  }
  static String text(File f) throws IOException { String s = Files.readString(f.toPath(), StandardCharsets.ISO_8859_1).stripTrailing(); return s.length() > 3000 ? s.substring(0, 3000) + "..." : s; }

  static byte[] bytes(String s) {
    ByteArrayOutputStream o = new ByteArrayOutputStream();
    for (int i = 0; i < s.length(); i++) {
      char c = s.charAt(i);
      if (c != '\\') { o.write(c); continue; }
      c = s.charAt(++i);
      if (c == 'x') { o.write(Integer.parseInt(s.substring(i + 1, i + 3), 16)); i += 2; } else o.write(c == 'n' ? '\n' : c == 'r' ? '\r' : c == 't' ? '\t' : c);
    }
    return o.toByteArray();
  }
  static void jar(Path to, Object... entries) throws IOException {
    Files.createDirectories(to.getParent());
    try (ZipOutputStream z = new ZipOutputStream(Files.newOutputStream(to))) { for (int i = 0; i < entries.length; i += 2) { z.putNextEntry(new ZipEntry((String) entries[i])); z.write((byte[]) entries[i + 1]); z.closeEntry(); } }
  }
  static byte[] join(byte[]... b) { ByteArrayOutputStream o = new ByteArrayOutputStream(); for (byte[] x : b) o.writeBytes(x); return o.toByteArray(); }
  static void copy(Path from, Path to) throws IOException { Files.createDirectories(to.getParent()); Files.copy(from, to, StandardCopyOption.REPLACE_EXISTING); }

  /** Makes all files that the command lines name. */
  static void prepare(Path here, Path dir) throws Exception {
    List<String> c = new ArrayList<>(List.of("-nowarn", "-d", dir.toString()));
    try (Stream<Path> s = Files.walk(here.resolve("src"))) { s.filter(p -> p.toString().endsWith(".java")).forEach(p -> c.add(p.toString())); }
    if (ToolProvider.getSystemJavaCompiler().run(null, null, null, c.toArray(new String[0])) != 0) throw new IllegalStateException("cannot compile src");
    byte[] in = Files.readAllBytes(dir.resolve("In.class")), in2 = Files.readAllBytes(dir.resolve("p/q/In2.class"));
    String mf = "META-INF/MANIFEST.MF";
    for (String l : Files.readAllLines(here.resolve("files.txt"))) if (!l.startsWith("#")) { int t = l.indexOf('\t'); Files.write(dir.resolve(l.substring(0, t)), bytes(l.substring(t + 1))); }
    for (String l : Files.readAllLines(here.resolve("jars.txt"))) if (!l.startsWith("#")) {
      int t = l.indexOf('\t');
      String n = l.substring(0, t);
      byte[] m = bytes(l.substring(t + 1));
      if (n.startsWith("mf/c")) jar(dir.resolve(n), mf, m, "In.class", in, "p/q/In2.class", in2); else jar(dir.resolve(n), mf, m, "In.class", in);
    }
    // Jars that are damaged, or no jars.
    byte[] good = Files.readAllBytes(dir.resolve("in.jar"));
    Files.write(dir.resolve("notjar.jar"), "hello\n".getBytes());
    Files.write(dir.resolve("zero.jar"), new byte[0]);
    Files.write(dir.resolve("cut.jar"), Arrays.copyOf(good, 100));
    Files.write(dir.resolve("cut2.jar"), Arrays.copyOf(good, good.length - 10));
    Files.write(dir.resolve("pre.jar"), join("junk\n".getBytes(), good));
    Files.write(dir.resolve("post.jar"), join(good, "junk\n".getBytes()));
    Files.write(dir.resolve("b15.jar"), join(good, "x".getBytes()));
    jar(dir.resolve("nomf.jar"), "In.class", in);
    jar(dir.resolve("b14.jar"), "In.class", in, "meta-inf/manifest.mf", "Main-Class: In\n".getBytes());
    Files.write(dir.resolve("noread.jar"), good);
    dir.resolve("noread.jar").toFile().setReadable(false);
    // Directories for `DIR/*`.
    Path jar = dir.resolve("in.jar");
    for (String s : new String[] {"wd/a.jar", "wd/B.JAR", "wd/c.Jar", "wd/.h.jar", "wd/sub/s.jar", "wd/st/*", "wx/a/.jar", "wx/a/x:y.jar", "wx/a/z.jar", "wx/b/*", "wx/b/z.jar", "wx/c/q.jar.bak", "wx/d*/k.jar"}) copy(jar, dir.resolve(s));
    for (String s : new String[] {"dir", "wd/d.jar", "wd/empty", "wx/e"}) Files.createDirectories(dir.resolve(s));
    Files.writeString(dir.resolve("wd/n.txt"), "x\n");
    copy(dir.resolve("In.class"), dir.resolve("wd/lit/In.class"));
    Files.createSymbolicLink(dir.resolve("wx/e/link.jar"), Path.of("../../in.jar"));
    Files.createSymbolicLink(dir.resolve("wx/e/broken.jar"), Path.of("nowhere"));
    // Classes: `dr` some with a wrong or without a main method, `dr/bad` files that are no such class.
    for (String s : new String[] {"Init", "NoMain", "BadInit", "Inst", "Ret", "p/q/In2"}) copy(dir.resolve(s + ".class"), dir.resolve("dr/" + s + ".class"));
    for (String s : new String[] {"Sub", "Up", "Low", "Priv", "Itf"}) copy(dir.resolve(s + ".class"), dir.resolve("dr/bad/" + s + ".class"));
    for (String s : new String[] {"Lo", "LoUp", "Li", "LiUp", "Names", "Names$K", "N2"}) copy(dir.resolve(s + ".class"), dir.resolve("fn/" + s + ".class"));
    copy(dir.resolve("Oom.class"), dir.resolve("om/Oom.class"));
    byte[] init = Files.readAllBytes(dir.resolve("Init.class")), later = init.clone();
    later[7] = 80;
    Path bad = dir.resolve("dr/bad");
    Files.write(bad.resolve("Other.class"), init);
    Files.write(bad.resolve("In2.class"), in2);
    Files.write(bad.resolve("Cut.class"), Arrays.copyOf(init, 60));
    Files.write(bad.resolve("Junk.class"), "nonsense".getBytes());
    Files.write(bad.resolve("Empty.class"), new byte[0]);
    Files.write(bad.resolve("Ver.class"), later);
  }
}
