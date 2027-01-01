package java.net;

import java.nio.charset.StandardCharsets;

/** Addresses by RFC 2396, with what Java allows beside it: other characters than ASCII, scopes in IPv6 addresses, and no host before a path. */
public final class URI implements Comparable<URI>, java.io.Serializable {
  private String text, scheme, authority, user, host, path, query, fragment;
  private String part; // everything between the scheme and the fragment
  private int port = -1;

  public URI(String str) throws URISyntaxException { this(str, false); }
  private URI(String s, boolean strict) throws URISyntaxException { new Parser(s, strict).parse(this); }
  public URI(String scheme, String host, String path, String fragment) throws URISyntaxException { this(scheme, null, host, -1, path, null, fragment); }
  public URI(String scheme, String authority, String path, String query, String fragment) throws URISyntaxException { this(join(scheme, authority == null ? null : quote(authority, QUOTED_AUTHORITY), path, query, fragment)); }
  public URI(String scheme, String userInfo, String host, int port, String path, String query, String fragment) throws URISyntaxException {
    this(join(scheme, host == null ? null : (userInfo == null ? "" : quote(userInfo, QUOTED_USER) + "@") + (host.indexOf(':') >= 0 && !host.startsWith("[") && !host.endsWith("]") ? "[" + host + "]" : host) + (port < 0 ? "" : ":" + port), path, query, fragment), true);
  }
  private static String join(String scheme, String authority, String path, String query, String fragment) throws URISyntaxException {
    String s = (scheme == null ? "" : scheme + ":") + (authority == null ? "" : "//" + authority) + (path == null ? "" : quote(path, PATHS)) + (query == null ? "" : "?" + quote(query, URICS)) + (fragment == null ? "" : "#" + quote(fragment, URICS));
    if (scheme != null && path != null && !path.isEmpty() && path.charAt(0) != '/') throw new URISyntaxException(s, "Relative path in absolute URI");
    return s;
  }
  public static URI create(String str) { try { return new URI(str); } catch (URISyntaxException e) { throw new IllegalArgumentException(e.getMessage(), e); } }

  // ---------------------------------------------------------------- characters

  private static final String DIGITS = "0123456789", HEX = DIGITS + "abcdefABCDEF", ALPHA = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ", ALNUM = DIGITS + ALPHA;
  private static final String MARKS = "-_.!~*'()", PUNCT = ",;:$&+=", PATH = ALNUM + MARKS + ":@&=+$,;/", URIC = ALNUM + MARKS + PUNCT + "?/[]@", SERVER = ALNUM + "-_.!~*'();:&=+$,@[]";
  /** Two words with a bit for each character of a list. All of them are ASCII. */
  private static long[] bits(String s) { long[] r = new long[2]; for (int i = 0; i < s.length(); i++) r[s.charAt(i) >> 6] |= 1L << s.charAt(i); return r; }
  private static boolean in(char c, long[] ok) { return c < 128 && (ok[c >> 6] >>> c & 1) != 0; }
  private static final long[] DIGIT = bits(DIGITS), HEXES = bits(HEX), LETTERS = bits(ALPHA), NAMES = bits(ALNUM), SCHEME = bits(ALNUM + "+-."), PATHS = bits(PATH), URICS = bits(URIC), HOSTS = bits(SERVER), HOSTS_ESCAPED = bits(SERVER + "%"),
      AUTHORITY = bits(ALNUM + MARKS + "$,;:@&=+"), USER = bits(ALNUM + MARKS + ";:&=+$,"), SCOPE = bits(ALNUM + "_."), DASHED = bits(ALNUM + "-"), DOTTED = bits(DIGITS + "."), QUOTED_USER = bits(ALNUM + MARKS + PUNCT), QUOTED_AUTHORITY = bits(ALNUM + MARKS + PUNCT + "@[]");
  private static boolean other(char c) { return c > 128 && !Character.isSpaceChar(c) && !Character.isISOControl(c); }
  private static String quote(String s, long[] ok) {
    int k = 0; while (k < s.length() && in(s.charAt(k), ok)) k++; if (k == s.length()) return s;
    StringBuilder b = new StringBuilder(s.length() + 16).append(s, 0, k);
    for (int i = k; i < s.length(); i++) {
      char c = s.charAt(i);
      if (c < 128 ? in(c, ok) : other(c)) b.append(c); else escape(b, s.substring(i, i + 1));
    }
    return b.toString();
  }
  /** What stays as it is in an address that a class loader makes. */
  private static final long[] FILES = bits(ALNUM + "-_.!~*'():@&+$,/");
  /** A path as a class loader writes it into an address: with small letters, and with two or three bytes for each `char`, also for the halves of a pair. `File` and `Path` do it in another way. */
  public static String encoded(String s) {
    int k = 0; while (k < s.length() && in(s.charAt(k), FILES)) k++; if (k == s.length()) return s;
    StringBuilder b = new StringBuilder(s.length() + 16).append(s, 0, k);
    for (int i = k; i < s.length(); i++) {
      char c = s.charAt(i); if (in(c, FILES)) { b.append(c); continue; }
      if (c < 0x80) hex(b, c); else { if (c < 0x800) hex(b, 0xc0 | c >> 6); else { hex(b, 0xe0 | c >> 12); hex(b, 0x80 | c >> 6 & 63); } hex(b, 0x80 | c & 63); }
    }
    return b.toString();
  }
  /** The path that an address stands for, for whoever opens it: what is wrong in it is an error, where `plain` goes on. */
  public static String opened(String s) {
    for (int i = s.indexOf('%'); i >= 0; i = s.indexOf('%', i + 3)) if (i + 2 >= s.length() || !in(s.charAt(i + 1), HEXES) || !in(s.charAt(i + 2), HEXES)) throw new IllegalArgumentException("Malformed escape pair: " + s);
    String r = plain(s); if (r.indexOf('\ufffd') >= 0 && s.indexOf('\ufffd') < 0 && !s.toLowerCase(java.util.Locale.ROOT).contains("%ef%bf%bd")) throw new IllegalArgumentException("Error decoding percent encoded characters"); return r;
  }
  private static void hex(StringBuilder b, int x) { b.append('%').append("0123456789abcdef".charAt(x >> 4)).append("0123456789abcdef".charAt(x & 15)); }
  private static void escape(StringBuilder b, String s) { for (byte x : s.getBytes(StandardCharsets.UTF_8)) b.append('%').append("0123456789ABCDEF".charAt(x >> 4 & 15)).append("0123456789ABCDEF".charAt(x & 15)); }

  private static final class Parser {
    final String input;
    private final boolean strict; // only a server will do
    private int n;
    Parser(String s, boolean strict) { input = s; this.strict = strict; }
    private URISyntaxException bad(String why, int at) { return new URISyntaxException(input, why, at); }
    private boolean at(int i, int to, char c) { return i < to && input.charAt(i) == c; }
    /** The place of the first of some characters, or the end. */
    private int find(int i, int to, String stop) { while (i < to && stop.indexOf(input.charAt(i)) < 0) i++; return i; }
    /** The end of the characters that are fine. With `more` these are also escaped and other ones. */
    private int span(int i, int to, long[] ok, boolean more) throws URISyntaxException {
      while (i < to) {
        char c = input.charAt(i);
        if (in(c, ok)) i++;
        else if (more && c == '%') { if (i + 3 > to || !in(input.charAt(i + 1), HEXES) || !in(input.charAt(i + 2), HEXES)) throw bad("Malformed escape pair", i); i += 3; }
        else if (more && other(c)) i++;
        else break;
      }
      return i;
    }
    private void check(int i, int to, long[] ok, boolean more, String what) throws URISyntaxException { i = span(i, to, ok, more); if (i < to) throw bad("Illegal character in " + what, i); }

    void parse(URI u) throws URISyntaxException {
      n = input.length();
      u.text = input;
      int p = 0, k = find(0, n, "/?#:"), from = 0;
      if (at(k, n, ':')) {
        if (k == 0) throw bad("Expected scheme name", 0);
        check(0, 1, LETTERS, false, "scheme name");
        check(1, k, SCHEME, false, "scheme name");
        u.scheme = input.substring(0, k);
        from = p = k + 1;
        if (at(p, n, '/')) p = levels(u, p);
        else { k = find(p, n, "#"); if (k <= p) throw bad("Expected scheme-specific part", p); check(p, k, URICS, true, "opaque part"); p = k; }
      } else p = levels(u, 0);
      u.part = input.substring(from, p);
      if (at(p, n, '#')) { check(p + 1, n, URICS, true, "fragment"); u.fragment = input.substring(p + 1); }
    }
    private int levels(URI u, int p) throws URISyntaxException {
      if (at(p, n, '/') && at(p + 1, n, '/')) {
        p += 2;
        int k = find(p, n, "/?#");
        if (k > p) { authority(u, p, k); p = k; } else if (k == n) throw bad("Expected authority", p);
      }
      int k = find(p, n, "?#");
      check(p, k, PATHS, true, "path");
      u.path = input.substring(p, k);
      p = k;
      if (at(p, n, '?')) { k = find(++p, n, "#"); check(p, k, URICS, true, "query"); u.query = input.substring(p, k); p = k; }
      return p;
    }
    /** A server, or else any name. */
    private void authority(URI u, int p, int to) throws URISyntaxException {
      boolean server = span(p, to, at(p, to, ']') ? HOSTS : HOSTS_ESCAPED, true) == to;
      int bad = span(p, to, AUTHORITY, true);
      boolean name = bad == to;
      URISyntaxException e = null;
      if (server) try { int k = server(u, p, to); if (k < to) throw bad("Expected end of authority", k); u.authority = input.substring(p, to); return; } catch (URISyntaxException x) { u.user = u.host = null; u.port = -1; e = x; }
      if (name && !(strict && e != null)) u.authority = input.substring(p, to);
      else if (e != null) throw e;
      else throw bad("Illegal character in authority", bad);
    }
    private int server(URI u, int p, int to) throws URISyntaxException {
      int k = find(p, to, "@");
      if (k < to) { check(p, k, USER, true, "user info"); u.user = input.substring(p, k); p = k + 1; }
      if (at(p, to, '[')) {
        k = find(++p, to, "]");
        if (k == p || k == to) throw bad("Expected closing bracket for IPv6 address", k);
        int s = find(p, k, "%");
        six(p, s);
        if (s < k) { if (s + 1 == k) throw bad("scope id expected", -1); check(s + 1, k, SCOPE, false, "scope id"); }
        u.host = input.substring(p - 1, k + 1);
        p = k + 1;
      } else { k = four(p, to); if (k <= p) k = name(p, to); u.host = input.substring(p, k); p = k; }
      if (at(p, to, ':') && ++p < to) {
        check(p, to, DIGIT, false, "port number");
        try { u.port = Integer.parseInt(input.substring(p, to)); } catch (NumberFormatException e) { throw bad("Malformed port number", p); }
        p = to;
      }
      if (p < to) throw bad("Expected port number", p);
      return p;
    }
    /** The end of an IPv4 address, or -1. */
    private int four(int p, int to) throws URISyntaxException {
      for (int i = 0; i < 4; i++) {
        int k = span(p, to, DIGIT, false);
        if (k <= p || k - p > 9 || Integer.parseInt(input.substring(p, k)) > 255) return -1;
        p = k;
        if (i < 3) { if (!at(p, to, '.')) return -1; p++; }
      }
      return p == to || at(p, to, ':') ? p : -1;
    }
    private int name(int start, int to) throws URISyntaxException {
      int p = start, last = -1;
      while (p < to) {
        int k = span(p, to, NAMES, false);
        if (k == p) break;
        last = p;
        p = k;
        k = span(p, to, DASHED, false);
        if (k > p) { if (input.charAt(k - 1) == '-') throw bad("Illegal character in hostname", k - 1); p = k; }
        if (!at(p, to, '.')) break;
        p++;
      }
      if (p < to && !at(p, to, ':')) throw bad("Illegal character in hostname", p);
      if (last < 0) throw bad("Expected hostname", start);
      if (last > start && !in(input.charAt(last), LETTERS)) throw bad("Illegal character in hostname", last);
      return p;
    }
    private int bytes; // of an IPv6 address
    /** Groups of up to four hexadecimal digits; `::` once for some that are zero; the last two may be an IPv4 address. */
    private void six(int start, int to) throws URISyntaxException {
      int p = start, k;
      bytes = 0;
      boolean gap = false;
      if ((k = groups(p, to)) > p) {
        p = k;
        if (at(p, to, ':') && at(p + 1, to, ':')) { gap = true; p = rest(p + 2, to); }
        else if (at(p, to, ':')) { p = last(p + 1, to); bytes += 4; }
      } else if (at(p, to, ':') && at(p + 1, to, ':')) { gap = true; p = rest(p + 2, to); }
      if (p < to || p == start) throw bad("Malformed IPv6 address", start);
      if (bytes > 16) throw bad("IPv6 address too long", start);
      if (bytes < 16 && !gap) throw bad("IPv6 address too short", start);
      if (bytes == 16 && gap) throw bad("Malformed IPv6 address", start);
    }
    /** What comes after `::`. */
    private int rest(int p, int to) throws URISyntaxException {
      if (p == to) return p;
      int k = groups(p, to);
      if (k > p) { p = k; if (!at(p, to, ':')) return p; p++; }
      if (!dotted(p, to)) throw bad("Expected hex digits or IPv4 address", p);
      p = last(p, to);
      bytes += 4;
      return p;
    }
    private boolean dotted(int p, int to) throws URISyntaxException { return p < to && span(p, to, DOTTED, false) == to; }
    private int last(int p, int to) throws URISyntaxException {
      if (!dotted(p, to)) throw bad("Expected IPv4 address", p);
      int k;
      for (int i = 0; i < 4; i++) {
        k = span(p, to, DIGIT, false);
        if (k <= p || k - p > 9 || Integer.parseInt(input.substring(p, k)) > 255) throw bad("Malformed IPv4 address", p);
        p = k;
        if (i < 3) { if (!at(p, to, '.')) throw bad("Malformed IPv4 address", p); p++; }
      }
      if (p < to) throw bad("Malformed IPv4 address", p);
      return p;
    }
    /** The end of the groups from `p` on, or `p` if there is none. One that is followed by a dot is part of an IPv4 address. */
    private int groups(int p, int to) throws URISyntaxException {
      int k = span(p, to, HEXES, false);
      if (k == p || at(k, to, '.')) return p;
      if (k > p + 4) throw bad("IPv6 hexadecimal digit sequence too long", p);
      bytes += 2;
      for (p = k; p < to && at(p, to, ':') && !at(p + 1, to, ':'); p = k) {
        int q = p + 1;
        k = span(q, to, HEXES, false);
        if (k == q) throw bad("Expected digits for an IPv6 address", q);
        if (at(k, to, '.')) return p;
        if (k > q + 4) throw bad("IPv6 hexadecimal digit sequence too long", q);
        bytes += 2;
      }
      return p;
    }
  }

  // ---------------------------------------------------------------- parts

  /** Without escapes. Bytes that are no UTF-8 become U+FFFD. */
  public static String plain(String s) { return plain(s, false); }
  /** `brackets`: text in brackets stays as it is, for the scope of an address. */
  private static String plain(String s, boolean brackets) {
    if (s == null || s.indexOf('%') < 0) return s;
    StringBuilder b = new StringBuilder();
    byte[] x = new byte[s.length() / 3];
    boolean in = false;
    for (int i = 0; i < s.length(); ) {
      char c = s.charAt(i);
      if (c == '[') in = brackets; else if (in && c == ']') in = false;
      if (c != '%' || in || i + 2 >= s.length()) { b.append(c); i++; continue; }
      int n = 0;
      for (; i + 2 < s.length() && s.charAt(i) == '%'; i += 3) x[n++] = (byte) Integer.parseInt(s.substring(i + 1, i + 3), 16);
      b.append(new String(x, 0, n, StandardCharsets.UTF_8));
    }
    return b.toString();
  }
  public String getScheme() { return scheme; }
  public boolean isAbsolute() { return scheme != null; }
  public boolean isOpaque() { return path == null; }
  public String getRawSchemeSpecificPart() { return part; }
  public String getSchemeSpecificPart() { return plain(part, true); }
  public String getRawAuthority() { return authority; }
  public String getAuthority() { return plain(authority, true); }
  public String getRawUserInfo() { return user; }
  public String getUserInfo() { return plain(user); }
  public String getHost() { return host; }
  public int getPort() { return port; }
  public String getRawPath() { return path; }
  public String getPath() { return plain(path); }
  public String getRawQuery() { return query; }
  public String getQuery() { return plain(query); }
  public String getRawFragment() { return fragment; }
  public String getFragment() { return plain(fragment); }
  public URL toURL() throws MalformedURLException { if (scheme == null) throw new IllegalArgumentException("URI is not absolute"); return new URL(text); }
  public String toASCIIString() {
    StringBuilder b = new StringBuilder();
    for (int i = 0; i < text.length(); ) { int c = text.codePointAt(i), k = Character.charCount(c); if (c < 128) b.append((char) c); else escape(b, text.substring(i, i + k)); i += k; }
    return b.toString();
  }
  public String toString() { return text; }

  /** Letters in a scheme, a host or an escape are the same in both cases. */
  private static int compare(String a, String b, boolean fold) {
    if (a == b) return 0;
    if (a == null || b == null) return a == null ? -1 : 1;
    if (fold) return a.compareToIgnoreCase(b);
    return a.compareTo(b);
  }
  private static String folded(String s) {
    if (s == null || s.indexOf('%') < 0) return s;
    StringBuilder b = new StringBuilder(s);
    for (int i = 0; i + 2 < b.length(); i++) if (b.charAt(i) == '%') { b.setCharAt(i + 1, Character.toUpperCase(b.charAt(i + 1))); b.setCharAt(i + 2, Character.toUpperCase(b.charAt(i + 2))); }
    return b.toString();
  }
  public int compareTo(URI that) {
    int c = compare(scheme, that.scheme, true);
    if (c != 0) return c;
    if (isOpaque()) return !that.isOpaque() ? 1 : (c = compare(part, that.part, false)) != 0 ? c : compare(fragment, that.fragment, false);
    if (that.isOpaque()) return -1;
    if (host != null && that.host != null) { c = compare(user, that.user, false); if (c == 0) c = compare(host, that.host, true); if (c == 0) c = port - that.port; } else c = compare(authority, that.authority, false);
    if (c == 0) c = compare(path, that.path, false);
    if (c == 0) c = compare(query, that.query, false);
    return c != 0 ? c : compare(fragment, that.fragment, false);
  }
  public boolean equals(Object ob) {
    if (!(ob instanceof URI)) return false;
    URI o = (URI) ob;
    if (isOpaque() != o.isOpaque() || compare(scheme, o.scheme, true) != 0 || compare(folded(fragment), folded(o.fragment), false) != 0) return false;
    if (isOpaque()) return compare(folded(part), folded(o.part), false) == 0;
    boolean same = host != null && o.host != null ? compare(folded(user), folded(o.user), false) == 0 && compare(host, o.host, true) == 0 && port == o.port : compare(folded(authority), folded(o.authority), host != null) == 0;
    return same && compare(folded(path), folded(o.path), false) == 0 && compare(folded(query), folded(o.query), false) == 0;
  }
  private static int hash(int h, String s) { return s == null ? h : h * 127 + folded(s).hashCode(); }
  private static int foldedHash(int h, String s) { if (s != null) for (int i = 0; i < s.length(); i++) h = 31 * h + (s.charAt(i) >= 'A' && s.charAt(i) <= 'Z' ? s.charAt(i) + 32 : s.charAt(i)); return h; }
  public int hashCode() {
    int h = hash(foldedHash(0, scheme), fragment);
    if (isOpaque()) return hash(h, part);
    h = hash(hash(h, path), query);
    return host == null ? hash(h, authority) : foldedHash(hash(h, user), host) + 1949 * port;
  }
  private void writeObject(java.io.ObjectOutputStream os) throws java.io.IOException { java.io.ObjectOutputStream.PutField f = os.putFields(); f.put("string", (Object) text); os.writeFields(); }
  private void readObject(java.io.ObjectInputStream is) throws java.io.IOException, ClassNotFoundException {
    port = -1;
    String s = (String) is.readFields().get("string", (Object) null);
    try { new Parser(s, false).parse(this); } catch (URISyntaxException e) { throw new java.io.InvalidObjectException("Invalid URI"); }
  }
}
