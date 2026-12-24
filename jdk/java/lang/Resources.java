package java.lang;

import java.io.*;
import java.net.*;
import java.util.*;
import java.util.zip.ZipFile;

/**
 * Finds files on the class path. The program stands for tla2tools.jar: its files are part of the program, and their
 * addresses look like those of files in a jar. Other directories and jars come from the option `-cp`.
 */
public final class Resources {
  @Fx("vm") private static native boolean has(String name);
  /** A file that is part of the program, or null. */
  @Fx("gc") private static native byte[] builtin(String name);

  private static File program;
  private static List<File> path;
  private static final Map<File, ZipFile> JARS = new HashMap<>();

  public static synchronized File program() {
    if (program == null) { byte[] b = new byte[4096]; program = new File(Host.text(b, 0, Math.max(Sys.readlink(Host.bytes("/proc/self/exe\0"), b), 0))); }
    return program;
  }
  public static URL home() { return url(program(), null); }
  private static URL url(File f, String in) { try { String s = "file:" + URL.quote(f.getAbsolutePath()); return new URL(in == null ? s : "jar:" + s + "!/" + URL.quote(in)); } catch (MalformedURLException e) { throw new InternalError(e); } }

  /** The class path. The program itself stands where it names tla2tools.jar, otherwise first. */
  private static synchronized List<File> path() {
    if (path != null) return path;
    List<File> l = new ArrayList<>();
    String cp = System.getProperty("java.class.path", "");
    boolean self = false;
    if (!cp.isEmpty()) for (String s : cp.split(":", -1)) {
      if (s.endsWith("/*") || s.equals("*")) {
        File[] fs = new File(s.length() > 1 ? s.substring(0, s.length() - 2) : ".").listFiles();
        if (fs != null) for (File f : fs) if (f.getName().toLowerCase(Locale.ROOT).endsWith(".jar")) l.add(f);
        continue;
      }
      File f = new File(s.isEmpty() ? "." : s);
      if (f.getName().matches("tla2tools.*\\.jar")) { if (!self) l.add(program()); self = true; } else l.add(f);
    }
    if (!self) l.add(0, program());
    return path = l;
  }
  private static ZipFile jar(File f) {
    synchronized (JARS) {
      if (!JARS.containsKey(f)) { ZipFile z = null; try { if (f.isFile()) z = new ZipFile(f); } catch (IOException e) { } JARS.put(f, z); }
      return JARS.get(f);
    }
  }
  /** Classes are inside of the program, but have an address too. */
  private static boolean own(String name) { return has(name) || name.endsWith(".class") && name.indexOf('.') == name.length() - 6 && Class.program(name.substring(0, name.length() - 6).replace('/', '.')) != null; }

  private static URL find(File entry, String name) {
    if (entry == program) return own(name) ? url(entry, name) : null;
    if (entry.isDirectory()) {
      File f = new File(entry, name);
      if (!f.exists()) return null;
      try { return new URL(new URL("file:" + URL.quote(entry.getAbsolutePath()) + "/"), URL.quote(name)); } catch (MalformedURLException e) { return null; }
    }
    ZipFile z = jar(entry);
    return z != null && z.getEntry(name) != null ? url(entry, name) : null;
  }
  /** Looks at the class path except for the program itself. */
  static URL outside(String name) { for (File e : path()) if (e != program) { URL u = find(e, name); if (u != null) return u; } return null; }
  /** A file in a directory or a jar. */
  public static URL find(URL u, String name) {
    if (!u.getProtocol().equals("file")) return null;
    String f = URI.create(u.toString().substring(5)).getPath();
    return f == null ? null : find(new File(f), name);
  }
  public static URL url(String name) { for (File e : path()) { URL u = find(e, name); if (u != null) return u; } return null; }
  public static List<URL> urls(String name) { List<URL> l = new ArrayList<>(); for (File e : path()) { URL u = find(e, name); if (u != null) l.add(u); } return l; }
  /** Files of the library itself: those of the user can't take their place. */
  public static InputStream library(String name) { return new ByteArrayInputStream(builtin(name)); }
  /** One of the big tables, or null in a program that was built without them. */
  public static InputStream table(String name) { byte[] b = tables(name); return b.length == 0 ? null : new ByteArrayInputStream(b); }
  @Fx("gc") private static native byte[] tables(String name);
  public static InputStream open(String name) { URL u = url(name); try { return u == null ? null : u.openStream(); } catch (IOException e) { return null; } }

  /** Opens `file:JAR!/NAME`. */
  public static InputStream openInJar(String s) throws IOException {
    int i = s.lastIndexOf("!/");
    if (i < 0 || !s.startsWith("file:")) throw new MalformedURLException("no !/ in spec");
    File f = new File(URI.create(s.substring(5, i)).getPath());
    String name = URI.create(s.substring(i + 2)).getPath();
    if (f.equals(program())) { byte[] b = builtin(name); if (b != null) return new ByteArrayInputStream(b); } else {
      ZipFile z = jar(f);
      if (z == null) throw new FileNotFoundException(f + " (No such file or directory)");
      if (z.getEntry(name) != null) return z.getInputStream(z.getEntry(name));
    }
    throw new FileNotFoundException("JAR entry " + name + " not found in " + f);
  }
}
