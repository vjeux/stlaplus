package java.lang;

import java.util.HashMap;

/** What the runtime in Blood needs from Java, and the other way round. */
final class Native {
  static final OutOfMemoryError SPARE = new OutOfMemoryError("Java heap space");

  /** The object for an exception that was raised without one. */
  static Throwable make(int kind, int a, int b) {
    switch (kind) {
      case 1: return new NullPointerException(a, null);
      case 2: return new ArrayIndexOutOfBoundsException("Index " + a + " out of bounds for length " + b);
      case 3: return new ArithmeticException("/ by zero");
      case 4: return new ClassCastException("class " + named(a) + " cannot be cast to class " + named(b) + where(named(a), named(b)));
      case 5: return new NegativeArraySizeException(String.valueOf(a));
      case 6: return new ArrayStoreException(named(a));
      case 7: return new OutOfMemoryError(a == 0 ? "Java heap space" : "Requested array size exceeds VM limit");
      case 8: return new StackOverflowError();
      default: return new AbstractMethodError(className(a));
    }
  }
  /** Negative numbers stand for arrays with such elements. */
  private static String named(int id) { return id < 0 ? arrayClass(id & 0x7fffffff).getName() : className(id); }
  static String where(String a, String b) {
    boolean x = library(a), y = library(b);
    String lib = "in module java.base of loader 'bootstrap'", app = "in unnamed module of loader 'app'";
    return x == y ? " (" + a + " and " + b + " are " + (x ? lib : app) + ")" : " (" + a + " is " + (x ? lib : app) + "; " + b + " is " + (y ? lib : app) + ")";
  }
  private static boolean library(String s) { s = s.substring(s.lastIndexOf('[') + 1); return s.length() == 1 || s.startsWith("java.") || s.startsWith("Ljava."); }
  static Throwable spare() { return SPARE; }
  static Throwable notOwner() { return new IllegalMonitorStateException("current thread is not owner"); }
  static Throwable interruption() { return new InterruptedException(); }
  static Throwable notCloneable(Object o) { return new CloneNotSupportedException(o.getClass().getName()); }

  /** Short names for the tools. */
  private static String tool(String s) {
    switch (s) {
      case "tlc": return "tlc2.TLC";
      case "sany": return "tla2sany.SANY";
      case "pcal": return "pcal.trans";
      case "tla2tex": return "tla2tex.TLA";
      case "repl": return "tlc2.REPL";
      case "fmt": return "formatter.Main";
      case "xml": return "tla2sany.xml.XMLExporter";
      default: return s;
    }
  }
  /** Starts the program. */
  static void run(String cls, String[] args) throws Throwable {
    Thread t = Thread.currentThread();
    Host.warn();
    sun.misc.Signal.begin(n -> Runtime.getRuntime().end(128 + n));
    try {
      String name = (Sys.says('j') ? inJar(cls) : tool(cls)).replace('/', '.');
      // Without a class path Java looks in the working directory. The tools need none.
      if (Sys.says('n') && Class.program(name) == null) System.setProperty("java.class.path", ".");
      Class<?> c = null;
      try { c = Class.forName(name, false, ClassLoader.getSystemClassLoader()); }
      catch (NoClassDefFoundError | ClassNotFoundException e) { refuse("Error: Could not find or load main class " + name + "\nCaused by: " + e); }
      catch (LinkageError e) { refuse("Error: LinkageError occurred while loading main class " + name + "\n\t" + e); }
      main(c, Sys.windows() ? files(args) : args);
    } catch (Throwable e) { t.uncaught(e); Thread.awaitUsers(); System.exit(1); }
    Thread.awaitUsers();
    System.exit(0);
  }
  /** Windows leaves `*` and `?` to each program. Java's launcher puts the names of all files there that the last part of the path fits, if it finds any, and forgets `.` and `..` in the path. In quotes these characters mean nothing: `main.blood` knows which words they are. */
  private static String[] files(String[] args) {
    java.util.List<String> marked = Sys.all('x'), l = new java.util.ArrayList<>();
    if (marked.isEmpty()) return args;
    for (int i = 0; i < args.length; i++) {
      int before = l.size();
      if (marked.contains(String.valueOf(i))) try {
        // Not as a `Path`: that cannot have these characters.
        java.io.File p = new java.io.File(args[i]);
        java.nio.file.Path d = java.nio.file.Path.of(p.getParent() == null ? "" : p.getParent());
        java.nio.file.PathMatcher m = d.getFileSystem().getPathMatcher("glob:" + p.getName());
        try (java.nio.file.DirectoryStream<java.nio.file.Path> s = java.nio.file.Files.newDirectoryStream(d)) { for (java.nio.file.Path f : s) if (m.matches(f.getFileName())) l.add(f.normalize().toString()); }
      } catch (java.io.IOException | RuntimeException e) { while (l.size() > before) l.remove(l.size() - 1); }
      if (l.size() == before) l.add(args[i]);
    }
    return l.toArray(new String[0]);
  }
  private static void refuse(String s) { System.err.println(s); System.exit(1); }
  /** The class that the manifest of a jar names. Java's launcher reads the manifest in a way of its own, and then the library reads it again. */
  private static String inJar(String f) {
    byte[] b = null;
    java.util.jar.Attributes a = null;
    try (java.util.zip.ZipFile z = new java.util.zip.ZipFile(f)) { b = z.manifest(); } catch (java.io.IOException e) { refuse("Error: An unexpected error occurred while trying to open file " + f); }
    if (b != null && !readable(b)) refuse("Error: Invalid or corrupt jarfile " + f);
    if (b != null) try { a = new java.util.jar.Manifest(new java.io.ByteArrayInputStream(b)).getMainAttributes(); } catch (java.io.IOException e) { refuse("Error: An unexpected error occurred while trying to open file " + f); }
    String c = a == null ? null : a.getValue("Main-Class");
    if (c == null) refuse("no main manifest attribute, in " + f);
    if (a.getValue("Launcher-Agent-Class") != null) refuse("Error: sTLA+ is no Java virtual machine and does not run the agent that " + f + " names");
    if (a.getValue("JavaFX-Application-Class") != null) refuse("Error: JavaFX runtime components are missing, and are required to run this application");
    return c.trim();
  }
  /** What the launcher wants of a manifest: each line up to the first empty one has a colon and a blank behind it, and a line that goes on with the one before has an end. */
  private static boolean readable(byte[] b) {
    int n = 0, i = 0;
    while (n < b.length && b[n] != 0) n++;
    while (i < n && b[i] != '\n' && b[i] != '\r') {
      int e = end(b, i, n), c = i;
      while (c < e && b[c] != ':') c++;
      if (c + 1 >= e || b[c + 1] != ' ') return false;
      i = next(b, e, n);
      while (i < n && b[i] == ' ') { e = end(b, i, n); if (e == n) return false; i = next(b, e, n); }
    }
    return true;
  }
  private static int end(byte[] b, int i, int n) { while (i < n && b[i] != '\n' && b[i] != '\r') i++; return i; }
  private static int next(byte[] b, int e, int n) { return e + 1 < n && b[e] == '\r' && b[e + 1] == '\n' ? e + 2 : Math.min(e + 1, n); }
/** Calls the first `main` of a class or of those above it, or says what is wrong with it. */
private static void main(Class<?> c, String[] args) throws Throwable {
  boolean dry = Sys.says('d');
  for (Class<?> k = c; k != null; k = k.getSuperclass()) {
    if (k.isArray()) break;
    if (k.user == null) { if (!Reflection.runs(k.id())) continue; if (!dry) { UserClass.start(c); Reflection.main(k.id(), args); } return; }
    for (UserClass.Meth m : k.user.meths) if (m.name.equals("main") && m.desc.startsWith("([Ljava.lang.String;)") && (m.flags & 1) != 0) {
      String please = "define the main method as:\n   public static void main(String[] args)";
      if (!m.isStatic()) System.err.println("Error: Main method is not static in class " + k.getName() + ", please " + please);
      else if (!m.desc.endsWith(")V")) System.err.println("Error: Main method must return a value of type void in class " + k.getName() + ", please \n" + please);
      else { if (!dry) { UserClass.start(c); Calls.call(m, true, new Object[] {args}); } return; }
      System.exit(1);
    }
  }
  System.err.println("Error: Main method not found in class " + c.getName() + ", please define the main method as:\n   public static void main(String[] args)\nor a JavaFX application class must extend javafx.application.Application");
  System.exit(1);
}
/** Memory for the text of an error that nobody catches, when all the rest is in use. */
  static byte[] reserve = new byte[65536];
  static void uncaught(Throwable e) { Thread.currentThread().uncaught(e); }
  /** What Java says if an exception came while somebody said something about an exception that nobody catches. It needs no memory: often that is what is missing. */
  static void last(Throwable x, String thread) {
    try {
      synchronized (LINE) {
        int n = put(put(0, "\nException: "), x.getClass() == OutOfMemoryError.class ? "java.lang.OutOfMemoryError" : x.getClass().getName());
        Sys.write(2, LINE, 0, put(put(put(n, " thrown from the UncaughtExceptionHandler in thread \""), thread), "\"\n"));
      }
    } catch (Throwable y) { }
  }
  private static final byte[] LINE = new byte[1024];
  /** Writes a text into `LINE` from this place on, and says where it ends. What is in it goes out before it is full. Java writes this line in the UTF-8 of class files, whatever the locale is. */
  private static int put(int n, String s) {
    for (int i = 0; i < s.length(); i++) {
      if (n > LINE.length - 3) { Sys.write(2, LINE, 0, n); n = 0; }
      int c = s.charAt(i);
      if (c != 0 && c < 0x80) { LINE[n++] = (byte) c; continue; }
      if (c < 0x800) LINE[n++] = (byte) (0xc0 | c >> 6); else { LINE[n++] = (byte) (0xe0 | c >> 12); LINE[n++] = (byte) (0x80 | c >> 6 & 63); }
      LINE[n++] = (byte) (0x80 | c & 63);
    }
    return n;
  }

  /** Why System.arraycopy did not do it. */
  static RuntimeException badCopy(Object a, int from, Object b, int to, int n) {
    if (a == null || b == null) return new NullPointerException();
    Class<?> x = a.getClass(), y = b.getClass();
    if (!x.isArray()) return new ArrayStoreException("arraycopy: source type " + x.getName() + " is not an array");
    if (!y.isArray()) return new ArrayStoreException("arraycopy: destination type " + y.getName() + " is not an array");
    String s = array(x), d = array(y);
    if ((a instanceof Object[]) != (b instanceof Object[]) || !(a instanceof Object[]) && x != y) return new ArrayStoreException("arraycopy: type mismatch: can not copy " + s + " into " + d);
    int la = java.lang.reflect.Array.getLength(a), lb = java.lang.reflect.Array.getLength(b);
    String t = from < 0 ? "source index " + from + " out of bounds for " + of(s, la) : to < 0 ? "destination index " + to + " out of bounds for " + of(d, lb) : n < 0 ? "length " + n + " is negative"
        : (long) from + n > la ? "last source index " + ((long) from + n) + " out of bounds for " + of(s, la) : (long) to + n > lb ? "last destination index " + ((long) to + n) + " out of bounds for " + of(d, lb) : null;
    if (t != null) return new ArrayIndexOutOfBoundsException("arraycopy: " + t);
    // If nothing that is made for the second one is ever made for the first one, Java doesn't look at the elements.
    if (!x.getComponentType().isAssignableFrom(y.getComponentType())) return new ArrayStoreException("arraycopy: type mismatch: can not copy " + x.getComponentType().getName() + "[] into " + y.getComponentType().getName() + "[]");
    return new ArrayStoreException("arraycopy: element type mismatch: can not cast one of the elements of " + x.getComponentType().getName() + "[]" + " to the type of the destination array, " + y.getComponentType().getName());
  }
  private static String array(Class<?> c) { return c.getComponentType().isPrimitive() ? c.getComponentType().getName() + "[]" : "object array[]"; }
  private static String of(String s, int n) { return s.substring(0, s.length() - 1) + n + "]"; }

  private static final HashMap<Integer, String> FAILED = new HashMap<>();
  /** Remembers why a class could not be initialized. */
  static void badInit(int cls, Throwable t) { synchronized (FAILED) { FAILED.put(cls, "Exception " + t + " [in thread \"" + Thread.currentThread().getName() + "\"]"); } }
  static Throwable absent(String name) { return new NoClassDefFoundError(name); }
  static Throwable badClass(int cls) { synchronized (FAILED) { return new NoClassDefFoundError("Could not initialize class " + className(cls), new ExceptionInInitializerError(FAILED.get(cls))); } }

  /**
   * The classes of arrays, each at the first free place from the one on that belongs to its elements. Nobody ever changes a table that others can see: whoever needs one more class makes a new table. So to look for a class takes no lock. Threads ask for the same few classes again and again,
   * with each `getClass()` of an array, and with a lock all of them would wait for each other.
   */
  private static volatile Class<?>[] arrays = new Class<?>[64];
  private static final Object ARRAYS = new Object();
  private static int place(Class<?>[] l, int elem) { int i = (elem * 0x9E3779B1 >>> 8) & l.length - 1; for (Class<?> c; (c = l[i]) != null && c.number() != elem; ) i = i + 1 & l.length - 1; return i; }
  /** The class of arrays with these elements. */
  static Class<?> arrayClass(int elem) {
    Class<?>[] l = arrays; Class<?> c = l[place(l, elem)]; if (c != null) return c;
    synchronized (ARRAYS) {
      l = arrays; if ((c = l[place(l, elem)]) != null) return c;
      int n = 1; for (Class<?> x : l) if (x != null) n++;
      Class<?>[] r = new Class<?>[2 * n > l.length ? 2 * l.length : l.length]; for (Class<?> x : l) if (x != null) r[place(r, x.number())] = x;
      r[place(r, elem)] = c = new Class<>(elem); arrays = r; return c;
    }
  }

  /** Beside the constants of the program. */
  private static final HashMap<String, String> INTERNED = new HashMap<>();
  static String intern(String s) {
    String l = literal(s);
    if (l != null) return l;
    synchronized (INTERNED) { String r = INTERNED.putIfAbsent(s, s); return r == null ? s : r; }
  }
  /** The string constant of the program with the same characters, or null. */
  @Fx("vm") private static native String literal(String s);

  /** Copies, comparisons and encodings of character arrays. */
  @Fx("gc") static native char[] sub(char[] v, int off, int n);
  @Fx("gc") static native char[] grow(char[] v, int n, int size);
  @Fx("vm") static native boolean same(char[] a, char[] b);
  @Fx("vm") static native int hash(char[] v);
  @Fx("vm io") static native int index(char[] v, int n, char[] s, int m, int from);
  @Fx("gc") static native char[] decode(byte[] b, int off, int n);
  @Fx("gc") static native byte[] encode(char[] v, int off, int n);

  @Fx("gc") static native String className(int id);
}
