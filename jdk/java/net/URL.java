package java.net;

import java.io.*;

/** Files, files in jars, and HTTP. */
public final class URL implements Serializable {
  private String protocol, host, file, ref, authority, user;
  private int port = -1;
  public URL(String spec) throws MalformedURLException { this(null, spec); }

  /** What an address may begin with, and the port that each of them stands for; -1 without one, -2 for all others. */
  private static int usual(String p) { switch (p) { case "http": return 80; case "https": return 443; case "ftp": return 21; case "file": case "jar": case "mailto": case "jrt": case "jmod": return -1; default: return -2; } }
  /** How long the word in front of the first colon is, if it can be a protocol; -1 if there is none. */
  private static int protocol(String s) {
    for (int i = 0; i < s.length(); i++) { char c = s.charAt(i); if (c == ':') return i; if (!(i == 0 ? Character.isLetter(c) : Character.isLetterOrDigit(c) || c == '.' || c == '+' || c == '-')) return -1; }
    return -1;
  }

  /** An address as it stands there, or one that is relative to `context`. Nothing is taken out of a path that is not relative, not even `..`. */
  public URL(URL context, String spec) throws MalformedURLException {
    if (spec == null) throw new MalformedURLException("Cannot invoke \"String.length()\" because \"spec\" is null");
    int a = 0, z = spec.length(); while (z > 0 && spec.charAt(z - 1) <= ' ') z--; while (a < z && spec.charAt(a) <= ' ') a++;
    if (spec.regionMatches(true, a, "url:", 0, 4)) a += 4; String s = spec.substring(Math.min(a, z), z);
    int k = protocol(s); String p = k > 0 ? s.substring(0, k).toLowerCase(java.util.Locale.ROOT) : null; URL from = context;
    if (p != null) {
      s = s.substring(k + 1);
      // `file:a` is relative to the address of another file, too.
      if (from != null && !(p.equals(from.protocol) && from.file.startsWith("/"))) from = null;
    } else if (from == null) throw new MalformedURLException("no protocol: " + spec); else p = from.protocol;
    if (usual(p) == -2) throw new MalformedURLException("unknown protocol: " + p);
    protocol = p; host = ""; file = ""; if (from != null) { host = from.host; port = from.port; file = from.file; authority = from.authority; user = from.user; }
    k = s.indexOf('#'); if (k >= 0) { ref = p.equals("jar") ? spec.substring(spec.indexOf('#', a) + 1) : s.substring(k + 1); s = s.substring(0, k); }
    // Only a place in the same file.
    if (from != null && s.isEmpty() && (ref != null || !p.equals("jar"))) { if (ref == null) ref = from.ref; return; }
    if (p.equals("jar")) inJar(from != null, s); else if (!p.equals("mailto")) parts(from != null, s); else if (s.isBlank()) throw new MalformedURLException("No email address"); else { file = s; ref = null; }
  }
  private void inJar(boolean relative, String s) throws MalformedURLException {
    if (!relative) {
      if (s.regionMatches(true, 0, "jar:", 0, 4)) throw new MalformedURLException("Nested JAR URLs are not supported");
      int i = s.lastIndexOf("!/"); if (i < 0) throw new MalformedURLException("no !/ in spec");
      try { new URL(s.substring(0, i)); } catch (MalformedURLException e) { throw new MalformedURLException("invalid url: " + s + " (" + e + ")"); }
      file = s; return;
    }
    s = s.startsWith("/") ? file.substring(0, file.lastIndexOf("!/") + 1) + s : file.substring(0, file.lastIndexOf('/') + 1) + s;
    int i = s.lastIndexOf("!/") + 1; file = s.substring(0, i) + plain(s.substring(i), true);
  }
  /** `//AUTHORITY/PATH?QUERY`, each of them if it is there. */
  private void parts(boolean relative, String s) throws MalformedURLException {
    int q = s.indexOf('?'); String query = q < 0 ? "" : s.substring(q), path = getPath(); if (q >= 0) s = s.substring(0, q); boolean there = s.startsWith("//") && !s.startsWith("////");
    if (there) { int i = s.indexOf('/', 2); if (i < 0) i = s.length(); authority(s.substring(2, i)); s = s.substring(i); if (!authority.isEmpty()) path = ""; }
    if (s.startsWith("/")) path = s; else if (!s.isEmpty()) path = path.isEmpty() ? (authority != null ? "/" : "") + s : plain(path.substring(0, path.lastIndexOf('/') + 1) + s, false);
    else if (q >= 0 && relative && !there) path = path.substring(0, Math.max(path.lastIndexOf('/'), 0)) + "/";
    file = path + query;
  }
  private void authority(String s) throws MalformedURLException {
    authority = s; user = null; int at = s.indexOf('@'); String h = s;
    if (at >= 0) { if (at != s.lastIndexOf('@')) { host = ""; return; } user = s.substring(0, at); h = s.substring(at + 1); }
    port = -1; int c;
    if (h.startsWith("[")) { int e = h.indexOf(']'); if (e <= 2) throw new MalformedURLException("Invalid authority field: " + s); c = e + 1 < h.length() ? e + 1 : -1; if (c >= 0 && h.charAt(c) != ':') throw new MalformedURLException("Invalid authority field: " + s); }
    else c = h.indexOf(':');
    if (c >= 0) { String n = h.substring(c + 1); h = h.substring(0, c); if (!n.isEmpty()) port = port(n); if (port < -1) throw new MalformedURLException("Invalid port number :" + port); }
    if (h.startsWith("[")) { try { if (h.indexOf(':') < 0) throw new URISyntaxException(h, ""); new URI("x://" + h); } catch (URISyntaxException e) { throw new MalformedURLException("Invalid host: " + h); } } else fine(h, " \"<>[\\]^`{|}", "host"); if (user != null) fine(user, "[]\\", "user-info");
    host = h;
  }
  /** Nobody may have control characters there, nor these. */
  private static void fine(String s, String not, String where) throws MalformedURLException {
    for (int i = 0; i < s.length(); i++) { char c = s.charAt(i); String w = c == '\n' ? "LF" : c == '\r' ? "CR" : c < 32 || c == 127 ? "control char (code=" + (int) c + ")" : not.indexOf(c) >= 0 ? "'" + c + "'" : null; if (w != null) throw new MalformedURLException("Illegal character found in " + where + ": " + w); }
  }
  /** A number, or an error that says where it ends. */
  private static int port(String s) throws MalformedURLException {
    int i = s.charAt(0) == '-' || s.charAt(0) == '+' ? 1 : 0, from = i; long n = 0;
    for (; i < s.length(); i++) { int d = Character.digit(s.charAt(i), 10); if (d < 0 || (n = n * 10 + d) > Integer.MAX_VALUE) break; }
    if (i < s.length() || i == from) throw new MalformedURLException("Error at index " + i + " in: \"" + s + "\""); return (int) (s.charAt(0) == '-' ? -n : n);
  }
  /** Takes `.` and `..` out of a path. In a jar nothing is above the first folder, so a `..` there falls away. Elsewhere it stays, and the single points go first, but for one in front. */
  private static String plain(String s, boolean jar) {
    if (!jar) s = points(s);
    for (int i = 0; (i = s.indexOf("/../", i)) >= 0; ) { int k = i > 0 ? s.lastIndexOf('/', i - 1) : -1; if (k < 0 && jar) { s = s.substring(i + 3); i = 0; } else if (k < 0 || !jar && k == 0 && s.startsWith("/../")) i += 3; else { s = s.substring(0, k) + s.substring(i + 3); i = 0; } }
    if (jar) s = points(s);
    while (s.endsWith("/..")) { int i = s.indexOf("/.."), k = i > 0 ? s.lastIndexOf('/', i - 1) : -1; if (k < 0) { if (jar) s = s.substring(0, i); break; } s = s.substring(0, k + 1); }
    if (!jar && s.startsWith("./") && s.length() > 2) s = s.substring(2);
    return s.endsWith("/.") ? s.substring(0, s.length() - 1) : s;
  }
  private static String points(String s) { for (int i; (i = s.indexOf("/./")) >= 0; ) s = s.substring(0, i) + s.substring(i + 2); return s; }
  public String getProtocol() { return protocol; }
  public String getHost() { return host; }
  public String getAuthority() { return authority; }
  public String getUserInfo() { return user; }
  public int getPort() { return port; }
  public int getDefaultPort() { return usual(protocol); }
  public String getFile() { return file; }
  private int query() { return protocol.equals("jar") || protocol.equals("mailto") ? file.lastIndexOf('?') : file.indexOf('?'); }
  public String getPath() { int i = query(); return i < 0 ? file : file.substring(0, i); }
  public String getQuery() { int i = query(); return i < 0 ? null : file.substring(i + 1); }
  public String getRef() { return ref; }
  public String toString() { return protocol + ":" + (authority == null || authority.isEmpty() ? "" : "//" + authority) + file + (ref == null ? "" : "#" + ref); }
  public URI toURI() throws URISyntaxException { return new URI(toString()); }
  public String toExternalForm() { return toString(); }
  public boolean equals(Object obj) { return obj instanceof URL && toString().equals(obj.toString()); }
  public int hashCode() { return toString().hashCode(); }
  public InputStream openStream() throws IOException {
    if (protocol.equals("file")) return new FileInputStream(URI.opened(getPath()));
    if (protocol.equals("jar")) return Resources.openInJar(file);
    throw new UnknownServiceException("protocol doesn't support input: " + protocol);
  }
  public URLConnection openConnection() throws IOException { return protocol.startsWith("http") ? new HttpURLConnection(this) : new URLConnection(this); }

  private void writeObject(java.io.ObjectOutputStream s) throws java.io.IOException { java.io.ObjectOutputStream.PutField f = s.putFields(); f.put("hashCode", -1); f.put("port", port); f.put("authority", (Object) authority); f.put("file", (Object) file); f.put("host", (Object) host); f.put("protocol", (Object) protocol); f.put("ref", (Object) ref); s.writeFields(); }
  private void readObject(java.io.ObjectInputStream s) throws java.io.IOException, ClassNotFoundException { java.io.ObjectInputStream.GetField f = s.readFields(); protocol = (String) f.get("protocol", (Object) null); host = (String) f.get("host", (Object) ""); file = (String) f.get("file", (Object) ""); ref = (String) f.get("ref", (Object) null); port = f.get("port", -1); authority = (String) f.get("authority", (Object) null); int at = authority == null ? -1 : authority.indexOf('@'); user = at < 0 ? null : authority.substring(0, at); }
}
