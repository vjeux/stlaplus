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
  /** On Windows, only a file that was opened here can be deleted and renamed while it is open. */
  private static final int SHARED = Sys.windows() ? 0x1000000 : 0;
  /** There, the system itself takes a file away when it is closed. Elsewhere its name can go at once. */
  private static final int AWAY = Sys.windows() ? 0x2000000 : 0;
  private static int open(Path p, int flags) throws IOException { int fd = Sys.open(zero(p), flags | SHARED, 0666); if (fd == -40 && (flags & NOFOLLOW) != 0) throw new IOException(Sys.error(fd) + " (NOFOLLOW_LINKS specified)"); if (fd < 0) throw error(fd, p); return fd; }
  public static InputStream newInputStream(Path path, OpenOption... options) throws IOException {
    int f = 0;
    for (OpenOption x : options) {
      if (x == null) throw new NullPointerException();
      if (x == StandardOpenOption.APPEND || x == StandardOpenOption.WRITE) throw new UnsupportedOperationException("'" + x + "' not allowed");
      if (x == LinkOption.NOFOLLOW_LINKS) f |= NOFOLLOW;
      else if (x == StandardOpenOption.DELETE_ON_CLOSE) f |= AWAY;
      else if (!(x instanceof StandardOpenOption)) throw new UnsupportedOperationException(x + " not supported");
    }
    int fd = open(path, f);
    if (AWAY == 0) for (OpenOption x : options) if (x == StandardOpenOption.DELETE_ON_CLOSE) Sys.unlink(zero(path));
    return new FileInputStream(new FileDescriptor(fd));
  }
  public static OutputStream newOutputStream(Path path, OpenOption... options) throws IOException {
    if (options.length == 0) options = new OpenOption[] {StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING};
    int f = Sys.O_WRONLY;
    boolean fresh = false, away = false;
    for (OpenOption x : options) {
      if (x == null) throw new NullPointerException();
      if (x == StandardOpenOption.READ) throw new IllegalArgumentException("READ not allowed");
      if (x == StandardOpenOption.APPEND) f |= Sys.O_APPEND;
      else if (x == StandardOpenOption.CREATE) f |= Sys.O_CREAT;
      else if (x == StandardOpenOption.CREATE_NEW) fresh = true;
      else if (x == StandardOpenOption.TRUNCATE_EXISTING) f |= Sys.O_TRUNC;
      else if (x == StandardOpenOption.SYNC) f |= SYNC;
      else if (x == StandardOpenOption.DSYNC) f |= DSYNC;
      else if (x == StandardOpenOption.DELETE_ON_CLOSE) { away = AWAY == 0; f |= AWAY; }
      else if (x == LinkOption.NOFOLLOW_LINKS) f |= NOFOLLOW;
      else if (!(x instanceof StandardOpenOption)) throw new UnsupportedOperationException(x + " not supported");
    }
    if ((f & Sys.O_APPEND) != 0 && (f & Sys.O_TRUNC) != 0) throw new IllegalArgumentException("APPEND + TRUNCATE_EXISTING not allowed");
    int fd = open(path, fresh ? f & ~Sys.O_TRUNC | Sys.O_CREAT | Sys.O_EXCL : f);
    if (away) Sys.unlink(zero(path));
    return new FileOutputStream(new FileDescriptor(fd));
  }

  // ---------------------------------------------------------------- text. What is not valid in a character set is an error here, unlike with the readers and writers of java.io.

  public static BufferedReader newBufferedReader(Path path) throws IOException { return newBufferedReader(path, StandardCharsets.UTF_8); }
  public static BufferedReader newBufferedReader(Path path, Charset cs) throws IOException { CharsetDecoder d = cs.newDecoder(); return new BufferedReader(new InputStreamReader(newInputStream(path), d)); }
  public static BufferedWriter newBufferedWriter(Path path, OpenOption... options) throws IOException { return newBufferedWriter(path, StandardCharsets.UTF_8, options); }
  public static BufferedWriter newBufferedWriter(Path path, Charset cs, OpenOption... options) throws IOException { CharsetEncoder e = cs.newEncoder(); return new BufferedWriter(new OutputStreamWriter(newOutputStream(path, options), e)); }
  public static byte[] readAllBytes(Path path) throws IOException { try (InputStream in = newInputStream(path)) { return in.readAllBytes(); } }
  public static String readString(Path path) throws IOException { return readString(path, StandardCharsets.UTF_8); }
  public static String readString(Path path, Charset cs) throws IOException { Objects.requireNonNull(path); Objects.requireNonNull(cs); return cs.strict(readAllBytes(path)); }
  public static List<String> readAllLines(Path path) throws IOException { return readAllLines(path, StandardCharsets.UTF_8); }
  public static List<String> readAllLines(Path path, Charset cs) throws IOException { List<String> l = new ArrayList<>(); try (BufferedReader r = newBufferedReader(path, cs)) { for (String s; (s = r.readLine()) != null; ) l.add(s); } return l; }
  public static Stream<String> lines(Path path) throws IOException { return lines(path, StandardCharsets.UTF_8); }
  public static Stream<String> lines(Path path, Charset cs) throws IOException {
    BufferedReader r = newBufferedReader(path, cs);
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
  public static Path write(Path path, byte[] bytes, OpenOption... options) throws IOException { Objects.requireNonNull(bytes); try (OutputStream s = newOutputStream(path, options)) { s.write(bytes); } return path; }
  public static Path write(Path path, Iterable<? extends CharSequence> lines, OpenOption... options) throws IOException { return write(path, lines, StandardCharsets.UTF_8, options); }
  public static Path write(Path path, Iterable<? extends CharSequence> lines, Charset cs, OpenOption... options) throws IOException { Objects.requireNonNull(lines); try (BufferedWriter w = newBufferedWriter(path, cs, options)) { for (CharSequence s : lines) { w.append(s); w.newLine(); } } return path; }
  public static Path writeString(Path path, CharSequence csq, OpenOption... options) throws IOException { return writeString(path, csq, StandardCharsets.UTF_8, options); }
  public static Path writeString(Path path, CharSequence csq, Charset cs, OpenOption... options) throws IOException { Objects.requireNonNull(path); Objects.requireNonNull(csq); Objects.requireNonNull(cs); return write(path, cs.strict(String.valueOf(csq)), options); }

  // ---------------------------------------------------------------- what a file is

  /** What `Sys.stat` tells. s[8] is its error. */
  private static long[] look(Path p, boolean follow) { long[] s = new long[9]; s[8] = Sys.stat(zero(p), s, follow); return s; }
  private static long[] stat(Path p, boolean follow) { long[] s = look(p, follow); return s[8] == 0 ? s : null; }
  private static boolean kind(long[] s, int k) { return s != null && (s[0] & 0170000) == k; }
  private static boolean directory(long[] s) { return kind(s, 0040000); }
  private static boolean follow(LinkOption[] o) { boolean f = true; for (LinkOption x : o) if (x == null) throw new NullPointerException(); else f = false; return f; }
  public static boolean exists(Path path, LinkOption... options) { return stat(path, follow(options)) != null; }
  public static boolean notExists(Path path, LinkOption... options) { return look(path, follow(options))[8] == -2; }
  public static boolean isDirectory(Path path, LinkOption... options) { return directory(stat(path, follow(options))); }
  public static boolean isRegularFile(Path path, LinkOption... options) { return kind(stat(path, follow(options)), 0100000); }
  public static boolean isSymbolicLink(Path path) { return kind(stat(path, false), 0120000); }
  public static boolean isReadable(Path path) { return Sys.access(zero(path), 4) == 0; }
  public static boolean isWritable(Path path) { return Sys.access(zero(path), 2) == 0; }
  public static boolean isExecutable(Path path) { return Sys.access(zero(path), 1) == 0; }
  public static long size(Path path) throws IOException { long[] s = look(path, true); if (s[8] != 0) throw error((int) s[8], path); return s[1]; }

  // ---------------------------------------------------------------- directories

  public static Path createFile(Path path, FileAttribute<?>... attrs) throws IOException { Sys.close(open(path, Sys.O_WRONLY | Sys.O_CREAT | Sys.O_EXCL)); return path; }
  public static Path createDirectory(Path dir, FileAttribute<?>... attrs) throws IOException { int e = Sys.mkdir(zero(dir), 0777); if (e < 0) throw error(e, dir); return dir; }
  /** 0, or the error; a directory that is there already is fine. */
  private static int directory(Path p) throws IOException { int e = Sys.mkdir(zero(p), 0777); if (e == -17) { if (isDirectory(p)) return 0; throw error(e, p); } return e; }
  public static Path createDirectories(Path dir, FileAttribute<?>... attrs) throws IOException {
    int first = directory(dir);
    if (first == 0) return dir;
    // From the first parent that is there.
    Path to = dir.toAbsolutePath(), up = to.getParent();
    for (int e; up != null && (e = Sys.access(zero(up), 0)) != 0; up = up.getParent()) if (e != -2) throw error(e, up);
    if (up == null) throw new FileSystemException(dir.toString(), null, "Unable to determine if root directory exists");
    for (Path n : up.relativize(to)) { up = up.resolve(n); int e = directory(up); if (e < 0) throw error(e, up); }
    return dir;
  }
  private static String unique() { synchronized (RANDOM) { return Long.toUnsignedString(RANDOM.nextLong()); } }
  private static Path unique(Path dir, String prefix, String suffix) {
    Path name = Path.of((prefix == null ? "" : prefix) + unique() + suffix);
    if (name.getParent() != null) throw new IllegalArgumentException("Invalid prefix or suffix");
    return dir == null ? Path.of(System.temp()).resolve(name) : dir.resolve(name);
  }
  public static Path createTempDirectory(String prefix, FileAttribute<?>... attrs) throws IOException { return temp(null, prefix); }
  public static Path createTempDirectory(Path dir, String prefix, FileAttribute<?>... attrs) throws IOException { return temp(Objects.requireNonNull(dir), prefix); }
  private static Path temp(Path dir, String prefix) throws IOException { while (true) { Path p = unique(dir, prefix, ""); int e = Sys.mkdir(zero(p), 0700); if (e == 0) return p; if (e != -17) throw error(e, p); } }
  public static Path createTempFile(String prefix, String suffix, FileAttribute<?>... attrs) throws IOException { return temp(null, prefix, suffix); }
  public static Path createTempFile(Path dir, String prefix, String suffix, FileAttribute<?>... attrs) throws IOException { return temp(Objects.requireNonNull(dir), prefix, suffix); }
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
  public static void delete(Path path) throws IOException { long[] s = look(path, false); if (s[8] != 0) throw error((int) s[8], path); delete(path, s); }
  public static boolean deleteIfExists(Path path) throws IOException { try { delete(path); return true; } catch (NoSuchFileException e) { return false; } }

  // ---------------------------------------------------------------- copy and move

  private static boolean has(CopyOption[] o, CopyOption x, CopyOption not, String text) {
    boolean r = false;
    for (CopyOption y : o) { if (y == null) throw new NullPointerException(); if (y == not) throw new UnsupportedOperationException(text + y); r |= y == x; }
    return r;
  }
  private static boolean same(long[] a, long[] b) { return a[3] == b[3] && a[4] == b[4]; }
  public static Path copy(Path source, Path target, CopyOption... options) throws IOException {
    boolean replace = has(options, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE, "Unsupported copy option: ");
    copy(source, target, look(source, true), replace, has(options, StandardCopyOption.COPY_ATTRIBUTES, null, ""));
    return target;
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
  public static long copy(InputStream in, Path target, CopyOption... options) throws IOException {
    Objects.requireNonNull(in);
    boolean replace = false;
    for (CopyOption y : options) if (y == StandardCopyOption.REPLACE_EXISTING) replace = true; else if (y == null) throw new NullPointerException("options contains 'null'"); else throw new UnsupportedOperationException(y + " not supported");
    if (replace) deleteIfExists(target);
    try (OutputStream out = newOutputStream(target, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE)) { return in.transferTo(out); }
  }
  public static long copy(Path source, OutputStream out) throws IOException { Objects.requireNonNull(out); try (InputStream in = newInputStream(source)) { return in.transferTo(out); } }
  public static Path move(Path source, Path target, CopyOption... options) throws IOException {
    boolean replace = has(options, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.COPY_ATTRIBUTES, "Unsupported option: ");
    if (has(options, StandardCopyOption.ATOMIC_MOVE, null, "")) {
      int e = Sys.replace(zero(source), zero(target));
      if (e == -18) throw new AtomicMoveNotSupportedException(source.toString(), target.toString(), Sys.error(e));
      if (e < 0) throw error(e, source, target);
      return target;
    }
    long[] s = look(source, false), t = stat(target, false);
    if (s[8] != 0) throw error((int) s[8], source);
    if (t != null) {
      if (same(s, t)) return target;
      if (!replace) throw new FileAlreadyExistsException(target.toString());
      delete(target, t);
    }
    int e = Sys.rename(zero(source), zero(target));
    if (e == -18 || e == -21) { copy(source, target, s, true, true); delete(source, s); return target; }
    if (e < 0) throw error(e, source, target);
    return target;
  }
  public static boolean isSameFile(Path path, Path path2) throws IOException { if (path.equals(path2)) return true; long[] s = look(path, true), t = look(path2, true); if (s[8] != 0) throw error((int) s[8], path); if (t[8] != 0) throw error((int) t[8], path2); return same(s, t); }

  public static boolean isHidden(Path path) throws IOException { if (Sys.windows()) return Drives.hidden(zero(path)); Path n = path.getFileName(); return n != null && n.toString().startsWith("."); }
  public static DirectoryStream<Path> newDirectoryStream(Path dir) throws IOException { return newDirectoryStream(dir, x -> true); }
  public static DirectoryStream<Path> newDirectoryStream(Path dir, DirectoryStream.Filter<? super Path> filter) throws IOException {
    List<Path> l = new ArrayList<>();
    for (Iterator<Path> i = list(dir).iterator(); i.hasNext(); ) { Path x = i.next(); if (filter.accept(x)) l.add(x); }
    return new DirectoryStream<Path>() { @Override public Iterator<Path> iterator() { return l.iterator(); } @Override public void close() { } };
  }
  public static Stream<Path> list(Path dir) throws IOException {
    int fd = Sys.open(zero(dir), 0x10000, 0);
    if (fd == -20) throw new NotDirectoryException(dir.toString());
    if (fd < 0) throw error(fd, dir);
    Sys.close(fd);
    List<Path> l = new ArrayList<>();
    for (String s : Host.names(zero(dir))) l.add(dir.resolve(Path.named(s)));
    return l.stream();
  }
  private static void walk(Path p, List<Path> l) { l.add(p); List<String> a = isDirectory(p, LinkOption.NOFOLLOW_LINKS) ? Host.names(zero(p)) : null; if (a != null) for (String s : a) walk(p.resolve(Path.named(s)), l); }
  public static Stream<Path> walk(Path start, FileVisitOption... options) throws IOException { long[] s = look(start, true); if (s[8] != 0) throw error((int) s[8], start); List<Path> l = new ArrayList<>(); walk(start, l); return l.stream(); }
}
