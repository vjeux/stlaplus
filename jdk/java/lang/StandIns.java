package java.lang;

import java.io.IOException;
import java.util.*;

/**
 * Classes of the program that stand for some on the class path. The Java part of the CommunityModules is no part of tla2tools.jar: it counts only if the class path has it, and then the user's class counts, whatever is in it. But an interpreter runs those, and
 * compiled code is many times faster. So the program has classes that were compiled from the sources of the CommunityModules, and one of them takes the place of the user's class if that one and all classes of its package that it uses are byte for byte class files
 * that came from the same sources. In all other cases the program behaves as if it did not have these classes.
 *
 * `resources/stand-ins.txt` has a line for each of them: its name without the package, the classes that it uses with commas between them (`-` for none), and the SHA-256 of each class file that is as good. translator/tools/StandIns.java writes it. With `=` in place of the classes, the program does not have it:
 * it is there because another one uses it, and the user's own class runs.
 * `-Dstla.standins=false` leaves them out, for tests.
 */
final class StandIns {
  private static final String PACKAGE = "tlc2.overrides.";
  /** Only read when somebody asks for a class of that package. */
  private static final class All { static final String TEXT = "\n" + Host.raw(Resources.mine("stand-ins.txt")); static final boolean ON = Boolean.parseBoolean(System.getProperty("stla.standins", "true")); }
  /** What came out for the ones that were compared already. */
  private static final Map<String, Boolean> same = new HashMap<>();

  private static String[] line(String name) { if (!name.startsWith(PACKAGE)) return null; String s = "\n" + name.substring(PACKAGE.length()) + " "; int i = All.TEXT.indexOf(s); return i < 0 ? null : All.TEXT.substring(i + s.length(), All.TEXT.indexOf('\n', i + 1)).split(" "); }
  /** Whether the program has it only for this. */
  static boolean has(String name) { return line(name) != null; }
  /** Whether it takes the place of the user's class. `b`: what the user's class file holds. */
  static synchronized boolean fits(String name, byte[] b) {
    String[] w = line(name); if (w == null || w[0].equals("=") || !All.ON || !same(name, w, b)) return false;
    if (!w[0].equals("-")) for (String s : w[0].split(",")) if (!same(PACKAGE + s, line(PACKAGE + s), null)) return false; return true;
  }
  private static boolean same(String name, String[] w, byte[] b) {
    Boolean k = same.get(name); if (k != null) return k; if (b == null) try { b = Resources.outside(name.replace('.', '/') + ".class", true); } catch (IOException e) { }
    boolean r = false; if (b != null) { String d = digest(b); for (int i = 1; i < w.length; i++) r |= w[i].equals(d); } same.put(name, r); return r;
  }
  /**
   * Whether a class of the user is the one of an older release whose operators the compiler for specifications knows: `resources/known.txt` has the SHA-256 of each such file, written by translator/tools/Known.java. The user's class runs. What it calls of the CommunityModules has to be known, too: `FoldSeq` leaves everything to `Functions`,
   * and that can come from somewhere else.
   */
  static boolean knows(Class<?> c) {
    String n = c.getName(); if (!n.startsWith(PACKAGE) || c.user.file == null || c.user.loader != ClassLoader.getSystemClassLoader()) return false; String k = "\n" + n.substring(PACKAGE.length()) + " " + digest(c.user.file.file) + " ", t = "\n" + Host.raw(Resources.mine("known.txt")); int i = t.indexOf(k); if (i < 0) return false;
    String w = t.substring(i + k.length(), t.indexOf(' ', i + k.length())); if (!w.equals("-")) for (String s : w.split(",")) try { if (!Overrides.ours(Class.forName(PACKAGE + s, false, c.user.loader))) return false; } catch (ClassNotFoundException e) { return false; } return true;
  }
  @Fx("gc") private static native String digest(byte[] b);
}
