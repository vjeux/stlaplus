import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;

/** Ref JAR|PROGRAM LINES OUT N [WORD...]: runs Java's tools with the command lines in LINES/lines.txt, each one in a copy of LINES, or for each .cfg below LINES if there is no such file. OUT gets what they print as it is, the exit code, how long that took (`ms N`, for the limit in `Release.java`) and which files are there afterwards. */
public class Ref {
  static void copy(Path a, Path b) throws IOException { try (var s = Files.walk(a)) { for (Path p : (Iterable<Path>) s::iterator) { Path q = b.resolve(a.relativize(p).toString()); if (Files.isDirectory(p)) Files.createDirectories(q); else Files.copy(p, q); } } }
  static void kill(File f) { File[] l = f.listFiles(); if (l != null) for (File g : l) kill(g); f.delete(); }
  /** For the models of a folder: one copy of it for each thread, and after each model only what was there before stays. To copy everything for each of them took most of the time. Command lines of their own can change their files, so each of these gets a copy. */
  static final ThreadLocal<Path> FOLDER = new ThreadLocal<>(); static final List<Path> folders = Collections.synchronizedList(new ArrayList<>());
  static Path folder(Path in) throws IOException { Path d = FOLDER.get(); if (d == null) { d = Files.createTempDirectory("ref"); folders.add(d); copy(in, d); FOLDER.set(d); } return d; }
  static void clean(Path d, Set<String> was) { File[] l = d.toFile().listFiles(); if (l != null) for (File g : l) if (!was.contains(g.getName())) kill(g); }
  public static void main(String[] a) throws Exception {
    Path in = Path.of(a[1]).toAbsolutePath(), out = Path.of(a[2]).toAbsolutePath(); Files.createDirectories(out); List<String> l = new ArrayList<>(); Path t = in.resolve("lines.txt"); boolean all = Files.exists(t);
    if (all) l = Files.readAllLines(t); else try (var s = Files.list(in)) { for (Path p : (Iterable<Path>) s.sorted()::iterator) if (p.toString().endsWith(".cfg")) { String n = p.getFileName().toString().replace(".cfg", ""); l.add("tlc2.TLC -fp 1 -seed 5 -noTE -metadir m " + n); } }
    ExecutorService x = Executors.newFixedThreadPool(Integer.parseInt(a[3])); List<Future<?>> f = new ArrayList<>(); String java = System.getProperty("java.home") + File.separator + "bin" + File.separator + "java";
    for (int i = 0; i < l.size(); i++) { int no = i; String c = l.get(i); if (c.isBlank() || c.startsWith("#")) continue; f.add(x.submit(() -> { String n = all ? String.format("%03d", no) : c.substring(c.lastIndexOf(' ') + 1); Path d = all ? Files.createTempDirectory("ref") : folder(in); final Set<String> was = new HashSet<>(); try { if (all) copy(in, d); try (var s = Files.walk(in)) { s.forEach(q -> was.add(in.relativize(q).toString())); }
      List<String> w = new ArrayList<>(a[0].endsWith(".jar") ? List.of(java, "-XX:+UseSerialGC", "-Xmx1g", "-Xss8m", "-cp", Path.of(a[0]).toAbsolutePath().toString()) : List.of(Path.of(a[0]).toAbsolutePath().toString(), "-XX:+UseSerialGC", "-Xmx1g", "-Xss8m")); List<String> v = new ArrayList<>(Arrays.asList(c.trim().split(" +"))); int at = 0; while (v.get(at).startsWith("-")) at++; if (v.get(at).equals("tlc2.TLC") && !v.get(v.size() - 1).startsWith("-")) for (String q : new String[] {"-seed", "-fp"}) if (!v.contains(q)) v.addAll(at + 1, List.of(q, "1")); if (System.getProperty("more") != null) w.addAll(Arrays.asList(System.getProperty("more").split(" "))); w.addAll(v); Path o = out.resolve(n + ".out"); Process p = new ProcessBuilder(w).directory(d.toFile()).redirectErrorStream(true).redirectOutput(o.toFile()).redirectInput(new File(System.getProperty("os.name").startsWith("Win") ? "NUL" : "/dev/null")).start();
      long began = System.nanoTime(); boolean e = p.waitFor(40, TimeUnit.SECONDS); if (!e) p.destroyForcibly().waitFor(); StringBuilder b = new StringBuilder(String.join(" ", v) + "\n" + (e ? "exit " + p.exitValue() : "LATE") + "\nin " + d + "\nms " + (System.nanoTime() - began) / 1000000 + "\n"); try (var s = Files.walk(d)) { for (Path q : (Iterable<Path>) s.sorted()::iterator) if (!was.contains(d.relativize(q).toString())) b.append(d.relativize(q)).append(' ').append(Files.isDirectory(q) ? "folder" : "" + Files.size(q)).append('\n'); }
      Files.writeString(out.resolve(n + ".end"), b); } finally { if (all) kill(d.toFile()); else clean(d, was); } return null; })); }
    int bad = 0; for (Future<?> q : f) try { q.get(); } catch (ExecutionException e) { bad++; System.out.println(e.getCause()); } x.shutdown(); for (Path d : folders) kill(d.toFile()); System.out.println(f.size() + " command lines, " + bad + " could not be run");
  }
}
