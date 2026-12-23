package java.nio.file;

public final class Paths {
  public static Path get(String a, String... more) { return Path.of(a, more); }
  public static Path get(java.net.URI u) { return Path.of(u); }
}
