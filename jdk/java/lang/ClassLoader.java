package java.lang;

import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.util.*;

/** All classes are part of the program, so there is one loader. */
public class ClassLoader {
  private static final ClassLoader ONE = new ClassLoader();
  protected ClassLoader() {}
  protected ClassLoader(ClassLoader up) {}
  public static ClassLoader getSystemClassLoader() { return ONE; }
  public Class<?> loadClass(String name) throws ClassNotFoundException { return Class.forName(name); }
  public URL getResource(String name) { return Resources.url(name); }
  public InputStream getResourceAsStream(String name) { return Resources.open(name); }
  public Enumeration<URL> getResources(String name) throws IOException { URL u = getResource(name); return Collections.enumeration(u == null ? Collections.<URL>emptyList() : Collections.singletonList(u)); }
}
