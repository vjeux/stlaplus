package java.net;

import java.io.*;

public final class Inet6Address extends InetAddress {
  private static final long serialVersionUID = 6880410070516793377L;
  Inet6Address(String hostName, byte[] addr) { super(hostName, addr); }
  private void writeObject(ObjectOutputStream s) throws IOException {
    ObjectOutputStream.PutField f = s.putFields();
    f.put("scope_id", 0);
    f.put("scope_id_set", false);
    f.put("scope_ifname_set", false);
    f.put("ifname", (Object) null);
    f.put("ipaddress", (Object) bytes);
    s.writeFields();
  }
  private void readObject(ObjectInputStream s) throws IOException, ClassNotFoundException {
    byte[] b = (byte[]) s.readFields().get("ipaddress", (Object) null);
    if (b == null || b.length != 16) throw new InvalidObjectException("invalid address length: " + (b == null ? 0 : b.length));
    bytes = b.clone();
  }
}
