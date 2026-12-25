package java.nio.file;

public final class Paths {
  public static Path get(String first, String... more) { return Path.of(first, more); }
  public static Path get(java.net.URI uri) { return Path.of(uri); }
}
