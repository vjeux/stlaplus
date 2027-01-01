package java.net;

import java.nio.charset.Charset;

public class URLDecoder {
  public static String decode(String s, String enc) throws java.io.UnsupportedEncodingException {
    if (enc.isEmpty()) throw new java.io.UnsupportedEncodingException("URLDecoder: empty string enc parameter");
    try { return decode(s, Charset.forName(enc)); } catch (java.nio.charset.IllegalCharsetNameException | java.nio.charset.UnsupportedCharsetException e) { throw new java.io.UnsupportedEncodingException(enc); }
  }
  /** `+` is a blank, and `%` with two digits is a byte. All bytes in a row are one text. */
  public static String decode(String s, Charset charset) {
    java.util.Objects.requireNonNull(charset, "Charset"); if (s.indexOf('%') < 0) return s.replace('+', ' ');
    StringBuilder b = new StringBuilder(); byte[] x = new byte[s.length() / 3 + 1];
    for (int i = 0; i < s.length(); ) {
      char c = s.charAt(i); if (c != '%') { b.append(c == '+' ? ' ' : c); i++; continue; }
      int n = 0;
      for (; i < s.length() && s.charAt(i) == '%'; i += 3) {
        if (i + 2 >= s.length()) throw new IllegalArgumentException("URLDecoder: Incomplete trailing escape (%) pattern");
        int v; try { v = Integer.parseInt(s, i + 1, i + 3, 16); } catch (NumberFormatException e) { throw new IllegalArgumentException("URLDecoder: Illegal hex characters in escape (%) pattern - " + e.getMessage()); }
        if (v < 0) throw new IllegalArgumentException("URLDecoder: Illegal hex characters in escape (%) pattern - negative value"); x[n++] = (byte) v;
      }
      b.append(new String(x, 0, n, charset));
    }
    return b.toString();
  }
}
