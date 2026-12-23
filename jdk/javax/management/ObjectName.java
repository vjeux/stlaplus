package javax.management;

public class ObjectName {
  private final String s;
  public ObjectName(String s) throws MalformedObjectNameException { this.s = s; }
  public ObjectName(String domain, String k, String v) throws MalformedObjectNameException { this(domain + ":" + k + "=" + v); }
  public String getCanonicalName() { return s; }
  public boolean equals(Object o) { return o instanceof ObjectName && s.equals(((ObjectName) o).s); }
  public int hashCode() { return s.hashCode(); }
  public String toString() { return s; }
}
