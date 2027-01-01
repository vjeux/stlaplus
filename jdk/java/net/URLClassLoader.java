package java.net;

import java.io.IOException;
import java.util.*;

public class URLClassLoader extends ClassLoader implements java.io.Closeable {
  private final List<URL> urls;
  public URLClassLoader(URL[] u) { urls = new ArrayList<>(Arrays.asList(u)); }
  public URLClassLoader(URL[] u, ClassLoader parent) { super(parent); urls = new ArrayList<>(Arrays.asList(u)); }
  public URL[] getURLs() { return urls.toArray(new URL[0]); }
  protected void addURL(URL url) { urls.add(url); }
  /** A directory ends in a slash; anything else is a jar. */
  protected URL place(String name) { for (URL u : urls) if (Resources.find(u, name) != null) return Resources.without(u); return null; }
  public URL findResource(String name) { for (URL u : urls) { URL r = Resources.find(u, name); if (r != null) return r; } return null; }
  public Enumeration<URL> findResources(String name) throws IOException { List<URL> l = new ArrayList<>(); for (URL u : urls) { URL r = Resources.find(u, name); if (r != null) l.add(r); } return Collections.enumeration(l); }
  protected Class<?> findClass(String name) throws ClassNotFoundException { return define(name, findResource(name.replace('.', '/') + ".class")); }
  public void close() throws IOException {}
}
