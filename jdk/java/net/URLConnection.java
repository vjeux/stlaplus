package java.net;

import java.io.*;

public class URLConnection {
  protected final URL url;
  protected URLConnection(URL u) { url = u; }
  public URL getURL() { return url; }
  public InputStream getInputStream() throws IOException { return url.openStream(); }
  public void setUseCaches(boolean b) {}
  public void setConnectTimeout(int ms) {}
  public void setReadTimeout(int ms) {}
}
