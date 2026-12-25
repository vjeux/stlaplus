package java.nio.file;

import java.io.*;
import java.nio.charset.*;
import java.nio.file.attribute.FileAttribute;
import java.util.*;
import java.util.stream.Stream;

public final class Files {
  private static final Random RANDOM = new Random();
  private static byte[] zero(Path p) { return p.zero(); }
  static void check(Path p) throws IOException { long[] s = look(p, true); if (s[8] != 0) throw error((int) s[8], p); }
  private static IOException error(int e, Path p) { return error(e, p, null); }
  private static IOException error(int e, Path p, Path other) {
    String a = p.toString(), b = other == null ? null : other.toString();
    switch (-e) {
      case 2: return new NoSuchFileException(a, b, null);
      case 17: return new FileAlreadyExistsException(a, b, null);
      case 13: return new AccessDeniedException(a, b, null);
      case 40: return new FileSystemException(a, b, Sys.error(e) + " or unable to access attributes of symbolic link");
      default: return new FileSystemException(a, b, Sys.error(e));
    }
  }

  // ---------------------------------------------------------------- opening

  private static final int SYNC = 0x101000, DSYNC = 0x1000, NOFOLLOW = 0x20000;
  private static int open(Path p, int flags) throws IOException { int fd = Sys.open(zero(p), flags, 0666); if (fd < 0) throw error(fd, p); return fd; }
  public static InputStream newInputStream(Path p, OpenOption... o) throws IOException {
    int f = 0;
    for (OpenOption x : o) {
      if (x == null) throw new NullPointerException();
      if (x == StandardOpenOption.APPEND || x == StandardOpenOption.WRITE) throw new UnsupportedOperationException("'" + x + "' not allowed");
      if (x == LinkOption.NOFOLLOW_LINKS) f |= NOFOLLOW;
      else if (!(x instanceof StandardOpenOption)) throw new UnsupportedOperationException(x + " not supported");
    }
    int fd = open(p, f);
    for (OpenOption x : o) if (x == StandardOpenOption.DELETE_ON_CLOSE) Sys.unlink(zero(p));
    return new FileInputStream(new FileDescriptor(fd));
  }
  public static OutputStream newOutputStream(Path p, OpenOption... o) throws IOException {
    if (o.length == 0) o = new OpenOption[] {StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING};
    int f = Sys.O_WRONLY;
    boolean fresh = false, away = false;
    for (OpenOption x : o) {
      if (x == null) throw new NullPointerException();
      if (x == StandardOpenOption.READ) throw new IllegalArgumentException("READ not allowed");
      if (x == StandardOpenOption.APPEND) f |= Sys.O_APPEND;
      else if (x == StandardOpenOption.CREATE) f |= Sys.O_CREAT;
      else if (x == StandardOpenOption.CREATE_NEW) fresh = true;
      else if (x == StandardOpenOption.TRUNCATE_EXISTING) f |= Sys.O_TRUNC;
      else if (x == StandardOpenOption.SYNC) f |= SYNC;
      else if (x == StandardOpenOption.DSYNC) f |= DSYNC;
      else if (x == StandardOpenOption.DELETE_ON_CLOSE) away = true;
      else if (x == LinkOption.NOFOLLOW_LINKS) f |= NOFOLLOW;
      else if (!(x instanceof StandardOpenOption)) throw new UnsupportedOperationException(x + " not supported");
    }
    if ((f & Sys.O_APPEND) != 0 && (f & Sys.O_TRUNC) != 0) throw new IllegalArgumentException("APPEND + TRUNCATE_EXISTING not allowed");
    int fd = open(p, fresh ? f & ~Sys.O_TRUNC | Sys.O_CREAT | Sys.O_EXCL : f);
    if (away) Sys.unlink(zero(p));
    return new FileOutputStream(new FileDescriptor(fd));
  }

  // ---------------------------------------------------------------- text. What is not valid in a character set is an error here, unlike with the readers and writers of java.io.

  public static BufferedReader newBufferedReader(Path p) throws IOException { return newBufferedReader(p, StandardCharsets.UTF_8); }
  public static BufferedReader newBufferedReader(Path p, Charset c) throws IOException { CharsetDecoder d = c.newDecoder(); return new BufferedReader(new InputStreamReader(newInputStream(p), d)); }
  public static BufferedWriter newBufferedWriter(Path p, OpenOption... o) throws IOException { return newBufferedWriter(p, StandardCharsets.UTF_8, o); }
  public static BufferedWriter newBufferedWriter(Path p, Charset c, OpenOption... o) throws IOException { CharsetEncoder e = c.newEncoder(); return new BufferedWriter(new OutputStreamWriter(newOutputStream(p, o), e)); }
  public static byte[] readAllBytes(Path p) throws IOException { try (InputStream in = newInputStream(p)) { return in.readAllBytes(); } }
  public static String readString(Path p) throws IOException { return readString(p, StandardCharsets.UTF_8); }
  public static String readString(Path p, Charset c) throws IOException { Objects.requireNonNull(p); Objects.requireNonNull(c); return c.strict(readAllBytes(p)); }
  public static List<String> readAllLines(Path p) throws IOException { return readAllLines(p, StandardCharsets.UTF_8); }
  public static List<String> readAllLines(Path p, Charset c) throws IOException { List<String> l = new ArrayList<>(); try (BufferedReader r = newBufferedReader(p, c)) { for (String s; (s = r.readLine()) != null; ) l.add(s); } return l; }
  public static Stream<String> lines(Path p) throws IOException { return lines(p, StandardCharsets.UTF_8); }
  public static Stream<String> lines(Path p, Charset c) throws IOException {
    BufferedReader r = newBufferedReader(p, c);
    return Stream.over(new Iterator<String>() {
      String next;
      boolean ended;
      public boolean hasNext() {
        if (next == null && !ended) try { next = r.readLine(); if (next == null) { ended = true; r.close(); } } catch (IOException e) { throw new UncheckedIOException(e); }
        return next != null;
      }
      public String next() { if (!hasNext()) throw new NoSuchElementException(); String s = next; next = null; return s; }
    });
  }
  public static Path write(Path p, byte[] b, OpenOption... o) throws IOException { Objects.requireNonNull(b); try (OutputStream s = newOutputStream(p, o)) { s.write(b); } return p; }
  public static Path write(Path p, Iterable<? extends CharSequence> l, OpenOption... o) throws IOException { return write(p, l, StandardCharsets.UTF_8, o); }
  public static Path write(Path p, Iterable<? extends CharSequence> l, Charset c, OpenOption... o) throws IOException { Objects.requireNonNull(l); try (BufferedWriter w = newBufferedWriter(p, c, o)) { for (CharSequence s : l) { w.append(s); w.newLine(); } } return p; }
  public static Path writeString(Path p, CharSequence s, OpenOption... o) throws IOException { return writeString(p, s, StandardCharsets.UTF_8, o); }
  public static Path writeString(Path p, CharSequence s, Charset c, OpenOption... o) throws IOException { Objects.requireNonNull(p); Objects.requireNonNull(s); Objects.requireNonNull(c); return write(p, c.strict(String.valueOf(s)), o); }

  // ---------------------------------------------------------------- what a file is

  /** What `Sys.stat` tells. s[8] is its error. */
  private static long[] look(Path p, boolean follow) { long[] s = new long[9]; s[8] = Sys.stat(zero(p), s, follow); return s; }
  private static long[] stat(Path p, boolean follow) { long[] s = look(p, follow); return s[8] == 0 ? s : null; }
  private static boolean kind(long[] s, int k) { return s != null && (s[0] & 0170000) == k; }
  private static boolean directory(long[] s) { return kind(s, 0040000); }
  private static boolean follow(LinkOption[] o) { boolean f = true; for (LinkOption x : o) if (x == null) throw new NullPointerException(); else f = false; return f; }
  public static boolean exists(Path p, LinkOption... o) { return stat(p, follow(o)) != null; }
  public static boolean notExists(Path p, LinkOption... o) { return look(p, follow(o))[8] == -2; }
  public static boolean isDirectory(Path p, LinkOption... o) { return directory(stat(p, follow(o))); }
  public static boolean isRegularFile(Path p, LinkOption... o) { return kind(stat(p, follow(o)), 0100000); }
  public static boolean isSymbolicLink(Path p) { return kind(stat(p, false), 0120000); }
  public static boolean isReadable(Path p) { return Sys.access(zero(p), 4) == 0; }
  public static boolean isWritable(Path p) { return Sys.access(zero(p), 2) == 0; }
  public static boolean isExecutable(Path p) { return Sys.access(zero(p), 1) == 0; }
  public static long size(Path p) throws IOException { long[] s = look(p, true); if (s[8] != 0) throw error((int) s[8], p); return s[1]; }

  // ---------------------------------------------------------------- directories

  public static Path createFile(Path p, FileAttribute<?>... a) throws IOException { Sys.close(open(p, Sys.O_WRONLY | Sys.O_CREAT | Sys.O_EXCL)); return p; }
  public static Path createDirectory(Path p, FileAttribute<?>... a) throws IOException { int e = Sys.mkdir(zero(p), 0777); if (e < 0) throw error(e, p); return p; }
  /** 0, or the error; a directory that is there already is fine. */
  private static int directory(Path p) throws IOException { int e = Sys.mkdir(zero(p), 0777); if (e == -17) { if (isDirectory(p)) return 0; throw error(e, p); } return e; }
  public static Path createDirectories(Path p, FileAttribute<?>... a) throws IOException {
    int first = directory(p);
    if (first == 0) return p;
    // From the first parent that is there.
    Path to = p.toAbsolutePath(), up = to.getParent();
    for (int e; up != null && (e = Sys.access(zero(up), 0)) != 0; up = up.getParent()) if (e != -2) throw error(e, up);
    if (up == null) throw new FileSystemException(p.toString(), null, "Unable to determine if root directory exists");
    for (Path n : up.relativize(to)) { up = up.resolve(n); int e = directory(up); if (e < 0) throw error(e, up); }
    return p;
  }
  private static String unique() { synchronized (RANDOM) { return Long.toUnsignedString(RANDOM.nextLong()); } }
  private static Path unique(Path dir, String prefix, String suffix) {
    Path name = Path.of((prefix == null ? "" : prefix) + unique() + suffix);
    if (name.getParent() != null) throw new IllegalArgumentException("Invalid prefix or suffix");
    return dir == null ? Path.of(System.temp()).resolve(name) : dir.resolve(name);
  }
  public static Path createTempDirectory(String prefix, FileAttribute<?>... a) throws IOException { return temp(null, prefix); }
  public static Path createTempDirectory(Path dir, String prefix, FileAttribute<?>... a) throws IOException { return temp(Objects.requireNonNull(dir), prefix); }
  private static Path temp(Path dir, String prefix) throws IOException { while (true) { Path p = unique(dir, prefix, ""); int e = Sys.mkdir(zero(p), 0700); if (e == 0) return p; if (e != -17) throw error(e, p); } }
  public static Path createTempFile(String prefix, String suffix, FileAttribute<?>... a) throws IOException { return temp(null, prefix, suffix); }
  public static Path createTempFile(Path dir, String prefix, String suffix, FileAttribute<?>... a) throws IOException { return temp(Objects.requireNonNull(dir), prefix, suffix); }
  private static Path temp(Path dir, String prefix, String suffix) throws IOException {
    while (true) { Path p = unique(dir, prefix, suffix == null ? ".tmp" : suffix); int fd = Sys.open(zero(p), Sys.O_RDWR | Sys.O_CREAT | Sys.O_EXCL, 0600); if (fd >= 0) { Sys.close(fd); return p; } if (fd != -17) throw error(fd, p); }
  }
  /** Removes what `s` tells about. */
  private static void delete(Path p, long[] s) throws IOException {
    boolean dir = directory(s);
    int e = dir ? Sys.rmdir(zero(p)) : Sys.unlink(zero(p));
    if (dir && (e == -17 || e == -39)) throw new DirectoryNotEmptyException(p.toString());
    if (e < 0) throw error(e, p);
  }
  public static void delete(Path p) throws IOException { long[] s = look(p, false); if (s[8] != 0) throw error((int) s[8], p); delete(p, s); }
  public static boolean deleteIfExists(Path p) throws IOException { try { delete(p); return true; } catch (NoSuchFileException e) { return false; } }

  // ---------------------------------------------------------------- copy and move

  private static boolean has(CopyOption[] o, CopyOption x, CopyOption not, String text) {
    boolean r = false;
    for (CopyOption y : o) { if (y == null) throw new NullPointerException(); if (y == not) throw new UnsupportedOperationException(text + y); r |= y == x; }
    return r;
  }
  private static boolean same(long[] a, long[] b) { return a[3] == b[3] && a[4] == b[4]; }
  public static Path copy(Path a, Path b, CopyOption... o) throws IOException {
    boolean replace = has(o, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE, "Unsupported copy option: ");
    copy(a, b, look(a, true), replace, has(o, StandardCopyOption.COPY_ATTRIBUTES, null, ""));
    return b;
  }
  private static void copy(Path a, Path b, long[] s, boolean replace, boolean all) throws IOException {
    if (s[8] != 0) throw error((int) s[8], a);
    long[] t = stat(b, false);
    if (t != null) {
      if (same(s, t)) return;
      if (!replace) throw new FileAlreadyExistsException(b.toString());
      delete(b, t);
    }
    int mode = (int) s[0] & 07777, e = 0;
    if (directory(s)) { e = Sys.mkdir(zero(b), mode); if (e < 0) throw error(e, b); }
    else try (InputStream in = newInputStream(a)) {
      int fd = Sys.open(zero(b), Sys.O_WRONLY | Sys.O_CREAT | Sys.O_EXCL, mode);
      if (fd < 0) throw error(fd, b);
      try (OutputStream out = new FileOutputStream(new FileDescriptor(fd))) { in.transferTo(out); }
    }
    if (all) Sys.chmod(zero(b), mode);
  }
  public static long copy(InputStream in, Path b, CopyOption... o) throws IOException {
    Objects.requireNonNull(in);
    boolean replace = false;
    for (CopyOption y : o) if (y == StandardCopyOption.REPLACE_EXISTING) replace = true; else if (y == null) throw new NullPointerException("options contains 'null'"); else throw new UnsupportedOperationException(y + " not supported");
    if (replace) deleteIfExists(b);
    try (OutputStream out = newOutputStream(b, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE)) { return in.transferTo(out); }
  }
  public static long copy(Path a, OutputStream out) throws IOException { Objects.requireNonNull(out); try (InputStream in = newInputStream(a)) { return in.transferTo(out); } }
  public static Path move(Path a, Path b, CopyOption... o) throws IOException {
    boolean replace = has(o, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.COPY_ATTRIBUTES, "Unsupported option: ");
    if (has(o, StandardCopyOption.ATOMIC_MOVE, null, "")) {
      int e = Sys.rename(zero(a), zero(b));
      if (e == -18) throw new AtomicMoveNotSupportedException(a.toString(), b.toString(), Sys.error(e));
      if (e < 0) throw error(e, a, b);
      return b;
    }
    long[] s = look(a, false), t = stat(b, false);
    if (s[8] != 0) throw error((int) s[8], a);
    if (t != null) {
      if (same(s, t)) return b;
      if (!replace) throw new FileAlreadyExistsException(b.toString());
      delete(b, t);
    }
    int e = Sys.rename(zero(a), zero(b));
    if (e == -18 || e == -21) { copy(a, b, s, true, true); delete(a, s); return b; }
    if (e < 0) throw error(e, a, b);
    return b;
  }
  public static boolean isSameFile(Path a, Path b) throws IOException { if (a.equals(b)) return true; long[] s = look(a, true), t = look(b, true); if (s[8] != 0) throw error((int) s[8], a); if (t[8] != 0) throw error((int) t[8], b); return same(s, t); }

  public static boolean isHidden(Path p) throws IOException { Path n = p.getFileName(); return n != null && n.toString().startsWith("."); }
  public static DirectoryStream<Path> newDirectoryStream(Path p) throws IOException { return newDirectoryStream(p, x -> true); }
  public static DirectoryStream<Path> newDirectoryStream(Path p, DirectoryStream.Filter<? super Path> f) throws IOException {
    List<Path> l = new ArrayList<>();
    for (Iterator<Path> i = list(p).iterator(); i.hasNext(); ) { Path x = i.next(); if (f.accept(x)) l.add(x); }
    return new DirectoryStream<Path>() { @Override public Iterator<Path> iterator() { return l.iterator(); } @Override public void close() { } };
  }
  public static Stream<Path> list(Path p) throws IOException {
    int fd = Sys.open(zero(p), 0x10000, 0);
    if (fd == -20) throw new NotDirectoryException(p.toString());
    if (fd < 0) throw error(fd, p);
    Sys.close(fd);
    List<Path> l = new ArrayList<>();
    for (String s : Host.names(zero(p))) l.add(p.resolve(new Path(s)));
    return l.stream();
  }
  private static void walk(Path p, List<Path> l) { l.add(p); List<String> a = isDirectory(p, LinkOption.NOFOLLOW_LINKS) ? Host.names(zero(p)) : null; if (a != null) for (String s : a) walk(p.resolve(new Path(s)), l); }
  public static Stream<Path> walk(Path p, FileVisitOption... o) throws IOException { long[] s = look(p, true); if (s[8] != 0) throw error((int) s[8], p); List<Path> l = new ArrayList<>(); walk(p, l); return l.stream(); }
}
