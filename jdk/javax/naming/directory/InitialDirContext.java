package javax.naming.directory;

import java.util.List;
import javax.naming.*;

/** Name server lookups: `dns:/domain` with the record type MX. */
public class InitialDirContext {
  public InitialDirContext() throws NamingException {}
  public Attributes getAttributes(String name, String[] attrIds) throws NamingException {
    List<String> l = java.net.Dns.mail(name.replaceFirst("^dns:/+", ""));
    if (l.isEmpty()) return id -> null;
    return id -> new Attribute() { public Object get() { return l.get(0); } public Object get(int i) { return l.get(i); } public int size() { return l.size(); } };
  }
}
