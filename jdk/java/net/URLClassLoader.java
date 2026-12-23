package java.net;

public class URLClassLoader extends ClassLoader implements java.io.Closeable {
  private final URL[] urls;
  public URLClassLoader(URL[] u) { urls = u; }
  public URLClassLoader(URL[] u, ClassLoader up) { urls = u; }
  public URL[] getURLs() { return urls; }
  public void close() {}
}
