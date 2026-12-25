package java.net;

public class URLEncoder {
  public static String encode(String s, String enc) throws java.io.UnsupportedEncodingException { if (enc == null) throw new NullPointerException("charsetName"); try { return encode(s, java.nio.charset.Charset.forName(enc)); } catch (java.nio.charset.IllegalCharsetNameException | java.nio.charset.UnsupportedCharsetException e) { throw new java.io.UnsupportedEncodingException(enc); } }
  public static String encode(String s, java.nio.charset.Charset charset) {
    java.util.Objects.requireNonNull(charset, "charset");
    StringBuilder b = new StringBuilder();
    for (byte x : s.getBytes(charset)) {
      char v = (char) (x & 0xff);
      if (v >= 'a' && v <= 'z' || v >= 'A' && v <= 'Z' || v >= '0' && v <= '9' || ".-*_".indexOf(v) >= 0) b.append(v);
      else if (v == ' ') b.append('+');
      else b.append('%').append(Character.toUpperCase(Character.forDigit(v >> 4, 16))).append(Character.toUpperCase(Character.forDigit(v & 15, 16)));
    }
    return b.toString();
  }
}
