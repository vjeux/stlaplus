package java.io;

import java.net.URI;
import java.net.URISyntaxException;
import java.nio.file.InvalidPathException;

/**
 * Names of files on Windows: drives, shares of other machines, and both kinds of slashes. These are only texts, nothing here looks at a disk. `File` takes every text for a name, and `Path` refuses many of them. Both keep the letters as they were
 * written, and compare without regard to their case.
 */
public final class Drives {
  private Drives() {}
  private static boolean slash(char c) { return c == '\\' || c == '/'; }
  /** Whether a drive stands at this place: a letter and a colon. */
  private static boolean drive(String s, int i) { if (i + 1 >= s.length() || s.charAt(i + 1) != ':') return false; char c = s.charAt(i); return c >= 'a' && c <= 'z' || c >= 'A' && c <= 'Z'; }

  // ---------------------------------------------------------------- File

  /** One slash for several, none at the end, and none in front of a drive. Two at the start stand for another machine. */
  public static String clean(String s) {
    int n = s.length(), i = 0;
    while (i < n && slash(s.charAt(i))) i++;
    StringBuilder b = new StringBuilder(n);
    if (!drive(s, i)) for (int k = Math.min(i, 2); k > 0; k--) b.append('\\');
    int own = b.length();
    if (own == 0 && i < n && drive(s, i)) { b.append(s, i, i + 2); i += 2; own = i < n && slash(s.charAt(i)) ? 3 : 2; }
    for (; i < n; i++) { char c = s.charAt(i); if (!slash(c)) b.append(c); else if (b.length() < own || b.charAt(b.length() - 1) != '\\') b.append('\\'); }
    // Whatever stands in front of a colon in the second place, the slash behind it stays, as if it were a drive.
    if (b.length() > own && b.charAt(b.length() - 1) == '\\' && !(b.length() == 3 && b.charAt(1) == ':')) b.setLength(b.length() - 1);
    return b.toString();
  }
  /** How many characters at the start of a cleaned text are no name: `\\` of another machine, `C:\`, `C:` or `\`. */
  public static int prefix(String p) { return p.startsWith("\\\\") ? 2 : p.startsWith("\\") ? 1 : !drive(p, 0) ? 0 : p.length() > 2 && p.charAt(2) == '\\' ? 3 : 2; }
  /** Whether a cleaned text says which drive or machine it means, and the way from its top. */
  public static boolean absolute(String p) { int k = prefix(p); return k == 3 || k == 2 && p.charAt(0) == '\\'; }
  public static String name(String p) { return p.substring(Math.max(prefix(p), p.lastIndexOf('\\') + 1)); }
  public static String parent(String p) { int k = prefix(p), i = p.lastIndexOf('\\'); return i >= k ? p.substring(0, i) : k > 0 && p.length() > k ? p.substring(0, k) : null; }
  /** A name below a folder, both cleaned. */
  public static String join(String a, String b) {
    int k = b.startsWith("\\\\") ? 2 : b.startsWith("\\") ? 1 : 0;
    if (k == b.length()) return k == 1 && a.endsWith(":") ? a + b : a;
    // `C:` means the folder where one is on that drive.
    if (a.length() == 2 && drive(a, 0)) return a + b.substring(k == 1 ? 0 : k);
    return a.endsWith("\\") ? a + b.substring(k) : a + "\\" + b.substring(k);
  }

  // ---------------------------------------------------------------- Path

  /** The text of a path: its root, and the names with one slash between them. */
  public static String path(String s) {
    String in = s;
    if (s.startsWith("\\\\?\\")) {
      s = s.startsWith("UNC\\", 4) ? "\\" + s.substring(7) : s.substring(4);
      in = s;
      if (!(drive(s, 0) && s.length() > 2 && s.charAt(2) == '\\') && !s.startsWith("\\\\")) throw new InvalidPathException(in, "Long path prefix can only be used with an absolute path");
    }
    StringBuilder b = new StringBuilder(s.length());
    int i = 0, n = s.length();
    if (n >= 2 && slash(s.charAt(0)) && slash(s.charAt(1))) {
      b.append("\\\\");
      for (String what : new String[] {"hostname", "sharename"}) {
        while (i < n && slash(s.charAt(i))) i++;
        int from = i;
        for (; i < n && !slash(s.charAt(i)); i++) if (bad(s.charAt(i))) throw new InvalidPathException(in, "Illegal character [" + s.charAt(i) + "] in path", i);
        if (i == from) throw new InvalidPathException(in, "UNC path is missing " + what);
        b.append(s, from, i).append('\\');
      }
    } else if (drive(s, 0)) { b.append(s, 0, 2); i = 2; if (n > 2 && slash(s.charAt(2))) { b.append('\\'); i = 3; } } else if (n > 0 && slash(s.charAt(0))) { b.append('\\'); i = 1; }
    int own = b.length();
    for (char before = 0; ; i++) {
      boolean end = i >= n, gap = end || slash(s.charAt(i));
      if (gap && before == ' ') throw new InvalidPathException(in, "Trailing char < >", i - 1);
      if (end) break;
      if (gap) { before = 0; continue; }
      char c = s.charAt(i);
      if (bad(c)) throw new InvalidPathException(in, "Illegal char <" + c + ">", i);
      if (before == 0 && b.length() > own) b.append('\\');
      b.append(c);
      before = c;
    }
    return b.toString();
  }
  private static boolean bad(char c) { return c < ' ' || "<>:\"|?*".indexOf(c) >= 0; }
  /** How many characters the root of such a text has: `\\machine\share\`, `C:\`, `C:` or `\`. */
  public static int root(String p) { return p.startsWith("\\\\") ? p.indexOf('\\', p.indexOf('\\', 2) + 1) + 1 : prefix(p); }
  /** What kind of root that is: 0 none, 1 `\`, 2 `C:`, 3 `C:\`, 4 another machine. */
  public static int kind(String p) { return p.startsWith("\\\\") ? 4 : prefix(p); }
  /** `b` as seen from `a`. */
  public static String resolve(String a, String b) {
    int i = kind(a), k = kind(b);
    if (k >= 3 || a.isEmpty()) return b;
    if (b.isEmpty()) return a;
    // From the top of the same drive or share.
    if (k == 1) return i < 2 ? b : i == 2 ? a.substring(0, 2) + b : a.substring(0, root(a)) + b.substring(1);
    if (k == 2) { if (i != 3 || Character.toUpperCase(a.charAt(0)) != Character.toUpperCase(b.charAt(0))) return b; b = b.substring(2); }
    return a.endsWith("\\") || i == 2 && a.length() == 2 ? a + b : a + "\\" + b;
  }
  public static int compare(String a, String b) {
    int n = Math.min(a.length(), b.length());
    for (int i = 0; i < n; i++) { char c = a.charAt(i), d = b.charAt(i); if (c != d) { c = Character.toUpperCase(c); d = Character.toUpperCase(d); if (c != d) return c - d; } }
    return a.length() - b.length();
  }
  /** The path of a URI. */
  public static String of(URI u) {
    String p = u.getPath(), h = u.getHost();
    if (u.getRawAuthority() != null) {
      if (h == null) throw new IllegalArgumentException("URI authority component has undefined host");
      if (u.getUserInfo() != null) throw new IllegalArgumentException("URI authority component has user-info");
      if (u.getPort() >= 0) throw new IllegalArgumentException("URI authority component has port number");
      return "\\\\" + h + p;
    }
    if (p.isEmpty()) throw new IllegalArgumentException("URI path component is empty");
    return p.charAt(0) == '/' && drive(p, 1) ? p.substring(1) : p;
  }
  /** A cleaned path as the path of a URI. */
  static String forUri(String p) { p = p.replace('\\', '/'); return p.startsWith("//") ? "//" + p : p.startsWith("/") ? p : "/" + p; }
  public static URI uri(String p, boolean folder) {
    if (folder && !p.endsWith("\\")) p += "\\";
    try {
      if (!p.startsWith("\\\\")) return URI.create("file://" + new URI(null, null, forUri(p), null).toString());
      int k = p.indexOf('\\', 2);
      try { URI u = new URI("file", p.substring(2, k), forUri(p.substring(k)), null); if (u.getHost() != null) return u; } catch (URISyntaxException e) { }
      return URI.create("file:////" + new URI(null, null, forUri(p.substring(1)), null).toString().substring(1));
    } catch (URISyntaxException e) { throw new InternalError(e); }
  }

  // ---------------------------------------------------------------- what only the system knows

  private static String ask(int what, String p) throws IOException {
    byte[] b = new byte[100000];
    int n = Sys.named(what, Host.zero(Host.bytes(p)), b);
    if (n < 0) throw new IOException(Sys.error(n));
    return Host.text(b, 0, n);
  }
  /** Names that Windows keeps for devices, in every folder. */
  static boolean device(String n) { return n.matches("(?i)CON|PRN|AUX|NUL|(COM|LPT)[1-9]"); }
  /** The folder where one is on the drive at the start of a path, with a slash at the end only if it is the top. Each drive has one of its own. */
  private static String folder(String p) { try { return clean(ask(0, p.substring(0, 2) + ".")); } catch (IOException e) { return p.substring(0, 2); } }
  /** For `File`: the whole path for one that begins at the folder where one is, on this drive or another one. */
  static String whole(String p) {
    int k = prefix(p);
    String d = System.dir();
    if (k == 0) return d.isEmpty() ? p : join(clean(d), p);
    if (k == 1) return (drive(d, 0) ? d.substring(0, 2) : "") + p;
    String rest = p.length() == 2 ? "" : "\\" + p.substring(2);
    if (d.startsWith(p.substring(0, 2))) return clean(d) + rest;
    // At the top of a drive, Java has two slashes there.
    return (Sys.stat(Host.zero(Host.bytes(p.substring(0, 2) + "\\")), new long[8], true) == 0 ? folder(p) : p.substring(0, 2)) + rest;
  }
  /** The same for `Path`. */
  public static String absolute(String p, String here) {
    int k = kind(p);
    if (p.isEmpty() || k == 0 || k == 1 || p.substring(0, 2).equalsIgnoreCase(here.substring(0, Math.min(2, here.length())))) return resolve(here, k == 2 ? p.substring(2) : p);
    return p.length() == 2 ? folder(p) : resolve(folder(p), p.substring(2));
  }
  static String canonical(String p) throws IOException { return ask(1, p); }
  public static String real(String p, boolean link) throws IOException { return ask(link ? 1 : 2, p); }
  public static boolean hidden(byte[] p) { long[] s = new long[8]; return Sys.stat(p, s, true) == 0 && (s[7] & 2) != 0; }
  public static int hash(String p) { int h = 0; for (int i = 0; i < p.length(); i++) h = 31 * h + Character.toUpperCase(p.charAt(i)); return h; }
}
