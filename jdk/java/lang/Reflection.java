package java.lang;

import java.lang.annotation.Annotation;
import java.lang.reflect.*;
import java.util.*;

/**
 * What reflection needs to know about classes. The translator writes the native methods. `describe` lists the members
 * of a class, one per line: kind (M, C, F), number, name, modifiers, parameter types, result type, annotations.
 */
public final class Reflection {
  @Fx("gc io") static native void start(int id);
  /** Calls the class's `main`. False if it has none. */
  @Fx("gc io") static native boolean main(int id, String[] args);
  /** Whether it has one. */
  @Fx("") static native boolean runs(int id);
  /** Whether a class C says that it implements Comparable&lt;C&gt;. */
  @Fx("") static native boolean compares(int id);
  @Fx("gc io") static native Object[] enumConstants(int id);
  @Fx("gc") private static native String describe(int id);
  @Fx("gc io") private static native Object call(int member, Object self, Object[] args);
  @Fx("gc") private static native Annotation annotation(int number);
  /** Whether an object is of a class with a number from `from` to `to`. If `to` is 0, `from` is the number of an interface; if it is -1, that of the elements of an array. */
  @Fx("vm") public static native boolean within(Object o, int from, int to);
  /** Whether `args` is an array of objects, as many as there are pairs of numbers, each null or within its pair. */
  @Fx("vm") public static native boolean fit(int[] limits, Object args);
  /** Calls a static method whose arguments fit. */
  @Fx("gc io") public static native Object straight(int member, Object args);
  /** The two numbers for `within`, for a class or an interface of the program and for arrays. False for all others. */
  public static boolean limits(Class<?> c, int[] r, int at) {
    if (c.user != null || c.isPrimitive()) return false;
    r[at] = c == Object.class ? 0 : c.id();
    r[at + 1] = c == Object.class ? Integer.MAX_VALUE : c.isArray() ? -1 : c.isInterface() ? 0 : last(c.id());
    return true;
  }
  /** The last number of the classes below a class of the program. */
  @Fx("vm") private static native int last(int id);
  private static Object any(int member, Object self, Object[] args) { return member < -1 ? Calls.reflect(member, self, args) : call(member, self, args); }
  /** A class whose objects send all calls to an InvocationHandler. */
  public static Class<?> proxy(ClassLoader l, Class<?>[] ifs) { return Calls.proxy(l, ifs); }
  /** Turns a number into one of a wider type: 1 short, 3 int, 4 long, 5 float, 6 double. */
  static Object widen(Object o, int to) {
    if (!(o instanceof Number || o instanceof Character) || o instanceof Double) return o;
    int from = o instanceof Byte ? 0 : o instanceof Short ? 1 : o instanceof Character ? 2 : o instanceof Integer ? 3 : o instanceof Long ? 4 : o instanceof Float ? 5 : 7;
    if (from >= to) return o;
    long v = o instanceof Character ? (Character) o : from < 5 ? ((Number) o).longValue() : 0;
    double d = from == 5 ? (Float) o : v;
    return to == 1 ? (Object) (short) v : to == 3 ? (Object) (int) v : to == 4 ? (Object) v : to == 5 ? (Object) (from == 5 ? (Float) o : (float) v) : (Object) d;
  }
  /** The letter of a type, L for all references; of a value the one of the primitive type that it stands for, or 0. */
  public static char letter(Class<?> c) { return c.isPrimitive() ? "IJBCSZDFV".charAt(c.id() - 16) : 'L'; }
  public static char letter(Object o) { return o instanceof Integer ? 'I' : o instanceof Long ? 'J' : o instanceof Boolean ? 'Z' : o instanceof Character ? 'C' : o instanceof Double ? 'D' : o instanceof Float ? 'F' : o instanceof Byte ? 'B' : o instanceof Short ? 'S' : 0; }
  private static Class<?> box(Class<?> t) { return t == int.class ? Integer.class : t == long.class ? Long.class : t == boolean.class ? Boolean.class : t == char.class ? Character.class : t == double.class ? Double.class : t == float.class ? Float.class : t == byte.class ? Byte.class : Short.class; }
  /** Whether a value of one primitive type may stand where another one is wanted. */
  public static boolean widens(char from, char to) { int a = "BSIJFD".indexOf(from), b = "BSIJFD".indexOf(to); return from == to || (from == 'C' ? b > 1 : a >= 0 && a < b); }
  /** A value as one of a primitive type, or null if it cannot be one. */
  public static Object as(Object o, char to) { char from = letter(o); return from == to ? o : from != 0 && widens(from, to) ? widen(o, "BSCIJFD".indexOf(to)) : null; }
  /** The arguments of a call, each as its parameter wants it. Java looks at the numbers first. `why`: whether the exception has a cause. */
  public static Object[] arguments(Class<?>[] types, Object[] args, boolean why) {
    int n = args == null ? 0 : args.length;
    if (n != types.length) throw new IllegalArgumentException("wrong number of arguments: " + n + " expected: " + types.length);
    Object[] r = args;
    for (int k = 2 * n - 1; k >= 0; k--) {
      int i = k % n;
      Class<?> t = types[i];
      Object o = args[i], v = o;
      boolean number = t.isPrimitive();
      if (number != k >= n) continue;
      if (number) {
        if (o == null) throw new IllegalArgumentException(new NullPointerException("Cannot invoke \"java.lang.Number." + (t == boolean.class || t == char.class ? "int" : t.getName()) + "Value()\" because the return value of \"sun.invoke.util.ValueConversions.primitiveConversion(sun.invoke.util.Wrapper, Object, boolean)\" is null"));
        v = as(o, letter(t));
      } else if (o != null && !t.isInstance(o)) v = null;
      if (v == null && o != null) {
        ClassCastException e = null;
        if (why) e = number && letter(o) == 0 && !(o instanceof Number) ? Calls.badCast(o, Number.class) : new ClassCastException("Cannot cast " + o.getClass().getName() + " to " + (number ? box(t) : t).getName());
        throw new IllegalArgumentException("argument type mismatch", e);
      }
      if (v == o) continue;
      if (r == args) r = Arrays.copyOf(args, n, Object[].class);
      r[i] = v;
    }
    return r;
  }
  private static final List<Object> KEPT = new ArrayList<>();
  /** What was in a field of the program that only reflection has written: somebody may still use it, and the collector does not see that. */
  static void keep(Object o) { if (o != null) synchronized (KEPT) { KEPT.add(o); } }
  /** Runs the static initializers of a class if nobody has. */
  public static void begin(Class<?> c) { UserClass.start(c); }

  // ---------------------------------------------------------------- who may use what

  /** The class of the user whose code calls the method that asks, or null: the program itself may use everything. The first one to ask gets it. */
  public static Class<?> caller() { Thread t = Thread.currentThread(); Class<?> c = t.caller; t.caller = null; return c; }
  private static boolean open(Class<?> c) { return ((c.user != null ? c.user.access : c.getModifiers() | c.getModifiers() >> 2) & 1) != 0; }
  /** Whether code of the class `by` may use a member of `owner`. `on`: the class of the object that it uses it on, or null. */
  public static boolean allowed(Class<?> by, Class<?> owner, int mods, Class<?> on) {
    if (by == owner) return true;
    boolean near = by.getClassLoader() == owner.getClassLoader() && by.getPackageName().equals(owner.getPackageName());
    if (!near && !open(owner)) return false;
    if (Modifier.isPublic(mods)) return true;
    if (Modifier.isPrivate(mods)) return near && by.user != null && owner.user != null && by.user.nest.equals(owner.user.nest);
    return near || Modifier.isProtected(mods) && owner.isAssignableFrom(by) && (on == null || by.isAssignableFrom(on));
  }
  public static IllegalAccessException denied(Class<?> by, Class<?> owner, int mods) {
    String m = Modifier.toString(mods), in = module(owner);
    return new IllegalAccessException(by + " cannot access a member of " + owner + (in == null ? "" : " (in module " + in + ")") + " with " + (m.isEmpty() ? "package access" : "modifiers \"" + m + "\""));
  }
  /** What keeps `setAccessible` from working, or null. */
  public static String closed(Class<?> by, Class<?> owner, int mods) {
    String in = module(owner);
    if (in == null || in.equals("jdk.unsupported") || open(owner) && (Modifier.isPublic(mods) || Modifier.isProtected(mods) && Modifier.isStatic(mods) && owner.isAssignableFrom(by))) return null;
    return "module " + in + " does not \"opens " + owner.getPackageName() + "\" to unnamed module @" + Integer.toHexString(System.identityHashCode(by.getClassLoader()));
  }
  /** The module of a class of the Java library, null for all others. */
  static String module(Class<?> c) {
    if (c.user != null || c.isArray() || c.isPrimitive()) return null;
    String p = c.getPackageName();
    if (p.startsWith("sun.misc") || p.startsWith("sun.reflect")) return "jdk.unsupported";
    if (!p.startsWith("java.") && !p.startsWith("javax.")) return null;
    return p.startsWith("java.util.logging") ? "java.logging" : p.startsWith("java.rmi") ? "java.rmi" : p.startsWith("java.lang.management") || p.startsWith("javax.management") ? "java.management" : p.startsWith("java.net.http") ? "java.net.http" : p.startsWith("java.beans") || p.startsWith("java.awt") || p.startsWith("javax.swing") ? "java.desktop" : p.startsWith("javax.xml") || p.startsWith("org.w3c") ? "java.xml" : p.startsWith("java.util.prefs") ? "java.prefs" : p.startsWith("java.sql") ? "java.sql" : p.startsWith("javax.naming") ? "java.naming" : "java.base";
  }

  /** Switches the assertions of one class off or on. */
  @Fx("vm") static native void quiet(int id, boolean off);

  @SuppressWarnings("unchecked") public static <E extends Throwable> RuntimeException sneak(Throwable t) throws E { throw (E) t; }

  /** The class for a name as in "I", "[J" or "Ljava.lang.String;". Its static initializer does not run. */
  public static Class<?> type(String d) {
    int i = "IJBCSZDFV".indexOf(d.charAt(0));
    if (i >= 0) return Class.primitive(i);
    if (d.charAt(0) == '[') return array(d);
    try { return Class.forName(d.substring(1, d.length() - 1), false, ClassLoader.getSystemClassLoader()); } catch (ClassNotFoundException e) { throw new NoClassDefFoundError(d); }
  }
  static Class<?> array(String d) {
    Class<?> c = type(d.substring(1));
    return Array.newInstance(c, 0).getClass();
  }
  /** The classes of the program for names as in `type`, once somebody has asked for them: most methods of a module have the same few. */
  private static final Map<String, Class<?>> TYPES = new HashMap<>();
  private static Class<?> known(String d) {
    Class<?> c; synchronized (TYPES) { c = TYPES.get(d); } if (c != null) return c;
    // Without the lock: to load a class can take others, and who has those can come here.
    c = d.charAt(0) == '[' ? array(d) : type(d); if (c.user == null) synchronized (TYPES) { TYPES.put(d, c); } return c;
  }

  /** The same for a part of a text. `NEAR` has the last class for each length of a name, so most of them need no string of their own. Threads may take each other's place there. */
  private static Class<?> known(String s, int from, int to) {
    int n = to - from - 2; if (n < 0 || s.charAt(from) != 'L') return known(s.substring(from, to));
    Class<?> c = NEAR[n & 63]; if (c != null && c.getName().length() == n && s.startsWith(c.getName(), from + 1)) return c;
    c = known(s.substring(from, to)); if (c.user == null) NEAR[n & 63] = c; return c;
  }
  private static final Class<?>[] NEAR = new Class<?>[64];

  /** Goes through the lines of `describe` and their words, which have one blank between them. So whoever wants one field of a class does not need the words of all its methods. */
  private static final class Lines {
    private final String s; private int at, end, next;
    Lines(Class<?> c) { if (c.isArray() || c.isPrimitive() || c.user != null) { s = ""; return; } String t = c.members; if (t == null) watch(c); if (t == null) c.members = t = describe(c.id()); s = t; }
    /** The next line of this kind, and its first word behind that. False if there is none. */
    boolean next(char kind) {
      while (next < s.length()) { at = next + 2; end = s.indexOf('\n', next); char c = s.charAt(next); next = end + 1; if (c == kind) return true; }
      return false;
    }
    private int until(char c) { int k = at; while (k < end && s.charAt(k) != c) k++; return k; }
    /** Whether the next word is this one. It goes on behind it in any case. */
    boolean is(String w) { int k = until(' '), from = at; at = k + 1; return k - from == w.length() && s.startsWith(w, from); }
    String word() { int k = until(' '), from = at; at = k + 1; return k - from == 1 && s.charAt(from) == '-' ? "-" : s.substring(from, k); }
    void skip() { at = until(' ') + 1; }
    int number() { boolean minus = s.charAt(at) == '-'; if (minus) at++; int n = 0; for (; at < end && s.charAt(at) != ' '; at++) n = n * 10 + s.charAt(at) - '0'; at++; return minus ? -n : n; }
    Class<?> type() { int k = until(' '), from = at; at = k + 1; return known(s, from, k); }
    /** Types with commas between them; `-` for none. */
    Class<?>[] types() {
      int z = until(' '); if (z - at == 1 && s.charAt(at) == '-') { at = z + 1; return new Class<?>[0]; } int n = 1; for (int k = at; k < z; k++) if (s.charAt(k) == ',') n++;
      Class<?>[] r = new Class<?>[n]; for (int i = 0; i < n; i++) { int k = at; while (k < z && s.charAt(k) != ',') k++; r[i] = known(s, at, k); at = k + 1; } return r;
    }
  }
  /** Somebody asks for the members of a class: only a class of the user's does that, in bytecode or by reflection. SANY has found out only a part of what stands in the fields of its nodes, see `tla2sany.semantic.LevelNode.watched`. */
  private static void watch(Class<?> c) { if (!watched && c.getName().startsWith("tla2sany.semantic.")) watch(); }
  /** Whoever else asks waits until that is done. `asks`: this method itself looks for a member of such a class. */
  private static synchronized void watch() {
    if (asks) return; asks = true;
    try { Class.forName("tla2sany.semantic.LevelNode", true, ClassLoader.getSystemClassLoader()).getMethod("watched").invoke(null); } catch (ReflectiveOperationException e) { throw new LinkageError("tla2sany.semantic.LevelNode"); } watched = true;
  }
  private static volatile boolean watched; private static boolean asks;
  /** All words of each line of this kind; for an empty text all lines. */
  static List<String[]> members(Class<?> c, String kind) {
    List<String[]> l = new ArrayList<>(); if (c.isArray() || c.isPrimitive() || c.user != null) return l; watch(c);
    // A class without members has one line, which is empty.
    for (String s : describe(c.id()).split("\n")) if (s.startsWith(kind)) l.add(s.split(" ")); return l;
  }
  static Method[] methods(Class<?> c) { return methods(c, null); }
  /** Those with this name, or all of them if it is null. */
  static Method[] methods(Class<?> c, String only) {
    List<Method> l = new ArrayList<>(); if (c.user != null) { for (Method m : Calls.methods(c.user)) if (only == null || only.equals(m.getName())) l.add(m); return l.toArray(new Method[0]); }
    for (Lines w = new Lines(c); w.next('M'); ) {
      int number = w.number(); String name = only; if (only == null) name = w.word(); else if (!w.is(only)) continue;
      int mods = w.number(); Class<?>[] types = w.types(); Class<?> result = w.type(); String notes = w.word(); w.skip(); l.add(new Method(c, number, name, mods, types, result, notes, w.word()));
    }
    return l.toArray(new Method[0]);
  }
  /** The public methods of a class with those that it inherits. Where two have the same name and types, the one further down counts. */
  static Method[] publicMethods(Class<?> c) { return publicMethods(c, null); }
  /** Those with this name, or all of them if it is null. */
  static Method[] publicMethods(Class<?> c, String only) {
    Map<String, Method> l = new LinkedHashMap<>();
    for (Class<?> k = c; k != null; k = k.getSuperclass()) for (Method m : methods(k, only)) if (Modifier.isPublic(m.getModifiers())) l.putIfAbsent(m.getName() + list(m.getParameterTypes()) + m.getReturnType().getName(), m);
    for (Class<?> i : c.allInterfaces()) for (Method m : methods(i, only)) if (Modifier.isPublic(m.getModifiers()) && !Modifier.isStatic(m.getModifiers())) {
      String key = m.getName() + list(m.getParameterTypes()) + m.getReturnType().getName();
      Method o = l.get(key);
      if (o == null || o.getDeclaringClass().isInterface() && o.getDeclaringClass().isAssignableFrom(i)) l.put(key, m);
    }
    return l.values().toArray(new Method[0]);
  }
  /** Of methods that only differ in the result, Java takes the one with the narrowest. */
  static Method method(Class<?> c, Method[] all, String name, Class<?>[] types) throws NoSuchMethodException {
    if (name == null) throw new NullPointerException();
    if (types == null) types = new Class<?>[0];
    Method best = null;
    for (Method m : all) if (m.getName().equals(name) && Arrays.equals(m.getParameterTypes(), types) && (best == null || best.getReturnType() != m.getReturnType() && best.getReturnType().isAssignableFrom(m.getReturnType()))) best = m;
    if (best == null) throw new NoSuchMethodException(c.getName() + "." + name + list(types));
    return best;
  }
  private static String list(Class<?>[] types) { StringJoiner j = new StringJoiner(",", "(", ")"); for (Class<?> t : types) j.add(t == null ? "null" : t.getName()); return j.toString(); }
  @SuppressWarnings("unchecked") static <T> Constructor<T> constructor(Class<T> c, Class<?>[] types, boolean open) throws NoSuchMethodException {
    if (types == null) types = new Class<?>[0];
    for (Constructor<?> k : constructors(c)) if (Arrays.equals(k.getParameterTypes(), types) && (!open || Modifier.isPublic(k.getModifiers()))) return (Constructor<T>) k;
    throw new NoSuchMethodException(c.getName() + ".<init>" + list(types));
  }
  static Constructor<?>[] constructors(Class<?> c) { if (c.user != null) return Calls.constructors(c.user).toArray(new Constructor<?>[0]); List<Constructor<?>> l = new ArrayList<>(); for (Lines w = new Lines(c); w.next('C'); ) { int number = w.number(); w.skip(); int mods = w.number(); Class<?>[] types = w.types(); w.skip(); String notes = w.word(); w.skip(); l.add(new Constructor<>(c, number, mods, types, notes, w.word())); } return l.toArray(new Constructor<?>[0]); }
  /** The public fields of a class, of its interfaces and of the classes above it, in the order in which Java looks for a name. */
  static List<Field> publicFields(Class<?> c) {
    List<Field> l = new ArrayList<>();
    for (Field f : fields(c)) if (Modifier.isPublic(f.getModifiers())) l.add(f);
    for (Class<?> i : c.getInterfaces()) if (!c.isArray()) for (Field f : publicFields(i)) if (!l.contains(f)) l.add(f);
    if (c.getSuperclass() != null) for (Field f : publicFields(c.getSuperclass())) if (!l.contains(f)) l.add(f);
    return l;
  }
  /** The first of them with this name, or null. */
  static Field publicField(Class<?> c, String name) {
    if (c.user != null) { for (Field f : Calls.fields(c.user)) if (f.getName().equals(name) && Modifier.isPublic(f.getModifiers())) return f; }
    else for (Lines w = new Lines(c); w.next('F'); ) { int number = w.number(); if (!w.is(name)) continue; int mods = w.number(); if (Modifier.isPublic(mods)) return field(c, number, name, mods, w); }
    if (!c.isArray()) for (Class<?> i : c.getInterfaces()) { Field f = publicField(i, name); if (f != null) return f; }
    return c.getSuperclass() == null ? null : publicField(c.getSuperclass(), name);
  }
  /** The rest of its line. */
  private static Field field(Class<?> c, int number, String name, int mods, Lines w) { w.skip(); Class<?> t = w.type(); return new Field(c, number, name, mods, t, w.word()); }
  static Field[] fields(Class<?> c) {
    if (c.user != null) return Calls.fields(c.user);
    List<Field> l = new ArrayList<>();
    for (Lines w = new Lines(c); w.next('F'); ) { int number = w.number(); String name = w.word(); l.add(field(c, number, name, w.number(), w)); }
    return l.toArray(new Field[0]);
  }
  @Fx("gc") private static native String serial(int id);
  /** What serialization needs to know about a class, see java.io.ObjectStreamClass. */
  public static String serial(Class<?> c) { return c.user != null ? Calls.serial(c.user) : serial(c.id()); }
  static List<Annotation> annotationsOf(Class<?> c) { if (c.user != null) return c.user.file == null ? new ArrayList<>() : annotations(c.user.file.notes(c.user.notes)); Lines w = new Lines(c); return w.next('A') ? annotations(w.word()) : new ArrayList<>(); }
  public static Object invoke(int member, Object self, Object[] args) throws InvocationTargetException { try { return any(member, self, args); } catch (Throwable t) { throw new InvocationTargetException(t); } }
  /** An object for serialization: only the constructor of the first class above that is not serializable runs. Null if there is none that may. */
  public static Object fresh(Class<?> c, int start) {
    if (c.user != null) return Calls.fresh(c);
    Object o = java.io.Raw.allocate(c);
    if (start >= 0) invokeDirect(start, o, new Object[0]);
    return o;
  }
  /** Without the wrapping of exceptions. */
  public static Object invokeDirect(int member, Object self, Object[] args) { return any(member, self, args); }
  public static List<Annotation> annotations(String numbers) { List<Annotation> l = new ArrayList<>(); if (!numbers.equals("-")) for (String s : numbers.split(",")) { int n = Integer.parseInt(s); l.add(n < 0 ? ClassReader.note(n) : annotation(n)); } return l; }
}
