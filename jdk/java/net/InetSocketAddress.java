package java.net;

public class InetSocketAddress extends SocketAddress {
  private final InetAddress a;
  private final int port;
  public InetSocketAddress(InetAddress a, int port) { this.a = a == null ? new InetAddress("0.0.0.0", new byte[4]) : a; this.port = port; }
  public InetSocketAddress(int port) { this((InetAddress) null, port); }
  public InetSocketAddress(String h, int port) { InetAddress x; try { x = InetAddress.getByName(h); } catch (UnknownHostException e) { x = null; } a = x; this.port = port; }
  public final InetAddress getAddress() { return a; }
  public final int getPort() { return port; }
  public final String getHostName() { return a.getHostName(); }
  public String toString() { return a + ":" + port; }
}
