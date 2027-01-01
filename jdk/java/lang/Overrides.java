package java.lang;

import java.util.*;
import java.util.zip.ZipEntry;

/**
 * Which classes of the CommunityModules TLC has to look at for operators that are written in Java. Their index class, `TLCOverrides`, names all of them, and TLC loads each one and goes through its methods, also if the specification has none of these modules. That takes nearly two milliseconds, which
 * is much for a small specification.
 *
 * So this program knows the files of the releases: `resources/overrides.txt` has a line for each index class with the classes that it gives and the modules that each of them is for, and one for each class with its files, as `SIZE-CRC-RELEASES`, where the last number has a bit for each release.
 * translator/tools/Overrides.java writes it, and leaves out a release where somebody could tell whether a class was looked at. If the class path has one of these releases, and nothing in front of it that takes the place of one of its classes, nobody has to ask the index class.
 */
public final class Overrides {
  private Overrides() { }
  /** Whether this program has the class itself: one of TLC, or one of the CommunityModules that stands for the user's because that one is the same; or knows its file from an older release. See `StandIns`. Everything else is the user's, whatever its name is. */
  public static boolean ours(Class<?> c) { return c.user == null || StandIns.knows(c); }
  /** Whether the user has brought it, known or not. */
  public static boolean older(Class<?> c) { return c.user != null; }
  private static final String PACKAGE = "tlc2.overrides.";
  /** The classes that this index class gives, in its order, but only those that are for one of these modules. As there, nothing in them has run yet. Null if this program does not know the user's files: then the index class has to say it. */
  public static Class<?>[] of(Class<?> index, Set<String> modules) {
    if (index.user == null || index.user.loader != ClassLoader.getSystemClassLoader() || !index.getName().equals(PACKAGE + "TLCOverrides")) return null;
    String[] all = Host.raw(Resources.mine("overrides.txt")).split("\n"); List<String[]> l = new ArrayList<>(); for (String s : all) if (s.startsWith("class ")) l.add(s.split(" "));
    String[] names = new String[l.size() + 1]; names[0] = file("TLCOverrides"); for (int i = 1; i < names.length; i++) names[i] = file(l.get(i - 1)[1]);
    ZipEntry[] e = Resources.entries(names); if (e == null) return null; long good = -1;
    for (int i = 1; i < names.length; i++) { String[] w = l.get(i - 1); long k = 0, any = 0; String s = e[i] == null ? null : key(e[i]) + "-"; for (int j = 2; j < w.length; j++) { long r = Long.parseLong(w[j].substring(w[j].lastIndexOf('-') + 1), 16); any |= r; if (s != null && w[j].startsWith(s)) k = r; } good &= s == null ? ~any : k; }
    if (good == 0) return null; String s = "index " + key(e[0]) + " "; List<Class<?>> r = new ArrayList<>();
    for (String x : all) if (x.startsWith(s)) {
      String[] w = x.split(" "); try { for (int j = 2; j < w.length; j++) { int k = w[j].indexOf(':'); for (String m : w[j].substring(k + 1).split(",")) if (modules.contains(m)) { r.add(Class.forName(PACKAGE + w[j].substring(0, k), false, ClassLoader.getSystemClassLoader())); break; } } } catch (ClassNotFoundException y) { return null; }
      return r.toArray(new Class<?>[0]);
    }
    return null;
  }
  private static String file(String name) { return "tlc2/overrides/" + name + ".class"; }
  private static String key(ZipEntry e) { return e.getSize() + "-" + Long.toHexString(e.getCrc()); }
}
