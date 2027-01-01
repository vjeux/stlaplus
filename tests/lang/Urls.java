import java.net.*;
import java.util.*;

/** Addresses from texts, alone and relative to another one: `java Urls SEED COUNT` prints what each has for its parts, or what is wrong with it. The texts are put together at random from what means something in an address. */
public class Urls {
  interface Ask { Object get() throws Exception; }
  static final String[] PARTS = {"file:", "jar:", "http:", "https:", "ftp:", "mailto:", "nobody:", "FILE:", "url:", "jar:file:", "//", "/", "/", "/", "h", "h2.org", "u@", "u:p@", ":80", ":3", ":", ":x", "a", "b", "c.txt", "..", "../", "/..", "/../", ".", "./", "/.", "/./", "?", "?q=1", "#", "#r", "!/", "!", "x.jar!/", "%20", "%", " ", "[::1]", "[", "]", "@", "&", "=", ";", "\u00e4", "...", ".a", "\\", "+", "-", "1"};
  static final String[] BASES = {"file:/d/e/", "file:/d/e", "file:/", "file:", "file:d/e", "file:./d/e", "file:../d/e", "file://h/d/e", "jar:file:/x.jar!/p/q", "jar:file:/x.jar!/", "jar:file:/x.jar!/p/q/", "http://h:3/a/b?c#d", "http://u:p@h/a/b/", "http://h", "https://h/a/../b", "ftp://h/a/b", "file:/d/e?q#r"};
  static String of(Ask a) { try { URL u = (URL) a.get(); return u + " [" + u.getProtocol() + "|" + u.getHost() + "|" + u.getPort() + "|" + u.getFile() + "|" + u.getPath() + "|" + u.getQuery() + "|" + u.getRef() + "|" + u.getAuthority() + "|" + u.getUserInfo() + "|" + u.getDefaultPort() + "]"; } catch (MalformedURLException e) { return e.getMessage(); } catch (Exception e) { return e.toString(); } }
  public static void main(String[] a) {
    Random r = new Random(Long.parseLong(a[0])); int n = Integer.parseInt(a[1]);
    for (int i = 0; i < n; i++) {
      StringBuilder b = new StringBuilder(); if (r.nextInt(2) == 0) b.append(PARTS[r.nextInt(10)]); for (int k = r.nextInt(7); k > 0; k--) b.append(PARTS[r.nextInt(PARTS.length)]); String s = b.toString();
      System.out.println("<" + s + "> " + of(() -> new URL(s)));
      String c = BASES[r.nextInt(BASES.length)]; System.out.println("<" + c + "> <" + s + "> " + of(() -> new URL(new URL(c), s)));
    }
  }
}
