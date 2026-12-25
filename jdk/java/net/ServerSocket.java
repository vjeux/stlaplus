package java.net;

import java.io.*;

public class ServerSocket implements Closeable {
  private volatile int fd;
  private int timeout;
  private final InetSocketAddress at;
  public ServerSocket(int port) throws IOException { this(port, 50, null); }
  public ServerSocket(int port, int backlog) throws IOException { this(port, backlog, null); }
  public ServerSocket(int port, int backlog, InetAddress bindAddr) throws IOException {
    if (port < 0 || port > 0xffff) throw new IllegalArgumentException("Port value out of range: " + port);
    if (backlog < 1) backlog = 50;
    // One socket for both kinds of addresses, if the system knows IPv6.
    fd = Sys.socket(10, 0x80001);
    boolean both = fd >= 0;
    if (both) Sys.setsockopt(fd, 41, 26, 0); else fd = Sys.socket(2, 0x80001);
    if (fd < 0) throw new SocketException(Sys.error(fd));
    Sys.setsockopt(fd, 1, 2, 1);
    byte[] on = bindAddr == null ? new byte[both ? 16 : 4] : bindAddr.bytes;
    if (both && on.length == 4) { byte[] m = new byte[16]; m[10] = m[11] = -1; System.arraycopy(on, 0, m, 12, 4); on = m; }
    int e = Sys.bind(fd, on, port);
    if (e == 0) e = Sys.listen(fd, backlog);
    if (e < 0) { close(); throw new BindException(Sys.error(e)); }
    int[] n = new int[2];
    Sys.sockname(fd, new byte[16], n);
    at = new InetSocketAddress(bindAddr, n[0]);
  }
  public Socket accept() throws IOException {
    int[] p = new int[2];
    byte[] b = new byte[16];
    int f = fd;
    if (f < 0) throw new SocketException("Socket is closed");
    if (timeout > 0 && Sys.poll(f, 1, timeout) == 0) throw new SocketTimeoutException("Accept timed out");
    f = Sys.accept(f, b, p);
    if (f < 0) throw new SocketException(fd < 0 ? "Socket closed" : Sys.error(f));
    return new Socket(f, new InetSocketAddress(InetAddress.make(null, java.util.Arrays.copyOf(b, p[1])), p[0]));
  }
  public int getLocalPort() { return at.getPort(); }
  public SocketAddress getLocalSocketAddress() { return at; }
  public InetAddress getInetAddress() { return at.getAddress(); }
  public boolean isBound() { return true; }
  public boolean isClosed() { return fd < 0; }
  @Override public String toString() { return "ServerSocket[addr=" + at.getAddress() + ",localport=" + at.getPort() + "]"; }
  public void setSoTimeout(int ms) { if (ms < 0) throw new IllegalArgumentException("timeout < 0"); timeout = ms; }
  public int getSoTimeout() { return timeout; }
  public void setReuseAddress(boolean b) {}
  public synchronized void close() throws IOException { int f = fd; fd = -1; if (f >= 0) { Sys.shutdown(f, 2); Sys.close(f); } }
}
