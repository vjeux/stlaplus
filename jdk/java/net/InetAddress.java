package java.net;

import java.io.*;
import java.util.*;

/** An IPv4 or IPv6 address. The system's resolver looks up names. */
public class InetAddress implements Serializable {
  String host;
  byte[] bytes;
  InetAddress(String h, byte[] b) { host = h; bytes = b; }
  static InetAddress make(String h, byte[] b) { if (mapped(b)) b = Arrays.copyOfRange(b, 12, 16); return b.length == 4 ? new Inet4Address(h, b) : new Inet6Address(h, b); }
  /** IPv4 addresses come as `::ffff:a.b.c.d` from sockets for both kinds. */
  private static boolean mapped(byte[] b) { if (b.length != 16) return false; for (int i = 0; i < 10; i++) if (b[i] != 0) return false; return b[10] == -1 && b[11] == -1; }

  public String getHostName() { return host != null ? host : getCanonicalHostName(); }
  public String getCanonicalHostName() {
    byte[] b = new byte[1025];
    if (Sys.nameOf(bytes, b) != 0) return getHostAddress();
    int n = 0;
    while (b[n] != 0) n++;
    String h = new String(b, 0, n);
    // Only a name that leads back here counts.
    try { for (InetAddress a : getAllByName(h)) if (a.equals(this)) return h; } catch (UnknownHostException e) { }
    return getHostAddress();
  }
  public String getHostAddress() {
    StringBuilder b = new StringBuilder();
    if (bytes.length == 4) for (int i = 0; i < 4; i++) b.append(i > 0 ? "." : "").append(bytes[i] & 255);
    else for (int i = 0; i < 16; i += 2) b.append(i > 0 ? ":" : "").append(Integer.toHexString((bytes[i] & 255) << 8 | bytes[i + 1] & 255));
    return b.toString();
  }
  public byte[] getAddress() { return bytes.clone(); }
  public boolean isLoopbackAddress() { if (bytes.length == 4) return bytes[0] == 127; for (int i = 0; i < 15; i++) if (bytes[i] != 0) return false; return bytes[15] == 1; }
  public boolean isAnyLocalAddress() { for (byte b : bytes) if (b != 0) return false; return true; }
  @Override public boolean equals(Object o) { return o instanceof InetAddress && Arrays.equals(bytes, ((InetAddress) o).bytes); }
  @Override public int hashCode() { int h = 0; for (int i = 0; i < bytes.length; i += 4) h += (bytes[i] & 255) << 24 | (bytes[i + 1] & 255) << 16 | (bytes[i + 2] & 255) << 8 | bytes[i + 3] & 255; return h; }
  @Override public String toString() { return (host == null ? "" : host) + "/" + getHostAddress(); }

  public static InetAddress getLoopbackAddress() { return make("localhost", new byte[] {127, 0, 0, 1}); }
  public static InetAddress getByAddress(byte[] b) throws UnknownHostException { return getByAddress(null, b); }
  public static InetAddress getByAddress(String h, byte[] b) throws UnknownHostException { if (b.length != 4 && b.length != 16) throw new UnknownHostException("addr is of illegal length"); return make(h, b.clone()); }
  public static InetAddress getLocalHost() throws UnknownHostException {
    String h;
    try (InputStream in = new FileInputStream("/proc/sys/kernel/hostname")) { h = new String(in.readAllBytes()).trim(); } catch (IOException e) { h = "localhost"; }
    if (h.equals("localhost")) return getLoopbackAddress();
    try { return getAllByName(h)[0]; } catch (UnknownHostException e) { throw new UnknownHostException(h + ": " + e.getMessage()); }
  }
  public static InetAddress getByName(String h) throws UnknownHostException { return getAllByName(h)[0]; }
  /** All addresses of a name, IPv4 first. */
  public static InetAddress[] getAllByName(String h) throws UnknownHostException {
    if (h == null || h.isEmpty()) return new InetAddress[] {getLoopbackAddress()};
    if (h.startsWith("[") && h.endsWith("]")) h = h.substring(1, h.length() - 1);
    byte[] out = new byte[17 * 64];
    int n = Sys.lookup((h + "\0").getBytes(), out);
    if (n <= 0) throw new UnknownHostException(h + ": " + (n == 3 || n == -3 ? "Temporary failure in name resolution" : "Name or service not known"));
    boolean literal = h.indexOf(':') >= 0 || h.matches("[0-9.]+");
    List<InetAddress> l = new ArrayList<>();
    for (int size : new int[] {4, 16}) for (int i = 0; i < n; i++) if (out[17 * i] == size) {
      InetAddress a = make(literal ? null : h, Arrays.copyOfRange(out, 17 * i + 1, 17 * i + 1 + size));
      if (!l.contains(a)) l.add(a);
    }
    return l.toArray(new InetAddress[0]);
  }
  private void writeObject(java.io.ObjectOutputStream o) throws java.io.IOException { java.io.ObjectOutputStream.PutField f = o.putFields(); int a = 0; if (bytes.length == 4) for (byte x : bytes) a = a << 8 | x & 255; f.put("address", a); f.put("family", 2); f.put("hostName", (Object) host); o.writeFields(); }
  private void readObject(java.io.ObjectInputStream i) throws java.io.IOException, ClassNotFoundException { java.io.ObjectInputStream.GetField f = i.readFields(); int a = f.get("address", 0); host = (String) f.get("hostName", (Object) null); bytes = new byte[] {(byte) (a >> 24), (byte) (a >> 16), (byte) (a >> 8), (byte) a}; }
  /** An address is an object of one of the two classes below. */
  private Object readResolve() { return getClass() == InetAddress.class ? new Inet4Address(host, bytes) : this; }
}
