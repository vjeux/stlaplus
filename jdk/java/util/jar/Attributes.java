package java.util.jar;

import java.util.*;

public class Attributes extends AbstractMap<Object, Object> {
  private final Map<String, String> m = new LinkedHashMap<>();
  public String getValue(String name) { return m.get(name.toLowerCase(java.util.Locale.ROOT)); }
  /** From a file: the name has to be a right one, and a second one is worth a warning. */
  void read(String n, String v) throws java.io.IOException {
    boolean ok = !n.isEmpty() && n.length() <= 70;
    for (int i = 0; i < n.length(); i++) { char c = n.charAt(i); if (!(c >= 'a' && c <= 'z' || c >= 'A' && c <= 'Z' || c >= '0' && c <= '9' || c == '_' || c == '-')) ok = false; }
    if (!ok) throw new java.io.IOException("invalid header field name: " + n);
    if (putValue(n, v) != null) java.util.logging.Logger.getLogger("java.util.jar").logp(java.util.logging.Level.WARNING, "java.util.jar.Attributes", "read", "Duplicate name in Manifest: " + n + ".\nEnsure that the manifest does not have duplicate entries, and\nthat blank lines separate individual sections in both your\nmanifest and in the META-INF/MANIFEST.MF entry in the jar file.");
  }
  public String getValue(Name name) { return getValue(name.toString()); }
  public String putValue(String name, String value) { return m.put(name.toLowerCase(java.util.Locale.ROOT), value); }
  @SuppressWarnings({"unchecked", "rawtypes"}) public Set<Map.Entry<Object, Object>> entrySet() { return (Set) m.entrySet(); }
  public static class Name {
    public static final Name MAIN_CLASS = new Name("Main-Class"), IMPLEMENTATION_VERSION = new Name("Implementation-Version"), IMPLEMENTATION_TITLE = new Name("Implementation-Title");
    private final String s;
    public Name(String s) { this.s = s; }
    public boolean equals(Object o) { return o instanceof Name && s.equalsIgnoreCase(((Name) o).s); }
    public int hashCode() { return s.toLowerCase(java.util.Locale.ROOT).hashCode(); }
    public String toString() { return s; }
  }
}
