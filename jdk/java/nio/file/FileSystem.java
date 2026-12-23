package java.nio.file;

import java.util.regex.Pattern;

public class FileSystem {
  public String getSeparator() { return "/"; }
  public Path getPath(String a, String... more) { return Path.of(a, more); }
  /** `glob:` with `*`, `**`, `?`, `[...]` and `{a,b}`, or `regex:`. */
  public PathMatcher getPathMatcher(String s) {
    int k = s.indexOf(':');
    if (k <= 0) throw new IllegalArgumentException();
    String kind = s.substring(0, k), g = s.substring(k + 1);
    if (!kind.equalsIgnoreCase("glob") && !kind.equalsIgnoreCase("regex")) throw new UnsupportedOperationException("Syntax '" + kind + "' not recognized");
    Pattern p = Pattern.compile(kind.equalsIgnoreCase("glob") ? regex(g) : g);
    return x -> p.matcher(x.toString()).matches();
  }
  private static String regex(String g) {
    StringBuilder b = new StringBuilder();
    boolean group = false;
    for (int i = 0; i < g.length(); i++) {
      char c = g.charAt(i);
      if (c == '*') { if (i + 1 < g.length() && g.charAt(i + 1) == '*') { b.append(".*"); i++; } else b.append("[^/]*"); }
      else if (c == '?') b.append("[^/]");
      else if (c == '{') { b.append("(?:(?:"); group = true; }
      else if (c == '}') { b.append("))"); group = false; }
      else if (c == ',' && group) b.append(")|(?:");
      else if (c == '[') { int e = g.indexOf(']', i + 1); String in = g.substring(i + 1, e); b.append("[[^/]&&[").append(in.startsWith("!") ? "^" + in.substring(1) : in).append("]]"); i = e; }
      else { if (c == '\\') c = g.charAt(++i); if (".^$+{[]|()\\*?".indexOf(c) >= 0) b.append('\\'); b.append(c); }
    }
    return b.toString();
  }
}
