package java.net;

import java.io.*;

public class Socket implements Closeable {
  private volatile int fd = -1;
  private volatile boolean closed;
  private int timeout;
  private InetSocketAddress peer;
  public Socket() {}
  Socket(int fd, InetSocketAddress p) { this.fd = fd; peer = p; }
  public Socket(String host, int port) throws IOException { connect(host == null ? new InetSocketAddress(InetAddress.getLoopbackAddress(), port) : new InetSocketAddress(host, port), 0); }
  public Socket(InetAddress address, int port) throws IOException { connect(new InetSocketAddress(address, port), 0); }
  public void connect(SocketAddress endpoint) throws IOException { connect(endpoint, 0); }
  /** The time limit is not kept. */
  public void connect(SocketAddress endpoint, int ms) throws IOException {
    if (endpoint == null) throw new IllegalArgumentException("connect: The address can't be null");
    if (ms < 0) throw new IllegalArgumentException("connect: timeout can't be negative");
    if (closed) throw new SocketException("Socket is closed");
    if (fd >= 0) throw new SocketException("already connected");
    InetSocketAddress to = (InetSocketAddress) endpoint;
    if (to.isUnresolved()) throw new UnknownHostException(to.getHostName());
    byte[] b = to.getAddress().bytes;
    int f = Sys.socket(b.length == 4 ? 2 : 10, 0x80001);
    if (f < 0) throw new SocketException(Sys.error(f));
    fd = f;
    peer = to;
    int e = Sys.connect(f, b, to.getPort());
    if (e < 0) { close(); throw new ConnectException(Sys.error(e)); }
    Sys.setsockopt(fd, 6, 1, 1);
  }
  public InetAddress getInetAddress() { return peer == null ? null : peer.getAddress(); }
  public int getPort() { return peer == null ? 0 : peer.getPort(); }
  public SocketAddress getRemoteSocketAddress() { return peer; }
  public int getLocalPort() { int[] a = new int[2]; Sys.sockname(fd, new byte[16], a); return a[0]; }
  public void setTcpNoDelay(boolean b) {}
  public void setKeepAlive(boolean b) {}
  public void setSoTimeout(int ms) { if (ms < 0) throw new IllegalArgumentException("timeout can't be negative"); timeout = ms; }
  public int getSoTimeout() { return timeout; }
  public boolean isClosed() { return closed; }
  public boolean isConnected() { return peer != null; }
  private int fd() throws SocketException { int f = fd; if (f < 0) throw new SocketException(closed ? "Socket is closed" : "Socket is not connected"); return f; }
  /** Whether a read has found out that the other side broke the connection off. */
  private volatile boolean reset;
  public InputStream getInputStream() throws IOException {
    fd();
    return new InputStream() {
      public int read() throws IOException { byte[] b = new byte[1]; return read(b, 0, 1) < 0 ? -1 : b[0] & 0xff; }
      public int read(byte[] b, int off, int n) throws IOException { java.util.Objects.checkFromIndexSize(off, n, b.length); if (n == 0) return 0; int f = fd; if (f < 0) throw new SocketException("Socket closed"); if (timeout > 0 && Sys.poll(f, 1, timeout) == 0) throw new SocketTimeoutException("Read timed out"); if (reset) throw new SocketException("Connection reset"); int r = Sys.read(f, b, off, n, false); if (r == -104) reset = true; if (r < 0) throw new SocketException(fd < 0 ? "Socket closed" : reset ? "Connection reset" : Sys.error(r)); return r == 0 ? -1 : r; }
      public int available() throws IOException { return Sys.poll(fd(), 1, 0) > 0 ? 1 : 0; }
      public void close() throws IOException { Socket.this.close(); }
    };
  }
  public OutputStream getOutputStream() throws IOException {
    fd();
    return new OutputStream() {
      public void write(int c) throws IOException { write(new byte[] {(byte) c}, 0, 1); }
      public void write(byte[] b, int off, int n) throws IOException { java.util.Objects.checkFromIndexSize(off, n, b.length); while (n > 0) { int f = fd; if (f < 0) throw new SocketException("Socket closed"); int r = Sys.write(f, b, off, n); if (r < 0) throw new SocketException(fd < 0 ? "Socket closed" : Sys.error(r)); off += r; n -= r; } }
      public void close() throws IOException { Socket.this.close(); }
    };
  }
  public void shutdownOutput() throws IOException { Sys.shutdown(fd(), 1); }
  public synchronized void close() throws IOException { closed = true; int f = fd; fd = -1; if (f >= 0) { Sys.shutdown(f, 2); Sys.close(f); } }
  @Override public String toString() { return peer == null ? "Socket[unconnected]" : "Socket[addr=" + getInetAddress() + ",port=" + getPort() + ",localport=" + getLocalPort() + "]"; }
}
