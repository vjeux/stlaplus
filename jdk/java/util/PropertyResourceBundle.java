package java.util;

import java.io.*;

public class PropertyResourceBundle extends ResourceBundle {
  private final Properties p = new Properties();
  /** UTF-8, or Latin-1 if it is not that. */
  public PropertyResourceBundle(InputStream in) throws IOException {
    byte[] b = in.readAllBytes();
    String s;
    try { s = java.nio.charset.StandardCharsets.UTF_8.strict(b); } catch (java.nio.charset.CharacterCodingException e) { s = new String(b, java.nio.charset.StandardCharsets.ISO_8859_1); }
    p.load(new StringReader(s));
  }
  public PropertyResourceBundle(Reader in) throws IOException { p.load(in); }
  public Object handleGetObject(String k) { return p.getProperty(java.util.Objects.requireNonNull(k)); }
  public Enumeration<String> getKeys() { return Collections.enumeration(p.stringPropertyNames()); }
}
