package java.util;

import java.io.*;

public abstract class ResourceBundle {
  protected ResourceBundle parent;
  public ResourceBundle() {}
  protected abstract Object handleGetObject(String k);
  public abstract Enumeration<String> getKeys();
  private Locale locale = Locale.ROOT;
  public Locale getLocale() { return locale; }
  public final Object getObject(String k) { Object o = handleGetObject(k); if (o == null && parent != null) o = parent.getObject(k); if (o == null) throw new MissingResourceException("Can't find resource for bundle " + getClass().getName() + ", key " + k, getClass().getName(), k); return o; }
  public final String getString(String k) { return (String) getObject(k); }
  public boolean containsKey(String k) { return handleGetObject(k) != null || parent != null && parent.containsKey(k); }
  public static ResourceBundle getBundle(String name) { return getBundle(name, Locale.getDefault()); }
  /** The files for a locale, from the one with all of its parts to the one without any: each asks the next one for what it does not have. */
  public static ResourceBundle getBundle(String name, Locale l) {
    if (l == null) throw new NullPointerException();
    ResourceBundle base = null;
    // If there is only the last file, the default locale may have a better one.
    for (Locale to = l; to != null; to = to == l && !l.equals(Locale.getDefault()) ? Locale.getDefault() : null) {
      ResourceBundle first = null, last = null;
      for (Locale c : LocaleData.candidates(to)) {
        ResourceBundle r = load(name, c);
        if (r == null) continue;
        if (first == null) first = r; else last.parent = r;
        last = r;
      }
      if (first == null) continue;
      if (!first.locale.equals(Locale.ROOT) || l.equals(Locale.ROOT)) return first;
      if (base == null) base = first;
    }
    if (base == null) throw new MissingResourceException("Can't find bundle for base name " + name + ", locale " + l, name + "_" + l, "");
    return base;
  }
  private static ResourceBundle load(String name, Locale l) {
    String s = l.getScript(), c = l.getCountry(), v = l.getVariant(), k = l.equals(Locale.ROOT) ? "" : "_" + l.getLanguage() + (s.isEmpty() ? "" : "_" + s) + (v.isEmpty() ? c.isEmpty() ? "" : "_" + c : "_" + c + "_" + v);
    try (InputStream in = Resources.open((name + k).replace('.', '/') + ".properties")) { if (in == null) return null; ResourceBundle r = new PropertyResourceBundle(in); r.locale = l; return r; } catch (IOException e) { throw new MissingResourceException(e.getMessage(), name, ""); }
  }
  public static ResourceBundle getBundle(String name, Locale l, ClassLoader c) { return getBundle(name, l); }
}
