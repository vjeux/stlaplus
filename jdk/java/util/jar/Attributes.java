package java.util.jar;

import java.util.*;

public class Attributes extends AbstractMap<Object, Object> {
  private final Map<String, String> m = new LinkedHashMap<>();
  public String getValue(String n) { return m.get(n.toLowerCase(java.util.Locale.ROOT)); }
  public String getValue(Name n) { return getValue(n.toString()); }
  public String putValue(String n, String v) { return m.put(n.toLowerCase(java.util.Locale.ROOT), v); }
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
