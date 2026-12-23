package java.lang;

import java.io.*;
import java.util.*;

public final class System {
  public static InputStream in = new BufferedInputStream(new FileInputStream(FileDescriptor.in));
  public static PrintStream out = new PrintStream(new FileOutputStream(FileDescriptor.out));
  public static PrintStream err = new PrintStream(new FileOutputStream(FileDescriptor.err));
  private static Properties props;
  private static Map<String, String> env;

  public static void setIn(InputStream s) { in = s; }
  public static void setOut(PrintStream s) { out = s; }
  public static void setErr(PrintStream s) { err = s; }

  /** Null unless someone sits at a terminal. */
  public static java.io.Console console() { return Sys.isatty(0) && Sys.isatty(1) ? java.io.Console.ONE : null; }
  @Fx("vm th io") public static native long nanoTime();
  @Fx("vm th io") public static native long currentTimeMillis();
  /** Answers false if it cannot copy everything. */
  @Fx("vm io") private static native boolean copy(Object a, int from, Object b, int to, int n);
  public static void arraycopy(Object a, int from, Object b, int to, int n) { if (!copy(a, from, b, to, n)) throw Native.badCopy(a, from, b, to, n); }
  @Fx("") public static native int identityHashCode(Object o);
  public static void exit(int code) { Runtime.getRuntime().exit(code); }
  public static void gc() { Runtime.getRuntime().gc(); }
  public static String lineSeparator() { return "\n"; }

  public static synchronized Properties getProperties() { if (props == null) props = defaults(); return props; }
  private static String dir, temp;
  /** The working directory and the one for temporary files: changes of the properties have no effect on them. */
  public static String dir() { getProperties(); return dir; }
  public static String temp() { getProperties(); return temp; }
  private static Properties defaults() {
    Properties p = new Properties();
    String home = getenv("HOME"), user = getenv("USER");
    String[] fixed = {"java.version", "21.0.13", "java.specification.version", "21", "java.vendor", "sTLA+", "java.vm.name", "Blood", "java.io.tmpdir", "/tmp", "java.class.path", "",
        "java.home", "", "os.name", "Linux", "os.arch", "amd64", "sun.arch.data.model", "64", "file.separator", "/", "path.separator", ":", "line.separator", "\n",
        "file.encoding", "UTF-8", "native.encoding", "UTF-8", "user.language", "en"};
    for (int i = 0; i < fixed.length; i += 2) p.setProperty(fixed[i], fixed[i + 1]);
    p.setProperty("os.version", release());
    p.setProperty("user.dir", directory());
    p.setProperty("user.home", home == null ? "?" : home);
    p.setProperty("user.name", user == null ? "?" : user);
    String o;
    for (int i = 0; (o = Sys.option(i)) != null; i++) { int k = o.indexOf('='); if (k < 0) p.setProperty(o, ""); else p.setProperty(o.substring(0, k), o.substring(k + 1)); }
    dir = p.getProperty("user.dir");
    temp = p.getProperty("java.io.tmpdir");
    return p;
  }
  private static String directory() { byte[] b = new byte[4096]; int n = Sys.getcwd(b); return n < 0 ? "." : new String(b, 0, n); }
  private static String release() {
    byte[] b = new byte[256];
    int fd = Sys.open("/proc/sys/kernel/osrelease\0".getBytes(), 0, 0);
    if (fd < 0) return "";
    int n = Sys.read(fd, b, 0, b.length);
    Sys.close(fd);
    return n <= 0 ? "" : new String(b, 0, n).trim();
  }
  private static void check(String k) { if (k == null) throw new NullPointerException("key can't be null"); if (k.isEmpty()) throw new IllegalArgumentException("key can't be empty"); }
  public static String getProperty(String k) { check(k); return getProperties().getProperty(k); }
  public static String getProperty(String k, String d) { check(k); return getProperties().getProperty(k, d); }
  public static String setProperty(String k, String v) { check(k); return (String) getProperties().setProperty(k, v); }
  public static String clearProperty(String k) { check(k); return (String) getProperties().remove(k); }
  public static void setProperties(Properties p) { props = p; }

  private static final class Name {
    final String s;
    Name(String s) { this.s = s; }
    @Override public int hashCode() { return Arrays.hashCode(s.getBytes()); }
    @Override public boolean equals(Object o) { return o instanceof Name && s.equals(((Name) o).s); }
  }
  public static synchronized Map<String, String> getenv() {
    if (env == null) {
      List<String> l = new ArrayList<>();
      byte[] b = Sys.environment();
      for (int a = 0, i = 0; i < b.length; i++) if (b[i] == 0) { String s = new String(b, a, i - a); if (s.indexOf('=', 1) > 0) l.add(s); a = i + 1; }
      // The first of two equal names counts. The order is the one of Java's table, which has the names as bytes.
      Map<Name, String> t = new HashMap<>(l.size() + 3);
      for (int i = l.size() - 1; i >= 0; i--) { String s = l.get(i); int k = s.indexOf('=', 1); t.put(new Name(s.substring(0, k)), s.substring(k + 1)); }
      Map<String, String> m = new LinkedHashMap<>();
      for (Map.Entry<Name, String> e : t.entrySet()) m.put(e.getKey().s, e.getValue());
      env = Collections.unmodifiableMap(m);
    }
    return env;
  }
  public static String getenv(String k) { return getenv().get(k); }
  private static volatile SecurityManager security;
  public static SecurityManager getSecurityManager() { return security; }
  /** As in Java, only a program that starts with `-Djava.security.manager=allow` can do this. */
  public static void setSecurityManager(SecurityManager s) {
    if (s == null && security == null) return;
    if (!"allow".equals(getProperty("java.security.manager"))) throw new UnsupportedOperationException("The Security Manager is deprecated and will be removed in a future release");
    if (security != null) security.checkPermission(new RuntimePermission("setSecurityManager"));
    security = s;
  }
}
