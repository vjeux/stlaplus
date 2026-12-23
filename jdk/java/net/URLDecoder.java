package java.net;

public class URLDecoder {
  public static String decode(String s, String cs) throws java.io.UnsupportedEncodingException { return URI.plain(s.replace("+", " ")); }
}
