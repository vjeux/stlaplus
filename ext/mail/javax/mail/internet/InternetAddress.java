package javax.mail.internet;

import java.util.*;

/** `name@host`, or `Some Text <name@host>`. */
public class InternetAddress extends javax.mail.Address {
  private final String address, personal;
  public InternetAddress(String s) throws AddressException {
    String t = s.trim();
    int a = t.indexOf('<'), z = t.lastIndexOf('>');
    if (a >= 0) { if (z < a) throw new AddressException("Missing '>'", s); address = t.substring(a + 1, z).trim(); String p = t.substring(0, a).trim(); personal = p.isEmpty() ? null : p.startsWith("\"") && p.endsWith("\"") && p.length() > 1 ? p.substring(1, p.length() - 1) : p; }
    else { address = t; personal = null; }
    check(address);
  }
  private static void check(String s) throws AddressException {
    if (s.isEmpty()) throw new AddressException("Empty address", s);
    int at = s.lastIndexOf('@');
    if (at == 0) throw new AddressException("Missing local name", s);
    if (at == s.length() - 1) throw new AddressException("Missing domain", s);
    for (char c : s.toCharArray()) if (c <= ' ' || c == 127) throw new AddressException(at >= 0 && s.indexOf(c) > at ? "Domain contains control or whitespace" : "Local address contains control or whitespace", s);
  }
  public static InternetAddress[] parse(String l) throws AddressException { List<InternetAddress> r = new ArrayList<>(); for (String s : l.split(",")) if (!s.trim().isEmpty()) r.add(new InternetAddress(s)); return r.toArray(new InternetAddress[0]); }
  public String getAddress() { return address; }
  public String getPersonal() { return personal; }
  public String toString() {
    if (personal == null) return address;
    boolean plain = true;
    for (char c : personal.toCharArray()) plain &= Character.isLetterOrDigit(c) || "!#$%&'*+-/=?^_`{|}~ \t".indexOf(c) >= 0;
    return (plain ? personal : "\"" + personal.replace("\\", "\\\\").replace("\"", "\\\"") + "\"") + " <" + address + ">";
  }
  public boolean equals(Object o) { return o instanceof InternetAddress && address.equalsIgnoreCase(((InternetAddress) o).address); }
  public int hashCode() { return address.toLowerCase(java.util.Locale.ENGLISH).hashCode(); }
}
