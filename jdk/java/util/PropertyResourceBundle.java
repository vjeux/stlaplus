package java.util;

import java.io.*;

public class PropertyResourceBundle extends ResourceBundle {
  private final Properties p = new Properties();
  /** UTF-8, or Latin-1 if it is not that. */
  public PropertyResourceBundle(InputStream stream) throws IOException {
    byte[] b = stream.readAllBytes();
    String s;
    try { s = java.nio.charset.StandardCharsets.UTF_8.strict(b); } catch (java.nio.charset.CharacterCodingException e) { s = new String(b, java.nio.charset.StandardCharsets.ISO_8859_1); }
    p.load(new StringReader(s));
  }
  public PropertyResourceBundle(Reader reader) throws IOException { p.load(reader); }
  public Object handleGetObject(String key) { return p.getProperty(java.util.Objects.requireNonNull(key)); }
  public Enumeration<String> getKeys() { return Collections.enumeration(p.stringPropertyNames()); }
}
