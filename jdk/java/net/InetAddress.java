package java.net;

import java.io.*;

/** IPv4 addresses. Names are looked up in /etc/hosts and with the name servers of /etc/resolv.conf. */
public class InetAddress implements Serializable {
  private final String host;
  final int address;
  InetAddress(String h, int a) { host = h; address = a; }
  public String getHostName() { return host == null ? getHostAddress() : host; }
  public String getCanonicalHostName() { return getHostName(); }
  public String getHostAddress() { return (address >>> 24) + "." + (address >>> 16 & 255) + "." + (address >>> 8 & 255) + "." + (address & 255); }
  public byte[] getAddress() { return new byte[] {(byte) (address >> 24), (byte) (address >> 16), (byte) (address >> 8), (byte) address}; }
  public boolean isLoopbackAddress() { return address >>> 24 == 127; }
  public boolean equals(Object o) { return o instanceof InetAddress && address == ((InetAddress) o).address; }
  public int hashCode() { return address; }
  public String toString() { return (host == null ? "" : host) + "/" + getHostAddress(); }
  public static InetAddress getLoopbackAddress() { return new InetAddress("localhost", 0x7f000001); }
  private static String file(String p) { try (InputStream in = new FileInputStream(p)) { return new String(in.readAllBytes()); } catch (IOException e) { return ""; } }
  public static InetAddress getLocalHost() throws UnknownHostException {
    String h = file("/proc/sys/kernel/hostname").trim();
    try { return new InetAddress(h, getByName(h).address); } catch (UnknownHostException e) { throw new UnknownHostException(h + ": " + e.getMessage()); }
  }
  private static int number(String s) {
    String[] p = s.split("\\.");
    if (p.length != 4) return -1;
    int a = 0;
    for (String x : p) { if (x.isEmpty() || x.length() > 3) return -1; for (char c : x.toCharArray()) if (!Character.isDigit(c)) return -1; int v = Integer.parseInt(x); if (v > 255) return -1; a = a << 8 | v; }
    return a;
  }
  public static InetAddress getByName(String h) throws UnknownHostException {
    if (h == null || h.isEmpty()) return getLoopbackAddress();
    int a = number(h);
    if (a != -1) return new InetAddress(null, a);
    for (String l : file("/etc/hosts").split("\n")) {
      int k = l.indexOf('#');
      String[] w = (k < 0 ? l : l.substring(0, k)).trim().split("\\s+");
      for (int i = 1; i < w.length; i++) if (w[i].equalsIgnoreCase(h) && number(w[0]) != -1) return new InetAddress(h, number(w[0]));
    }
    if (h.equals("localhost")) return getLoopbackAddress();
    try { java.util.List<String> l = Dns.query(h, Dns.A); if (l != null && !l.isEmpty()) return new InetAddress(h, number(l.get(0))); } catch (IOException e) { }
    throw new UnknownHostException(h + ": Name or service not known");
  }
  public static InetAddress[] getAllByName(String h) throws UnknownHostException { return new InetAddress[] {getByName(h)}; }
}
