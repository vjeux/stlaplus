package java.nio.file;

import java.io.File;
import java.net.URI;
import java.util.*;

public final class Path implements Comparable<Path>, Iterable<Path> {
  private final String s;
  Path(String s) { this.s = s; }
  public static Path of(String a, String... more) {
    StringBuilder b = new StringBuilder(a);
    for (String m : more) if (!m.isEmpty()) { if (b.length() > 0) b.append('/'); b.append(m); }
    if (b.indexOf("\0") >= 0) throw new InvalidPathException(b.toString(), "Nul character not allowed");
    return new Path(b.length() == 0 ? "" : new File(b.toString()).getPath());
  }
  public static Path of(URI uri) {
    if (uri.getScheme() == null) throw new IllegalArgumentException("Missing scheme");
    if (!uri.getScheme().equalsIgnoreCase("file")) throw new FileSystemNotFoundException("Provider \"" + uri.getScheme() + "\" not installed");
    if (uri.isOpaque()) throw new IllegalArgumentException("URI is not hierarchical");
    if (uri.getRawAuthority() != null) throw new IllegalArgumentException("URI has an authority component");
    if (uri.getRawFragment() != null) throw new IllegalArgumentException("URI has a fragment component");
    if (uri.getRawQuery() != null) throw new IllegalArgumentException("URI has a query component");
    if (uri.getPath().isEmpty()) throw new IllegalArgumentException("URI path component is empty");
    return of(uri.getPath());
  }
  private List<String> parts() { List<String> l = new ArrayList<>(); if (s.isEmpty()) l.add(""); else for (String p : s.split("/")) if (!p.isEmpty()) l.add(p); return l; }
  public boolean isAbsolute() { return s.startsWith("/"); }
  public Path getRoot() { return isAbsolute() ? new Path("/") : null; }
  public Path getFileName() { return s.equals("/") ? null : new Path(s.substring(s.lastIndexOf('/') + 1)); }
  public Path getParent() { String p = new File(s).getParent(); return p == null ? null : new Path(p); }
  public int getNameCount() { return s.equals("/") ? 0 : parts().size(); }
  public Path getName(int i) { return new Path(parts().get(i)); }
  public Iterator<Path> iterator() { List<Path> l = new ArrayList<>(); for (String p : parts()) l.add(new Path(p)); return l.iterator(); }
  public Path resolve(String o) { return resolve(of(o)); }
  public Path resolve(Path o) { return o.isAbsolute() || s.isEmpty() ? o : o.s.isEmpty() ? this : new Path(s.equals("/") ? "/" + o.s : s + "/" + o.s); }
  public Path resolveSibling(String o) { Path p = getParent(); return p == null ? of(o) : p.resolve(o); }
  public Path resolveSibling(Path o) { return resolveSibling(o.s); }
  public Path relativize(Path o) {
    if (s.isEmpty()) return o;
    List<String> a = parts(), b = o.parts();
    int i = 0;
    while (i < a.size() && i < b.size() && a.get(i).equals(b.get(i))) i++;
    StringJoiner j = new StringJoiner("/");
    for (int k = i; k < a.size(); k++) j.add("..");
    for (int k = i; k < b.size(); k++) j.add(b.get(k));
    return new Path(j.toString());
  }
  public Path normalize() {
    List<String> r = new ArrayList<>();
    for (String p : parts()) { if (p.equals(".")) continue; if (p.equals("..") && !r.isEmpty() && !r.get(r.size() - 1).equals("..")) r.remove(r.size() - 1); else if (!p.equals("..") || !isAbsolute()) r.add(p); }
    return new Path((isAbsolute() ? "/" : "") + String.join("/", r));
  }
  public boolean startsWith(Path o) { return isAbsolute() == o.isAbsolute() && parts().size() >= o.parts().size() && parts().subList(0, o.parts().size()).equals(o.parts()); }
  public boolean startsWith(String o) { return startsWith(of(o)); }
  public boolean endsWith(String o) { List<String> a = parts(), b = of(o).parts(); return a.size() >= b.size() && a.subList(a.size() - b.size(), a.size()).equals(b); }
  public Path toAbsolutePath() { return isAbsolute() ? this : new Path(new File(s).getAbsolutePath()); }
  public Path toRealPath(LinkOption... o) throws java.io.IOException { if (!Files.exists(this)) throw new NoSuchFileException(s); return new Path(toFile().getCanonicalPath()); }
  public FileSystem getFileSystem() { return FileSystems.getDefault(); }
  public File toFile() { return new File(s); }
  public URI toUri() { return URI.create("file://" + (s.isEmpty() ? new File(".").getAbsoluteFile().toPath().normalize().toFile() : toFile()).toURI().getRawPath()); }
  public int compareTo(Path o) { return s.compareTo(o.s); }
  public boolean equals(Object o) { return o instanceof Path && s.equals(((Path) o).s); }
  public int hashCode() { return s.hashCode(); }
  public String toString() { return s; }
}
