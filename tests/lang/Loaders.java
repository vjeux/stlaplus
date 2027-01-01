import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;

/**
 * What class loaders find in folders and in jars with odd names, which address each file gets, and where a class says that it comes from.
 * `java Loaders make DIR` writes the files; that needs Java. Then, in DIR, `java -cp CLASSES Loaders`, and the same with sTLA+: both print the same. Run it where names of files are in UTF-8 (`LANG=C.UTF-8`).
 * Not here: what the address of a folder gives when it is opened. In Java that is a list of the files in it, in the port an error.
 */
public class Loaders {
  static final String[] FILES = {"x.txt", "sub/y.txt", "a=b.txt", "a:b.txt", "a%41b.txt", "\u00fc.txt", "a+b.txt", "a b.txt", "a&b.txt", "a#b.txt", "a?b.txt", "a!b.txt", "\ud83d\ude00.txt"};
  static final String[] ENTRIES = {"a:b", "a=b", "a//b", "./c", "d/../e", "/f", "g/", "h?i", "j#k", "l%41", "\u00fc", "m!/n", "o\\p", "q r", "s;t", "u+v", "..", "file:w", "x:/y", "//z/1", "META-INF/A"};
  interface Ask { Object get() throws Exception; }
  static String of(Ask a) { try { return "" + a.get(); } catch (Exception e) { return e.getClass().getName(); } }
  static Object opened(URL u) throws IOException { if (u == null) return ""; if (u.getProtocol().equals("file") && new File(URLDecoder.decode(u.getPath().replace("+", "%2B"), "UTF-8")).isDirectory()) return "a folder"; try (InputStream i = u.openStream()) { return i.readAllBytes().length + " bytes"; } }

  static void make(Path d) throws IOException {
    Files.createDirectories(d.resolve("plain/sub")); Files.createDirectories(d.resolve("other/deep")); Files.createDirectories(d.resolve("links/in"));
    for (String s : FILES) Files.writeString(d.resolve("plain").resolve(s), s); Files.writeString(d.resolve("beside.txt"), "b"); Files.writeString(d.resolve("other/y.txt"), "y"); Files.writeString(d.resolve("other/deep/z.txt"), "z"); Files.writeString(d.resolve("links/in/i.txt"), "i"); Files.writeString(d.resolve("links/y.txt"), "y"); Files.createSymbolicLink(d.resolve("links/go"), Path.of("../other/deep"));
    byte[] c = Loaders.class.getResourceAsStream("Loaders$Ask.class").readAllBytes();
    for (String s : new String[] {"blank here", "\u00e4\u20ac", "a=b;c", "x%y#z", "[q]{r}^|`", "a+b&c@d,e$f!g'h(i)*~"}) { Files.createDirectories(d.resolve(s)); Files.write(d.resolve(s).resolve("Loaders$Ask.class"), c); Files.writeString(d.resolve(s).resolve("a=b;c \u00e4.txt"), "x"); }
    try (ZipOutputStream z = new ZipOutputStream(new FileOutputStream(d.resolve("odd.jar").toFile()))) { for (String n : ENTRIES) { z.putNextEntry(new ZipEntry(n)); if (!n.endsWith("/")) z.write(n.getBytes(StandardCharsets.UTF_8)); z.closeEntry(); } z.putNextEntry(new ZipEntry("Loaders$Ask.class")); z.write(c); z.closeEntry(); }
    Files.createDirectories(d.resolve("x!")); Files.copy(d.resolve("odd.jar"), d.resolve("x!/odd.jar"));
  }
  static void look(URL u, String[] names) {
    URLClassLoader l = new URLClassLoader(new URL[] {u}, null); System.out.println("== " + u);
    for (String s : names) System.out.println("  <" + s + "> " + of(() -> l.getResource(s)) + " " + of(() -> opened(l.getResource(s))) + " | " + of(() -> Collections.list(l.getResources(s))));
    System.out.println("  " + of(() -> l.loadClass("Loaders$Ask").getProtectionDomain().getCodeSource().getLocation()) + " " + of(() -> l.loadClass("Loaders$Ask").getResource("Loaders$Ask.class")));
  }
  public static void main(String[] a) throws Exception {
    if (a.length > 0) { make(Path.of(a[1])); return; }
    List<String> n = new ArrayList<>(List.of("", ".", "..", "/", "/x.txt", "./x.txt", "sub", "sub/", "sub//y.txt", "sub/../x.txt", "sub/./y.txt", "../beside.txt", "sub/../../beside.txt", "x.txt/", "nothing", "aAb.txt", "file:x.txt", "file:/x.txt", "//x.txt")); n.addAll(List.of(FILES)); String[] names = n.toArray(new String[0]);
    String here = new File("").getAbsolutePath(); for (String s : new String[] {here + "/plain/", here + "/plain", here + "/plain/sub/../", here + "/plain/sub/..", "//localhost" + here + "/plain/", "plain/", here + "/nowhere/", here + "/odd.jar/"}) look(new URL("file:" + s), names);
    for (String s : new String[] {"blank here", "\u00e4\u20ac", "a=b;c", "x%y#z", "[q]{r}^|`", "a+b&c@d,e$f!g'h(i)*~"}) look(new File(s).toURI().toURL(), new String[] {"Loaders$Ask.class", "a=b;c \u00e4.txt"});
    look(new File("links").toURI().toURL(), new String[] {"go/z.txt", "go/../y.txt", "go/../deep/z.txt", "in/../go/z.txt", "in/../in/i.txt", "go/..", "go", "in/a..b", "y.txt?", "y.txt#"});
    List<String> e = new ArrayList<>(List.of(ENTRIES)); e.addAll(List.of("g", "", "b", "META-INF", "META-INF/")); String[] in = e.toArray(new String[0]); look(new File("odd.jar").toURI().toURL(), in); look(new URL("jar:" + new File("odd.jar").toURI() + "!/"), in);
    for (String s : new String[] {"file:links/?q", "file:links/#r", "file://other/links/", "http://localhost:1/", "file:links//", "file:./links/", "file:links/in/../", "FILE:links/"}) look(new URL(s), new String[] {"y.txt"});
    for (Class<?> c : new Class<?>[] {Loaders.class, String.class, int[].class, Loaders[].class, int.class}) System.out.println(c + " " + of(() -> c.getProtectionDomain().getCodeSource().getLocation()));
    for (String s : new String[] {"file:plain/a%2", "file:plain/%zz", "file:plain/%ff", "file:plain/%C3%BC.txt", "file:plain/%c3%bc.txt", "file:plain/\u00fc.txt", "file:plain/x.txt?q", "file:plain/a%3fb.txt", "file:plain/x.txt/", "file:nothing/x", "file:", "mailto:a", "file:plain/x.txt#r", "jar:file:nothing.jar!/x", "jar:file:beside.txt!/x", "jar:file:plain!/x", "jar:file:odd.jar!/nothing", "jar:file:odd.jar!/m!/n", "jar:file:odd.jar!/g", "jar:file:odd.jar!/", "jar:file:odd.jar!/a=b", "jar:file:odd.jar!/a%zz", "jar:file:odd.jar!/q r", "jar:file:x!/odd.jar!/a=b", "jar:file:x%21/odd.jar!/a=b"}) System.out.println(s + " " + of(() -> opened(new URL(s))));
  }
}
