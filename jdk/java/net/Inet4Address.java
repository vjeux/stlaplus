package java.net;

/** In streams these are plain InetAddress objects. */
public final class Inet4Address extends InetAddress {
  Inet4Address(String hostName, byte[] addr) { super(hostName, addr); }
  private Object writeReplace() { return new InetAddress(host, bytes); }
}
