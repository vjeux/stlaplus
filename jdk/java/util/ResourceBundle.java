package java.util;

import java.io.*;

public abstract class ResourceBundle {
  protected ResourceBundle parent;
  public ResourceBundle() {}
  protected abstract Object handleGetObject(String k);
  public abstract Enumeration<String> getKeys();
  public Locale getLocale() { return Locale.ROOT; }
  public final Object getObject(String k) { Object o = handleGetObject(k); if (o == null && parent != null) o = parent.getObject(k); if (o == null) throw new MissingResourceException("Can't find resource for bundle " + getClass().getName() + ", key " + k, getClass().getName(), k); return o; }
  public final String getString(String k) { return (String) getObject(k); }
  public boolean containsKey(String k) { return handleGetObject(k) != null || parent != null && parent.containsKey(k); }
  public static ResourceBundle getBundle(String name) { return getBundle(name, Locale.getDefault()); }
  public static ResourceBundle getBundle(String name, Locale l) {
    if (l == null) throw new NullPointerException();
    InputStream in = Resources.open(name.replace('.', '/') + ".properties");
    if (in == null) throw new MissingResourceException("Can't find bundle for base name " + name + ", locale " + l, name + "_" + l, "");
    try { return new PropertyResourceBundle(in); } catch (IOException e) { throw new MissingResourceException(e.getMessage(), name, ""); }
  }
  public static ResourceBundle getBundle(String name, Locale l, ClassLoader c) { return getBundle(name, l); }
}
