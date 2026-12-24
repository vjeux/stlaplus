package java.io;

import java.net.URI;
import java.nio.file.Path;
import java.util.*;

public class File implements Serializable, Comparable<File> {
  public static final char separatorChar = '/', pathSeparatorChar = ':';
  public static final String separator = "/", pathSeparator = ":";
  private static final Set<String> AT_EXIT = new LinkedHashSet<>();
  private static final long serialVersionUID = 301077366599181567L;
  private final String path;

  /** Drops repeated and trailing slashes. */
  private static String clean(String s) {
    StringBuilder b = new StringBuilder(s.length());
    for (int i = 0; i < s.length(); i++) { char c = s.charAt(i); if (c != '/' || b.length() == 0 || b.charAt(b.length() - 1) != '/') b.append(c); }
    if (b.length() > 1 && b.charAt(b.length() - 1) == '/') b.setLength(b.length() - 1);
    return b.toString();
  }
  private static String join(String a, String b) { return b.isEmpty() ? a : b.charAt(0) == '/' ? a.equals("/") ? b : a + b : a.equals("/") ? a + b : a + "/" + b; }
private static String known(String p) { if (p == null) throw new NullPointerException(); return p; }
public File(String p) { path = clean(known(p)); }
public File(String dir, String p) { known(p); path = dir == null ? clean(p) : dir.isEmpty() ? join("/", clean(p)) : join(clean(dir), clean(p)); }
  public File(File dir, String p) { known(p); path = dir == null ? clean(p) : dir.path.isEmpty() ? join("/", clean(p)) : join(dir.path, clean(p)); }
  public File(URI u) {
    String p = u.getPath(), k = u.getScheme();
    if (k == null) throw new IllegalArgumentException("URI is not absolute");
    if (p == null) throw new IllegalArgumentException("URI is not hierarchical");
    if (!k.equalsIgnoreCase("file")) throw new IllegalArgumentException("URI scheme is not \"file\"");
    if (u.getHost() != null) throw new IllegalArgumentException("URI has an authority component");
    if (u.getFragment() != null) throw new IllegalArgumentException("URI has a fragment component");
    if (u.getQuery() != null) throw new IllegalArgumentException("URI has a query component");
    if (p.isEmpty()) throw new IllegalArgumentException("URI path component is empty");
    path = clean(p);
  }

  private synchronized void writeObject(ObjectOutputStream s) throws IOException { s.defaultWriteObject(); s.writeChar(separatorChar); }
  private synchronized void readObject(ObjectInputStream s) throws IOException, ClassNotFoundException { s.defaultReadObject(); s.readChar(); }

  public String getPath() { return path; }
  private boolean mode(int bits, boolean on) { long[] s = new long[8]; byte[] p = (path + "\0").getBytes(); return Sys.stat(p, s, true) == 0 && Sys.chmod(p, (int) (on ? s[0] | bits : s[0] & ~bits) & 07777) == 0; }
  public boolean setReadable(boolean b) { return mode(0400, b); }
  public boolean setReadable(boolean b, boolean owner) { return mode(owner ? 0400 : 0444, b); }
  public String toString() { return path; }
  public String getName() { return path.substring(path.lastIndexOf('/') + 1); }
  public String getParent() { int i = path.lastIndexOf('/'); return i > 0 ? path.substring(0, i) : i == 0 && path.length() > 1 ? "/" : null; }
  public File getParentFile() { String p = getParent(); return p == null ? null : new File(p); }
  public boolean isAbsolute() { return path.startsWith("/"); }
  public String getAbsolutePath() { return isAbsolute() ? path : join(System.dir(), path); }
  public File getAbsoluteFile() { return new File(getAbsolutePath()); }
  /** Resolves `.`, `..` and symbolic links, as far as the path exists. */
  public String getCanonicalPath() throws IOException {
    if (broken()) throw new IOException("Invalid file path");
    Deque<String> todo = new ArrayDeque<>(Arrays.asList(getAbsolutePath().split("/")));
    String at = "";
    byte[] b = new byte[4096];
    for (int links = 0; !todo.isEmpty(); ) {
      String s = todo.pop();
      if (s.isEmpty() || s.equals(".")) continue;
      if (s.equals("..")) { at = at.substring(0, Math.max(at.lastIndexOf('/'), 0)); continue; }
      int n = Sys.readlink(zero(at + "/" + s), b);
      if (n <= 0 || ++links > 40) { at += "/" + s; continue; }
      String to = new String(b, 0, n);
      if (to.startsWith("/")) at = "";
      String[] parts = to.split("/");
      for (int i = parts.length - 1; i >= 0; i--) todo.push(parts[i]);
    }
    return at.isEmpty() ? "/" : at;
  }
  public File getCanonicalFile() throws IOException { return new File(getCanonicalPath()); }
  public URI toURI() { String p = getAbsolutePath(); return URI.create("file:" + java.net.URL.quote(isDirectory() && !p.endsWith("/") ? p + "/" : p)); }
  public java.net.URL toURL() throws java.net.MalformedURLException { return toURI().toURL(); }
  public Path toPath() { return Path.of(path); }

  /** The bytes of a path with the zero that system calls want. No file has a zero in its name: such a path becomes the empty one, which is no file either. */
  static byte[] zero(String s) { return s.indexOf('\0') >= 0 ? new byte[1] : (s + "\0").getBytes(); }
  boolean broken() { return path.indexOf('\0') >= 0; }
  private long[] stat() { long[] s = new long[8]; return path.indexOf('\0') < 0 && Sys.stat(zero(path), s, true) == 0 ? s : null; }
  private boolean kind(int k) { long[] s = stat(); return s != null && (s[0] & 0170000) == k; }
  public boolean exists() { return stat() != null; }
  public boolean isDirectory() { return kind(0040000); }
  public boolean isFile() { return kind(0100000); }
  public boolean isHidden() { return getName().startsWith("."); }
  public boolean canRead() { return Sys.access(zero(path), 4) == 0; }
  public boolean canWrite() { return Sys.access(zero(path), 2) == 0; }
  public boolean canExecute() { return Sys.access(zero(path), 1) == 0; }
  public long length() { long[] s = stat(); return s == null ? 0 : s[1]; }
  public long lastModified() { long[] s = stat(); return s == null ? 0 : s[2]; }
  public long getUsableSpace() { return Long.MAX_VALUE; }
  public boolean createNewFile() throws IOException {
    if (broken()) throw new IOException("Invalid file path");
    int fd = Sys.open(zero(path), Sys.O_RDWR | Sys.O_CREAT | Sys.O_EXCL, 0666);
    if (fd == -17) return false;
    if (fd < 0) throw new IOException(Sys.error(fd));
    Sys.close(fd);
    return true;
  }
  public boolean delete() { return (isDirectory() ? Sys.rmdir(zero(path)) : Sys.unlink(zero(path))) == 0; }
  public void deleteOnExit() { synchronized (AT_EXIT) { AT_EXIT.add(path); } }
  /** Called when the program ends. */
  public static void deleteAtExit() { synchronized (AT_EXIT) { List<String> l = new ArrayList<>(AT_EXIT); Collections.reverse(l); for (String p : l) new File(p).delete(); } }
  public boolean mkdir() { return Sys.mkdir(zero(path), 0777) == 0; }
  public boolean mkdirs() {
    if (exists()) return false;
    if (mkdir()) return true;
    File p = getAbsoluteFile().getParentFile();
    return p != null && (p.mkdirs() || p.exists()) && mkdir();
  }
  public boolean renameTo(File o) { if (o == null) throw new NullPointerException(); return Sys.rename(zero(path), zero(o.path)) == 0; }
  public boolean setReadOnly() { long[] s = stat(); return s != null && Sys.chmod(zero(path), (int) s[0] & 07555) == 0; }
  public boolean setWritable(boolean w) { long[] s = stat(); return s != null && Sys.chmod(zero(path), (int) (w ? s[0] | 0200 : s[0] & ~0222) & 07777) == 0; }
  public boolean setExecutable(boolean w) { long[] s = stat(); return s != null && Sys.chmod(zero(path), (int) (w ? s[0] | 0100 : s[0] & ~0111) & 07777) == 0; }

  public String[] list() {
    int fd = Sys.open(zero(path), 0x10000, 0);
    if (fd < 0) return null;
    List<String> l = new ArrayList<>();
    byte[] b = new byte[32768];
    for (int n; (n = Sys.getdents(fd, b)) > 0; ) for (int i = 0; i < n; ) {
      int size = b[i + 16] & 0xff | (b[i + 17] & 0xff) << 8, e = i + 19;
      while (b[e] != 0) e++;
      String s = new String(b, i + 19, e - i - 19);
      if (!s.equals(".") && !s.equals("..")) l.add(s);
      i += size;
    }
    Sys.close(fd);
    return l.toArray(new String[0]);
  }
  public String[] list(FilenameFilter f) {
    String[] a = list();
    if (a == null || f == null) return a;
    List<String> l = new ArrayList<>();
    for (String s : a) if (f.accept(this, s)) l.add(s);
    return l.toArray(new String[0]);
  }
  private File[] files(String[] a) { if (a == null) return null; File[] r = new File[a.length]; for (int i = 0; i < r.length; i++) r[i] = new File(this, a[i]); return r; }
  public File[] listFiles() { return files(list()); }
  public File[] listFiles(FilenameFilter f) { return files(list(f)); }
  public File[] listFiles(FileFilter f) {
    File[] a = listFiles();
    if (a == null || f == null) return a;
    List<File> l = new ArrayList<>();
    for (File x : a) if (f.accept(x)) l.add(x);
    return l.toArray(new File[0]);
  }

  public static File createTempFile(String a, String z) throws IOException { return createTempFile(a, z, null); }
  public static File createTempFile(String a, String z, File dir) throws IOException {
    if (a.length() < 3) throw new IllegalArgumentException("Prefix string \"" + a + "\" too short: length must be at least 3");
    Random r = new Random();
    while (true) {
      File f = new File(dir == null ? new File(System.temp()) : dir, a + Long.toUnsignedString(r.nextLong()) + (z == null ? ".tmp" : z));
      if (f.createNewFile()) return f;
    }
  }
  public int compareTo(File o) { return path.compareTo(o.path); }
  public boolean equals(Object o) { return o instanceof File && path.equals(((File) o).path); }
  public int hashCode() { return path.hashCode() ^ 1234321; }
}
