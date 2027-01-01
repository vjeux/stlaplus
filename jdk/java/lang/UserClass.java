package java.lang;

import java.util.*;

/**
 * A class that is not part of the program: read from a .class file, or made for a lambda or a proxy. {@link Interpreter}
 * runs its methods, {@link ClassReader} fills it. Types are written as in class files, but with dots.
 */
final class UserClass {
  static final int BYTECODE = 0, COMPILED = 1, LAMBDA = 2, PROXY = 3, HANDLE = 4;

  /** A method of a class that the user brought, or of one that is part of the program. */
  static final class Meth {
    Class<?> owner;
    String name, desc;     // desc: (Ljava.lang.String;I)V
    int flags, kind;
    int number = -1, direct = -1; // of a compiled method: for a virtual call, and without choosing by class; of others: see Calls.number
    String types;          // one letter for each parameter, L for all references
    char ret;
    int slots;             // places of the parameters, with the object
    byte[] code;
    int stack, locals;
    int[] handlers;        // from, to, at, type
    int attributes;        // where those of the code are in the file
    byte[] notes;          // annotations
    byte[] standard;       // of an element of an annotation: its default
    String thrown = "-";
    Object site;           // of a lambda or proxy
    boolean asks;          // it wants to know who calls: see Reflection.caller
    boolean isStatic() { return (flags & 8) != 0; }
    boolean isAbstract() { return (flags & 0x400) != 0; }
    boolean isPrivate() { return (flags & 2) != 0; }
    void shape() {
      StringBuilder b = new StringBuilder();
      int n = isStatic() ? 0 : 1, i = 1;
      while (desc.charAt(i) != ')') {
        char c = desc.charAt(i);
        b.append(c == '[' ? 'L' : c);
        n += c == 'J' || c == 'D' ? 2 : 1;
        i = skip(desc, i);
      }
      types = b.toString();
      slots = n;
      ret = desc.charAt(i + 1) == '[' ? 'L' : desc.charAt(i + 1);
    }
    @Override public String toString() { return owner.getName() + "." + name + desc; }
  }

  static final class Fld {
    Class<?> owner;
    String name, type;
    int flags;
    int at = -1;           // word in the object, or in the heap for a static field; static fields of the user: index into `values` and `prims`
    int number = -1;       // of a compiled field; of others: see Calls.number
    Object constant;
    byte[] notes;
    UserClass user;        // null: the class is part of the program
    char kind;             // first letter of the type, L for arrays too
    boolean isStatic() { return (flags & 8) != 0; }
    boolean isVolatile() { return (flags & 0x40) != 0; }
  }

  /** The end of the type at `i`. */
  static int skip(String d, int i) {
    while (d.charAt(i) == '[') i++;
    return d.charAt(i) == 'L' ? d.indexOf(';', i) + 1 : i + 1;
  }
  static List<String> types(String desc) {
    List<String> l = new ArrayList<>();
    for (int i = 1; desc.charAt(i) != ')'; ) { int j = skip(desc, i); l.add(desc.substring(i, j)); i = j; }
    return l;
  }
  static String result(String desc) { return desc.substring(desc.indexOf(')') + 1); }

  final ClassLoader loader;
  final String name;
  Class<?> self, sup;
  Class<?>[] ifs = {};
  int access, modifiers = -1; // the second is what reflection says, which differs for nested classes
  byte[] notes;
  final List<Meth> meths = new ArrayList<>();
  final List<Fld> fields = new ArrayList<>();
  final Map<String, Meth> own = new HashMap<>();
  /** Null for lambdas and proxies. */
  ClassReader file;
  /** Methods by name and types that an object of this class has. */
  private final Map<String, Meth> found = new java.util.concurrent.ConcurrentHashMap<>();
  private volatile Meth[] bySelector = {};
  /** Static fields: references, and the bits of all others. */
  Object[] values = {};
  long[] prims = {};

  /** The outermost class: those that it holds may use each other's private members. */
  String nest;

  UserClass(ClassLoader loader, String name) { this.loader = loader; this.name = nest = name; }

  void add(Meth m) { m.shape(); meths.add(m); own.put(m.name + m.desc, m); }

  // ---------------------------------------------------------------- number and layout

  private static int next = Class.first();

  void link() {
    if (modifiers < 0) modifiers = access & 0x7fdf;
    int words = 1, statics = 0;
    List<Integer> refs = new ArrayList<>();
    if (sup != null) {
      if (sup.isInterface()) throw new IncompatibleClassChangeError("class " + name + " has interface " + sup.getName() + " as super class");
      words = sup.words();
      for (int i : sup.places()) refs.add(i);
    }
    for (Fld v : fields) {
      v.kind = v.type.charAt(0) == '[' ? 'L' : v.type.charAt(0);
      if (v.isStatic()) { v.at = statics++; continue; }
      v.at = words;
      if (v.kind == 'L') refs.add(words);
      words += v.kind == 'J' || v.kind == 'D' ? 2 : 1;
    }
    values = new Object[statics];
    prims = new long[statics];
    Set<Integer> up = new LinkedHashSet<>();
    for (Class<?> k = sup; k != null; k = k.getSuperclass()) { up.add(k.id()); if (k.getName().equals("tlc2.value.impl.Value")) value(); }
    if (sup != null) for (Class<?> i : sup.allInterfaces()) up.add(i.id());
    for (Class<?> i : ifs) { up.add(i.id()); for (Class<?> j : i.allInterfaces()) up.add(j.id()); }
    int kind = ((access & 0x200) != 0 ? 1 : 0) | ((access & 0x400) != 0 ? 2 : 0) | ((access & 0x4000) != 0 ? 4 : 0);
    synchronized (UserClass.class) {
      self = new Class<>(next, name, this, words, ints(refs), ints(up), sup == null ? 0 : sup.id(), kind);
      if (!Class.register(self)) throw new OutOfMemoryError("too many classes");
      next++;
    }
    for (Meth m : meths) m.owner = self;
    for (Fld v : fields) { v.owner = self; v.user = this; }
  }
  /** The user has a class of his own that extends one of TLC's values: see `tlc2.value.impl.Foreign`. Nobody can have an object of it yet. */
  private static void value() { try { Class.forName("tlc2.value.impl.Foreign", true, ClassLoader.getSystemClassLoader()).getMethod("comes").invoke(null); } catch (ReflectiveOperationException e) { throw new LinkageError("tlc2.value.impl.Foreign"); } }
  private static int[] ints(Collection<Integer> l) { int[] r = new int[l.size()]; int n = 0; for (int i : l) r[n++] = i; return r; }

  // ---------------------------------------------------------------- types

  Class<?> load(String n) {
    if (n.charAt(0) == '[') return type(n);
    try { return loader.loadClass(n); }
    catch (ClassNotFoundException e) { NoClassDefFoundError x = new NoClassDefFoundError(n.replace('.', '/')); x.initCause(e); throw x; }
  }
  /** The class for a type. */
  Class<?> type(String d) {
    char c = d.charAt(0);
    if (c == 'L') return load(d.substring(1, d.length() - 1));
    if (c == '[') return java.lang.reflect.Array.newInstance(type(d.substring(1)), 0).getClass();
    return Class.primitive("IJBCSZDFV".indexOf(c));
  }
  Class<?>[] parameters(String desc) { List<String> l = types(desc); Class<?>[] r = new Class<?>[l.size()]; for (int i = 0; i < r.length; i++) r[i] = type(l.get(i)); return r; }
  static String code(Class<?> c) {
    if (c.isArray()) return c.getName();
    return c.isPrimitive() ? "" + "IJBCSZDFV".charAt(c.id() - 16) : "L" + c.getName() + ";";
  }
  /** A type the way Java writes it in messages. */
  static String plain(String t) {
    int i = "IJBCSZDFV".indexOf(t.charAt(0));
    return t.charAt(0) == '[' ? plain(t.substring(1)) + "[]" : i < 0 ? t.substring(1, t.length() - 1) : "int long byte char short boolean double float void".split(" ")[i];
  }

  // ---------------------------------------------------------------- members of all classes

  boolean compares; // it implements Comparable with itself

  /** What the translator wrote down about a class that is part of the program. */
  static final class Compiled { final Map<String, Meth> meths = new LinkedHashMap<>(); final Map<String, Fld> fields = new LinkedHashMap<>(); }
  private static final Map<Class<?>, Compiled> COMPILED_CLASSES = new HashMap<>();

  static Compiled compiled(Class<?> c) {
    synchronized (COMPILED_CLASSES) {
      Compiled r = COMPILED_CLASSES.get(c);
      if (r != null) return r;
      r = new Compiled();
      for (String[] x : Reflection.members(c, "")) {
        if (x[0].equals("F")) {
          Fld v = new Fld();
          v.owner = c; v.number = Integer.parseInt(x[1]); v.name = x[2]; v.flags = Integer.parseInt(x[3]); v.type = x[5]; v.at = Integer.parseInt(x[7]);
          v.kind = v.type.charAt(0) == '[' ? 'L' : v.type.charAt(0);
          r.fields.put(v.name, v);
        } else if (x[0].equals("M") || x[0].equals("C")) {
          Meth m = new Meth();
          m.kind = COMPILED;
          m.owner = c; m.number = Integer.parseInt(x[1]); m.name = x[0].equals("C") ? "<init>" : x[2]; m.flags = Integer.parseInt(x[3]);
          m.desc = "(" + (x[4].equals("-") ? "" : x[4].replace(",", "")) + ")" + x[5];
          m.direct = Integer.parseInt(x[7]);
          m.shape();
          m.asks = c.getPackageName().equals("java.lang.reflect") && (m.name.equals("invoke") || m.name.equals("newInstance") && c != java.lang.reflect.Array.class || m.name.endsWith("etAccessible") || m.name.equals("canAccess") || c == java.lang.reflect.Field.class && m.desc.startsWith("(Ljava.lang.Object;") && !m.name.equals("equals")) || c == Class.class && m.name.equals("newInstance");
          r.meths.put(m.name + m.desc, m);
        }
      }
      COMPILED_CLASSES.put(c, r);
      return r;
    }
  }
  static Meth declared(Class<?> c, String key) { return c.user != null ? c.user.own.get(key) : compiled(c).meths.get(key); }

  /** The method that code means. */
  static Meth method(Class<?> c, String n, String desc) {
    String key = n + desc;
    if (c == java.lang.invoke.MethodHandle.class && (n.equals("invoke") || n.equals("invokeExact"))) {
      // They take whatever the call says: see MethodHandle.call.
      Meth m = new Meth();
      m.kind = HANDLE; m.owner = c; m.name = n; m.flags = 17; m.desc = desc;
      m.shape();
      StringBuilder b = new StringBuilder(n.equals("invoke") ? "i " : "x ");
      for (String t : types(desc)) b.append(t).append(' ');
      m.site = b.append(result(desc)).toString();
      return m;
    }
    if (c.isArray()) c = Object.class;
    for (Class<?> k = c; k != null; k = k.getSuperclass()) { Meth m = declared(k, key); if (m != null) return m; if (n.equals("<init>")) break; }
    Meth best = null;
    for (Class<?> i : c.allInterfaces()) {
      Meth m = declared(i, key);
      if (m == null || m.isStatic() || m.isPrivate()) continue;
      if (best == null || best.isAbstract() && !m.isAbstract() || best.isAbstract() == m.isAbstract() && best.owner.isAssignableFrom(i)) best = m;
    }
    if (best == null && c.isInterface()) best = declared(Object.class, key);
    if (best != null) return best;
    StringJoiner j = new StringJoiner(", ", "(", ")");
    for (String t : types(desc)) j.add(plain(t));
    throw new NoSuchMethodError("'" + plain(result(desc)) + " " + c.getName() + "." + n + j + "'");
  }
  static Fld field(Class<?> c, String n, String type) {
    for (Class<?> k = c; k != null; k = k.getSuperclass()) {
      Fld v = declaredField(k, n);
      if (v != null && v.type.equals(type)) return v;
      for (Class<?> i : k.allInterfaces()) { v = declaredField(i, n); if (v != null && v.type.equals(type)) return v; }
    }
    throw new NoSuchFieldError("Class " + c.getName() + " does not have member field '" + plain(type) + " " + n + "'");
  }
  private static Fld declaredField(Class<?> c, String n) {
    if (c.user == null) return compiled(c).fields.get(n);
    for (Fld v : c.user.fields) if (v.name.equals(n)) return v;
    return null;
  }

  /** The method that an object of this class runs for a call. */
  Meth find(String key) {
    Meth m = found.get(key);
    if (m == null) found.put(key, m = search(key));
    return m;
  }
  private Meth search(String key) {
    for (Class<?> k = self; k != null; k = k.getSuperclass()) {
      Meth m = declared(k, key);
      if (m != null && !m.isStatic() && !m.isPrivate() && !m.isAbstract()) return m;
    }
    Meth best = null;
    for (Class<?> i : self.allInterfaces()) {
      Meth m = declared(i, key);
      if (m != null && !m.isAbstract() && !m.isStatic() && !m.isPrivate() && (best == null || best.owner.isAssignableFrom(i))) best = m;
    }
    if (best == null) throw new AbstractMethodError("Receiver class " + name + " does not define or inherit an implementation of the resolved method '" + key + "'");
    return best;
  }
  /** The same for a call that comes from the program. */
  Meth bySelector(int i) {
    Meth[] l = bySelector;
    if (i < l.length && l[i] != null) return l[i];
    Meth m = find(Interpreter.selector(i));
    synchronized (this) {
      Meth[] n = Arrays.copyOf(bySelector, Math.max(bySelector.length, i + 64));
      n[i] = m;
      bySelector = n;
    }
    return m;
  }

  // ---------------------------------------------------------------- initialization

  private volatile int state; // 0 not initialized, 1 at it, 2 done, 3 failed
  private Thread initializer;
  private String failure;

  /** Runs the static initializers if nobody has. */
  static void start(Class<?> c) { if (c.user != null) { if (c.user.state != 2) c.user.initialize(); } else if (!c.isArray()) Reflection.start(c.id()); }
  void ready() { state = 2; }

  private void initialize() {
    synchronized (this) {
      while (state == 1 && initializer != Thread.currentThread()) try { wait(); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
      if (state == 1 || state == 2) return;
      if (state == 3) throw new NoClassDefFoundError("Could not initialize class " + name, new ExceptionInInitializerError(failure));
      state = 1;
      initializer = Thread.currentThread();
    }
    try {
      for (Fld v : fields) if (v.isStatic() && v.constant != null) { if (v.kind == 'L') values[v.at] = v.constant; else prims[v.at] = Interpreter.bits(v.kind, v.constant); }
      if ((access & 0x200) == 0) {
        if (sup != null) start(sup);
        for (Class<?> i : ifs) if (i.user != null) i.user.startForDefaults();
      }
      Meth m = own.get("<clinit>()V");
      if (m != null) Interpreter.invoke(m, false, new Object[1], new long[1], 0);
      done(2);
    } catch (Throwable t) {
      failure = "Exception " + t + " [in thread \"" + Thread.currentThread().getName() + "\"]";
      done(3);
      if (t instanceof Error) throw (Error) t;
      throw new ExceptionInInitializerError(t);
    }
  }
  private void startForDefaults() { for (Class<?> i : ifs) if (i.user != null) i.user.startForDefaults(); for (Meth m : meths) if (!m.isStatic() && !m.isAbstract()) { start(self); return; } }
  private synchronized void done(int s) { state = s; notifyAll(); }
}
