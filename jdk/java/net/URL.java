package java.net;

import java.io.*;

/** Files, files in jars, and HTTP. */
public final class URL implements Serializable {
  private String protocol, host, file, ref;
  private int port;
  public URL(String spec) throws MalformedURLException {
    if (spec == null) throw new MalformedURLException("Cannot invoke \"String.length()\" because \"spec\" is null");
    int i = spec.indexOf(':');
    if (i <= 0) throw new MalformedURLException("no protocol: " + spec);
    protocol = spec.substring(0, i).toLowerCase(java.util.Locale.ROOT);
    if ("file jar http https ftp".indexOf(protocol) < 0) throw new MalformedURLException("unknown protocol: " + protocol);
    String r = spec.substring(i + 1), h = "";
    int p = -1, k = r.indexOf('#');
    ref = k < 0 ? null : r.substring(k + 1);
    if (k >= 0) r = r.substring(0, k);
    if (r.startsWith("//")) {
      int e = r.indexOf('/', 2);
      h = e < 0 ? r.substring(2) : r.substring(2, e);
      r = e < 0 ? "" : r.substring(e);
      int c = h.lastIndexOf(':');
      if (c >= 0) { p = Integer.parseInt(h.substring(c + 1)); h = h.substring(0, c); }
    }
    host = h; port = p; file = r;
  }
  public URL(URL context, String spec) throws MalformedURLException { this(spec.indexOf(':') > 0 ? spec : context.protocol + ":" + (spec.startsWith("/") ? spec : plain(context.file.substring(0, context.file.lastIndexOf('/') + 1) + spec))); }
  /** Takes `.` and `..` out of a path. */
  private static String plain(String s) {
    for (int i; (i = s.indexOf("/./")) >= 0; ) s = s.substring(0, i) + s.substring(i + 2);
    for (int i = 0; (i = s.indexOf("/../", i)) >= 0; ) { int k = i > 0 ? s.lastIndexOf('/', i - 1) : -1; if (k < 0 || s.startsWith("/..", k)) { i += 3; continue; } s = s.substring(0, k) + s.substring(i + 3); i = 0; }
    return s.endsWith("/.") ? s.substring(0, s.length() - 1) : s;
  }
  public String getProtocol() { return protocol; }
  public String getHost() { return host; }
  public int getPort() { return port; }
  public String getFile() { return file; }
  public String getPath() { int i = file.indexOf('?'); return i < 0 ? file : file.substring(0, i); }
  public String getQuery() { int i = file.indexOf('?'); return i < 0 ? null : file.substring(i + 1); }
  public String getRef() { return ref; }
  public URI toURI() throws URISyntaxException { return new URI(toString()); }
  public String toExternalForm() { return toString(); }
  public String toString() { return protocol + ":" + (host.isEmpty() ? "" : "//" + host + (port < 0 ? "" : ":" + port)) + file + (ref == null ? "" : "#" + ref); }
  public boolean equals(Object obj) { return obj instanceof URL && toString().equals(obj.toString()); }
  public int hashCode() { return toString().hashCode(); }
  public InputStream openStream() throws IOException {
    if (protocol.equals("file")) return new FileInputStream(URI.plain(file));
    if (protocol.equals("jar")) return Resources.openInJar(file);
    throw new UnknownServiceException("protocol doesn't support input: " + protocol);
  }
  public URLConnection openConnection() throws IOException { return protocol.startsWith("http") ? new HttpURLConnection(this) : new URLConnection(this); }

  /** Percent-encodes what may not stand in the path of a URL. */
  public static String quote(String s) {
    StringBuilder b = new StringBuilder();
    for (byte x : s.getBytes(java.nio.charset.StandardCharsets.UTF_8)) { int c = x & 0xff; if (c > 32 && c < 127 && "\"%<>?#[]^`{|}\\".indexOf(c) < 0) b.append((char) c); else b.append('%').append(Character.toUpperCase(Character.forDigit(c >> 4, 16))).append(Character.toUpperCase(Character.forDigit(c & 15, 16))); }
    return b.toString();
  }
  private void writeObject(java.io.ObjectOutputStream s) throws java.io.IOException { java.io.ObjectOutputStream.PutField f = s.putFields(); f.put("hashCode", -1); f.put("port", port); f.put("authority", (Object) (host.isEmpty() ? null : host + (port < 0 ? "" : ":" + port))); f.put("file", (Object) file); f.put("host", (Object) host); f.put("protocol", (Object) protocol); f.put("ref", (Object) ref); s.writeFields(); }
  private void readObject(java.io.ObjectInputStream s) throws java.io.IOException, ClassNotFoundException { java.io.ObjectInputStream.GetField f = s.readFields(); protocol = (String) f.get("protocol", (Object) null); host = (String) f.get("host", (Object) ""); file = (String) f.get("file", (Object) ""); ref = (String) f.get("ref", (Object) null); port = f.get("port", -1); }
}
