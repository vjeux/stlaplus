package java.lang;

import java.io.*;
import java.util.*;

public final class System {
  public static InputStream in = new BufferedInputStream(new FileInputStream(FileDescriptor.in));
  public static PrintStream out = stream(FileDescriptor.out, "stdout.encoding"), err = stream(FileDescriptor.err, "stderr.encoding");
  private static Properties props;
  private static Map<String, String> env;

  private static PrintStream stream(FileDescriptor f, String k) { java.nio.charset.Charset c = java.nio.charset.Charset.early(first(k)); return new PrintStream(new FileOutputStream(f), false, c == null ? java.nio.charset.StandardCharsets.UTF_8 : c); }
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
  private static String separator;
  /** What the property was at the start. */
  public static String lineSeparator() { String s = separator; return s != null ? s : (separator = first("line.separator")); }

  public static synchronized Properties getProperties() { if (props == null) props = defaults(); return props; }
  private static String dir, temp;
  private static Map<String, String> first;
  /** What a property was when the program started. Java looks at some of them only then. */
  public static String first(String k) { getProperties(); return first.get(k); }
  /** The working directory and the one for temporary files: changes of the properties have no effect on them. */
  public static String dir() { getProperties(); return dir; }
  public static String temp() { getProperties(); return temp; }
  private static Properties defaults() {
    Properties p = new Properties();
    String home = getenv("HOME"), user = getenv("USER");
    String[] fixed = {"java.version", "21.0.13.1", "java.specification.version", "21", "java.vendor", "sTLA+", "java.vm.name", "Blood", "sun.java.launcher", "SUN_STANDARD", "java.io.tmpdir", "/tmp", "java.class.path", "",
        "java.home", "", "os.name", "Linux", "os.arch", "amd64", "sun.arch.data.model", "64", "file.separator", Sys.windows() ? "\\" : "/", "path.separator", Sys.windows() ? ";" : ":", "line.separator", Sys.windows() ? "\r\n" : "\n"};
    for (int i = 0; i < fixed.length; i += 2) p.setProperty(fixed[i], fixed[i + 1]);
    p.setProperty("os.version", release());
    p.setProperty("user.dir", directory());
    p.setProperty("user.home", home == null ? "?" : home);
    p.setProperty("user.name", user == null ? "?" : user);
    byte[] b;
    for (int i = 0; (b = Sys.option(i)) != null; i++) { String o = Host.text(b, 0, b.length); int k = o.indexOf('='); if (k < 0) p.setProperty(o, ""); else p.setProperty(o.substring(0, k), o.substring(k + 1)); }
    Host.properties(p);
    first = new HashMap<>();
    for (String k : p.stringPropertyNames()) first.put(k, p.getProperty(k));
    dir = p.getProperty("user.dir");
    temp = p.getProperty("java.io.tmpdir");
    return p;
  }
  private static String directory() { byte[] b = new byte[4096]; int n = Sys.getcwd(b); return n < 0 ? "." : Host.text(b, 0, n); }
  private static String release() {
    byte[] b = new byte[256];
    int fd = Sys.open(Host.bytes("/proc/sys/kernel/osrelease\0"), 0, 0);
    if (fd < 0) return "";
    int n = Sys.read(fd, b, 0, b.length, false);
    Sys.close(fd);
    return n <= 0 ? "" : Host.text(b, 0, n).trim();
  }
  private static void check(String k) { if (k == null) throw new NullPointerException("key can't be null"); if (k.isEmpty()) throw new IllegalArgumentException("key can't be empty"); }
  public static String getProperty(String key) { check(key); return getProperties().getProperty(key); }
  public static String getProperty(String key, String def) { check(key); return getProperties().getProperty(key, def); }
  public static String setProperty(String key, String value) { check(key); return (String) getProperties().setProperty(key, value); }
  public static String clearProperty(String key) { check(key); return (String) getProperties().remove(key); }
  public static void setProperties(Properties p) { props = p; }

  private static final class Name {
    final byte[] b;
    Name(byte[] b) { this.b = b; }
    @Override public int hashCode() { return Arrays.hashCode(b); }
    @Override public boolean equals(Object o) { return o instanceof Name && Arrays.equals(b, ((Name) o).b); }
  }
  /** For each text of `env` its bytes: a program that this one starts gets the same ones again. */
  private static Map<String, byte[]> raw;
  static synchronized byte[] raw(String s) { getenv(); byte[] b = raw.get(s); return b != null ? b : Host.bytes(s); }
  private static String known(byte[] b) { String s = Host.text(b, 0, b.length); raw.put(s, b); return s; }
  /** The place of the `=` behind a name, as its distance from the start, or 0. */
  private static int split(byte[] b, int from, int to) { for (int i = from + 1; i < to; i++) if (b[i] == '=') return i - from; return 0; }
  public static synchronized Map<String, String> getenv() {
    if (env == null) {
      List<byte[]> l = new ArrayList<>();
      byte[] b = Sys.environment();
      for (int a = 0, i = 0; i < b.length; i++) if (b[i] == 0) { if (split(b, a, i) > 0) l.add(Arrays.copyOfRange(b, a, i)); a = i + 1; }
      // The first of two equal names counts. The order is the one of Java's table, which has the names as bytes.
      Map<Name, byte[]> t = new HashMap<>(l.size() + 3);
      for (int i = l.size() - 1; i >= 0; i--) { byte[] s = l.get(i); int k = split(s, 0, s.length); t.put(new Name(Arrays.copyOf(s, k)), Arrays.copyOfRange(s, k + 1, s.length)); }
      Map<String, String> m = new LinkedHashMap<>();
      raw = new IdentityHashMap<>();
      for (Map.Entry<Name, byte[]> e : t.entrySet()) m.put(known(e.getKey().b), known(e.getValue()));
      env = Collections.unmodifiableMap(m);
    }
    return env;
  }
  /** The table of all variables is only made for somebody who wants all of them, or for a name with other characters than those of ASCII. */
  public static String getenv(String name) {
    byte[] b = null;
    synchronized (System.class) { if (env == null && Host.simple(name)) b = Sys.environment(); }
    // On Windows, `path` and `Path` are the same variable. The table of all of them has the name as it was written.
    if (Sys.windows()) { for (Map.Entry<String, String> e : getenv().entrySet()) if (e.getKey().equalsIgnoreCase(name)) return e.getValue(); return null; }
    if (b == null) return getenv().get(name);
    int n = name.length();
    // The `=` in the first place belongs to the name.
    for (int a = 0, i = 0; i < b.length; i++) if (b[i] == 0) {
      if (n > 0 && split(b, a, i) == n) { int k = 0; while (k < n && b[a + k] == name.charAt(k)) k++; if (k == n) return Host.text(b, a + n + 1, i - a - n - 1); }
      a = i + 1;
    }
    return null;
  }
  private static volatile SecurityManager security;
  public static SecurityManager getSecurityManager() { return security; }
  /** As in Java, only a program that starts with `-Djava.security.manager=allow` can do this. */
  public static void setSecurityManager(SecurityManager sm) {
    if (sm == null && security == null) return;
    if (!"allow".equals(getProperty("java.security.manager"))) throw new UnsupportedOperationException("The Security Manager is deprecated and will be removed in a future release");
    if (security != null) security.checkPermission(new RuntimePermission("setSecurityManager"));
    security = sm;
  }
  /** What belongs to the program is there already. */
  public static void loadLibrary(String libname) { if (!libname.equals("z3java")) throw new UnsatisfiedLinkError("no " + libname + " in java.library.path: " + getProperty("java.library.path")); }
}
