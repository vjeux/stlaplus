package java.net;

import java.io.*;

public class ServerSocket implements Closeable {
  private int fd;
  private final InetSocketAddress at;
  public ServerSocket(int port) throws IOException { this(port, 50, null); }
  public ServerSocket(int port, int backlog) throws IOException { this(port, backlog, null); }
  public ServerSocket(int port, int backlog, InetAddress a) throws IOException {
    fd = Sys.socket(2, 0x80001);
    if (fd < 0) throw new SocketException(Sys.error(fd));
    Sys.setsockopt(fd, 1, 2, 1);
    int e = Sys.bind(fd, a == null ? 0 : a.address, port);
    if (e == 0) e = Sys.listen(fd, backlog);
    if (e < 0) { close(); throw new BindException(Sys.error(e) + " (Bind failed)"); }
    int[] n = new int[2];
    Sys.sockname(fd, n);
    at = new InetSocketAddress(a, n[1]);
  }
  public Socket accept() throws IOException { int[] p = new int[2]; int f = Sys.accept(fd, p); if (f < 0) throw new SocketException(fd < 0 ? "Socket closed" : Sys.error(f)); return new Socket(f, new InetSocketAddress(new InetAddress(null, p[0]), p[1])); }
  public int getLocalPort() { return at.getPort(); }
  public SocketAddress getLocalSocketAddress() { return at; }
  public InetAddress getInetAddress() { return at.getAddress(); }
  public boolean isClosed() { return fd < 0; }
  public void setSoTimeout(int ms) {}
  public void setReuseAddress(boolean b) {}
  public synchronized void close() throws IOException { int f = fd; fd = -1; if (f >= 0) { Sys.shutdown(f, 2); Sys.close(f); } }
}
