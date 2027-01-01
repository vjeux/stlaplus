import java.io.File;
import java.net.*;
import java.nio.file.*;
import java.util.*;

/**
 * Addresses of files with all kinds of names: `java FileAddresses SEED COUNT` prints the same with Java and with the port. Each name becomes an address by `File`, by `Path`, and by a class loader that finds a file with this name in a folder, and then a file again.
 * Names have any characters but `/` and zero. Run it where names of files are in UTF-8 (`LANG=C.UTF-8`).
 */
public class FileAddresses {
  static String x(Object o) { if (o == null) return "null"; StringBuilder b = new StringBuilder(); for (char c : o.toString().toCharArray()) if (c < 33 || c > 126) b.append('<').append(Integer.toHexString(c)).append('>'); else b.append(c); return b.toString(); }
  interface Ask { Object get() throws Exception; }
  static String of(Ask a) { try { return x(a.get()); } catch (Exception e) { return "!! " + e.getClass().getName(); } }

  public static void main(String[] a) throws Exception {
    Random r = new Random(Long.parseLong(a[0])); int n = Integer.parseInt(a[1]); Path d = Files.createTempDirectory("addresses"); String dir = d.toString(); URLClassLoader l = new URLClassLoader(new URL[] {d.toUri().toURL()}, null); List<String> names = new ArrayList<>();
    for (char c = 1; c < 256; c++) if (c != '/') names.add("a" + c + "b");
    for (int i = 0; i < n; i++) { StringBuilder b = new StringBuilder(); for (int k = 1 + r.nextInt(12); k > 0; k--) { int q = r.nextInt(10); if (q == 0) b.append("\ud83d\ude00"); else if (q == 1) b.append((char) (0xa0 + r.nextInt(0x2000))); else { char c = (char) (1 + r.nextInt(126)); if (c != '/') b.append(c); } } if (b.length() > 0 && !b.toString().equals(".") && !b.toString().equals("..")) names.add(b.toString()); }
    for (String s : names) {
      File f = new File(d.toFile(), s); boolean made; try { made = f.createNewFile(); } catch (java.io.IOException e) { made = false; }
      String line = x(s) + " " + made + " | " + of(f::toURI) + " | " + of(() -> f.toURI().toURL()) + " | " + of(() -> new File(f.toURI()).equals(f)) + " | " + of(() -> d.resolve(s).toUri()) + " | " + of(() -> Path.of(d.resolve(s).toUri()).equals(d.resolve(s))) + " | " + of(() -> l.getResource(s)) + " | " + of(() -> { URL u = l.getResource(s); return u == null ? null : u.openStream().readAllBytes().length; });
      System.out.println(line.replace(dir, "DIR")); if (made) f.delete();
    }
    l.close(); Files.delete(d);
  }
}
