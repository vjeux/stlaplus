package java.net;

import java.io.*;

public class Socket implements Closeable {
  private int fd = -1;
  private InetSocketAddress peer;
  public Socket() {}
  Socket(int fd, InetSocketAddress p) { this.fd = fd; peer = p; }
  public Socket(String h, int port) throws IOException { this(InetAddress.getByName(h), port); }
  public Socket(InetAddress a, int port) throws IOException { connect(new InetSocketAddress(a, port), 0); }
  public void connect(SocketAddress a) throws IOException { connect(a, 0); }
  public void connect(SocketAddress a, int ms) throws IOException {
    peer = (InetSocketAddress) a;
    byte[] to = peer.getAddress().bytes;
    fd = Sys.socket(to.length == 4 ? 2 : 10, 0x80001);
    if (fd < 0) throw new SocketException(Sys.error(fd));
    int e = Sys.connect(fd, to, peer.getPort());
    if (e < 0) { close(); throw new ConnectException(Sys.error(e)); }
    Sys.setsockopt(fd, 6, 1, 1);
  }
  public InetAddress getInetAddress() { return peer == null ? null : peer.getAddress(); }
  public int getPort() { return peer == null ? 0 : peer.getPort(); }
  public SocketAddress getRemoteSocketAddress() { return peer; }
  public int getLocalPort() { int[] a = new int[2]; Sys.sockname(fd, new byte[16], a); return a[0]; }
  public void setTcpNoDelay(boolean b) {}
  public void setKeepAlive(boolean b) {}
  public void setSoTimeout(int ms) {}
  public boolean isClosed() { return fd < 0; }
  public boolean isConnected() { return peer != null; }
  private int fd() throws SocketException { if (fd < 0) throw new SocketException("Socket is closed"); return fd; }
  public InputStream getInputStream() throws IOException {
    fd();
    return new InputStream() {
      public int read() throws IOException { byte[] b = new byte[1]; return read(b, 0, 1) < 0 ? -1 : b[0] & 0xff; }
      public int read(byte[] b, int off, int n) throws IOException { if (n == 0) return 0; int r = Sys.read(fd(), b, off, n); if (r < 0) throw new SocketException(fd < 0 ? "Socket closed" : Sys.error(r)); return r == 0 ? -1 : r; }
      public int available() throws IOException { return Sys.poll(fd(), 1, 0) > 0 ? 1 : 0; }
      public void close() throws IOException { Socket.this.close(); }
    };
  }
  public OutputStream getOutputStream() throws IOException {
    fd();
    return new OutputStream() {
      public void write(int c) throws IOException { write(new byte[] {(byte) c}, 0, 1); }
      public void write(byte[] b, int off, int n) throws IOException { while (n > 0) { int r = Sys.write(fd(), b, off, n); if (r < 0) throw new SocketException(Sys.error(r)); off += r; n -= r; } }
      public void close() throws IOException { Socket.this.close(); }
    };
  }
  public void shutdownOutput() throws IOException { Sys.shutdown(fd(), 1); }
  public synchronized void close() throws IOException { int f = fd; fd = -1; if (f >= 0) { Sys.shutdown(f, 2); Sys.close(f); } }
  public String toString() { return "Socket[addr=" + getInetAddress() + ",port=" + getPort() + "]"; }
}
