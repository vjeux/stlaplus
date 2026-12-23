package javax.xml.transform.stream;

import java.io.*;

public class StreamResult implements javax.xml.transform.Result {
  private final OutputStream out;
  private final Writer writer;
  public StreamResult(OutputStream o) { out = o; writer = null; }
  public StreamResult(Writer w) { out = null; writer = w; }
  public OutputStream getOutputStream() { return out; }
  public Writer getWriter() { return writer; }
}
