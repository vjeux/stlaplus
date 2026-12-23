package java.lang;

import java.io.*;
import java.net.*;

/** Files that Java finds in the jar: they lie in the directory `resources` next to the program. */
public final class Resources {
  private static File dir;
  private static synchronized File dir() {
    if (dir == null) {
      String d = System.getProperty("stla.resources");
      if (d == null) {
        byte[] b = new byte[4096];
        int n = Sys.readlink("/proc/self/exe\0".getBytes(), b);
        d = new File(new String(b, 0, Math.max(n, 0))).getParent() + "/resources";
      }
      dir = new File(d);
    }
    return dir;
  }
  public static URL home() { try { return dir().toURI().toURL(); } catch (MalformedURLException e) { return null; } }
  /** Where a resource lies. Classes are inside of the program, but have an address too. */
  public static URL url(String name) {
    File f = new File(dir(), name);
    try { return f.exists() || name.endsWith(".class") && Class.exists(name.substring(0, name.length() - 6).replace('/', '.')) ? f.toURI().toURL() : null; } catch (MalformedURLException e) { return null; }
  }
  public static InputStream open(String name) { try { File f = new File(dir(), name); return f.isFile() ? new BufferedInputStream(new FileInputStream(f)) : null; } catch (FileNotFoundException e) { return null; } }
}
