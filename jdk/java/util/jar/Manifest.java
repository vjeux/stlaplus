package java.util.jar;

import java.io.*;
import java.util.*;

/** Reads the manifest of a jar as strictly as Java does. */
public class Manifest {
  private final Attributes main = new Attributes();
  private final Map<String, Attributes> entries = new HashMap<>();
  private byte[] b;
  private int at;

  public Manifest() {}
  public Manifest(InputStream is) throws IOException {
    b = is.readAllBytes();
    section(main);
    for (String l; (l = line()) != null; ) {
      if (l.isEmpty()) continue;
      if (!l.regionMatches(true, 0, "Name: ", 0, 6)) throw new IOException("invalid manifest format");
      l = l.substring(6);
      while (at < b.length && b[at] == ' ') { String s = line(); if (s == null) return; l += s.substring(1); }
      section(entries.computeIfAbsent(text(l), k -> new Attributes()));
    }
    b = null;
  }
  public Attributes getMainAttributes() { return main; }
  public Map<String, Attributes> getEntries() { return entries; }
  public Attributes getAttributes(String name) { return entries.get(name); }

  /** The next line, each character a byte. Null at the end; a last line that nothing ends does not count. */
  private String line() throws IOException {
    int e = at;
    while (e < b.length && b[e] != '\n' && b[e] != '\r') e++;
    if (e - at > 511) throw new IOException("line too long");
    if (e == b.length) { at = e; return null; }
    String s = new String(b, at, e - at, java.nio.charset.StandardCharsets.ISO_8859_1);
    at = b[e] == '\r' && e + 1 < b.length && b[e + 1] == '\n' ? e + 2 : e + 1;
    return s;
  }
  private static String text(String l) { boolean plain = true; for (int i = 0; i < l.length() && plain; i++) plain = l.charAt(i) < 128; if (plain) return l; return new String(l.getBytes(java.nio.charset.StandardCharsets.ISO_8859_1), java.nio.charset.StandardCharsets.UTF_8); }
  /** Lines `name: value` up to an empty one. A line that begins with a blank goes on with the one before. */
  private void section(Attributes a) throws IOException {
    for (String l; (l = line()) != null && !l.isEmpty(); ) {
      if (l.charAt(0) == ' ') throw new IOException("misplaced continuation line");
      while (at < b.length && b[at] == ' ') { String s = line(); if (s == null) return; l += s.substring(1); }
      int i = l.indexOf(':');
      if (i < 0 || i + 1 >= l.length() || l.charAt(i + 1) != ' ') throw new IOException("invalid header field");
      a.read(l.substring(0, i), text(l.substring(i + 2)));
    }
  }
}
