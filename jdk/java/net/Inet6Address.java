package java.net;

import java.io.*;

public final class Inet6Address extends InetAddress {
  private static final long serialVersionUID = 6880410070516793377L;
  Inet6Address(String h, byte[] b) { super(h, b); }
  private void writeObject(ObjectOutputStream o) throws IOException {
    ObjectOutputStream.PutField f = o.putFields();
    f.put("scope_id", 0);
    f.put("scope_id_set", false);
    f.put("scope_ifname_set", false);
    f.put("ifname", (Object) null);
    f.put("ipaddress", (Object) bytes);
    o.writeFields();
  }
  private void readObject(ObjectInputStream i) throws IOException, ClassNotFoundException {
    byte[] b = (byte[]) i.readFields().get("ipaddress", (Object) null);
    if (b == null || b.length != 16) throw new InvalidObjectException("invalid address length: " + (b == null ? 0 : b.length));
    bytes = b.clone();
  }
}
