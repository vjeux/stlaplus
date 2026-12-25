package java.io;

public class PipedInputStream extends InputStream {
  private byte[] b;
  private int at, n;
  private boolean ended, closed;
  boolean connected;
  public PipedInputStream() { this(1024); }
  public PipedInputStream(int size) { if (size <= 0) throw new IllegalArgumentException("Pipe Size <= 0"); b = new byte[size]; }
  public PipedInputStream(PipedOutputStream src) throws IOException { this(1024); connect(src); }
  public PipedInputStream(PipedOutputStream src, int size) throws IOException { this(size); connect(src); }
  public void connect(PipedOutputStream src) throws IOException { src.connect(this); }
  private void pause() throws IOException { try { wait(1000); } catch (InterruptedException e) { throw new InterruptedIOException(); } }
  synchronized void receive(int c) throws IOException { while (n == b.length) { if (closed) throw new IOException("Pipe closed"); notifyAll(); pause(); } if (closed) throw new IOException("Pipe closed"); b[(at + n++) % b.length] = (byte) c; }
  synchronized void ended() { ended = true; notifyAll(); }
  synchronized void wakeReader() { notifyAll(); }
  public synchronized int read() throws IOException {
    if (!connected) throw new IOException("Pipe not connected");
    if (closed) throw new IOException("Pipe closed");
    while (n == 0) { if (ended) return -1; notifyAll(); pause(); }
    int c = b[at] & 0xff;
    at = (at + 1) % b.length;
    if (n-- == b.length) notifyAll();
    return c;
  }
  public synchronized int read(byte[] b, int off, int len) throws IOException { if (b == null) throw new NullPointerException(); check(off, len, b.length); if (len == 0) return 0; int c = read(); if (c < 0) return -1; b[off] = (byte) c; int i = 1; while (i < len && n > 0) b[off + i++] = (byte) read(); return i; }
  public synchronized int available() { return n; }
  public void close() { synchronized (this) { closed = true; n = 0; notifyAll(); } }
}
