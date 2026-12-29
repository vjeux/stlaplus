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
    String h = Host.text(b, 0, n);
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
  @Override public boolean equals(Object obj) { return obj instanceof InetAddress && Arrays.equals(bytes, ((InetAddress) obj).bytes); }
  @Override public int hashCode() { int h = 0; for (int i = 0; i < bytes.length; i += 4) h += (bytes[i] & 255) << 24 | (bytes[i + 1] & 255) << 16 | (bytes[i + 2] & 255) << 8 | bytes[i + 3] & 255; return h; }
  @Override public String toString() { return (host == null ? "" : host) + "/" + getHostAddress(); }

  public static InetAddress getLoopbackAddress() { return make("localhost", new byte[] {127, 0, 0, 1}); }
  public static InetAddress getByAddress(byte[] addr) throws UnknownHostException { return getByAddress(null, addr); }
  public static InetAddress getByAddress(String host, byte[] addr) throws UnknownHostException { if (addr.length != 4 && addr.length != 16) throw new UnknownHostException("addr is of illegal length"); return make(host, addr.clone()); }
  public static InetAddress getLocalHost() throws UnknownHostException {
    String h;
    if (Sys.windows()) h = System.getenv("COMPUTERNAME"); else try (InputStream in = new FileInputStream("/proc/sys/kernel/hostname")) { h = new String(in.readAllBytes(), java.nio.charset.StandardCharsets.ISO_8859_1).trim(); } catch (IOException e) { h = "localhost"; }
    if (h == null || h.equals("localhost")) return getLoopbackAddress();
    try { return getAllByName(h)[0]; } catch (UnknownHostException e) { throw new UnknownHostException(h + ": " + e.getMessage()); }
  }
  public static InetAddress getByName(String host) throws UnknownHostException { return getAllByName(host)[0]; }
  /** All addresses of a name, IPv4 first. */
  public static InetAddress[] getAllByName(String host) throws UnknownHostException {
    if (host == null || host.isEmpty()) return new InetAddress[] {getLoopbackAddress()};
    if (host.startsWith("[") && host.endsWith("]")) host = host.substring(1, host.length() - 1);
    byte[] out = new byte[17 * 64];
    int n = Sys.lookup(Host.zero(Host.bytes(host)), out);
    if (n <= 0) throw new UnknownHostException(host + ": " + Sys.unknown(n));
    boolean literal = host.indexOf(':') >= 0 || host.matches("[0-9.]+");
    List<InetAddress> l = new ArrayList<>();
    for (int size : new int[] {4, 16}) for (int i = 0; i < n; i++) if (out[17 * i] == size) {
      InetAddress a = make(literal ? null : host, Arrays.copyOfRange(out, 17 * i + 1, 17 * i + 1 + size));
      if (!l.contains(a)) l.add(a);
    }
    return l.toArray(new InetAddress[0]);
  }
  private void writeObject(java.io.ObjectOutputStream s) throws java.io.IOException { java.io.ObjectOutputStream.PutField f = s.putFields(); int a = 0; if (bytes.length == 4) for (byte x : bytes) a = a << 8 | x & 255; f.put("address", a); f.put("family", 2); f.put("hostName", (Object) host); s.writeFields(); }
  private void readObject(java.io.ObjectInputStream s) throws java.io.IOException, ClassNotFoundException { java.io.ObjectInputStream.GetField f = s.readFields(); int a = f.get("address", 0); host = (String) f.get("hostName", (Object) null); bytes = new byte[] {(byte) (a >> 24), (byte) (a >> 16), (byte) (a >> 8), (byte) a}; }
  /** An address is an object of one of the two classes below. */
  private Object readResolve() { return getClass() == InetAddress.class ? new Inet4Address(host, bytes) : this; }
}
