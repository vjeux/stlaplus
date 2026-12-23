package java.util;

import java.io.*;

public class PropertyResourceBundle extends ResourceBundle {
  private final Properties p = new Properties();
  public PropertyResourceBundle(InputStream in) throws IOException { p.load(in); }
  public PropertyResourceBundle(Reader in) throws IOException { p.load(in); }
  public Object handleGetObject(String k) { return p.getProperty(java.util.Objects.requireNonNull(k)); }
  public Enumeration<String> getKeys() { return Collections.enumeration(p.stringPropertyNames()); }
}
