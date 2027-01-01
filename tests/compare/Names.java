import java.io.*;
import java.lang.reflect.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;

/**
 * Whether all names have the same numbers as in TLC once a specification has been read, and again when the run is over. The numbers decide in which order a set of strings is printed and what stands in the files beside a trace. They come from the order in which names are made, so a class that begins
 * later than in TLC, or a call that is left out, changes the numbers of all names after it, and often nothing else shows that.
 *
 * `java -cp TLC.jar tests/compare/Names.java TLC.jar WHAT DIRECTORY...`, from the root of the repository, where WHAT is a directory with class files that go before those of TLC, or `bin:PROGRAM`. With `-Dend=true` the numbers when the run is over count, too; only for class files.
 *
 * One difference is known and does not count: for a module with a class in Java, TLC makes the names of the class's methods in the order in which Java lists them, and Java promises none. HotSpot takes the order of its own names in memory. So such names may change places among each other, if nothing
 * else stands between them. All names after them have TLC's numbers again.
 */
public class Names {
  /** In a process of its own: reads one specification, prints each name behind its number. With END it lets TLC run and prints them at the end. */
  public static class One {
    static void all(PrintStream out) throws Exception {
      Field t = Class.forName("util.UniqueString").getDeclaredField("internTbl"); t.setAccessible(true); Object l = t.get(null); Field u = l.getClass().getDeclaredField("table"); u.setAccessible(true); Method n = Class.forName("util.UniqueString").getMethod("getTok");
      TreeMap<Integer, String> r = new TreeMap<>(); for (Object o : (Object[]) u.get(l)) if (o != null) r.put((Integer) n.invoke(o), o.toString().replace("\n", "\\n")); for (Map.Entry<Integer, String> e : r.entrySet()) out.println("name " + e.getKey() + " " + e.getValue()); out.flush();
    }
    public static void main(String[] a) throws Exception {
      PrintStream out = System.out, none = new PrintStream(OutputStream.nullOutputStream()); System.setOut(none); util.ToolIO.out = none; util.ToolIO.err = none; File f = new File(a[0]); String m = f.getName().replace(".tla", "");
      if (a.length > 1) { Runtime.getRuntime().addShutdownHook(new Thread(() -> { try { all(out); } catch (Exception e) { out.println("FAILED " + e); out.flush(); } })); tlc2.TLC.main(new String[] {"-fp", "1", "-seed", "1", "-deadlock", "-noTE", "-metadir", a[1], f.getPath().replace(".tla", "")}); return; }
      try { new tlc2.tool.impl.FastTool(f.getParent(), m, m, new util.SimpleFilenameToStream(f.getParent())); } catch (Throwable e) { out.println("NOT READ " + e.getClass().getName()); } all(out); System.exit(0);
    }
  }

  static List<String> run(List<String> c) throws Exception {
    Process p = new ProcessBuilder(c).redirectError(ProcessBuilder.Redirect.DISCARD).start(); p.getOutputStream().close(); ScheduledFuture<?> k = LATE.schedule(() -> { p.destroyForcibly(); }, 60, TimeUnit.SECONDS);
    List<String> r = new ArrayList<>(); try (BufferedReader b = new BufferedReader(new InputStreamReader(p.getInputStream(), "UTF-8"))) { for (String s; (s = b.readLine()) != null;) r.add(s.replaceAll("^(name [0-9]+ _Possible.*_)[0-9]{12,}$", "$1TIME")); } p.waitFor(); if (!k.cancel(false)) return null; return r;
  }
  static final ScheduledExecutorService LATE = Executors.newScheduledThreadPool(1, r -> { Thread t = new Thread(r); t.setDaemon(true); return t; });

  /** The names that TLC takes from classes in Java. The modules for traces have classes with a line in front: `_TLCTrace`, `_JsonTrace`, `_Possible`. */
  static Set<String> methods(String jar) throws Exception {
    Set<String> r = new HashSet<>(); try (java.util.jar.JarFile j = new java.util.jar.JarFile(jar)) { for (Enumeration<java.util.jar.JarEntry> e = j.entries(); e.hasMoreElements();) { String n = e.nextElement().getName(); if (!n.matches("tlc2/(module|overrides|tool/impl)/_?[A-Za-z]*\\.class")) continue;
      try { for (Method m : Class.forName(n.substring(0, n.length() - 6).replace('/', '.'), false, Names.class.getClassLoader()).getDeclaredMethods()) if (Modifier.isPublic(m.getModifiers()) && Modifier.isStatic(m.getModifiers())) r.add(tlc2.tool.impl.TLARegistry.mapName(m.getName())); } catch (LinkageError x) { } } } return r;
  }
  /** Where two lists differ, -1 if nowhere. Names of methods may have changed places. */
  static int differ(List<String> g, List<String> h, Set<String> free) {
    int i = 0; for (; i < g.size() && i < h.size(); i++) if (!g.get(i).equals(h.get(i))) { int j = i; Set<String> x = new HashSet<>(), y = new HashSet<>(); do { if (j == g.size() || j == h.size()) return i; String b = name(g.get(j)), c = name(h.get(j)); if (!free.contains(b) || !free.contains(c)) return i; x.add(b); y.add(c); j++; } while (!x.equals(y)); i = j - 1; } return g.size() == h.size() ? -1 : i;
  }
  static String name(String l) { return l.startsWith("name ") ? l.substring(l.indexOf(' ', 5) + 1) : l; }

  public static void main(String[] a) throws Exception {
    Set<String> free = methods(a[0]); String java = System.getProperty("java.home") + "/bin/java", jar = a[0], what = a[1]; boolean end = Boolean.getBoolean("end"), bin = what.startsWith("bin:"); Path own = Files.createTempDirectory("names");
    Process c = new ProcessBuilder(System.getProperty("java.home") + "/bin/javac", "-nowarn", "-cp", jar, "-d", own.toString(), "tests/compare/Names.java").inheritIO().start(); if (c.waitFor() != 0) System.exit(2);
    List<Path> l = new ArrayList<>(); for (int i = 2; i < a.length; i++) try (DirectoryStream<Path> d = Files.newDirectoryStream(Path.of(a[i]), "*.tla")) { for (Path p : d) if (Files.exists(Path.of(p.toString().replace(".tla", ".cfg")))) l.add(p); } Collections.sort(l);
    ExecutorService x = Executors.newFixedThreadPool(Integer.getInteger("jobs", Runtime.getRuntime().availableProcessors() / 3)); List<Future<String>> f = new ArrayList<>(); long[] n = new long[4];
    for (Path p : l) f.add(x.submit(() -> {
      List<List<String>> r = new ArrayList<>(); String from = own + File.pathSeparator, small = "-XX:TieredStopAtLevel=1";
      for (int e = 0; e < (end ? 2 : 1); e++) {
        List<String> t = new ArrayList<>(List.of(java, "-XX:+UseSerialGC", small, "-Xmx1g", "-Xss16m", "-cp", from + jar, "Names$One", p.toString())), o = new ArrayList<>(bin ? List.of(what.substring(4), "-Xmx1g", "-Xss16m", "-cp", own.toString(), "Names$One", p.toString()) : List.of(java, "-XX:+UseSerialGC", small, "-Xmx1g", "-Xss16m", "-cp", from + what + File.pathSeparator + jar, "Names$One", p.toString()));
        if (e == 1) { Path m = Files.createTempDirectory(own, "m"); t.add(m + "/t"); o.add(m + "/o"); } List<String> g = run(t), h = run(o); if (g == null || h == null) { synchronized (n) { n[2]++; } return null; }
        long k = g.stream().filter(s -> s.startsWith("name ")).count(); synchronized (n) { n[3] += k; } if (k < 100) return p.getFileName() + ": TLC HAS ONLY " + k + " NAMES"; int i = differ(g, h, free); if (i < 0) continue; return p.getFileName() + (e == 1 ? " at the end" : "") + ": " + (i < g.size() ? g.get(i) : "nothing more") + " <> " + (i < h.size() ? h.get(i) : "nothing more");
      }
      return "";
    }));
    for (Future<String> y : f) { String s = y.get(); if (s == null) continue; if (s.isEmpty()) n[0]++; else { n[1]++; if (n[1] <= 20) System.out.println(s); } } x.shutdown();
    System.out.println(l.size() + " specifications with " + n[3] + " names: " + n[0] + " the same, " + n[1] + " different, " + n[2] + " that took too long"); System.exit(n[1] == 0 && n[0] > 0 ? 0 : 1);
  }
}
