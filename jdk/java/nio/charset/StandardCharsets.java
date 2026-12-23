package java.nio.charset;

public final class StandardCharsets {
  public static final Charset UTF_8 = new Charset("UTF-8", 0), ISO_8859_1 = new Charset("ISO-8859-1", 1), US_ASCII = new Charset("US-ASCII", 2);
  public static final Charset UTF_16BE = new Charset("UTF-16BE", 3), UTF_16LE = new Charset("UTF-16LE", 4), UTF_16 = new Charset("UTF-16", 5);
}
