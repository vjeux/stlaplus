package java.net;

import java.io.*;

public class InetSocketAddress extends SocketAddress {
  private static final long serialVersionUID = 5076001401234631237L;
  private String hostname;
  private InetAddress addr;
  private int port;
  public InetSocketAddress(int port) { this((InetAddress) null, port); }
  public InetSocketAddress(InetAddress addr, int port) { this(null, addr == null ? InetAddress.make("0.0.0.0", new byte[4]) : addr, port); }
  public InetSocketAddress(String h, int port) {
    this(h, null, port);
    try { addr = InetAddress.getByName(h); hostname = null; } catch (UnknownHostException e) { }
  }
  private InetSocketAddress(String h, InetAddress a, int port) {
    if (port < 0 || port > 0xffff) throw new IllegalArgumentException("port out of range:" + port);
    hostname = h;
    addr = a;
    this.port = port;
  }
  public static InetSocketAddress createUnresolved(String host, int port) { if (host == null) throw new IllegalArgumentException("hostname can't be null"); return new InetSocketAddress(host, null, port); }
  public final int getPort() { return port; }
  public final InetAddress getAddress() { return addr; }
  public final String getHostName() { return hostname != null ? hostname : addr.getHostName(); }
  public final String getHostString() { return hostname != null ? hostname : addr.host != null ? addr.host : addr.getHostAddress(); }
  public final boolean isUnresolved() { return addr == null; }
  @Override public String toString() {
    if (addr == null) return hostname + "/<unresolved>:" + port;
    String s = addr.toString();
    int i = s.lastIndexOf('/');
    return addr instanceof Inet6Address ? s.substring(0, i + 1) + "[" + s.substring(i + 1) + "]:" + port : s + ":" + port;
  }
  @Override public final boolean equals(Object obj) {
    if (!(obj instanceof InetSocketAddress)) return false;
    InetSocketAddress a = (InetSocketAddress) obj;
    return port == a.port && (addr != null ? addr.equals(a.addr) : a.addr == null && (hostname != null ? hostname.equalsIgnoreCase(a.hostname) : a.hostname == null));
  }
  @Override public final int hashCode() { return addr != null ? addr.hashCode() + port : hostname != null ? hostname.toLowerCase(java.util.Locale.ROOT).hashCode() + port : port; }
  private void writeObject(ObjectOutputStream out) throws IOException { out.defaultWriteObject(); }
}
