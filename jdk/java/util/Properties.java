package java.util;

import java.io.*;
import java.util.concurrent.ConcurrentHashMap;

/** Keys come out in the order of a ConcurrentHashMap, as in OpenJDK. */
public class Properties extends Hashtable<Object, Object> {
  protected Properties defaults;
  private ConcurrentHashMap<Object, Object> map = new ConcurrentHashMap<>(8);
  public Properties() { this(null); }
  public Properties(Properties d) { super(1); defaults = d; }
  public synchronized Object setProperty(String key, String value) { return put(key, value); }
  public String getProperty(String key) { Object v = map.get(key); return v instanceof String ? (String) v : defaults != null ? defaults.getProperty(key) : null; }
  public String getProperty(String key, String defaultValue) { String v = getProperty(key); return v == null ? defaultValue : v; }
  public int size() { return map.size(); }
  public boolean isEmpty() { return map.isEmpty(); }
  public Enumeration<Object> keys() { return Collections.enumeration(map.keySet()); }
  public Enumeration<Object> elements() { return Collections.enumeration(map.values()); }
  public boolean contains(Object value) { return map.containsValue(value); }
  public boolean containsValue(Object value) { return map.containsValue(value); }
  public boolean containsKey(Object key) { return map.containsKey(key); }
  public Object get(Object key) { return map.get(key); }
  public synchronized Object put(Object key, Object value) { return map.put(key, value); }
  public synchronized Object remove(Object key) { return map.remove(key); }
  public synchronized void putAll(Map<?, ?> t) { map.putAll(t); }
  public synchronized void clear() { map.clear(); }
  public synchronized String toString() { return map.toString(); }
  public synchronized boolean equals(Object o) { return map.equals(o); }
  public synchronized int hashCode() { return map.hashCode(); }
  public Set<Object> keySet() { return map.keySet(); }
  public Collection<Object> values() { return map.values(); }
  public Set<Map.Entry<Object, Object>> entrySet() { return map.entrySet(); }
  public Object getOrDefault(Object key, Object defaultValue) { return map.getOrDefault(key, defaultValue); }
  public synchronized Object clone() { Properties p = (Properties) super.clone(); p.map = new ConcurrentHashMap<>(); p.map.putAll(map); return p; }
  public Set<String> stringPropertyNames() { Map<String, String> m = new HashMap<>(); names(m); return Collections.unmodifiableSet(m.keySet()); }
  private void names(Map<String, String> m) { if (defaults != null) defaults.names(m); for (Map.Entry<Object, Object> e : map.entrySet()) if (e.getKey() instanceof String && e.getValue() instanceof String) m.put((String) e.getKey(), (String) e.getValue()); }
  public Enumeration<?> propertyNames() { return Collections.enumeration(stringPropertyNames()); }

  public synchronized void load(InputStream inStream) throws IOException { load(new InputStreamReader(inStream, java.nio.charset.StandardCharsets.ISO_8859_1)); }
  public synchronized void load(Reader reader) throws IOException {
    BufferedReader b = new BufferedReader(reader);
    for (String l; (l = b.readLine()) != null; ) {
      l = l.stripLeading();
      if (l.isEmpty() || l.charAt(0) == '#' || l.charAt(0) == '!') continue;
      while (odd(l)) { String m = b.readLine(); l = l.substring(0, l.length() - 1) + (m == null ? "" : m.stripLeading()); if (m == null) break; }
      int i = 0, n = l.length();
      while (i < n && "=: \t\f".indexOf(l.charAt(i)) < 0) i += l.charAt(i) == '\\' ? 2 : 1;
      i = Math.min(i, n);
      int v = i;
      while (v < n && " \t\f".indexOf(l.charAt(v)) >= 0) v++;
      if (v < n && (l.charAt(v) == '=' || l.charAt(v) == ':')) { v++; while (v < n && " \t\f".indexOf(l.charAt(v)) >= 0) v++; }
      put(plain(l.substring(0, i)), plain(l.substring(v)));
    }
  }
  private static boolean odd(String l) { int n = 0; while (n < l.length() && l.charAt(l.length() - 1 - n) == '\\') n++; return (n & 1) == 1; }
  private static String plain(String s) {
    StringBuilder b = new StringBuilder();
    for (int i = 0; i < s.length(); i++) {
      char c = s.charAt(i);
      if (c != '\\' || ++i >= s.length()) { if (c != '\\') b.append(c); continue; }
      c = s.charAt(i);
      if (c == 'u') { b.append((char) Integer.parseInt(s.substring(i + 1, i + 5), 16)); i += 4; }
      else b.append(c == 't' ? '\t' : c == 'n' ? '\n' : c == 'r' ? '\r' : c == 'f' ? '\f' : c);
    }
    return b.toString();
  }
  void write(java.io.ObjectOutputStream o) throws java.io.IOException {
    int n = map.size(), cap = (int) ((n + n / 20) / 0.75f) + 3;
    if (cap > n && (cap & 1) == 0) cap--;
    java.io.ObjectOutputStream.PutField f = o.putFields();
    f.put("loadFactor", 0.75f);
    f.put("threshold", (int) (cap * 0.75f));
    o.writeFields();
    o.writeInt(cap);
    o.writeInt(n);
    Deque<Object> l = new ArrayDeque<>();
    for (Map.Entry<Object, Object> e : map.entrySet()) { l.push(e.getValue()); l.push(e.getKey()); }
    for (Object x : l) o.writeObject(x);
  }
  void read(java.io.ObjectInputStream i, int n) throws java.io.IOException, ClassNotFoundException { map = new ConcurrentHashMap<>(Math.max(n, 8)); for (; n > 0; n--) { Object k = i.readObject(); map.put(k, i.readObject()); } }
}
