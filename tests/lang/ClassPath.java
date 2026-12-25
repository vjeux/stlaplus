import java.io.*;
import java.net.URL;
import java.nio.file.*;
import java.util.*;
import java.util.jar.*;

/**
 * Where a file is found on the class path, if jars name other jars in their manifests (`Class-Path`).
 * `java ClassPath make DIR` writes jars and directories, and prints one class path in each line of DIR/paths. Then, in DIR, run `java -cp PATH ClassPath`
 * and the same with sTLA+ for each of them: it prints all places of `r.txt`, in order. Not here: a jar with a `#` behind its name. Java uses it, but gives
 * its files addresses that do not work.
 */
public class ClassPath {
  static Path d;
  static void jar(String name, String cp) throws IOException {
    Manifest m = new Manifest();
    m.getMainAttributes().put(Attributes.Name.MANIFEST_VERSION, "1.0");
    if (cp != null) m.getMainAttributes().put(Attributes.Name.CLASS_PATH, cp);
    Path p = d.resolve(name);
    Files.createDirectories(p.getParent());
    try (JarOutputStream o = new JarOutputStream(Files.newOutputStream(p), m)) { o.putNextEntry(new JarEntry("r.txt")); o.write(name.getBytes("UTF-8")); o.closeEntry(); }
  }
  static void directory(String name) throws IOException { Files.createDirectories(d.resolve(name)); Files.writeString(d.resolve(name).resolve("r.txt"), name); }
  public static void main(String[] a) throws Exception {
    if (a.length == 0) {
      StringBuilder b = new StringBuilder();
      String here = new File("").getAbsolutePath() + "/";
      for (Enumeration<URL> e = ClassLoader.getSystemClassLoader().getResources("r.txt"); e.hasMoreElements(); ) b.append(e.nextElement().toString().replace(here, "")).append('\n');
      URL u = ClassLoader.getSystemClassLoader().getResource("r.txt");
      System.out.print(b + "first: " + (u == null ? "none" : u.toString().replace(here, "")) + "\n");
      return;
    }
    d = Path.of(a[1]).toAbsolutePath();
    for (String s : new String[] {"sub", "no slash", "a/dir"}) directory(s);
    for (String s : new String[] {"plain.jar", "UP.JAR", "zip.zip", "six.jar", "b/four.jar", "b/five2.jar", "ä.jar"}) jar(s, null);
    jar("a/one.jar", "two.jar ../b/three.jar  dir/ nosuch.jar");
    jar("a/two.jar", "../b/four.jar one.jar");
    jar("b/three.jar", "five.jar");
    jar("b/five.jar", "file:five2.jar " + d + "/six.jar");
    String[] cps = {"sub", "sub/", "no%20slash/ plain.jar", "UP.JAR zip.zip", "  plain.jar", "file://" + d + "/six.jar file:" + d + "/plain.jar", "http://localhost:1/x.jar plain.jar", "./plain.jar ../" + d.getFileName() + "/plain.jar plain.jar",
        "%C3%A4.jar", "plain.jar?x", "plain.jar?x plain.jar", "sub/?x", "sub/#y", "", "plain.jar sub/", "file:plain.jar file:sub/", "\"plain.jar\"", d + "/six.jar /" + d + "/six.jar", "plain.jar/ sub/../plain.jar", "nosuch.jar", "a/one.jar six.jar"};
    List<String> l = new ArrayList<>(List.of(".:a/one.jar", ".:a/one.jar:a/two.jar", ".:six.jar:b/five.jar", ".:a/*", "a/one.jar:.", ".:sub:sub/", ".:nosuch.jar:plain.jar", ".:link.jar"));
    for (int i = 0; i < cps.length; i++) { jar("t" + i + ".jar", cps[i]); l.add(".:t" + i + ".jar"); }
    Files.deleteIfExists(d.resolve("link.jar"));
    Files.createSymbolicLink(d.resolve("link.jar"), d.resolve("a/one.jar"));
    Files.write(d.resolve("paths"), l);
  }
}
