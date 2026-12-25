package java.nio.file;

import java.io.File;
import java.net.URI;
import java.util.*;

public final class Path implements Comparable<Path>, Iterable<Path> {
  /** A path consists of bytes: each character stands for one of them. So a file has the right name even if its bytes are no text in the user's encoding. */
  private final String b;
  private String s; // the text
  Path(String b) { this.b = b; }
  public static Path of(String first, String... more) {
    StringBuilder b = new StringBuilder(first);
    for (String m : more) if (!m.isEmpty()) { if (b.length() > 0) b.append('/'); b.append(m); }
    if (b.indexOf("\0") >= 0) throw new InvalidPathException(b.toString(), "Nul character not allowed");
    byte[] x = Host.exact(b.toString());
    if (x == null) throw new InvalidPathException(b.toString(), "Malformed input or input contains unmappable characters");
    return clean(Host.raw(x));
  }
  /** Without slashes that say nothing. */
  private static Path clean(String s) { return new Path(s.isEmpty() ? "" : new File(s).getPath()); }
  public static Path of(URI uri) {
    if (uri.getScheme() == null) throw new IllegalArgumentException("Missing scheme");
    if (!uri.getScheme().equalsIgnoreCase("file")) throw new FileSystemNotFoundException("Provider \"" + uri.getScheme() + "\" not installed");
    if (uri.isOpaque()) throw new IllegalArgumentException("URI is not hierarchical");
    if (uri.getRawAuthority() != null) throw new IllegalArgumentException("URI has an authority component");
    if (uri.getRawFragment() != null) throw new IllegalArgumentException("URI has a fragment component");
    if (uri.getRawQuery() != null) throw new IllegalArgumentException("URI has a query component");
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
  private List<String> parts() { List<String> l = new ArrayList<>(); if (b.isEmpty()) l.add(""); else for (String p : b.split("/")) if (!p.isEmpty()) l.add(p); return l; }
  public boolean isAbsolute() { return b.startsWith("/"); }
  public Path getRoot() { return isAbsolute() ? new Path("/") : null; }
  public Path getFileName() { return b.equals("/") ? null : new Path(b.substring(b.lastIndexOf('/') + 1)); }
  public Path getParent() { int i = b.lastIndexOf('/'); return i > 0 ? new Path(b.substring(0, i)) : i == 0 && b.length() > 1 ? new Path("/") : null; }
  public int getNameCount() { return b.equals("/") ? 0 : parts().size(); }
  public Path getName(int i) { return new Path(parts().get(i)); }
  public Iterator<Path> iterator() { List<Path> l = new ArrayList<>(); for (String p : parts()) l.add(new Path(p)); return l.iterator(); }
  public Path resolve(String other) { return resolve(of(other)); }
  public Path resolve(Path o) { return o.isAbsolute() || b.isEmpty() ? o : o.b.isEmpty() ? this : new Path(b.equals("/") ? "/" + o.b : b + "/" + o.b); }
  public Path resolveSibling(String other) { return resolveSibling(of(other)); }
  public Path resolveSibling(Path other) { Path p = getParent(); return p == null ? other : p.resolve(other); }
  private boolean dots() { for (String p : parts()) if (p.equals(".") || p.equals("..")) return true; return false; }
  public Path relativize(Path o) {
    if (o.equals(this)) return new Path("");
    if (isAbsolute() != o.isAbsolute()) throw new IllegalArgumentException("'other' is different type of Path");
    if (b.isEmpty()) return o;
    Path from = this, to = o;
    if (dots() || o.dots()) { from = normalize(); to = o.normalize(); }
    List<String> x = from.b.isEmpty() ? new ArrayList<>() : from.parts(), y = to.b.isEmpty() ? new ArrayList<>() : to.parts();
    int i = 0;
    while (i < x.size() && i < y.size() && x.get(i).equals(y.get(i))) i++;
    if (x.subList(i, x.size()).contains("..")) throw new IllegalArgumentException("Unable to compute relative  path from " + this + " to " + o);
    StringJoiner j = new StringJoiner("/");
    for (int k = i; k < x.size(); k++) j.add("..");
    for (int k = i; k < y.size(); k++) j.add(y.get(k));
    return new Path(j.toString());
  }
  public Path normalize() {
    List<String> r = new ArrayList<>();
    for (String p : parts()) { if (p.equals(".")) continue; if (p.equals("..") && !r.isEmpty() && !r.get(r.size() - 1).equals("..")) r.remove(r.size() - 1); else if (!p.equals("..") || !isAbsolute()) r.add(p); }
    return new Path((isAbsolute() ? "/" : "") + String.join("/", r));
  }
  public boolean startsWith(Path o) { return isAbsolute() == o.isAbsolute() && parts().size() >= o.parts().size() && parts().subList(0, o.parts().size()).equals(o.parts()); }
  public boolean startsWith(String other) { return startsWith(of(other)); }
  public boolean endsWith(String other) { return endsWith(of(other)); }
  public boolean endsWith(Path o) { if (o.isAbsolute()) return equals(o); List<String> x = parts(), y = o.parts(); return x.size() >= y.size() && x.subList(x.size() - y.size(), x.size()).equals(y); }
  /** The directory where the program started, as far as its text says it. */
  private static Path here() { return clean(Host.raw(Host.bytes(System.dir()))); }
  public Path toAbsolutePath() { return isAbsolute() ? this : here().resolve(this); }
  public Path toRealPath(LinkOption... o) throws java.io.IOException { Files.check(this); return new Path(Host.real(toAbsolutePath().b)); }
  public FileSystem getFileSystem() { return FileSystems.getDefault(); }
  public File toFile() { return new File(toString()); }
  public URI toUri() {
    Path p = toAbsolutePath();
    StringBuilder r = new StringBuilder("file://");
    for (char c : p.b.toCharArray()) if (c > 32 && c < 127 && "\"%<>?#[]^`{|}\\".indexOf(c) < 0) r.append(c); else r.append('%').append(Character.toUpperCase(Character.forDigit(c >> 4, 16))).append(Character.toUpperCase(Character.forDigit(c & 15, 16)));
    if (r.charAt(r.length() - 1) != '/' && Files.isDirectory(p)) r.append('/');
    return URI.create(r.toString());
  }
  public int compareTo(Path o) { return b.compareTo(o.b); }
  public boolean equals(Object o) { return o instanceof Path && b.equals(((Path) o).b); }
  public int hashCode() { return b.hashCode(); }
  public String toString() { if (s == null) s = Host.textOf(b); return s; }

  private static Boolean elsewhere;
  /** The bytes for a system call. The path of nothing is the current directory. Java adds the directory of the start itself if its text does not lead there. */
  byte[] zero() {
    if (elsewhere == null) { byte[] d = Host.directory(); elsewhere = d != null && !Arrays.equals(d, Host.bytes(System.dir())); }
    return Host.zero(Host.bytesOf((elsewhere ? toAbsolutePath() : this).b.isEmpty() ? "." : (elsewhere ? toAbsolutePath() : this).b));
  }
}
