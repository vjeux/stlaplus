package java.io;

public abstract class FilterReader extends Reader {
  protected Reader in;
  protected FilterReader(Reader r) { super(r); in = r; }
  public int read() throws IOException { return in.read(); }
  public int read(char[] b, int off, int n) throws IOException { return in.read(b, off, n); }
  public boolean ready() throws IOException { return in.ready(); }
  public void close() throws IOException { in.close(); }
}
