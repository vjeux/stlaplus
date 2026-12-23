package java.net;

public final class URI implements Comparable<URI>, java.io.Serializable {
  private String text, scheme, rest;
  public URI(String s) throws URISyntaxException { set(s); }
  private void set(String s) throws URISyntaxException {
    if (s.indexOf(' ') >= 0) throw new URISyntaxException(s, "Illegal character in path at index " + s.indexOf(' '));
    text = s;
    int i = s.indexOf(':'), k = s.indexOf('/');
    boolean has = i > 0 && (k < 0 || i < k);
    scheme = has ? s.substring(0, i) : null;
    rest = has ? s.substring(i + 1) : s;
  }
  public URI(String scheme, String host, String path, String fragment) throws URISyntaxException { this(scheme, host, path, null, fragment); }
  public URI(String scheme, String authority, String path, String query, String fragment) throws URISyntaxException {
    this((scheme == null ? "" : scheme + ":") + (authority == null ? "" : "//" + authority) + (path == null ? "" : quote(path)) + (query == null ? "" : "?" + quote(query)) + (fragment == null ? "" : "#" + quote(fragment)));
  }
  private static String quote(String s) {
    StringBuilder b = new StringBuilder();
    for (byte c : s.getBytes()) if (c <= ' ' || "\"%<>[]^`{|}#?\\".indexOf(c) >= 0) b.append(String.format("%%%02X", c & 0xff)); else b.append((char) c);
    return b.toString();
  }
  public static URI create(String s) { try { return new URI(s); } catch (URISyntaxException e) { throw new IllegalArgumentException(e.getMessage(), e); } }
  static String plain(String s) {
    if (s.indexOf('%') < 0) return s;
    byte[] b = new byte[s.length() * 3];
    int n = 0;
    for (int i = 0; i < s.length(); i++) {
      if (s.charAt(i) == '%' && i + 2 < s.length()) { b[n++] = (byte) Integer.parseInt(s.substring(i + 1, i + 3), 16); i += 2; }
      else for (byte x : s.substring(i, i + 1).getBytes()) b[n++] = x;
    }
    return new String(b, 0, n);
  }
  public String getScheme() { return scheme; }
  public boolean isAbsolute() { return scheme != null; }
  public String getRawPath() { String s = rest; if (s.startsWith("//")) { int i = s.indexOf('/', 2); s = i < 0 ? "" : s.substring(i); } int i = s.indexOf('?'); if (i < 0) i = s.indexOf('#'); return i < 0 ? s : s.substring(0, i); }
  public String getPath() { return scheme != null && !rest.startsWith("/") ? null : plain(getRawPath()); }
  public String getHost() { if (!rest.startsWith("//")) return null; int i = rest.indexOf('/', 2); String h = i < 0 ? rest.substring(2) : rest.substring(2, i); i = h.lastIndexOf(':'); h = i < 0 ? h : h.substring(0, i); return h.isEmpty() ? null : h; }
  public int getPort() { if (!rest.startsWith("//")) return -1; int i = rest.indexOf('/', 2); String h = i < 0 ? rest.substring(2) : rest.substring(2, i); i = h.lastIndexOf(':'); return i < 0 ? -1 : Integer.parseInt(h.substring(i + 1)); }
  public URL toURL() throws MalformedURLException { if (scheme == null) throw new IllegalArgumentException("URI is not absolute"); return new URL(text); }
  public String toASCIIString() { return text; }
  public String toString() { return text; }
  public boolean equals(Object o) { return o instanceof URI && text.equals(((URI) o).text); }
  public int hashCode() { return text.hashCode(); }
  public int compareTo(URI o) { return text.compareTo(o.text); }
  public String getFragment() { int i = rest.indexOf('#'); return i < 0 ? null : plain(rest.substring(i + 1)); }
  public String getQuery() { int i = rest.indexOf('?'), j = rest.indexOf('#'); return i < 0 || j >= 0 && j < i ? null : plain(rest.substring(i + 1, j < 0 ? rest.length() : j)); }
  private void writeObject(java.io.ObjectOutputStream o) throws java.io.IOException { java.io.ObjectOutputStream.PutField f = o.putFields(); f.put("string", (Object) text); o.writeFields(); }
  private void readObject(java.io.ObjectInputStream i) throws java.io.IOException, ClassNotFoundException { String s = (String) i.readFields().get("string", (Object) null); try { set(s); } catch (URISyntaxException e) { throw new java.io.InvalidObjectException("Invalid URI"); } }
}
