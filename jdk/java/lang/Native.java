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
    try {
      Class<?> c;
      try { c = Class.forName(tool(cls)); } catch (ClassNotFoundException e) { System.err.println("Error: Could not find or load main class " + cls + "\nCaused by: " + e); System.exit(1); return; }
      main(c, args);
    } catch (Throwable e) { t.uncaught(e); Thread.awaitUsers(); System.exit(1); }
    Thread.awaitUsers();
    System.exit(0);
  }
/** Calls the first `main` of a class or of those above it, or says what is wrong with it. */
private static void main(Class<?> c, String[] args) throws Throwable {
  for (Class<?> k = c; k != null; k = k.getSuperclass()) {
    if (k.user == null) { if (Reflection.main(k.id(), args)) return; continue; }
    for (UserClass.Meth m : k.user.meths) if (m.name.equals("main") && m.desc.startsWith("([Ljava.lang.String;)") && (m.flags & 1) != 0) {
      String please = "define the main method as:\n   public static void main(String[] args)";
      if (!m.isStatic()) System.err.println("Error: Main method is not static in class " + k.getName() + ", please " + please);
      else if (!m.desc.endsWith(")V")) System.err.println("Error: Main method must return a value of type void in class " + k.getName() + ", please \n" + please);
      else { Calls.call(m, true, new Object[] {args}); return; }
      System.exit(1);
    }
  }
  System.err.println("Error: Main method not found in class " + c.getName() + ", please define the main method as:\n   public static void main(String[] args)\nor a JavaFX application class must extend javafx.application.Application");
  System.exit(1);
}
/** Memory for the text of an error that nobody catches, when all the rest is in use. */
  private static byte[] reserve = new byte[65536];
  static void uncaught(Throwable e) { if (e instanceof OutOfMemoryError) reserve = null; Thread.currentThread().uncaught(e); }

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
    return new ArrayStoreException("arraycopy: element type mismatch: can not cast one of the elements of " + x.getComponentType().getTypeName() + "[]" + " to the type of the destination array, " + y.getComponentType().getName());
  }
  private static String array(Class<?> c) { return c.getComponentType().isPrimitive() ? c.getComponentType().getName() + "[]" : "object array[]"; }
  private static String of(String s, int n) { return s.substring(0, s.length() - 1) + n + "]"; }

  private static final HashMap<Integer, String> FAILED = new HashMap<>();
  /** Remembers why a class could not be initialized. */
  static void badInit(int cls, Throwable t) { synchronized (FAILED) { FAILED.put(cls, "Exception " + t + " [in thread \"" + Thread.currentThread().getName() + "\"]"); } }
  static Throwable absent(String name) { return new NoClassDefFoundError(name); }
  static Throwable badClass(int cls) { synchronized (FAILED) { return new NoClassDefFoundError("Could not initialize class " + className(cls), new ExceptionInInitializerError(FAILED.get(cls))); } }

  private static final HashMap<Integer, Class<?>> ARRAYS = new HashMap<>();
  /** The class of arrays with these elements. */
  static Class<?> arrayClass(int elem) {
    synchronized (ARRAYS) {
      Class<?> c = ARRAYS.get(elem);
      if (c == null) ARRAYS.put(elem, c = new Class<>(elem));
      return c;
    }
  }

  private static HashMap<String, String> interned;
  static String intern(String s) {
    synchronized (ARRAYS) {
      if (interned == null) {
        interned = new HashMap<>();
        for (String l = nextLiteral(null); l != null; l = nextLiteral(l)) interned.put(l, l);
      }
      String r = interned.putIfAbsent(s, s);
      return r == null ? s : r;
    }
  }
  /** The string constant behind this one, null at the end. */
  @Fx("vm") private static native String nextLiteral(String s);

  /** Copies, comparisons and encodings of character arrays. */
  @Fx("gc") static native char[] sub(char[] v, int off, int n);
  @Fx("gc") static native char[] grow(char[] v, int n, int size);
  @Fx("vm") static native boolean same(char[] a, char[] b);
  @Fx("vm") static native int hash(char[] v);
  @Fx("gc") static native char[] decode(byte[] b, int off, int n);
  @Fx("gc") static native byte[] encode(char[] v, int off, int n);

  @Fx("gc") static native String className(int id);
}
