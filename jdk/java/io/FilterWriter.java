package java.io;

public abstract class FilterWriter extends Writer {
  protected Writer out;
  protected FilterWriter(Writer writer) { super(writer.getClass() == null ? null : writer); out = writer; }
  public void write(int c) throws IOException { out.write(c); }
  public void write(char[] cbuf, int off, int n) throws IOException { out.write(cbuf, off, n); }
  public void write(String str, int off, int n) throws IOException { out.write(str, off, n); }
  public void flush() throws IOException { out.flush(); }
  public void close() throws IOException { out.close(); }
}
