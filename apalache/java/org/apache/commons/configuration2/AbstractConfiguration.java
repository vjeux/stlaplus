package org.apache.commons.configuration2;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Names and their values. In a value, `${name}` stands for the value of another name, `${env:X}` and `${sys:X}` for a variable of the system and of Java, `${name:-text}` has a text for when there is none, and `$${` is a `${` itself. */
public abstract class AbstractConfiguration {
  /** A text, or a list of them if a name stands there several times. */
  private final Map<String, Object> map = new LinkedHashMap<>();
  @SuppressWarnings("unchecked") protected void add(String name, String v) { Object o = map.get(name); if (o == null) map.put(name, v); else if (o instanceof List) ((List<String>) o).add(v); else map.put(name, new ArrayList<>(List.of((String) o, v))); }
  public Iterator<String> getKeys() { return map.keySet().iterator(); }
  /** The first value that a name got. Apache's classes replace twice, before and while they convert it, so `$${a}` is replaced, too. If a value is nothing but `${a}` and `a` has several values, it stands for all of them. */
  public String getString(String key) {
    Object v = value(map.get(key)); if (v instanceof List) v = value(((List<?>) v).get(0));
    v = value(v); return v == null ? null : v.toString();
  }
  private Object value(Object v) {
    if (!(v instanceof String)) return v; String s = (String) v;
    if (s.startsWith("${") && s.indexOf('}', 2) == s.length() - 1) { Object o = find(s.substring(2, s.length() - 1)); if (o instanceof List) return o; }
    return interpolate(s);
  }

  protected String interpolate(String s) { StringBuilder b = new StringBuilder(s); replace(b, 0, s.length(), null); return b.toString(); }

  /** Replaces in this part, also in what comes in; says by how much it got longer. A name in `${a${b}}` ends at the first `}`. */
  private int replace(StringBuilder b, int from, int n, List<String> open) {
    int more = 0, end = from + n, i = from, escape = -1;
    outer:
    while (i < end) {
      if (!at(b, i, end)) { i++; continue; }
      if (i > from && b.charAt(i - 1) == '$') escape = i - 1;
      int start = i; i += 2;
      while (i < end) {
        if (b.charAt(i) != '}') { i++; continue; }
        if (escape >= 0) { b.deleteCharAt(escape); escape = -1; more--; end--; i = start + 1; continue outer; }
        String all = b.substring(start + 2, i), name = all, other = null; i++; int stop = i;
        for (int k = 0; k < all.length(); k++) { if (at(all, k, all.length())) break; if (all.startsWith(":-", k)) { name = all.substring(0, k); other = all.substring(k + 2); break; } }
        if (open == null) { open = new ArrayList<>(); open.add(b.substring(from, end)); }
        if (open.contains(name)) { StringBuilder t = new StringBuilder("Infinite loop in property interpolation of ").append(open.remove(0)).append(": "); throw new IllegalStateException(t.append(String.join("->", open)).toString()); }
        open.add(name); Object o = find(name); String v = o == null ? other : o instanceof List ? (String) ((List<?>) o).get(0) : (String) o;
        if (v != null) { b.replace(start, stop, v); int d = replace(b, start, v.length(), open) + v.length() - (stop - start); i += d; end += d; more += d; }
        open.remove(open.size() - 1); continue outer;
      }
    }
    return more;
  }
  private static boolean at(CharSequence s, int i, int end) { return i + 1 < end && s.charAt(i) == '$' && s.charAt(i + 1) == '{'; }

  private Object find(String name) {
    int i = name.indexOf(':');
    if (i >= 0) {
      String p = name.substring(0, i), n = name.substring(i + 1), v = null;
      switch (p) {
        case "sys": v = n.isEmpty() ? null : System.getProperty(n); break;
        case "env": v = System.getenv(n); break;
        case "base64Decoder": case "base64Encoder": case "const": case "date": case "file": case "java": case "localhost": case "properties": case "resourceBundle": case "urlDecoder": case "urlEncoder": case "xml": case "xmlDecoder": case "xmlEncoder":
          throw new UnsupportedOperationException("${" + p + ":...} is not ported");
        default:
      }
      if (v != null) return v;
    }
    return map.get(name);
  }
}
