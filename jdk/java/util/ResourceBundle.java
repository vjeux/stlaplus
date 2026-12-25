package java.util;

import java.io.*;

public abstract class ResourceBundle {
  protected ResourceBundle parent;
  public ResourceBundle() {}
  protected abstract Object handleGetObject(String k);
  public abstract Enumeration<String> getKeys();
  private Locale locale = Locale.ROOT;
  public Locale getLocale() { return locale; }
  public final Object getObject(String key) { Object o = handleGetObject(key); if (o == null && parent != null) o = parent.getObject(key); if (o == null) throw new MissingResourceException("Can't find resource for bundle " + getClass().getName() + ", key " + key, getClass().getName(), key); return o; }
  public final String getString(String key) { return (String) getObject(key); }
  public boolean containsKey(String key) { return handleGetObject(key) != null || parent != null && parent.containsKey(key); }
  public static ResourceBundle getBundle(String baseName) { return getBundle(baseName, Locale.getDefault()); }
  /** The files for a locale, from the one with all of its parts to the one without any: each asks the next one for what it does not have. */
  public static ResourceBundle getBundle(String baseName, Locale locale) {
    if (locale == null) throw new NullPointerException();
    ResourceBundle base = null;
    // If there is only the last file, the default locale may have a better one.
    for (Locale to = locale; to != null; to = to == locale && !locale.equals(Locale.getDefault()) ? Locale.getDefault() : null) {
      ResourceBundle first = null, last = null;
      for (Locale c : LocaleData.candidates(to)) {
        ResourceBundle r = load(baseName, c);
        if (r == null) continue;
        if (first == null) first = r; else last.parent = r;
        last = r;
      }
      if (first == null) continue;
      if (!first.locale.equals(Locale.ROOT) || locale.equals(Locale.ROOT)) return first;
      if (base == null) base = first;
    }
    if (base == null) throw new MissingResourceException("Can't find bundle for base name " + baseName + ", locale " + locale, baseName + "_" + locale, "");
    return base;
  }
  private static ResourceBundle load(String name, Locale l) {
    String s = l.getScript(), c = l.getCountry(), v = l.getVariant(), k = l.equals(Locale.ROOT) ? "" : "_" + l.getLanguage() + (s.isEmpty() ? "" : "_" + s) + (v.isEmpty() ? c.isEmpty() ? "" : "_" + c : "_" + c + "_" + v);
    try (InputStream in = Resources.open((name + k).replace('.', '/') + ".properties")) { if (in == null) return null; ResourceBundle r = new PropertyResourceBundle(in); r.locale = l; return r; } catch (IOException e) { throw new MissingResourceException(e.getMessage(), name, ""); }
  }
  public static ResourceBundle getBundle(String baseName, Locale locale, ClassLoader loader) { return getBundle(baseName, locale); }
}
