package java.nio.file;

import java.io.*;
import java.nio.charset.*;
import java.nio.file.attribute.FileAttribute;
import java.util.*;
import java.util.stream.Stream;

public final class Files {
  private static final Random RANDOM = new Random();
  static byte[] zero(Path p) { return (p + "\0").getBytes(); }
  private static IOException error(int e, Path p) {
    switch (-e) {
      case 2: return new NoSuchFileException(p.toString());
      case 17: return new FileAlreadyExistsException(p.toString());
      case 13: return new AccessDeniedException(p.toString());
      case 39: return new DirectoryNotEmptyException(p.toString());
      case 20: return new FileSystemException(p.toString(), null, "Not a directory");
      default: return new FileSystemException(p.toString(), null, Sys.error(e));
    }
  }
  private static int open(Path p, int flags) throws IOException { int fd = Sys.open(zero(p), flags, 0666); if (fd < 0) throw error(fd, p); return fd; }
  private static int flags(OpenOption[] o) {
    if (o.length == 0) return Sys.O_WRONLY | Sys.O_CREAT | Sys.O_TRUNC;
    int f = Sys.O_WRONLY;
    for (OpenOption x : o) {
      if (x == StandardOpenOption.APPEND) f |= Sys.O_APPEND;
      else if (x == StandardOpenOption.CREATE) f |= Sys.O_CREAT;
      else if (x == StandardOpenOption.CREATE_NEW) f |= Sys.O_CREAT | Sys.O_EXCL;
      else if (x == StandardOpenOption.TRUNCATE_EXISTING) f |= Sys.O_TRUNC;
      else if (x == StandardOpenOption.READ) throw new IllegalArgumentException("READ not allowed");
    }
    return f;
  }
  public static InputStream newInputStream(Path p, OpenOption... o) throws IOException { return new FileInputStream(new FileDescriptor(open(p, 0))); }
  public static OutputStream newOutputStream(Path p, OpenOption... o) throws IOException { return new FileOutputStream(new FileDescriptor(open(p, flags(o)))); }
  public static BufferedReader newBufferedReader(Path p) throws IOException { return newBufferedReader(p, StandardCharsets.UTF_8); }
  public static BufferedReader newBufferedReader(Path p, Charset c) throws IOException { return new BufferedReader(new InputStreamReader(newInputStream(p), c)); }
  public static BufferedWriter newBufferedWriter(Path p, OpenOption... o) throws IOException { return newBufferedWriter(p, StandardCharsets.UTF_8, o); }
  public static BufferedWriter newBufferedWriter(Path p, Charset c, OpenOption... o) throws IOException { return new BufferedWriter(new OutputStreamWriter(newOutputStream(p, o), c)); }
  public static byte[] readAllBytes(Path p) throws IOException { try (InputStream in = newInputStream(p)) { return in.readAllBytes(); } }
  public static String readString(Path p) throws IOException { return new String(readAllBytes(p)); }
  public static String readString(Path p, Charset c) throws IOException { return new String(readAllBytes(p), c); }
  public static List<String> readAllLines(Path p) throws IOException { return readAllLines(p, StandardCharsets.UTF_8); }
  public static List<String> readAllLines(Path p, Charset c) throws IOException { List<String> l = new ArrayList<>(); try (BufferedReader r = newBufferedReader(p, c)) { for (String s; (s = r.readLine()) != null; ) l.add(s); } return l; }
  public static Stream<String> lines(Path p) throws IOException { return readAllLines(p).stream(); }
  public static Path write(Path p, byte[] b, OpenOption... o) throws IOException { try (OutputStream s = newOutputStream(p, o)) { s.write(b); } return p; }
  public static Path write(Path p, Iterable<? extends CharSequence> l, OpenOption... o) throws IOException { return write(p, l, StandardCharsets.UTF_8, o); }
  public static Path write(Path p, Iterable<? extends CharSequence> l, Charset c, OpenOption... o) throws IOException { try (BufferedWriter w = newBufferedWriter(p, c, o)) { for (CharSequence s : l) { w.write(s.toString()); w.newLine(); } } return p; }
  public static Path writeString(Path p, CharSequence s, OpenOption... o) throws IOException { return write(p, s.toString().getBytes(), o); }
  public static Path writeString(Path p, CharSequence s, Charset c, OpenOption... o) throws IOException { return write(p, s.toString().getBytes(c), o); }

  private static long[] stat(Path p, boolean follow) { long[] s = new long[8]; return Sys.stat(zero(p), s, follow) == 0 ? s : null; }
  private static boolean follow(LinkOption[] o) { return o.length == 0; }
  public static boolean exists(Path p, LinkOption... o) { return stat(p, follow(o)) != null; }
  public static boolean notExists(Path p, LinkOption... o) { return !exists(p, o); }
  public static boolean isDirectory(Path p, LinkOption... o) { long[] s = stat(p, follow(o)); return s != null && (s[0] & 0170000) == 0040000; }
  public static boolean isRegularFile(Path p, LinkOption... o) { long[] s = stat(p, follow(o)); return s != null && (s[0] & 0170000) == 0100000; }
  public static boolean isSymbolicLink(Path p) { long[] s = stat(p, false); return s != null && (s[0] & 0170000) == 0120000; }
  public static boolean isReadable(Path p) { return Sys.access(zero(p), 4) == 0; }
  public static boolean isWritable(Path p) { return Sys.access(zero(p), 2) == 0; }
  public static long size(Path p) throws IOException { long[] s = stat(p, true); if (s == null) throw new NoSuchFileException(p.toString()); return s[1]; }
  public static Path createFile(Path p, FileAttribute<?>... a) throws IOException { Sys.close(open(p, Sys.O_WRONLY | Sys.O_CREAT | Sys.O_EXCL)); return p; }
  public static Path createDirectory(Path p, FileAttribute<?>... a) throws IOException { int e = Sys.mkdir(zero(p), 0777); if (e < 0) throw error(e, p); return p; }
  public static Path createDirectories(Path p, FileAttribute<?>... a) throws IOException {
    if (isDirectory(p)) return p;
    Path up = p.toAbsolutePath().getParent();
    if (up != null && !exists(up)) createDirectories(up);
    int e = Sys.mkdir(zero(p), 0777);
    if (e < 0 && !isDirectory(p)) throw error(e, p);
    return p;
  }
  private static String unique() { synchronized (RANDOM) { return Long.toUnsignedString(RANDOM.nextLong()); } }
  public static Path createTempDirectory(String prefix, FileAttribute<?>... a) throws IOException { return createTempDirectory(Path.of(System.temp()), prefix); }
  public static Path createTempDirectory(Path dir, String prefix, FileAttribute<?>... a) throws IOException {
    while (true) { Path p = dir.resolve((prefix == null ? "" : prefix) + unique()); int e = Sys.mkdir(zero(p), 0700); if (e == 0) return p; if (e != -17) throw error(e, p); }
  }
  public static Path createTempFile(String prefix, String suffix, FileAttribute<?>... a) throws IOException { return createTempFile(Path.of(System.temp()), prefix, suffix); }
  public static Path createTempFile(Path dir, String prefix, String suffix, FileAttribute<?>... a) throws IOException {
    while (true) { Path p = dir.resolve((prefix == null ? "" : prefix) + unique() + (suffix == null ? ".tmp" : suffix)); int fd = Sys.open(zero(p), Sys.O_RDWR | Sys.O_CREAT | Sys.O_EXCL, 0600); if (fd >= 0) { Sys.close(fd); return p; } if (fd != -17) throw error(fd, p); }
  }
  public static void delete(Path p) throws IOException { int e = isDirectory(p, LinkOption.NOFOLLOW_LINKS) ? Sys.rmdir(zero(p)) : Sys.unlink(zero(p)); if (e < 0) throw error(e, p); }
  public static boolean deleteIfExists(Path p) throws IOException { try { delete(p); return true; } catch (NoSuchFileException e) { return false; } }
  private static boolean has(CopyOption[] o, CopyOption x) { return Arrays.asList(o).contains(x); }
  public static Path copy(Path a, Path b, CopyOption... o) throws IOException {
    if (stat(a, true) == null) throw new NoSuchFileException(a.toString());
    if (exists(b)) { if (!has(o, StandardCopyOption.REPLACE_EXISTING)) throw new FileAlreadyExistsException(b.toString()); delete(b); }
    if (isDirectory(a)) return createDirectory(b);
    try (InputStream in = newInputStream(a); OutputStream out = newOutputStream(b)) { in.transferTo(out); }
    return b;
  }
  public static long copy(InputStream in, Path b, CopyOption... o) throws IOException {
    if (has(o, StandardCopyOption.REPLACE_EXISTING)) deleteIfExists(b); else if (exists(b)) throw new FileAlreadyExistsException(b.toString());
    try (OutputStream out = newOutputStream(b)) { return in.transferTo(out); }
  }
  public static long copy(Path a, OutputStream out) throws IOException { try (InputStream in = newInputStream(a)) { return in.transferTo(out); } }
  public static Path move(Path a, Path b, CopyOption... o) throws IOException {
    if (stat(a, false) == null) throw new NoSuchFileException(a.toString());
    if (!has(o, StandardCopyOption.ATOMIC_MOVE) && exists(b) && !has(o, StandardCopyOption.REPLACE_EXISTING)) throw new FileAlreadyExistsException(b.toString());
    int e = Sys.rename(zero(a), zero(b));
    if (e == -18) { copy(a, b, StandardCopyOption.REPLACE_EXISTING); delete(a); return b; }
    if (e < 0) throw error(e, a);
    return b;
  }
  public static Stream<Path> list(Path p) throws IOException { String[] a = p.toFile().list(); if (a == null) throw exists(p) ? new NotDirectoryException(p.toString()) : new NoSuchFileException(p.toString()); return Arrays.stream(a).map(s -> p.resolve(s)); }
  private static void walk(Path p, List<Path> l) { l.add(p); String[] a = isDirectory(p, LinkOption.NOFOLLOW_LINKS) ? p.toFile().list() : null; if (a != null) for (String s : a) walk(p.resolve(s), l); }
  public static Stream<Path> walk(Path p, FileVisitOption... o) throws IOException { return walk(p); }
  private static Stream<Path> walk(Path p) throws IOException { if (!exists(p)) throw new NoSuchFileException(p.toString()); List<Path> l = new ArrayList<>(); walk(p, l); return l.stream(); }
  public static Stream<String> lines(Path p, Charset c) throws IOException { return readAllLines(p, c).stream(); }
}
