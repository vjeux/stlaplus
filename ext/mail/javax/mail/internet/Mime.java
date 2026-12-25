package javax.mail.internet;

import java.io.ByteArrayOutputStream;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;

/** How bytes and texts are written in a mail: RFC 2045, 2047 and 2231, with the same choices as JavaMail. */
final class Mime {
  private Mime() {}
  /** What has to stand in quotes when it is the value of a parameter. */
  private static final String SPECIAL = "()<>@,;:\\\"\t []/?=";

  /** The character set for texts that are not plain ASCII. */
  static String charset() { String s = System.getProperty("mail.mime.charset"); return s != null && !s.isEmpty() ? s : System.getProperty("file.encoding", "UTF-8"); }
  private static byte[] bytes(String s) { try { return s.getBytes(Charset.forName(charset())); } catch (IllegalArgumentException e) { return s.getBytes(StandardCharsets.UTF_8); } }
  private static boolean strange(int c) { return c >= 127 || c < 32 && c != '\r' && c != '\n' && c != '\t'; }

  /** `7bit` if nothing has to be done. Otherwise what is mostly text gets `quoted-printable`, and the rest `base64`. */
  static String encoding(byte[] b, boolean text) {
    int odd = 0, line = 0;
    boolean wide = false;
    for (byte x : b) {
      if (x == '\r' || x == '\n') line = 0; else if (++line > 998) wide = true;
      if (strange(x & 255)) odd++;
    }
    if (odd > 0 && !text) return "base64";
    return odd == 0 && !wide ? "7bit" : odd == 0 || b.length - odd > odd ? "quoted-printable" : "base64";
  }
  static byte[] encode(byte[] b, String encoding) {
    if (encoding.equals("7bit")) return b;
    ByteArrayOutputStream o = new ByteArrayOutputStream();
    if (encoding.equals("base64")) {
      // Lines of 76 characters. The last one has no end of its own unless it is full.
      for (int i = 0; i < b.length; i += 57) {
        byte[] l = java.util.Base64.getEncoder().encode(java.util.Arrays.copyOfRange(b, i, Math.min(i + 57, b.length)));
        o.writeBytes(l);
        if (l.length == 76) end(o);
      }
      return o.toByteArray();
    }
    int column = 0;
    for (int i = 0; i < b.length; i++) {
      int c = b[i] & 255;
      if (c == '\r' || c == '\n') { if (c == '\r' || i == 0 || b[i - 1] != '\r') { end(o); column = 0; } continue; }
      boolean last = i + 1 == b.length || b[i + 1] == '\r' || b[i + 1] == '\n', plain = c == ' ' ? !last : c > 32 && c < 127 && c != '=';
      int n = plain ? 1 : 3;
      if (column + n > 75) { o.write('='); end(o); column = 0; }
      column += n;
      if (plain) o.write(c); else hex(o, '=', c);
    }
    return o.toByteArray();
  }
  private static void end(ByteArrayOutputStream o) { o.write('\r'); o.write('\n'); }
  private static void hex(ByteArrayOutputStream o, char mark, int c) { o.write(mark); o.write("0123456789ABCDEF".charAt(c >> 4)); o.write("0123456789ABCDEF".charAt(c & 15)); }

  /** Breaks a long header into lines, at the last space that still fits into 76 columns, or at the first one behind them. Of several spaces beside each other only the first one counts. */
  static String fold(int used, String s) {
    int end = s.length();
    while (end > 0 && " \t\r\n".indexOf(s.charAt(end - 1)) >= 0) end--;
    s = s.substring(0, end);
    StringBuilder b = new StringBuilder();
    char before = 0;
    while (used + s.length() > 76) {
      int at = -1;
      for (int i = 0; i < s.length() && (at < 0 || used + i <= 76); i++) {
        char c = s.charAt(i);
        if ((c == ' ' || c == '\t') && before != ' ' && before != '\t') at = i;
        before = c;
      }
      if (at < 0) break;
      before = s.charAt(at);
      b.append(s, 0, at).append("\r\n").append(before);
      s = s.substring(at + 1);
      used = 1;
    }
    return safe(b.append(s).toString());
  }
  /** Behind an end of line inside of a header a space has to follow, or the rest would be a header of its own. */
  private static String safe(String s) {
    if (s.indexOf('\n') < 0 && s.indexOf('\r') < 0) return s;
    StringBuilder b = new StringBuilder();
    for (int i = 0; i < s.length(); ) {
      int e = i;
      while (e < s.length() && s.charAt(e) != '\r' && s.charAt(e) != '\n') e++;
      String l = s.substring(i, e);
      if (i == 0) b.append(l); else if (!l.isEmpty()) { b.append("\r\n"); if (l.charAt(0) != ' ' && l.charAt(0) != '\t') b.append(' '); b.append(l); }
      i = e + (s.startsWith("\r\n", e) ? 2 : 1);
    }
    return b.toString();
  }

  static String subject(String s) { return fold("Subject: ".length(), words(s)); }
  /** A text with other characters becomes encoded words. One that is too long is cut into halves until each fits. */
  private static String words(String s) {
    int odd = 0;
    for (int i = 0; i < s.length(); i++) if (strange(s.charAt(i))) odd++;
    if (odd == 0) return s;
    boolean q = s.length() - odd > odd;
    StringBuilder b = new StringBuilder();
    word(b, s, q, "=?" + charset() + (q ? "?Q?" : "?B?"));
    return b.toString();
  }
  private static void word(StringBuilder b, String s, boolean q, String start) {
    byte[] x = bytes(s);
    ByteArrayOutputStream o = new ByteArrayOutputStream();
    if (!q) o.writeBytes(java.util.Base64.getEncoder().encode(x));
    else for (byte y : x) { int c = y & 255; if (c == ' ') o.write('_'); else if (c < 32 || c >= 127 || c == '=' || c == '_' || c == '?') hex(o, '=', c); else o.write(c); }
    if (o.size() + start.length() + 2 > 75 && s.length() > 1) {
      int k = s.length() / 2;
      if (Character.isHighSurrogate(s.charAt(k - 1))) k--;
      if (k > 0) word(b, s.substring(0, k), q, start);
      word(b, s.substring(k), q, start);
      return;
    }
    b.append(b.length() == 0 ? "" : " ").append(start).append(o.toString(StandardCharsets.ISO_8859_1)).append("?=");
  }

  /** Adds a parameter to a header that has come to column `used`. */
  static String parameter(String header, int used, String name, String value) {
    StringBuilder b = new StringBuilder(header);
    boolean ascii = true;
    for (int i = 0; i < value.length(); i++) ascii &= !strange(value.charAt(i));
    if (!ascii) {
      ByteArrayOutputStream o = new ByteArrayOutputStream();
      for (byte x : bytes(value)) { int c = x & 255; if (c <= 32 || c >= 127 || "*'%".indexOf(c) >= 0 || SPECIAL.indexOf(c) >= 0) hex(o, '%', c); else o.write(c); }
      add(b, used, name + "*", charset() + "''" + o.toString(StandardCharsets.ISO_8859_1));
    } else if (value.length() <= 60) add(b, used, name, quoted(value));
    else for (int i = 0, k = 0; i < value.length(); i += 60, k++) used = add(b, used, name + "*" + k, quoted(value.substring(i, Math.min(i + 60, value.length()))));
    return b.toString();
  }
  private static int add(StringBuilder b, int used, String name, String value) {
    b.append("; ");
    used += 2;
    if (used + name.length() + 1 + value.length() > 76) { b.append("\r\n\t"); used = 8; }
    b.append(name).append('=');
    used += name.length() + 1;
    String s = used + value.length() > 76 ? fold(used, value) : value;
    b.append(s);
    return used + s.length() - s.lastIndexOf('\n') - 1;
  }
  private static String quoted(String s) {
    boolean plain = true;
    for (int i = 0; i < s.length(); i++) { char c = s.charAt(i); plain &= c >= 32 && c < 127 && SPECIAL.indexOf(c) < 0; }
    if (plain) return s;
    StringBuilder b = new StringBuilder("\"");
    for (int i = 0; i < s.length(); i++) { char c = s.charAt(i); if (c == '"' || c == '\\' || c == '\r' || c == '\n') b.append('\\'); b.append(c); }
    return b.append('"').toString();
  }
}
