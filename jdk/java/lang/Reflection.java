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
  /** Calls the class's `main`. */
  @Fx("gc io") static native void main(int id, String[] args);
  @Fx("gc io") static native Object[] enumConstants(int id);
  @Fx("gc") private static native String describe(int id);
  @Fx("gc io") private static native Object call(int member, Object self, Object[] args);
  @Fx("gc") private static native Annotation annotation(int number);
  static boolean assertions() { return Sys.assertions(); }

  @SuppressWarnings("unchecked") public static <E extends Throwable> RuntimeException sneak(Throwable t) throws E { throw (E) t; }

  /** The class for a name as in "I", "[J" or "Ljava.lang.String;". */
  public static Class<?> type(String d) {
    int i = "IJBCSZDFV".indexOf(d.charAt(0));
    if (i >= 0) return Class.primitive(i);
    try { return Class.forName(d.charAt(0) == '[' ? d : d.substring(1, d.length() - 1)); } catch (ClassNotFoundException e) { throw new NoClassDefFoundError(d); }
  }
  static Class<?> array(String d) {
    Class<?> c = type(d.substring(1));
    return Array.newInstance(c, 0).getClass();
  }
  private static Class<?>[] types(String s) {
    if (s.equals("-")) return new Class<?>[0];
    String[] a = s.split(",");
    Class<?>[] r = new Class<?>[a.length];
    for (int i = 0; i < r.length; i++) r[i] = a[i].charAt(0) == '[' ? array(a[i]) : type(a[i]);
    return r;
  }
  private static List<String[]> members(Class<?> c, String kind) {
    List<String[]> l = new ArrayList<>();
    if (c.isArray() || c.isPrimitive()) return l;
    for (String s : describe(c.id()).split("\n")) if (s.startsWith(kind)) l.add(s.split(" "));
    return l;
  }
  static Method[] methods(Class<?> c) {
    List<Method> l = new ArrayList<>();
    for (String[] m : members(c, "M")) l.add(new Method(c, Integer.parseInt(m[1]), m[2], Integer.parseInt(m[3]), types(m[4]), types(m[5])[0], m[6]));
    return l.toArray(new Method[0]);
  }
  static Method method(Class<?> c, String name, Class<?>[] types) throws NoSuchMethodException {
    for (Class<?> k = c; k != null; k = k.getSuperclass()) for (Method m : methods(k)) if (m.getName().equals(name) && Arrays.equals(m.getParameterTypes(), types)) return m;
    throw new NoSuchMethodException(c.getName() + "." + name + list(types));
  }
  private static String list(Class<?>[] types) { StringJoiner j = new StringJoiner(", ", "(", ")"); for (Class<?> t : types) j.add(t.getName()); return j.toString(); }
  @SuppressWarnings("unchecked") static <T> Constructor<T> constructor(Class<T> c, Class<?>[] types) throws NoSuchMethodException {
    for (String[] m : members(c, "C")) if (Arrays.equals(types(m[4]), types)) return new Constructor<>(c, Integer.parseInt(m[1]), Integer.parseInt(m[3]), types);
    throw new NoSuchMethodException(c.getName() + ".<init>" + list(types));
  }
  static Constructor<?>[] constructors(Class<?> c) { List<Constructor<?>> l = new ArrayList<>(); for (String[] m : members(c, "C")) l.add(new Constructor<>(c, Integer.parseInt(m[1]), Integer.parseInt(m[3]), types(m[4]))); return l.toArray(new Constructor<?>[0]); }
  static Field[] fields(Class<?> c) {
    List<Field> l = new ArrayList<>();
    for (String[] m : members(c, "F")) l.add(new Field(c, Integer.parseInt(m[1]), m[2], Integer.parseInt(m[3]), types(m[5])[0], m[6]));
    return l.toArray(new Field[0]);
  }
  @Fx("gc") private static native String serial(int id);
  /** What serialization needs to know about a class, see java.io.ObjectStreamClass. */
  public static String serial(Class<?> c) { return serial(c.id()); }
  static List<Annotation> annotationsOf(Class<?> c) { for (String[] m : members(c, "A")) return annotations(m[1]); return new ArrayList<>(); }
  public static Object invoke(int member, Object self, Object[] args) throws InvocationTargetException { try { return call(member, self, args); } catch (Throwable t) { throw new InvocationTargetException(t); } }
  /** Without the wrapping of exceptions. */
  public static Object invokeDirect(int member, Object self, Object[] args) { return call(member, self, args); }
  public static List<Annotation> annotations(String numbers) { List<Annotation> l = new ArrayList<>(); if (!numbers.equals("-")) for (String s : numbers.split(",")) l.add(annotation(Integer.parseInt(s))); return l; }
}
