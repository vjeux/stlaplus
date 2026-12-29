package stla.http;

import java.io.*;
import java.net.*;
import java.nio.charset.*;
import java.util.*;
import java.util.zip.*;

/** HTTP/1.1 for one service that answers POST on one path: what Jetty 12.1.10 says to a client, with gzip and zstd both ways. */
public final class Server {
  /** The answer as a text; null stands for one without a text and an exception for an error. */
  public interface Service { byte[] post(Request r) throws Exception; }
  private static final String SERVER = "Jetty(12.1.10)";
  private static final int HEAD = 8192, OUTPUT = 32768, IDLE = 30000;
  private final String path, type; private final Service service; private final int least; private ServerSocket socket;

  /** Answers of at least `least` bytes are packed if the client can read that. */
  public Server(String path, String type, int least, Service service) { this.path = path; this.type = type; this.least = least; this.service = service; }
  public void bind(int port) throws IOException { try { socket = new ServerSocket(port, 4096); } catch (BindException e) { throw new IOException("Failed to bind to 0.0.0.0/0.0.0.0:" + port, e); } }
  public void serve() { while (true) { Socket s; try { s = socket.accept(); } catch (IOException e) { continue; } Thread t = new Thread(() -> connection(s), "http-connection"); t.setDaemon(true); t.start(); } }

  /** Ends the question with an answer of its own, and after a wrong one the connection. */
  private static final class Refused extends Exception { final int status; final String text; final boolean says; Refused(int status, String text, boolean says) { this.status = status; this.text = text; this.says = says; } }

  private void connection(Socket c) {
    try (Socket s = c) {
      s.setTcpNoDelay(true); s.setSoTimeout(IDLE); InputStream in = new BufferedInputStream(s.getInputStream(), 16384); OutputStream out = new BufferedOutputStream(s.getOutputStream(), 65536);
      while (question(in, out)) { }
      out.flush();
    } catch (IOException e) { /* The client is gone or says nothing. */ }
  }

  /** One question and its answer; whether another one can come. */
  private boolean question(InputStream in, OutputStream out) throws IOException {
    Request r = new Request(); String uri = "/badMessage"; int c = in.read(); while (c == '\r' || c == '\n') c = in.read(); if (c < 0) return false;
    try {
      int[] left = {HEAD}; String line = line(in, c, left, 414); int a = line.indexOf(' ');
      for (int i = 0; i < (a < 0 ? line.length() : a); i++) if (!token(line.charAt(i))) throw new Refused(400, illegal(line.charAt(i)), false);
      if (a < 0) throw new Refused(400, "No URI", false); r.method = line.substring(0, a); while (a < line.length() && line.charAt(a) == ' ') a++; int b = line.indexOf(' ', a); if (a == line.length()) throw new Refused(400, "No URI", false); r.target = line.substring(a, b < 0 ? line.length() : b);
      if (b < 0) throw new Refused(505, "HTTP/0.9 not supported", false); r.version = line.substring(b + 1); if (r.version.indexOf(' ') >= 0) throw new Refused(400, illegal(' '), false);
      if (!r.version.matches("HTTP/(1\\.[01]|2\\.0)")) throw new Refused(505, "Unknown Version", false); if (r.method.equals("CONNECT")) throw new Refused(400, null, false);
      String t = r.target; boolean whole = t.startsWith("http://") || t.startsWith("https://"); uri = t; if (!whole) check(t);
      for (String h; !(h = line(in, in.read(), left, 431)).isEmpty(); ) {
        if (h.charAt(0) == ' ' || h.charAt(0) == '\t') throw new Refused(400, "Line Folding not supported", true); int k = 0; while (k < h.length() && h.charAt(k) != ':') { if (!token(h.charAt(k))) throw new Refused(400, illegal(h.charAt(k)), true); k++; } if (k == h.length()) throw new Refused(400, "Illegal character EOL=0xa", true);
        r.headers.add(new String[] {h.substring(0, k), h.substring(k + 1).trim()});
      }
      String host = null; for (String[] h : r.headers) if (h[0].equalsIgnoreCase("Host")) { if (host != null) throw new Refused(400, "Duplicate Host Header", true); host = h[1]; if (host.isEmpty()) throw new Refused(400, "Blank Host", true); if (!host.matches("(\\[[0-9a-fA-F:.]+\\]|[^\\s:/?#@\\[\\]]+)(:\\d*)?")) throw new Refused(400, "Bad HostPort", true); }
      String length = null; for (String[] h : r.headers) if (h[0].equalsIgnoreCase("Content-Length")) { if (!h[1].matches("\\d{1,18}")) throw new Refused(400, "Invalid Content-Length Value", true); if (length != null && !length.equals(h[1])) throw new Refused(400, "Multiple Content-Lengths", true); length = h[1]; }
      String how = r.all("Transfer-Encoding"); if (how != null && length != null) throw new Refused(400, "Transfer-Encoding and Content-Length", true); boolean pieces = how != null && how.toLowerCase(Locale.ROOT).endsWith("chunked"); if (how != null && !pieces) throw new Refused(400, "Bad Transfer-Encoding, chunked not last", true);
      if (host == null && r.version.equals("HTTP/1.1")) throw new Refused(400, "No Host", true);
      uri = whole ? t : (host == null || !t.startsWith("/") && !t.equals("*") ? "http:" : "http://" + host) + t; String expect = r.header("Expect"); boolean wait = "100-continue".equalsIgnoreCase(expect);
      Body body = new Body(in, length == null ? 0 : Long.parseLong(length), pieces, wait ? () -> { try { out.write("HTTP/1.1 100 Continue\r\n\r\n".getBytes(StandardCharsets.ISO_8859_1)); out.flush(); } catch (IOException e) { throw new UncheckedIOException(e); } } : null); r.body = body;
      boolean old = r.version.equals("HTTP/1.0"), keep = old ? r.has("Connection", "keep-alive") : !r.has("Connection", "close"); String says = old ? keep ? "keep-alive" : null : keep ? null : "close"; if (says == null && old) keep = false;
      if (r.version.equals("HTTP/2.0")) { page(out, r, uri, 426, null, null); return false; }
      if (whole && host != null && !t.substring(t.indexOf("//") + 2).split("[/?#]", 2)[0].equals(host)) { page(out, r, uri, 400, "Authority!=Host", null); return false; }
      if (expect != null && !wait) { page(out, r, uri, 417, null, "close"); return false; }
      try { path(r, whole ? t.substring(t.indexOf('/', t.indexOf("//") + 2) < 0 ? t.length() : t.indexOf('/', t.indexOf("//") + 2)) : t); } catch (Refused e) { if (e.text == null && !e.says) throw e; page(out, r, uri, e.status, e.text, e.says ? "close" : null); return false; }
      keep &= answer(out, r, uri, says, old); return keep && body.rest();
    } catch (Refused e) { page(out, r, e.says ? uri.startsWith("http") ? uri : r.target : "/badMessage", e.status, e.text, e.says ? "close" : null); return false; }
    catch (UncheckedIOException e) { throw e.getCause(); }
  }
  private static String line(InputStream in, int c, int[] left, int status) throws IOException, Refused {
    StringBuilder s = new StringBuilder(); for (; c != '\n'; c = in.read()) { if (c < 0) throw new EOFException(); if (--left[0] < 0) throw new Refused(status, null, status == 431); s.append((char) c); } left[0]--; int n = s.length(); return n > 0 && s.charAt(n - 1) == '\r' ? s.substring(0, n - 1) : s.toString();
  }
  private static boolean token(char c) { return c > 32 && c < 127 && "\"(),/:;<=>?@[\\]{}".indexOf(c) < 0; }
  private static String illegal(char c) { return "Illegal character " + (c == ' ' ? "SPACE=' '" : c == '\t' ? "HTAB=0x9" : c > 32 && c < 127 ? "VCHAR='" + c + "'" : (c > 127 ? "OTEXT=0x" : "CNTL=0x") + Integer.toHexString(c)); }

  // ---------------------------------------------------------------- the path

  /** What no address can have. */
  private static void check(String t) throws Refused {
    String p = t.split("[?#]", 2)[0]; if (!p.startsWith("/")) return; int deep = 0; for (String s : p.substring(1).split("/", -1)) { String d = decoded(s.split(";", 2)[0]); if (d == null) throw new Refused(400, null, false); if (d.equals("..") && !s.contains("%") && !s.contains(";")) { if (--deep < 0) throw new Refused(400, null, false); } else if (!d.equals(".")) deep++; }
  }
  private static String decoded(String s) {
    byte[] b = s.getBytes(StandardCharsets.ISO_8859_1); ByteArrayOutputStream o = new ByteArrayOutputStream();
    for (int i = 0; i < b.length; i++) if (b[i] != '%') o.write(b[i]); else { if (i + 2 >= b.length + 0 && i + 2 > b.length - 1) return null; int x = Character.digit(b[i + 1], 16), y = Character.digit(b[i + 2], 16); if (x < 0 || y < 0 || x * 16 + y == 0) return null; o.write(x * 16 + y); i += 2; }
    return new String(o.toByteArray(), StandardCharsets.UTF_8);
  }
  /** The path without its parameters and points, or why it isn't clear. */
  private static void path(Request r, String t) throws Refused {
    int q = t.indexOf('?'), f = t.indexOf('#'); if (f >= 0) throw new Refused(400, "Fragment", false); r.query = q < 0 ? null : t.substring(q + 1); String p = q < 0 ? t : t.substring(0, q); if (p.equals("*")) { if (r.method.equals("OPTIONS")) { r.path = "*"; return; } throw new Refused(400, "Bad URI path", false); } if (p.isEmpty()) p = "/"; if (!p.startsWith("/")) throw new Refused(400, null, true);
    String[] l = p.substring(1).split("/", -1); Deque<String> out = new ArrayDeque<>(); List<String> why = new ArrayList<>(); boolean slash = false;
    for (int i = 0; i < l.length; i++) {
      String s = l[i], n = s.split(";", 2)[0], d = decoded(n); if (d == null) throw new Refused(400, null, false); slash = false; if (d.equals(".") || d.equals("..")) { if (n.contains("%")) add(why, "Ambiguous URI path segment"); if (s.contains(";")) add(why, "Ambiguous URI path parameter"); slash = i == l.length - 1; if (d.equals("..") && !out.isEmpty()) out.removeLast(); continue; }
      if (n.isEmpty() && i < l.length - 1) add(why, "Ambiguous URI empty segment"); if (n.toLowerCase(Locale.ROOT).contains("%2f")) add(why, "Ambiguous URI path separator"); if (n.toLowerCase(Locale.ROOT).contains("%25")) add(why, "Ambiguous URI path encoding"); if (n.contains("\\")) { add(why, "Suspicious Path Character"); add(why, "Illegal Path Character"); } out.add(d);
    }
    if (!why.isEmpty()) throw new Refused(400, String.join(", ", why), false); r.path = "/" + String.join("/", out) + (slash && !out.isEmpty() ? "/" : "");
  }
  private static void add(List<String> l, String s) { if (!l.contains(s)) l.add(s); }

  // ---------------------------------------------------------------- answers

  private boolean answer(OutputStream out, Request r, String uri, String says, boolean old) throws IOException {
    boolean here = r.path.equals(path);
    switch (r.method) {
      case "POST": if (here) return post(out, r, uri, says, old); page(out, r, uri, 405, "HTTP method POST is not supported by this URL", says); return true;
      case "GET": case "HEAD": if (here) page(out, r, uri, 405, "HTTP method GET is not supported by this URL", says); else page(out, r, uri, 404, null, says); return true;
      case "PUT": case "DELETE": page(out, r, uri, r.path.equals("*") ? 404 : 405, null, says); return true;
      case "OPTIONS": if (r.path.equals("*")) page(out, r, uri, 404, null, says); else head(out, 200, says, "Allow", here ? "POST, TRACE, OPTIONS" : "GET, HEAD, TRACE, OPTIONS", "Content-Length", "0"); out.flush(); return true;
      case "TRACE": { StringBuilder s = new StringBuilder("TRACE " + r.target.split("[?]", 2)[0] + " " + r.version + "\r\n"); for (String[] h : r.headers) s.append(h[0]).append(": ").append(h[1]).append("\r\n"); byte[] b = s.toString().getBytes(StandardCharsets.ISO_8859_1); head(out, 200, says, "Content-Type", "message/http", "Content-Length", "" + b.length); out.write(b); out.flush(); return true; }
      default: page(out, r, uri, 501, null, says); return true;
    }
  }
  private boolean post(OutputStream out, Request r, String uri, String says, boolean old) throws IOException {
    String pack = null; double best = 0; String accept = r.all("Accept-Encoding");
    if (accept != null) {
      boolean plain = true; for (String x : accept.split(",")) { String[] p = x.trim().split(";"); String n = p[0].trim().toLowerCase(Locale.ROOT); double q = 1; for (int i = 1; i < p.length; i++) { String v = p[i].trim(); if (v.startsWith("q=")) try { q = Double.parseDouble(v.substring(2).trim()); } catch (NumberFormatException e) { q = 0; } } if (n.equals("identity") && q == 0) plain = false; if (n.equals("*")) n = "gzip"; if ((n.equals("gzip") || n.equals("zstd")) && q > best) { best = q; pack = n; } }
      if (!plain && pack == null) { page(out, r, uri, 415, null, says, "Accept-Encoding", "gzip, zstd"); return true; }
    }
    String packed = r.header("Content-Encoding"); if (packed != null) if (packed.equalsIgnoreCase("gzip")) r.body = new Lazy(r.body, true); else if (packed.equalsIgnoreCase("zstd")) r.body = new Lazy(r.body, false);
    byte[] b; boolean good = true; try { b = service.post(r); } catch (Exception e) { head(out, 500, says != null ? says : e instanceof IOException && "bad chunk".equals(e.getMessage()) ? "close" : null, "Vary", "Accept-Encoding", "Content-Length", "0"); out.flush(); return true; } catch (Error e) { b = null; }
    if (b == null) { head(out, 200, says, "Vary", "Accept-Encoding", "Content-Length", "0"); out.flush(); return true; }
    if (pack != null && b.length >= least) { byte[] z; if (pack.equals("zstd")) z = Zstd.pack(b); else { ByteArrayOutputStream o = new ByteArrayOutputStream(); GZIPOutputStream g = new GZIPOutputStream(o); g.write(b); g.finish(); z = o.toByteArray(); } return pieces(out, z, says, old, "Vary", "Accept-Encoding", "Content-Type", type, "Content-Encoding", pack); }
    if (b.length > OUTPUT) return pieces(out, b, says, old, "Vary", "Accept-Encoding", "Content-Type", type); head(out, 200, says, "Vary", "Accept-Encoding", "Content-Type", type, "Content-Length", "" + b.length); out.write(b); out.flush(); return true;
  }
  /** A text whose length is not said before; an old client sees the end of the connection. */
  private static boolean pieces(OutputStream out, byte[] b, String says, boolean old, String... h) throws IOException {
    if (old) { head(out, 200, "keep-alive".equals(says) ? null : says, h); out.write(b); out.flush(); return false; } String[] x = Arrays.copyOf(h, h.length + 2); x[h.length] = "Transfer-Encoding"; x[h.length + 1] = "chunked"; head(out, 200, says, x);
    for (int i = 0; i < b.length; i += OUTPUT) { int n = Math.min(OUTPUT, b.length - i); out.write((Integer.toHexString(n) + "\r\n").getBytes(StandardCharsets.ISO_8859_1)); out.write(b, i, n); out.write(13); out.write(10); } out.write("0\r\n\r\n".getBytes(StandardCharsets.ISO_8859_1)); out.flush(); return true;
  }
  private static final String[] DAYS = {"Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"}, MONTHS = {"Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"};
  private static String two(int n) { return n < 10 ? "0" + n : "" + n; }
  private static void head(OutputStream out, int status, String says, String... h) throws IOException {
    // The day by the usual sums: years begin in March, 400 of them have 146,097 days.
    long now = System.currentTimeMillis() / 1000, day = now / 86400, z = day + 719468, e = z / 146097, d = z - e * 146097, y = (d - d / 1460 + d / 36524 - d / 146096) / 365, in = d - (365 * y + y / 4 - y / 100), m = (5 * in + 2) / 153; int month = (int) (m < 10 ? m + 2 : m - 10), sec = (int) (now % 86400);
    StringBuilder s = new StringBuilder("HTTP/1.1 " + status + " " + reason(status) + "\r\nServer: " + SERVER + "\r\nDate: " + DAYS[(int) ((day + 3) % 7)] + ", " + two((int) (in - (153 * m + 2) / 5 + 1)) + " " + MONTHS[month] + " " + (y + e * 400 + (month < 2 ? 1 : 0)) + " " + two(sec / 3600) + ":" + two(sec / 60 % 60) + ":" + two(sec % 60) + " GMT\r\n");
    for (int i = 0; i < h.length; i += 2) s.append(h[i]).append(": ").append(h[i + 1]).append("\r\n"); if (says != null) s.append("Connection: ").append(says).append("\r\n"); out.write(s.append("\r\n").toString().getBytes(StandardCharsets.ISO_8859_1));
  }
  private static String reason(int s) {
    switch (s) { case 200: return "OK"; case 400: return "Bad Request"; case 404: return "Not Found"; case 405: return "Method Not Allowed"; case 414: return "URI Too Long"; case 415: return "Unsupported Media Type"; case 417: return "Expectation Failed"; case 426: return "Upgrade Required"; case 431: return "Request Header Fields Too Large"; case 500: return "Server Error"; case 501: return "Not Implemented"; default: return "HTTP Version Not Supported"; }
  }
  private static String clean(String s) { return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;").replace("'", "&apos;"); }

  /** The page for an error, in the form that the client asks for. */
  private static void page(OutputStream out, Request r, String uri, int status, String text, String says, String... more) throws IOException {
    if (text == null) text = reason(status); String kind = null, accept = r.all("Accept"), set = null; Charset cs = StandardCharsets.ISO_8859_1; String m = r.method;
    if (m == null || !m.matches("PUT|DELETE|OPTIONS|TRACE|PATCH") && (status != 501 || m.equals("GET") || m.equals("POST") || m.equals("HEAD")) || status == 400 || status > 501) {
      double best = 0; for (String x : (accept == null ? "text/html" : accept).split(",")) { String[] p = x.trim().split(";"); String n = p[0].trim(); double q = 1; for (int i = 1; i < p.length; i++) if (p[i].trim().startsWith("q=")) try { q = Double.parseDouble(p[i].trim().substring(2)); } catch (NumberFormatException e) { q = 0; } String k = n.equals("text/html") || n.equals("text/*") || n.equals("*/*") ? "text/html" : n.equals("text/plain") || n.equals("application/json") || n.equals("text/json") ? n : null; if (k != null && q > best) { best = q; kind = k; } }
      String chars = r.all("Accept-Charset"); if (chars != null && kind != null) { boolean found = false; for (String x : chars.split(",")) { String n = x.trim().split(";")[0].trim(); if (n.equals("*") || n.equalsIgnoreCase("utf-8")) { cs = StandardCharsets.UTF_8; set = "utf-8"; found = true; break; } if (n.equalsIgnoreCase("iso-8859-1")) { found = true; break; } try { cs = Charset.forName(n); set = cs.name(); found = true; break; } catch (IllegalArgumentException e) { } } if (!found) kind = null; }
    }
    List<String> h = new ArrayList<>(Arrays.asList(more)); h.add("Cache-Control"); h.add("must-revalidate,no-cache,no-store"); byte[] b = new byte[0];
    if (kind != null) {
      String t; if (kind.equals("text/html")) t = "<html>\n<head>\n<meta http-equiv=\"Content-Type\" content=\"text/html;charset=" + cs.name() + "\"/>\n<title>Error " + status + " " + clean(text) + "</title>\n</head>\n<body>\n<h2>HTTP ERROR " + status + " " + clean(text) + "</h2>\n<table>\n<tr><th>URI:</th><td>" + clean(uri) + "</td></tr>\n<tr><th>STATUS:</th><td>" + status + "</td></tr>\n<tr><th>MESSAGE:</th><td>" + clean(text) + "</td></tr>\n</table>\n<hr/><a href=\"https://jetty.org/\">Powered by Jetty:// 12.1.10</a><hr/>\n\n</body>\n</html>\n";
      else if (kind.equals("text/plain")) t = "HTTP ERROR " + status + " " + text + "\nURI: " + uri + "\nSTATUS: " + status + "\nMESSAGE: " + text + "\n"; else t = "{\n\"message\":\"" + clean(text) + "\",\n\"url\":\"" + clean(uri) + "\",\n\"status\":\"" + status + "\"\n}";
      b = t.getBytes(cs); h.add("Content-Type"); h.add(kind.endsWith("json") ? kind : kind + ";charset=" + (set == null ? "iso-8859-1" : set));
    }
    h.add("Content-Length"); h.add("" + b.length); head(out, status, says, h.toArray(new String[0])); if (!"HEAD".equals(m)) out.write(b); out.flush();
  }

  /** Unpacks once somebody reads. */
  private static final class Lazy extends InputStream {
    private final InputStream in; private final boolean gzip; private InputStream u; private boolean end;
    Lazy(InputStream in, boolean gzip) { this.in = in; this.gzip = gzip; }
    @Override public int read() throws IOException { byte[] b = new byte[1]; return read(b, 0, 1) < 0 ? -1 : b[0] & 255; }
    @Override public int read(byte[] b, int at, int n) throws IOException { if (end) return -1; if (u == null) { PushbackInputStream p = new PushbackInputStream(in, 1); int c = p.read(); if (c < 0) { end = true; return -1; } p.unread(c); if (gzip) try { u = new GZIPInputStream(p); } catch (ZipException e) { throw new ZipException("Invalid gzip bytes"); } else u = new Zstd.In(p); } return u.read(b, at, n); }
  }
}
