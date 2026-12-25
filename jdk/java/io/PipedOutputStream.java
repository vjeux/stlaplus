package java.io;

public class PipedOutputStream extends OutputStream {
  private PipedInputStream in;
  public PipedOutputStream() {}
  public PipedOutputStream(PipedInputStream snk) throws IOException { connect(snk); }
  public synchronized void connect(PipedInputStream snk) throws IOException { if (snk == null) throw new NullPointerException(); if (in != null || snk.connected) throw new IOException("Already connected"); in = snk; snk.connected = true; }
  private void open() throws IOException { if (in == null) throw new IOException("Pipe not connected"); }
  public void write(int c) throws IOException { open(); in.receive(c); }
  public void write(byte[] b, int off, int n) throws IOException { open(); InputStream.check(off, n, b.length); for (int i = 0; i < n; i++) in.receive(b[off + i]); }
  public synchronized void flush() { if (in != null) in.wakeReader(); }
  public void close() { if (in != null) in.ended(); }
}
