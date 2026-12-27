package java.io;

import java.net.URI;
import java.nio.file.Path;
import java.util.*;

public class File implements Serializable, Comparable<File> {
  public static final char separatorChar = '/', pathSeparatorChar = ':';
  public static final String separator = "/", pathSeparator = ":";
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
public File(String pathname) { path = clean(known(pathname)); }
public File(String parent, String child) { known(child); path = parent == null ? clean(child) : parent.isEmpty() ? join("/", clean(child)) : join(clean(parent), clean(child)); }
  public File(File parent, String child) { known(child); path = parent == null ? clean(child) : parent.path.isEmpty() ? join("/", clean(child)) : join(parent.path, clean(child)); }
  public File(URI uri) {
    String p = uri.getPath(), k = uri.getScheme();
    if (k == null) throw new IllegalArgumentException("URI is not absolute");
    if (p == null) throw new IllegalArgumentException("URI is not hierarchical");
    if (!k.equalsIgnoreCase("file")) throw new IllegalArgumentException("URI scheme is not \"file\"");
    if (uri.getHost() != null) throw new IllegalArgumentException("URI has an authority component");
    if (uri.getFragment() != null) throw new IllegalArgumentException("URI has a fragment component");
    if (uri.getQuery() != null) throw new IllegalArgumentException("URI has a query component");
    if (p.isEmpty()) throw new IllegalArgumentException("URI path component is empty");
    path = clean(p);
  }

  private synchronized void writeObject(ObjectOutputStream s) throws IOException { s.defaultWriteObject(); s.writeChar(separatorChar); }
  private synchronized void readObject(ObjectInputStream s) throws IOException, ClassNotFoundException { s.defaultReadObject(); s.readChar(); }

  public String getPath() { return path; }
  private boolean mode(int bits, boolean on) { long[] s = new long[8]; byte[] p = zero(path); return Sys.stat(p, s, true) == 0 && Sys.chmod(p, (int) (on ? s[0] | bits : s[0] & ~bits) & 07777) == 0; }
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
    return Host.textOf(Host.real(Host.raw(Host.name(getAbsolutePath()))));
  }
  public File getCanonicalFile() throws IOException { return new File(getCanonicalPath()); }
  public URI toURI() { String p = getAbsolutePath(); try { return new URI("file", null, isDirectory() && !p.endsWith("/") ? p + "/" : p, null); } catch (java.net.URISyntaxException e) { throw new InternalError(e); } }
  public java.net.URL toURL() throws java.net.MalformedURLException { return toURI().toURL(); }
  public Path toPath() { return Path.of(path); }

  /** The bytes of a path with the zero that system calls want. No file has a zero in its name: such a path becomes the empty one, which is no file either. */
  static byte[] zero(String s) { return s.indexOf('\0') >= 0 ? new byte[1] : Host.zero(Host.name(s)); }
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
  /** Like `remove` of the C library: `unlink` says EISDIR (21) if it is a directory. */
  public boolean delete() { if (broken()) return false; byte[] p = zero(path); int r = Sys.unlink(p); return r == 0 || r == -21 && Sys.rmdir(p) == 0; }
  private static Set<String> atExit = new LinkedHashSet<>(); // null once they are being deleted
  /** Once the program is ending, nobody can add a file any more: other threads still run, and what they write would stay. */
  public void deleteOnExit() { synchronized (File.class) { if (atExit == null) throw new IllegalStateException("Shutdown in progress"); atExit.add(path); } }
  /** Called when the program ends. */
  public static void deleteAtExit() {
    List<String> l;
    synchronized (File.class) { l = new ArrayList<>(atExit); atExit = null; }
    Collections.reverse(l);
    for (String p : l) new File(p).delete();
  }
  public boolean mkdir() { return Sys.mkdir(zero(path), 0777) == 0; }
  public boolean mkdirs() {
    if (exists()) return false;
    if (mkdir()) return true;
    File p = getAbsoluteFile().getParentFile();
    return p != null && (p.mkdirs() || p.exists()) && mkdir();
  }
  public boolean renameTo(File dest) { if (dest == null) throw new NullPointerException(); return Sys.rename(zero(path), zero(dest.path)) == 0; }
  public boolean setReadOnly() { long[] s = stat(); return s != null && Sys.chmod(zero(path), (int) s[0] & 07555) == 0; }
  public boolean setWritable(boolean w) { long[] s = stat(); return s != null && Sys.chmod(zero(path), (int) (w ? s[0] | 0200 : s[0] & ~0222) & 07777) == 0; }
  public boolean setExecutable(boolean w) { long[] s = stat(); return s != null && Sys.chmod(zero(path), (int) (w ? s[0] | 0100 : s[0] & ~0111) & 07777) == 0; }

  public String[] list() {
    List<String> l = Host.names(zero(path));
    if (l == null) return null;
    String[] a = new String[l.size()];
    for (int i = 0; i < a.length; i++) a[i] = Host.textOf(l.get(i));
    return a;
  }
  public String[] list(FilenameFilter filter) {
    String[] a = list();
    if (a == null || filter == null) return a;
    List<String> l = new ArrayList<>();
    for (String s : a) if (filter.accept(this, s)) l.add(s);
    return l.toArray(new String[0]);
  }
  private File[] files(String[] a) { if (a == null) return null; File[] r = new File[a.length]; for (int i = 0; i < r.length; i++) r[i] = new File(this, a[i]); return r; }
  public File[] listFiles() { return files(list()); }
  public File[] listFiles(FilenameFilter filter) { return files(list(filter)); }
  public File[] listFiles(FileFilter filter) {
    File[] a = listFiles();
    if (a == null || filter == null) return a;
    List<File> l = new ArrayList<>();
    for (File x : a) if (filter.accept(x)) l.add(x);
    return l.toArray(new File[0]);
  }

  public static File createTempFile(String prefix, String suffix) throws IOException { return createTempFile(prefix, suffix, null); }
  public static File createTempFile(String prefix, String suffix, File directory) throws IOException {
    if (prefix.length() < 3) throw new IllegalArgumentException("Prefix string \"" + prefix + "\" too short: length must be at least 3");
    Random r = new Random();
    while (true) {
      File f = new File(directory == null ? new File(System.temp()) : directory, prefix + Long.toUnsignedString(r.nextLong()) + (suffix == null ? ".tmp" : suffix));
      if (f.createNewFile()) return f;
    }
  }
  public int compareTo(File pathname) { return path.compareTo(pathname.path); }
  public boolean equals(Object obj) { return obj instanceof File && path.equals(((File) obj).path); }
  public int hashCode() { return path.hashCode() ^ 1234321; }
}
