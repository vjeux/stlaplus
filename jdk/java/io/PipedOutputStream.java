package java.io;

public class PipedOutputStream extends OutputStream {
  private PipedInputStream in;
  public PipedOutputStream() {}
  public PipedOutputStream(PipedInputStream in) throws IOException { connect(in); }
  public synchronized void connect(PipedInputStream i) throws IOException { if (i == null) throw new NullPointerException(); if (in != null || i.connected) throw new IOException("Already connected"); in = i; i.connected = true; }
  private void open() throws IOException { if (in == null) throw new IOException("Pipe not connected"); }
  public void write(int c) throws IOException { open(); in.receive(c); }
  public void write(byte[] b, int off, int n) throws IOException { open(); InputStream.check(off, n, b.length); for (int i = 0; i < n; i++) in.receive(b[off + i]); }
  public synchronized void flush() { if (in != null) in.wakeReader(); }
  public void close() { if (in != null) in.ended(); }
}
