package javax.naming.directory;

import java.util.List;
import javax.naming.*;

/** Name server lookups: `dns:/domain` with the record type MX. */
public class InitialDirContext {
  public InitialDirContext() throws NamingException {}
  public Attributes getAttributes(String name, String[] ids) throws NamingException {
    List<String> l;
    String host = name.replaceFirst("^dns:/+", "");
    try { l = java.net.Dns.query(host, java.net.Dns.MX); } catch (java.io.IOException e) { throw new NamingException("DNS error"); }
    if (l == null) throw new NamingException("DNS name not found [response code 3]");
    if (l.isEmpty()) return id -> null;
    return id -> new Attribute() { public Object get() { return l.get(0); } public Object get(int i) { return l.get(i); } public int size() { return l.size(); } };
  }
}
