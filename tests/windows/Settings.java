import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;

/**
 * The program beside Java, with other settings of the machine: `java -cp CLASSES Settings PROGRAM JAR MODELS OUT [PART]`, where CLASSES has this file and Release.java, JAR is TLC's, and PART is `models`, `zones`, `languages` or `consoles` if only that shall run.
 *
 * On Windows it sets each time zone that the system knows, some languages, and some code pages of a console, and asks both sides what they make of that. The first two are settings of the user or of the whole machine; at the end they are as before.
 * On other systems the variables TZ and LC_ALL stand for them; a language that the system does not have says nothing there. Then it runs the models of MODELS that have letters outside of ASCII with some encodings, and one in folders whose names have such letters. The exit code is 0 only if nothing differs.
 */
public class Settings {
  static final boolean WINDOWS = File.separatorChar == '\\';
  static final String JAVA = System.getProperty("java.home") + File.separator + "bin" + File.separator + "java", LETTERS = "\u00e9 \u20ac \u4e2d \u0416 \u03a9 \u00df \ud83d\ude00 \ud83d end";

  /** What this Java, or the program, makes of the settings: into a file in UTF-8, and some letters to both outputs. */
  static void says(String file) throws Exception {
    try (PrintStream o = new PrintStream(new FileOutputStream(file), true, "UTF-8")) {
      TimeZone z = TimeZone.getDefault();
      for (String k : new String[] {"user.language", "user.country", "user.script", "user.variant", "user.language.display", "user.country.display", "user.script.display", "user.language.format", "user.country.format", "user.script.format", "user.variant.format", "user.timezone", "native.encoding", "sun.jnu.encoding", "stdout.encoding", "stderr.encoding", "file.encoding", "line.separator"})
        o.println(k + " " + String.valueOf(System.getProperty(k)).replace("\r", "CR").replace("\n", "LF"));
      o.println(Locale.getDefault() + " " + Locale.getDefault(Locale.Category.DISPLAY) + " " + Locale.getDefault(Locale.Category.FORMAT));
      o.println(z.getID() + ", " + z.getDisplayName(false, TimeZone.LONG, Locale.US) + ", " + z.getDisplayName(true, TimeZone.LONG, Locale.US));
      // The first of January and the first of July 2027, noon.
      for (long t : new long[] {1798804800000L, 1814443200000L}) { Date d = new Date(t); o.println(z.getOffset(t) + " " + z.inDaylightTime(d) + " " + d + String.format(" %tc | %tF %<tT %<tZ | %,d %.3f", d, d, 1234567, 1.5)); }
      o.println("console " + (System.console() != null) + ", output " + System.out.charset() + ", errors " + System.err.charset());
    }
    System.out.println(LETTERS);
    System.err.println(LETTERS);
  }

  static int asked;
  static List<String> command(String who, String program, String... words) { List<String> l = new ArrayList<>(who.equals("java") ? List.of(JAVA) : List.of(program)); l.addAll(List.of(words)); return l; }
  static byte[] run(Path dir, Map<String, String> env, int[] code, List<String> c) throws Exception {
    Path o = Files.createTempFile("out", ".txt");
    ProcessBuilder b = new ProcessBuilder(c).directory(dir.toFile()).redirectErrorStream(true).redirectOutput(o.toFile()).redirectInput(new File(WINDOWS ? "NUL" : "/dev/null"));
    b.environment().putAll(env);
    Process p = b.start();
    boolean end = p.waitFor(60, TimeUnit.SECONDS);
    if (!end) p.destroyForcibly().waitFor();
    code[0] = end ? p.exitValue() : Integer.MIN_VALUE;
    byte[] r = Files.readAllBytes(o);
    Files.delete(o);
    return r;
  }
  static void must(Path dir, String... c) throws Exception { int[] code = new int[1]; byte[] r = run(dir, Map.of(), code, List.of(c)); if (code[0] != 0) throw new IOException(String.join(" ", c) + ": exit code " + code[0] + ", " + new String(r, Release.BYTES)); }
  static String show(byte[] b) { StringBuilder s = new StringBuilder(); for (byte x : b) s.append(x >= 32 && x < 127 || x == 10 ? "" + (char) x : String.format("<%02x>", x)); return s.toString(); }

  /** Asks both sides, without a console. */
  static boolean same(String what, Path dir, Map<String, String> env, String program, String classes) throws Exception {
    byte[][] out = new byte[2][], file = new byte[2][];
    int[][] code = new int[2][1];
    int i = 0;
    for (String who : new String[] {"java", "ours"}) {
      Path f = Files.createTempFile("says", ".txt");
      out[i] = run(dir, env, code[i], command(who, program, "-cp", classes, "Settings", "says", f.toString()));
      file[i++] = Files.readAllBytes(f);
      Files.delete(f);
    }
    return compare(what, code, out, file);
  }
  static boolean compare(String what, int[][] code, byte[][] out, byte[][] file) {
    asked++;
    // Java may always say something about its options first, but not here.
    if (code[0][0] != 0 || file[0].length == 0) { Release.say(false, what + ": Java ended with " + code[0][0] + " and said\n" + show(out[0])); return false; }
    if (code[0][0] == code[1][0] && Arrays.equals(out[0], out[1]) && Arrays.equals(file[0], file[1])) return true;
    Release.say(false, what + ": exit code " + code[1][0] + ", the program says\n" + show(file[1]) + show(out[1]) + "  and Java\n" + show(file[0]) + show(out[0]));
    return false;
  }

  static void zones(Path dir, String program, String classes) throws Exception {
    List<String> names = new ArrayList<>();
    int good = 0;
    if (WINDOWS) {
      int[] code = new int[1];
      String old = new String(run(dir, Map.of(), code, List.of("tzutil", "/g")), Release.BYTES).trim();
      for (String s : new String(run(dir, Map.of(), code, List.of("tzutil", "/l")), Release.BYTES).split("\r?\n")) if (!s.isBlank() && !s.startsWith("(UTC")) names.add(s.trim());
      names.add("W. Europe Standard Time_dstoff");
      try { for (String s : names) { must(dir, "tzutil", "/s", s); if (same("the time zone " + s, dir, Map.of(), program, classes)) good++; } } finally { must(dir, "tzutil", "/s", old); }
    } else {
      for (String s : TimeZone.getAvailableIDs()) if (s.contains("/") && !s.startsWith("SystemV/") && Math.floorMod(s.hashCode(), 6) == 0) names.add(s);
      for (String s : names) if (same("the time zone " + s, dir, Map.of("TZ", s), program, classes)) good++;
    }
    Release.say(good == names.size() && good > 40, good + " of " + names.size() + " time zones as in Java");
  }
  static void languages(Path dir, String program, String classes) throws Exception {
    // Those of another language than the messages of the system, of the same one, and names with a script, a variant, a region of several countries, or a way to sort.
    String[] names = {"de-DE", "ru-RU", "ja-JP", "zh-CN", "zh-TW", "el-GR", "tr-TR", "hi-IN", "ar-EG", "he-IL", "id-ID", "nb-NO", "nn-NO", "pt-BR", "fr-CA", "en-US", "en-GB", "en-AU", "en-IN", "en-029", "sr-Latn-RS", "sr-Cyrl-RS", "uz-Cyrl-UZ", "az-Latn-AZ", "pa-Arab-PK", "ca-ES-valencia", "es-419", "es-ES_tradnl", "de-DE_phoneb", "en-DE", "en-SE", "de-US", "mn-Mong-CN", "chr-Cher-US", "ff-Latn-SN"};
    if (!WINDOWS) names = java.util.Arrays.copyOf(names, 24);
    int good = 0;
    if (WINDOWS) {
      int[] code = new int[1];
      String old = new String(run(dir, Map.of(), code, List.of("powershell", "-NoProfile", "-Command", "(Get-Culture).Name")), Release.BYTES).trim();
      try { for (String s : names) { must(dir, "powershell", "-NoProfile", "-Command", "Set-Culture " + s); if (same("the language " + s, dir, Map.of(), program, classes)) good++; } } finally { must(dir, "powershell", "-NoProfile", "-Command", "Set-Culture " + old); }
    } else for (String s : names) if (same("the language " + s, dir, Map.of("LC_ALL", s.matches("..-....-..") ? s.substring(0, 2) + s.substring(7).replace('-', '_') + ".UTF-8@" + s.substring(3, 7).toLowerCase(Locale.ROOT) : s.replace('-', '_') + ".UTF-8"), program, classes)) good++;
    Release.say(good == names.length, good + " of " + names.length + " languages as in Java");
  }
  static void consoles(Path dir, String program, String classes) throws Exception {
    int good = 0;
    int[] pages = {437, 850, 1251, 1252, 932, 65001};
    for (int p : pages) {
      byte[][] file = new byte[2][];
      int[][] code = new int[2][1];
      int i = 0;
      for (String who : new String[] {"java", "ours"}) {
        Path f = Files.createTempFile("says", ".txt"), c = dir.resolve("console.cmd");
        Files.writeString(c, "@chcp " + p + " > NUL\r\n@\"" + (who.equals("java") ? JAVA + ".exe" : program) + "\" -cp \"" + classes + "\" Settings says \"" + f + "\"\r\n@exit %ERRORLEVEL%\r\n", Release.BYTES);
        run(dir, Map.of(), code[i], List.of("cmd", "/c", "start", "/wait", "cmd", "/c", "console.cmd"));
        file[i++] = Files.readAllBytes(f);
        Files.delete(f);
      }
      if (!new String(file[0], StandardCharsets.UTF_8).contains("console true")) Release.say(false, "Java had no console with code page " + p + "\n" + show(file[0]));
      else if (compare("a console with code page " + p, code, new byte[2][0], file)) good++;
    }
    Release.say(good == pages.length, good + " of " + pages.length + " code pages of a console as in Java");
  }

  static String model(Path dir, String program, String jar, String name, List<String> options) throws Exception {
    List<List<String>> said = new ArrayList<>();
    String[] first = new String[2]; // the line with the path of the specification
    int[][] code = new int[2][1];
    int i = 0;
    for (String who : new String[] {"java", "ours"}) {
      List<String> c = command(who, program, "-XX:+UseSerialGC", "-Xmx1g", "-Xss8m");
      c.addAll(options);
      c.addAll(who.equals("java") ? List.of("-cp", jar) : List.of("-Dstla.compile.estimate=true"));
      c.addAll(List.of("tlc2.TLC", "-fp", "1", "-seed", "5", "-noTE", "-metadir", "m" + i, name));
      // One byte is one character here, so nothing gets lost in the comparison.
      String o = new String(run(dir, Map.of(), code[i], c), Release.BYTES);
      first[i++] = o.lines().filter(l -> l.startsWith("Parsing file ")).findFirst().orElse("no path");
      said.add(Release.plain(o, dir.toString()));
    }
    if (code[0][0] == Integer.MIN_VALUE || said.get(0).size() < 8) return "Java was not through, or said nothing: " + said.get(0);
    if (code[0][0] != code[1][0]) return "exit code " + code[1][0] + " and not " + code[0][0];
    if (!first[0].equals(first[1])) return "the path is written as\n    " + show(first[1].getBytes(Release.BYTES)) + "\n  and not\n    " + show(first[0].getBytes(Release.BYTES));
    List<String> u = said.get(0), v = said.get(1);
    for (int k = 0; k < Math.max(u.size(), v.size()); k++) { String q = k < u.size() ? u.get(k) : "(end)", r = k < v.size() ? v.get(k) : "(end)"; if (!q.equals(r)) return "line " + (k + 1) + " is\n    " + show(r.getBytes(Release.BYTES)) + "\n  and not\n    " + show(q.getBytes(Release.BYTES)); }
    return null;
  }
  static void models(Path models, String program, String jar) throws Exception {
    ExecutorService x = Executors.newFixedThreadPool(4, r -> { Thread t = new Thread(r); t.setDaemon(true); return t; });
    Map<String, Future<String>> f = new LinkedHashMap<>();
    try (var s = Files.list(models)) {
      for (Path p : (Iterable<Path>) s.sorted()::iterator) {
        String n = p.getFileName().toString();
        if (!n.endsWith(".tla") || !Files.exists(models.resolve(n.replace(".tla", ".cfg"))) || Files.readString(p, Release.BYTES).chars().allMatch(c -> c < 128)) continue;
        for (String e : new String[] {"", "Cp437", "Cp1252", "Cp1253", "GBK", "UTF-8"}) f.put(n.replace(".tla", "") + ", encoding " + (e.isEmpty() ? "of the system" : e), x.submit(() -> {
          Path d = Files.createTempDirectory("letters");
          try {
            Release.copy(models, d, java.util.regex.Pattern.compile(".*\\.tla"));
            Files.copy(models.resolve(n.replace(".tla", ".cfg")), d.resolve(n.replace(".tla", ".cfg")));
            return model(d, program, jar, n.replace(".tla", ""), e.isEmpty() ? List.of() : List.of("-Dstdout.encoding=" + e, "-Dstderr.encoding=" + e));
          } finally { Release.kill(d.toFile()); }
        }));
      }
    }
    // Names of folders: with letters that the system's own encoding has, with others, and with blanks.
    for (String name : new String[] {"Gr\u00fc\u00dfe \u00e9", "\u03a9 \u4e2d\u6587", "a  b", "x (1) & y"}) f.put("a folder with the name " + show(name.getBytes(StandardCharsets.UTF_8)), x.submit(() -> {
      Path t = Files.createTempDirectory("folder"), d = Files.createDirectories(t.resolve(name));
      try {
        Files.writeString(d.resolve("MySpec.tla"), "---- MODULE MySpec ----\nEXTENDS Naturals\nVARIABLE x\nInit == x = 0\nNext == x < 5 /\\ x' = x + 1\nInv == x < 4\n====\n");
        Files.writeString(d.resolve("MySpec.cfg"), "INIT Init\nNEXT Next\nINVARIANT Inv\n");
        return model(d, program, jar, "MySpec", List.of());
      } finally { Release.kill(t.toFile()); }
    }));
    int good = 0;
    for (var e : f.entrySet()) {
      String r;
      try { r = e.getValue().get(); } catch (ExecutionException z) { r = "the check failed: " + z.getCause(); }
      if (r == null) good++; else Release.say(false, e.getKey() + ": " + r);
    }
    Release.say(good == f.size() && good > 40, good + " of " + f.size() + " runs with letters outside of ASCII as in Java");
  }

  public static void main(String[] a) {
    try {
      if (a.length == 2 && a[0].equals("says")) { says(a[1]); return; }
      Thread end = new Thread(() -> { try { Thread.sleep(30 * 60000L); } catch (InterruptedException e) { return; } System.out.println("WRONG: not through after 30 minutes"); Runtime.getRuntime().halt(1); });
      end.setDaemon(true);
      end.start();
      String program = Path.of(a[0]).toAbsolutePath().toString(), jar = Path.of(a[1]).toAbsolutePath().toString(), classes = System.getProperty("classes", Path.of(System.getProperty("java.class.path")).toAbsolutePath().toString());
      Path dir = Files.createTempDirectory("settings");
      String part = a.length > 4 ? a[4] : "";
      if (part.isEmpty() || part.equals("models")) models(Path.of(a[2]).toAbsolutePath(), program, jar);
      if (part.isEmpty() || part.equals("zones")) zones(dir, program, classes);
      if (part.isEmpty() || part.equals("languages")) languages(dir, program, classes);
      if (WINDOWS && (part.isEmpty() || part.equals("consoles"))) consoles(dir, program, classes);
      Release.kill(dir.toFile());
      System.out.println(Release.bad == 0 ? "The same as Java with all settings, " + asked + " times asked." : "WITH OTHER SETTINGS SOMETHING DIFFERS: " + Release.bad + " wrong");
    } catch (Throwable e) { e.printStackTrace(System.out); System.out.println("WRONG: the check itself failed"); System.exit(1); }
    System.exit(Release.bad == 0 ? 0 : 1);
  }
}
