package java.lang.invoke;

import java.lang.reflect.*;

/** A method to call. The translator turns `invoke` and `invokeExact` into `call`. */
public final class MethodHandle {
  private final Method m;
  private final Class<?>[] types; // of all arguments, with the object
  private final boolean isStatic;
  private final int number;
  private final Class<?> spread; // the array that holds all arguments from `front` on, or null
  private final int front;
  private MethodHandle(Method m, Class<?>[] types, Class<?> spread, int front) { this.m = m; this.types = types; this.spread = spread; this.front = front; isStatic = Modifier.isStatic(m.getModifiers()); number = m.number(); }
  static MethodHandle of(Method m) {
    Class<?>[] t = m.getParameterTypes(), all = t;
    if (!Modifier.isStatic(m.getModifiers())) { all = new Class<?>[t.length + 1]; all[0] = m.getDeclaringClass(); System.arraycopy(t, 0, all, 1, t.length); }
    return new MethodHandle(m, all, null, all.length);
  }
  public MethodHandle asSpreader(Class<?> arrayType, int n) {
    int from = types.length - n;
    Class<?>[] t = types.clone();
    boolean ok = true;
    for (int i = from; i < t.length; i++) { t[i] = arrayType.getComponentType(); ok &= fits(t[i], types[i]); }
    if (!ok) throw new WrongMethodTypeException("cannot convert " + this + " to " + type(t, m.getReturnType()));
    return new MethodHandle(m, types, arrayType, from);
  }
  public MethodHandle asFixedArity() { return this; }

  /** A call as the caller sees it: whether it has to be exact, and its types. */
  private static final class Call { final String text; final Class<?> result; Call(String text, Class<?> result) { this.text = text; this.result = result; } }
  private volatile Call last;
  /** `invoke` and `invokeExact`. The translator says what the caller gives and wants: see Build.handleCall. */
  public Object call(String text, Object[] a) throws Throwable {
    Call c = last;
    if (c == null || c.text != text) last = c = allowed(text);
    Object r = invokeWithArguments(a);
    return r == null || c.result == null ? r : c.result.cast(r);
  }
  private Call allowed(String text) {
    String[] w = text.substring(2).trim().split(" ");
    Class<?>[] given = new Class<?>[w.length - 1], own = own();
    for (int i = 0; i < given.length; i++) given[i] = w[i].equals("N") ? Void.class : Reflection.type(w[i]);
    Class<?> wants = Reflection.type(w[given.length]), result = m.getReturnType();
    if (text.charAt(0) == 'x') { if (result != wants || !java.util.Arrays.equals(given, own)) throw new WrongMethodTypeException("handle's method type " + type(own, result) + " but found " + type(given, wants)); }
    else {
      boolean ok = given.length == own.length && fits(result, wants);
      for (int i = 0; ok && i < own.length; i++) ok = fits(given[i], own[i]);
      if (!ok) throw new WrongMethodTypeException("cannot convert " + this + " to " + type(given, wants));
    }
    return new Call(text, wants.isPrimitive() || wants == Object.class ? null : wants);
  }
  /** The types of its own arguments. */
  private Class<?>[] own() {
    if (spread == null) return types;
    Class<?>[] t = java.util.Arrays.copyOf(types, front + 1);
    t[front] = spread;
    return t;
  }
  /** Whether something of one type may be given for another one. Among objects that shows only later. */
  private static boolean fits(Class<?> from, Class<?> to) {
    if (from == to || from == Object.class || to == Object.class || from == void.class || to == void.class) return true;
    int a = 0, b = 0;
    while (a < 8 && PRIMITIVES[a] != from) a++;
    while (b < 8 && PRIMITIVES[b] != to) b++;
    if (a == 8 && b == 8) return true;
    if (a < 8 && b < 8) return widens(a, b);
    if (a < 8) return to.isAssignableFrom(BOXES[a]);
    int k = 0;
    while (k < 8 && BOXES[k] != from) k++;
    return from.isAssignableFrom(BOXES[b]) || k < 8 && widens(k, b);
  }
  private static boolean widens(int from, int to) { return from == to || to < 6 && (from < to || from == 6 && to > 1); }

  public Object invokeWithArguments(Object... arguments) throws Throwable {
    if (spread != null) {
      Object[] v = (Object[]) arguments[front];
      if (v == null && types.length > front) throw new NullPointerException("null array reference");
      if ((v == null ? 0 : v.length) != types.length - front) throw new IllegalArgumentException("array is not of length " + (types.length - front));
      if (front == 0) arguments = v == null ? new Object[0] : v; else { Object[] all = java.util.Arrays.copyOf(arguments, types.length, Object[].class); System.arraycopy(v, 0, all, front, v.length); arguments = all; }
    }
    if (arguments.length != types.length) { Class<?>[] t = new Class<?>[arguments.length]; java.util.Arrays.fill(t, Object.class); throw new WrongMethodTypeException("cannot convert " + this + " to " + type(t, Object.class)); }
    // Java converts the last argument first.
    for (int i = arguments.length - 1; i >= 0; i--) {
      Object o = arguments[i];
      Class<?> t = types[i];
      if (o != null && o.getClass() != t) if (t.isPrimitive()) number(o, t); else t.cast(o);
    }
    if (isStatic) return Reflection.invokeDirect(number, null, arguments);
    if (arguments[0] == null) throw new NullPointerException();
    return Reflection.invokeDirect(number, arguments[0], java.util.Arrays.copyOfRange(arguments, 1, arguments.length));
  }
  // Numbers may become longer, but not shorter.
  private static final Class<?>[] PRIMITIVES = {byte.class, short.class, int.class, long.class, float.class, double.class, char.class, boolean.class};
  private static final Class<?>[] BOXES = {Byte.class, Short.class, Integer.class, Long.class, Float.class, Double.class, Character.class, Boolean.class};
  private static void number(Object o, Class<?> t) {
    int to = 0, from = 0;
    while (PRIMITIVES[to] != t) to++;
    while (from < 8 && !BOXES[from].isInstance(o)) from++;
    if (from < 8 && widens(from, to)) return;
    if (o instanceof Number || to >= 6) BOXES[to].cast(o); else { Number n = (Number) o; }
  }
  private static String type(Class<?>[] t, Class<?> result) {
    StringBuilder s = new StringBuilder("(");
    for (int i = 0; i < t.length; i++) s.append(i > 0 ? "," : "").append(t[i].getSimpleName());
    return s.append(")").append(result.getSimpleName()).toString();
  }
  @Override public String toString() { return "MethodHandle" + type(own(), m.getReturnType()); }
}
