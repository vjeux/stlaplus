package java.io;

public abstract class FilterWriter extends Writer {
  protected Writer out;
  protected FilterWriter(Writer w) { super(w); out = w; }
  public void write(int c) throws IOException { out.write(c); }
  public void write(char[] b, int off, int n) throws IOException { out.write(b, off, n); }
  public void write(String s, int off, int n) throws IOException { out.write(s, off, n); }
  public void flush() throws IOException { out.flush(); }
  public void close() throws IOException { out.close(); }
}
