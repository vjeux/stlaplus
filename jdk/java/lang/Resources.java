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
  private static final Map<File, ZipFile> JARS = new HashMap<>();

  public static synchronized File program() {
    if (program == null) { byte[] b = new byte[4096]; program = new File(Host.text(b, 0, Math.max(Sys.readlink(Host.bytes("/proc/self/exe\0"), b), 0))); }
    return program;
  }
  public static URL home() { return url(program(), null); }
  private static URL url(File f, String in) { try { String s = "file:" + address(f); return new URL(in == null ? s : "jar:" + s + "!/" + URL.quote(in)); } catch (MalformedURLException e) { throw new InternalError(e); } }

  /** The path of a file in an address. */
  private static String address(File f) { String p = f.getAbsolutePath(); if (Sys.windows()) { p = p.replace('\\', '/'); if (!p.startsWith("/")) p = "/" + p; } return URL.quote(p); }

  /** An entry of the class path: a directory, or a file that has to be a jar. `at` is where it stands, also for the program, which may stand for a jar elsewhere. */
  private static final class Entry { final File file, at; final boolean dir; Entry(File file, File at, boolean dir) { this.file = file; this.at = at; this.dir = dir; } }
  /** The entries in use so far, and those that nobody has needed yet. */
  private static List<Entry> path;
  private static final ArrayDeque<Entry> next = new ArrayDeque<>();
  private static final Set<String> seen = new HashSet<>();

  /** The class path. The program itself stands where it names tla2tools.jar, otherwise first. */
  private static void start() {
    path = new ArrayList<>();
    String cp = System.getProperty("java.class.path", "");
    boolean self = false;
    // An empty one is the working directory, unless nobody has said anything.
    if (!cp.isEmpty() || !Sys.says('n')) for (String s : cp.split(File.pathSeparator, -1)) {
      File f = new File(s.isEmpty() ? "." : s);
      if (!f.getName().matches("tla2tools.*\\.jar")) next.add(given(f)); else if (!self) { next.add(new Entry(program(), given(f).at, false)); self = true; }
    }
    if (!self) next.addFirst(new Entry(program(), program(), false));
  }
  /** One that the user names. Java follows links here, but not in what a jar names. */
  private static Entry given(File f) { File c; try { c = f.getCanonicalFile(); } catch (IOException e) { c = f.getAbsoluteFile(); } return new Entry(c, c, c.isDirectory()); }
  /** The entry with this number, or null. A jar may name others in its manifest (`Class-Path`). They come right behind it, and only once. Like Java, this opens a jar only when the ones before do not have what is looked for. */
  private static synchronized Entry entry(int i) {
    if (path == null) start();
    while (path.size() <= i) {
      Entry e = next.poll();
      if (e == null) return null;
      if (!seen.add(e.at + (e.dir ? "/" : ""))) continue;
      List<Entry> more;
      // Java does not use a jar if its manifest has a class path and something wrong in it.
      try { more = e.dir ? new ArrayList<>() : named(e); } catch (IOException x) { continue; }
      path.add(e);
      for (int k = more.size() - 1; k >= 0; k--) next.addFirst(more.get(k));
    }
    return path.get(i);
  }
  /** What the manifest of a jar names: addresses relative to the jar, with spaces between them. A directory ends with a slash. Addresses of other machines are left out. */
  private static List<Entry> named(Entry e) throws IOException {
    List<Entry> l = new ArrayList<>();
    byte[] b;
    if (e.file == program) b = builtin("META-INF/MANIFEST.MF"); else { ZipFile z = jar(e.file); b = z == null ? null : z.manifest(); }
    if (b == null || !Host.raw(b).toLowerCase(Locale.ROOT).contains("class-path: ")) return l;
    String cp = manifest(e.file, b).getMainAttributes().getValue("Class-Path");
    if (cp == null) return l;
    for (StringTokenizer t = new StringTokenizer(cp); t.hasMoreTokens(); ) {
      String s = t.nextToken();
      if (s.regionMatches(true, 0, "file:", 0, 5)) { s = s.substring(5); if (s.startsWith("///")) s = s.substring(2); }
      int k = s.indexOf(':');
      if (s.startsWith("//") || k > 0 && !(Sys.windows() && k == 1) && s.substring(0, k).matches("[A-Za-z][A-Za-z0-9+.-]*")) continue;
      if ((k = s.indexOf('#')) >= 0) s = s.substring(0, k);
      if (s.indexOf('?') >= 0) continue; // Java looks for a file with the question mark in its address, and never finds it
      boolean dir = s.endsWith("/");
      s = decoded(s);
      if (s == null || s.isEmpty()) continue;
      File f = (s.startsWith("/") ? new File(s) : new File(e.at.getParentFile(), s)).toPath().normalize().toFile();
      if (dir ? f.isDirectory() : f.isFile()) l.add(new Entry(f, f, dir));
    }
    return l;
  }
private static final Map<File, java.util.jar.Manifest> MANIFESTS = new HashMap<>();
private static synchronized java.util.jar.Manifest manifest(File f, byte[] b) throws IOException { java.util.jar.Manifest m = MANIFESTS.get(f); if (m == null) MANIFESTS.put(f, m = new java.util.jar.Manifest(new ByteArrayInputStream(b))); return m; }
/** For a class in a package Java needs the manifest of its jar, and does not load the class if something is wrong in it. */
static void check(URL u) throws IOException {
  int i = u.getProtocol().equals("jar") ? u.getFile().lastIndexOf("!/") : -1;
  if (i < 0) return;
  File f = new File(URI.create(u.getFile().substring(5, i)).getPath());
  check(f, jar(f));
}
private static void check(File f, ZipFile z) throws IOException {
  synchronized (Resources.class) { if (MANIFESTS.containsKey(f)) return; }
  byte[] b = z == null ? null : z.manifest();
  if (b != null) manifest(f, b); else synchronized (Resources.class) { MANIFESTS.put(f, null); }
}
/** `%20` and the like, in UTF-8. Null if one of them is wrong. */
  private static String decoded(String s) {
    if (s.indexOf('%') < 0) return s;
    ByteArrayOutputStream o = new ByteArrayOutputStream();
    for (int i = 0; i < s.length(); ) {
      if (s.charAt(i) == '%') { try { o.write(Integer.parseInt(s.substring(i + 1, i + 3), 16)); } catch (RuntimeException e) { return null; } i += 3; continue; }
      int c = s.codePointAt(i);
      byte[] b = new String(Character.toChars(c)).getBytes(java.nio.charset.StandardCharsets.UTF_8);
      o.write(b, 0, b.length);
      i += Character.charCount(c);
    }
    return new String(o.toByteArray(), java.nio.charset.StandardCharsets.UTF_8);
  }
  private static ZipFile jar(File f) {
    synchronized (JARS) {
      if (!JARS.containsKey(f)) { ZipFile z = null; try { if (f.isFile()) z = new ZipFile(f); } catch (IOException e) { } JARS.put(f, z); }
      return JARS.get(f);
    }
  }
  /** Classes are inside of the program, but have an address too. */
  private static boolean own(String name) { return has(name) || name.endsWith(".class") && name.indexOf('.') == name.length() - 6 && Class.program(name.substring(0, name.length() - 6).replace('/', '.')) != null; }

  private static URL find(Entry e, String name) { return find(e.file, e.dir, name); }
  private static URL find(File entry, boolean dir, String name) {
    if (entry == program) return own(name) ? url(entry, name) : null;
    if (dir) {
      File f = new File(entry, name);
      if (!f.exists()) return null;
      try { return new URL(new URL("file:" + address(entry) + "/"), URL.quote(name)); } catch (MalformedURLException e) { return null; }
    }
    ZipFile z = jar(entry);
    return z != null && z.getEntry(name) != null ? url(entry, name) : null;
  }
  /** Whether there is such a file on the class path, except for those of the program itself. */
  static boolean outside(String name) { Entry e; for (int i = 0; (e = entry(i)) != null; i++) if (e.file != program && find(e, name) != null) return true; return false; }
  /** What it holds; null if there is none. `check`: the manifest of its jar has to be right. */
  static byte[] outside(String name, boolean check) throws IOException {
    Entry e;
    for (int i = 0; (e = entry(i)) != null; i++) {
      if (e.file == program) continue;
      if (e.dir) {
        URL u = find(e, name);
        if (u != null) try (InputStream in = u.openStream()) { return in.readAllBytes(); }
        continue;
      }
      ZipFile z = jar(e.file);
      java.util.zip.ZipEntry x = z == null ? null : z.getEntry(name);
      if (x == null) continue;
      if (check) check(e.file, z);
      return z.getInputStream(x).readAllBytes();
    }
    return null;
  }
  /**
   * For files that the user can have in a jar: the entry of each in the table of contents of the first jar on the class path that has the first one, null for those that it does not have. Null if one of them comes from somewhere else, or if something is wrong with that jar.
   */
  static java.util.zip.ZipEntry[] entries(String[] names) {
    java.util.zip.ZipEntry[] r = new java.util.zip.ZipEntry[names.length]; Entry e, from = null; int left = names.length;
    for (int i = 0; left > 0 && (e = entry(i)) != null; i++) {
      if (e.file == program) continue; ZipFile z = e.dir ? null : jar(e.file); if (!e.dir && z == null) continue;
      if (from == null && z != null && z.getEntry(names[0]) != null) { from = e; try { check(e.file, z); } catch (IOException x) { return null; } }
      // One in front takes the place of that in the jar. Those behind do not count, but for the ones that the jar does not have.
      for (int k = 0; k < names.length; k++) if (r[k] == null) { if (e != from) { if (find(e, names[k]) != null) return null; } else if ((r[k] = z.getEntry(names[k])) != null) left--; }
    }
    return from == null ? null : r;
  }
  /** A file in a directory or a jar. */
  public static URL find(URL u, String name) {
    if (!u.getProtocol().equals("file")) return null;
    String f = URI.create(u.toString().substring(5)).getPath();
    if (f == null) return null;
    File x = new File(f);
    return find(x, x.isDirectory(), name);
  }
  public static URL url(String name) { Entry e; for (int i = 0; (e = entry(i)) != null; i++) { URL u = find(e, name); if (u != null) return u; } return null; }
  public static List<URL> urls(String name) { List<URL> l = new ArrayList<>(); Entry e; for (int i = 0; (e = entry(i)) != null; i++) { URL u = find(e, name); if (u != null) l.add(u); } return l; }
  /** What a file of the program holds, or null. */
  static byte[] mine(String name) { return builtin(name); }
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
