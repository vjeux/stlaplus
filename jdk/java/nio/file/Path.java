package java.nio.file;

import java.io.Drives;
import java.io.File;
import java.net.URI;
import java.util.*;

public final class Path implements Comparable<Path>, Iterable<Path> {
  private static final boolean DRIVES = Sys.windows();
  /** A path consists of bytes: each character stands for one of them. So a file has the right name even if its bytes are no text in the user's encoding. On Windows it is the text itself, as `Drives.path` writes it. */
  private final String b;
  private String s; // the text
  Path(String b) { this.b = b; }
  /** The path for a name that the system has given, of which each character is a byte. */
  static Path named(String b) { return new Path(DRIVES ? Host.textOf(b) : b); }
  public static Path of(String first, String... more) {
    if (more.length == 0 && !DRIVES && plain(first)) return clean(first);
    StringBuilder b = new StringBuilder(first);
    for (String m : more) if (!m.isEmpty()) { if (b.length() > 0) b.append(File.separatorChar); b.append(m); }
    if (DRIVES) return new Path(Drives.path(b.toString()));
    // Java takes superfluous slashes out first: its errors name the path without them, but one with a zero.
    if (b.indexOf("\0") >= 0) throw new InvalidPathException(b.toString(), "Nul character not allowed");
    String s = clean(b.toString()).b; byte[] x = Host.exact(s);
    if (x == null) throw new InvalidPathException(s, "Malformed input or input contains unmappable characters");
    return new Path(Host.raw(x));
  }
  /** Whether each character stands for the byte with its number, in every encoding that a system can have here, and none of them is zero. */
  private static boolean plain(String s) { for (int i = 0; i < s.length(); i++) { char c = s.charAt(i); if (c == 0 || c >= 128) return false; } return true; }
  /** Without slashes that say nothing. */
  private static Path clean(String s) { return new Path(s.isEmpty() ? "" : new File(s).getPath()); }
  public static Path of(URI uri) {
    if (uri.getScheme() == null) throw new IllegalArgumentException("Missing scheme");
    if (!uri.getScheme().equalsIgnoreCase("file")) throw new FileSystemNotFoundException("Provider \"" + uri.getScheme() + "\" not installed");
    if (uri.isOpaque()) throw new IllegalArgumentException("URI is not hierarchical");
    if (uri.getRawAuthority() != null && !DRIVES) throw new IllegalArgumentException("URI has an authority component");
    if (uri.getRawFragment() != null) throw new IllegalArgumentException("URI has a fragment component");
    if (uri.getRawQuery() != null) throw new IllegalArgumentException("URI has a query component");
    if (DRIVES) return of(Drives.of(uri));
    // Only this form says which bytes the path has.
    if (!uri.toString().startsWith("file:///")) return new File(uri).toPath();
    String p = uri.getRawPath();
    if (p.isEmpty()) throw new IllegalArgumentException("URI path component is empty");
    StringBuilder b = new StringBuilder();
    for (int i = 0; i < p.length(); i++) {
      char c = p.charAt(i);
      if (c == '%') { c = (char) Integer.parseInt(p.substring(i + 1, i + 3), 16); i += 2; if (c == 0) throw new IllegalArgumentException("Nul character not allowed"); }
      else if (c == 0 || c >= 128) throw new IllegalArgumentException("Bad escape");
      b.append(c);
    }
    return clean(b.toString());
  }
  /** The names, without the root. */
  private List<String> parts() { List<String> l = new ArrayList<>(); if (b.isEmpty()) l.add(""); else for (String p : DRIVES ? b.substring(Drives.root(b)).split("\\\\") : b.split("/")) if (!p.isEmpty()) l.add(p); return l; }
  public boolean isAbsolute() { return DRIVES ? Drives.kind(b) >= 3 : b.startsWith("/"); }
  public Path getRoot() { return DRIVES ? Drives.root(b) == 0 ? null : new Path(b.substring(0, Drives.root(b))) : isAbsolute() ? new Path("/") : null; }
  public Path getFileName() { if (DRIVES) { int k = Drives.root(b); return k > 0 && k == b.length() ? null : new Path(b.substring(Math.max(k, b.lastIndexOf('\\') + 1))); } return b.equals("/") ? null : new Path(b.substring(b.lastIndexOf('/') + 1)); }
  public Path getParent() { if (DRIVES) { int k = Drives.root(b), j = b.lastIndexOf('\\'); return j >= k && j > 0 ? new Path(b.substring(0, j)) : k > 0 && k < b.length() ? getRoot() : null; } int i = b.lastIndexOf('/'); return i > 0 ? new Path(b.substring(0, i)) : i == 0 && b.length() > 1 ? new Path("/") : null; }
  public int getNameCount() { return (DRIVES ? !b.isEmpty() && Drives.root(b) == b.length() : b.equals("/")) ? 0 : parts().size(); }
  public Path getName(int i) { return new Path(parts().get(i)); }
  public Iterator<Path> iterator() { List<Path> l = new ArrayList<>(); for (String p : parts()) l.add(new Path(p)); return l.iterator(); }
  public Path resolve(String other) { return resolve(of(other)); }
  public Path resolve(Path o) { return DRIVES ? new Path(Drives.resolve(b, o.b)) : o.isAbsolute() || b.isEmpty() ? o : o.b.isEmpty() ? this : new Path(b.equals("/") ? "/" + o.b : b + "/" + o.b); }
  public Path resolveSibling(String other) { return resolveSibling(of(other)); }
  public Path resolveSibling(Path other) { Path p = getParent(); return p == null ? other : p.resolve(other); }
  private boolean dots() { for (String p : parts()) if (p.equals(".") || p.equals("..")) return true; return false; }
  public Path relativize(Path o) {
    if (o.equals(this)) return new Path("");
    if (DRIVES ? Drives.kind(b) != Drives.kind(o.b) : isAbsolute() != o.isAbsolute()) throw new IllegalArgumentException("'other' is different type of Path");
    if (DRIVES && !root().equalsIgnoreCase(o.root())) throw new IllegalArgumentException("'other' has different root");
    if (b.isEmpty()) return o;
    Path from = this, to = o;
    if (dots() || o.dots()) { from = normalize(); to = o.normalize(); }
    List<String> x = from.b.isEmpty() ? new ArrayList<>() : from.parts(), y = to.b.isEmpty() ? new ArrayList<>() : to.parts();
    int i = 0;
    while (i < x.size() && i < y.size() && (DRIVES ? x.get(i).equalsIgnoreCase(y.get(i)) : x.get(i).equals(y.get(i)))) i++;
    if (x.subList(i, x.size()).contains("..")) throw new IllegalArgumentException("Unable to compute relative  path from " + this + " to " + o);
    StringJoiner j = new StringJoiner(File.separator);
    for (int k = i; k < x.size(); k++) j.add("..");
    for (int k = i; k < y.size(); k++) j.add(y.get(k));
    return new Path(j.toString());
  }
  public Path normalize() {
    List<String> r = new ArrayList<>();
    for (String p : parts()) { if (p.equals(".")) continue; if (p.equals("..") && !r.isEmpty() && !r.get(r.size() - 1).equals("..")) r.remove(r.size() - 1); else if (!p.equals("..") || !fixed()) r.add(p); }
    return new Path(root() + String.join(File.separator, r));
  }
  /** The text of the root, or nothing. */
  private String root() { return DRIVES ? b.substring(0, Drives.root(b)) : isAbsolute() ? "/" : ""; }
  /** Whether nothing lies above the first name. */
  private boolean fixed() { return DRIVES ? Drives.kind(b) != 0 && Drives.kind(b) != 2 : isAbsolute(); }
  /** Whether the names from place `i` on are those of the other one. */
  private static boolean same(List<String> x, int i, List<String> y) { for (int k = 0; k < y.size(); k++) if (!x.get(i + k).equalsIgnoreCase(y.get(k))) return false; return true; }
  public boolean startsWith(Path o) { if (DRIVES) return root().equalsIgnoreCase(o.root()) && b.isEmpty() == o.b.isEmpty() && parts().size() >= o.parts().size() && same(parts(), 0, o.parts()); return isAbsolute() == o.isAbsolute() && parts().size() >= o.parts().size() && parts().subList(0, o.parts().size()).equals(o.parts()); }
  public boolean startsWith(String other) { return startsWith(of(other)); }
  public boolean endsWith(String other) { return endsWith(of(other)); }
  public boolean endsWith(Path o) { if (DRIVES) { int k = parts().size() - o.parts().size(); return b.isEmpty() == o.b.isEmpty() && k >= 0 && same(parts(), k, o.parts()) && (o.root().isEmpty() || k == 0 && root().equalsIgnoreCase(o.root())); } if (o.isAbsolute()) return equals(o); List<String> x = parts(), y = o.parts(); return x.size() >= y.size() && x.subList(x.size() - y.size(), x.size()).equals(y); }
  /** The directory where the program started, as far as its text says it. */
  private static Path here() { if (DRIVES) return of(System.dir()); return clean(Host.raw(Host.bytes(System.dir()))); }
  public Path toAbsolutePath() { return isAbsolute() ? this : DRIVES ? new Path(Drives.absolute(b, here().b)) : here().resolve(this); }
  public Path toRealPath(LinkOption... o) throws java.io.IOException { Files.check(DRIVES ? toAbsolutePath() : this); return DRIVES ? of(Drives.real(toString(), o.length > 0)) : new Path(Host.real(toAbsolutePath().b)); }
  public FileSystem getFileSystem() { return FileSystems.getDefault(); }
  public File toFile() { return new File(toString()); }
  public URI toUri() {
    Path p = toAbsolutePath();
    if (DRIVES) return Drives.uri(p.b, Files.isDirectory(p));
    StringBuilder r = new StringBuilder("file://");
    for (char c : p.b.toCharArray()) if (c > 32 && c < 127 && "\"%<>?#[]^`{|}\\".indexOf(c) < 0) r.append(c); else r.append('%').append(Character.toUpperCase(Character.forDigit(c >> 4, 16))).append(Character.toUpperCase(Character.forDigit(c & 15, 16)));
    if (r.charAt(r.length() - 1) != '/' && Files.isDirectory(p)) r.append('/');
    return URI.create(r.toString());
  }
  public int compareTo(Path o) { return DRIVES ? Drives.compare(b, o.b) : b.compareTo(o.b); }
  public boolean equals(Object o) { return o instanceof Path && (DRIVES ? Drives.compare(b, ((Path) o).b) == 0 : b.equals(((Path) o).b)); }
  public int hashCode() { return DRIVES ? Drives.hash(b) : b.hashCode(); }
  public String toString() { if (s == null) s = DRIVES ? b : Host.textOf(b); return s; }

  private static Boolean elsewhere;
  /** The bytes for a system call. The path of nothing is the current directory. Java adds the directory of the start itself if its text does not lead there. */
  byte[] zero() {
    if (DRIVES) return Host.zero(Host.bytes(b.isEmpty() ? "." : b));
    if (elsewhere == null) { byte[] d = Host.directory(); elsewhere = d != null && !Arrays.equals(d, Host.bytes(System.dir())); }
    return Host.zero(Host.bytesOf((elsewhere ? toAbsolutePath() : this).b.isEmpty() ? "." : (elsewhere ? toAbsolutePath() : this).b));
  }
}
