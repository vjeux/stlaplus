import java.io.*; import java.lang.annotation.Annotation; import java.lang.reflect.*; import java.net.*; import java.nio.file.*; import java.util.*; import java.util.zip.*;
/**
 * Overrides OUT TOOLS JAR...: writes resources/overrides.txt, what jdk/java/lang/Overrides.java knows about the releases of the CommunityModules. TOOLS is tla2tools.jar, and each JAR a release without its libraries.
 *
 * A release only counts if Java can load all classes that its `TLCOverrides` gives, and can list their methods, with nothing but TOOLS beside it, if none of the annotations asks for a warning, and if nothing is printed on the way. Then nobody can tell whether TLC has looked at a class that only
 * has annotations for modules that the specification does not have. This program finds out by asking Java. `Json.resolves` runs whenever the index is asked, so it has to be empty, and there must be no static initializer in `Json`.
 */
public class Overrides {
  static final String AT = "tlc2/overrides/";
  public static void main(String[] a) throws Exception {
    Map<String, Map<String, Long>> files = new TreeMap<>(); Map<String, String> index = new LinkedHashMap<>(); int n = 0; PrintStream out = System.out;
    for (int i = 2; i < a.length; i++) {
      Path jar = Path.of(a[i]); ByteArrayOutputStream said = new ByteArrayOutputStream(); StringBuilder list = new StringBuilder();
      try (URLClassLoader l = new URLClassLoader(new URL[] {jar.toUri().toURL(), Path.of(a[1]).toUri().toURL()}, ClassLoader.getPlatformClassLoader())) {
        System.setOut(new PrintStream(said)); Class<?> x = l.loadClass("tlc2.overrides.TLCOverrides"); Class<?>[] all = (Class<?>[]) x.getMethod("get").invoke(x.getDeclaredConstructor().newInstance());
        for (Class<?> c : all) {
          Set<String> m = new TreeSet<>(); for (Method q : c.getDeclaredMethods()) for (Annotation t : q.getAnnotations()) if (List.of("Evaluation", "TLAPlusOperator", "TLAPlusCallable").contains(t.annotationType().getSimpleName())) {
            if ((Boolean) t.annotationType().getMethod("warn").invoke(t)) throw new IllegalStateException(q + " asks for a warning"); m.add((String) t.annotationType().getMethod("module").invoke(t)); }
          if (!c.getName().startsWith("tlc2.overrides.")) throw new IllegalStateException("another package: " + c); list.append(' ').append(c.getName().substring(15)).append(':').append(String.join(",", m)); }
        byte[] json = l.getResourceAsStream(AT + "Json.class").readAllBytes(); Path d = Files.createTempDirectory("json"), f = Files.write(d.resolve("Json.class"), json); StringWriter w = new StringWriter();
        java.util.spi.ToolProvider.findFirst("javap").get().run(new PrintWriter(w), new PrintWriter(w), "-c", "-p", f.toString()); String t = w.toString(); Files.delete(f); Files.delete(d);
        if (t.contains("static {}") || !t.replaceAll("\\s+", " ").contains("resolves(); Code: 0: return ")) throw new IllegalStateException("Json does something when somebody asks for the classes");
      } catch (Throwable t) { System.setOut(out); out.println(jar.getFileName() + " does not count: " + (t instanceof InvocationTargetException ? t.getCause() : t)); continue; } finally { System.setOut(out); }
      if (said.size() > 0) { out.println(jar.getFileName() + " does not count: it prints something"); continue; } if (n == 63) throw new IllegalStateException("too many releases for one number");
      try (ZipFile z = new ZipFile(jar.toFile())) { for (ZipEntry e : (Iterable<ZipEntry>) z.stream().map(q -> (ZipEntry) q)::iterator) if (e.getName().startsWith(AT) && e.getName().endsWith(".class")) { String c = e.getName().substring(AT.length(), e.getName().length() - 6), k = e.getSize() + "-" + Long.toHexString(e.getCrc()); files.computeIfAbsent(c, q -> new LinkedHashMap<>()).merge(k, 1L << n, (p, q) -> p | q); if (c.equals("TLCOverrides")) { String o = index.put(k, list.toString()); if (o != null && !o.equals(list.toString())) throw new IllegalStateException("one index and two lists"); } } }
      n++;
    }
    StringBuilder s = new StringBuilder(); index.forEach((k, l) -> s.append("index ").append(k).append(l).append('\n')); files.forEach((c, m) -> { s.append("class ").append(c); m.forEach((k, r) -> s.append(' ').append(k).append('-').append(Long.toHexString(r))); s.append('\n'); });
    Files.writeString(Path.of(a[0]), s); System.out.println(n + " releases, " + index.size() + " indexes, " + files.size() + " classes, " + files.values().stream().mapToInt(Map::size).sum() + " files, " + s.length() + " characters");
  }
}
