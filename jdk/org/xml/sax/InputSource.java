package org.xml.sax;

import java.io.*;

public class InputSource {
  private Reader reader;
  private InputStream bytes;
  private String id;
  public InputSource() {}
  public InputSource(String id) { this.id = id; }
  public InputSource(Reader r) { reader = r; }
  public InputSource(InputStream s) { bytes = s; }
  public Reader getCharacterStream() { return reader; }
  public InputStream getByteStream() { return bytes; }
  public String getSystemId() { return id; }
}
