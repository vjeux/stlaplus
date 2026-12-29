package org.apache.commons.configuration2;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.apache.commons.configuration2.ex.ConfigurationException;

/** A properties file: `name = value` on each line, `#` and `!` for comments, a backslash at the end goes on with the next line, and `include = file` reads another one. */
public final class PropertiesConfiguration extends AbstractConfiguration {
  private static final Pattern LINE = Pattern.compile("(([\\S&&[^\\\\=:]]|\\\\.)*+)(\\s*(\\s+|[=:])\\s*)?(.*)");
  private final Deque<String> open = new ArrayDeque<>();

  public void load(File f) throws ConfigurationException {
    File g = f.getAbsoluteFile();
    if (!g.isFile()) throw new ConfigurationException("Could not locate: FileLocator [basePath=" + g.getParent() + ", encoding=ISO-8859-1, fileName=" + g.getName() + ", fileSystem=null, locationStrategy=null, sourceURL=null, urlConnectionOptions=null]");
    read(g);
  }
  private static String url(File f) { return "file:" + f.getPath(); }

  private void read(File f) throws ConfigurationException {
    try (BufferedReader in = new BufferedReader(new InputStreamReader(new FileInputStream(f), StandardCharsets.ISO_8859_1))) {
      for (String l; (l = line(in)) != null; ) {
        Matcher m = LINE.matcher(l); String name = "", value = ""; if (m.matches()) { name = names(m.group(1).trim()); value = values(m.group(5).trim()); }
        if (name.equalsIgnoreCase("include")) include(f, interpolate(value), false); else if (name.equalsIgnoreCase("includeoptional")) include(f, interpolate(value), true); else add(name, value);
      }
    } catch (IOException e) { throw new ConfigurationException("Unable to load the configuration from the URL " + url(f), e); }
  }
  /** The next line that says something, with those that belong to it. */
  private static String line(BufferedReader in) throws IOException {
    StringBuilder r = new StringBuilder();
    for (String l; (l = in.readLine()) != null; ) {
      l = l.trim(); if (l.isEmpty() || l.charAt(0) == '#' || l.charAt(0) == '!') continue;
      int n = 0; while (n < l.length() && l.charAt(l.length() - 1 - n) == '\\') n++;
      if (n % 2 == 0) return r.append(l).toString();
      r.append(l, 0, l.length() - 1);
    }
    return null;
  }
  /**
   * A file is looked for in the current directory, in the user's home, and then as an address beside the file that wants it. There, no name at all is that file itself, and what stands behind a `#` isn't a part of the name.
   * Apache's class also looks into the jar that it comes from; nobody means that, and there is none here.
   * Apache's class adds a file at one end of the list of open ones and takes it away from the other, so a file can be read twice before it says that there is a cycle; the first file isn't in the list at all.
   */
  private void include(File from, String name, boolean optional) throws ConfigurationException {
    File g = null; String rest = "";
    if (!name.isEmpty()) for (File f : new File[] {new File(name), new File(System.getProperty("user.home"), name)}) if (g == null && f.isFile()) g = f.getAbsoluteFile();
    if (g == null) {
      String a = name.trim(); int i = a.indexOf('#'); String n = i < 0 ? a : a.substring(0, i).replaceAll("[\t\n\r]", ""); if (i >= 0) rest = a.substring(i);
      g = n.isEmpty() ? from : new File(n).isAbsolute() ? new File(n) : new File(from.getParentFile(), n);
      if (!g.exists()) { if (optional) return; throw new ConfigurationException("Cannot resolve include file " + name); }
      if (g.isDirectory()) throw new ConfigurationException("Cannot load a configuration from a directory");
    }
    String u = url(g) + rest; if (open.contains(u)) throw new ConfigurationException("Cycle detected loading " + u + ", seen stack: " + open);
    open.add(u); try { read(g); } finally { open.pop(); }
  }

  /** In a name, a backslash and a letter that means nothing are only the letter. */
  private static String names(String s) {
    StringBuilder r = new StringBuilder();
    for (int i = 0; i < s.length(); i++) {
      char c = s.charAt(i); if (c != '\\' || i + 1 == s.length()) { if (c != '\\') r.append(c); continue; }
      c = s.charAt(++i); int k = "bnrtf".indexOf(c);
      if (k >= 0) r.append("\b\n\r\t\f".charAt(k));
      else if (c == 'u') { while (i + 1 < s.length() && s.charAt(i + 1) == 'u') i++; if (i + 1 < s.length() && s.charAt(i + 1) == '+') i++; if (i + 4 >= s.length()) throw new IllegalArgumentException("Less than 4 hex digits in unicode value: '" + s.substring(s.lastIndexOf('\\', i)) + "' due to end of CharSequence"); r.append((char) Integer.parseInt(s.substring(i + 1, i + 5), 16)); i += 4; }
      else if (c >= '0' && c <= '7') { int e = i + 1; while (e < s.length() && e < i + (c <= '3' ? 3 : 2) && s.charAt(e) >= '0' && s.charAt(e) <= '7') e++; r.append((char) Integer.parseInt(s.substring(i, e), 8)); i = e - 1; }
      else r.append(c);
    }
    return r.toString();
  }
  /** In a value, they stay. */
  private static String values(String s) {
    StringBuilder r = new StringBuilder();
    for (int i = 0; i < s.length(); i++) {
      char c = s.charAt(i); if (c != '\\') { r.append(c); continue; }
      if (++i == s.length()) { r.append('\\'); break; }
      c = s.charAt(i); int k = "rftnb".indexOf(c);
      if (k >= 0) r.append("\r\f\t\n\b".charAt(k));
      else if (c == 'u') { if (i + 4 >= s.length()) break; try { r.append((char) Integer.parseInt(s.substring(i + 1, i + 5), 16)); } catch (NumberFormatException e) { throw new IllegalStateException("Unable to parse unicode value: " + s.substring(i + 1, i + 5), e); } i += 4; }
      else { if (!escaped(c)) r.append('\\'); r.append(c); }
    }
    return r.toString();
  }
  private static boolean escaped(char c) { return c == ':' || c == '#' || c == '=' || c == '!' || c == '\\' || c == '\'' || c == '"'; }
}
