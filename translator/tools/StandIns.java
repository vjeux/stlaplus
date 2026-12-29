import java.io.*; import java.nio.file.*; import java.security.MessageDigest; import java.util.*; import java.util.regex.*; import java.util.stream.*; import java.util.zip.*;
/**
 * StandIns REPOSITORY SOURCES OUT JAR...: writes resources/stand-ins.txt, the list of the classes that stand for some on the class path (jdk/java/lang/StandIns.java).
 *
 * REPOSITORY is a checkout of the CommunityModules with all tags, SOURCES the folder with the sources that are translated, JAR a release (its file has the name of its tag). A class file of a release counts for a class if the sources of the class and of all
 * classes that it uses are the same at that tag as in SOURCES, or one of OLDER. What a class uses is read from the class files of the first JAR, which has to be the release that SOURCES come from.
 */
public class StandIns {
  /** Classes that need other libraries. They are not translated, so the user's own ones run: `stla.Graph` calls this one. They have a line in the list with `=`, because a class that uses them only counts if they come from the same sources, too. */
  static final Set<String> THEIRS = Set.of("SVG$JUngraph");
  /** Sources of older releases that count, too, by their number in Git: what is different in them is done by the class in overlay/. IOUtils: a stack overflow, see `stla.Release`. */
  static final Map<String, String> OLDER = Map.of("IOUtils", "ea2df0271b");
  static final String AT = "tlc2/overrides/"; static final Map<String, byte[]> asked = new HashMap<>();
  static byte[] run(String... c) throws Exception { Process p = new ProcessBuilder(c).redirectError(ProcessBuilder.Redirect.DISCARD).start(); byte[] b = p.getInputStream().readAllBytes(); return p.waitFor() == 0 ? b : null; }
  static byte[] source(String repo, String tag, String c) throws Exception { String k = tag + ":modules/" + AT + c.replaceAll("\\$.*", "") + ".java"; if (!asked.containsKey(k)) asked.put(k, run("git", "-C", repo, "show", k)); return asked.get(k); }
  static boolean same(String repo, String tag, String sources, String c) throws Exception {
    byte[] b = source(repo, tag, c); if (b == null) return false; if (Arrays.equals(b, Files.readAllBytes(Path.of(sources, AT, c.replaceAll("\\$.*", "") + ".java")))) return true;
    MessageDigest d = MessageDigest.getInstance("SHA-1"); d.update(("blob " + b.length + "\0").getBytes()); return OLDER.containsKey(c) && HexFormat.of().formatHex(d.digest(b)).startsWith(OLDER.get(c));
  }
  static Map<String, byte[]> classes(Path jar) throws IOException { Map<String, byte[]> m = new TreeMap<>(); try (ZipFile z = new ZipFile(jar.toFile())) { for (ZipEntry e : (Iterable<ZipEntry>) z.stream().map(x -> (ZipEntry) x)::iterator) if (e.getName().startsWith(AT) && e.getName().endsWith(".class")) m.put(e.getName().substring(AT.length(), e.getName().length() - 6), z.getInputStream(e).readAllBytes()); } return m; }
  /** The classes that its constant pool names: what the interpreter would ask the class loader for. */
  static Set<String> uses(byte[] b, Set<String> all) throws IOException {
    DataInputStream d = new DataInputStream(new ByteArrayInputStream(b)); d.readInt(); d.readInt(); int n = d.readUnsignedShort(); Set<String> r = new TreeSet<>();
    for (int i = 1; i < n; i++) { int t = d.readUnsignedByte(); switch (t) { case 1: { String s = d.readUTF(); Matcher m = Pattern.compile(AT + "([\\w$]+)").matcher(s); while (m.find()) if (all.contains(m.group(1))) r.add(m.group(1)); break; } case 5: case 6: d.skipBytes(8); i++; break; case 7: case 8: case 16: case 19: case 20: d.skipBytes(2); break; case 15: d.skipBytes(3); break; default: d.skipBytes(4); } }
    return r;
  }
  public static void main(String[] a) throws Exception {
    Map<String, byte[]> now = classes(Path.of(a[3])); Set<String> mine; try (Stream<Path> w = Files.list(Path.of(a[1], AT))) { mine = w.map(p -> p.getFileName().toString()).filter(s -> s.endsWith(".java")).map(s -> s.substring(0, s.length() - 5)).collect(Collectors.toCollection(TreeSet::new)); }
    Set<String> all = now.keySet().stream().filter(c -> mine.contains(c.replaceAll("\\$.*", ""))).collect(Collectors.toCollection(TreeSet::new)); Map<String, Set<String>> uses = new TreeMap<>();
    for (String c : all) { Set<String> s = new TreeSet<>(), left = uses(now.get(c), now.keySet()); s.add(c); Deque<String> todo = new ArrayDeque<>(left); while (!todo.isEmpty()) { String x = todo.poll(); if (s.add(x)) todo.addAll(uses(now.get(x), now.keySet())); } s.remove(c); uses.put(c, s); if (!all.containsAll(s)) throw new IllegalStateException(c + " uses classes that are not translated: " + s); }
    Map<String, Set<String>> good = new TreeMap<>(); for (String c : all) good.put(c, new LinkedHashSet<>());
    for (int i = 3; i < a.length; i++) {
      String tag = Path.of(a[i]).getFileName().toString().replace(".jar", ""); Map<String, byte[]> z = classes(Path.of(a[i]));
      for (String c : all) if (z.containsKey(c)) { boolean ok = true; for (String x : Stream.concat(Stream.of(c), uses.get(c).stream()).toList()) ok &= same(a[0], tag, a[1], x); if (ok) good.get(c).add(HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(z.get(c)))); }
      if (i == 3) for (String c : all) if (good.get(c).isEmpty()) throw new IllegalStateException(c + " of " + tag + " does not come from these sources");
    }
    StringBuilder s = new StringBuilder(); for (String c : all) s.append(c).append(' ').append(THEIRS.contains(c) ? "=" : uses.get(c).isEmpty() ? "-" : String.join(",", uses.get(c))).append(' ').append(String.join(" ", good.get(c))).append('\n'); Files.writeString(Path.of(a[2]), s); System.out.println(all.size() + " classes, " + good.values().stream().mapToInt(Set::size).sum() + " class files");
  }
}
