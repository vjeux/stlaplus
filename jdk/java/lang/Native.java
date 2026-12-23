package java.lang;

import java.util.HashMap;

/** What the runtime in Blood needs from Java, and the other way round. */
final class Native {
  static final OutOfMemoryError SPARE = new OutOfMemoryError("Java heap space");

  /** The object for an exception that was raised without one. */
  static Throwable make(int kind, int a, int b) {
    switch (kind) {
      case 1: return new NullPointerException();
      case 2: return new ArrayIndexOutOfBoundsException("Index " + a + " out of bounds for length " + b);
      case 3: return new ArithmeticException("/ by zero");
      case 4: return new ClassCastException("class " + className(a) + " cannot be cast to class " + className(b) + where(className(a), className(b)));
      case 5: return new NegativeArraySizeException(String.valueOf(a));
      case 6: return new ArrayStoreException(className(a));
      case 7: return new OutOfMemoryError("Java heap space");
      case 8: return new StackOverflowError();
      default: return new AbstractMethodError(className(a));
    }
  }
  private static String where(String a, String b) {
    boolean x = library(a), y = library(b);
    String lib = "in module java.base of loader 'bootstrap'", app = "in unnamed module of loader 'app'";
    return x == y ? " (" + a + " and " + b + " are " + (x ? lib : app) + ")" : " (" + a + " is " + (x ? lib : app) + "; " + b + " is " + (y ? lib : app) + ")";
  }
  private static boolean library(String s) { return s.startsWith("java.") || s.startsWith("["); }
  static Throwable spare() { return SPARE; }
  static Throwable notCloneable(Object o) { return new CloneNotSupportedException(o.getClass().getName()); }

  /** Starts the program. */
  static void run(String cls, String[] args) throws Throwable {
    Thread t = Thread.currentThread();
    try {
      Class<?> c;
      try { c = Class.forName(cls); } catch (ClassNotFoundException e) { System.err.println("Error: Could not find or load main class " + cls); System.exit(1); return; }
      Reflection.main(c.id(), args);
    } catch (Throwable e) { t.uncaught(e); System.exit(1); }
    System.exit(0);
  }
  static void uncaught(Throwable e) { Thread.currentThread().uncaught(e); }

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
