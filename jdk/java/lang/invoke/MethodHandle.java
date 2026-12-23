package java.lang.invoke;

import java.lang.reflect.*;

/** A method to call. The translator turns `invoke` and `invokeExact` into `invokeWithArguments`. */
public final class MethodHandle {
  private final Method m;
  private final Class<?>[] types; // of all arguments, with the object
  private final boolean spread, isStatic;
  private final int number;
  private MethodHandle(Method m, Class<?>[] types, boolean spread) { this.m = m; this.types = types; this.spread = spread; isStatic = Modifier.isStatic(m.getModifiers()); number = m.number(); }
  static MethodHandle of(Method m) {
    Class<?>[] t = m.getParameterTypes(), all = t;
    if (!Modifier.isStatic(m.getModifiers())) { all = new Class<?>[t.length + 1]; all[0] = m.getDeclaringClass(); System.arraycopy(t, 0, all, 1, t.length); }
    return new MethodHandle(m, all, false);
  }
  public MethodHandle asSpreader(Class<?> array, int n) { return new MethodHandle(m, types, true); }
  public MethodHandle asFixedArity() { return this; }
  public Object invokeWithArguments(Object... a) throws Throwable {
    if (spread) {
      if (a[0] == null && types.length > 0) throw new NullPointerException("null array reference");
      a = a[0] == null ? new Object[0] : (Object[]) a[0];
    }
    if (a.length != types.length) throw spread ? new IllegalArgumentException("array is not of length " + types.length) : new WrongMethodTypeException("cannot convert " + this + " to " + type(a.length, null, "Object"));
    // Java converts the last argument first.
    for (int i = a.length - 1; i >= 0; i--) {
      Object o = a[i];
      Class<?> t = types[i];
      if (o != null && o.getClass() != t) if (t.isPrimitive()) number(o, t); else t.cast(o);
    }
    if (isStatic) return Reflection.invokeDirect(number, null, a);
    if (a[0] == null) throw new NullPointerException();
    return Reflection.invokeDirect(number, a[0], java.util.Arrays.copyOfRange(a, 1, a.length));
  }
  // Numbers may become longer, but not shorter.
  private static final Class<?>[] PRIMITIVES = {byte.class, short.class, int.class, long.class, float.class, double.class, char.class, boolean.class};
  private static final Class<?>[] BOXES = {Byte.class, Short.class, Integer.class, Long.class, Float.class, Double.class, Character.class, Boolean.class};
  private static void number(Object o, Class<?> t) {
    int to = 0, from = 0;
    while (PRIMITIVES[to] != t) to++;
    while (from < 8 && !BOXES[from].isInstance(o)) from++;
    if (from == to || to < 6 && (from < to || from == 6 && to > 1)) return;
    if (o instanceof Number || to >= 6) BOXES[to].cast(o); else { Number n = (Number) o; }
  }
  private static String type(int n, Class<?>[] t, String ret) {
    StringBuilder s = new StringBuilder("(");
    for (int i = 0; i < n; i++) s.append(i > 0 ? "," : "").append(t == null ? "Object" : t[i].getSimpleName());
    return s.append(")").append(ret).toString();
  }
  @Override public String toString() { return "MethodHandle" + type(types.length, types, m.getReturnType().getSimpleName()); }
}
